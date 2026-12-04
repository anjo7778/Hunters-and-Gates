"""Validate the actual source-bound unpaid native re-entry inside the original full journey."""
from __future__ import annotations

import json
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
    "arm unpaid re-entry after the original train arrival",
    "bind unpaid re-entry to the existing native client connection",
    "reject unpaid re-entry through the actual native connection",
    "verify unpaid native rejection preserved the original ticket and wallet",
    "retain the actual unpaid native rejection wire receipt",
)
TRUE_FACTS = (
    "wallet_unchanged", "ticket_unchanged", "zero_active_trips", "unregistered_after",
    "movement_flags_unchanged", "native_body_unchanged", "no_fixture_packets", "no_fixture_mounts", "no_fixture_relocation",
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
    require(type(value.get("thread")) is str and 0 < len(value["thread"]) <= 128, "Native event thread is missing.")
    return value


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
    order = ("international_train_leg1_arrival screenshot captured", *CHECKS,
             "verify completed international_train itinerary", "buy actual return_train ticket")
    require(all(checks.count(name) == 1 for name in order)
            and all(checks.index(a) < checks.index(b) for a, b in zip(order, order[1:])),
            "Unpaid re-entry must occur after original arrival and before the unchanged paid return.")

    counts = mapping(value.get("counts"), "Actual native call counts")
    require(set(counts) == KINDS, "Native wire call inventory changed.")
    for kind, count in counts.items():
        integer(count, 0 if kind == "exit_called" else 1, 4096, "Actual " + kind + " count")
    require(counts["native_mount"] == 1 and counts["exit_called"] == 0, "Control retried a mount or used a server exit relocation.")
    total = integer(value.get("events_total"), 1, 65_536, "Actual native event count")
    require(sum(counts.values()) == total, "Native call accounting is inconsistent.")
    dropped = integer(value.get("events_dropped"), 0, total, "Dropped bounded native rows")
    events = value.get("events")
    require(type(events) is list and 1 <= len(events) <= 48 and len(events) + dropped == total,
            "Native observation retention accounting changed.")
    first, last = mapping(value.get("first"), "First actual calls"), mapping(value.get("last"), "Last actual calls")
    populated = KINDS - {"exit_called"}
    require(set(first) == set(last) == populated, "An original wire stage has no retained call.")
    for kind in populated:
        _row(first[kind], kind, total); _row(last[kind], kind, total)
        require(first[kind]["sequence"] <= last[kind]["sequence"]
                and first[kind]["elapsed_nanos"] <= last[kind]["elapsed_nanos"], "Native stage moved backwards.")
        if counts[kind] == 1:
            require(first[kind] == last[kind], "A single native call has conflicting snapshots.")
    previous, previous_nanos = 0, -1
    for row in events:
        row = mapping(row, "Retained native event")
        row = _row(row, row.get("kind"), total)
        require(row["kind"] in populated and row["sequence"] > previous, "Native retained event order changed.")
        require(row["elapsed_nanos"] >= previous_nanos, "Native retained event time moved backwards.")
        previous, previous_nanos = row["sequence"], row["elapsed_nanos"]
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
        require(type(rows["client_leave"].get("matched_before")) is bool and rows["client_leave"].get("unmounted_after") is True
                and rows["native_stop"].get("unmounted_after") is True, "Actual body-specific native unmount is missing.")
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

    require(first["client_leave"].get("matched_before") is True, "First actual rejection did not unmount its matching native body.")
    for a, b in (("client_ready", "native_update"), ("native_update", "native_packet"),
                 ("native_packet", "server_reject"), ("server_reject", "server_payload"),
                 ("server_payload", "client_dispatch"), ("client_dispatch", "native_stop"),
                 ("native_stop", "replay_clear"), ("replay_clear", "client_leave"),
                 ("position_correction", "client_position"), ("client_leave", "can_mount_denied")):
        require(first[a]["sequence"] < first[b]["sequence"], "Original native wire stages are out of order.")
    require(first["can_mount_denied"]["elapsed_nanos"] - first["client_dispatch"]["elapsed_nanos"] < 3_000_000_000,
            "Actual native remount denial was not witnessed during its unchanged three-second rejection.")
    return {"unpaid_native_reentry_verified": True}
