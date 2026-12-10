"""Validate the actual source-bound unpaid native re-entry inside the original full journey."""
from __future__ import annotations

import json
import math
import re
from uuid import UUID

from verify_city_smoke import finite_vector, integer, mapping, require

KINDS = frozenset({
    "client_ready", "native_mount", "native_update", "native_packet", "admission",
    "server_reject", "server_payload", "client_dispatch", "client_leave",
    "native_stop", "replay_clear", "position_correction", "client_position",
    "server_ack", "mount_blocked", "can_mount_denied", "exit_called",
})
CHECKS = (
    "confirm actual arrival and paid alighting armed unpaid re-entry",
    "verify unpaid re-entry kept the original client and clock",
    "reject unpaid re-entry through the actual native connection",
    "verify unpaid native rejection preserved the original ticket and wallet",
    "retain the actual unpaid native rejection wire receipt",
)
TRUE_FACTS = (
    "wallet_unchanged", "ticket_unchanged", "zero_active_trips", "unregistered_after",
    "movement_flags_unchanged", "native_body_unchanged", "paid_progress_unchanged", "no_fixture_packets", "no_fixture_mounts", "no_fixture_relocation",
)


def _uuid(value, context):
    require(type(value) is str, context + " must be a UUID.")
    try:
        require(str(UUID(value)) == value, context + " is not canonical.")
    except (ValueError, AttributeError) as error:
        raise ValueError(context + " is not a UUID.") from error
    return value


def _row(value, kind, total):
    value = mapping(value, "Actual native " + kind)
    require(len(value) <= 16 and value.get("kind") == kind, "Native event kind or field bound changed.")
    integer(value.get("sequence"), 1, total, "Native event sequence")
    integer(value.get("elapsed_nanos"), 0, 240_000_000_000, "Actual unpaid control wall interval")
    integer(value.get("arrival_elapsed_nanos"), value["elapsed_nanos"], 240_000_000_000, "Actual event since original arrival")
    require(type(value.get("thread")) is str and 0 < len(value["thread"]) <= 128, "Native event thread is missing.")
    return value


def _finite(value, context):
    require(type(value) in (int, float) and math.isfinite(value), context + " must be finite.")
    return value


def _readiness(value, side, count, platform, expected_exit):
    value = mapping(value, "Actual " + side + " alighting readiness")
    require(len(value) <= 32, "Alighting readiness exceeded its fixed field bound.")
    integer(value.get("observation"), 1, count, "Actual readiness observation")
    integer(value.get("elapsed_nanos"), 0, 240_000_000_000, "Actual readiness time")
    require(type(value.get("thread")) is str and 0 < len(value["thread"]) <= 128, "Readiness thread is absent.")
    flags = ("player_same", "dimension_same", "connection_same", "body_present",
             "body_fields_evaluated", "moving", "ready")
    flags += (("body_same", "ticket_same", "ticket_arrived", "public_registered", "native_riding", "window_open")
              if side == "server" else ("connection_present", "clock_present", "clock_same", "unmounted",
                                       "original_body_riding", "screen_clear", "alive", "position_evaluated", "can_open"))
    require(all(type(value.get(key)) is bool for key in flags), "Actual readiness predicates are missing.")
    require(value["body_fields_evaluated"] == value["body_present"], "Missing body fields were presented as evaluated.")
    require(type(value.get("platform")) is str and re.fullmatch(r"-?(0|[1-9][0-9]{0,18})", value["platform"])
            and -(2**63) <= int(value["platform"]) < 2**63, "Observed native platform is invalid.")
    door = integer(value.get("door_multiplier"), -(2**31), 2**31-1, "Observed native door multiplier")
    distance = _finite(value.get("exit_distance_squared"), "Actual exit distance")
    if side == "server" or value["position_evaluated"]:
        position = finite_vector(value.get("position"), 3, "Observed paid exit position")
        require(distance >= 0 and abs(sum((a-b)**2 for a, b in zip(position, expected_exit))-distance) < 1e-6,
                "Readiness exit distance does not describe the observed position.")
    else:
        require(value.get("position") == [] and distance == -1, "Unavailable client position was fabricated.")
    window = value["body_present"] and value["platform"] == platform and door > 0 and not value["moving"]
    if side == "server":
        integer(value.get("server_tick"), 0, 2**63-1, "Actual paid server tick")
        trips = integer(value.get("active_trips"), 0, 2**31-1, "Actual active player trips")
        window = window and value["body_same"]
        require(value["window_open"] is window and window, "Original arrival window was lost before arming.")
        require(value["player_same"] and value["dimension_same"] and value["connection_same"]
                and value["ticket_same"] and value["ticket_arrived"] and trips == 0,
                "Original arrival identity or completed-ticket authority changed while awaiting alighting.")
        ready = (value["player_same"] and value["dimension_same"] and value["connection_same"]
                 and value["ticket_same"] and value["ticket_arrived"] and trips == 0 and window
                 and not value["public_registered"] and not value["native_riding"] and distance < 9)
    else:
        integer(value.get("client_tick"), -1, 2**63-1, "Actual paid client tick")
        if value["clock_present"]:
            _uuid(value.get("clock_session"), "Observed original native clock")
        else:
            require(value.get("clock_session") == "", "An absent original clock was fabricated.")
        ready = (value["player_same"] and value["dimension_same"] and value["connection_present"]
                 and value["connection_same"] and value["clock_present"] and value["clock_same"]
                 and value["unmounted"] and not value["original_body_riding"] and value["screen_clear"]
                 and value["alive"] and value["position_evaluated"] and 0 <= distance < 9
                 and window and value["can_open"])
    require(value["ready"] is ready, "Stored readiness differs from its actual component predicates.")
    return value


def _arming(value, leg, player):
    proof = mapping(value.get("arming"), "Original arrival and once-only paid alighting")
    require(proof.get("kind") == "original_arrival_then_paid_alighting_v1" and proof.get("armed") is True,
            "Unpaid control was not armed from the original arrival.")
    for key in ("player", "ticket", "vehicle", "platform", "dimension"):
        require(proof.get(key) == value.get(key), "Arrival witness replaced the original " + key + ".")
    require(proof["player"] == player and proof.get("arrival_tick") == leg["arrival_tick"],
            "Arrival witness does not match the original paid leg.")
    distance = _finite(proof.get("paid_travelled_metres"), "Frozen original paid distance")
    require(distance >= 0 and distance == leg["travelled_metres"], "Unpaid movement earned original paid distance.")
    alighting = mapping(leg.get("alighting"), "Original once-only paid platform assertion")
    expected = finite_vector(proof.get("expected_exit"), 3, "Original generated exit")
    require(expected == finite_vector(alighting.get("expected_platform_position"), 3, "Original alighting platform"),
            "Arrival witness changed the generated paid exit.")
    counts = mapping(proof.get("readiness_counts"), "Actual alighting observation counts")
    first, last = mapping(proof.get("first"), "First actual alighting predicates"), mapping(proof.get("last"), "Last actual alighting predicates")
    require(set(counts) == set(first) == set(last) == {"server", "client"}, "Alighting observation inventory changed.")
    for side in ("server", "client"):
        count = integer(counts[side], 1, 65_536, "Actual readiness count")
        a = _readiness(first[side], side, count, value["platform"], expected)
        b = _readiness(last[side], side, count, value["platform"], expected)
        require(a["observation"] == 1 and b["observation"] == count
                and a["elapsed_nanos"] <= b["elapsed_nanos"] and b["ready"] is True,
                "Actual paid alighting never became ready or its order changed.")
        if count == 1:
            require(a == b, "One readiness observation has conflicting values.")
    require(first["server"]["server_tick"] == leg["arrival_tick"], "Pending observation missed the first actual ARRIVED transition.")
    require(last["client"]["clock_session"] == value["clock_session"], "Arming replaced the paid native clock.")
    client = mapping(proof.get("paid_client"), "Once-only original client exit sample")
    client_ready = _readiness(client.get("readiness"), "client", counts["client"], value["platform"], expected)
    require(client_ready["ready"] is True
            and first["client"]["elapsed_nanos"] <= client_ready["elapsed_nanos"] <= last["client"]["elapsed_nanos"]
            and client.get("client_tick") == client_ready["client_tick"]
            and finite_vector(client.get("position"), 3, "Original client exit sample") == client_ready["position"],
            "Paid client exit was not captured during actual natural unmount.")
    client_at = integer(client.get("elapsed_nanos"), client_ready["elapsed_nanos"], 240_000_000_000, "Paid client predicate time")
    server = mapping(proof.get("paid_server"), "Once-only original server platform assertion")
    require(server.get("readiness") == last["server"]
            and {key: item for key, item in server.items() if key not in {"elapsed_nanos", "readiness"}} == alighting,
            "Original paid server assertion was overwritten by later unpaid movement.")
    server_at = integer(server.get("elapsed_nanos"), max(client_at, last["server"]["elapsed_nanos"]), 240_000_000_000, "Paid server predicate time")
    require(alighting.get("native_vehicle") == value["vehicle"] and alighting.get("destination_platform") == value["platform"]
            and alighting.get("client_position_after_exit") == client["position"]
            and alighting.get("client_tick_after_exit") == client["client_tick"]
            and alighting.get("server_tick") == value["server_tick"] == last["server"]["server_tick"]
            and alighting.get("server_position") == last["server"]["position"] == value["position_before"],
            "Paid client/server witnesses do not describe the same original exit before arming.")
    actual_distance = _finite(alighting.get("distance_squared"), "Original platform assertion distance")
    require(0 <= actual_distance < 9 and actual_distance == last["server"]["exit_distance_squared"],
            "Original paid platform distance predicate failed.")
    armed_at = integer(proof.get("armed_elapsed_nanos"), server_at, 240_000_000_000, "Actual negative control arm")
    integer(proof.get("input_count"), 1, 65_536, "Ordinary unpaid movement input count")
    movement = mapping(proof.get("first_input"), "First actual unpaid movement input")
    input_at = integer(movement.get("elapsed_nanos"), armed_at, 240_000_000_000, "First unpaid input time")
    require(client_at < input_at and server_at < input_at and movement.get("vehicle") == value["vehicle"],
            "Unpaid input preceded the original paid alighting assertions.")
    integer(movement.get("client_tick"), client["client_tick"], 2**63-1, "First unpaid input client tick")
    finite_vector(movement.get("position"), 3, "Actual position before first unpaid input")
    return armed_at, input_at


def _native_unmount(value, first, counts, player):
    """Require the actual stop, or the same mounted body's native pre-dispatch clear."""
    leave, dispatch, replay = first["client_leave"], first["client_dispatch"], first["replay_clear"]
    direct = value.get("native_direct_ride_writes", [])
    require(type(direct) is list and len(direct) <= 4, "Native direct-write observation bound changed.")
    if leave["matched_before"]:
        require(leave["unmounted_before"] is False and counts["native_stop"] > 0 and not direct,
                "Matching rejection must retain its actual native stop without an unrelated earlier clear.")
        require(dispatch["sequence"] < first["native_stop"]["sequence"] < replay["sequence"],
                "The actual matching native stop did not occur inside rejection dispatch.")
        return

    require(leave["unmounted_before"] is True and counts["native_stop"] == 0 and len(direct) == 1,
            "Already-unmounted rejection requires its sole observed native clear, without an invented stop.")
    clear = mapping(direct[0], "Actual original-body native movePlayer clear")
    require(len(clear) <= 20, "Native direct-write field bound changed.")
    require(clear.get("vehicle") == value["vehicle"] and int(value["vehicle"]) != 0
            and clear.get("assigned_vehicle") == "0"
            and clear.get("original_body_riding_before") is True
            and clear.get("original_body_riding_after") is False
            and clear.get("unmounted_after") is True and clear.get("rejection_dispatch") is False,
            "The native write did not clear this exact nonzero body before rejection dispatch.")
    require(clear.get("player") == player and clear.get("dimension") == value["dimension"]
            and clear.get("clock_session") == value["clock_session"]
            and clear.get("current_connection") is True and clear.get("client_thread") is True,
            "The native clear changed the original rider, client connection, dimension or clock.")
    require(type(clear.get("thread")) is str and 0 < len(clear["thread"]) <= 128,
            "Native direct-write thread is missing.")
    mount, update = first["native_mount"], first["native_update"]
    integer(clear.get("wire_sequence"), max(mount["sequence"], update["sequence"]), dispatch["sequence"] - 1,
            "Native clear after this sole mount/update and before rejection dispatch")
    elapsed = integer(clear.get("elapsed_nanos"), max(mount["elapsed_nanos"], update["elapsed_nanos"]),
                      dispatch["elapsed_nanos"], "Actual native clear wall interval")
    integer(clear.get("arrival_elapsed_nanos"), max(elapsed, mount["arrival_elapsed_nanos"], update["arrival_elapsed_nanos"]),
            dispatch["arrival_elapsed_nanos"], "Actual native clear since original arrival")


def validate(result):
    journeys = mapping(result.get("journeys"), "Original journey receipts")
    value = mapping(journeys.get("unpaid_native_reentry"), "Actual unpaid native re-entry")
    encoded = json.dumps(value, allow_nan=False, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
    require(len(encoded) <= 65_536 and value.get("byte_limit") == 65_536, "Unpaid native receipt is oversized.")
    require(value.get("schema") == 1 and type(value.get("schema")) is int
            and value.get("kind") == "native_unpaid_reentry_wire_v1" and value.get("status") == "pass",
            "Actual unpaid native wire control is missing or incomplete.")
    source = result.get("source_commit")
    require(type(source) is str and re.fullmatch(r"[0-9a-f]{40}", source)
            and value.get("source_commit") == source, "Unpaid native evidence belongs to another tested source.")
    player = _uuid(value.get("player"), "Unpaid original player")
    _uuid(value.get("clock_session"), "Existing native clock session")
    original = mapping(journeys.get("international_train_journey"), "Original completed train")
    leg = original["legs"][0]
    require(value.get("ticket") == original["ticket"] and value.get("original_status") == "ARRIVED"
            and value.get("vehicle") == leg["native_vehicle"] and value.get("platform") == leg["destination_platform"],
            "Unpaid control replaced the original arrived ticket, body or platform.")
    owners = {body["owner"] for body in journeys["original_vehicle_gallery"]["models"]}
    require(owners == {player}, "Unpaid control replaced the original customer.")
    require(type(value.get("siding")) is str and re.fullmatch(r"-?[1-9][0-9]{0,18}", value["siding"])
            and -(2**63) <= int(value["siding"]) < 2**63, "Original native siding is invalid.")
    require(value.get("dimension") == "minecraft:overworld", "Unpaid control changed its original dimension.")
    integer(value.get("server_tick"), leg["arrival_tick"], original["arrival_tick"], "Control after original arrival")
    require(value.get("wallet_before") == original["gold_after"], "Unpaid control does not use the original post-fare wallet.")
    finite_vector(value.get("position_before"), 3, "Original alighted player")
    require(all(value.get(key) is True for key in TRUE_FACTS), "Unpaid control changed a ticket, money, ownership or fixture action.")
    require(value.get("ordinary_step_limit_millis") == 240_000 and value.get("retained_limit") == 48
            and value.get("errors") == 0 and type(value.get("errors")) is int, "Original control bound or observation availability changed.")
    checks = result.get("checks")
    require(type(checks) is list and all(checks.count(name) == 1 for name in CHECKS), "Actual unpaid native steps are missing or duplicated.")
    order = ("native doors and destination alighting for international_train leg 1",
             "international_train leg 1 native client disembarked",
             "verify actual transfer platform for international_train leg 1", *CHECKS,
             "request international_train_leg1_arrival screenshot", "international_train_leg1_arrival screenshot captured",
             "verify completed international_train itinerary", "buy actual return_train ticket")
    require(all(checks.count(name) == 1 for name in order)
            and all(checks.index(a) < checks.index(b) for a, b in zip(order, order[1:])),
            "Original paid exit must be confirmed before completed unpaid control, arrival capture and the unchanged paid return.")
    armed_at, input_at = _arming(value, leg, player)

    counts = mapping(value.get("counts"), "Actual native call counts")
    require(set(counts) == KINDS, "Native wire call inventory changed.")
    for kind, count in counts.items():
        integer(count, 0 if kind in {"exit_called", "native_stop"} else 1, 4096, "Actual " + kind + " count")
    require(counts["native_mount"] == 1 and counts["exit_called"] == 0, "Control retried a mount or used a server exit relocation.")
    total = integer(value.get("events_total"), 1, 65_536, "Actual native event count")
    require(sum(counts.values()) == total, "Native call accounting is inconsistent.")
    dropped = integer(value.get("events_dropped"), 0, total, "Dropped bounded native rows")
    events = value.get("events")
    require(type(events) is list and 1 <= len(events) <= 48 and len(events) + dropped == total,
            "Native observation retention accounting changed.")
    first, last = mapping(value.get("first"), "First actual calls"), mapping(value.get("last"), "Last actual calls")
    populated = {kind for kind, count in counts.items() if count > 0}
    require(set(first) == set(last) == populated, "An original wire stage has no retained call.")
    for kind in populated:
        _row(first[kind], kind, total); _row(last[kind], kind, total)
        require(armed_at <= first[kind]["arrival_elapsed_nanos"] <= last[kind]["arrival_elapsed_nanos"],
                "A native wire event preceded actual paid-alighting arming.")
        require(first[kind]["sequence"] <= last[kind]["sequence"]
                and first[kind]["elapsed_nanos"] <= last[kind]["elapsed_nanos"], "Native stage moved backwards.")
        if counts[kind] == 1:
            require(first[kind] == last[kind], "A single native call has conflicting snapshots.")
    previous, previous_nanos, previous_arrival_nanos = 0, -1, -1
    for row in events:
        row = mapping(row, "Retained native event")
        row = _row(row, row.get("kind"), total)
        require(row["kind"] in populated and row["sequence"] > previous, "Native retained event order changed.")
        require(row["elapsed_nanos"] >= previous_nanos, "Native retained event time moved backwards.")
        require(row["arrival_elapsed_nanos"] >= previous_arrival_nanos, "Native arrival-relative event order changed.")
        previous, previous_nanos, previous_arrival_nanos = row["sequence"], row["elapsed_nanos"], row["arrival_elapsed_nanos"]
        require(first[row["kind"]]["sequence"] <= row["sequence"] <= last[row["kind"]]["sequence"],
                "Native event lies outside its actual first/last calls.")
    require(events[-1]["sequence"] == total, "Native receipt omitted its last actual observation.")

    for rows in (first, last):
        for kind in ("native_mount", "native_update", "native_packet", "server_reject", "server_payload",
                     "client_dispatch", "client_leave", "mount_blocked", "can_mount_denied"):
            require(rows[kind].get("vehicle") == value["vehicle"], "Native wire event borrowed a different body.")
        require(rows["native_packet"].get("siding") == value["siding"]
                and rows["native_packet"].get("player") == player, "Native packet did not belong to the original player/body.")
        require(rows["client_ready"].get("current_connection") is True and rows["client_ready"].get("unmounted") is True
                and rows["client_ready"].get("clock_session") == value["clock_session"], "Original client/clock was replaced.")
        require(rows["native_mount"].get("original_unmounted") is True and rows["native_mount"].get("original_mounted") is True
                and rows["native_update"].get("dismount") is False, "Actual native mount and its own initial request are required.")
        require(rows["admission"].get("allowed") is False and rows["admission"].get("registered_after") is False
                and rows["server_reject"].get("registered") is False
                and rows["server_reject"].get("reason") == "Buy a valid ticket before entering this service.",
                "The actual native unpaid request was not rejected before registration.")
        require(rows["server_payload"].get("has_connection") is True
                and rows["server_payload"].get("dimension") == value["dimension"], "Actual server rejection payload is missing.")
        require(rows["client_dispatch"].get("current_connection") is True and rows["client_dispatch"].get("client_thread") is True
                and rows["client_dispatch"].get("dimension") == value["dimension"], "Rejection did not reach the current registered client receiver.")
        leave = rows["client_leave"]
        require(type(leave.get("matched_before")) is bool and type(leave.get("unmounted_before")) is bool
                and leave["matched_before"] is not leave["unmounted_before"] and leave.get("unmounted_after") is True,
                "Actual body-specific rejection did not begin matching or already unmounted and finish unmounted.")
        if counts["native_stop"]:
            require(rows["native_stop"].get("unmounted_after") is True, "The actual native stop did not unmount.")
        else:
            require(leave["matched_before"] is False, "Matching native rejection omitted its actual stop.")
        require(rows["replay_clear"].get("original_argument_null") is True and rows["replay_clear"].get("unmounted") is True,
                "Original native position replay was not cleared.")
        require(rows["mount_blocked"].get("original_return") is True
                and rows["can_mount_denied"].get("original_return") is False
                and rows["can_mount_denied"].get("same_call_blocked") is True
                and rows["can_mount_denied"].get("unmounted") is True, "Native remount denial was not observed on its original call.")
        correction = rows["position_correction"]
        require(correction.get("original_connection") is True, "Position correction used another server connection.")
        operands = finite_vector(correction.get("operands"), 3, "Original correction operands")
        require(operands == finite_vector(correction.get("authoritative_position"), 3, "Authoritative position at correction"),
                "Rejection teleported to a requested destination instead of current authority.")
        finite_vector(rows["server_reject"].get("position"), 3, "Position at actual server rejection")
        finite_vector(rows["server_ack"].get("position"), 3, "Position at actual vanilla acknowledgement")
        position = rows["client_position"]
        require(position.get("absolute") is True
                and finite_vector(position.get("packet_position"), 3, "Actual vanilla packet position") == operands
                and finite_vector(position.get("applied_position"), 3, "Actual client position after packet") == operands,
                "Actual vanilla correction did not preserve the authoritative position.")
        identifier = integer(position.get("teleport_id"), 0, 2**31-1, "Actual vanilla teleport ID")
        require(rows["server_ack"].get("teleport_id") == identifier, "The original client did not acknowledge that exact position packet.")

    require(input_at <= first["native_update"]["arrival_elapsed_nanos"]
            and input_at <= first["native_mount"]["arrival_elapsed_nanos"],
            "Native unpaid mounting preceded the original ordinary movement input.")
    _native_unmount(value, first, counts, player)
    for a, b in (("client_ready", "native_update"), ("native_update", "native_packet"),
                 ("native_packet", "server_reject"), ("server_reject", "server_payload"),
                 ("server_payload", "client_dispatch"), ("client_dispatch", "replay_clear"),
                 ("replay_clear", "client_leave"),
                 ("position_correction", "client_position"), ("client_leave", "can_mount_denied")):
        require(first[a]["sequence"] < first[b]["sequence"], "Original native wire stages are out of order.")
    require(first["can_mount_denied"]["elapsed_nanos"] - first["client_dispatch"]["elapsed_nanos"] < 3_000_000_000,
            "Actual native remount denial was not witnessed during its unchanged three-second rejection.")
    return {"unpaid_native_reentry_verified": True}
