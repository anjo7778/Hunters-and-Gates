"""Diagnostic-only real Linux/Windows native save-provider unit receipts."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

from verify_phase6_workshop_windows import MAX_XML, PROVIDER_PREFIX, UNIT_REQUIRED, verify_units

ROOT = Path(__file__).resolve().parents[1]


def verify_linux(directory: Path) -> dict:
    expected_files = {"TEST-" + suite + ".xml" for suite in UNIT_REQUIRED}
    actual_files = {path.name for path in directory.glob("TEST-*.xml")}
    if actual_files != expected_files:
        raise ValueError("Linux checkpoint reports differ from the exact nine required cases")
    required = {(suite, name) for suite, names in UNIT_REQUIRED.items() for name in names}
    cases = {}
    proofs = []
    hashes = {}
    for suite in UNIT_REQUIRED:
        path = directory / ("TEST-" + suite + ".xml")
        if path.is_symlink() or path.stat().st_size > MAX_XML:
            raise ValueError("Linked or oversized original unit XML")
        raw = path.read_bytes()
        hashes[path.name] = hashlib.sha256(raw).hexdigest()
        document = ET.fromstring(raw)
        if document.tag != "testsuite" or document.get("name") != suite:
            raise ValueError("Wrong Linux checkpoint unit suite")
        if any(int(document.get(field, "0")) != 0 for field in ("failures", "errors", "skipped")):
            raise ValueError("A failure, error or skipped case cannot qualify")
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
                    proofs.append(json.loads(line[len(PROVIDER_PREFIX):]))
    if set(cases) != required or any(cases[key] != [True] for key in required):
        raise ValueError("Every required native checkpoint case must pass exactly once without skips")
    if len(proofs) != 1 or not isinstance(proofs[0], dict):
        raise ValueError("One actual Linux provider proof is required")
    proof = proofs[0]
    if (proof.get("os_name") != "Linux"
            or proof.get("java_specification") != "21"
            or not isinstance(proof.get("java_version"), str) or not proof["java_version"].startswith("21.")
            or proof.get("provider") != "sun.nio.fs.LinuxFileSystemProvider"
            or not isinstance(proof.get("file_store_type"), str) or not 1 <= len(proof["file_store_type"]) <= 64
            or proof.get("linux_lock_outcome") != "unsupported_delete_sharing_then_atomic_replace_and_retry"
            or "windows_lock_outcome" in proof
            or proof.get("original_bytes_preserved") is not True):
        raise ValueError("Native provider/lock proof is not a successful Java 21 Linux execution")
    return {"status": "pass", "expected": len(required), "passed": len(required),
            "provider": proof, "report_sha256": hashes}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--provider", choices=("Linux", "Windows"), required=True)
    parser.add_argument("--unit-reports", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    result = {"schema": 1, "scope": "real_host_save_provider_unit_diagnostic",
              "release_acceptance": False, "requested_source": args.source,
              "required_provider": args.provider, "python_platform": sys.platform, "status": "fail"}
    try:
        if not re.fullmatch(r"[0-9a-f]{40}", args.source):
            raise ValueError("An exact source commit is required")
        actual = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
        result["source_commit"] = actual
        if actual != args.source:
            raise ValueError("Diagnostic checkout differs from requested source")
        if subprocess.check_output(["git", "status", "--porcelain", "--untracked-files=no"], cwd=ROOT, text=True).strip():
            raise ValueError("Tracked diagnostic source changed")
        if sys.platform != {"Linux": "linux", "Windows": "win32"}[args.provider]:
            raise ValueError("Diagnostic must execute on its actual required host")
        result["source_tree"] = subprocess.check_output(["git", "rev-parse", "HEAD^{tree}"], cwd=ROOT, text=True).strip()
        result["units"] = verify_units(args.unit_reports) if args.provider == "Windows" else verify_linux(args.unit_reports)
        source_paths = (
            "addon/src/main/java/com/huntersandgates/society/AtomicSocietySave.java",
            "addon/src/main/java/com/huntersandgates/society/commerce/WorkshopSaveCheckpoint.java",
            "addon/src/test/java/com/huntersandgates/society/AtomicSocietySaveTest.java",
            "addon/src/test/java/com/huntersandgates/society/AtomicSocietySaveProviderTest.java",
            "addon/src/test/java/com/huntersandgates/society/commerce/WorkshopSaveCheckpointTest.java",
            "tools/verify_phase6_workshop_windows.py",
            "tools/verify_phase6_save_provider_diagnostic.py",
            ".github/workflows/phase6-save-provider-diagnostic.yml",
        )
        compiled_paths = (
            "addon/build/classes/java/main/com/huntersandgates/society/AtomicSocietySave.class",
            "addon/build/classes/java/main/com/huntersandgates/society/commerce/WorkshopSaveCheckpoint.class",
            "addon/build/classes/java/test/com/huntersandgates/society/AtomicSocietySaveTest.class",
            "addon/build/classes/java/test/com/huntersandgates/society/AtomicSocietySaveProviderTest.class",
            "addon/build/classes/java/test/com/huntersandgates/society/AtomicSocietySaveProviderTest$RestartWorker.class",
            "addon/build/classes/java/test/com/huntersandgates/society/commerce/WorkshopSaveCheckpointTest.class",
        )
        result["source_sha256"] = {path: hashlib.sha256((ROOT / path).read_bytes()).hexdigest() for path in source_paths}
        result["compiled_sha256"] = {path: hashlib.sha256((ROOT / path).read_bytes()).hexdigest() for path in compiled_paths}
        result["status"] = "pass"
    except (OSError, ValueError, ET.ParseError, subprocess.CalledProcessError) as error:
        result["error"] = str(error)[:2048]
    args.output.parent.mkdir(parents=True, exist_ok=True)
    for suite in UNIT_REQUIRED:
        path = args.unit_reports / ("TEST-" + suite + ".xml")
        if path.is_file() and not path.is_symlink() and path.stat().st_size <= MAX_XML:
            shutil.copyfile(path, args.output.parent / path.name)
    args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))
    if result["status"] != "pass":
        raise SystemExit(1)


if __name__ == "__main__":
    main()
