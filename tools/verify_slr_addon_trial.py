"""Validate isolated SLR addon trials without weakening the existing acceptance gates."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from audit_slr_addons import CANDIDATES

ROOT = Path(__file__).resolve().parents[1]
PROFILES = {"auras": ("auras",), "hunterlife": ("hunterlife",), "both": ("auras", "hunterlife")}
MAX_EVIDENCE = 32 * 1024 * 1024
# Minecraft's reporter uses the template as classname, and omits Java holder
# class names. The retained original 1016-case XML (artifact 16006152128)
# proves these two specific families of collisions. Preserve every occurrence.
KNOWN_NATIVE_MULTIPLICITY = {
    ("huntersgates:empty", "allsixstagesareearnedthroughauthorednativeoutcomes"): 8,
    ("huntersgates:empty", "allsixstagesareearnedbynativeoutcomesacrossrealencounterwindows"): 3,
}
RUNTIME_LINE = re.compile(r"HG_SLR_ADDON_RUNTIME stage=(\S+) id=(\S+) version=(\S+) sha256=([a-f0-9]{64})(?=\s|$)")


def bounded(path: Path) -> bytes:
    if not path.is_file() or path.is_symlink() or not 0 < path.stat().st_size <= MAX_EVIDENCE:
        raise ValueError("Missing, unsafe or oversized evidence: " + str(path))
    with path.open("rb") as stream:
        data = stream.read(MAX_EVIDENCE + 1)
    if len(data) > MAX_EVIDENCE:
        raise ValueError("Oversized evidence: " + str(path))
    return data


def reviewed_candidates(audit: dict, profile: str) -> list[dict]:
    if (audit.get("schema") != 1 or audit.get("scope") != "isolated-slr-addon-metadata-only"
            or audit.get("managedPackChanged") is not False
            or audit.get("nativeGameplayPassed") is not False
            or audit.get("approvedForRuntime") is not False):
        raise ValueError("Expected exact metadata audit, not a gameplay or release claim")
    items = audit.get("artifacts")
    if not isinstance(items, list) or len(items) != len(CANDIDATES):
        raise ValueError("Audit must identify both candidate archives")
    by_role = {}
    ids = {"minecraft", "neoforge", "huntersgates", "huntersgates_test", "huntersgates_client_test"}
    for item in items:
        role = item.get("role")
        if role not in CANDIDATES or role in by_role:
            raise ValueError("Unknown or duplicate candidate")
        project, file_id, filename, _ = CANDIDATES[role]
        if (item.get("projectID"), item.get("fileID"), item.get("filename")) != (project, file_id, filename):
            raise ValueError("Candidate file identity differs from the selected release")
        if item.get("observationSource") != "official-cdn-observed":
            raise ValueError("Unverified local metadata cannot qualify an official candidate")
        if (not re.fullmatch(r"[a-f0-9]{64}", item.get("sha256", ""))
                or type(item.get("size")) is not int or not 0 < item["size"] <= MAX_EVIDENCE):
            raise ValueError("Invalid observed candidate archive size or hash")
        mod_ids = item.get("modIds")
        if not isinstance(mod_ids, dict) or not 1 <= len(mod_ids) <= 8:
            raise ValueError("Missing or excessive native mod IDs")
        for mod_id, version in mod_ids.items():
            if (not re.fullmatch(r"[a-z][a-z0-9_]{1,63}", mod_id) or mod_id in ids
                    or not isinstance(version, str) or not version):
                raise ValueError("Invalid, duplicate or reserved mod identity")
            ids.add(mod_id)
        by_role[role] = item
    return [by_role[role] for role in PROFILES[profile]]


def directories(items: list[dict], profile: str, presentation: str) -> tuple[str, str]:
    # Identical deterministic directory identity to the Gradle trial.
    digest = hashlib.sha256(":".join(item["sha256"] for item in items).encode("utf-8")).hexdigest()[:24]
    key = profile + "-" + digest
    return ("slr-addon-gametest-" + key,
            ("slr-system-client-" if presentation == "prefer-sls" else "slr-addon-client-") + key)


def expected_ids(items: list[dict]) -> dict:
    return {mod_id: (item, version) for item in items for mod_id, version in item["modIds"].items()}


def version_matches(expected: str, actual: object) -> bool:
    # Some NeoForge archives use a version substitution in their metadata.
    return (isinstance(actual, str) and bool(actual) and "$" not in actual
            and (expected == actual or expected == "${file.jarVersion}"))


def check_runtime_log(log: str, items: list[dict], stages: tuple[str, ...]) -> None:
    expected = expected_ids(items)
    receipts = {}
    for stage, mod_id, version, sha in RUNTIME_LINE.findall(log):
        key = (stage, mod_id)
        if key in receipts or mod_id not in expected or stage not in stages:
            raise ValueError("Unexpected or duplicated SLR runtime log witness")
        item, expected_version = expected[mod_id]
        if sha != item["sha256"] or not version_matches(expected_version, version):
            raise ValueError("Loaded archive hash or version differs from reviewed metadata")
        receipts[key] = True
    if set(receipts) != {(stage, mod_id) for stage in stages for mod_id in expected}:
        raise ValueError("Missing runtime witness for candidate or lifecycle stage")


def check_client(result: dict, items: list[dict], source: str) -> None:
    if (result.get("schema") != 1 or result.get("status") != "passed"
            or result.get("verification_scope") != "full" or result.get("source_commit") != source):
        raise ValueError("Rendered trial is not a successful complete exact-source run")
    actual = result.get("slr_addon_runtime")
    expected = expected_ids(items)
    if not isinstance(actual, dict) or set(actual) != set(expected):
        raise ValueError("Rendered trial does not prove every selected native mod ID")
    for mod_id, (item, version) in expected.items():
        record = actual[mod_id]
        if (record.get("sha256") != item["sha256"] or record.get("filename") != item["filename"]
                or record.get("size") != str(item["size"]) or not version_matches(version, record.get("version"))):
            raise ValueError("Rendered runtime identity differs from the audited archive")


def native_cases(xml: bytes) -> dict:
    root = ET.fromstring(xml)
    if root.tag not in {"testsuite", "testsuites"}:
        raise ValueError("Unrecognized native GameTest report")
    cases = {}
    for case in root.iter("testcase"):
        identity = (case.get("classname"), case.get("name"))
        if not all(identity):
            raise ValueError("Unidentified native case")
        if case.find("failure") is not None or case.find("error") is not None:
            raise ValueError("Native GameTest failure: " + str(identity))
        if case.get("status", "run") not in {"run", "pass", "passed", "skipped", "notrun"}:
            raise ValueError("Unknown native GameTest status")
        status = "skipped" if case.find("skipped") is not None or case.get("status") in {"skipped", "notrun"} else "passed"
        counts = cases.setdefault(identity, {"passed": 0, "skipped": 0})
        counts[status] += 1
    for identity, counts in cases.items():
        total = counts["passed"] + counts["skipped"]
        if total != KNOWN_NATIVE_MULTIPLICITY.get(identity, 1):
            raise ValueError("Unexpected native test multiplicity: " + str(identity))
        if total > 1 and counts["skipped"]:
            raise ValueError("A repeated native family test was skipped: " + str(identity))
    if not any(counts["passed"] for counts in cases.values()):
        raise ValueError("No passing native GameTests")
    return cases


def compare_native(baseline: bytes, trial: bytes) -> int:
    original, candidate = native_cases(baseline), native_cases(trial)
    if original != candidate:
        raise ValueError("Trial lost, added, skipped or changed exact baseline native cases")
    return sum(counts["passed"] for counts in candidate.values())


def verify_native_trial(audit: dict, profile: str, source: str) -> dict:
    from family_evidence import catalog_at, catalog_hash_at, verify_gameplay

    if not re.fullmatch(r"[a-f0-9]{40}", source):
        raise ValueError("Provide the exact Git commit used by both baseline and trial")
    items = reviewed_candidates(audit, profile)
    native_dir, _ = directories(items, profile, "pinned")
    build = ROOT / "addon/build"
    baseline = build / "gametest-world"
    trial = build / native_dir
    for run in (baseline, trial):
        verify_gameplay(catalog_at(ROOT), json.loads(bounded(run / "family-evidence.json")),
                        source, catalog_hash_at(ROOT))
    passed = compare_native(bounded(baseline / "gametest-results.xml"), bounded(trial / "gametest-results.xml"))
    check_runtime_log(bounded(trial / "logs/latest.log").decode("utf-8"), items, ("native-server",))
    return {"schema": 1, "scope": "isolated-slr-addon-native-regression",
            "source_commit": source, "profile": profile, "native_passed": passed,
            "runtime_mod_ids": sorted(expected_ids(items)), "rendered_regression_passed": False,
            "addon_specific_gameplay_passed": False, "approved_for_activation": False}


def verify_trial(audit: dict, profile: str, presentation: str, source: str) -> dict:
    # Reuse the strict existing verifiers; this does not substitute for them.
    from verify_client_smoke import verify as verify_rendered

    native = verify_native_trial(audit, profile, source)
    items = reviewed_candidates(audit, profile)
    _, client_dir = directories(items, profile, presentation)
    client = ROOT / "addon/build" / client_dir
    passed = native["native_passed"]
    check_runtime_log(bounded(client / "logs/latest.log").decode("utf-8"), items,
                      ("client-title", "client-reconnected", "client-completed"))
    check_client(json.loads(bounded(client / "client-evidence/result.json")), items, source)
    verify_rendered(client / "client-evidence", expected=source)
    return {"schema": 1, "scope": "isolated-slr-addon-baseline-regression",
            "source_commit": source, "profile": profile, "presentation": presentation,
            "native_passed": passed, "rendered_regression_passed": True,
            "runtime_mod_ids": sorted(expected_ids(items)),
            "addon_specific_gameplay_passed": False, "approved_for_activation": False}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--audit", type=Path, required=True)
    parser.add_argument("--profile", choices=PROFILES, required=True)
    parser.add_argument("--presentation", choices=("pinned", "prefer-sls"), default="pinned")
    parser.add_argument("--source", required=True)
    parser.add_argument("--native-only", action="store_true", help="Do not claim rendered or addon-specific gameplay acceptance")
    args = parser.parse_args()
    audit = json.loads(bounded(args.audit))
    result = (verify_native_trial(audit, args.profile, args.source) if args.native_only
              else verify_trial(audit, args.profile, args.presentation, args.source))
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
