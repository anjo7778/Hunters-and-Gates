from pathlib import Path
from copy import deepcopy
import sys
import unittest
sys.path.insert(0, str(Path(__file__).resolve().parents[1]/"tools"))
from osteoforge_evidence import CAPTURES, PREFIX, verify_osteoforge
from osteoforge_fixtures import receipt, scale_native_parent


class OsteoforgeEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.result = receipt()

    def test_ordered_actual_provider_forms_and_charged_geometry(self):
        verify_osteoforge(self.result)
        verify_osteoforge(receipt("WOM"))
        self.assertEqual(set(self.result["screenshots"]), set(CAPTURES))

    def test_invalid_native_identity_generation_and_order_fail_closed(self):
        for field, value in (("generation", 1), ("generation", True), ("native_item", "wom:netherite_staff"),
                             ("staff_provider", "WOM"), ("provider_version", "unreviewed"), ("form", "SPEAR"),
                             ("owner", "bad"), ("source", "33333333-3333-3333-3333-333333333333")):
            bad = deepcopy(self.result)
            bad["screenshots"][PREFIX+"held_staff_2"]["family_phase"][field] = value
            with self.subTest(field=field, value=value), self.assertRaises(ValueError):
                verify_osteoforge(bad)
        for field, value in (("world_frame", 100), ("sha256", "0"*64), ("sha256", "x"*64)):
            bad = deepcopy(self.result)
            bad["screenshots"][PREFIX+"held_staff_2"][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify_osteoforge(bad)

    def test_exact_native_stance_capability_and_client_sync_required(self):
        for section, field, value in (("server_native", "snapshot_valid", False), ("server_native", "snapshot_tick", True),
                                       ("client_native", "innate", "wom:charybdis"), ("client_native", "style", "wukong:thrust_style"),
                                       ("client_native", "dodge", "epicfight:roll"), ("client_native", "combos", [])):
            bad = deepcopy(self.result)
            bad["screenshots"][PREFIX+"held_staff_2"]["family_phase"][section][field] = value
            with self.subTest(section=section, field=field), self.assertRaises(ValueError):
                verify_osteoforge(bad)
        bad = deepcopy(self.result)
        for side in ("server_native", "client_native"):
            bad["screenshots"][PREFIX+"held_staff_2"]["family_phase"][side]["combos"] = ["wukong:invented_combo"]
        with self.assertRaises(ValueError):
            verify_osteoforge(bad)

    def test_missing_morph_charged_or_wrong_destination_never_passes(self):
        for name in CAPTURES:
            bad = deepcopy(self.result)
            del bad["screenshots"][name]
            with self.subTest(name=name), self.assertRaises(ValueError):
                verify_osteoforge(bad)
        bad = deepcopy(self.result)
        bad["screenshots"][PREFIX+"morph_1"]["family_phase"]["to"] = "ECLIPSE"
        with self.assertRaises(ValueError):
            verify_osteoforge(bad)

    def test_actual_authenticated_same_generation_draw_is_mandatory(self):
        for field, value in (("context", "GUI"), ("renderer", "native_gecko_item"), ("generation", 1),
                             ("frame", 200), ("source", "33333333-3333-3333-3333-333333333333")):
            bad = deepcopy(self.result)
            bad["screenshots"][PREFIX+"staff_charged"]["family_phase"]["held_draw"][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify_osteoforge(bad)

    def test_dropped_scale_wrong_transform_order_or_fabricated_matrix_rejected(self):
        for change in ("no_op", "translate_first", "wrong_expected", "nonfinite", "not_original"):
            bad = deepcopy(self.result)
            transform = bad["screenshots"][PREFIX+"staff_charged"]["family_phase"]["held_draw"]["transform"]
            if change == "no_op":
                transform["after"] = transform["before"].copy()
            elif change == "translate_first":
                transform["after"][13] = .75
            elif change == "wrong_expected":
                transform["expected"][5] = 1
            elif change == "nonfinite":
                transform["before"][0] = float("nan")
            else:
                transform["original_visual_matches"] = False
            with self.subTest(change=change), self.assertRaises(ValueError):
                verify_osteoforge(bad)

    def test_charge_must_execute_spend_focus_and_expire(self):
        for field, value in (("server_animation", "epicfight:biped/living/idle"), ("focus_charged", 3),
                             ("focus_after", 4.001), ("focus_before", 4.001), ("request", "fixture set focus")):
            bad = deepcopy(self.result)
            bad["screenshots"][PREFIX+"staff_charged"]["family_phase"]["native_charge"][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify_osteoforge(bad)
        bad = deepcopy(self.result)
        original = bad["screenshots"][PREFIX+"staff_charged"]["family_phase"]["held_draw"]["transform"]
        bad["screenshots"][PREFIX+"staff_after_charge"]["family_phase"]["held_draw"]["transform"] = deepcopy(original)
        with self.assertRaises(ValueError):
            verify_osteoforge(bad)

    def test_actual_final_mesh_span_and_frame_pass_counts_are_required(self):
        for field, value in (("basis", [1, 1, 1]), ("longitudinal_span", 400), ("actor_scale", float("nan")),
                             ("authored_y", [-.8, 80]), ("axis_pixels", [0, 0, 0, 0]), ("viewport", [True, 720])):
            bad = deepcopy(self.result)
            bad["screenshots"][PREFIX+"held_staff_2"]["family_phase"]["held_draw"]["mesh"][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify_osteoforge(bad)
        for field, value in (("observed", 1), ("selected", 3), ("selected", 0), ("meaningful", 0), ("hidden", True)):
            bad = deepcopy(self.result)
            bad["screenshots"][PREFIX+"held_staff_2"]["family_phase"]["held_draw"]["mesh"]["passes"][field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                verify_osteoforge(bad)

    def test_hidden_secondary_pass_cannot_replace_the_actual_visible_staff(self):
        verify_osteoforge(self.result)  # Earlier visible pass retained when a later hidden pass exists.
        for phase in ("held_staff_2", "staff_charged", "staff_after_charge"):
            bad = deepcopy(self.result)
            mesh = bad["screenshots"][PREFIX+phase]["family_phase"]["held_draw"]["mesh"]
            for column in range(3):
                for row in range(4):
                    mesh["matrix"][column * 4 + row] *= .001
            mesh["basis"] = [value * .001 for value in mesh["basis"]]
            mesh["longitudinal_span"] *= .001
            mesh["passes"]["selected"] = 2
            with self.subTest(phase=phase), self.assertRaisesRegex(ValueError, "undersized mesh"):
                verify_osteoforge(bad)

    def test_actual_global_camera_transform_is_required_for_projected_axis(self):
        bad = deepcopy(self.result)
        mesh = bad["screenshots"][PREFIX+"held_staff_2"]["family_phase"]["held_draw"]["mesh"]
        mesh["model_view"] = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]
        with self.assertRaisesRegex(ValueError, "camera matrices"):
            verify_osteoforge(bad)

    def test_neutral_capture_cannot_retain_the_original_charged_animation(self):
        bad = deepcopy(self.result)
        bad["screenshots"][PREFIX+"staff_after_charge"]["family_phase"]["held_draw"]["native_animation"] = "wukong:biped/greatsage/xuli4"
        with self.assertRaisesRegex(ValueError, "expired native charged geometry"):
            verify_osteoforge(bad)

    def test_small_native_parent_pose_cannot_complete_held_eclipse_or_returned_spear(self):
        for name in ("held_eclipse_3", "held_spear_4"):
            for axis in range(3):
                bad = deepcopy(self.result)
                draw = bad["screenshots"][PREFIX+name]["family_phase"]["held_draw"]
                factors = [1, 1, 1]
                factors[axis] = .2
                scale_native_parent(draw, factors)
                with self.subTest(name=name, axis=axis), self.assertRaisesRegex(ValueError, "small native parent pose"):
                    verify_osteoforge(bad)

    def test_native_parent_visibility_uses_actual_actor_scale(self):
        for actor_scale in (.25, 2):
            result = deepcopy(self.result)
            for name in ("held_eclipse_3", "held_spear_4"):
                draw = result["screenshots"][PREFIX+name]["family_phase"]["held_draw"]
                draw["mesh"]["actor_scale"] = actor_scale
                scale_native_parent(draw, [actor_scale * .9375] * 3)
            with self.subTest(actor_scale=actor_scale):
                verify_osteoforge(result)
        bad = deepcopy(self.result)
        bad["screenshots"][PREFIX+"held_eclipse_3"]["family_phase"]["held_draw"]["mesh"]["actor_scale"] = 2
        with self.assertRaisesRegex(ValueError, "small native parent pose"):
            verify_osteoforge(bad)

    def test_genuine_morph_shrink_remains_accepted(self):
        result = deepcopy(self.result)
        for generation in range(1, 4):
            draw = result["screenshots"][PREFIX+"morph_"+str(generation)]["family_phase"]["held_draw"]
            scale_native_parent(draw, [.2] * 3)
        verify_osteoforge(result)

    def test_renderer_audit_includes_separate_eclipse_handle(self):
        for component in ("sans:osteoforge_morph", "sans:osteoforge_eclipse_handle"):
            bad = deepcopy(self.result)
            bad["family_render_audit"]["sans_osteoforge"].remove(component)
            with self.subTest(component=component), self.assertRaises(ValueError):
                verify_osteoforge(bad)
