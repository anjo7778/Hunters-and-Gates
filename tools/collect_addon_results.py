"""Collect bounded, scrubbed addon test evidence without worlds or dependency JARs."""
from __future__ import annotations

import hashlib
import json
import os
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from compatibility import scrub
from family_evidence import catalog_at, catalog_hash_at, verify_gameplay


WEAPON_FUNDS_MARKERS = (b"HG_NATIVE_WEAPON_FUNDS ", b"HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE ")
WEAPON_FUNDS_LIMITS = {"scan_bytes": 128 * 1024 * 1024, "line_bytes": 32768,
                       "retained_bytes": 256 * 1024, "retained_lines": 64}
ARTIFACT_WALLET_MARKERS = (
    b"HG_NATIVE_ARTIFACT_WALLET ", b"HG_NATIVE_ARTIFACT_WALLET_OBSERVER_FAILURE ",
    b"HG_NATIVE_ARTIFACT_WALLET_SUMMARY ", b"HG_NATIVE_ARTIFACT_WALLET_CONTROL ",
)
ARTIFACT_WALLET_LIMITS = {"scan_bytes": 128 * 1024 * 1024, "line_bytes": 32768,
                          "retained_bytes": 8 * 1024 * 1024, "retained_lines": 256}


def retain_native_observations(source: Path, destination: Path, *,
                               markers: tuple[bytes, ...], limits: dict[str, int]) -> dict:
    """Retain original complete marker lines within explicit diagnostic bounds."""
    limits = dict(limits)
    report = {"source": str(source), "source_present": source.is_file(),
              "limits": limits, "source_bytes": 0, "scanned_bytes": 0,
              "matched_lines": 0, "retained_lines": 0, "retained_bytes": 0,
              "oversized_matches_dropped": 0, "capacity_matches_dropped": 0,
              "partial_line_dropped": False, "scan_limit_reached": False}
    if not source.is_file():
        return report
    report["source_bytes"] = source.stat().st_size
    retained = []
    with source.open("rb") as stream:
        while report["scanned_bytes"] < min(report["source_bytes"], limits["scan_bytes"]):
            size = min(limits["line_bytes"] + 1, limits["scan_bytes"] - report["scanned_bytes"])
            line = stream.readline(size)
            if not line:
                break
            report["scanned_bytes"] += len(line)
            matched = any(marker in line for marker in markers)
            oversized = len(line) > limits["line_bytes"]
            complete = line.endswith(b"\n") or report["scanned_bytes"] >= report["source_bytes"]
            while not complete and report["scanned_bytes"] < limits["scan_bytes"]:
                size = min(limits["line_bytes"] + 1, limits["scan_bytes"] - report["scanned_bytes"])
                rest = stream.readline(size)
                if not rest:
                    complete = True
                    break
                oversized = True
                report["scanned_bytes"] += len(rest)
                complete = rest.endswith(b"\n") or report["scanned_bytes"] >= report["source_bytes"]
            if not complete:
                report["partial_line_dropped"] = True
                break
            if not matched:
                continue
            report["matched_lines"] += 1
            if oversized:
                report["oversized_matches_dropped"] += 1
            elif (report["retained_lines"] >= limits["retained_lines"]
                  or report["retained_bytes"] + len(line) > limits["retained_bytes"]):
                report["capacity_matches_dropped"] += 1
            else:
                retained.append(line)
                report["retained_lines"] += 1
                report["retained_bytes"] += len(line)
    report["scan_limit_reached"] = report["scanned_bytes"] < report["source_bytes"]
    if retained:
        destination.write_bytes(b"".join(retained))
    return report


def retain_weapon_funds(source: Path, destination: Path) -> dict:
    """Keep the original modern weapon markers, capacities and report shape."""
    return retain_native_observations(source, destination,
                                      markers=WEAPON_FUNDS_MARKERS, limits=WEAPON_FUNDS_LIMITS)


def retain_artifact_wallet_observations(build: Path, destination: Path,
                                        source_commit: str | None) -> dict:
    """Preserve passive wallet evidence without changing any acceptance result."""
    destination.mkdir(parents=True, exist_ok=True)
    profiles = {}
    for profile, folder in (("full", "gametest-world"), ("without-society", "gametest-without-society")):
        target = destination / (profile + "-artifact-wallet-observations.log")
        # A missing current log must not leave an older observation file behind.
        target.unlink(missing_ok=True)
        report = retain_native_observations(build / folder / "logs/latest.log", target,
                                             markers=ARTIFACT_WALLET_MARKERS, limits=ARTIFACT_WALLET_LIMITS)
        report["retained_file"] = target.name if target.is_file() else None
        report["retained_sha256"] = hashlib.sha256(target.read_bytes()).hexdigest() if target.is_file() else None
        profiles[profile] = report
    result = {
        "kind": "bounded_native_artifact_wallet_log_retention_v1",
        "scope": "Observability only; native test, ownership and gold assertions remain authoritative",
        "source_commit": source_commit,
        "markers": [marker.decode("ascii") for marker in ARTIFACT_WALLET_MARKERS],
        "profiles": profiles,
    }
    (destination / "artifact-wallet-retention.json").write_text(
        json.dumps(result, indent=2) + "\n", encoding="utf-8")
    return result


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
    for directory, pattern in [("logs", "*.log"), ("crash-reports", "*.txt")]:
        files.extend((build / "gametest-world" / directory).glob(pattern))
        files.extend((build / "gametest-without-society" / directory).glob(pattern))
    for source in files:
        if source.stat().st_size <= 16 * 1024 * 1024:
            relative = source.relative_to(build)
            target = output / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(scrub(source.read_text(encoding="utf-8", errors="replace")), encoding="utf-8")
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
    retain_artifact_wallet_observations(build, output / "native-observations", result["commit"])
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
