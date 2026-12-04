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
        "client_leave": {"vehicle": vehicle, "matched_before": True, "unmounted_after": True},
        "mount_blocked": {"vehicle": vehicle, "original_return": True},
        "can_mount_denied": {"vehicle": vehicle, "original_return": False, "same_call_blocked": True, "unmounted": True},
        "client_position": {"teleport_id": 17, "packet_position": position, "applied_position": position, "absolute": True},
        "server_ack": {"teleport_id": 17, "position": position},
    }
    rows = []
    for sequence, (kind, value) in enumerate(facts.items(), 1):
        rows.append({**deepcopy(value), "kind": kind, "sequence": sequence,
                     "elapsed_nanos": sequence * 1_000_000, "thread": "original client/server thread"})
    first = {row["kind"]: deepcopy(row) for row in rows}
    last = deepcopy(first)
    value = {
        "schema": 1, "kind": "native_unpaid_reentry_wire_v1", "status": "pass", "source_commit": "a" * 40,
        "player": player, "ticket": ticket, "original_status": "ARRIVED", "vehicle": vehicle,
        "siding": siding, "platform": platform, "dimension": dimension, "clock_session": clock,
        "server_tick": 305, "position_before": position, "wallet_before": 799900,
        **{key: True for key in gate.TRUE_FACTS},
        "ordinary_step_limit_millis": 240_000, "byte_limit": 65_536, "retained_limit": 48,
        "events_total": len(rows), "events_dropped": 0, "errors": 0,
        "counts": {kind: int(kind != "exit_called") for kind in gate.KINDS},
        "first": first, "last": last, "events": rows,
    }
    return {
        "source_commit": "a" * 40,
        "checks": ["international_train_leg1_arrival screenshot captured", *gate.CHECKS,
                   "verify completed international_train itinerary", "buy actual return_train ticket"],
        "journeys": {
            "unpaid_native_reentry": value,
            "international_train_journey": {"ticket": ticket, "gold_after": 799900, "arrival_tick": 1000,
                "legs": [{"arrival_tick": 300, "native_vehicle": vehicle, "destination_platform": platform}]},
            "original_vehicle_gallery": {"models": [{"owner": player}]},
        },
    }


def mutate_row(result, kind, key, value):
    receipt = result["journeys"]["unpaid_native_reentry"]
    for row in [receipt["first"][kind], receipt["last"][kind], *receipt["events"]]:
        if row["kind"] == kind:
            row[key] = deepcopy(value)


class NativeBoardingRejectionTests(unittest.TestCase):
    def test_complete_synthetic_contract_is_only_validator_input(self):
        self.assertEqual(gate.validate(fixture()), {"unpaid_native_reentry_verified": True})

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
