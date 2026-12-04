from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_boarding_component as gate


def placement(selected=0):
    setup = {"origin": "f/0/1/airport/94", "destination": "f/1/0/airport/95", "endpoint_chunks": 182}
    preflight = {"schema": 1, "candidate_limit": 3, "candidate_index": selected,
                 "candidate_origin_base": [1231000, 72, 1231000], "candidate_stride": [4096, 0, 4096],
                 "destination_offset": [1472, 0, 320], "copy_min_y": 64, "checked_chunks": 182,
                 "owned_forced_chunks": 182, "total_full_chunks_requested": 182 + selected,
                 "elapsed_millis": 1000, "chosen_coordinates": {}, "checked_endpoints": [],
                 "rejected_candidates": []}
    setup["placement_preflight"] = preflight
    for role, dx, dz in (("origin", 0, 0), ("destination", 1472, 320)):
        x, z = 1231000 + selected * 4096 + dx, 1231000 + selected * 4096 + dz
        preflight["chosen_coordinates"][role] = [x, 72, z]
        preflight["checked_endpoints"].append({"role": role, "facility_id": setup[role],
            "footprint": [x, z, x + 191, z + 95], "min_y": 64, "max_y": 119,
            "checked_chunks": 91, "volume_positions": 1032192,
            "conflicting_original_block_entities": 0})
    for index in range(selected):
        x, z = 1231000 + index * 4096, 1231000 + index * 4096
        preflight["rejected_candidates"].append({"candidate_index": index, "role": "origin", "phase": "load",
            "position": [x + 3, 74, z + 2], "block_entity_type": "minecraft:beehive",
            "checked_chunks": 1, "acquired_forced_chunks": 1, "released_forced_chunks": 1,
            "remaining_owned_forced_chunks": 0})
    return setup


class BoardingPlacementEvidenceTests(unittest.TestCase):
    def rejected(self, changes, selected=0):
        for change in changes:
            with self.subTest(change=change):
                value = placement(selected)
                change(value)
                with self.assertRaises(ValueError):
                    gate.validate_placement_preflight(value)

    def test_first_clear_pair_and_each_bounded_fallback_preserve_full_volume(self):
        for selected in range(3):
            self.assertEqual(gate.validate_placement_preflight(placement(selected)), {
                "placement_candidate": selected, "preflight_endpoint_chunks": 182,
                "rejected_placement_candidates": selected})

    def test_previously_forced_chunks_are_not_claimed_as_component_owned(self):
        value = placement(1)
        value["endpoint_chunks"] = 181
        value["placement_preflight"]["owned_forced_chunks"] = 181
        rejected = value["placement_preflight"]["rejected_candidates"][0]
        rejected.update(acquired_forced_chunks=0, released_forced_chunks=0)
        gate.validate_placement_preflight(value)

    def test_second_endpoint_conflict_records_both_the_completed_and_current_chunk_scans(self):
        value = placement(1)
        rejection = value["placement_preflight"]["rejected_candidates"][0]
        rejection.update(role="destination", position=[1232475, 74, 1231322],
                         checked_chunks=92, acquired_forced_chunks=92, released_forced_chunks=92)
        value["placement_preflight"]["total_full_chunks_requested"] = 274
        gate.validate_placement_preflight(value)

    def test_final_rescan_can_observe_neighbor_generation_in_an_earlier_chunk(self):
        value = placement(1)
        rejection = value["placement_preflight"]["rejected_candidates"][0]
        rejection.update(phase="full_pair_rescan", checked_chunks=182,
                         acquired_forced_chunks=182, released_forced_chunks=182)
        value["placement_preflight"]["total_full_chunks_requested"] = 364
        gate.validate_placement_preflight(value)

    def test_absent_or_expanded_search_cannot_certify_an_endpoint(self):
        self.rejected([lambda x: x.pop("placement_preflight"),
            lambda x: x["placement_preflight"].update(candidate_limit=4),
            lambda x: x["placement_preflight"].update(candidate_index=3),
            lambda x: x["placement_preflight"].update(candidate_index=False),
            lambda x: x["placement_preflight"].update(total_full_chunks_requested=547),
            lambda x: x["placement_preflight"].update(elapsed_millis=240001),
            lambda x: x["placement_preflight"].update(schema=True)])

    def test_changed_altitude_stride_or_endpoint_coordinates_are_rejected(self):
        self.rejected([lambda x: x["placement_preflight"]["candidate_origin_base"].__setitem__(1, 80),
            lambda x: x["placement_preflight"]["candidate_stride"].__setitem__(1, 1),
            lambda x: x["placement_preflight"]["destination_offset"].__setitem__(0, 1488),
            lambda x: x["placement_preflight"]["chosen_coordinates"]["origin"].__setitem__(0, 1231001),
            lambda x: x["placement_preflight"]["chosen_coordinates"]["destination"].__setitem__(1, 72.0)])

    def test_both_complete_distinct_native_endpoint_volumes_are_required(self):
        self.rejected([lambda x: x["placement_preflight"]["checked_endpoints"].pop(),
            lambda x: x["placement_preflight"]["checked_endpoints"][1].update(role="origin"),
            lambda x: x["placement_preflight"]["checked_endpoints"][0].update(facility_id="another"),
            lambda x: x["placement_preflight"]["checked_endpoints"][0]["footprint"].__setitem__(2, 1231190),
            lambda x: x["placement_preflight"]["checked_endpoints"][1].update(volume_positions=1032191),
            lambda x: x["placement_preflight"]["checked_endpoints"][0].update(max_y=118),
            lambda x: x["placement_preflight"].update(checked_chunks=181)])

    def test_existing_block_entities_cannot_be_converted_to_clearance(self):
        self.rejected([lambda x: x["placement_preflight"]["checked_endpoints"][0].update(conflicting_original_block_entities=1),
            lambda x: x["placement_preflight"]["checked_endpoints"][1].update(conflicting_original_block_entities=False)])

    def test_rejected_candidate_tickets_must_be_released_exactly(self):
        self.rejected([lambda x: x["placement_preflight"]["rejected_candidates"][0].update(released_forced_chunks=0),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].update(remaining_owned_forced_chunks=1),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].update(acquired_forced_chunks=2),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].update(released_forced_chunks=True),
            lambda x: x.update(endpoint_chunks=181)], selected=1)

    def test_skipped_or_out_of_volume_rejections_are_not_original_evidence(self):
        self.rejected([lambda x: x["placement_preflight"]["rejected_candidates"].clear(),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].update(candidate_index=1),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].update(role="another"),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].update(position=[0, 74, 0]),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].update(position=[1231003, 120, 1231002]),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].update(block_entity_type=""),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].pop("phase"),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].update(phase="full_pair_rescan"),
            lambda x: x["placement_preflight"]["rejected_candidates"][0].update(checked_chunks=92)], selected=1)


if __name__ == "__main__":
    unittest.main()
