"""Offline corruption controls; synthetic receipts never execute or qualify Minecraft."""
import copy
from functools import lru_cache
import hashlib
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import zlib

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_slr_monarch_auras as monarch
import verify_slr_monarch_matrix as matrix

SOURCE = "a" * 40
PLAYER = "12345678-1234-5678-9123-123456789abc"
CONFIG = '[dungeons]\nreplaceTheirSystem = true\nenableCustomDungeons = true\n[balance]\njejuEnabled = true\n'


@lru_cache(maxsize=64)
def png(phase):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    pixels = b"".join(b"\x00" + bytes((x + y + phase) % 256 for x in range(640 * 3)) for y in range(360))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 640, 360, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b""))


IMAGES = {stage: png(index) for index, stage in enumerate(monarch.STAGES)}


class MonarchAuraEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.evidence = self.root / "runtime/client-evidence"
        self.evidence.mkdir(parents=True)
        proof = {
            "schema": 1, "fixture_scope": monarch.FIXTURE_SCOPE, "native_key": monarch.NATIVE_KEY,
            "native_claim_owner": "net.solocraft.util.JobChangeQuestManager.selectVessel",
            "target_native_vessels": [monarch.NATIVE_ID], "earned_progression_playthrough": False,
            "unregistered_monarchs_qualified": False, "automatic_identity_death_or_respawn_refresh_qualified": False,
            "automatic_refresh_scope": monarch.AUTOMATIC_REFRESH_SCOPE, "automatic_config_prior_server_palette": "RED",
            "original_force_color": "AUTO", "original_smoke_color": "MATCH_AURA", "prepared_level": 40.0,
            "prepared_class": "sololeveling:fighter", "independent_family_absent": True,
            "archive_pins": copy.deepcopy(monarch.PINS), "saved_player_uuid": PLAYER,
            **{key: True for key in monarch.TRUE_FIELDS},
        }
        captures, diagnostics = {}, {}
        for index, stage in enumerate(monarch.STAGES):
            manual = stage == "manual_red"
            value = {
                "stage": stage, "player_uuid": PLAYER, "frame_owner_uuid": PLAYER,
                "native_vessel_id": monarch.NATIVE_ID, "native_vessel_kind": "MONARCH", "registered_object": True,
                "palette": "RED" if manual else "BLUE", "smoke_palette": "WHITE" if manual else "BLUE",
                "force_color": "RED" if manual else "AUTO", "smoke_color": "WHITE" if manual else "MATCH_AURA",
                "server_palette": "RED" if manual else "BLUE", "server_received": True,
                "gameplay_focus": True, "third_person": True, "epic_fight_mode": True,
                "frame_wisp_draws": 5, "frame_smoke_draws": 7, "frame_smoke_min_alpha": .2,
                "wisp_renderer": monarch.WISP_RENDERER, "smoke_renderer": monarch.SMOKE_RENDERER,
            }
            proof[stage] = value
            name = "slr_monarch_" + stage
            data = IMAGES[stage]
            (self.evidence / (name + ".png")).write_bytes(data)
            captures[name] = {
                "filename": name + ".png", "sha256": hashlib.sha256(data).hexdigest(), "construct_kind": -1,
                "width": 640, "height": 360, "sampled_colors": 100,
                "render_frame": 50 + index * 20, "world_frame": 40 + index * 20,
                "native_monarch_aura": copy.deepcopy(value),
            }
            diagnostics[name] = {"captured": True}
        self.receipt = {
            "schema": 1, "status": "focused_passed", "verification_scope": "focused_monarch_aura",
            "source_commit": SOURCE, "gallery_selection": [], "native_monarch_aura": proof,
            "compatibility_mods": {"epicfight": True, "wom": True},
            "checks": list(monarch.execution_order()), "screenshots": captures, "capture_diagnostics": diagnostics,
        }

    def verify(self, receipt=None, source=SOURCE):
        return monarch.verify_result(self.receipt if receipt is None else receipt, self.evidence, source)

    def reject(self, mutate):
        value = copy.deepcopy(self.receipt)
        mutate(value)
        with self.assertRaises(ValueError):
            self.verify(value)

    def runtime(self, profile="auras"):
        """Compose synthetic evidence with the real, unchanged audit/config/log gates."""
        addon = self.root / "addon"
        addon.mkdir(exist_ok=True)
        for name in ("slr-addon-trial.audit.json", "hunterlife-dependency-trial.audit.json"):
            (addon / name).write_bytes((ROOT / "addon" / name).read_bytes())
        audit = json.loads((addon / "slr-addon-trial.audit.json").read_bytes())
        if profile == "both":
            lock = json.loads((addon / "hunterlife-dependency-trial.audit.json").read_bytes())
            items = monarch.select(lock, profile, audit)
        else:
            items = monarch.reviewed_candidates(audit, profile)
        self.receipt["slr_addon_runtime"] = {}
        log = []
        for mod_id, (item, version) in monarch.expected_ids(items).items():
            version = "1.0.0" if version == "${file.jarVersion}" else version
            self.receipt["slr_addon_runtime"][mod_id] = {
                "filename": item["filename"], "size": str(item["size"]), "sha256": item["sha256"], "version": version,
            }
            for stage in monarch.LIFECYCLE:
                log.append(f"HG_SLR_ADDON_RUNTIME stage={stage} id={mod_id} version={version} sha256={item['sha256']}")
        if profile == "both":
            policy = monarch.mca_config
            config, before = policy.default_config(policy.OWNED_POPULATION_POLICY)
            values = policy.policy_values(policy.OWNED_POPULATION_POLICY)
            receipt = {
                "schema": 1, "scope": "isolated-hunterlife-mca-config-preparation",
                "policy": policy.OWNED_POPULATION_POLICY, "source_commit": SOURCE, "mca": policy.MCA_IDENTITY,
                "config_path": policy.CONFIG_PATH.as_posix(), "prepared_config_path": policy.SNAPSHOT_NAME,
                "nativeConfigObserved": False, "nativeGameplayPassed": False, "approvedForActivation": False,
                "config_sha256": hashlib.sha256(config).hexdigest(), "source_config": {"kind": "native-defaults", "sha256": None},
                "source_config_path": None, "settings": {key: {"before": before[key], "after": values[key]} for key in policy.POLICY_KEYS},
            }
            (self.evidence.parent / policy.CONFIG_PATH).parent.mkdir(parents=True, exist_ok=True)
            (self.evidence.parent / policy.CONFIG_PATH).write_bytes(config)
            (self.evidence.parent / policy.SNAPSHOT_NAME).write_bytes(config)
            (self.evidence.parent / policy.RECEIPT_NAME).write_text(json.dumps(receipt), encoding="utf-8")
            for stage in monarch.LIFECYCLE:
                log.append(f"HG_HUNTERLIFE_MCA_POLICY source={SOURCE} stage={stage} policy={policy.OWNED_POPULATION_POLICY} "
                           f"mca_version={policy.MCA_IDENTITY['modIds']['mca']} mca_sha256={policy.MCA_IDENTITY['sha256']} "
                           "config_version=2 launchIntoDestiny=false overwriteOriginalVillagers=true owned_population_exemption=true")
        for path in (self.root / "overrides" / monarch.DUNGEON_CONFIG, self.evidence.parent / monarch.DUNGEON_CONFIG):
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(CONFIG, encoding="utf-8")
        log_path = self.evidence.parent / "logs/latest.log"
        log_path.parent.mkdir(parents=True, exist_ok=True)
        log_path.write_text("\n".join(log) + "\n", encoding="utf-8")
        self.write_receipt()

    def write_receipt(self):
        (self.evidence / "result.json").write_text(json.dumps(self.receipt), encoding="utf-8")

    def verify_runtime(self, profile="auras"):
        return monarch.verify(SOURCE, profile, self.evidence, self.root)

    def select_monarch(self, identity, phase=0):
        """Authored corruption-control input, never native or rendered proof."""
        selected = monarch.scenario(identity)
        proof = self.receipt["native_monarch_aura"]
        proof.update(fixture_scope=monarch.fixture_scope(identity), target_native_vessels=["huntersgates:" + identity],
                     automatic_refresh_scope=monarch.automatic_refresh_scope(identity), prepared_class="sololeveling:fighter",
                     prepared_level=selected["minimum_level"], independent_family_absent=True,
                     canonical_native_claim_owner_verified=True, selection_policy_values_restored=True,
                     selection_policy_revision_rewound=False)
        self.receipt["checks"] = list(monarch.execution_order(identity))
        for index, stage in enumerate(monarch.STAGES):
            palette, smoke = ("RED", "WHITE") if stage == "manual_red" else (selected["palette"], selected["palette"])
            proof[stage].update(native_vessel_id="huntersgates:" + identity, palette=palette,
                                smoke_palette=smoke, server_palette=palette)
            name = "slr_monarch_" + stage
            capture = self.receipt["screenshots"][name]
            capture["native_monarch_aura"] = copy.deepcopy(proof[stage])
            data = png(phase + index)
            (self.evidence / capture["filename"]).write_bytes(data)
            capture["sha256"] = hashlib.sha256(data).hexdigest()

    def matrix_inputs(self):
        receipt, evidence = self.receipt, self.evidence
        specifications = []
        try:
            for index, (identity, profile) in enumerate(matrix.EXPECTED):
                self.receipt = copy.deepcopy(receipt)
                self.evidence = self.root / (identity + "-" + profile) / "client-evidence"
                self.evidence.mkdir(parents=True)
                self.select_monarch(identity, index * len(monarch.STAGES))
                self.runtime(profile)
                specifications.append(identity + ":" + profile + "=" + str(self.evidence))
        finally:
            self.receipt, self.evidence = receipt, evidence
        return specifications

    def test_complete_focused_receipt_does_not_promote_other_qualifications(self):
        result = self.verify()
        self.assertEqual(result["qualified_native_vessels"], [monarch.NATIVE_ID])
        self.assertTrue(result["actual_native_claim_and_render_passed"])
        self.assertTrue(result["native_configuration_precedence_passed"])
        self.assertTrue(result["automatic_effective_config_refresh_passed"])
        self.assertEqual(result["automatic_refresh_scope"], monarch.AUTOMATIC_REFRESH_SCOPE)
        self.assertEqual(len(result["screenshot_sha256"]), 4)
        for key in ("full_client_acceptance_passed", "earned_unlock_playthrough_passed", "all_five_monarchs_runtime_qualified",
                    "automatic_identity_death_or_respawn_refresh_qualified", "approved_for_activation"):
            self.assertIs(result[key], False)

    def test_rejects_wrong_source_scope_status_and_incomplete_result(self):
        for key, value in (("source_commit", "b" * 40), ("status", "passed"), ("status", "running"), ("status", "failed"),
                           ("verification_scope", "full"), ("gallery_selection", ["sans"]), ("error", "draw failed"), ("schema", True)):
            with self.subTest(key=key, value=value):
                self.reject(lambda r: r.update({key: value}))
        with self.assertRaises(ValueError):
            self.verify(source="local")

    def test_rejects_unsupported_claims_and_wrong_native_owner_or_key(self):
        for key, value in (("target_native_vessels", [monarch.NATIVE_ID, "huntersgates:plague"]),
                           ("qualified_native_vessels", [monarch.NATIVE_ID]), ("earned_progression_playthrough", True),
                           ("unregistered_monarchs_qualified", True), ("automatic_identity_death_or_respawn_refresh_qualified", True),
                           ("automatic_refresh_scope", "all identity and respawn transitions"), ("automatic_config_prior_server_palette", "BLUE"),
                           ("native_claim_owner", "test.direct_assign"), ("native_key", "test.activate_aura"),
                           ("fixture_scope", "earned native unlock"), ("saved_player_uuid", "missing"),
                           ("original_force_color", {}), ("original_smoke_color", "AUTO"), ("prepared_level", True)):
            with self.subTest(key=key):
                self.reject(lambda r: r["native_monarch_aura"].update({key: value}))

    def test_requires_native_claim_injection_nonmatching_color_control_and_full_restoration(self):
        for key in monarch.TRUE_FIELDS:
            for value in (False, 1, None):
                with self.subTest(key=key, value=value):
                    self.reject(lambda r: r["native_monarch_aura"].update({key: value}))

    def test_rejects_altered_native_pins_and_missing_combat_owners(self):
        for provider in monarch.PINS:
            with self.subTest(provider=provider):
                self.reject(lambda r: r["native_monarch_aura"]["archive_pins"].pop(provider))
                self.reject(lambda r: r["native_monarch_aura"]["archive_pins"][provider].update(sha256="b" * 64))
                self.reject(lambda r: r["native_monarch_aura"]["archive_pins"][provider].update(size=True))
        for provider in ("epicfight", "wom"):
            with self.subTest(provider=provider):
                self.reject(lambda r: r["compatibility_mods"].pop(provider))
                self.reject(lambda r: r["compatibility_mods"].update({provider: 1}))

    def test_requires_actual_registered_monarch_and_expected_native_palette_at_every_stage(self):
        for stage in monarch.STAGES:
            with self.subTest(stage=stage):
                self.reject(lambda r: r["native_monarch_aura"].pop(stage))
            for key, value in (("native_vessel_id", "huntersgates:void"), ("native_vessel_kind", "RULER"),
                               ("player_uuid", "87654321-4321-8765-9123-123456789abc"), ("registered_object", False),
                               ("palette", "PURPLE"), ("smoke_palette", "CRIMSON"), ("force_color", "PURPLE"),
                               ("smoke_color", "BLOOD"), ("server_palette", "PURPLE"), ("server_received", False),
                               ("gameplay_focus", False), ("third_person", False), ("epic_fight_mode", False)):
                with self.subTest(stage=stage, key=key):
                    self.reject(lambda r: r["native_monarch_aura"][stage].update({key: value}))

    def test_requires_actual_native_draw_by_the_claimed_player_in_each_capture_frame(self):
        for stage in monarch.STAGES:
            name = "slr_monarch_" + stage
            for key, value in (("frame_wisp_draws", 0), ("frame_wisp_draws", True), ("frame_wisp_draws", 100_001),
                               ("frame_smoke_draws", 0), ("frame_smoke_draws", True), ("frame_owner_uuid", "other-player"),
                               ("frame_smoke_min_alpha", 0), ("frame_smoke_min_alpha", .01), ("frame_smoke_min_alpha", True),
                               ("frame_smoke_min_alpha", float("nan")), ("frame_smoke_min_alpha", float("inf")),
                               ("frame_smoke_min_alpha", 1.1),
                               ("wisp_renderer", "native.renderWisp:return"), ("smoke_renderer", "native.render:head")):
                with self.subTest(stage=stage, key=key, value=value):
                    self.reject(lambda r: r["screenshots"][name]["native_monarch_aura"].update({key: value}))
            with self.subTest(stage=stage):
                self.reject(lambda r: r["screenshots"][name].pop("native_monarch_aura"))
                self.reject(lambda r: r["capture_diagnostics"][name].update(captured=False))

    def test_requires_distinct_ordered_frames_and_complete_actual_key_save_reopen_sequence(self):
        self.reject(lambda r: r["checks"].remove("activate native Monarch aura down"))
        self.reject(lambda r: r["checks"].remove("Monarch aura world fully disconnects"))
        self.reject(lambda r: r["checks"].append("clean native Monarch aura shutdown"))
        self.reject(lambda r: r.update(checks=list(reversed(r["checks"]))))
        name = "slr_monarch_manual_red"
        for key, value in (("render_frame", 50), ("world_frame", 40), ("world_frame", True)):
            with self.subTest(key=key):
                self.reject(lambda r: r["screenshots"][name].update({key: value}))

    def test_rejects_missing_changed_redirected_or_underdiverse_capture(self):
        name = "slr_monarch_auto_before"
        self.reject(lambda r: r["screenshots"].pop(name))
        self.reject(lambda r: r["screenshots"].update(unrelated={}))
        for key, value in (("filename", "../other.png"), ("sha256", "b" * 64), ("width", 1280),
                           ("sampled_colors", 32), ("sampled_colors", True), ("construct_kind", False)):
            with self.subTest(key=key):
                self.reject(lambda r: r["screenshots"][name].update({key: value}))
        path = self.evidence / (name + ".png")
        path.write_bytes(path.read_bytes() + b"changed")
        with self.assertRaises(ValueError):
            self.verify()

    def test_rejects_corrupt_png_even_with_recomputed_receipt_hash(self):
        name = "slr_monarch_auto_before"
        path = self.evidence / (name + ".png")
        original = path.read_bytes()
        for damaged in (original[:-12], original[:45] + bytes([original[45] ^ 1]) + original[46:]):
            with self.subTest(length=len(damaged)):
                path.write_bytes(damaged)
                value = copy.deepcopy(self.receipt)
                value["screenshots"][name]["sha256"] = hashlib.sha256(damaged).hexdigest()
                with self.assertRaises(ValueError):
                    self.verify(value)

    def test_rejects_reused_framebuffer_and_symlinked_capture(self):
        name = "slr_monarch_auto_rejoined"
        path = self.evidence / (name + ".png")
        duplicate = IMAGES["auto_before"]
        path.write_bytes(duplicate)
        value = copy.deepcopy(self.receipt)
        value["screenshots"][name]["sha256"] = hashlib.sha256(duplicate).hexdigest()
        with self.assertRaises(ValueError):
            self.verify(value)
        outside = self.root / "outside.png"
        path.rename(outside)
        path.symlink_to(outside)
        with self.assertRaises(ValueError):
            self.verify(value)

    def test_auras_profile_keeps_original_audit_log_and_presentation_gates(self):
        self.runtime()
        result = self.verify_runtime()
        self.assertEqual(result["profile"], "auras")
        self.assertEqual(result["verified_top_level"], [{"slr_aura": "1.2.3"}])
        self.assertIsNone(result["mca_policy_observation"])
        for key, value in (("filename", "changed.jar"), ("size", "1"), ("version", "9.0.0"), ("sha256", "b" * 64)):
            with self.subTest(key=key):
                old = self.receipt["slr_addon_runtime"]["slr_aura"][key]
                self.receipt["slr_addon_runtime"]["slr_aura"][key] = value
                self.write_receipt()
                with self.assertRaises(ValueError):
                    self.verify_runtime()
                self.receipt["slr_addon_runtime"]["slr_aura"][key] = old
        self.write_receipt()
        (self.evidence.parent / monarch.DUNGEON_CONFIG).write_text(CONFIG.replace("jejuEnabled = true", "jejuEnabled = false"))
        with self.assertRaises(ValueError):
            self.verify_runtime()

    def test_requires_all_original_runtime_lifecycle_witnesses(self):
        self.runtime()
        path = self.evidence.parent / "logs/latest.log"
        original = path.read_text()
        for stage in monarch.LIFECYCLE:
            with self.subTest(stage=stage):
                path.write_text("\n".join(line for line in original.splitlines() if f"stage={stage} " not in line))
                with self.assertRaises(ValueError):
                    self.verify_runtime()

    def test_combined_profile_retains_exact_provider_graph_and_native_population_policy(self):
        self.runtime("both")
        result = self.verify_runtime("both")
        self.assertGreater(len(result["verified_top_level"]), 2)
        self.assertTrue(result["mca_policy_observation"]["native_config_observed"])
        self.assertFalse(result["full_client_acceptance_passed"])
        policy = monarch.mca_config
        path = self.evidence.parent / policy.CONFIG_PATH
        before = path.read_bytes()
        path.write_bytes(before.replace(b'"overwriteOriginalVillagers": true', b'"overwriteOriginalVillagers": false'))
        self.assertNotEqual(path.read_bytes(), before)
        with self.assertRaises(ValueError):
            self.verify_runtime("both")
        path.write_bytes(before)
        log_path = self.evidence.parent / "logs/latest.log"
        log_path.write_text(log_path.read_text().replace("owned_population_exemption=true", "owned_population_exemption=false", 1))
        with self.assertRaises(ValueError):
            self.verify_runtime("both")

    def test_rejects_duplicate_receipt_fields_and_unrelated_profile(self):
        self.runtime()
        path = self.evidence / "result.json"
        path.write_text(path.read_text().replace('"source_commit":', '"source_commit": "' + SOURCE + '", "source_commit":', 1))
        with self.assertRaises(ValueError):
            self.verify_runtime()
        with self.assertRaises(ValueError):
            self.verify_runtime("hunterlife")

    def test_contributed_identity_requires_explicit_selection_and_its_own_palette(self):
        for identity in ("iron_body", "plague", "creation", "void"):
            with self.subTest(identity=identity):
                self.select_monarch(identity)
                result = monarch.verify_result(self.receipt, self.evidence, SOURCE, identity)
                self.assertEqual(result["qualified_native_vessels"], ["huntersgates:" + identity])
                self.assertFalse(result["all_five_monarchs_runtime_qualified"])
                with self.assertRaises(ValueError):
                    self.verify()  # A contributed case cannot satisfy the original default Soul Warden gate.
                wrong = copy.deepcopy(self.receipt)
                wrong["native_monarch_aura"]["auto_before"]["palette"] = "BLUE"
                with self.assertRaises(ValueError):
                    monarch.verify_result(wrong, self.evidence, SOURCE, identity)
        for invalid in ("", "unknown", "SOUL_WARDEN", "huntersgates:plague", None):
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                monarch.verify_result(self.receipt, self.evidence, SOURCE, invalid)

    def test_contributed_cases_require_disclosed_mastery_canonical_claim_and_policy_restoration(self):
        self.select_monarch("iron_body")
        for key, value in (("prepared_level", 99), ("prepared_class", "sololeveling:assassin"), ("independent_family_absent", False),
                           ("canonical_native_claim_owner_verified", False), ("selection_policy_values_restored", False),
                           ("selection_policy_values_restored", 1), ("selection_policy_revision_rewound", True),
                           ("selection_policy_revision_rewound", 0), ("fixture_scope", monarch.FIXTURE_SCOPE)):
            with self.subTest(key=key, value=value):
                wrong = copy.deepcopy(self.receipt)
                wrong["native_monarch_aura"][key] = value
                with self.assertRaises(ValueError):
                    monarch.verify_result(wrong, self.evidence, SOURCE, "iron_body")

    def test_nondefault_combined_evidence_directory_is_separate_from_original_soul_warden(self):
        self.select_monarch("creation")
        self.runtime("both")
        audit = json.loads((self.root / "addon/slr-addon-trial.audit.json").read_bytes())
        lock = json.loads((self.root / "addon/hunterlife-dependency-trial.audit.json").read_bytes())
        _, ordinary = monarch.directories(monarch.select(lock, "both", audit), "both", "pinned")
        expected = self.root / "addon/build" / (ordinary.replace("slr-addon-client-", "slr-monarch-client-", 1)
                   + "-creation" + monarch.mca_config.directory_suffix(monarch.mca_config.OWNED_POPULATION_POLICY))
        self.assertEqual(monarch.runtime_directory("both", "creation", self.root), expected)
        original = self.root / "addon/build" / (ordinary.replace("slr-addon-client-", "slr-monarch-client-", 1)
                   + monarch.mca_config.directory_suffix(monarch.mca_config.OWNED_POPULATION_POLICY))
        self.assertEqual(monarch.runtime_directory("both", root=self.root), original)
        expected.parent.mkdir(parents=True)
        self.evidence.parent.rename(expected)
        result = monarch.verify(SOURCE, "both", root=self.root, monarch="creation")
        self.assertEqual(result["monarch"], "creation")
        with self.assertRaises(ValueError):
            monarch.verify(SOURCE, "both", root=self.root)

    def test_matrix_rechecks_all_ten_raw_cases_without_promoting_complete_acceptance(self):
        specifications = self.matrix_inputs()
        result = matrix.verify(SOURCE, specifications, self.root)
        self.assertEqual(result["case_count"], 10)
        self.assertEqual(set(result["cases"]), {identity + ":" + profile for identity, profile in matrix.EXPECTED})
        self.assertTrue(result["all_five_monarchs_runtime_qualified"])
        self.assertEqual(len({digest for case in result["cases"].values()
                             for digest in case["screenshot_sha256"].values()}), 40)
        for key in ("original_eleven_slr_gates_satisfied", "full_client_acceptance_passed", "earned_unlock_playthrough_passed",
                    "automatic_identity_death_or_respawn_refresh_qualified", "approved_for_activation"):
            self.assertIs(result[key], False)

    def test_matrix_rejects_missing_duplicate_unknown_reused_or_wrong_source_cases(self):
        specifications = self.matrix_inputs()
        invalid = [specifications[:-1], specifications + [specifications[0]],
                   specifications[:-1] + [specifications[0]],
                   specifications[:-1] + [specifications[-1].replace("void:both=", "shadow:both=")],
                   specifications[:-1] + ["void:both=" + specifications[0].partition("=")[2]]]
        for values in invalid:
            with self.subTest(values=values[-1]), self.assertRaises(ValueError):
                matrix.verify(SOURCE, values, self.root)
        with self.assertRaises(ValueError):
            matrix.verify("b" * 40, specifications, self.root)
        with self.assertRaises(ValueError):
            matrix.verify("local", specifications, self.root)

    def test_matrix_reopens_original_runtime_config_and_receipts_instead_of_trusting_summaries(self):
        specifications = self.matrix_inputs()
        evidence = Path(specifications[-1].partition("=")[2])
        log = evidence.parent / "logs/latest.log"
        config = evidence.parent / monarch.mca_config.CONFIG_PATH
        receipt_path = evidence / "result.json"
        receipt = json.loads(receipt_path.read_bytes())
        changed = copy.deepcopy(receipt)
        changed["slr_addon_runtime"]["slr_aura"]["sha256"] = "b" * 64
        corruptions = [(log, log.read_bytes().replace(b"stage=client-completed", b"stage=missing")),
                       (config, config.read_bytes().replace(b'"overwriteOriginalVillagers": true', b'"overwriteOriginalVillagers": false')),
                       (receipt_path, json.dumps(changed).encode()),
                       (receipt_path, json.dumps(monarch.verify(SOURCE, "both", evidence, self.root, "void")).encode())]
        for path, altered in corruptions:
            with self.subTest(path=path):
                original = path.read_bytes()
                try:
                    path.write_bytes(altered)
                    with self.assertRaises(ValueError):
                        matrix.verify(SOURCE, specifications, self.root)
                finally:
                    path.write_bytes(original)

    def test_matrix_rejects_framebuffer_reused_between_otherwise_valid_cases(self):
        specifications = self.matrix_inputs()
        original = Path(specifications[0].partition("=")[2]) / "slr_monarch_auto_before.png"
        evidence = Path(specifications[-1].partition("=")[2])
        duplicate = evidence / original.name
        duplicate.write_bytes(original.read_bytes())
        path = evidence / "result.json"
        receipt = json.loads(path.read_bytes())
        receipt["screenshots"]["slr_monarch_auto_before"]["sha256"] = hashlib.sha256(duplicate.read_bytes()).hexdigest()
        path.write_text(json.dumps(receipt))
        # All per-case guards still pass; only the cross-case original-image check detects this reuse.
        self.assertTrue(monarch.verify(SOURCE, "both", evidence, self.root, "void")["actual_native_claim_and_render_passed"])
        with self.assertRaises(ValueError):
            matrix.verify(SOURCE, specifications, self.root)


if __name__ == "__main__":
    unittest.main()
