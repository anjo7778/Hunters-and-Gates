"""Profile/preparation unit controls, never Alpha 2 build or gameplay evidence.

Successful preparation cases use a small synthetic addon and scoped native
provider/Git boundary doubles. The real addon inspector still checks metadata,
bytecode and dependencies; separate negatives retain the real provider gate.
"""
from copy import deepcopy
import hashlib
import io
from pathlib import Path
import shutil
import sys
import tempfile
import tomllib
import unittest
from unittest.mock import patch
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import alpha1_profile as awakening
import alpha2_profile as alpha
import packlib
import publish_power_release as publication

# Generated definition digests at verified Alpha 1 overhaul source b02eee44. A new
# development identity must not silently repin or rewrite that definition.
ALPHA1_MANIFEST = "f3745e19fa8727fae89dbc134300b8c0b2bb4bb7b7636050f7a4cf3c4a0213b9"
ALPHA1_LOCK = "ab0c1e1c9d8962896d3eec4c8c70ae68472a05357bc6a380c4afbd56a9f1242b"
ALPHA1_CONFIGS = "6f516ff2c26f30b364663946720c6d1ff935bab8c59dc9c1d7dea1ff265de953"
ALPHA1_PINS = "b79b917622967d56c9d76d3e679781b303e8649fb10fd935da1dd9219a1367ec"
SOURCE, TREE = "a" * 40, "b" * 40


def digest(data):
    return hashlib.sha256(data).hexdigest()


def copy_definition_sources(destination):
    names = {"manifest.json", "pack.lock.json", awakening.LOCK,
             *packlib.validate(ROOT)[1]["overrides"]}
    for folder in (awakening.CONFIGS, alpha.CONFIGS):
        names.update(path.relative_to(ROOT).as_posix() for path in (ROOT / folder).rglob("*") if path.is_file())
    for name in names:
        target = destination / name
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(ROOT / name, target)


def fixture_addon(version, *, mod_id="huntersgates"):
    """Only an inspector unit fixture; it is not compiled game code."""
    metadata = ('modLoader="javafml"\n[[mods]]\nmodId="' + mod_id + '"\nversion="' + version + '"\n')
    for dependency, required in (("minecraft", "[1.21.1]"), ("neoforge", "[21.1.259,21.2)"),
                                 ("sololeveling", "[1.3.3]")):
        metadata += ('[[dependencies.huntersgates]]\nmodId="' + dependency +
                     '"\ntype="required"\nversionRange="' + required + '"\n')
    stream = io.BytesIO()
    with zipfile.ZipFile(stream, "w") as jar:
        jar.writestr(zipfile.ZipInfo("META-INF/neoforge.mods.toml"), metadata)
        jar.writestr(zipfile.ZipInfo("com/huntersandgates/HuntersGates.class"),
                     b"\xca\xfe\xba\xbe\x00\x00\x00\x41unit-fixture")
    return stream.getvalue()


class AgeOfMonarchsDefinitionTests(unittest.TestCase):
    def test_exact_twenty_four_awakening_pins_and_original_provider_audit_are_reused(self):
        pins = alpha.runtime_pins(ROOT)
        self.assertEqual(pins, awakening.runtime_pins(ROOT))
        self.assertEqual(len(pins), 24)
        self.assertEqual(digest(awakening.encoded(pins)), ALPHA1_PINS)
        self.assertFalse(awakening.TRANSPORT_PROJECTS & {pin.get("projectID") for pin in pins})
        self.assertTrue(all(pin.get("runtimeGroup") != "transport" and pin["side"] == "both" for pin in pins))
        self.assertTrue({245755, 531761, 269024, 1686831}.issubset({pin.get("projectID") for pin in pins}))
        self.assertEqual(alpha.audit(ROOT), awakening.audit(ROOT))
        self.assertIs(alpha.verify_archive, awakening.verify_archive)
        self.assertIs(alpha.audit(ROOT)["approvedForActivation"], False)

    def test_only_display_version_and_release_identity_differ_from_awakening(self):
        original_manifest, original_lock, original_files = awakening.definition(ROOT)
        manifest, lock, files = alpha.definition(ROOT)
        self.assertEqual(alpha.PROFILE, "alpha2-age-of-monarchs-v1")
        self.assertEqual(alpha.VERSION, "0.8.0-alpha.1")
        expected_manifest = deepcopy(original_manifest)
        expected_manifest.update(name="Hunters & Gates — Alpha 2: Age of Monarchs (development candidate)",
                                 version=alpha.VERSION)
        self.assertEqual(manifest, expected_manifest)
        self.assertEqual(set(files), set(original_files))
        self.assertEqual({name: data for name, data in files.items() if name != alpha.RELEASE_CONFIG},
                         {name: data for name, data in original_files.items() if name != alpha.RELEASE_CONFIG})
        self.assertEqual(tomllib.loads(files[alpha.RELEASE_CONFIG].decode()), {"profile": alpha.PROFILE})
        expected_lock = deepcopy(original_lock)
        expected_lock["overrides"][alpha.RELEASE_CONFIG] = digest(files[alpha.RELEASE_CONFIG])
        self.assertEqual(lock, expected_lock)
        waystones = tomllib.loads(files["overrides/config/waystones-common.toml"].decode())
        self.assertEqual(waystones["teleports"],
                         {"enableCosts": False, "transportPets": "DISABLED", "transportLeashed": "DISABLED"})

    def test_awakening_output_and_active_pins_are_byte_preserved(self):
        before = {name: (ROOT / name).read_bytes() for name in ("manifest.json", "pack.lock.json")}
        alpha.definition(ROOT)
        manifest, lock, files = awakening.definition(ROOT)
        self.assertEqual(digest(awakening.encoded(manifest)), ALPHA1_MANIFEST)
        self.assertEqual(digest(awakening.encoded(lock)), ALPHA1_LOCK)
        self.assertEqual(digest(awakening.encoded({name: digest(data) for name, data in files.items()})), ALPHA1_CONFIGS)
        self.assertEqual(before, {name: (ROOT / name).read_bytes() for name in before})
        self.assertEqual((awakening.PROFILE, awakening.VERSION), ("alpha1-awakening-v1", "0.7.1-alpha.1"))

    def test_generated_definition_validates_without_a_published_addon_pin(self):
        manifest, lock, files = alpha.definition(ROOT)
        self.assertEqual(lock["first_party"], [])
        with tempfile.TemporaryDirectory(prefix="alpha2-definition-unit-") as directory:
            root = Path(directory)
            for name, data in {"manifest.json": awakening.encoded(manifest),
                               "pack.lock.json": awakening.encoded(lock), **files}.items():
                target = root / name
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(data)
            self.assertEqual(packlib.validate(root), (manifest, lock))

    def test_other_save_identities_and_extra_config_are_refused(self):
        with tempfile.TemporaryDirectory(prefix="alpha2-definition-negative-unit-") as directory:
            root = Path(directory)
            copy_definition_sources(root)
            config = root / alpha.CONFIGS / "config/huntersgates-release.toml"
            original = config.read_bytes()
            for identity in ("legacy", awakening.PROFILE, "alpha2-age-of-monarchs-v2"):
                with self.subTest(identity=identity):
                    config.write_text('profile = "' + identity + '"\n')
                    with self.assertRaisesRegex(packlib.PackError, "separate new-world"):
                        alpha.definition(root)
            config.write_bytes(original + b"advancedRoutes = true\n")
            with self.assertRaisesRegex(packlib.PackError, "separate new-world"):
                alpha.definition(root)
            config.write_bytes(original)
            (config.parent / "waystones-common.toml").write_text("unreviewed=true\n")
            with self.assertRaisesRegex(packlib.PackError, "overrides only"):
                alpha.definition(root)


class ProfilePreparationTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(prefix="alpha2-preparation-unit-")
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name).resolve()
        copy_definition_sources(self.root)
        self.libs = self.root / "addon/build/libs"
        self.libs.mkdir(parents=True)
        self.addon = self.libs / ("huntersgates-" + alpha.VERSION + ".jar")
        self.original = fixture_addon(alpha.VERSION)
        self.addon.write_bytes(self.original)
        self.destination = self.root / "addon/build/alpha2-unit-candidate"

    def test_both_public_entry_points_keep_exact_explicit_profiles_and_unaccepted_records(self):
        for release in (awakening, alpha):
            with self.subTest(profile=release.PROFILE):
                addon = self.libs / ("huntersgates-" + release.VERSION + ".jar")
                data = fixture_addon(release.VERSION)
                addon.write_bytes(data)
                destination = self.root / "addon/build" / release.PROFILE
                with patch.object(awakening.subprocess, "check_output", side_effect=[SOURCE, TREE, b""]) as git, \
                        patch.object(publication, "inspect_bundled_provider", return_value={}) as provider, \
                        patch.object(publication, "inspect_jar", wraps=publication.inspect_jar) as inspect:
                    record = release.prepare_candidate(self.root, destination, addon)
                inspect.assert_called_once_with(data, release.VERSION, require_provider=True)
                self.assertIs(provider.call_args.kwargs["required"], True)
                self.assertEqual([call.args[0] for call in git.call_args_list], [
                    ["git", "-C", str(self.root), "rev-parse", "HEAD"],
                    ["git", "-C", str(self.root), "rev-parse", "HEAD^{tree}"],
                    ["git", "-C", str(self.root), "status", "--porcelain", "--untracked-files=all"]])
                manifest, lock, files = release.definition(self.root)
                expected = {"schema": 1, "profile": release.PROFILE, "status": "prepared-not-accepted",
                            "source_commit": SOURCE, "source_tree": TREE, "version": release.VERSION,
                            "publication_allowed": False, "studio_activation_allowed": False,
                            "new_world_only": True, "local_addon": {"path": "local-addon/" + addon.name,
                                "sha256": digest(data), "size": len(data)},
                            "third_party": release.runtime_pins(self.root), "definition_sha256": {
                                "manifest.json": digest(awakening.encoded(manifest)),
                                "pack.lock.json": digest(awakening.encoded(lock))},
                            "pending": ["native_reduced_runtime", "natural_survival", "same_world_reopen",
                                        "rendered", "windows_singleplayer", "final_acceptance"]}
                self.assertEqual(record, expected)
                self.assertEqual((destination / "candidate.json").read_bytes(), awakening.encoded(expected))
                self.assertEqual((destination / record["local_addon"]["path"]).read_bytes(), data)
                self.assertEqual(packlib.validate(destination), (manifest, lock))
                for name, raw in files.items():
                    self.assertEqual((destination / name).read_bytes(), raw)

    def test_rejected_destination_and_input_identities_do_not_create_output(self):
        existing = self.root / "addon/build/existing"
        existing.mkdir()
        marker = existing / "owned.dat"
        marker.write_bytes(b"preserve")
        alternate = self.libs / "different-production-name.jar"
        alternate.write_bytes(self.original)
        outside = self.root / "outside.jar"
        outside.write_bytes(self.original)
        cases = [(self.root / "saves", self.addon, "new directory"),
                 (existing, self.addon, "new directory"),
                 (self.destination, outside, "actual newly built"),
                 (self.destination, self.libs / "missing.jar", "actual newly built"),
                 (self.destination, alternate, "exact versioned")]
        for destination, addon, message in cases:
            with self.subTest(destination=destination, addon=addon), \
                    patch.object(publication, "inspect_jar") as inspect, \
                    patch.object(awakening.subprocess, "check_output") as git:
                with self.assertRaisesRegex(packlib.PackError, message):
                    alpha.prepare_candidate(self.root, destination, addon)
                inspect.assert_not_called()
                git.assert_not_called()
        self.assertFalse(self.destination.exists())
        self.assertEqual(marker.read_bytes(), b"preserve")

    def test_linked_addon_or_destination_parent_cannot_redirect_preparation(self):
        original = self.libs / "original.jar"
        self.addon.rename(original)
        try:
            self.addon.symlink_to(original)
        except (OSError, NotImplementedError):
            self.skipTest("Platform does not permit symbolic links for this unit negative control")
        with self.assertRaisesRegex(packlib.PackError, "actual newly built"):
            alpha.prepare_candidate(self.root, self.destination, self.addon)
        self.addon.unlink()
        original.rename(self.addon)
        linked = self.root / "addon/build/linked"
        linked.symlink_to(self.libs, target_is_directory=True)
        with self.assertRaisesRegex(packlib.PackError, "Linked sandbox"):
            alpha.prepare_candidate(self.root, linked / "candidate", self.addon)
        self.assertFalse((self.libs / "candidate").exists())

    def test_wrong_addon_version_or_mod_identity_fails_real_inspection(self):
        for data in (fixture_addon(awakening.VERSION), fixture_addon(alpha.VERSION, mod_id="othermod")):
            self.addon.write_bytes(data)
            with self.subTest(data=digest(data)), \
                    patch.object(publication, "inspect_bundled_provider", return_value={}), \
                    patch.object(awakening.subprocess, "check_output") as git:
                with self.assertRaisesRegex(publication.ReleaseError, "sole expected mod and version"):
                    alpha.prepare_candidate(self.root, self.destination, self.addon)
                git.assert_not_called()
                self.assertFalse(self.destination.exists())

    def test_missing_actual_native_provider_is_not_accepted(self):
        with patch.object(awakening.subprocess, "check_output") as git:
            with self.assertRaisesRegex(publication.ReleaseError, "native staff needs its runtime"):
                alpha.prepare_candidate(self.root, self.destination, self.addon)
            git.assert_not_called()
        self.assertFalse(self.destination.exists())

    def test_dirty_or_untracked_source_is_refused_before_creating_candidate(self):
        for status in (b" M owned-source.java\n", b"?? untracked-source.java\n"):
            with self.subTest(status=status), \
                    patch.object(publication, "inspect_bundled_provider", return_value={}), \
                    patch.object(awakening.subprocess, "check_output", side_effect=[SOURCE, TREE, status]):
                with self.assertRaisesRegex(packlib.PackError, "clean committed source"):
                    alpha.prepare_candidate(self.root, self.destination, self.addon)
                self.assertFalse(self.destination.exists())

    def test_copied_addon_is_the_exact_inspected_snapshot(self):
        actual_inspector = publication.inspect_jar

        def inspect_then_change(data, version, **kwargs):
            result = actual_inspector(data, version, **kwargs)
            self.addon.write_bytes(b"changed after inspection")
            return result

        with patch.object(publication, "inspect_bundled_provider", return_value={}), \
                patch.object(publication, "inspect_jar", side_effect=inspect_then_change), \
                patch.object(awakening.subprocess, "check_output", side_effect=[SOURCE, TREE, b""]):
            record = alpha.prepare_candidate(self.root, self.destination, self.addon)
        self.assertEqual((self.destination / record["local_addon"]["path"]).read_bytes(), self.original)
        self.assertEqual(record["local_addon"]["sha256"], digest(self.original))


if __name__ == "__main__":
    unittest.main()
