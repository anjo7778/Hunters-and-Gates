"""Re-verify all five registered Monarchs in both original Aura provider graphs.

Each --evidence value is MONARCH:PROFILE=ORIGINAL_CLIENT_EVIDENCE_DIRECTORY.
Summary JSON is never a substitute for original runtime, config, capture and
save/rejoin evidence. This supplemental matrix does not replace the original
eleven SLR gates, complete client acceptance or earned progression.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import re

import verify_slr_monarch_auras as aura

PROFILES = ("auras", "both")
EXPECTED = tuple((monarch, profile) for monarch in aura.MONARCHS for profile in PROFILES)


def verify(source: str, evidence: list[str], root: Path = aura.ROOT) -> dict:
    if not isinstance(source, str) or not re.fullmatch(r"[a-f0-9]{40}", source):
        raise ValueError("Exact source commit required for every Monarch matrix case")
    if not isinstance(evidence, list) or len(evidence) != len(EXPECTED):
        raise ValueError("Exactly ten original Monarch/provider evidence directories are required")
    directories, resolved = {}, set()
    for specification in evidence:
        if not isinstance(specification, str):
            raise ValueError("Expected MONARCH:PROFILE=original-evidence-directory")
        identity, separator, location = specification.partition("=")
        parts = identity.split(":")
        if separator != "=" or not location or len(parts) != 2 or tuple(parts) not in EXPECTED:
            raise ValueError("Unknown or malformed Monarch/provider evidence identity")
        key = tuple(parts)
        if key in directories:
            raise ValueError("Duplicate Monarch/provider evidence identity: " + identity)
        directory = Path(location)
        if directory.is_symlink() or not directory.is_dir():
            raise ValueError("Expected an original, unlinked client evidence directory: " + location)
        original = directory.resolve(strict=True)
        if original in resolved:
            raise ValueError("Monarch/provider cases reused the same evidence directory")
        directories[key] = original
        resolved.add(original)
    if set(directories) != set(EXPECTED):
        raise ValueError("Missing one or more of the five Monarch/two-provider cases")

    cases, receipts, captures = {}, set(), set()
    for monarch, profile in EXPECTED:
        # This reopens the raw result and every original capture/config/log. It
        # deliberately does not accept an earlier per-case verifier summary.
        case = aura.verify(source, profile, directories[monarch, profile], root, monarch)
        receipt = case["source_receipt_sha256"]
        hashes = set(case["screenshot_sha256"].values())
        if receipt in receipts or captures.intersection(hashes):
            raise ValueError("Monarch/provider matrix reused a prior receipt or framebuffer")
        receipts.add(receipt)
        captures.update(hashes)
        cases[monarch + ":" + profile] = case
    return {
        "schema": 1, "scope": "supplemental-five-monarch-two-provider-aura-key-config-draw-save-rejoin",
        "source_commit": source, "cases": cases, "case_count": len(cases),
        "qualified_native_vessels": ["huntersgates:" + monarch for monarch in aura.MONARCHS],
        "all_five_monarchs_runtime_qualified": True,
        "original_eleven_slr_gates_satisfied": False, "full_client_acceptance_passed": False,
        "earned_unlock_playthrough_passed": False,
        "automatic_identity_death_or_respawn_refresh_qualified": False, "approved_for_activation": False,
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--evidence", action="append", required=True)
    args = parser.parse_args()
    print(json.dumps(verify(args.source, args.evidence), indent=2))
