"""Require the complete rendered gate with exact HunterLife/combined providers."""
import argparse
import json
from pathlib import Path
import re
import tomllib

import prepare_hunterlife_mca_policy as mca_config
from verify_client_smoke import verify as verify_rendered
from verify_hunterlife_native import check_mca_policy, select
from verify_slr_addon_trial import bounded, check_client, check_runtime_log, directories
from verify_slr_auras_rendered import check_aura_observation
from verify_slr_system_presentation import CONFIG as DUNGEON_CONFIG, verify_config
from hunterlife_contacts_evidence import verify_contacts

ROOT = Path(__file__).resolve().parents[1]
STAGES = ("client-title", "client-reconnected", "client-completed")


def verify(source, profile="hunterlife", presentation="pinned"):
    if not re.fullmatch(r"[a-f0-9]{40}", source):
        raise ValueError("Exact source commit required")
    if profile not in {"hunterlife", "both"} or presentation not in {"pinned", "prefer-sls"}:
        raise ValueError("Unknown isolated rendered profile")
    lock = json.loads(bounded(ROOT / "addon/hunterlife-dependency-trial.audit.json"))
    audit = json.loads(bounded(ROOT / "addon/slr-addon-trial.audit.json"))
    items = select(lock, profile, audit)
    _, directory = directories(items, profile, presentation)
    client = ROOT / "addon/build" / (directory + mca_config.directory_suffix(mca_config.OWNED_POPULATION_POLICY))
    result = json.loads(bounded(client / "client-evidence/result.json"), object_pairs_hook=mca_config._unique_object)
    log = bounded(client / "logs/latest.log").decode("utf-8")
    check_client(result, items, source)
    check_runtime_log(log, items, STAGES)
    verify_config(tomllib.loads(bounded(ROOT / "overrides" / DUNGEON_CONFIG).decode("utf-8")),
                  tomllib.loads(bounded(client / DUNGEON_CONFIG).decode("utf-8")), presentation)
    # Keep all original visual/frame/capture/gameplay requirements. Provider
    # presence and focused integration receipts never replace this gate.
    verify_rendered(client / "client-evidence", expected=source)
    policy = check_mca_policy(client, source, items, log,
                              mca_config.OWNED_POPULATION_POLICY, STAGES)
    contacts = verify_contacts(result, client / "client-evidence")
    output = {
        "schema": 1, "scope": "isolated-hunterlife-rendered-regression",
        "source_commit": source, "profile": profile, "presentation": presentation,
        "rendered_regression_passed": True,
        "other_dungeon_config_values_unchanged": True,
        "verified_top_level": [item["modIds"] for item in items],
        "mca_policy_observation": policy,
        "native_contacts_ui": contacts,
        "hunterlife_relationship_ui_passed": False,
        "custom_monarch_palette_passed": False,
        "approved_for_activation": False,
    }
    if profile == "both":
        output["aura_observation"] = check_aura_observation(result)
    return output


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--profile", choices=("hunterlife", "both"), default="hunterlife")
    parser.add_argument("--presentation", choices=("pinned", "prefer-sls"), default="pinned")
    args = parser.parse_args()
    print(json.dumps(verify(args.source, args.profile, args.presentation), indent=2))
