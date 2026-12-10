"""Collect bounded, scrubbed addon test evidence without worlds or dependency JARs."""
from __future__ import annotations

import io
import json
import os
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from compatibility import scrub
from family_evidence import catalog_at, catalog_hash_at, verify_gameplay
from retain_native_fixture_evidence import retain as retain_native_fixture_evidence


SOCIETY_SOURCE = Path("addon/src/main/java/com/huntersandgates/society/SocietyServices.java")
SOCIETY_TESTS = {
    "services": "NativeSocietyServicesGameTests", "portal": "NativeSocietyPortalGameTests",
    "life": "NativeSocietyLifeGameTests", "lineage": "NativeSocietyLineageGameTests",
    "civic": "NativeSocietyCivicGameTests", "commerce": "NativeSocietyCommerceGameTests",
    "guild": "NativeSocietyGuildGameTests", "wire": "SocietyWireGameTests",
    "tournament": "NativeSocietyTournamentGameTests",
    "tournament_sponsorship": "NativeSocietyTournamentSponsorshipGameTests",
    "tournament_suppression": "TournamentSuppressionGameTests",
}
_JAVA_COMMENTS = re.compile(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*.*?\*/', re.S)
_GAME_METHOD = re.compile(r"@GameTest\s*\([^)]*\)\s*public\s+static\s+void\s+([A-Za-z_$][\w$]*)\s*\(")

# Original NativeSocietyGateLifecycleGameTests observations, never inferred
# success. Each named batch contains one case; reset attribution at every batch
# and unscanned gap so a later fixture cannot borrow an earlier case's markers.
GATE_CASES = {
    "huntersgates_native_gate_deadline": "savednativedeadlineexpiresonnativeticksandspawnsonerealbreak",
    "huntersgates_native_gate_neighbors": "nativeexpiryexcludesadjacentyounggateandreturnportalbodies",
    "huntersgates_native_red_gate_journey": "nativesurpriseredgatepersistslockoutandreturnsonlyafteractualbossdeath",
    "huntersgates_native_gate_clear_handoff": "nativecompletionsignalsurvivescleanupuntilthereturningraidsettles",
    "huntersgates_native_hidden_annex_journey": "nativeburiedannexrevealsandcompletesprivateobjectivethroughrealbossdeaths",
}
GATE_MARKERS = (
    "HG_NATIVE_GATE_DEADLINE", "HG_NATIVE_GATE_NEIGHBORS", "HG_NATIVE_RED_ENTRY_SNAPSHOT",
    "HG_NATIVE_RED_BLOCKED_ESCAPE_SNAPSHOT", "HG_NATIVE_RED_RETURN_BEFORE", "HG_NATIVE_RED_RETURN_AFTER",
    "HG_NATIVE_HIDDEN_GATE_JOURNEY", "HG_NATIVE_RED_GATE_JOURNEY",
    "HG_NATIVE_GATE_PUBLICATION", "HG_NATIVE_GATE_CONSUMPTION",
    "HG_NATIVE_GATE_LIFECYCLE_OBSERVATION_UNAVAILABLE",
)
GATE_SCAN_BYTES = 64 * 1024 * 1024
GATE_READ_LINE_BYTES = 8 * 1024
GATE_TEXT_BYTES = 1024
GATE_OUTPUT_BYTES = 1024 * 1024
_GATE_MARKER = re.compile(rb"\b(" + b"|".join(p.encode("ascii") for p in GATE_MARKERS) + rb")(?= )")
_GATE_BATCH = re.compile(rb"Running test batch '([^'\r\n]{1,160}):[0-9]+' \(1 tests\)")


def gate_lifecycle_observations(source: Path) -> dict:
    """Keep first/last scrubbed original lines per case and marker, with omissions.

    Head/tail scans are disjoint and bounded even for an oversized native log.
    A boundary fragment or overlong original line is never emitted as raw text.
    """
    result = {"schema": 1, "status": "diagnostic_only", "source_status": "missing",
              "scope": "Original scrubbed gate log observations; native XML remains authoritative.",
              "source_bytes": 0, "scanned_bytes": 0, "unscanned_bytes": 0, "scan_ranges": [],
              "scan_limit_bytes": GATE_SCAN_BYTES, "read_line_limit_bytes": GATE_READ_LINE_BYTES,
              "text_limit_bytes": GATE_TEXT_BYTES, "output_limit_bytes": GATE_OUTPUT_BYTES,
              "boundary_fragment_bytes_omitted": 0, "oversized_lines": 0,
              "marker_lines_observed": 0, "non_marker_lines_ignored": 0, "case_batches": {}, "groups": []}
    groups = {}
    if not source.is_file():
        return result
    try:
        with source.open("rb") as stream:
            size = os.fstat(stream.fileno()).st_size
            result["source_bytes"] = size
            ranges = [(0, size)] if size <= GATE_SCAN_BYTES else [
                (0, GATE_SCAN_BYTES // 2), (size - GATE_SCAN_BYTES // 2, size)]
            for start, end in ranges:
                stream.seek(start)
                data = stream.read(end - start)
                result["scanned_bytes"] += len(data)
                result["scan_ranges"].append({"start": start, "end": start + len(data)})
                window = io.BytesIO(data)
                case = "unattributed"
                first_line = True
                while window.tell() < len(data):
                    offset = window.tell()
                    line = window.readline(GATE_READ_LINE_BYTES + 1)
                    first_fragment = line
                    oversized = len(line) > GATE_READ_LINE_BYTES
                    while not line.endswith(b"\n") and window.tell() < len(data):
                        line = window.readline(GATE_READ_LINE_BYTES + 1)
                        oversized = True
                    length = window.tell() - offset
                    if (start > 0 and first_line) or (end < size and not line.endswith(b"\n")):
                        result["boundary_fragment_bytes_omitted"] += length
                        first_line = False
                        continue
                    first_line = False
                    if b"Running test batch '" in first_fragment:
                        batch = _GATE_BATCH.search(first_fragment) if not oversized else None
                        case = GATE_CASES.get(batch.group(1).decode("ascii", errors="replace"), "unattributed") if batch else "unattributed"
                        if case != "unattributed":
                            seen = result["case_batches"].setdefault(case, {"observed_batches": 0,
                                                                         "first_byte_offset": start + offset, "last_byte_offset": start + offset})
                            seen["observed_batches"] += 1
                            seen["last_byte_offset"] = start + offset
                    result["oversized_lines"] += int(oversized)
                    marker = _GATE_MARKER.search(first_fragment)
                    if marker is None:
                        result["non_marker_lines_ignored"] += 1
                        continue
                    prefix = marker.group(1).decode("ascii")
                    record = {"byte_offset": start + offset, "source_line_bytes": length,
                              "text": None, "text_truncated": False, "text_omission": "oversized original line" if oversized else None}
                    if not oversized:
                        text = first_fragment.decode("utf-8", errors="replace").rstrip("\r\n")
                        text = re.sub(r"(?i)(authorization\s*[=:]\s*)(?:bearer|basic)\s+\S+", r"\1[REDACTED]", text)
                        text = scrub(text)
                        text = re.sub(r"(?i)((?:--)?(?:access[_-]?token|refresh[_-]?token)(?:[\s,=:]+))[^\s,]+", r"\1[REDACTED]", text)
                        encoded = text.encode("utf-8")
                        record["text_truncated"] = len(encoded) > GATE_TEXT_BYTES
                        record["scrubbed_line_bytes"] = len(encoded)
                        record["text"] = encoded[:GATE_TEXT_BYTES].decode("utf-8", errors="ignore")
                    group = groups.setdefault((case, prefix), {"case": case, "prefix": prefix, "observed_lines": 0,
                                                              "omitted_middle_lines": 0, "first": record, "last": record})
                    group["observed_lines"] += 1
                    group["omitted_middle_lines"] = max(0, group["observed_lines"] - 2)
                    group["last"] = record
                    result["marker_lines_observed"] += 1
            result["source_status"] = "read"
    except OSError as error:
        result["source_status"] = "unreadable"
        result["error_class"] = type(error).__name__
    result["unscanned_bytes"] = max(0, result["source_bytes"] - result["scanned_bytes"])
    result["groups"] = [groups[key] for key in sorted(groups)]
    return result


def society_methods(root: Path) -> dict[str, list[str]]:
    """Read the current annotated tests, so adding a regression also strengthens the release gate."""
    expected = {}
    seen = set()
    suites = dict(SOCIETY_TESTS)
    city_source = root / "addon/src/main/java/com/huntersandgates/city/infrastructure/InfrastructureServer.java"
    workshop_source = root / "addon/src/main/java/com/huntersandgates/society/commerce/WorkshopCityFurnishing.java"
    if city_source.is_file() and workshop_source.is_file():
        # A combined tree must contain and pass the real city workshop fixture;
        # absent fixture or missing native XML is a release-gate failure.
        suites["workshop_city"] = "NativeSocietyWorkshopCityGameTests"
    for domain, name in suites.items():
        path = root / "addon/src/gameTest/java/com/huntersandgates/test" / (name + ".java")
        source = path.read_text(encoding="utf-8")
        source = _JAVA_COMMENTS.sub(lambda match: "" if match.group().startswith(("//", "/*")) else match.group(), source)
        methods = sorted(method.lower() for method in _GAME_METHOD.findall(source))
        if not methods or len(methods) != len(re.findall(r"@GameTest\b", source)) or len(set(methods)) != len(methods):
            raise ValueError("Missing, duplicate or unsupported annotated GameTest methods in " + path.name)
        if seen.intersection(methods):
            raise ValueError("Expanded society GameTest names must be globally distinct")
        seen.update(methods)
        expected[domain] = methods
    return expected


def _society_cases(files: list[Path]) -> tuple[dict[str, list[bool]], list[str]]:
    cases: dict[str, list[bool]] = {}
    invalid = []
    for path in files:
        try:
            if path.stat().st_size > 16 * 1024 * 1024:
                raise ValueError("oversized report")
            document = ET.parse(path).getroot()
            for case in document.iter("testcase"):
                passed = (case.get("classname", "").startswith("huntersgates:")
                          and case.get("status", "run") in {"run", "pass", "passed"}
                          and all(case.find(tag) is None for tag in ("skipped", "failure", "error")))
                cases.setdefault(case.get("name", ""), []).append(passed)
        except (OSError, ET.ParseError, ValueError):
            invalid.append(path.name)
    return cases, invalid


def _society_domain(methods: list[str], cases: dict[str, list[bool]], invalid: list[str]) -> dict:
    missing = [name for name in methods if name not in cases]
    duplicate = [name for name in methods if len(cases.get(name, [])) > 1]
    nonpassing = [name for name in methods if any(not passed for passed in cases.get(name, []))]
    passed = sum(cases.get(name) == [True] for name in methods)
    return {"status": "pass" if not (missing or duplicate or nonpassing or invalid) else "fail",
            "expected": len(methods), "passed": passed, "methods": methods,
            "missing": missing, "duplicate": duplicate, "nonpassing": nonpassing, "invalid_reports": invalid}


def society_coverage(root: Path, native: list[Path], without_society: list[Path]) -> dict:
    if not (root / SOCIETY_SOURCE).is_file():
        return {"schema": 1, "status": "not_applicable"}
    try:
        expected = society_methods(root)
    except (OSError, ValueError) as error:
        return {"schema": 1, "status": "fail", "error": str(error)}
    full, invalid = _society_cases(native)
    absent, absent_invalid = _society_cases(without_society)
    domains = {domain: _society_domain(methods, full, invalid) for domain, methods in expected.items()}
    common = _society_domain(expected["wire"], absent, absent_invalid)
    suppression = _society_domain(expected["tournament_suppression"], absent, absent_invalid)
    return {"schema": 1, "status": "pass" if all(d["status"] == "pass" for d in [*domains.values(), common, suppression]) else "fail",
            "native_expected": sum(len(methods) for methods in expected.values()),
            "native_passed": sum(domain["passed"] for domain in domains.values()),
            "domains": domains, "without_optional_society": common,
            "tournament_suppression_without_optional_society": suppression}


def counts(files: list[Path]) -> dict:
    if not files:
        return {"status": "not_run", "tests": 0, "failed": 0, "skipped": 0}
    total = failed = skipped = 0
    invalid = []
    for path in files:
        try:
            document = ET.parse(path).getroot()
        except (OSError, ET.ParseError):
            invalid.append(path.name)
            continue
        cases = list(document.iter("testcase"))
        total += len(cases)
        failed += sum(case.find("failure") is not None or case.find("error") is not None for case in cases)
        skipped += sum(case.find("skipped") is not None for case in cases)
    status = "error" if invalid else "fail" if failed else "pass" if total > skipped else "not_run"
    result = {"status": status, "tests": total, "failed": failed, "skipped": skipped}
    if invalid:
        result["invalid_reports"] = invalid
    return result


def collect(root: Path) -> dict:
    build = root / "addon" / "build"
    output = root / "test-results" / "powers"
    output.mkdir(parents=True, exist_ok=True)
    unit = sorted((build / "test-results" / "test").glob("TEST-*.xml"))
    native = [p for p in [build / "gametest-world" / "gametest-results.xml"] if p.is_file()]
    without_society = [p for p in [build / "gametest-without-society" / "gametest-results.xml"] if p.is_file()]
    result = {
        "schema": 1,
        "commit": os.environ.get("GITHUB_SHA"),
        "unit_tests": counts(unit),
        "native_integration": counts(native),
        "without_optional_society": counts(without_society),
        "society_coverage": society_coverage(root, native, without_society),
        "client_visuals": "not_tested_in_this_job",
        "rendered_client_evidence": "Separate required rendered-client job and artifact; do not infer its outcome from this report.",
    }
    family_path=build / "gametest-world/family-evidence.json"
    try:
        family=json.loads(family_path.read_text(encoding="utf-8"))
        result["family_coverage"]=verify_gameplay(catalog_at(root),family,os.environ.get("GITHUB_SHA","local"),catalog_hash_at(root))
        (output / "family-evidence.json").write_text(json.dumps(family,indent=2)+"\n",encoding="utf-8")
    except (OSError,ValueError,KeyError,TypeError) as error:
        result["family_coverage"]={"status":"fail","error":str(error)}
    try:
        family=json.loads((build / "gametest-without-society/family-evidence.json").read_text(encoding="utf-8"))
        result["family_coverage_without_society"]=verify_gameplay(catalog_at(root),family,os.environ.get("GITHUB_SHA","local"),catalog_hash_at(root),with_npcs=False)
        (output / "family-evidence-without-society.json").write_text(json.dumps(family,indent=2)+"\n",encoding="utf-8")
    except (OSError,ValueError,KeyError,TypeError) as error:
        result["family_coverage_without_society"]={"status":"fail","error":str(error)}
    files = unit + native + without_society
    for directory, pattern in [
        ("logs", "*.log"), ("crash-reports", "*.txt"),
        ("development-journey-evidence", "*.json"),
        ("world/development-journey-evidence", "*.json"),
        ("work-cargo-recovery-evidence", "*/*.json"),
        ("work-cargo-retry-evidence", "*/*.json"),
        ("water-container-readiness-evidence", "*.json"),
        ("water-container-finance-evidence", "*.json"),
        ("native-arrival-evidence", "*.json"),
        ("municipal-journey-evidence", "*.json"),
        ("housing-journey-evidence", "*.json"),
        ("growth-journey-evidence", "*.json"),
        ("world/development-write-evidence", "*.json"),
        ("world/development-custody-evidence", "*.json"),
        ("world/development-inventory-evidence", "*.json"),
        ("world/development-entry-delay-evidence", "*.json"),
        ("world/copper-development-evidence", "*.json"),
    ]:
        files.extend((build / "gametest-world" / directory).glob(pattern))
        files.extend((build / "gametest-without-society" / directory).glob(pattern))
    for source in files:
        if source.stat().st_size <= 16 * 1024 * 1024:
            relative = source.relative_to(build)
            target = output / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(scrub(source.read_text(encoding="utf-8", errors="replace")), encoding="utf-8")
    result["native_fixture_diagnostics"] = {}
    for profile in ("gametest-world", "gametest-without-society"):
        retained = retain_native_fixture_evidence(build / profile, output / profile / "original-fixtures")
        result["native_fixture_diagnostics"][profile] = {
            "status": "diagnostic_only", "retained_files": retained["retained_files"],
            "retained_bytes": retained["retained_bytes"],
            "omitted_files": sum(row["status"] != "retained" for row in retained["files"]),
            "undiscovered_files_unknown": retained["undiscovered_files_unknown"],
            "manifest": profile + "/original-fixtures/retention.json",
        }
    result["gate_lifecycle_diagnostics"] = {}
    for profile in ("gametest-world", "gametest-without-society"):
        observations = gate_lifecycle_observations(build / profile / "logs/latest.log")
        observations.update({"commit": result["commit"], "source_log": profile + "/logs/latest.log"})
        encoded = (json.dumps(observations, indent=2, ensure_ascii=False) + "\n").encode("utf-8")
        # Six possible case groups times ten exact markers, with first/last
        # 1KiB texts, stays below this bound even after JSON control escaping.
        if len(encoded) > GATE_OUTPUT_BYTES:
            raise ValueError("Gate diagnostic exceeded its fixed output bound")
        target = output / profile / "gate-lifecycle-observations.json"
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(encoded)
        result["gate_lifecycle_diagnostics"][profile] = {
            "status": "diagnostic_only", "source_status": observations["source_status"],
            "marker_lines_observed": observations["marker_lines_observed"],
            "unscanned_bytes": observations["unscanned_bytes"],
            "path": str(target.relative_to(output)), "bytes": len(encoded)}
    # Preserve the actual bounded population measurement as a small standalone
    # artifact as well as in its scrubbed native log. Never infer it from counts.
    native_log = build / "gametest-world" / "logs" / "latest.log"
    if native_log.is_file() and native_log.stat().st_size <= 16 * 1024 * 1024:
        for line in native_log.read_text(encoding="utf-8", errors="replace").splitlines():
            if "HG_POPULATION_BENCH " not in line:
                continue
            try:
                benchmark = json.loads(line.split("HG_POPULATION_BENCH ", 1)[1])
            except (ValueError, IndexError):
                continue
            if benchmark.get("schema") == 1 and benchmark.get("fixture") == "native_phase3_population":
                result["population_benchmark"] = benchmark
                (output / "population-benchmark.json").write_text(
                    json.dumps({"commit": result["commit"], **benchmark}, indent=2) + "\n", encoding="utf-8")
    text = json.dumps(result, indent=2) + "\n"
    (output / "result.json").write_text(text, encoding="utf-8")
    if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(summary, "a", encoding="utf-8") as stream:
            stream.write("### Hunter powers verification\n```json\n" + text + "```\n")
            stream.write("Rendered-client evidence is in the separate required job. Physical input, subjective visuals and the user's Windows graphics remain separate playtests.\n")
    print(text)
    return result


if __name__ == "__main__":
    collect(Path(__file__).resolve().parents[1])
