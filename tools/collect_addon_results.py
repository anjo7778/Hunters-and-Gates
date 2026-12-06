"""Collect bounded, scrubbed addon test evidence without worlds or dependency JARs."""
from __future__ import annotations

import hashlib
import heapq
import json
import os
from pathlib import Path
import re
import shutil
import stat
import uuid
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
NATIVE_WEAPON_CONTRACT_LIMITS = {
    "manifest_bytes": 16 * 1024, "file_bytes": 128 * 1024,
    "files": 64, "native_rows_per_file": 128,
}
TREASURY_DIAGNOSTIC_NAME = re.compile(
    r"(?:full|without-society|city|modern|other)-treasury-(?:npc|player)-"
    r"(?:failure|[a-z0-9_]{1,128}-attribution)\.json\Z")
TREASURY_DIAGNOSTIC_LIMITS = {"files": 68, "file_bytes": 512 * 1024,
                              "total_bytes": 34 * 1024 * 1024}
FIXTURE_FAILURE_NAME = re.compile(
    r"(?:full|without-society|city|modern|other)-native-fixture-"
    r"(?:arsenal_mastery|native_redgate)-failure\.json\Z")
FIXTURE_FAILURE_LIMITS = {"files": 10, "file_bytes": 128 * 1024,
                          "total_bytes": 1280 * 1024}
FIXTURE_FAILURE_LOG_LIMITS = {"scan_bytes": 128 * 1024 * 1024, "line_bytes": 16 * 1024,
                              "retained_bytes": 256 * 1024, "context_lines": 32}


def retain_treasury_observations(build: Path, destination: Path,
                                 source_commit: str | None) -> dict:
    """Keep bounded original damage sidecars; they never replace native XML."""
    return _retain_diagnostic_sidecars(build, destination, source_commit,
                                       TREASURY_DIAGNOSTIC_NAME, TREASURY_DIAGNOSTIC_LIMITS,
                                       "native_treasury_diagnostic_retention_v1")


def _retain_diagnostic_sidecars(build: Path, destination: Path, source_commit: str | None,
                               name_pattern: re.Pattern, limits: dict[str, int], kind: str) -> dict:
    source = build / "modern-native-evidence"
    destination.mkdir(parents=True, exist_ok=True)
    report = {"schema": 1, "kind": kind,
              "scope": "OBSERVATION_ONLY_NO_ACCEPTANCE", "source_commit": source_commit,
              "source_directory": str(source), "limits": dict(limits),
              "retained": {}, "unavailable": {}, "retained_bytes": 0,
              "source_status": "missing_or_linked"}
    if source.is_dir() and not source.is_symlink():
        report["source_status"] = "present"
        for path in sorted(source.iterdir()):
            if not name_pattern.fullmatch(path.name):
                continue
            reason = None
            if path.is_symlink() or not path.is_file():
                reason = "linked_or_not_regular"
            elif len(report["retained"]) >= limits["files"]:
                reason = "file_count_bound"
            elif path.stat().st_size > limits["file_bytes"]:
                reason = "file_byte_bound"
            if reason:
                report["unavailable"][path.name] = reason
                continue
            with path.open("rb") as stream:
                data = stream.read(limits["file_bytes"] + 1)
            if (len(data) > limits["file_bytes"]
                    or report["retained_bytes"] + len(data) > limits["total_bytes"]):
                report["unavailable"][path.name] = "byte_bound"
                continue
            target = destination / path.name
            if target.is_symlink() or target.exists() and (not target.is_file()
                    or target.stat().st_size != len(data) or target.read_bytes() != data):
                report["unavailable"][path.name] = "conflicting_existing_destination"
                continue
            target.write_bytes(data)
            item = {"bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}
            try:
                stamp = json.loads(data)
                item["observed_source_commit"] = stamp.get("source_commit")
                item["source_matches"] = stamp.get("source_commit") == source_commit
            except (ValueError, AttributeError):
                item["source_matches"] = False
                item["json_status"] = "unreadable_original_diagnostic"
            report["retained"][path.name] = item
            report["retained_bytes"] += len(data)
    (destination / "retention.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    return report


def retain_native_fixture_failures(build: Path, destination: Path,
                                    source_commit: str | None) -> dict:
    """Preserve original failure rows and native exception context without accepting a case."""
    report = _retain_diagnostic_sidecars(build, destination, source_commit,
                                         FIXTURE_FAILURE_NAME, FIXTURE_FAILURE_LIMITS,
                                         "native_fixture_failure_retention_v1")
    report["logs"] = {}
    report["run_manifests"] = {}
    for profile, directory in (("full", "gametest-world"), ("without-society", "gametest-without-society")):
        world = build / directory
        report["logs"][profile] = _retain_native_failure_context(
            world / "logs/latest.log", destination / (profile + "-native-failure-context.log"))
        manifest = world / "native-weapon-contract-run.json"
        item = {"status": "unavailable"}
        if manifest.is_symlink() or world.is_symlink():
            item["reason"] = "linked_source"
        elif manifest.is_file() and manifest.stat().st_size <= 16 * 1024:
            with manifest.open("rb") as stream:
                data = stream.read(16 * 1024 + 1)
            if len(data) <= 16 * 1024:
                target = destination / (profile + "-run-manifest.json")
                if target.is_symlink() or target.exists() and (not target.is_file()
                        or target.stat().st_size != len(data) or target.read_bytes() != data):
                    item["reason"] = "conflicting_existing_destination"
                else:
                    target.write_bytes(data)
                    item = {"status": "retained", "bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}
                    try:
                        stamp = json.loads(data)
                        item["observed_source_commit"] = stamp.get("source_commit")
                        item["source_matches"] = stamp.get("source_commit") == source_commit
                    except (ValueError, AttributeError):
                        item["source_matches"] = False
            else:
                item["reason"] = "manifest_byte_bound"
        else:
            item["reason"] = "missing_nonregular_or_oversized"
        report["run_manifests"][profile] = item
    (destination / "retention.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    return report


def _retain_native_failure_context(source: Path, destination: Path) -> dict:
    limits = FIXTURE_FAILURE_LOG_LIMITS
    report = {"source": str(source), "scope": "OBSERVATION_ONLY_NO_ACCEPTANCE", "limits": dict(limits),
              "status": "unavailable", "scanned_bytes": 0, "matched_lines": 0, "retained_bytes": 0,
              "oversized_lines_dropped": 0, "capacity_lines_dropped": 0,
              "partial_line_dropped": False, "scan_limit_reached": False}
    if source.is_symlink() or source.parent.is_symlink() or source.parent.parent.is_symlink() or not source.is_file():
        return report
    report["status"] = "scanned"
    report["source_bytes"] = source.stat().st_size
    retained = []
    remaining = 0
    with source.open("rb") as stream:
        while report["scanned_bytes"] < limits["scan_bytes"]:
            size = min(limits["line_bytes"] + 1, limits["scan_bytes"] - report["scanned_bytes"])
            line = stream.readline(size)
            if not line:
                break
            report["scanned_bytes"] += len(line)
            complete = line.endswith(b"\n") or report["scanned_bytes"] >= report["source_bytes"]
            oversized = len(line) > limits["line_bytes"]
            matched = (b"Contributed ability " in line and b" failed" in line
                       or b"HG_NATIVE_FAILURE_OBSERVATION " in line)
            while not complete and report["scanned_bytes"] < limits["scan_bytes"]:
                tail = stream.readline(min(limits["line_bytes"] + 1, limits["scan_bytes"] - report["scanned_bytes"]))
                if not tail:
                    complete = True
                    break
                oversized = True
                report["scanned_bytes"] += len(tail)
                complete = tail.endswith(b"\n") or report["scanned_bytes"] >= report["source_bytes"]
            if not complete:
                report["partial_line_dropped"] = True
                break
            if matched:
                report["matched_lines"] += 1
                remaining = limits["context_lines"] + 1
            if remaining:
                remaining -= 1
                if oversized:
                    report["oversized_lines_dropped"] += 1
                elif report["retained_bytes"] + len(line) > limits["retained_bytes"]:
                    report["capacity_lines_dropped"] += 1
                else:
                    retained.append(line)
                    report["retained_bytes"] += len(line)
    report["scan_limit_reached"] = report["scanned_bytes"] < report["source_bytes"]
    report["context_lines_unavailable"] = remaining
    if retained:
        data = b"".join(retained)
        if destination.is_symlink() or destination.exists() and (not destination.is_file()
                or destination.stat().st_size != len(data) or destination.read_bytes() != data):
            report["status"] = "conflicting_existing_destination"
        else:
            destination.write_bytes(data)
            report["status"] = "retained"
            report["sha256"] = hashlib.sha256(data).hexdigest()
    return report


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


def _retain_native_contract_json(source: Path, target: Path, limit: int) -> tuple[dict | None, dict]:
    """Copy bounded original bytes, including malformed evidence, without normalization."""
    record = {"source": str(source), "source_bytes": None, "retained_bytes": 0,
              "retained_file": None, "sha256": None, "errors": []}
    try:
        before = source.lstat()
        record["source_bytes"] = before.st_size
        if not stat.S_ISREG(before.st_mode):
            record["errors"].append("not_a_regular_file")
            return None, record
        if before.st_size > limit:
            record["errors"].append("file_size_limit_exceeded")
            return None, record
        with source.open("rb") as stream:
            raw = stream.read(limit + 1)
        if len(raw) > limit:
            record["errors"].append("file_size_limit_exceeded_during_read")
            return None, record
        after = source.lstat()
        if ((before.st_ino, before.st_size, before.st_mtime_ns)
                != (after.st_ino, after.st_size, after.st_mtime_ns) or len(raw) != before.st_size):
            record["errors"].append("source_changed_during_read")
    except FileNotFoundError:
        record["errors"].append("missing")
        return None, record
    except OSError as error:
        record["errors"].append("read_failed:" + type(error).__name__)
        return None, record
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(raw)
    record.update(retained_file=target.name, retained_bytes=len(raw),
                  sha256=hashlib.sha256(raw).hexdigest())
    try:
        data = json.loads(raw.decode("utf-8"))
    except (UnicodeError, ValueError, RecursionError) as error:
        record["errors"].append("invalid_json:" + type(error).__name__)
        return None, record
    if not isinstance(data, dict):
        record["errors"].append("json_root_is_not_an_object")
        return None, record
    return data, record


def retain_native_weapon_contracts(build: Path, destination: Path,
                                    source_commit: str | None) -> dict:
    """Retain test-owned receipts; original GameTest XML alone determines test outcomes."""
    limits = dict(NATIVE_WEAPON_CONTRACT_LIMITS)
    output = destination / "native-weapon-contracts"
    output.mkdir(parents=True, exist_ok=True)
    profiles = {}
    for profile, folder in (("full", "gametest-world"), ("without-society", "gametest-without-society")):
        run = build / folder
        target = output / profile
        # Remove only this collector's prior outputs, even if the new run never emitted evidence.
        if target.is_symlink() or target.is_file():
            target.unlink()
        elif target.exists():
            shutil.rmtree(target)
        target.mkdir()
        index = {"schema": 1, "kind": "native_weapon_contract_retention_v1",
                 "scope": "Original diagnostic receipts; not an acceptance verdict or XML replacement",
                 "profile": profile, "expected_source_commit": source_commit, "limits": limits,
                 "manifest": None, "receipt_directory_present": False,
                 "directory_enumeration_complete": False,
                 "files_seen": 0, "files_retained": 0, "overflow_files": 0,
                 "ignored_entries": 0, "receipts": [], "errors": []}
        manifest = None
        if run.is_symlink():
            index["errors"].append("run_directory_is_linked")
        else:
            manifest, metadata = _retain_native_contract_json(
                run / "native-weapon-contract-run.json", target / "native-weapon-contract-run.json",
                limits["manifest_bytes"])
            index["manifest"] = metadata
            if manifest is not None:
                errors = metadata["errors"]
                if type(manifest.get("schema")) is not int or manifest["schema"] != 1:
                    errors.append("unsupported_manifest_schema")
                if manifest.get("kind") != "native_weapon_contract_run_v1":
                    errors.append("unsupported_manifest_kind")
                if not isinstance(manifest.get("source_commit"), str) or not re.fullmatch(
                        r"[0-9a-fA-F]{40}", manifest["source_commit"]):
                    errors.append("source_commit_unavailable")
                if not source_commit:
                    errors.append("expected_source_commit_unavailable")
                elif manifest.get("source_commit") != source_commit:
                    errors.append("source_commit_mismatch")
                for field in ("runtime_profile", "generated_at"):
                    if not isinstance(manifest.get(field), str) or not manifest[field]:
                        errors.append(field + "_missing")
                try:
                    uuid.UUID(manifest["run_nonce"])
                except (KeyError, TypeError, ValueError, AttributeError):
                    errors.append("run_nonce_invalid")
                for field, environment in (("ci_run_id", "GITHUB_RUN_ID"),
                                           ("ci_run_attempt", "GITHUB_RUN_ATTEMPT"),
                                           ("ci_job", "GITHUB_JOB")):
                    expected = os.environ.get(environment)
                    if expected is not None and manifest.get(field) != expected:
                        errors.append(field + "_mismatch")
            directory = run / "native-weapon-contracts"
            if directory.is_symlink():
                index["errors"].append("receipt_directory_is_linked")
            elif not directory.is_dir():
                index["errors"].append("receipt_directory_missing")
            else:
                index["receipt_directory_present"] = True

                def candidates():
                    with os.scandir(directory) as entries:
                        for entry in entries:
                            if entry.name.endswith(".json"):
                                index["files_seen"] += 1
                                yield Path(entry.path)
                            else:
                                index["ignored_entries"] += 1

                try:
                    selected = heapq.nsmallest(limits["files"], candidates(), key=lambda p: p.name)
                    index["directory_enumeration_complete"] = True
                except OSError as error:
                    selected = []
                    index["errors"].append("directory_read_failed:" + type(error).__name__)
                index["overflow_files"] = max(0, index["files_seen"] - limits["files"])
                if index["overflow_files"]:
                    index["errors"].append("file_count_limit_exceeded")
                for path in selected:
                    receipt, record = _retain_native_contract_json(
                        path, target / "receipts" / path.name, limits["file_bytes"])
                    if record["retained_file"]:
                        record["retained_file"] = "receipts/" + record["retained_file"]
                        index["files_retained"] += 1
                    if receipt is not None:
                        errors = record["errors"]
                        if type(receipt.get("schema")) is not int or receipt["schema"] != 1:
                            errors.append("unsupported_receipt_schema")
                        if receipt.get("kind") != "native_weapon_contract_case_v1":
                            errors.append("unsupported_receipt_kind")
                        if manifest is None or index["manifest"]["errors"]:
                            errors.append("run_manifest_invalid")
                        for field in ("source_commit", "runtime_profile", "run_nonce"):
                            if manifest is None or receipt.get(field) != manifest.get(field):
                                errors.append(field + "_mismatch")
                        if receipt.get("source_commit") != source_commit:
                            errors.append("expected_source_commit_mismatch")
                        rows = receipt.get("native_rows")
                        record["native_rows"] = len(rows) if isinstance(rows, list) else None
                        if not isinstance(rows, list) or any(not isinstance(row, dict) for row in rows):
                            errors.append("native_rows_invalid")
                        elif len(rows) > limits["native_rows_per_file"]:
                            errors.append("native_row_limit_exceeded")
                        for field in ("test_name", "item", "role", "scenario", "status"):
                            value = receipt.get(field)
                            record[field] = value[:256] if isinstance(value, str) else None
                        assessment = receipt.get("assessment")
                        verdict = assessment.get("verdict") if isinstance(assessment, dict) else None
                        record["original_assessment_verdict"] = verdict[:256] if isinstance(verdict, str) else None
                        if not record["scenario"]:
                            errors.append("scenario_missing")
                        if receipt.get("status") not in ("native_assertions_completed", "native_failure"):
                            errors.append("unknown_native_receipt_status")
                    index["receipts"].append(record)
        (target / "index.json").write_text(json.dumps(index, indent=2) + "\n", encoding="utf-8")
        profiles[profile] = index
    result = {"schema": 1, "kind": "native_weapon_contract_retention_v1",
              "scope": "Diagnostic preservation only; original native XML remains authoritative",
              "expected_source_commit": source_commit, "profiles": profiles}
    (output / "retention.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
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
    retain_native_weapon_contracts(build, output, result["commit"])
    retain_treasury_observations(build, output / "native-treasury-observations", result["commit"])
    retain_native_fixture_failures(build, output / "native-fixture-observations", result["commit"])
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
