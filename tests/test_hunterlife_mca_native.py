import copy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import prepare_hunterlife_mca_policy as config
import verify_hunterlife_native as native

SOURCE = "c" * 40


def proof_line(policy=config.POLICY):
    targeted = policy == config.OWNED_POPULATION_POLICY
    return (f"[main/INFO] HG_HUNTERLIFE_MCA_POLICY source={SOURCE} stage=native-server "
            f"policy={policy} mca_version={config.MCA_IDENTITY['modIds']['mca']} "
            f"mca_sha256={config.MCA_IDENTITY['sha256']} config_version=2 "
            "launchIntoDestiny=false overwriteOriginalVillagers="
            + ("true owned_population_exemption=true" if targeted else "false"))


class McaNativePolicyEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.trial = self.root / "trial"
        self.prepare(self.trial)
        self.pin = [copy.deepcopy(config.MCA_IDENTITY)]
        self.log = proof_line()

    def prepare(self, target, source_config=None, policy=config.POLICY):
        with patch.object(config, "verify_mca_archive", return_value=copy.deepcopy(config.MCA_IDENTITY)):
            config.prepare(target, policy=policy, source_commit=SOURCE,
                           mca_jar=self.root / "mca.jar", source_config=source_config)

    def check(self, policy=config.POLICY):
        return native.check_mca_policy(self.trial, SOURCE, self.pin, self.log, policy)

    def targeted(self):
        self.trial = self.root / "targeted-trial"
        self.prepare(self.trial, policy=config.OWNED_POPULATION_POLICY)
        self.log = proof_line(config.OWNED_POPULATION_POLICY)

    def test_targeted_policy_requires_ordinary_conversion_and_native_exemption(self):
        self.targeted()
        result = self.check(config.OWNED_POPULATION_POLICY)
        self.assertEqual(result["policy"], config.OWNED_POPULATION_POLICY)
        self.assertTrue(result["native_config_observed"])
        self.assertFalse(result["saved_world_reopen_observed"])

    def test_historical_global_policy_cannot_be_credited_as_targeted(self):
        self.log = proof_line(config.OWNED_POPULATION_POLICY)
        with self.assertRaises(ValueError):
            self.check(config.OWNED_POPULATION_POLICY)

    def test_targeted_native_config_cannot_silently_disable_ordinary_conversion(self):
        self.targeted()
        path = self.trial / config.CONFIG_PATH
        current = json.loads(path.read_bytes())
        current["overwriteOriginalVillagers"] = False
        path.write_text(json.dumps(current))
        with self.assertRaises(ValueError):
            self.check(config.OWNED_POPULATION_POLICY)

    def test_targeted_native_installation_witness_is_required(self):
        self.targeted()
        original = self.log
        for log in (original.replace(" owned_population_exemption=true", ""),
                    original.replace("owned_population_exemption=true", "owned_population_exemption=false")):
            with self.subTest(log=log):
                self.log = log
                with self.assertRaises(ValueError):
                    self.check(config.OWNED_POPULATION_POLICY)

    def test_targeted_client_policy_observations_require_the_complete_ordered_lifecycle(self):
        self.targeted()
        stages = ("client-title", "client-reconnected", "client-completed")
        lines = [self.log.replace("native-server", stage) for stage in stages]
        native.check_mca_policy(self.trial, SOURCE, self.pin, "\n".join(lines),
                               config.OWNED_POPULATION_POLICY, stages)
        for changed in (lines[:1], [lines[0], lines[2]], list(reversed(lines)), lines + lines[:1]):
            with self.subTest(lines=changed), self.assertRaises(ValueError):
                native.check_mca_policy(self.trial, SOURCE, self.pin, "\n".join(changed),
                                       config.OWNED_POPULATION_POLICY, stages)

    def test_historical_policy_does_not_gain_client_acceptance_by_changing_stages(self):
        with self.assertRaises(ValueError):
            native.check_mca_policy(self.trial, SOURCE, self.pin, self.log,
                                   config.POLICY, ("client-title", "client-reconnected", "client-completed"))

    def receipt(self, mutate):
        path = self.trial / config.RECEIPT_NAME
        value = json.loads(path.read_bytes())
        mutate(value)
        path.write_text(json.dumps(value))

    def test_realistic_native_reserialization_uses_snapshot_and_actual_values(self):
        # MCA expands its native defaults and pretty-prints on initialization.
        resolved = {"overwriteOriginalVillagers": False, "launchIntoDestiny": False,
                    "version": 2, "allowDestinyCommandOnce": True, "villagerMaxHealth": 20}
        (self.trial / config.CONFIG_PATH).write_text(json.dumps(resolved, indent=4))
        proof = self.check()
        self.assertTrue(proof["native_config_observed"])
        self.assertEqual(proof["observed_stage"], "native-server")
        self.assertFalse(proof["saved_world_reopen_observed"])

    def test_source_copy_is_bound_before_and_after_native_load(self):
        source = self.root / "mca.json"
        source.write_text('{"version":2,"launchIntoDestiny":true,"overwriteOriginalVillagers":true,"villagerMaxHealth":27}')
        self.trial = self.root / "copied-trial"
        self.prepare(self.trial, source)
        self.check()
        resolved = json.loads((self.trial / config.CONFIG_PATH).read_bytes())
        resolved["villagerMaxHealth"] = 20
        (self.trial / config.CONFIG_PATH).write_text(json.dumps(resolved))
        with self.assertRaises(ValueError):
            self.check()

    def test_changed_prepared_snapshot_is_rejected_even_with_same_flags(self):
        path = self.trial / config.SNAPSHOT_NAME
        path.write_bytes(path.read_bytes() + b"\n")
        with self.assertRaises(ValueError):
            self.check()

    def test_changed_snapshot_and_recomputed_hash_cannot_add_unreviewed_policy(self):
        path = self.trial / config.SNAPSHOT_NAME
        content = json.loads(path.read_bytes())
        content["enableInfection"] = False
        path.write_text(json.dumps(content))
        self.receipt(lambda value: value.update(config_sha256=hashlib.sha256(path.read_bytes()).hexdigest()))
        with self.assertRaises(ValueError):
            self.check()

    def test_copied_original_snapshot_is_required_and_hashed(self):
        source = self.root / "mca.json"
        source.write_text('{"version":2,"launchIntoDestiny":true,"overwriteOriginalVillagers":true}')
        self.trial = self.root / "copied-trial"
        self.prepare(self.trial, source)
        (self.trial / config.SOURCE_SNAPSHOT_NAME).write_bytes(b"{}")
        with self.assertRaises(ValueError):
            self.check()

    def test_native_default_reset_and_wrong_types_are_rejected(self):
        for values in (
            {"version": 2, "launchIntoDestiny": True, "overwriteOriginalVillagers": False},
            {"version": 2, "launchIntoDestiny": False, "overwriteOriginalVillagers": True},
            {"version": 2.0, "launchIntoDestiny": False, "overwriteOriginalVillagers": False},
            {"version": 2, "launchIntoDestiny": 0, "overwriteOriginalVillagers": False},
        ):
            with self.subTest(values=values):
                (self.trial / config.CONFIG_PATH).write_text(json.dumps(values))
                with self.assertRaises(ValueError):
                    self.check()

    def test_duplicate_keys_in_runtime_file_are_not_accepted(self):
        (self.trial / config.CONFIG_PATH).write_text(
            '{"version":2,"launchIntoDestiny":true,"launchIntoDestiny":false,"overwriteOriginalVillagers":false}')
        with self.assertRaises(ValueError):
            self.check()

    def test_preparation_receipt_cannot_claim_native_success_or_different_source(self):
        original = (self.trial / config.RECEIPT_NAME).read_bytes()
        for mutation in (
            {"source_commit": "d" * 40}, {"nativeConfigObserved": True},
            {"nativeGameplayPassed": True}, {"approvedForActivation": True},
            {"prepared_config_path": "../different.json"}, {"source_config_path": "unexpected.json"},
        ):
            with self.subTest(mutation=mutation):
                (self.trial / config.RECEIPT_NAME).write_bytes(original)
                self.receipt(lambda value: value.update(mutation))
                with self.assertRaises(ValueError):
                    self.check()

    def test_numeric_zero_is_not_false_in_receipt(self):
        self.receipt(lambda value: value["settings"]["launchIntoDestiny"].update(after=0))
        with self.assertRaises(ValueError):
            self.check()

    def test_missing_duplicate_or_malformed_native_proof_is_rejected(self):
        for log in ("", self.log + "\n" + self.log,
                    self.log + "\nHG_HUNTERLIFE_MCA_POLICY", self.log + " trailing=data"):
            with self.subTest(log=log):
                self.log = log
                with self.assertRaises(ValueError):
                    self.check()

    def test_source_stage_archive_and_observed_values_are_exact(self):
        original = proof_line()
        mutations = (
            (SOURCE, "d" * 40), ("native-server", "client-reconnected"),
            (config.POLICY, "off"), (config.MCA_IDENTITY["sha256"], "0" * 64),
            (config.MCA_IDENTITY["modIds"]["mca"], "unreviewed-version"),
            ("config_version=2", "config_version=1"),
            ("launchIntoDestiny=false", "launchIntoDestiny=true"),
            ("overwriteOriginalVillagers=false", "overwriteOriginalVillagers=true"),
        )
        for before, after in mutations:
            with self.subTest(after=after):
                self.log = original.replace(before, after)
                with self.assertRaises(ValueError):
                    self.check()

    def test_missing_or_changed_selected_mca_provider_is_rejected(self):
        for selected in ([], [config.MCA_IDENTITY, config.MCA_IDENTITY],
                         [{**config.MCA_IDENTITY, "sha256": "0" * 64}]):
            with self.subTest(selected=selected), self.assertRaises(ValueError):
                native.check_mca_policy(self.trial, SOURCE, selected, self.log)


class McaNativeVerifierIntegrationTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.build = self.root / "addon/build"
        self.build.mkdir(parents=True)
        self.pin = copy.deepcopy(config.MCA_IDENTITY)
        lock = {"hunter": {"role": "hunterlife", "modIds": {"hunterbond": "4.17.0-beta1"}},
                "dependencies": [self.pin]}
        (self.root / "addon/hunterlife-dependency-trial.audit.json").write_text(json.dumps(lock))
        digest = hashlib.sha256(self.pin["sha256"].encode()).hexdigest()[:24]
        self.raw = self.build / ("slr-addon-gametest-hunterlife-mca-" + digest)
        self.trial = self.build / (self.raw.name + "-mca-policy")
        self.baseline = self.build / "gametest-world"
        self.xml = b'<testsuite><testcase classname="native" name="civilian"/><testcase classname="native" name="tournament"/></testsuite>'
        with patch.object(config, "verify_mca_archive", return_value=self.pin):
            config.prepare(self.trial, policy=config.POLICY, source_commit=SOURCE, mca_jar=self.root / "mca.jar")
        runtime = (f"HG_SLR_ADDON_RUNTIME stage=native-server id=mca version={self.pin['modIds']['mca']} "
                   f"sha256={self.pin['sha256']}\n")
        for directory in (self.raw, self.trial, self.baseline):
            directory.mkdir(exist_ok=True)
            (directory / "family-evidence.json").write_text("{}")
            (directory / "gametest-results.xml").write_bytes(self.xml)
            (directory / "logs").mkdir()
            (directory / "logs/latest.log").write_text(runtime + (proof_line() if directory == self.trial else ""))
        self.addCleanup(patch.stopall)
        patch.object(native, "ROOT", self.root).start()
        patch.object(native, "catalog_at", return_value={}).start()
        patch.object(native, "catalog_hash_at", return_value="catalog").start()
        # Separate controls exercise the real XML, archive-log and policy readers.
        # The mock only avoids needing the unrelated full family catalog fixture.
        self.family = patch.object(native, "verify_gameplay").start()

    def verify(self, selected_policy=config.POLICY):
        return native.verify(SOURCE, "hunterlife-mca", selected_policy)

    def test_opt_in_uses_new_directory_and_keeps_original_reader_behavior(self):
        original = self.verify("off")
        self.assertNotIn("mca_policy_observation", original)
        self.assertEqual(original["native_passed"], 2)
        result = self.verify()
        self.assertTrue(result["mca_policy_observation"]["native_config_observed"])
        self.assertFalse(result["mca_policy_observation"]["saved_world_reopen_observed"])
        self.assertFalse(result["approvedForActivation"])
        self.assertEqual(self.family.call_count, 4)

    def test_policy_proof_cannot_replace_a_failing_native_case(self):
        (self.trial / "gametest-results.xml").write_bytes(
            b'<testsuite><testcase classname="native" name="civilian"><failure/></testcase>'
            b'<testcase classname="native" name="tournament"/></testsuite>')
        with self.assertRaises(ValueError):
            self.verify()

    def test_policy_proof_cannot_replace_missing_native_coverage(self):
        (self.trial / "gametest-results.xml").write_bytes(
            b'<testsuite><testcase classname="native" name="civilian"/></testsuite>')
        with self.assertRaises(ValueError):
            self.verify()

    def test_policy_proof_cannot_replace_actual_archive_witness(self):
        (self.trial / "logs/latest.log").write_text(proof_line())
        with self.assertRaises(ValueError):
            self.verify()

    def test_policy_proof_cannot_replace_existing_family_gate(self):
        self.family.side_effect = ValueError("Original family evidence rejected")
        with self.assertRaisesRegex(ValueError, "family evidence"):
            self.verify()

    def test_wrong_policy_is_rejected(self):
        with self.assertRaises(ValueError):
            self.verify("unsupported")


if __name__ == "__main__":
    unittest.main()
