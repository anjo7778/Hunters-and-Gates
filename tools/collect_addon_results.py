"""Collect bounded, scrubbed addon test evidence without worlds or dependency JARs."""
from __future__ import annotations

import json
import hashlib
import os
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from compatibility import scrub
from family_evidence import catalog_at, catalog_hash_at, verify_gameplay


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


def collect_workshop_fuel_diagnostic(run: Path, output: Path) -> dict:
    """Retain the bounded original operands independently of native log size.

    This is a diagnostic receipt, never a substitute for native XML or an
    acceptance validator. Keep its exact bytes so the artifact can be checked
    against the original fixture's receipt.
    """
    output.mkdir(parents=True, exist_ok=True)
    name = "native-workshop-fuel-diagnostic.json"
    source, target = run / name, output / name
    target.unlink(missing_ok=True)
    result = {"schema": 1, "status": "diagnostic_only",
              "source_commit": os.environ.get("EXACT_SOURCE") or os.environ.get("GITHUB_SHA"),
              "original_receipts": {}, "unavailable": {}}
    if not source.is_file() or source.is_symlink():
        result["unavailable"][name] = "missing_or_linked"
    else:
        with source.open("rb") as stream:
            data = stream.read(64 * 1024 + 1)
        if len(data) > 64 * 1024:
            result["unavailable"][name] = "exceeds_64_KiB_diagnostic_bound"
        else:
            target.write_bytes(data)
            result["original_receipts"][name] = {
                "bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}
    (output / "diagnostics.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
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
    # A large full-suite log must not hide the exact operands of a failed
    # paid-weapon case. The native observer writes at most 32 snapshots for
    # each failed case, independently of the broad log's retention threshold.
    for profile in ("gametest-world", "gametest-without-society"):
        receipts = sorted((build / profile / "native-weapon-funds").glob("*.json"))
        files.extend(path for path in receipts[:16] if path.stat().st_size <= 256 * 1024)
        collect_workshop_fuel_diagnostic(build / profile, output / profile / "native-workshop-fuel")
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
