"""Synthetic parser regressions; these do not claim a rendered Minecraft run."""
from copy import deepcopy
import hashlib
import json
from pathlib import Path
import re
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from sans_remote_evidence import CAPTURES, MAX_PHASE_FIELDS, PREFIX, SOURCE, STAGES, verify_sans_remote_cues
from verify_client_smoke import CATALOG_SHA, verify


def receipt():
    result = {"synthetic_fixture": "Unit-test data only; not a Minecraft acceptance receipt.",
              "world_frames": 300, "screenshots": {}}
    source_uuid = "11111111-1111-4111-8111-111111111111"
    target_uuid = "22222222-2222-4222-8222-222222222222"
    for distance, serial, slots in STAGES:
        source_age = 23 if serial == 1 else 72
        born = 1000 if serial == 1 else 1049
        identity = {"distance": distance, "serial": serial, "source_uuid": source_uuid,
                    "target_uuid": target_uuid, "source_age": source_age,
                    "server_birth_tick": born, "slots": list(slots), "native_cost": 605.0, "paid": True}
        admission = {
            "source": {"age": source_age, "last_fixture_volley_age": -100 if serial == 1 else 23,
                       "fixture_cadence_ready": True, "live": True, "owned": True, "funded": True, "lease_valid": True},
            "target": {"uuid": target_uuid, "aimed_uuid": target_uuid, "alive": True, "removed": False,
                       "entity_loaded": True, "chunk_loaded": True, "entity_ticking": True, "native_valid": True,
                       "loaded_line_clear": True, "observed": True, "aimed_exact_target": True, "tick_count": 11},
            "native_owner": {"alive": True, "removed": False, "action_safe": True, "free": False,
                             "automatic_offense": False, "maximum": 11000.0, "manual_volley_cost": 605,
                             "mana": 9845.0 if serial == 1 else 9130.0}}
        for firing in (False, True):
            name = PREFIX + str(distance) + ("_firing" if firing else "_warning")
            age = 42 if firing else 4
            packet_tick = born + age
            nodes = []
            for slot in range(12):
                selected = slot in slots
                old_firing = serial == 2 and not firing and slot in (0, 1, 2)
                node_age = age if selected else packet_tick - 1000 if old_firing else 0
                length = 384.0 if selected and firing or old_firing else 0.0
                nodes.append({"slot": slot, "born": packet_tick - node_age, "age": node_age, "charge": 40,
                              "length": length, "first_ray_quads": 24 if length else 0,
                              "warning_segments": 16 if selected and not firing else 0, "head_drawn": True})
            world_frame = (100 if serial == 1 else 160) + (50 if firing else 0)
            phase = {
                "phase": ("remote_paid_firing_" if firing else "remote_charge_warning_") + str(distance),
                "source": SOURCE, "source_uuid": source_uuid,
                "fixture": {
                    "native_job_fixture": {"setup": "synthetic_earned_state", "progression_playthrough": False,
                                           "monarch_id": "judgment", "native_selection_committed": True,
                                           "native_unique_claim": True, "restores_original_native_state": True},
                    "qualification_fixture": {"setup": "synthetic_earned_state", "progression_playthrough": False,
                                              "new_transcendent_qualified": True, "master_certificates": 6,
                                              "transcendence_trial_certified": True, "true_authority_qualified": False,
                                              "god_qualified": False, "native_state_preserved": True}},
                "native_paid_deployment": 1100.0, "native_paid_volley": 605.0,
                "native_volley_identity": deepcopy(identity), "native_volley_admission": deepcopy(admission),
                "real_client_observer": True, "second_survival_server_player": True,
                "allied_observer_hostile_husk_target": True, "source_owner_stationary": True,
                "native_source_expected_present": distance == 110,
                "production_draws": ["remote_cue_heads", "remote_cue_warning"]
                                    + (["long_beam_geometry"] if firing or serial == 2 else []),
                "native_view": {"render_chunks": 8, "server_requested_chunks": 8,
                                "server_limit_chunks": 8, "entity_native_range_blocks": 160,
                                "effective_tracking_blocks": 128},
                "remote_draw": {"frame": world_frame + 500, "packet_tick": packet_tick, "nodes": nodes,
                                "remote_heads": 12, "native_source_present": distance == 110,
                                "native_source_distance_culled": distance == 110,
                                "long_ray_geometry_submitted": firing or serial == 2,
                                "longest_first_ray": 384.0 if firing or serial == 2 else 0.0}}
            result["screenshots"][name] = {"filename": name + ".png", "source_ability": SOURCE,
                                           "sha256": hashlib.sha256(name.encode()).hexdigest(),
                                           "construct_kind": -1, "world_frame": world_frame, "family_phase": phase}
    return result


class SansRemoteEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.good = receipt()

    @staticmethod
    def capture(result, distance=180, firing=True):
        return result["screenshots"][PREFIX + str(distance) + ("_firing" if firing else "_warning")]

    @classmethod
    def phase(cls, result, distance=180, firing=True):
        return cls.capture(result, distance, firing)["family_phase"]

    def reject(self, mutate):
        result = deepcopy(self.good)
        mutate(result)
        with self.assertRaisesRegex(ValueError, "Sans remote"):
            verify_sans_remote_cues(result)

    def test_distinct_paid_pairs_pass_even_when_old_beams_overlap_second_warning(self):
        verify_sans_remote_cues(self.good)
        warning = self.phase(self.good, firing=False)["remote_draw"]
        self.assertGreater(warning["nodes"][0]["first_ray_quads"], 0)
        self.assertEqual(warning["nodes"][3]["first_ray_quads"], 0)

    def test_metadata_fixture_covers_the_actual_bounded_producer_envelope(self):
        # Omitting producer fields from synthetic receipts previously hid the
        # renderer's 17-field rejection. Keep this envelope tied to the emitter.
        source = (Path(__file__).resolve().parents[1] / "addon/src/clientTest/java/com/huntersandgates"
                  / "families/sans/clienttest/SansRemoteCueClientProbe.java").read_text(encoding="utf-8")
        details = source.split("Map<String,Object> details(", 1)[1].split("void close(", 1)[0]
        producer_fields = re.findall(r'\bresult\.put\("([^"]+)"', details)
        self.assertEqual(len(producer_fields), len(set(producer_fields)))
        self.assertEqual(len(producer_fields), MAX_PHASE_FIELDS)
        for name in CAPTURES:
            phase = self.good["screenshots"][name]["family_phase"]
            with self.subTest(capture=name):
                self.assertEqual(set(phase), set(producer_fields))
                self.assertEqual(set(phase["fixture"]), {"native_job_fixture", "qualification_fixture"})
                for fixture in phase["fixture"].values():
                    self.assertEqual(fixture["setup"], "synthetic_earned_state")
                    self.assertIs(fixture["progression_playthrough"], False)

    def test_overfull_metadata_and_split_or_missing_fixture_records_are_rejected(self):
        def old_split_shape(value):
            phase = self.phase(value)
            phase.update(phase.pop("fixture"))
            self.assertEqual(len(phase), MAX_PHASE_FIELDS + 1)

        self.reject(old_split_shape)
        self.reject(lambda value: self.phase(value).update(extra_observation=True))
        self.reject(lambda value: self.phase(value).pop("fixture"))
        self.reject(lambda value: self.phase(value)["fixture"].pop("native_job_fixture"))
        self.reject(lambda value: self.phase(value)["fixture"].pop("qualification_fixture"))
        self.reject(lambda value: self.phase(value)["fixture"].update(qualification_fixture=[]))
        self.reject(lambda value: self.phase(value).pop("production_draws"))
        self.reject(lambda value: self.phase(value).update(production_draws=[True]))

    def test_each_of_the_four_actual_phase_captures_is_required(self):
        for name in CAPTURES:
            with self.subTest(name=name):
                self.reject(lambda value: value["screenshots"].pop(name))
        self.reject(lambda value: value.update(screenshots=[]))

    def test_observed_stale_second_firing_before_warning_is_rejected(self):
        # Focused5 saved the old volley at frame379, before the new warning385.
        def stale(value):
            self.capture(value, 110, False)["world_frame"] = 329
            self.capture(value, 110, True)["world_frame"] = 373
            self.capture(value, 180, True)["world_frame"] = 379
            self.capture(value, 180, False)["world_frame"] = 385
            value["world_frames"] = 500
        self.reject(stale)
        self.reject(lambda value: self.capture(value).update(world_frame=self.capture(value, firing=False)["world_frame"]))
        self.reject(lambda value: self.phase(value)["remote_draw"].update(frame=self.phase(value, firing=False)["remote_draw"]["frame"]))

    def test_old_volley_cannot_borrow_the_second_distance_label_or_payment(self):
        def old_identity(value):
            first = self.phase(value, 110)
            current = self.phase(value)
            current["native_volley_identity"] = deepcopy(first["native_volley_identity"])
            current["native_volley_admission"] = deepcopy(first["native_volley_admission"])
        self.reject(old_identity)

        def old_node_generation(value):
            phase = self.phase(value)
            for slot in (3, 4, 5):
                node = phase["remote_draw"]["nodes"][slot]
                node.update(born=1000, age=phase["remote_draw"]["packet_tick"] - 1000)
        self.reject(old_node_generation)

    def test_wrong_slots_missing_nodes_duplicates_and_rewritten_birth_fail(self):
        for mutate in (
            lambda value: self.phase(value)["native_volley_identity"].update(slots=[0, 1, 2]),
            lambda value: self.phase(value)["remote_draw"]["nodes"].pop(3),
            lambda value: self.phase(value)["remote_draw"]["nodes"][3].update(slot=2),
            lambda value: self.phase(value)["remote_draw"]["nodes"][3].update(born=1048),
            lambda value: self.phase(value)["remote_draw"].update(packet_tick=1090),
            lambda value: self.phase(value)["remote_draw"]["nodes"][3].update(head_drawn=False),
        ):
            with self.subTest(mutate=mutate):
                self.reject(mutate)

    def test_global_geometry_marker_cannot_replace_each_new_node_submission(self):
        for mutate in (
            lambda value: self.phase(value)["remote_draw"]["nodes"][3].update(first_ray_quads=0),
            lambda value: self.phase(value)["remote_draw"]["nodes"][4].update(length=0),
            lambda value: self.phase(value)["remote_draw"]["nodes"][5].update(charge=43),
            lambda value: self.phase(value, firing=False)["remote_draw"]["nodes"][3].update(warning_segments=0),
            lambda value: self.phase(value, firing=False)["remote_draw"]["nodes"][4].update(first_ray_quads=24),
        ):
            with self.subTest(mutate=mutate):
                self.reject(mutate)
        def only_old_long(value):
            for node in self.phase(value)["remote_draw"]["nodes"][3:6]:
                node["length"] = 256.0
        self.reject(only_old_long)

    def test_loaded_clipping_may_shorten_two_of_three_actual_new_rays(self):
        for node in self.phase(self.good)["remote_draw"]["nodes"][4:6]:
            node["length"] = 120.0
        verify_sans_remote_cues(self.good)

    def test_warning_and_firing_must_share_source_target_immutable_quote_and_charge(self):
        for section, field, value in (
            ("native_volley_identity", "target_uuid", "33333333-3333-4333-8333-333333333333"),
            ("native_volley_identity", "source_uuid", "33333333-3333-4333-8333-333333333333"),
            ("native_volley_identity", "source_age", 73),
            ("native_volley_identity", "native_cost", 604),
            ("native_volley_identity", "native_cost", 605.5),
            ("native_volley_identity", "paid", False),
            ("native_volley_identity", "serial", 1),
        ):
            with self.subTest(field=field):
                self.reject(lambda result: self.phase(result)[section].update({field: value}))
        self.reject(lambda value: self.phase(value)["remote_draw"]["nodes"][3].update(charge=39))
        self.reject(lambda value: self.phase(value)["native_volley_admission"]["native_owner"].update(mana=9129.0))

    def test_actual_tracking_boundary_and_native_payment_cannot_be_omitted(self):
        for mutate in (
            lambda value: self.phase(value).update(native_paid_volley=0),
            lambda value: self.phase(value).update(native_paid_deployment=1099),
            lambda value: self.phase(value)["native_volley_admission"]["native_owner"].update(free=True),
            lambda value: self.phase(value)["native_volley_admission"]["source"].update(funded=False),
            lambda value: self.phase(value)["native_volley_admission"]["target"].update(entity_ticking=False),
            lambda value: self.phase(value)["remote_draw"].update(native_source_present=True),
            lambda value: self.phase(value, 110)["remote_draw"].update(native_source_distance_culled=False),
            lambda value: self.phase(value)["native_view"].update(effective_tracking_blocks=256),
            lambda value: self.phase(value)["native_view"].update(server_requested_chunks=4),
        ):
            with self.subTest(mutate=mutate):
                self.reject(mutate)

    def test_invalid_types_nonfinite_values_and_unbounded_nodes_fail_closed(self):
        for value in (True, -1, 1.5, float("nan"), 2**63):
            with self.subTest(value=value):
                self.reject(lambda result: self.phase(result)["remote_draw"].update(frame=value))
        for value in (True, -1, float("inf"), 1025):
            with self.subTest(length=value):
                self.reject(lambda result: self.phase(result)["remote_draw"]["nodes"][3].update(length=value))
        self.reject(lambda value: self.phase(value)["remote_draw"].update(nodes=[{}] * 65))
        self.reject(lambda value: self.phase(value)["native_volley_identity"].update(source_uuid="not-a-uuid"))

    def test_full_verifier_requires_remote_proof_and_never_accepts_focused_scope(self):
        # Current full-class synthetic shape reaches the actual remote-proof
        # gate. A schema1 stub would fail earlier at the version boundary and
        # could no longer establish this integration regression.
        from test_hunter_class_full_reader import FullClassReaderTests
        fixture = FullClassReaderTests('test_complete_class_shape_reaches_all_original_full_reader_gates')
        self.addCleanup(fixture.doCleanups)
        fixture.setUp()
        base = fixture.result
        remote = {name: base["screenshots"].pop(name) for name in CAPTURES}
        fixture.save()
        with self.assertRaisesRegex(ValueError, "Sans remote"):
            verify(fixture.evidence, expected="abc123")

        # Restore every actual remote phase in the synthetic full fixture;
        # narrowing the declared scope must still prevent full acceptance.
        base["screenshots"].update(remote)
        base["verification_scope"] = "focused_gallery"
        fixture.save()
        with self.assertRaisesRegex(ValueError, "Focused gallery evidence"):
            verify(fixture.evidence, expected="abc123")

        base.update(verification_scope="full", schema=1)
        fixture.save()
        with self.assertRaisesRegex(ValueError, "Rendered client did not pass"):
            verify(fixture.evidence, expected="abc123")
