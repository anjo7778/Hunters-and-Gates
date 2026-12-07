"""Synthetic tamper controls, not rendered gameplay acceptance evidence."""
from copy import deepcopy
import hashlib
from pathlib import Path
import sys
import unittest
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from judgment_authority_evidence import CAPTURES, MENU, STAGES, verify_judgment_authority
from verify_client_smoke import REQUIRED


def uid(value):
    return str(UUID(int=value))


def receipt():
    proof = {"setup": "synthetic_complete_authority_history", "progression_playthrough": False,
             "original_typed_ledger_constraints": True, "native_physical_fragment_acquisition_observed": False,
             "native_trial_gameplay_observed": False, "all_fact_timestamps_nonfuture": True,
             "initial_resource_fixture": "one_finite_native_mana_maximum",
             "fragment_uuid": uid(1), "complete_attempt_uuid": uid(2),
             "native_selection": {"setup": "synthetic_earned_state", "progression_playthrough": False,
                                  "monarch_id": "judgment", "native_selection_committed": True,
                                  "native_unique_claim": True, "restores_original_native_state": True}}
    result = {"world_frames": 100, "screenshots": {}}
    sources = {name: i + 10 for i, name in enumerate(dict.fromkeys(s for s, _ in STAGES))}
    for index, name in enumerate(CAPTURES):
        source, phase = ("sans_authority", None) if index == 0 else STAGES[index - 1]
        details = {"qualification_fixture": deepcopy(proof), "native_owner": uid(3)}
        if index == 0:
            details.update(production_page="BLASTERS", actual_owner_packet=True, judgment_widget_enabled=True)
        else:
            paid = 300 if source in ("sans_final_judgment", "sans_absolute_dominion") else 180 if source == "sans_authority" else 100
            details.update(ability=source, phase=phase, native_source_uuid=uid(sources[source]),
                           native_cast_event=uid(sources[source] + 100), native_entry_paid=paid,
                           native_mana_maximum=1000, native_mana_before=1000, native_mana_after=1000-paid,
                           native_cooldown_started=True)
            if source == "sans_final_judgment":
                details.update(rendered_nodes=12, original_node_reservation=12,
                               firing_nodes=2 if phase == "finite_blaster_firing" else 0,
                               bone_charging_nodes=3 if phase == "bone_charge" else 0,
                               production_draws=["sans:paid_gaster_nodes_12"])
            elif source == "sans_absolute_dominion":
                details["source_age_ticks"] = 5 if phase == "charging_boundary" else 25
                details["production_draws"] = ["sans:absolute_dominion"]
            elif source == "sans_authority":
                details.update(rendered_nodes=4, firing_nodes=0, production_draws=["sans:formation_nodes_4"])
            elif source == "gaster_blaster":
                details.update(profile="JUDGMENT", charge_ticks=29,
                               beam_length=100 if phase == "complete_judgment_firing" else 0,
                               source_age_ticks=30 if phase == "complete_judgment_firing" else 5,
                               production_draws=["sans:legacy_construct_2"])
            else:
                details.update(physical_endpoints=2, remaining_ticks=380,
                               production_draws=["sans:bounded_corridor_apertures"])
        frame = {"filename": name + ".png", "source_ability": source,
                 "sha256": hashlib.sha256(name.encode()).hexdigest(), "world_frame": index + 1}
        if index == 0:
            frame.update(family_screen=details,
                         screen_class="com.huntersandgates.families.sans.client.SansControlScreen",
                         viewpoint="actual production family management screen")
        else:
            frame["family_phase"] = details
        result["screenshots"][name] = frame
    return result


class JudgmentAuthorityEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.good = receipt()

    def reject(self, edit):
        bad = deepcopy(self.good)
        edit(bad)
        with self.assertRaisesRegex(ValueError, "Judgment Authority"):
            verify_judgment_authority(bad)

    def phase(self, result, index=1):
        return result["screenshots"][CAPTURES[index]]["family_screen" if index == 0 else "family_phase"]

    def test_explicit_synthetic_history_with_five_actual_payments_is_accepted_as_presentation_only(self):
        self.assertEqual(verify_judgment_authority(self.good),
                         {"captures": 9, "paid_sources": 5, "progression_playthrough": False})
        self.assertTrue(set(CAPTURES).issubset(REQUIRED))
        self.assertTrue(all(len(self.phase(self.good, index)) <= 16 for index in range(len(CAPTURES))))
        self.assertEqual(len(self.phase(self.good, 1)), 16)
        self.assertEqual(len(self.phase(self.good, 6)), 16)

    def test_original_capture_kinds_cannot_be_missing_swapped_or_ambiguous(self):
        menu = CAPTURES[0]
        world = CAPTURES[1]
        self.reject(lambda r: r["screenshots"][menu].pop("family_screen"))
        self.reject(lambda r: r["screenshots"][world].pop("family_phase"))
        self.reject(lambda r: r["screenshots"][menu].update(family_phase=self.phase(r, 0)))
        self.reject(lambda r: r["screenshots"][world].update(family_screen=self.phase(r, 1)))
        self.reject(lambda r: r["screenshots"][menu].update(screen_class="unrelated.Screen"))
        self.reject(lambda r: r["screenshots"][menu].update(viewpoint="normal third-person"))
        def swap(r, name, old, new):
            frame = r["screenshots"][name]
            frame[new] = frame.pop(old)
        self.reject(lambda r: swap(r, menu, "family_screen", "family_phase"))
        self.reject(lambda r: swap(r, world, "family_phase", "family_screen"))

    def test_every_frame_and_its_order_are_required(self):
        for name in CAPTURES:
            with self.subTest(name=name):
                self.reject(lambda r: r["screenshots"].pop(name))
                self.reject(lambda r: r["screenshots"][name].update(world_frame=0))
        self.reject(lambda r: r["screenshots"][CAPTURES[2]].update(world_frame=1))

    def test_synthetic_history_cannot_be_relabelled_as_actual_earning(self):
        for key, value in (("progression_playthrough", True), ("native_trial_gameplay_observed", True),
                           ("native_physical_fragment_acquisition_observed", True), ("all_fact_timestamps_nonfuture", False),
                           ("setup", "earned_in_game"), ("original_typed_ledger_constraints", False)):
            with self.subTest(key=key):
                self.reject(lambda r: self.phase(r)["qualification_fixture"].update({key: value}))
        self.reject(lambda r: self.phase(r)["qualification_fixture"]["native_selection"].update(native_unique_claim=False))

    def test_owner_and_whole_history_must_match_across_frames(self):
        self.reject(lambda r: self.phase(r).update(native_owner=uid(99)))
        self.reject(lambda r: self.phase(r)["qualification_fixture"].update(fragment_uuid=uid(99)))
        self.reject(lambda r: self.phase(r, 0).update(judgment_widget_enabled=False))

    def test_free_nonfinite_boolean_wrong_quote_or_missing_cooldown_are_refused(self):
        for key, value in (("native_entry_paid", 0), ("native_entry_paid", float("nan")),
                           ("native_mana_maximum", float("inf")), ("native_mana_before", True),
                           ("native_mana_after", 1000), ("native_cooldown_started", False)):
            with self.subTest(key=key, value=value):
                self.reject(lambda r: self.phase(r).update({key: value}))
        self.reject(lambda r: self.phase(r).update(native_entry_paid=299, native_mana_after=701))

    def test_phase_switch_cannot_replace_or_reuse_a_paid_source(self):
        self.reject(lambda r: self.phase(r, 2).update(native_source_uuid=uid(88)))
        self.reject(lambda r: self.phase(r, 2).update(native_cast_event=uid(88)))
        self.reject(lambda r: self.phase(r, 3).update(native_cast_event=self.phase(r)["native_cast_event"]))
        self.reject(lambda r: self.phase(r, 3).update(native_source_uuid=self.phase(r)["native_source_uuid"]))

    def test_original_visual_budgets_and_real_phases_are_required(self):
        mutations = ((1, {"rendered_nodes": 13}), (1, {"bone_charging_nodes": 0}),
                     (2, {"firing_nodes": 0}), (3, {"source_age_ticks": 20}),
                     (4, {"source_age_ticks": 220}), (5, {"firing_nodes": 1}),
                     (6, {"charge_ticks": 1}), (6, {"beam_length": 5}),
                     (7, {"beam_length": 385}), (8, {"physical_endpoints": 4}),
                     (8, {"remaining_ticks": 401}))
        for index, values in mutations:
            with self.subTest(index=index, values=values):
                self.reject(lambda r: self.phase(r, index).update(values))

    def test_capture_metadata_cannot_stand_in_for_actual_draws(self):
        self.reject(lambda r: self.phase(r).update(production_draws=[]))
        self.reject(lambda r: r["screenshots"][CAPTURES[1]].update(source_ability="gaster_blaster"))
        self.reject(lambda r: r["screenshots"][CAPTURES[1]].update(sha256="placeholder"))

    def test_each_source_requires_its_actual_renderer_component(self):
        for index in range(1, len(CAPTURES)):
            for draws in (["unrelated:renderer"], ["sans:unrelated_renderer"], ["sans:formation_nodes_3"]):
                with self.subTest(index=index, draws=draws):
                    self.reject(lambda r: self.phase(r, index).update(production_draws=draws))
        self.reject(lambda r: self.phase(r).update(rendered_nodes=6))
        self.reject(lambda r: self.phase(r).update(production_draws=["sans:paid_gaster_nodes_12", "unrelated:renderer"]))

    def test_judgment_phase_requires_the_actual_original_source_age(self):
        for index, invalid in ((6, (-1, 29, 999, True, 5.0)), (7, (0, 28, 36, 999, True, 30.0))):
            self.reject(lambda r: self.phase(r, index).pop("source_age_ticks"))
            for age in invalid:
                with self.subTest(index=index, age=age):
                    self.reject(lambda r: self.phase(r, index).update(source_age_ticks=age))
        for index, bounds in ((6, (0, 28)), (7, (29, 35))):
            for age in bounds:
                with self.subTest(index=index, age=age):
                    valid = deepcopy(self.good)
                    self.phase(valid, index)["source_age_ticks"] = age
                    self.assertEqual(verify_judgment_authority(valid)["paid_sources"], 5)


if __name__ == "__main__":
    unittest.main()
