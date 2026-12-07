"""Synthetic validator controls only; none of these documents are native execution evidence."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_boarding_rejection as gate


def fixture():
    player, ticket, clock = (str(UUID(int=value)) for value in (1, 300, 2))
    vehicle, siding, platform, dimension = "123", "10", "12", "minecraft:overworld"
    position = [100.25, 85.0, 20.5]
    facts = {
        "client_ready": {"current_connection": True, "unmounted": True, "clock_session": clock},
        "native_update": {"vehicle": vehicle, "dismount": False},
        "native_mount": {"vehicle": vehicle, "original_unmounted": True, "original_mounted": True},
        "native_packet": {"vehicle": vehicle, "siding": siding, "player": player},
        "server_reject": {"vehicle": vehicle, "reason": "Buy a valid ticket before entering this service.",
                          "registered": False, "position": position},
        "server_payload": {"vehicle": vehicle, "dimension": dimension, "has_connection": True},
        "position_correction": {"operands": position, "authoritative_position": position,
                                "yaw": 0.0, "pitch": 0.0, "original_connection": True},
        "admission": {"allowed": False, "registered_after": False},
        "client_dispatch": {"vehicle": vehicle, "dimension": dimension, "current_connection": True, "client_thread": True},
        "native_stop": {"unmounted_after": True},
        "replay_clear": {"original_argument_null": True, "unmounted": True},
        "client_leave": {"vehicle": vehicle, "matched_before": True, "unmounted_before": False, "unmounted_after": True},
        "mount_blocked": {"vehicle": vehicle, "original_return": True},
        "can_mount_denied": {"vehicle": vehicle, "original_return": False, "same_call_blocked": True, "unmounted": True},
        "client_position": {"teleport_id": 17, "packet_position": position, "applied_position": position, "absolute": True},
        "server_ack": {"teleport_id": 17, "position": position},
    }
    rows = []
    for sequence, (kind, value) in enumerate(facts.items(), 1):
        rows.append({**deepcopy(value), "kind": kind, "sequence": sequence,
                     "elapsed_nanos": sequence * 1_000_000, "arrival_elapsed_nanos": 6_000_000 + sequence * 1_000_000,
                     "thread": "original client/server thread"})
    first = {row["kind"]: deepcopy(row) for row in rows}
    last = deepcopy(first)
    server_first = {
        "server_tick": 300, "player_same": True, "connection_same": True, "dimension_same": True,
        "ticket_same": True, "ticket_arrived": True, "active_trips": 0, "body_present": True,
        "body_same": True, "body_fields_evaluated": True, "platform": platform, "door_multiplier": 1,
        "moving": False, "public_registered": False, "native_riding": True, "position": position,
        "exit_distance_squared": 0.0, "window_open": True, "ready": False,
        "observation": 1, "elapsed_nanos": 1_000_000, "thread": "original server thread",
    }
    server_last = {**deepcopy(server_first), "server_tick": 305, "native_riding": False, "ready": True,
                   "observation": 2, "elapsed_nanos": 4_000_000}
    client_ready = {
        "client_tick": 303, "player_same": True, "dimension_same": True, "connection_present": True,
        "connection_same": True, "clock_present": True, "clock_same": True, "clock_session": clock,
        "unmounted": True, "original_body_riding": False, "screen_clear": True, "alive": True,
        "position_evaluated": True, "position": position, "exit_distance_squared": 0.0,
        "body_present": True, "body_fields_evaluated": True, "platform": platform, "door_multiplier": 1,
        "moving": False, "can_open": True, "ready": True, "observation": 1,
        "elapsed_nanos": 2_000_000, "thread": "original client thread",
    }
    alighting = {
        "journey": "international_train", "leg": 1, "native_vehicle": vehicle, "destination_platform": platform,
        "expected_platform_position": position, "server_position": position, "server_tick": 305, "distance_squared": 0.0,
        "client_position_after_exit": position, "client_tick_after_exit": 303,
    }
    arming = {
        "kind": "original_arrival_then_paid_alighting_v1", "armed": True, "player": player,
        "ticket": ticket, "vehicle": vehicle, "platform": platform, "dimension": dimension,
        "arrival_tick": 300, "paid_travelled_metres": 2000.5, "expected_exit": position,
        "readiness_counts": {"server": 2, "client": 1},
        "first": {"server": server_first, "client": deepcopy(client_ready)},
        "last": {"server": server_last, "client": deepcopy(client_ready)},
        "paid_client": {"position": position, "client_tick": 303, "elapsed_nanos": 3_000_000, "readiness": deepcopy(client_ready)},
        "paid_server": {**deepcopy(alighting), "elapsed_nanos": 5_000_000, "readiness": deepcopy(server_last)},
        "armed_elapsed_nanos": 6_000_000, "input_count": 1,
        "first_input": {"elapsed_nanos": 7_500_000, "client_tick": 304, "position": position, "vehicle": vehicle},
    }
    value = {
        "schema": 1, "kind": "native_unpaid_reentry_wire_v1", "status": "pass", "source_commit": "a" * 40,
        "player": player, "ticket": ticket, "original_status": "ARRIVED", "vehicle": vehicle,
        "siding": siding, "platform": platform, "dimension": dimension, "clock_session": clock,
        "server_tick": 305, "position_before": position, "wallet_before": 799900, "arming": arming,
        **{key: True for key in gate.TRUE_FACTS},
        "ordinary_step_limit_millis": 240_000, "byte_limit": 65_536, "retained_limit": 48,
        "events_total": len(rows), "events_dropped": 0, "errors": 0,
        "counts": {kind: int(kind != "exit_called") for kind in gate.KINDS},
        "first": first, "last": last, "events": rows,
    }
    return {
        "source_commit": "a" * 40,
        "checks": ["native doors and destination alighting for international_train leg 1",
                   "international_train leg 1 native client disembarked",
                   "verify actual transfer platform for international_train leg 1", *gate.CHECKS,
                   "request international_train_leg1_arrival screenshot", "international_train_leg1_arrival screenshot captured",
                   "verify completed international_train itinerary", "buy actual return_train ticket"],
        "journeys": {
            "unpaid_native_reentry": value,
            "international_train_journey": {"ticket": ticket, "gold_after": 799900, "arrival_tick": 1000,
                "legs": [{"arrival_tick": 300, "native_vehicle": vehicle, "destination_platform": platform,
                          "travelled_metres": 2000.5, "alighting": deepcopy(alighting)}]},
            "original_vehicle_gallery": {"models": [{"owner": player}]},
        },
    }


def mutate_row(result, kind, key, value):
    receipt = result["journeys"]["unpaid_native_reentry"]
    for row in [receipt["first"][kind], receipt["last"][kind], *receipt["events"]]:
        if row["kind"] == kind:
            row[key] = deepcopy(value)


def native_clear_fixture():
    """Synthetic model of the donor's observed clear; never native run evidence."""
    result = fixture()
    receipt = result["journeys"]["unpaid_native_reentry"]
    rows = [row for row in receipt["events"] if row["kind"] != "native_stop"]
    for sequence, row in enumerate(rows, 1):
        row["sequence"] = sequence
    receipt["events"] = rows
    receipt["events_total"] = len(rows)
    receipt["counts"]["native_stop"] = 0
    receipt["first"] = {row["kind"]: deepcopy(row) for row in rows}
    receipt["last"] = deepcopy(receipt["first"])
    mutate_row(result, "client_leave", "matched_before", False)
    mutate_row(result, "client_leave", "unmounted_before", True)
    mount, update = receipt["first"]["native_mount"], receipt["first"]["native_update"]
    receipt["native_direct_ride_writes"] = [{
        "vehicle": receipt["vehicle"], "assigned_vehicle": "0",
        "original_body_riding_before": True, "original_body_riding_after": False,
        "unmounted_after": True, "rejection_dispatch": False,
        "player": receipt["player"], "dimension": receipt["dimension"],
        "clock_session": receipt["clock_session"], "current_connection": True,
        "client_thread": True, "thread": "original client thread",
        "wire_sequence": max(mount["sequence"], update["sequence"]),
        "elapsed_nanos": max(mount["elapsed_nanos"], update["elapsed_nanos"]) + 100_000,
        "arrival_elapsed_nanos": max(mount["arrival_elapsed_nanos"], update["arrival_elapsed_nanos"]) + 100_000,
    }]
    return result


class NativeBoardingRejectionTests(unittest.TestCase):
    def test_complete_synthetic_contract_is_only_validator_input(self):
        self.assertEqual(gate.validate(fixture()), {"unpaid_native_reentry_verified": True})

    def test_observed_native_clear_before_dispatch_keeps_the_complete_denial_contract(self):
        self.assertEqual(gate.validate(native_clear_fixture()), {"unpaid_native_reentry_verified": True})

    def test_already_unmounted_without_the_original_native_transition_fails(self):
        for replacement in (None, [], [None], [{"assigned_vehicle": "0"}]):
            result = native_clear_fixture()
            receipt = result["journeys"]["unpaid_native_reentry"]
            if replacement is None:
                del receipt["native_direct_ride_writes"]
            else:
                receipt["native_direct_ride_writes"] = replacement
            with self.subTest(replacement=replacement), self.assertRaises(ValueError):
                gate.validate(result)

    def test_native_clear_must_belong_to_the_exact_original_body_rider_and_client(self):
        for key, value in {
            "vehicle": "999", "assigned_vehicle": "999", "original_body_riding_before": False,
            "original_body_riding_after": True, "unmounted_after": False, "rejection_dispatch": True,
            "player": str(UUID(int=9)), "dimension": "minecraft:the_nether",
            "clock_session": str(UUID(int=99)), "current_connection": False, "client_thread": False,
        }.items():
            result = native_clear_fixture()
            result["journeys"]["unpaid_native_reentry"]["native_direct_ride_writes"][0][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                gate.validate(result)

    def test_unrelated_or_late_native_clear_cannot_replace_this_attempt(self):
        for key, value in (
            ("wire_sequence", 1), ("wire_sequence", 9),
            ("elapsed_nanos", 1_000_000), ("elapsed_nanos", 9_100_000),
            ("arrival_elapsed_nanos", 7_000_000), ("arrival_elapsed_nanos", 15_100_000),
        ):
            result = native_clear_fixture()
            result["journeys"]["unpaid_native_reentry"]["native_direct_ride_writes"][0][key] = value
            with self.subTest(key=key, value=value), self.assertRaises(ValueError):
                gate.validate(result)
        result = native_clear_fixture()
        writes = result["journeys"]["unpaid_native_reentry"]["native_direct_ride_writes"]
        writes.append(deepcopy(writes[0]))
        with self.assertRaises(ValueError):
            gate.validate(result)

    def test_native_clear_cannot_invent_a_stop_or_omit_denial_and_authoritative_correction(self):
        for kind, key, value in (
            ("client_leave", "matched_before", True), ("client_leave", "unmounted_before", False),
            ("admission", "allowed", True), ("admission", "registered_after", True),
            ("server_reject", "registered", True), ("server_reject", "reason", "Accepted paid ticket"),
            ("replay_clear", "original_argument_null", False), ("can_mount_denied", "same_call_blocked", False),
            ("position_correction", "original_connection", False), ("server_ack", "teleport_id", 99),
            ("native_packet", "vehicle", "999"), ("client_dispatch", "vehicle", "999"),
        ):
            result = native_clear_fixture(); mutate_row(result, kind, key, value)
            with self.subTest(kind=kind, key=key), self.assertRaises(ValueError):
                gate.validate(result)
        for kind in ("position_correction", "client_position", "server_ack"):
            result = native_clear_fixture()
            del result["journeys"]["unpaid_native_reentry"]["first"][kind]
            with self.subTest(missing=kind), self.assertRaises(ValueError):
                gate.validate(result)
        result = fixture()
        result["journeys"]["unpaid_native_reentry"]["native_direct_ride_writes"] = native_clear_fixture()["journeys"]["unpaid_native_reentry"]["native_direct_ride_writes"]
        with self.assertRaises(ValueError):
            gate.validate(result)

    def test_second_authentic_mount_is_rejected_even_when_its_accounting_is_consistent(self):
        result = native_clear_fixture()
        receipt = result["journeys"]["unpaid_native_reentry"]
        mount = deepcopy(receipt["first"]["native_mount"])
        mount.update(sequence=receipt["events_total"] + 1,
                     elapsed_nanos=receipt["events"][-1]["elapsed_nanos"] + 1,
                     arrival_elapsed_nanos=receipt["events"][-1]["arrival_elapsed_nanos"] + 1)
        receipt["events"].append(mount)
        receipt["last"]["native_mount"] = deepcopy(mount)
        receipt["counts"]["native_mount"] += 1
        receipt["events_total"] += 1
        with self.assertRaises(ValueError):
            gate.validate(result)

    def test_missing_observer_or_any_original_wire_stage_fails(self):
        result = fixture()
        del result["journeys"]["unpaid_native_reentry"]
        with self.assertRaises(ValueError):
            gate.validate(result)
        for kind in gate.KINDS - {"exit_called"}:
            result = fixture()
            del result["journeys"]["unpaid_native_reentry"]["first"][kind]
            with self.subTest(kind=kind), self.assertRaises(ValueError):
                gate.validate(result)

        for key in ("arming",):
            result = fixture()
            del result["journeys"]["unpaid_native_reentry"][key]
            with self.subTest(missing=key), self.assertRaises(ValueError):
                gate.validate(result)
        for key in ("paid_client", "paid_server", "first_input", "first", "last", "readiness_counts"):
            result = fixture()
            del result["journeys"]["unpaid_native_reentry"]["arming"][key]
            with self.subTest(missing=key), self.assertRaises(ValueError):
                gate.validate(result)

    def test_wrong_source_owner_original_ticket_body_platform_or_wallet_fails(self):
        for key, value in {
            "source_commit": "b" * 40, "player": str(UUID(int=9)), "ticket": str(UUID(int=999)),
            "vehicle": "999", "platform": "999", "wallet_before": 799901, "original_status": "RESERVED",
        }.items():
            result = fixture(); result["journeys"]["unpaid_native_reentry"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                gate.validate(result)

    def test_no_money_ticket_authority_or_fixture_shortcut_can_be_accepted(self):
        for key in gate.TRUE_FACTS:
            result = fixture(); result["journeys"]["unpaid_native_reentry"][key] = False
            with self.subTest(key=key), self.assertRaises(ValueError):
                gate.validate(result)

        for section, key, value in (
            (None, "armed", False), (None, "arrival_tick", 301), (None, "paid_travelled_metres", 2001.5),
            (None, "armed_elapsed_nanos", 4_000_000), (None, "input_count", 0),
            ("first_input", "elapsed_nanos", 2_000_000), ("first_input", "vehicle", "999"),
            ("paid_client", "elapsed_nanos", 8_000_000), ("paid_server", "elapsed_nanos", 8_000_000),
            ("paid_server", "server_position", [999.0, 85.0, 20.5]),
        ):
            result = fixture(); proof = result["journeys"]["unpaid_native_reentry"]["arming"]
            (proof if section is None else proof[section])[key] = value
            with self.subTest(section=section, key=key), self.assertRaises(ValueError):
                gate.validate(result)
        for side, key, value in (
            ("server", "body_same", False), ("server", "public_registered", True),
            ("server", "native_riding", True), ("server", "door_multiplier", 0),
            ("server", "platform", "999"), ("server", "moving", True),
            ("client", "unmounted", False), ("client", "connection_same", False),
            ("client", "clock_same", False), ("client", "original_body_riding", True),
        ):
            result = fixture()
            result["journeys"]["unpaid_native_reentry"]["arming"]["last"][side][key] = value
            with self.subTest(side=side, key=key), self.assertRaises(ValueError):
                gate.validate(result)

    def test_actual_server_admission_and_registered_client_handler_are_required(self):
        for kind, key, value in (
            ("admission", "allowed", True), ("admission", "registered_after", True),
            ("server_reject", "registered", True), ("server_reject", "reason", "other rejection"),
            ("server_payload", "has_connection", False), ("client_dispatch", "current_connection", False),
            ("client_dispatch", "dimension", "minecraft:the_nether"), ("client_dispatch", "client_thread", False),
            ("native_packet", "player", str(UUID(int=9))), ("native_packet", "siding", "999"),
        ):
            result = fixture(); mutate_row(result, kind, key, value)
            with self.subTest(kind=kind, key=key), self.assertRaises(ValueError):
                gate.validate(result)

    def test_actual_original_unmount_replay_clear_and_same_call_denial_are_required(self):
        for kind, key, value in (
            ("native_mount", "original_unmounted", False), ("native_update", "dismount", True),
            ("client_leave", "matched_before", False), ("native_stop", "unmounted_after", False),
            ("replay_clear", "original_argument_null", False), ("mount_blocked", "original_return", False),
            ("can_mount_denied", "original_return", True), ("can_mount_denied", "same_call_blocked", False),
            ("can_mount_denied", "unmounted", False),
        ):
            result = fixture(); mutate_row(result, kind, key, value)
            with self.subTest(kind=kind, key=key), self.assertRaises(ValueError):
                gate.validate(result)

    def test_a_foreign_body_event_cannot_certify_this_rejection(self):
        for kind in ("native_mount", "native_packet", "server_payload", "client_dispatch", "client_leave", "can_mount_denied"):
            result = fixture(); mutate_row(result, kind, "vehicle", "999")
            with self.subTest(kind=kind), self.assertRaises(ValueError):
                gate.validate(result)

    def test_free_exit_position_or_missing_vanilla_ack_fails(self):
        for kind, key, value in (
            ("position_correction", "operands", [5000.0, 85.0, 20.5]),
            ("position_correction", "original_connection", False),
            ("client_position", "packet_position", [5000.0, 85.0, 20.5]),
            ("client_position", "applied_position", [5000.0, 85.0, 20.5]),
            ("client_position", "absolute", False), ("server_ack", "teleport_id", 18),
        ):
            result = fixture(); mutate_row(result, kind, key, value)
            with self.subTest(kind=kind, key=key), self.assertRaises(ValueError):
                gate.validate(result)

    def test_missing_or_reordered_real_fixture_steps_fail(self):
        result = fixture(); result["checks"].remove(gate.CHECKS[2])
        with self.assertRaises(ValueError):
            gate.validate(result)
        result = fixture(); result["checks"][0], result["checks"][1] = result["checks"][1], result["checks"][0]
        with self.assertRaises(ValueError):
            gate.validate(result)

    def test_count_retention_errors_and_completed_status_are_strict(self):
        for key, value in (
            ("errors", 1), ("events_dropped", 1), ("events_total", 17),
            ("retained_limit", 100), ("ordinary_step_limit_millis", 300_000), ("status", "observing"),
        ):
            result = fixture(); result["journeys"]["unpaid_native_reentry"][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                gate.validate(result)
        result = fixture(); result["journeys"]["unpaid_native_reentry"]["counts"]["native_mount"] = 2
        with self.assertRaises(ValueError):
            gate.validate(result)

    def test_rejection_timer_cannot_be_replaced_by_a_later_query(self):
        result = fixture()
        for kind, elapsed in (("can_mount_denied", 3_100_000_000), ("client_position", 3_200_000_000), ("server_ack", 3_300_000_000)):
            mutate_row(result, kind, "elapsed_nanos", elapsed)
            mutate_row(result, kind, "arrival_elapsed_nanos", elapsed + 6_000_000)
        with self.assertRaises(ValueError):
            gate.validate(result)

    def test_oversized_or_nonfinite_receipt_fails(self):
        result = fixture(); result["journeys"]["unpaid_native_reentry"]["unbounded"] = "x" * 65_536
        with self.assertRaises(ValueError):
            gate.validate(result)
        result = fixture(); mutate_row(result, "client_position", "applied_position", [float("nan"), 0, 0])
        with self.assertRaises(ValueError):
            gate.validate(result)


if __name__ == "__main__":
    unittest.main()
