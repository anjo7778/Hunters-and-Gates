"""Synthetic retirement reader controls; these never claim Minecraft execution."""
from copy import deepcopy
from pathlib import Path
import json
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from sans_menu_evidence import (CAPTURES, CHECKS, FLAGS, ID, PAGES, PREFIX, PREPARATION_CAPTURES,
                                PREPARATION_CHECKS, PREPARATION_FLAGS, ZEROS, verify_retired_ability_denials)

ROOT = Path(__file__).resolve().parents[1]


class SansMenuEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.good = json.loads((ROOT / "tests/fixtures/sans_colossus_menu.json").read_text())
        self.catalog = json.loads((ROOT / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_text())

    @staticmethod
    def row(result):
        return result["family_retired_ability_denied"][ID]

    @staticmethod
    def frame(result, suffix="loadout"):
        return result["screenshots"][PREFIX + suffix]

    @classmethod
    def route(cls, result):
        return cls.row(result)["hostile_boss"]["preparation_path"]

    def reject(self, mutate):
        changed = deepcopy(self.good); mutate(changed)
        with self.assertRaisesRegex(ValueError, "Colossus retirement"):
            verify_retired_ability_denials(self.catalog, changed)

    def test_retired_root_has_only_its_strict_negative_evidence_contract(self):
        import verify_client_smoke as client
        self.assertNotIn(ID, client.GALLERY)
        self.assertTrue(set(CAPTURES).issubset(client.REQUIRED))

    def test_complete_negative_contract_passes_without_claiming_runtime_execution(self):
        self.assertEqual(verify_retired_ability_denials(self.catalog, self.good), {ID})
        self.assertIn("Unit-test data only", self.good["synthetic_fixture"])

    def test_exact_retirement_set_is_required(self):
        self.reject(lambda r: r.pop("family_retired_ability_denied"))
        self.reject(lambda r: r["family_retired_ability_denied"].update(gaster_blaster=self.row(r)))
        self.reject(lambda r: self.row(r).update(reason="not tested"))
        self.reject(lambda r: self.row(r).update(source_commit="stale"))
        self.assertEqual(verify_retired_ability_denials({"abilities": []}, {}), set())

    def test_retirement_never_substitutes_positive_cast_or_qualification_denial(self):
        for field in ("family_native_casts", "family_gameplay", "family_render_audit", "family_native_qualification_denied"):
            with self.subTest(field=field):
                self.reject(lambda r: r.setdefault(field, {}).update({ID: {}}))

    def test_all_actual_refusal_preservation_and_lifecycle_flags_are_required(self):
        for field in FLAGS:
            for value in (False, 1, None):
                with self.subTest(field=field, value=value):
                    self.reject(lambda r: self.row(r).update({field: value}))
        self.reject(lambda r: self.row(r).update(cooldown_started=True))

    def test_no_payment_source_effect_or_reopened_activity_is_accepted(self):
        for field in ZEROS:
            for value in (1, False, None):
                with self.subTest(field=field, value=value):
                    self.reject(lambda r: self.row(r).update({field: value}))
        for field, value in (("mana_before", 0), ("mana_after", 999), ("mana_after", float("nan")), ("mana_before", True)):
            with self.subTest(field=field):
                self.reject(lambda r: self.row(r).update({field: value}))

    def test_real_stale_packet_and_no_screen_interval_are_required(self):
        for field, value in (("request_count", 0), ("request_count", 2), ("request_count", True), ("request_tick", -1),
                             ("observed_tick", 119), ("no_screen_frames", 2), ("request_token", "fake")):
            with self.subTest(field=field, value=value):
                self.reject(lambda r: self.row(r).update({field: value}))
        self.reject(lambda r: self.frame(r, "world")["family_phase"].update(native_request_observed=False))
        self.reject(lambda r: self.frame(r, "world")["family_phase"].update(active_player_summons=1))
        self.reject(lambda r: self.frame(r, "world").update(screen_class="test.Menu"))

    def test_legacy_data_and_native_state_hashes_must_survive_exactly(self):
        for field in ("reopened_roster_sha256", "reopened_settings_sha256", "progression_after_sha256", "inventory_after_sha256"):
            with self.subTest(field=field):
                self.reject(lambda r: self.row(r).update({field: "0" * 64}))
        self.reject(lambda r: self.row(r).update(saved_owner_uuid="44444444-4444-4444-8444-444444444444"))

    def test_every_other_root_is_preserved_and_the_removed_root_is_hidden(self):
        self.reject(lambda r: self.row(r)["visible_root_ids"].pop())
        self.reject(lambda r: self.row(r)["visible_root_ids"].append(ID))
        self.reject(lambda r: self.frame(r)["family_screen"]["registered_root_ids"].pop())
        self.reject(lambda r: self.frame(r)["family_screen"]["widget_labels"].append("Colossus management"))
        self.reject(lambda r: self.frame(r, "refinements")["family_screen"]["widget_labels"].remove("Armor: OFF"))
        self.reject(lambda r: self.frame(r, "refinements")["family_screen"]["widget_labels"].remove("Release refinements"))

    def test_real_production_pages_and_ordered_owner_barrier_are_required(self):
        for suffix in ("loadout", "refinements"):
            with self.subTest(suffix=suffix):
                self.reject(lambda r: self.frame(r, suffix).update(screen_class="test.FakeMenu"))
                self.reject(lambda r: self.frame(r, suffix).update(construct_kind=-1))
                self.reject(lambda r: self.frame(r, suffix)["family_screen"].update(ordered_owner_menu_received=False))
                self.reject(lambda r: self.frame(r, suffix)["family_screen"].update(retired_menu_opened=True))

    def test_all_original_and_preparation_frames_are_mandatory(self):
        for name in CAPTURES:
            with self.subTest(name=name):
                self.reject(lambda r: r["screenshots"].pop(name))
                self.reject(lambda r: r["screenshots"][name].update(sha256="unverified"))
        self.reject(lambda r: self.frame(r, "refinements").update(sha256=self.frame(r)["sha256"]))
        self.reject(lambda r: self.frame(r, "refinements").update(render_frame=200))
        self.reject(lambda r: r.update(rendered_frames=209))
        self.reject(lambda r: r.update(world_frames=179))

    def test_hostile_shared_rig_still_requires_live_production_session(self):
        for field, value in (("native_session_live", False), ("boss_survived", False), ("certificate_earned", True),
                             ("trial_abandoned", False), ("fixture_restored", False), ("source", ID)):
            with self.subTest(field=field):
                self.reject(lambda r: self.row(r)["hostile_boss"].update({field: value}))
        self.reject(lambda r: r["family_render_audit"].pop("sans_judgment_trial"))
        self.reject(lambda r: self.frame(r, "hostile_boss")["family_phase"].update(render_source=ID))
        self.reject(lambda r: self.frame(r, "hostile_boss")["family_phase"].update(boss_uuid=self.row(r)["owner_uuid"]))
        self.reject(lambda r: self.frame(r, "hostile_boss")["family_phase"].update(seeded_checkpoint=0))

    def test_native_selection_preparation_requires_real_input_and_original_owner(self):
        self.reject(lambda r: self.row(r)["hostile_boss"].pop("preparation_path"))
        for field in PREPARATION_FLAGS:
            for value in (False, 1, None):
                with self.subTest(field=field, value=value):
                    self.reject(lambda r: self.route(r).update({field: value}))
        for field, value in (("owner_uuid", "44444444-4444-4444-8444-444444444444"),
                             ("native_finished", True), ("certificate_earned", True),
                             ("choice_input", "direct native packet"), ("hall_entry_input", "server Hall invocation"),
                             ("native_choice_count", 1), ("native_choice_count", True)):
            with self.subTest(field=field, value=value):
                self.reject(lambda r: self.route(r).update({field: value}))

    def test_preparation_cannot_award_or_rewrite_native_progression(self):
        for field, value in (("native_points_before", 0), ("native_points_after", 999), ("native_points_after", float("nan")),
                             ("native_job_before", False), ("native_job_after", 1), ("native_claims_after", 1),
                             ("progression_after_sha256", "0" * 64), ("trial_after_sha256", "0" * 64)):
            with self.subTest(field=field, value=value):
                self.reject(lambda r: self.route(r).update({field: value}))

    def test_ordinary_preparation_must_span_native_reopen_cadence_and_real_frames(self):
        for field, value in (("native_reopen_interval_ticks", 20), ("ordinary_player_tick_end", 440),
                             ("ordinary_player_tick_start", -1), ("ordinary_world_frames", 2),
                             ("ordinary_first_audit_frame", 110), ("ordinary_last_audit_frame", 119),
                             ("native_choice_audit_frames", [110, 110]), ("native_choice_audit_frames", [110, 280])):
            with self.subTest(field=field, value=value):
                self.reject(lambda r: self.route(r).update({field: value}))

    def test_preparation_cannot_substitute_or_reorder_native_screens(self):
        for name in PREPARATION_CAPTURES:
            with self.subTest(name=name):
                self.reject(lambda r: r["screenshots"][name].update(screen_class="test.ProxySelection"))
                self.reject(lambda r: r["screenshots"][name]["family_screen"].update(certificate_earned=True))
                self.reject(lambda r: r["screenshots"][name]["family_screen"].update(native_choice_count=2))
        self.reject(lambda r: self.frame(r, "native_selection")["family_screen"].update(choice_identity="other:vessel"))
        self.reject(lambda r: self.frame(r, "native_selection_return")["family_screen"].update(choice_active=False))
        self.reject(lambda r: self.frame(r, "trial_preparation")["family_screen"]["widget_labels"].remove("Vessel selection"))
        self.reject(lambda r: self.frame(r, "native_selection_return").update(render_frame=225))
        self.reject(lambda r: self.frame(r, "native_selection").update(sha256=self.frame(r)["sha256"]))
        self.reject(lambda r: self.frame(r, "trial_preparation").update(sha256=self.frame(r, "native_selection")["sha256"]))
        self.reject(lambda r: self.frame(r, "trial_preparation").update(family_screen=None))
        self.reject(lambda r: r["checks"].insert(r["checks"].index(PREPARATION_CHECKS[0]), r["checks"].pop(r["checks"].index(PREPARATION_CHECKS[-1]))))

    def test_returned_native_selection_may_retain_its_original_unchanged_image(self):
        self.frame(self.good, "native_selection_return")["sha256"] = self.frame(self.good, "native_selection")["sha256"]
        self.assertEqual(verify_retired_ability_denials(self.catalog, self.good), {ID})

    def test_save_rejoin_cannot_be_skipped_or_reordered(self):
        for check in CHECKS:
            with self.subTest(check=check):
                self.reject(lambda r: r["checks"].remove(check))
        self.reject(lambda r: r["checks"].reverse())
