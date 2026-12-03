"""Require exact-source Windows file-provider and mandatory native workshop evidence."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import xml.etree.ElementTree as ET

from verify_phase6_workshop_preflight import ROOT, methods, verify_report

UNIT_REQUIRED = {
    "com.huntersandgates.society.AtomicSocietySaveTest": (
        "completeNativeNbtIsAtomicallyReplacedWithoutSidecarLedger()",
        "failedAtomicReplacementDoesNotDeleteExistingDestination()",
        "validStrictCheckpointMatchesNativeCompressedBytesAndReader()",
    ),
    "com.huntersandgates.society.AtomicSocietySaveProviderTest": (
        "failedNativeSerializationKeepsCompleteOriginalAndAllowsRetry()",
        "realHostFileLockNeverExposesPartialReplacementAndAllowsRetry()",
        "windowsDeleteSharingLockRejectsPublicationAndRecoversOriginal()",
        "failedCheckpointSurvivesAbruptJvmExitAndFreshProcessRetry()",
    ),
    "com.huntersandgates.society.commerce.WorkshopSaveCheckpointTest": (
        "exactSocietyFileReadbackRejectsOlderOrMissingCommerce()",
        "physicalReadbackRequiresExactControllerAndRejectsDuplicateOrStaleTags()",
    ),
}
PROVIDER_PREFIX = "HG_WORKSHOP_SAVE_PROVIDER="
MAX_XML = 16 * 1024 * 1024


def verify_units(directory: Path) -> dict:
    expected_files = {"TEST-" + suite + ".xml" for suite in UNIT_REQUIRED}
    actual_files = {p.name for p in directory.glob("TEST-*.xml")}
    if actual_files != expected_files:
        raise ValueError("Windows checkpoint unit reports differ: missing="
                         + repr(sorted(expected_files - actual_files)) + ", unexpected="
                         + repr(sorted(actual_files - expected_files)))
    required = {(suite, name) for suite, names in UNIT_REQUIRED.items() for name in names}
    cases: dict[tuple[str, str], list[bool]] = {}
    providers = []
    hashes = {}
    for suite in UNIT_REQUIRED:
        path = directory / ("TEST-" + suite + ".xml")
        if path.stat().st_size > MAX_XML:
            raise ValueError("Oversized Windows checkpoint unit report")
        raw = path.read_bytes()
        hashes[path.name] = hashlib.sha256(raw).hexdigest()
        document = ET.fromstring(raw)
        if document.tag != "testsuite" or document.get("name") != suite:
            raise ValueError("Wrong Windows checkpoint unit suite")
        if any(int(document.get(field, "0")) != 0 for field in ("failures", "errors", "skipped")):
            raise ValueError("Windows checkpoint suite reports a failure, error or skip")
        for case in document.iter("testcase"):
            identity = (case.get("classname", ""), case.get("name", ""))
            passed = (case.get("status", "run") in {"run", "pass", "passed"}
                      and all(case.find(tag) is None for tag in ("failure", "error", "skipped")))
            cases.setdefault(identity, []).append(passed)
        for output in document.findall("system-out"):
            for line in (output.text or "").splitlines():
                if line.startswith(PROVIDER_PREFIX):
                    if suite != "com.huntersandgates.society.AtomicSocietySaveProviderTest":
                        raise ValueError("Provider proof came from a different test owner")
                    providers.append(json.loads(line[len(PROVIDER_PREFIX):]))
    missing = sorted(required - set(cases))
    unexpected = sorted(set(cases) - required)
    failed = sorted(identity for identity in required if identity in cases and cases[identity] != [True])
    if missing or unexpected or failed:
        raise ValueError("Windows checkpoint cases did not all pass exactly once: missing=" + repr(missing)
                         + ", unexpected=" + repr(unexpected) + ", failed_or_duplicate=" + repr(failed))
    if len(providers) != 1 or not isinstance(providers[0], dict):
        raise ValueError("One actual Windows provider proof is required")
    proof = providers[0]
    if (not isinstance(proof.get("os_name"), str) or not proof["os_name"].startswith("Windows")
            or proof.get("java_specification") != "21"
            or not isinstance(proof.get("java_version"), str) or not proof["java_version"].startswith("21.")
            or proof.get("provider") != "sun.nio.fs.WindowsFileSystemProvider"
            or not isinstance(proof.get("file_store_type"), str) or not 1 <= len(proof["file_store_type"]) <= 64
            or proof.get("windows_lock_outcome") != "denied_then_recovered"
            or proof.get("original_bytes_preserved") is not True):
        raise ValueError("Native provider/lock proof is not a successful Java 21 Windows execution")
    return {"status": "pass", "expected": len(required), "passed": len(required),
            "provider": proof, "report_sha256": hashes}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--native-report", required=True, type=Path)
    parser.add_argument("--unit-reports", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    result = {"scope": "windows_workshop_qualification", "release_acceptance": False,
              "status": "fail", "requested_source": args.source}
    try:
        if not re.fullmatch(r"[0-9a-f]{40}", args.source):
            raise ValueError("An exact source commit is required")
        actual = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
        result["source_commit"] = actual
        if actual != args.source:
            raise ValueError("Windows checkout is not the requested source")
        if subprocess.check_output(["git", "status", "--porcelain", "--untracked-files=no"], cwd=ROOT, text=True).strip():
            raise ValueError("Windows qualification has changed tracked source")
        result["source_tree"] = subprocess.check_output(["git", "rev-parse", "HEAD^{tree}"], cwd=ROOT, text=True).strip()
        result["units"] = verify_units(args.unit_reports)
        expected = methods(ROOT)
        if "autonomouscityworkshopcompletespaidstockthroughrealnativeticks" not in expected:
            raise ValueError("The real autonomous scheduler case is not mandatory")
        result["native"] = verify_report(args.native_report, expected)
        result["native"]["methods"] = expected
        result["native"]["report_sha256"] = hashlib.sha256(args.native_report.read_bytes()).hexdigest()
        if result["native"]["status"] != "pass":
            raise ValueError("Mandatory native workshop cases did not all pass exactly once")
        result["status"] = "pass"
    except (OSError, ValueError, ET.ParseError, subprocess.CalledProcessError) as error:
        result["error"] = str(error)[:2048]
    args.output.parent.mkdir(parents=True, exist_ok=True)
    for path in [args.native_report, *(args.unit_reports / ("TEST-" + suite + ".xml") for suite in UNIT_REQUIRED)]:
        if path.is_file() and path.stat().st_size <= MAX_XML:
            shutil.copyfile(path, args.output.parent / path.name)
    args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))
    if result["status"] != "pass":
        raise SystemExit(1)


if __name__ == "__main__":
    main()
