"""Collect bounded addon reports and original fixture JSON, without worlds or JARs."""
from __future__ import annotations

import json
import hashlib
import itertools
import os
from pathlib import Path
import re
import shutil
import stat
import subprocess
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

NATIVE_FIXTURE_FILE_BYTES = 64 * 1024 * 1024
NATIVE_FIXTURE_TOTAL_BYTES = 128 * 1024 * 1024
NATIVE_FIXTURE_FILES = 128
NATIVE_FIXTURE_SCAN_ENTRIES = 1024
NATIVE_FIXTURE_GROUPS = (
    ("work-cargo-recovery-evidence", "*/*.json"),
    ("work-cargo-retry-evidence", "*/*.json"),
    ("housing-journey-evidence", "*.json"),
    ("development-journey-evidence", "*.json"),
    ("world/development-journey-evidence", "*.json"),
    ("world/development-write-evidence", "*.json"),
    ("world/development-custody-evidence", "*.json"),
    ("world/development-inventory-evidence", "*.json"),
    ("world/development-entry-delay-evidence", "*.json"),
    ("world/copper-development-evidence", "*.json"),
    ("native-arrival-evidence", "*.json"),
)


def _linked_under(path: Path, root: Path) -> bool:
    current = root
    for part in ("", *path.relative_to(root).parts):
        current = current / part
        if current.is_symlink():
            return True
    return False


def _source_commit(root: Path) -> str | None:
    try:
        return subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root,
                                       stderr=subprocess.DEVNULL, text=True, timeout=5).strip()
    except (OSError, subprocess.SubprocessError):
        return os.environ.get("GITHUB_SHA")


def retain_native_fixtures(root: Path, output: Path, source_commit: str | None) -> dict:
    """Keep exact diagnostic bytes with independent, finite budgets per profile."""
    destination = output / "original-native-fixtures"
    if _linked_under(destination, root):
        raise ValueError("Original fixture output must not contain a symlink")
    # This collector owns this generated subtree. A rerun must not leave stale
    # originals outside the new manifest or exceed its retention budgets.
    if destination.exists():
        shutil.rmtree(destination)
    destination.mkdir(parents=True)
    report = {"schema": 1, "kind": "bounded_original_native_fixture_retention_v1",
              "scope": "Exact diagnostic JSON only; native assertions remain authoritative",
              "source_commit": source_commit,
              "limits": {"file_bytes": NATIVE_FIXTURE_FILE_BYTES,
                         "profile_bytes": NATIVE_FIXTURE_TOTAL_BYTES, "profile_files": NATIVE_FIXTURE_FILES,
                         "profile_scan_entries": NATIVE_FIXTURE_SCAN_ENTRIES},
              "profiles": {}}
    for profile, folder in (("full", "gametest-world"), ("without-society", "gametest-without-society")):
        source = root / "addon/build" / folder
        retained = {"source": source.relative_to(root).as_posix(), "retained_bytes": 0,
                    "retained_files": 0, "scanned_entries": 0, "discovery_truncated": False,
                    "groups": [], "files": []}
        report["profiles"][profile] = retained

        def scan(directory: Path) -> list[Path]:
            remaining = NATIVE_FIXTURE_SCAN_ENTRIES - retained["scanned_entries"]
            if not remaining:
                retained["discovery_truncated"] = True
                return []
            with os.scandir(directory) as entries:
                paths = [Path(entry.path) for entry in itertools.islice(entries, remaining)]
            retained["scanned_entries"] += len(paths)
            # At the exact cap we conservatively report incomplete discovery;
            # do not enumerate more paths merely to count omitted files.
            if len(paths) == remaining:
                retained["discovery_truncated"] = True
            return sorted(paths)

        for directory, pattern in NATIVE_FIXTURE_GROUPS:
            group = source / directory
            summary = {"directory": directory, "pattern": pattern, "matched_files": 0}
            retained["groups"].append(summary)
            if _linked_under(group, root):
                summary["status"] = "symlink"
                continue
            if not group.is_dir():
                summary["status"] = "missing" if not group.exists() else "not_directory"
                continue
            if retained["scanned_entries"] >= NATIVE_FIXTURE_SCAN_ENTRIES:
                retained["discovery_truncated"] = True
                summary.update(status="scan_limit", omitted_paths="unknown")
                continue
            candidates = []
            try:
                if pattern == "*.json":
                    candidates = [path for path in scan(group) if path.name.endswith(".json")]
                else:
                    # Do not follow a linked cargo run directory during discovery.
                    for child in scan(group):
                        if child.is_symlink():
                            retained["files"].append({"path": child.relative_to(source).as_posix(), "status": "symlink"})
                        elif child.is_dir():
                            candidates.extend(path for path in scan(child) if path.name.endswith(".json"))
                            if retained["discovery_truncated"]:
                                break
            except OSError as error:
                summary.update(status="missing" if isinstance(error, FileNotFoundError) else "read_error", errno=error.errno)
                continue
            summary.update(status="present" if candidates else "missing", matched_files=len(candidates))
            if retained["discovery_truncated"]:
                summary.update(status="scan_limit", omitted_paths="unknown")
            for path in candidates:
                relative = path.relative_to(source)
                entry = {"path": relative.as_posix()}
                retained["files"].append(entry)
                target = destination / profile / relative
                if _linked_under(path, root):
                    entry["status"] = "symlink"
                    continue
                try:
                    before = path.stat()
                    if not stat.S_ISREG(before.st_mode):
                        entry["status"] = "not_regular_file"
                        continue
                    entry["size_bytes"] = before.st_size
                    if before.st_size > NATIVE_FIXTURE_FILE_BYTES:
                        entry["status"] = "oversized"
                        continue
                    if retained["retained_files"] >= NATIVE_FIXTURE_FILES:
                        entry["status"] = "file_count_limit"
                        continue
                    remaining = NATIVE_FIXTURE_TOTAL_BYTES - retained["retained_bytes"]
                    if before.st_size > remaining:
                        entry["status"] = "total_limit"
                        continue
                    target.parent.mkdir(parents=True, exist_ok=True)
                    digest, copied = hashlib.sha256(), 0
                    descriptor = os.open(path, os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0))
                    with os.fdopen(descriptor, "rb") as incoming, target.open("wb") as outgoing:
                        while block := incoming.read(min(1024 * 1024, NATIVE_FIXTURE_FILE_BYTES - copied + 1,
                                                         remaining - copied + 1)):
                            copied += len(block)
                            if copied > NATIVE_FIXTURE_FILE_BYTES:
                                raise ValueError("oversized")
                            if copied > remaining:
                                raise ValueError("total_limit")
                            outgoing.write(block)
                            digest.update(block)
                        after = os.fstat(incoming.fileno())
                    if (before.st_dev, before.st_ino, before.st_size, before.st_mtime_ns) != (
                            after.st_dev, after.st_ino, after.st_size, after.st_mtime_ns) or copied != before.st_size:
                        raise ValueError("source_changed")
                    entry.update(status="retained", sha256=digest.hexdigest())
                    retained["retained_files"] += 1
                    retained["retained_bytes"] += copied
                except FileNotFoundError:
                    entry["status"] = "missing"
                except (OSError, ValueError) as error:
                    entry["status"] = str(error) if isinstance(error, ValueError) else "read_error"
                    if isinstance(error, OSError):
                        entry["errno"] = error.errno
                finally:
                    if entry.get("status") != "retained" and target.exists():
                        target.unlink()
    (destination / "retention.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    return report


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
    originals = retain_native_fixtures(root, output, _source_commit(root))
    result["original_native_fixtures"] = {
        "manifest": "original-native-fixtures/retention.json", "source_commit": originals["source_commit"],
        "profiles": {profile: {key: values[key] for key in ("retained_files", "retained_bytes")}
                     for profile, values in originals["profiles"].items()},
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
        ("world/development-write-evidence", "*.json"),
        ("world/development-custody-evidence", "*.json"),
        ("world/development-inventory-evidence", "*.json"),
        ("world/development-entry-delay-evidence", "*.json"),
        ("world/copper-development-evidence", "*.json"),
    ]:
        files.extend((build / "gametest-world" / directory).glob(pattern))
        files.extend((build / "gametest-without-society" / directory).glob(pattern))
    for source in files:
        if _linked_under(source, root) or not source.is_file():
            continue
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
