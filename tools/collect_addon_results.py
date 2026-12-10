"""Collect bounded, scrubbed addon test evidence without worlds or dependency JARs."""
from __future__ import annotations

import json
import os
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from compatibility import scrub
from family_evidence import catalog_at, catalog_hash_at, verify_gameplay
from phase8_simulation_evidence import from_files as phase8_baseline
from retain_native_observations import LIMITS as NATIVE_OBSERVATION_LIMITS, retain as retain_native_observations


SOCIETY_SOURCE = Path("addon/src/main/java/com/huntersandgates/society/SocietyServices.java")
SOCIETY_TESTS = {
    "services": "NativeSocietyServicesGameTests", "portal": "NativeSocietyPortalGameTests",
    "city_food_supply": "NativeSocietyCityFoodPilotGameTests",
    "life": "NativeSocietyLifeGameTests", "lineage": "NativeSocietyLineageGameTests",
    "civic": "NativeSocietyCivicGameTests", "commerce": "NativeSocietyCommerceGameTests",
    "guild": "NativeSocietyGuildGameTests", "wire": "SocietyWireGameTests",
    "tournament": "NativeSocietyTournamentGameTests",
    "tournament_sponsorship": "NativeSocietyTournamentSponsorshipGameTests",
    "tournament_suppression": "TournamentSuppressionGameTests",
    "monster_intelligence": "NativeMonsterIntelligenceGameTests",
    "monster_intelligence_adapters": "NativeSlrIntelligenceGameTests",
    "monster_intelligence_summons": "NativeOwnedSummonIntelligenceGameTests",
    "monster_intelligence_hunters": "NativeSocietyHunterIntelligenceGameTests",
    "monster_intelligence_dungeons": "NativeDungeonIntelligenceGameTests",
    "monster_intelligence_continuity": "NativeSocietyContinuityIntelligenceGameTests",
    "monster_intelligence_budget": "NativeBudgetIntelligenceGameTests",
    "monster_intelligence_dormant": "NativeDormantIntelligenceGameTests",
    "monster_intelligence_perception": "NativePerceptionIntelligenceGameTests",
    "monster_intelligence_lifecycle": "NativeLifecycleIntelligenceGameTests",
}
INTELLIGENCE_DOMAINS = ("monster_intelligence", "monster_intelligence_adapters", "monster_intelligence_summons",
                        "monster_intelligence_dungeons", "monster_intelligence_budget", "monster_intelligence_dormant",
                        "monster_intelligence_perception", "monster_intelligence_lifecycle")
INTELLIGENCE_BENCHMARK_MARKER = "HG_INTELLIGENCE_BENCH "
# XML and incidental diagnostics retain their existing whole-file limit. The
# two benchmark-source logs are scanned and retained completely, one line at a
# time, within the existing finite native-observation scan ceiling.
MAX_REPORT_BYTES = 16 * 1024 * 1024
MAX_BENCHMARK_LOG_BYTES = NATIVE_OBSERVATION_LIMITS["scan_bytes"]
MAX_BENCHMARK_PAYLOAD_BYTES = 64 * 1024
_UNFINISHED_SECRET = re.compile(
    r"(?i)(?:authorization|access_token|refresh_token|password|secret|api[_-]?key)\s*(?:[=:]\s*)?$")
_INTELLIGENCE_PAIRS = {(sophistication, retention)
                       for sophistication in ("BASIC", "ADVANCED", "REALISTIC", "EXTREME")
                       for retention in ("ENCOUNTER", "SHORT_TERM", "LONG_TERM", "LIFETIME")}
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
            if path.stat().st_size > MAX_REPORT_BYTES:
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


def validate_intelligence_benchmark(benchmark: object) -> list[str]:
    """Validate measured workload identity, complete presets and bounded work, not CPU speed."""
    errors = []
    if not isinstance(benchmark, dict):
        return ["Benchmark must be an object"]
    expected = {"schema": 1, "fixture": "native_monster_intelligence", "active_bodies": 16,
                "stored_fixture_identities": 2048, "target_invulnerable": True,
                "stored_records_join_world": False}
    for key, value in expected.items():
        if type(benchmark.get(key)) is not type(value) or benchmark[key] != value:
            errors.append("Invalid benchmark " + key)
    samples = benchmark.get("samples")
    if not isinstance(samples, list) or len(samples) != 16:
        return errors + ["Exactly 16 measured configuration pairs are required"]
    pairs = []
    for index, row in enumerate(samples):
        prefix = "Sample " + str(index) + ": "
        if not isinstance(row, dict):
            errors.append(prefix + "expected an object")
            continue
        pair = (row.get("sophistication"), row.get("retention"))
        if all(isinstance(value, str) for value in pair):
            pairs.append(pair)
        else:
            errors.append(prefix + "invalid configuration pair")
        bounds = {"sample_ticks": (38, 42), "decision_budget": (4, 4), "max_decisions": (1, 4),
                  "max_deferred": (1, None), "served_bodies": (16, 16),
                  "max_first_service_ticks": (0, None), "stored_identities": (2048, 2048),
                  "encoded_mind_bytes": (1, 32_000_000), "native_nbt_bytes": (1, None),
                  "serialization_nanos": (1, None), "process_heap_used_bytes": (1, None)}
        for key, (minimum, maximum) in bounds.items():
            value = row.get(key)
            if type(value) is not int or value < minimum or maximum is not None and value > maximum:
                errors.append(prefix + "invalid " + key)
        first, ticks = row.get("max_first_service_ticks"), row.get("sample_ticks")
        if type(first) is int and type(ticks) is int and first > ticks:
            errors.append(prefix + "a body was not served within its measured window")
        encoded, native = row.get("encoded_mind_bytes"), row.get("native_nbt_bytes")
        if type(encoded) is int and type(native) is int and native < encoded:
            errors.append(prefix + "native NBT cannot omit encoded mind payloads")
        for name in ("server_tick_nanos", "cognition_tick_nanos"):
            timing = row.get(name)
            if (not isinstance(timing, dict) or set(timing) != {"mean", "p95", "max"}
                    or any(type(value) is not int or value <= 0 for value in timing.values())):
                errors.append(prefix + "invalid " + name)
            elif timing["mean"] > timing["max"] or timing["p95"] > timing["max"]:
                errors.append(prefix + "inconsistent " + name)
    if len(pairs) != 16 or set(pairs) != _INTELLIGENCE_PAIRS:
        errors.append("Each sophistication and retention pair must appear exactly once")
    return errors


def _benchmark_log_lines(path: Path):
    """Read the complete bounded source; neither prefixes nor tails certify it."""
    before = path.stat()
    if before.st_size > MAX_BENCHMARK_LOG_BYTES:
        raise ValueError("oversized native benchmark log")
    scanned = 0
    with path.open("rb") as stream:
        while raw := stream.readline(MAX_BENCHMARK_LOG_BYTES + 1 - scanned):
            scanned += len(raw)
            if scanned > MAX_BENCHMARK_LOG_BYTES:
                raise ValueError("oversized native benchmark log")
            yield raw.decode("utf-8", errors="replace")
    after = path.stat()
    identity = lambda value: (value.st_dev, value.st_ino, value.st_size, value.st_mtime_ns)
    if identity(before) != identity(after) or scanned != before.st_size:
        raise ValueError("native benchmark log changed during read")


def _retain_benchmark_log(source: Path, target: Path) -> None:
    """Retain the complete scrubbed source for packaging's independent re-read."""
    target.parent.mkdir(parents=True, exist_ok=True)
    pending = ""
    written = 0
    temporary = target.with_suffix(target.suffix + ".tmp")
    try:
        with temporary.open("w", encoding="utf-8", newline="") as output:
            for line in _benchmark_log_lines(source):
                text = scrub(pending + line)
                # scrub() permits whitespace, including newlines, around a
                # secret delimiter. Preserve that protection across reads.
                unfinished = _UNFINISHED_SECRET.search(text)
                pending = text[unfinished.start():] if unfinished else ""
                if len(pending.encode("utf-8")) > MAX_BENCHMARK_PAYLOAD_BYTES:
                    raise ValueError("oversized unfinished log credential")
                clean = text[:unfinished.start()] if unfinished else text
                written += len(clean.encode("utf-8"))
                if written > MAX_BENCHMARK_LOG_BYTES:
                    raise ValueError("oversized retained native benchmark log")
                output.write(clean)
            clean = scrub(pending)
            written += len(clean.encode("utf-8"))
            if written > MAX_BENCHMARK_LOG_BYTES:
                raise ValueError("oversized retained native benchmark log")
            output.write(clean)
        temporary.replace(target)
    except (OSError, ValueError):
        temporary.unlink(missing_ok=True)
        target.unlink(missing_ok=True)  # A failed copy cannot leave prior successful evidence.
        raise


def _intelligence_benchmark(files: list[Path]) -> dict:
    measurements = []
    errors = []
    for path in sorted({report.parent / "logs/latest.log" for report in files}):
        try:
            for line in _benchmark_log_lines(path):
                if INTELLIGENCE_BENCHMARK_MARKER not in line:
                    continue
                payload = line.split(INTELLIGENCE_BENCHMARK_MARKER, 1)[1].rstrip("\r\n")
                if len(payload.encode("utf-8")) > MAX_BENCHMARK_PAYLOAD_BYTES:
                    raise ValueError("oversized intelligence benchmark")
                measurements.append(json.loads(payload))
                if len(measurements) > 1:
                    break  # Already invalid; retain no unbounded list of duplicates.
        except (OSError, ValueError) as error:
            errors.append("Cannot read native intelligence benchmark: " + type(error).__name__)
    if len(measurements) != 1:
        errors.append("Exactly one native intelligence benchmark is required per profile")
    if len(measurements) == 1:
        errors.extend(validate_intelligence_benchmark(measurements[0]))
    return {"status": "fail" if errors else "pass", "errors": errors,
            "measurement": measurements[0] if len(measurements) == 1 and not errors else None}


def intelligence_benchmarks(native: list[Path], without_society: list[Path]) -> dict:
    profiles = {"full": _intelligence_benchmark(native),
                "without_optional_society": _intelligence_benchmark(without_society)}
    return {"schema": 1, "status": "pass" if all(value["status"] == "pass" for value in profiles.values()) else "fail",
            "profiles": profiles}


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
    intelligence = _society_domain(
        [method for domain in INTELLIGENCE_DOMAINS for method in expected[domain]], absent, absent_invalid)
    benchmarks = intelligence_benchmarks(native, without_society)
    return {"schema": 1, "status": "pass" if all(d["status"] == "pass" for d in [*domains.values(), common, suppression, intelligence, benchmarks]) else "fail",
            "native_expected": sum(len(methods) for methods in expected.values()),
            "native_passed": sum(domain["passed"] for domain in domains.values()),
            "domains": domains, "without_optional_society": common,
            "tournament_suppression_without_optional_society": suppression,
            "monster_intelligence_without_optional_society": intelligence,
            "monster_intelligence_benchmarks": benchmarks}


def counts(files: list[Path]) -> dict:
    if not files:
        return {"status": "not_run", "tests": 0, "failed": 0, "skipped": 0}
    total = failed = skipped = 0
    invalid = []
    failure_details = []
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
        for case in cases:
            if len(failure_details) >= 16:
                break
            problem = case.find("failure")
            if problem is None:
                problem = case.find("error")
            if problem is None:
                continue
            failure_details.append({
                "test": scrub(case.get("name", ""))[:256],
                "classname": scrub(case.get("classname", ""))[:256],
                "kind": problem.tag,
                "message": scrub(problem.get("message") or "".join(problem.itertext()))[:1500],
            })
    status = "error" if invalid else "fail" if failed else "pass" if total > skipped else "not_run"
    result = {"status": status, "tests": total, "failed": failed, "skipped": skipped}
    if invalid:
        result["invalid_reports"] = invalid
    if failed:
        result["failure_details"] = failure_details
        result["failure_details_omitted"] = failed - len(failure_details)
    return result

def collect(root: Path) -> dict:
    root = root.resolve()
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
        ("growth-journey-evidence", "*.json"),
        ("world/development-journey-evidence", "*.json"),
        ("work-cargo-recovery-evidence", "*/*.json"),
        ("work-cargo-retry-evidence", "*/*.json"),
        ("water-container-readiness-evidence", "*.json"),
        ("water-container-finance-evidence", "*.json"),
        ("native-arrival-evidence", "*.json"),
        ("municipal-journey-evidence", "*.json"),
        ("housing-journey-evidence", "*.json"),
        ("world/development-write-evidence", "*.json"),
        ("world/development-custody-evidence", "*.json"),
        ("world/development-inventory-evidence", "*.json"),
        ("world/development-entry-delay-evidence", "*.json"),
        ("world/copper-development-evidence", "*.json"),
    ]:
        files.extend((build / "gametest-world" / directory).glob(pattern))
        files.extend((build / "gametest-without-society" / directory).glob(pattern))
    benchmarks = result["society_coverage"].get("monster_intelligence_benchmarks", {})
    benchmark_profiles = (("full", "gametest-world"), ("without_optional_society", "gametest-without-society"))
    benchmark_logs = {build / folder / "logs/latest.log" for profile, folder in benchmark_profiles
                      if profile in benchmarks.get("profiles", {})}
    for source in files:
        if source not in benchmark_logs and source.stat().st_size <= MAX_REPORT_BYTES:
            relative = source.relative_to(build)
            target = output / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(scrub(source.read_text(encoding="utf-8", errors="replace")), encoding="utf-8")
    # Keep compact original failure observations even when a complete native
    # log cannot be retained. This separate transcript never
    # supplies or replaces XML, custody receipts, or any acceptance result.
    for profile, folder in (("full", "gametest-world"), ("without-society", "gametest-without-society"),
                            ("npc-aegis", "gametest-npc-aegis-acquisition")):
        retain_native_observations(build / folder / "logs/latest.log", output / "native-observations", profile, root=root)
    # Keep measurements from the two native profiles distinct. Packaging re-reads
    # their copied logs through society_coverage; counts alone cannot certify them.
    for profile, folder in benchmark_profiles:
        report = benchmarks.get("profiles", {}).get(profile)
        if report is None:
            continue  # Incidental logs retain the original 16-MiB policy.
        source = build / folder / "logs/latest.log"
        target = output / folder / "logs/latest.log"
        try:
            _retain_benchmark_log(source, target)
            if report is not None and _intelligence_benchmark([target.parent.parent / "gametest-results.xml"]) != report:
                raise ValueError("retained benchmark differs from the current source measurement")
        except (OSError, ValueError) as error:
            target.unlink(missing_ok=True)
            if report is not None:
                report.update(status="fail", measurement=None)
                report["errors"].append("Cannot retain complete native benchmark log: " + type(error).__name__)
                benchmarks["status"] = "fail"
                result["society_coverage"]["status"] = "fail"
    for profile, report in benchmarks.get("profiles", {}).items():
        target = output / ("intelligence-benchmark-" + profile + ".json")
        if report["status"] == "pass":
            target.write_text(json.dumps({"commit": result["commit"], "profile": profile,
                                          **report["measurement"]}, indent=2) + "\n", encoding="utf-8")
        elif target.is_file():
            target.unlink()  # Do not leave a previous successful measurement for a failed profile.
    # Preserve the actual bounded population measurement as a small standalone
    # artifact as well as in its scrubbed native log. Never infer it from counts.
    native_log = build / "gametest-world" / "logs" / "latest.log"
    if native_log.is_file() and native_log.stat().st_size <= MAX_REPORT_BYTES:
        for line in native_log.read_text(encoding="utf-8", errors="replace").splitlines():
            if "HG_POPULATION_BENCH " not in line:
                continue
            try:
                benchmark = json.loads(line.split("HG_POPULATION_BENCH ", 1)[1])
            except (ValueError, IndexError):
                continue
            if not isinstance(benchmark, dict):
                continue
            if benchmark.get("schema") == 1 and benchmark.get("fixture") == "native_phase3_population":
                result["population_benchmark"] = benchmark
                (output / "population-benchmark.json").write_text(
                    json.dumps({"commit": result["commit"], **benchmark}, indent=2) + "\n", encoding="utf-8")
    # This development-only baseline requires the exact population XML pass,
    # matching source/run markers, current raw XML and bounded valid observations.
    # An unverified report replaces any old summary; it grants no release gate.
    try:
        result["phase8_simulation"] = phase8_baseline(
            native_log, build / "gametest-world" / "gametest-results.xml", result["commit"])
    except (OSError, ValueError, TypeError, ET.ParseError) as error:
        result["phase8_simulation"] = {"schema": 1, "status": "unverified", "error": str(error),
                                       "whole_world_acceptance": False}
    (output / "phase8-simulation-baseline.json").write_text(
        json.dumps(result["phase8_simulation"], indent=2, allow_nan=False) + "\n", encoding="utf-8")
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
