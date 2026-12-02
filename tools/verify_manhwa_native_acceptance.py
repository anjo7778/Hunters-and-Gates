"""Fail closed unless the real optional-runtime acceptance evidence is present."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from prepare_tacz_trial import (
    PROJECT, VERSION, FILENAME, PINNED_SIZE, PINNED_SHA1, PINNED_SHA256, PINNED_SHA512,
)

REQUIRED = (
    "actualOptionalTaczEventAndDamageProvenance",
    "actualNativeDutySupplyConservesExactItems",
    "nativeDutyPurchasesUseCivilianWalletAndExactEscrow",
    "autonomousPorterTransfersOnlyExistingNativeNpcGuildCrystalStock",
    "physicalPressCounterSellsExactExistingConsignmentOnce",
    "resourceWorkersNeverConferMiningAuthorityOrInventMaterial",
)
BASELINE_REQUIRED = 506


def normalized(value: str) -> str:
    return re.sub(r"[^a-z0-9]", "", value.lower())


def verify(receipt_path: Path, report_path: Path, commit: str) -> dict:
    if not re.fullmatch(r"[0-9a-f]{40}", commit):
        raise ValueError("Expected exact checked-out Git commit")
    receipt = json.loads(receipt_path.read_text(encoding="utf-8"))
    expected = {
        "project": PROJECT, "version": VERSION, "filename": FILENAME,
        "size": PINNED_SIZE, "sha1": PINNED_SHA1, "sha256": PINNED_SHA256,
        "sha512": PINNED_SHA512,
    }
    for key, value in expected.items():
        if receipt.get(key) != value:
            raise ValueError(f"Incorrect native dependency receipt: {key}")
    raw = report_path.read_bytes()
    root = ET.fromstring(raw)
    if root.tag not in ("testsuite", "testsuites"):
        raise ValueError("Expected native JUnit GameTest report")
    cases = list(root.iter("testcase"))
    if len(cases) < BASELINE_REQUIRED:
        raise ValueError(f"Only {len(cases)} native cases; expected at least {BASELINE_REQUIRED}")
    for suite in root.iter("testsuite"):
        for key in ("failures", "errors", "skipped", "disabled"):
            if int(suite.get(key, "0")):
                raise ValueError(f"Native suite reports nonzero {key}")
    names = []
    for case in cases:
        if any(case.find(tag) is not None for tag in ("failure", "error", "skipped")):
            raise ValueError(f"Unsuccessful native case: {case.get('name')}")
        names.append(normalized(case.get("name", "")))
    for name in REQUIRED:
        if not any(normalized(name) in candidate for candidate in names):
            raise ValueError(f"Required native case absent: {name}")
    return {
        "commit": commit,
        "candidate_sha256": PINNED_SHA256,
        "report_sha256": hashlib.sha256(raw).hexdigest(),
        "cases": len(cases),
        "required_cases": list(REQUIRED),
        "scope": "native server acceptance only; not rendered gameplay or release approval",
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--receipt", type=Path, required=True)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--commit", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    evidence = verify(args.receipt, args.report, args.commit)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(evidence, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(evidence, indent=2))
