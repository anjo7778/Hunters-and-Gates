"""Require the actual selected native NPC enrollment, receipt and saved record.

The parent verifier owns source attribution and PNG byte checks. These checks
bind the visible owner choice and confirmation to the measured native entrant;
synthetic verifier fixtures are never evidence of a game run.
"""
from uuid import UUID


NPC_ENROLLMENT_FRAMES = {
    "society_tournament_npc_candidates",
    "society_tournament_npc_review",
    "society_tournament_npc_receipt",
}
NPC_ENROLLMENT_CHECK_ORDER = [
    "prepare actual willing native tournament candidate",
    "native tournament candidate remains loaded and eligible",
    "filter exact native tournament candidate",
    "exact native tournament candidate snapshot arrives",
    "verify disclosed native tournament candidate snapshot",
    "render native tournament candidate control",
    "capture society_tournament_npc_candidates native settings screen",
    "society_tournament_npc_candidates native screen captured",
    "review selected native tournament entry",
    "native tournament entry review conserves state",
    "capture society_tournament_npc_review native settings screen",
    "society_tournament_npc_review native screen captured",
    "cancel selected native tournament entry",
    "cancelled native tournament entry conserves state",
    "reopen selected native tournament entry",
    "confirm selected native tournament entry",
    "society native NPC tournament entry accepted",
    "native tournament entry packet enrolls exact Hunter",
    "clear native tournament candidate filter after enrollment",
    "unfiltered tournament snapshot after native enrollment arrives",
    "verify actual native tournament enrollment receipt",
    "capture society_tournament_npc_receipt native settings screen",
    "society_tournament_npc_receipt native screen captured",
    "player tournament withdrawal preserves the native NPC entry",
    "save actual native tournament enrollment before disconnect",
    "native tournament enrollment survives actual reconnect",
]
RANKS = {"E", "D", "C", "B", "A", "S", "SS", "SSS", "EX", "X"}


def require(condition, message):
    if not condition:
        raise ValueError("Native tournament enrollment: " + message)


def integer(value, minimum=0):
    return type(value) is int and value >= minimum


def identity(value):
    try:
        parsed = UUID(value) if type(value) is str else None
    except (ValueError, TypeError, AttributeError):
        return False
    return parsed is not None and parsed.int != 0 and str(parsed) == value


def verify_tournament_enrollment(result, screenshots, checks):
    record = result.get("tournament_npc_enrollment")
    require(type(record) is dict, "native observations are missing")
    required_flags = ("candidate_received", "review_read_only", "cancel_read_only", "enroll_packet",
                      "receipt_received", "player_withdrawal_preserved_npc", "presence_restored",
                      "save_rejoin_verified")
    require(all(record.get(key) is True for key in required_flags),
            "selection, cancellation, exact receipt and persistence must all be observed")
    ids = [record.get(key) for key in ("event_uuid", "hunter_uuid", "actor_uuid", "player_uuid")]
    require(all(identity(value) for value in ids) and len({ids[0], ids[1], ids[3]}) == 3 and ids[2] != ids[3],
            "the native event, profile, body and player need distinct real identities")
    event, hunter, actor, player = ids
    target = event + "/" + hunter
    require(record.get("selected_target") == target
            and record.get("selected_action") == "tournament_enroll_selected"
            and record.get("selected_label") == "Review NPC entry", "the accepted choice is not the exact reviewed pair")
    require(type(record.get("native_name")) is str and bool(record["native_name"].strip())
            and record.get("registered_rank") in RANKS and record.get("true_rank") in RANKS
            and integer(record.get("country"))
            and integer(record.get("ambition"), 50) and integer(record.get("discipline"), 40),
            "the entrant lacks measured public registration or native willingness")
    tournament = result.get("tournaments", {})
    require(tournament.get("event_uuid") == event and tournament.get("venue_country") == record["country"]
            and result.get("player_academy", {}).get("student_uuid") == player,
            "the NPC was not enrolled in the existing local packet-created event")
    require(integer(record.get("revision_before")) and type(record.get("revision_after")) is int
            and record["revision_after"] == record["revision_before"] + 1
            and type(record.get("entrants_before")) is int and record["entrants_before"] == 1
            and type(record.get("entrants_after")) is int and record["entrants_after"] == 2,
            "confirmation must add exactly one NPC while retaining the original player")
    for field in ("wallet", "native_gold", "native_xp", "native_level", "prize", "matches"):
        before, after = (record.get(field + "_" + side) for side in ("before", "after"))
        require(integer(before, 1 if field == "native_level" else 0)
                and type(after) is int and before == after,
                "enrollment changed native " + field)
    require(record["prize_before"] == record["matches_before"] == 0,
            "the training entry must not manufacture prizes or a drawn bout")
    require(type(record.get("rejoined_entrant_count")) is int and record["rejoined_entrant_count"] == 1
            and record.get("rejoined_status") == "ENROLLMENT",
            "the sole NPC entry did not survive withdrawal and actual world reopening")
    for name in NPC_ENROLLMENT_FRAMES:
        frame = screenshots.get(name, {})
        require(type(frame) is dict and frame.get("construct_kind") == -2
                and frame.get("tournament_event") == event and frame.get("tournament_hunter") == hunter
                and frame.get("tournament_actor") == actor and frame.get("selected_target") == target
                and frame.get("selected_action") == record["selected_action"]
                and frame.get("selected_label") == record["selected_label"]
                and frame.get("owner_authorized") is True and "true_rank" not in frame,
                name + " does not show the authorized exact public choice")
    candidates = screenshots["society_tournament_npc_candidates"]
    require(candidates.get("screen") == "huntersgates_society" and candidates.get("page") == "TOURNAMENTS"
            and candidates.get("section") == "ORGANIZER" and candidates.get("selected_record") == target
            and candidates.get("registered_rank") == record["registered_rank"]
            and candidates.get("public_name") == record["native_name"] and candidates.get("candidate_visible") is True,
            "candidate screenshot lacks its received disclosed native row")
    review = screenshots["society_tournament_npc_review"]
    require(review.get("screen") == "huntersgates_society_review" and review.get("section") == "ORGANIZER"
            and review.get("selected_record") == target and review.get("action") == "Review NPC entry"
            and review.get("review_matches") is True and review.get("input_present") is False,
            "review must confirm the exact server choice without a UUID text field")
    receipt = screenshots["society_tournament_npc_receipt"]
    names = receipt.get("entrant_names")
    require(receipt.get("screen") == "huntersgates_tournament_bracket" and receipt.get("selected_record") == event
            and receipt.get("drawn_bracket") is False and type(receipt.get("entrant_count")) is int
            and receipt["entrant_count"] == record["entrants_after"] and type(receipt.get("rounds")) is int
            and receipt["rounds"] == 0 and type(names) is list and len(names) == record["entrants_after"]
            and all(type(name) is str and bool(name) for name in names)
            and names.count(record["native_name"]) == 1,
            "receipt must show the actual two entrants and no invented draw")
    require(type(checks) is list and all(type(check) is str for check in checks)
            and all(checks.count(check) == 1 for check in NPC_ENROLLMENT_CHECK_ORDER),
            "a required selection, review, receipt or persistence step is missing or repeated")
    positions = [checks.index(check) for check in NPC_ENROLLMENT_CHECK_ORDER]
    require(positions == sorted(positions), "native enrollment steps occurred out of order")
    entry_order = ["tournament entry packet enrolls actual player without new gold"] + NPC_ENROLLMENT_CHECK_ORDER[:23] + [
        "tournament withdrawal releases entry without minting prizes", NPC_ENROLLMENT_CHECK_ORDER[23]]
    require(all(checks.count(check) == 1 for check in entry_order)
            and [checks.index(check) for check in entry_order] == sorted(checks.index(check) for check in entry_order),
            "the original player entry and withdrawal must surround the exact NPC confirmation")
    save_order = ["save actual native tournament enrollment before disconnect",
                  "save and disconnect actual singleplayer session", "world fully disconnected",
                  "reopen saved test world", "saved singleplayer rejoins",
                  "native tournament enrollment survives actual reconnect"]
    require(all(checks.count(check) == 1 for check in save_order)
            and [checks.index(check) for check in save_order] == sorted(checks.index(check) for check in save_order),
            "the rejoined record must follow actual world closure and reload")
