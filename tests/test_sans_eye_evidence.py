"""Synthetic parser contracts; these never claim that Minecraft ran or rendered."""
from copy import deepcopy
from pathlib import Path
import hashlib
import json
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from sans_eye_evidence import (CAPTURES, CASES, CONTINUOUS, PREFIX, RECEIPT_GROUPS,
                               RESTORED_CHECK, SAVED_CHECK, verify_sans_eye)


class SansEyeEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.good = json.loads((Path(__file__).parent / "fixtures/sans_eye_acceptance.json").read_text(encoding="utf-8"))
        for name, frame in self.good["screenshots"].items():
            frame["sha256"] = hashlib.sha256(name.encode()).hexdigest()

    @staticmethod
    def frame(result, case="always_on_before"):
        return result["screenshots"][PREFIX + case]

    @classmethod
    def phase(cls, result, case="always_on_before"):
        return cls.frame(result, case)["family_phase"]

    def reject(self, mutate):
        result = deepcopy(self.good)
        mutate(result)
        with self.assertRaisesRegex(ValueError, "Sans eye"):
            verify_sans_eye(result)

    def test_complete_synthetic_contract_passes_without_runtime_claim(self):
        verify_sans_eye(self.good)
        self.assertIn("Unit-test data only", self.good["synthetic_fixture"])

    def test_every_mode_side_boundary_and_rejoin_capture_is_required(self):
        for name in CAPTURES:
            with self.subTest(name=name):
                self.reject(lambda result: result["screenshots"].pop(name))
        for value in (None, [], "not observations"):
            with self.subTest(value=value):
                self.reject(lambda result: result.update(screenshots=value))

    def test_native_view_and_frame_source_are_required(self):
        for field, value in (("source_ability", "gaster_blaster"), ("construct_kind", True),
                             ("construct_kind", -2), ("viewpoint", "test-only invented head"),
                             ("viewpoint", "test-only FIRST_PERSON viewport; actual production world render"),
                             ("viewpoint", "test-only THIRD_PERSON_BACK viewport; actual production world render"),
                             ("viewpoint", "test-only native third-person viewport; actual production caster model"),
                             ("close_caster_view", True), ("close_caster_view", 0)):
            with self.subTest(field=field, value=value):
                self.reject(lambda result: self.frame(result).update({field: value}))

    def test_hashes_are_valid_but_identical_inactive_frames_are_allowed(self):
        result = deepcopy(self.good)
        digest = self.frame(result, "cast_only_idle")["sha256"]
        for case in ("progressive_learning", "cast_only_expired", "combat_only_off", "off_active"):
            self.frame(result, case)["sha256"] = digest
        verify_sans_eye(result)
        for value in (None, False, "", "abc", "A" * 64, "g" * 64, "0" * 63):
            with self.subTest(value=value):
                self.reject(lambda evidence: self.frame(evidence).update(sha256=value))
        self.reject(lambda evidence: self.frame(evidence).pop("sha256"))

    def test_world_frames_are_independently_ordered_and_bounded(self):
        for value in (0, -1, True, 1.5, float("nan"), 2**63, 99, 301):
            with self.subTest(value=value):
                self.reject(lambda result: self.frame(result).update(world_frame=value))
        self.reject(lambda result: self.frame(result, "saved_rejoined").update(world_frame=1))
        for value in (None, False, 0, 239, 2**63):
            with self.subTest(total=value):
                self.reject(lambda result: result.update(world_frames=value))
        self.assertNotEqual(self.phase(self.good)["draw"]["frame"], self.frame(self.good)["world_frame"])
        verify_sans_eye(self.good)

    def test_capture_draw_and_window_share_one_fresh_frame(self):
        for value in (None, True, 0, -1, 1.2, 2**63, 1349):
            with self.subTest(value=value):
                self.reject(lambda result: self.phase(result).update(captured_frame=value))
        self.reject(lambda result: self.phase(result)["draw"].update(frame=1349))
        self.reject(lambda result: self.phase(result)["window"].update(last_frame=1349))
        self.reject(lambda result: self.phase(result, "saved_rejoined").update(captured_frame=1))

    def test_phase_wire_layer_window_and_receipt_shapes_are_exact(self):
        for section in (None, "wire", "draw", "window"):
            with self.subTest(section=section):
                def add(result):
                    target = self.phase(result) if section is None else self.phase(result)[section]
                    target["invented"] = True
                def drop(result):
                    target = self.phase(result) if section is None else self.phase(result)[section]
                    target.pop(next(iter(target)))
                self.reject(add)
                self.reject(drop)
        for section, case in (("native_cast", "cast_only_active"), ("save", "saved_rejoined")):
            with self.subTest(section=section):
                self.reject(lambda result: self.phase(result, case)[section].update(invented=True))
        self.reject(lambda result: self.phase(result, "cast_only_active")["draw"]["cast"].update(invented=True))

    def test_case_mastery_combat_and_encoded_preferences_are_observed(self):
        for case in CASES:
            with self.subTest(case=case):
                self.reject(lambda result: self.phase(result, case).update(case="invented"))
                self.reject(lambda result: self.phase(result, case).update(probe="fake_eye"))
                self.reject(lambda result: self.phase(result, case).update(settings="1:off:right" if case != "off_active" else "1:always_on:right"))
                self.reject(lambda result: self.phase(result, case).update(combat=not self.phase(result, case)["combat"]))
                self.reject(lambda result: self.phase(result, case).update(mastery="TRANSCENDENT" if case == "progressive_learning" else "BEGINNER"))
        self.reject(lambda result: self.phase(result).update(combat=1))

    def test_settings_are_bound_to_exact_owner_commands_and_not_reapplied(self):
        for case in CASES:
            if case == "saved_rejoined":
                continue
            with self.subTest(case=case):
                self.reject(lambda result: self.phase(result, case).update(commands=[]))
                self.reject(lambda result: self.phase(result, case)["commands"].reverse())
        self.reject(lambda result: self.phase(result, "saved_rejoined").update(commands=[
            "hunterappearance eye mode always_on", "hunterappearance eye side right"]))

    def test_wire_flags_side_epoch_and_native_integer_types_are_strict(self):
        for field, values in (("sequence", (0, -1, True, 1.5, 2**63)),
                              ("entity_id", (0, -1, True, 1.5, 2**31)),
                              ("received_tick", (-1, True, 1.5, 2**63)),
                              ("world_epoch", (0, -1, 2, True, 1.0, float("nan"), 2**31)),
                              ("pulses", (False, 1, "true")),
                              ("steady", (False, 1, "true")),
                              ("side", ("right", "LEFT", [], None))):
            for value in values:
                with self.subTest(field=field, value=value):
                    self.reject(lambda result: self.phase(result)["wire"].update({field: value}))
        self.reject(lambda result: self.phase(result, "saved_rejoined")["wire"].update(world_epoch=1))

    def test_owner_identity_is_nonzero_canonical_and_stable(self):
        for value in (None, [], "not-uuid", "00000000-0000-0000-0000-000000000000",
                      "AAAAAAAA-AAAA-4AAA-8AAA-AAAAAAAAAAAA", "22222222-2222-4222-8222-222222222222"):
            with self.subTest(value=value):
                self.reject(lambda result: self.phase(result)["wire"].update(owner=value))
        self.reject(lambda result: self.phase(result)["draw"].update(player="22222222-2222-4222-8222-222222222222"))
        self.reject(lambda result: self.phase(result, "saved_rejoined")["wire"].update(owner="22222222-2222-4222-8222-222222222222"))
        self.reject(lambda result: self.phase(result)["wire"].update(entity_id=12))

    def test_wire_sequence_is_monotonic_and_identifies_one_observation(self):
        self.reject(lambda result: self.phase(result, "always_on_end")["wire"].update(sequence=1))
        self.reject(lambda result: self.phase(result, "always_on_end")["wire"].update(sequence=9))
        self.reject(lambda result: self.phase(result, "always_on_end")["wire"].update(received_tick=1))
        self.reject(lambda result: self.phase(result)["wire"].update(received_tick=10000))
        result = deepcopy(self.good)
        self.phase(result, "always_on_start")["wire"] = deepcopy(self.phase(result)["wire"])
        verify_sans_eye(result)

    def test_actual_native_and_epicfight_render_paths_are_both_required(self):
        self.reject(lambda result: self.phase(result, "progressive_transcendent")["draw"].update(renderer="epicfight_native"))
        self.reject(lambda result: self.phase(result)["draw"].update(renderer="native_humanoid"))
        for value in (None, [], {}, "preview", ""):
            with self.subTest(value=value):
                self.reject(lambda result: self.phase(result)["draw"].update(renderer=value))
        result = deepcopy(self.good)
        for case in ("saved_before", "saved_rejoined"):
            self.phase(result, case)["draw"]["renderer"] = "native_humanoid"
        verify_sans_eye(result)

    def test_native_layer_is_called_even_when_eye_is_invisible(self):
        for case in CASES:
            for value in (0, -1, True, 1.5, 2**31):
                with self.subTest(case=case, value=value):
                    self.reject(lambda result: self.phase(result, case)["draw"].update(layer_calls=value))
        self.reject(lambda result: self.phase(result)["draw"].update(camera="third_person_back"))

    def test_draw_counts_and_opacity_are_finite_strict_native_values(self):
        for field, values in (("quads", (-1, True, 1.5, 2**31)),
                              ("source_id", (-1, True, 1.5, 2**31)),
                              ("world_tick", (-1, True, 1.5, 2**63)),
                              ("opacity", (-.1, 1.1, True, float("nan"), float("inf"), -float("inf"), 10**400))):
            for value in values:
                with self.subTest(field=field, value=value):
                    self.reject(lambda result: self.phase(result)["draw"].update({field: value}))

    def test_selected_core_geometry_and_palette_match_actual_submissions(self):
        for center in ([], [.125, -.21875], [True, -.21875, -.2535],
                       [-.125, -.21875, -.2535], [.125, -.21875, -.25],
                       [float("nan"), -.21875, -.2535], [10**400, -.21875, -.2535]):
            with self.subTest(center=center):
                self.reject(lambda result: self.phase(result)["draw"].update(center=center))
        self.reject(lambda result: self.phase(result, "always_on_right")["draw"].update(center=[.125, -.21875, -.2535]))
        self.reject(lambda result: self.phase(result)["draw"].update(side="right"))
        for value in (None, True, 2**31, -(2**31)-1, 0x00FF303D):
            with self.subTest(color=value):
                self.reject(lambda result: self.phase(result)["wire"].update(argb=value))
                self.reject(lambda result: self.phase(result)["draw"].update(core_argb=value))
        self.reject(lambda result: self.phase(result)["draw"].update(core_argb=-1))
        self.reject(lambda result: self.phase(result)["draw"].update(core_argb=0xFFFF303D - 2**32))

    def test_head_transform_is_finite_complete_and_nondegenerate(self):
        for matrix in (None, [], [1.0] * 15, [1.0] * 16, [0.0] * 16,
                       [float("nan")] * 16, [float("inf")] * 16, [True] * 16,
                       [10**400] * 16, [1e300] * 16):
            with self.subTest(matrix=matrix):
                self.reject(lambda result: self.phase(result)["draw"].update(head_matrix=matrix))

    def test_no_eye_cases_cannot_smuggle_draw_geometry_or_cues(self):
        for case in ("progressive_learning", "cast_only_idle", "cast_only_expired", "combat_only_off", "off_active"):
            for field, value in (("quads", 1), ("steady", True), ("kind", "BONE"),
                                 ("source_id", 1), ("side", "left"), ("opacity", .1),
                                 ("core_argb", -1), ("core_argb", False),
                                 ("center", [.125, -.21875, -.2535]), ("head_matrix", [1] * 16)):
                with self.subTest(case=case, field=field):
                    self.reject(lambda result: self.phase(result, case)["draw"].update({field: value}))

    def test_steady_glow_never_fades_through_cast_start_and_expiry(self):
        for case in CONTINUOUS:
            for field, value in (("opacity", 0), ("opacity", .74), ("steady", False), ("quads", 0)):
                with self.subTest(case=case, field=field):
                    self.reject(lambda result: self.phase(result, case)["draw"].update({field: value}))
            self.reject(lambda result: self.phase(result, case)["window"].update(minimum_opacity=0))
        self.reject(lambda result: self.phase(result, "cast_only_active")["draw"].update(steady=True))
        self.reject(lambda result: self.phase(result, "cast_only_active")["draw"].update(opacity=0))

    def test_native_cast_presence_source_and_boundary_ages_are_observed(self):
        for case in ("cast_only_active", "always_on_start", "always_on_end", "off_active"):
            self.reject(lambda result: self.phase(result, case)["draw"].update(cast={}))
            for field, value in (("id", True), ("id", 0), ("id", 2**31),
                                 ("age", -1), ("age", True), ("age", 36),
                                 ("lifetime", 35), ("lifetime", 36.0), ("source", "gaster_blaster")):
                with self.subTest(case=case, field=field, value=value):
                    self.reject(lambda result: self.phase(result, case)["draw"]["cast"].update({field: value}))
        for case, age in (("cast_only_active", 1), ("cast_only_active", 32),
                          ("always_on_start", 4), ("always_on_end", 31)):
            with self.subTest(case=case, age=age):
                self.reject(lambda result: self.phase(result, case)["draw"]["cast"].update(age=age))
        for case in ("cast_only_expired", "always_on_before", "always_on_after", "saved_rejoined"):
            self.reject(lambda result: self.phase(result, case)["draw"].update(cast=deepcopy(
                self.phase(result, "always_on_start")["draw"]["cast"])))

    def test_rendered_cue_tracks_native_cast_identity_and_idle_owner(self):
        for case in ("cast_only_active", "always_on_start", "always_on_end"):
            self.reject(lambda result: self.phase(result, case)["draw"].update(source_id=99))
            self.reject(lambda result: self.phase(result, case)["draw"].update(kind="BONE"))
        self.reject(lambda result: self.phase(result)["draw"].update(source_id=99))
        self.reject(lambda result: self.phase(result)["draw"].update(kind="BLASTER"))
        def replace_end(result):
            draw = self.phase(result, "always_on_end")["draw"]
            draw["cast"]["id"] = draw["source_id"] = 99
        self.reject(replace_end)

    def test_windows_cover_actual_layer_and_draw_frames_with_real_counts(self):
        for field, values in (("first_frame", (0, -1, True, 1400)),
                              ("last_frame", (0, True, 1349)),
                              ("samples", (0, 1, True, 3)),
                              ("layer_frames", (0, 1, True, 3)),
                              ("draw_frames", (0, 1, True, 3)),
                              ("cast_frames", (-1, True, 3)),
                              ("minimum_opacity", (-.1, 1.1, True, float("nan"), float("inf"), .81))):
            for value in values:
                with self.subTest(field=field, value=value):
                    self.reject(lambda result: self.phase(result)["window"].update({field: value}))
        self.reject(lambda result: self.phase(result, "off_active")["window"].update(draw_frames=1))
        self.reject(lambda result: self.phase(result, "off_active")["window"].update(minimum_opacity=.1))
        self.reject(lambda result: self.phase(result, "cast_only_active")["window"].update(cast_frames=0))
        self.reject(lambda result: self.phase(result, "cast_only_idle")["window"].update(cast_frames=1))

    def test_continuous_window_cannot_reset_or_drop_its_cast_observations(self):
        self.reject(lambda result: self.phase(result, "always_on_end")["window"].update(first_frame=1449))
        self.reject(lambda result: self.phase(result, "always_on_after")["window"].update(
            samples=68, layer_frames=68, draw_frames=68))
        self.reject(lambda result: self.phase(result, "always_on_end")["window"].update(cast_frames=1))
        self.reject(lambda result: self.phase(result, "always_on_after")["window"].update(minimum_opacity=.76))
        def only_one(result):
            for case in CONTINUOUS[1:]:
                self.phase(result, case)["window"]["cast_frames"] = 1
        self.reject(only_one)

    def test_native_payments_are_bounded_nonborrowed_and_exact(self):
        for field, values in (("receipt_id", (None, [], "bad", "00000000-0000-0000-0000-000000000000")),
                              ("actor", (None, "22222222-2222-4222-8222-222222222222")),
                              ("source", ("gaster_blaster",)), ("payment", ("FREE",)),
                              ("paid_amount", (0, -1, True, 80.0, 81, 2**31)),
                              ("borrowed", (True, 0, "false")),
                              ("mana_before", (0, -1, True, float("nan"), float("inf"), 10**400)),
                              ("mana_after", (-1, 1001, True, float("nan"), float("inf"), 10**400)),
                              ("native_max_mana", (0, 919, True, float("nan"), float("inf"), 10**400))):
            for value in values:
                with self.subTest(field=field, value=value):
                    self.reject(lambda result: self.phase(result, "off_active")["native_cast"].update({field: value}))
        self.reject(lambda result: self.phase(result, "off_active")["native_cast"].update(
            receipt_id=self.phase(result)["wire"]["owner"]))
        self.reject(lambda result: self.phase(result).update(native_cast=deepcopy(
            self.phase(result, "off_active")["native_cast"])))

    def test_each_native_cast_retains_one_distinct_payment_and_entity(self):
        for group in RECEIPT_GROUPS:
            for case in group:
                self.reject(lambda result: self.phase(result, case).update(native_cast={}))
            for case in group[1:]:
                self.reject(lambda result: self.phase(result, case)["native_cast"].update(
                    receipt_id="99999999-9999-4999-8999-999999999999"))
        self.reject(lambda result: self.phase(result, "off_active")["native_cast"].update(
            receipt_id=self.phase(result, "cast_only_active")["native_cast"]["receipt_id"]))
        self.reject(lambda result: self.phase(result, "off_active")["draw"]["cast"].update(id=41))

    def test_actual_save_disconnect_and_new_server_player_are_required(self):
        for field, values in (("saved_settings", ("1:always_on:left", "1:off:right")),
                              ("rejoined_settings", ("1:always_on:left", "1:off:right")),
                              ("disconnected", (False, 1, "true")),
                              ("world_changed", (False, 1, "true")),
                              ("server_player_changed", (False, 1, "true")),
                              ("old_epoch", (0, -1, True, 1.0, 2, 2**31 - 1, 2**31)),
                              ("new_epoch", (1, True, 2.0, 3, 2**31))):
            for value in values:
                with self.subTest(field=field, value=value):
                    self.reject(lambda result: self.phase(result, "saved_rejoined")["save"].update({field: value}))
        self.reject(lambda result: self.phase(result, "saved_before").update(save=deepcopy(
            self.phase(result, "saved_rejoined")["save"])))
        self.reject(lambda result: self.phase(result, "saved_rejoined").update(save={}))

    def test_save_rejoin_uses_the_saved_session_epoch_after_earlier_fixture_sessions(self):
        for first_epoch, saved_epoch in ((1, 4), (4, 4), (6, 9), (2**31 - 2, 2**31 - 2)):
            with self.subTest(first_epoch=first_epoch, saved_epoch=saved_epoch):
                result = deepcopy(self.good)
                for case in CASES:
                    self.phase(result, case)["wire"]["world_epoch"] = first_epoch
                self.phase(result, "saved_before")["wire"]["world_epoch"] = saved_epoch
                self.phase(result, "saved_rejoined")["wire"]["world_epoch"] = saved_epoch + 1
                self.phase(result, "saved_rejoined")["save"].update(old_epoch=saved_epoch, new_epoch=saved_epoch + 1)
                verify_sans_eye(result)

    def test_rejoin_requires_exact_saved_and_rejoined_wire_epochs_and_a_new_packet(self):
        for old_epoch, new_epoch, before_epoch, rejoined_epoch in (
                (4, 5, 1, 5), (4, 5, 4, 6), (4, 4, 4, 4), (4, 6, 4, 6),
                (4, 3, 4, 3), (1, 2, 4, 5)):
            with self.subTest(old_epoch=old_epoch, new_epoch=new_epoch,
                              before_epoch=before_epoch, rejoined_epoch=rejoined_epoch):
                def mutate(result):
                    self.phase(result, "saved_before")["wire"]["world_epoch"] = before_epoch
                    self.phase(result, "saved_rejoined")["wire"]["world_epoch"] = rejoined_epoch
                    self.phase(result, "saved_rejoined")["save"].update(old_epoch=old_epoch, new_epoch=new_epoch)
                self.reject(mutate)
        for delta in (-1, 0):
            with self.subTest(sequence_delta=delta):
                self.reject(lambda result: self.phase(result, "saved_rejoined")["wire"].update(
                    sequence=self.phase(result, "saved_before")["wire"]["sequence"] + delta))

    def test_observed_epochs_cannot_regress_or_split_one_continuous_glow_window(self):
        self.reject(lambda result: self.phase(result, "always_on_before")["wire"].update(world_epoch=2))
        result = deepcopy(self.good)
        advancing = False
        for case in CASES:
            advancing |= case == "always_on_end"
            if advancing:
                self.phase(result, case)["wire"]["world_epoch"] += 1
        self.phase(result, "saved_rejoined")["save"].update(old_epoch=2, new_epoch=3)
        with self.assertRaisesRegex(ValueError, "continuous glow window"):
            verify_sans_eye(result)

    def test_disposable_fixture_restoration_and_rejoin_checks_are_required(self):
        for check in (RESTORED_CHECK, SAVED_CHECK):
            with self.subTest(check=check):
                self.reject(lambda result: result["checks"].remove(check))
        self.reject(lambda result: result.update(checks=RESTORED_CHECK + SAVED_CHECK))

    def test_every_nested_container_rejects_wrong_json_types_cleanly(self):
        for section in ("wire", "draw", "window", "native_cast", "save"):
            case = "saved_rejoined" if section == "save" else "cast_only_active"
            for value in (None, [], False, 0, "wrong"):
                with self.subTest(section=section, value=value):
                    self.reject(lambda result: self.phase(result, case).update({section: value}))
        for value in (None, [], False, 0, "wrong"):
            self.reject(lambda result: self.frame(result).update(family_phase=value))
            self.reject(lambda result: self.phase(result, "cast_only_active")["draw"].update(cast=value))


if __name__ == "__main__":
    unittest.main()
