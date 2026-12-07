"""Require full rendered regression plus actual Auras native-key observations."""
import argparse
import json
from pathlib import Path
import re

from verify_slr_addon_trial import (
    ROOT, bounded, check_client, check_runtime_log, directories, reviewed_candidates,
)
from verify_client_smoke import verify as verify_rendered


def check_aura_observation(result):
    proof = result.get("slr_aura_key_state", {})
    if (proof.get("scope") != "native-key-and-client-visibility-only"
            or not all(proof.get(key) is True for key in
                       ("active_observed", "inactive_observed", "progression_unchanged"))
            or not proof.get("native_key") or not proof.get("palette")
            or not {"slr_auras_on", "slr_auras_off"}.issubset(result.get("screenshots", {}))):
        raise ValueError("Missing actual native aura input, palette or original captures")
    return proof


def verify(audit, source, presentation):
    if not re.fullmatch(r"[a-f0-9]{40}", source):
        raise ValueError("Exact source commit required")
    items = reviewed_candidates(audit, "auras")
    _, client_dir = directories(items, "auras", presentation)
    client = ROOT / "addon/build" / client_dir
    result = json.loads(bounded(client / "client-evidence/result.json"))
    check_client(result, items, source)
    check_runtime_log(bounded(client / "logs/latest.log").decode("utf-8"), items,
                      ("client-title", "client-reconnected", "client-completed"))
    verify_rendered(client / "client-evidence", expected=source)
    proof = check_aura_observation(result)
    return {"schema": 1, "source_commit": source, "presentation": presentation,
            "scope": "isolated-slr-auras-rendered-native-key-regression",
            "rendered_regression_passed": True, "native_key_state_passed": True,
            "aura_observation": proof, "custom_monarch_palette_passed": False,
            "approved_for_activation": False}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--audit", type=Path, required=True)
    parser.add_argument("--presentation", choices=("pinned", "prefer-sls"), default="pinned")
    args = parser.parse_args()
    print(json.dumps(verify(json.loads(bounded(args.audit)), args.source, args.presentation), indent=2))
