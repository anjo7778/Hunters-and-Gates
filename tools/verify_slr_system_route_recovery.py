"""Require original full presentation acceptance and actual eligible native key."""
import argparse
import json
from verify_slr_system_presentation import ROOT, PROFILES, verify

ORDER = ("HIGHEST", "HIGH", "NORMAL", "LOW", "LOWEST")


def verify_order(record):
    original = record.get("original_priority")
    if original not in ORDER[:-1] or record.get("sls_priority") != original or record.get(
            "dungeon_priority") != ORDER[ORDER.index(original)+1]:
        raise ValueError("Missing exact native subscriber order")
    if not all(isinstance(record.get(x), str) and record[x] for x in ("sls_handler", "dungeon_handler")):
        raise ValueError("Missing original handler identities")
    expected = dict(receive_canceled=False, closed_before_key=True,
                    native_key="key.sololeveling.open_panel",
                    window="com.nexs.sls.client.hud.StatusWindow", native_eligibility=True,
                    post_architect_unlock_proven=False,
                    scope="loaded-annotation-and-native-key-eligible-fixture")
    if any(type(record.get(k)) is not type(v) or record[k] != v for k, v in expected.items()):
        raise ValueError("Incomplete actual native-key witness")


def qualify(profile, source):
    original = verify(profile, source)
    path = ROOT / "addon/build" / PROFILES[profile][0] / "client-evidence/result.json"
    result = json.loads(path.read_text(encoding="utf-8"))
    record = result.get("native_system_route_order", {})
    verify_order(record)
    return dict(source_commit=source, profile=profile, original_presentation_regression=original,
                native_order_and_key=record, post_architect_route_passed=False, approved_for_activation=False)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--profile", choices=PROFILES, required=True)
    parser.add_argument("--source", required=True)
    args = parser.parse_args()
    print(json.dumps(qualify(args.profile, args.source), indent=2))
