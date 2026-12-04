import copy
import sys
from pathlib import Path
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_clock_pause


class NativeClockPauseTest(unittest.TestCase):
    def setUp(self):
        self.leg = {"native_vehicle": "999", "start_tick": 1000, "arrival_tick": 1500}
        self.ticket = "f5183437-038a-465e-8cae-967f5e77e319"
        self.proof = {
            "kind": "controlled_integrated_server_pause_v1", "ticket": self.ticket, "native_vehicle": "999",
            "requested_wall_millis": 24000, "observed_wall_millis": 24001, "world_frames": 305,
            "server_tick_before": 1100, "server_tick_after": 1100,
            "native_millis_before": 100000, "native_millis_after": 100000,
            "native_head_before": [1, 63, 2], "native_head_after": [1, 63, 2],
            "server_position_before": [1, 64, 2], "server_position_after": [1, 64, 2],
            "allowed_distance": 48, "maximum_client_head_separation": 0.5, "maximum_client_passenger_separation": 1.2,
            "observations": [
                {"wall_elapsed_millis": 0, "world_frames": 3, "client_native_millis": 100000,
                 "rendered_native_millis": 100000, "client_native_head": [1, 63, 2],
                 "client_position": [1, 64, 2], "native_vehicle": "999"},
                {"wall_elapsed_millis": 23900, "world_frames": 300, "client_native_millis": 100000,
                 "rendered_native_millis": 100050, "client_native_head": [1.5, 63, 2],
                 "client_position": [1.5, 64, 2], "native_vehicle": "999"},
            ],
        }

    def check(self, proof):
        verify_native_clock_pause.validate(proof, self.leg, self.ticket)

    def test_original_native_identity_clock_and_continuing_frames_pass(self):
        self.check(self.proof)

    def test_rejects_server_clock_tick_head_or_passenger_changes(self):
        for key, value in (("native_millis_after", 100050), ("server_tick_after", 1101),
                           ("native_head_after", [2, 63, 2]), ("server_position_after", [2, 64, 2])):
            with self.subTest(key=key):
                proof = copy.deepcopy(self.proof); proof[key] = value
                with self.assertRaises(ValueError): self.check(proof)

    def test_rejects_replaced_vehicle_ticket_or_widened_allowance(self):
        for key, value in (("native_vehicle", "1000"), ("ticket", "different"), ("allowed_distance", 49)):
            proof = copy.deepcopy(self.proof); proof[key] = value
            with self.assertRaises(ValueError): self.check(proof)

    def test_rejects_extrapolation_beyond_one_native_quantum(self):
        for key, value in (("rendered_native_millis", 100051), ("client_native_millis", 100001)):
            proof = copy.deepcopy(self.proof); proof["observations"][-1][key] = value
            with self.assertRaises(ValueError): self.check(proof)

    def test_rejects_clock_proof_without_rendering_across_the_real_stall(self):
        for key, value in (("world_frames", 20), ("wall_elapsed_millis", 1000)):
            proof = copy.deepcopy(self.proof); proof["observations"][-1][key] = value
            with self.assertRaises(ValueError): self.check(proof)

    def test_rejects_hidden_position_divergence_and_reordered_samples(self):
        proof = copy.deepcopy(self.proof); proof["observations"][-1]["client_position"] = [60, 64, 2]
        with self.assertRaises(ValueError): self.check(proof)
        proof = copy.deepcopy(self.proof); proof["observations"].reverse()
        with self.assertRaises(ValueError): self.check(proof)


if __name__ == "__main__":
    unittest.main()
