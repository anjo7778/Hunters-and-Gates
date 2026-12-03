"""Synthetic verifier rejection inputs, never actual native/client acceptance."""
from copy import deepcopy
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_tournament_enrollment import NPC_ENROLLMENT_CHECK_ORDER, NPC_ENROLLMENT_FRAMES


def add_tournament_enrollment(result):
    tournament = result.setdefault("tournaments", {})
    event = tournament.setdefault("event_uuid", "c9e66cb2-d1a1-4ec1-92b6-63654a4b4001")
    country = tournament.setdefault("venue_country", 3)
    player = result.setdefault("player_academy", {}).setdefault("student_uuid", "c9e66cb2-d1a1-4ec1-92b6-63654a4b4002")
    hunter, actor = ("c9e66cb2-d1a1-4ec1-92b6-63654a4b4003", "c9e66cb2-d1a1-4ec1-92b6-63654a4b4004")
    target = event + "/" + hunter
    record = result["tournament_npc_enrollment"] = {
        "fixture": "SYNTHETIC verifier input; not recorded native gameplay",
        "event_uuid": event, "hunter_uuid": hunter, "actor_uuid": actor, "player_uuid": player,
        "selected_target": target, "selected_action": "tournament_enroll_selected",
        "selected_label": "Review NPC entry", "native_name": "Synthetic Local Hunter", "country": country,
        "registered_rank": "E", "true_rank": "B", "ambition": 60, "discipline": 55,
        "revision_before": 7, "revision_after": 8, "entrants_before": 1, "entrants_after": 2,
        "candidate_received": True, "review_read_only": True, "cancel_read_only": True,
        "enroll_packet": True, "receipt_received": True, "player_withdrawal_preserved_npc": True,
        "presence_restored": True, "save_rejoin_verified": True,
        "rejoined_entrant_count": 1, "rejoined_status": "ENROLLMENT",
    }
    for field, value in (("wallet", 10000), ("native_gold", 200), ("native_xp", 17),
                         ("native_level", 4), ("prize", 0), ("matches", 0)):
        record[field + "_before"] = record[field + "_after"] = value
    screenshots = result.setdefault("screenshots", {})
    for name in NPC_ENROLLMENT_FRAMES:
        screenshots.setdefault(name, {}).update({
            "construct_kind": -2, "tournament_event": event, "tournament_hunter": hunter,
            "tournament_actor": actor, "selected_target": target, "selected_record": target,
            "selected_action": record["selected_action"], "selected_label": record["selected_label"],
            "owner_authorized": True,
        })
    screenshots["society_tournament_npc_candidates"].update({
        "screen": "huntersgates_society", "page": "TOURNAMENTS", "section": "ORGANIZER",
        "registered_rank": record["registered_rank"], "public_name": record["native_name"], "candidate_visible": True,
    })
    screenshots["society_tournament_npc_review"].update({
        "screen": "huntersgates_society_review", "action": "Review NPC entry", "section": "ORGANIZER",
        "review_matches": True, "input_present": False,
    })
    screenshots["society_tournament_npc_receipt"].update({
        "screen": "huntersgates_tournament_bracket", "selected_record": event,
        "drawn_bracket": False, "entrant_count": 2, "rounds": 0,
        "entrant_names": ["Synthetic Player", record["native_name"]],
    })
    checks = result.setdefault("checks", [])
    player_entry = "tournament entry packet enrolls actual player without new gold"
    player_withdrawal = "tournament withdrawal releases entry without minting prizes"
    for step in (player_entry, player_withdrawal):
        if step not in checks:
            checks.append(step)
    position = checks.index(player_entry) + 1
    checks[position:position] = NPC_ENROLLMENT_CHECK_ORDER[:23]
    checks.insert(checks.index(player_withdrawal) + 1, NPC_ENROLLMENT_CHECK_ORDER[23])
    world_steps = ["save and disconnect actual singleplayer session", "world fully disconnected",
                   "reopen saved test world", "saved singleplayer rejoins"]
    for step in world_steps:
        if step not in checks:
            checks.append(step)
    checks.insert(checks.index(world_steps[0]), NPC_ENROLLMENT_CHECK_ORDER[24])
    checks.insert(checks.index(world_steps[-1]) + 1, NPC_ENROLLMENT_CHECK_ORDER[25])
    return result


def synthetic_tournament_enrollment():
    return deepcopy(add_tournament_enrollment({}))
