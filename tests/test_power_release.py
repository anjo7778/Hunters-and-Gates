from copy import deepcopy
import hashlib
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
import urllib.parse
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import publish_power_release as release


VERSION = "0.2.0-alpha.1"
SOURCE = "a" * 40
MAIN = "b" * 40
TREE = "c" * 40
CLASS = b"\xca\xfe\xba\xbe\x00\x00\x00\x41fixture"
METADATA = '''modLoader="javafml"
[[mods]]
modId="huntersgates"
version="0.2.0-alpha.1"
[[dependencies.huntersgates]]
modId="minecraft"
type="required"
versionRange="[1.21.1]"
[[dependencies.huntersgates]]
modId="neoforge"
type="required"
versionRange="[21.1.259,21.2)"
[[dependencies.huntersgates]]
modId="sololeveling"
type="required"
versionRange="[1.3.3]"
'''


def make_jar(extra=None, metadata=METADATA, bytecode=CLASS):
    contents = {"META-INF/neoforge.mods.toml": metadata,
                "com/huntersandgates/HuntersGates.class": bytecode}
    contents.update(extra or {})
    stream = io.BytesIO()
    with zipfile.ZipFile(stream, "w") as jar:
        for name, data in contents.items():
            # Preserve intentionally unsafe names on Windows too: passing a plain
            # filename normalizes its backslashes before the validator sees it.
            entry=zipfile.ZipInfo(name)
            entry.filename=entry.orig_filename=name
            jar.writestr(entry, data)
    return stream.getvalue()


def make_sized_jar(size, extra=None):
    contents = dict(extra or {})
    padding = "assets/huntersgates/size-boundary.bin"
    contents[padding] = b""
    overhead = len(make_jar(contents))
    if size < overhead:
        raise ValueError("Requested size cannot contain the addon fixture.")
    contents[padding] = b"\0" * (size - overhead)
    return make_jar(contents)


SLR_COMPAT_PROVIDERS = {
    "huntersgates.mca_revive.mixins.json": ["mcacrime", "playerrevive"],
    "huntersgates.mca_population.mixins.json": ["mca", "hunter_society"],
    "huntersgates.hunterlife.mixins.json": ["hunterbond", "hunter_society"],
    "huntersgates.slr_aura.mixins.json": ["slr_aura", "sololeveling"],
}


def compatibility_fixture(name):
    resources = Path(__file__).resolve().parents[1] / "addon/src/main/resources"
    config = json.loads((resources / name).read_bytes())
    classes = [config["plugin"]] + [config["package"] + "." + item for item in config["mixins"]]
    files = {item.replace(".", "/") + ".class": CLASS for item in classes}
    files[name] = json.dumps(config)
    metadata = (METADATA + '\n[[mixins]]\nconfig="' + name + '"\nrequiredMods='
                + json.dumps(SLR_COMPAT_PROVIDERS[name]) + '\n')
    return files, metadata, config

class FakeGitHub:
    """In-memory release API: tests never contact GitHub or publish anything."""
    def __init__(self):
        self.calls = []
        self.release = None
        self.tag = None
        self.assets = {}
        self.source_tree = self.main_tree = TREE
        self.corrupt_upload = False

    @property
    def writes(self):
        return [call for call in self.calls if call[0] != "GET"]

    def request(self, method, path, **options):
        self.calls.append((method, path, deepcopy(options)))
        endpoint = path.removeprefix("/repos/" + release.REPOSITORY)
        payload = options.get("payload", {})
        if method == "GET":
            if endpoint == "/git/ref/heads/main":
                return {"object": {"type": "commit", "sha": MAIN}}
            if endpoint == "/git/commits/" + SOURCE:
                return {"tree": {"sha": self.source_tree}}
            if endpoint == "/git/commits/" + MAIN:
                return {"tree": {"sha": self.main_tree}}
            if endpoint.startswith("/releases/tags/"):
                return deepcopy(self.release)
            if endpoint.startswith("/releases?"):
                return [deepcopy(self.release)] if self.release else []
            if endpoint.startswith("/git/ref/tags/"):
                return deepcopy(self.tag)
            if endpoint == "/releases/42/assets":
                return list(deepcopy(self.assets).values())
        elif method == "POST":
            if endpoint == "/git/refs":
                self.tag = {"object": {"type": "commit", "sha": payload["sha"]}}
                return deepcopy(self.tag)
            if endpoint == "/releases":
                self.release = dict(payload, id=42)
                return deepcopy(self.release)
            if endpoint.startswith("/releases/42/assets?name="):
                name = urllib.parse.parse_qs(urllib.parse.urlparse(endpoint).query)["name"][0]
                data = options["data"]
                asset = {"name": name, "state": "uploaded", "size": len(data),
                         "digest": "sha256:" + ("0" * 64 if self.corrupt_upload else release.digest(data))}
                self.assets[name] = asset
                return deepcopy(asset)
        elif method == "PATCH" and endpoint == "/releases/42":
            self.release.update(payload)
            return deepcopy(self.release)
        raise AssertionError(f"Unexpected API request: {method} {endpoint}")


class ReleaseTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        (self.root / "addon/build/libs").mkdir(parents=True)
        (self.root / "addon/gradle.properties").write_text("mod_version=" + VERSION + "\n")
        self.jar = make_jar()
        self.filename = "huntersgates-" + VERSION + ".jar"
        (self.root / "addon/build/libs" / self.filename).write_bytes(self.jar)
        self.result_path = self.root / "test-results/powers/result.json"
        self.result_path.parent.mkdir(parents=True)
        self.result = {"commit": SOURCE, "unit_tests": {"status": "pass", "tests": 16, "failed": 0, "skipped": 0},
                       "native_integration": {"status": "pass", "tests": 33, "failed": 0, "skipped": 0}}
        self.result_path.write_text(json.dumps(self.result))
        self.output = self.root / "bundle"

    def tearDown(self):
        self.temp.cleanup()

    def packaged(self):
        record = release.package(self.root, self.output, SOURCE)
        return release.verify_bundle(self.root, self.output, SOURCE, record["sha256"], record["size"])

    def test_only_exact_version_release_push_can_publish(self):
        env = {"GITHUB_ACTIONS": "true", "GITHUB_EVENT_NAME": "push", "GITHUB_REPOSITORY": release.REPOSITORY,
               "GITHUB_SHA": SOURCE, "GITHUB_REF": "refs/heads/release/huntersgates-v" + VERSION}
        release.publish_context(VERSION, SOURCE, env)
        for key, value in (("GITHUB_REF", "refs/heads/feature/powers"),
                           ("GITHUB_REF", "refs/heads/release/huntersgates-v9.9.9"),
                           ("GITHUB_EVENT_NAME", "pull_request"),
                           ("GITHUB_EVENT_NAME", "workflow_dispatch"),
                           ("GITHUB_REPOSITORY", "someone/fork"), ("GITHUB_SHA", MAIN),
                           ("GITHUB_ACTIONS", "false")):
            with self.subTest(key=key, value=value), self.assertRaises(release.ReleaseError):
                release.publish_context(VERSION, SOURCE, dict(env, **{key: value}))

    def test_package_roundtrip_records_tested_source_and_reproducible_hash(self):
        record, jar, checksums = self.packaged()
        self.assertEqual(jar, self.jar)
        self.assertEqual(record["source_sha"], SOURCE)
        self.assertEqual(record["sha256"], hashlib.sha256(self.jar).hexdigest())
        self.assertEqual(record["tests"], {"unit_tests": 16, "native_integration": 33})
        self.assertEqual(checksums.decode(), record["sha256"] + "  " + self.filename + "\n")
        with self.assertRaises(release.ReleaseError):
            release.package(self.root, self.output, SOURCE)

    def test_exact_21_mib_addon_survives_inspection_and_bundle_roundtrip(self):
        self.jar = make_sized_jar(21 * 1024 * 1024)
        self.assertEqual(len(self.jar), 21 * 1024 * 1024)
        release.inspect_jar(self.jar, VERSION)
        (self.root / "addon/build/libs" / self.filename).write_bytes(self.jar)
        record, jar, checksums = self.packaged()
        self.assertEqual(jar, self.jar)
        self.assertEqual(record["size"], 21 * 1024 * 1024)
        self.assertEqual(record["sha256"], release.digest(self.jar))
        self.assertEqual(checksums.decode(), record["sha256"] + "  " + self.filename + "\n")

    def test_empty_and_one_byte_over_21_mib_addons_are_rejected(self):
        for label, data in (("empty", b""), ("one byte over", make_sized_jar(21 * 1024 * 1024 + 1))):
            with self.subTest(case=label), self.assertRaisesRegex(release.ReleaseError, "Unexpected addon JAR size"):
                release.inspect_jar(data, VERSION)

    def test_compressed_archive_still_rejects_more_than_100_mib_expanded(self):
        stream = io.BytesIO(make_jar())
        with zipfile.ZipFile(stream, "a", compression=zipfile.ZIP_DEFLATED) as jar:
            with jar.open("assets/huntersgates/expanded-size.bin", "w") as payload:
                chunk = b"\0" * (1024 * 1024)
                for _ in range(100):
                    payload.write(chunk)
                payload.write(b"\0")
        data = stream.getvalue()
        self.assertLess(len(data), 21 * 1024 * 1024)
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            self.assertGreater(sum(entry.file_size for entry in jar.infolist()), 100 * 1024 * 1024)
        with self.assertRaisesRegex(release.ReleaseError, "Oversized addon archive"):
            release.inspect_jar(data, VERSION)

    def test_archive_still_rejects_more_than_10000_entries(self):
        data = make_jar({f"assets/huntersgates/count/{index}.txt": b"" for index in range(9999)})
        self.assertLess(len(data), 21 * 1024 * 1024)
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            self.assertEqual(len(jar.infolist()), 10001)
        with self.assertRaisesRegex(release.ReleaseError, "Oversized addon archive"):
            release.inspect_jar(data, VERSION)

    def test_above_old_size_limit_still_rejects_foreign_test_and_nested_payloads(self):
        for name, message in (
                ("net/foreign/Vendor.class", "test or third-party classes"),
                ("com/huntersandgates/test/Fixture.class", "test or third-party classes"),
                ("META-INF/jarjar/extra.jar", "unexpected bundled file")):
            data = make_sized_jar(20 * 1024 * 1024 + 1, {name: CLASS})
            self.assertEqual(len(data), 20 * 1024 * 1024 + 1)
            with self.subTest(name=name), self.assertRaisesRegex(release.ReleaseError, message):
                release.inspect_jar(data, VERSION)

    def test_exact_native_landmark_group_survives_package_and_bundle_verification(self):
        name = "huntersgates.dungeons.mixins.json"
        payload = (Path(__file__).resolve().parents[1] / "addon/src/main/resources" / name).read_bytes()
        self.jar = make_jar({name: payload})
        (self.root / "addon/build/libs" / self.filename).write_bytes(self.jar)
        record, jar, _ = self.packaged()
        self.assertEqual(record["sha256"], release.digest(self.jar))
        with zipfile.ZipFile(io.BytesIO(jar)) as archive:
            self.assertEqual(archive.read(name), payload)
        for unreviewed in ("huntersgates.game_test.landmark.mixins.json",
                           "huntersgates.dungeons.test.mixins.json", "other.dungeons.mixins.json"):
            with self.subTest(name=unreviewed), self.assertRaisesRegex(release.ReleaseError, "unexpected bundled file"):
                release.inspect_jar(make_jar({unreviewed: payload}), VERSION)

    def test_test_failures_missing_checks_and_skips_prevent_packaging(self):
        for section, change in (("unit_tests", {"failed": 1}), ("native_integration", {"status": "not_run"}),
                                ("native_integration", {"tests": 32}), ("unit_tests", {"skipped": 1})):
            result = deepcopy(self.result)
            result[section].update(change)
            self.result_path.write_text(json.dumps(result))
            with self.subTest(section=section, change=change), self.assertRaises(release.ReleaseError):
                release.package(self.root, self.output, SOURCE)
            self.assertFalse(self.output.exists())

    def test_stale_or_unattributed_test_reports_cannot_authorize_a_release(self):
        for commit in (MAIN, None):
            self.result_path.write_text(json.dumps(dict(self.result, commit=commit)))
            with self.subTest(commit=commit), self.assertRaises(release.ReleaseError):
                release.package(self.root, self.output, SOURCE)
            self.assertFalse(self.output.exists())

    def test_expanded_society_source_requires_its_exact_native_evidence(self):
        production = self.root / "addon/src/main/java/com/huntersandgates/society/SocietyServices.java"
        production.parent.mkdir(parents=True)
        production.write_text("class SocietyServices {}", encoding="utf-8")
        with self.assertRaisesRegex(release.ReleaseError, "expanded society"):
            release.package(self.root, self.output, SOURCE)
        self.assertFalse(self.output.exists())

    def test_archive_rejects_vendor_code_test_mod_and_embedded_dependency(self):
        for name in ("net/solocraft/Foreign.class", "com/huntersandgates/test/Fixture.class",
                     "com/huntersandgates/families/fire/FireFieldGameTests.class",
                     "com/huntersandgates/families/fire/FireFieldGameTests$Fixture.class",
                     "com/huntersandgates/families/water/WaterClientProbe.class",
                     "com/huntersandgates/families/time/TimeTest.class",
                     "META-INF/jarjar/dependency.jar", "assets/huntersgates/dependency.jar",
                     "../escape.class", "com\\huntersandgates\\Other.class", "foreign.mixins.json"):
            with self.subTest(name=name), self.assertRaises(release.ReleaseError):
                release.inspect_jar(make_jar({name: CLASS}), VERSION)

    def test_archive_accepts_only_explicit_phase6_external_paths(self):
        root = Path(__file__).resolve().parents[1] / "addon/src/main/resources"
        allowed = ("META-INF/licenses/Polyy-CC0.txt", "META-INF/licenses/MedievalItems-CC0.txt",
                   "META-INF/licenses/ZaddyVoxel-CC0.txt", "META-INF/licenses/QuaterniusMonsters-CC0.txt", "META-INF/licenses/Cleannrooster-MIT.txt",
                   "data/minecraft/tags/block/mineable/pickaxe.json",
                   "data/minecraft/tags/block/needs_iron_tool.json", "data/minecraft/tags/block/needs_diamond_tool.json")
        release.inspect_jar(make_jar({name: (root/name).read_bytes() for name in allowed}), VERSION)
        for name in ("META-INF/licenses/Unverified.txt", "data/minecraft/recipe/foreign.json",
                     "data/minecraft/tags/block/other.json", "data/curios/tags/item/belt.json",
                     "data/curios/curios/slots/ring.json", "top/theillusivec4/curios/Curios.class"):
            with self.subTest(name=name), self.assertRaises(release.ReleaseError):
                release.inspect_jar(make_jar({name: b"{}"}), VERSION)

    def test_only_exact_additive_curios_artifact_tags_are_allowed(self):
        ring="data/curios/tags/item/ring.json"
        necklace="data/curios/tags/item/necklace.json"
        root = Path(__file__).resolve().parents[1] / "addon/src/main/resources"
        release.inspect_jar(make_jar({name:(root/name).read_bytes()
            for name in (ring,necklace,"data/curios/tags/item/back.json")}),VERSION)
        for data in (b'{"replace":true,"values":["huntersgates:phantom_cloak"]}',
                     b'{"replace":false,"values":["minecraft:elytra"]}'):
            with self.subTest(data=data),self.assertRaisesRegex(release.ReleaseError,"Curios artifact"):
                release.inspect_jar(make_jar({"data/curios/tags/item/back.json":data}),VERSION)
        for data in (b'{"replace":true,"values":["huntersgates:regeneration_ring"]}',
                     b'{"replace":false,"values":["minecraft:diamond"]}',
                     b'{"replace":false,"values":["huntersgates:regeneration_ring","huntersgates:regeneration_ring"]}',
                     b'[]'):
            with self.subTest(data=data),self.assertRaisesRegex(release.ReleaseError,"Curios artifact"):
                release.inspect_jar(make_jar({ring:data}),VERSION)

    def test_only_exact_additive_native_battleaxe_tag_is_allowed(self):
        name = "data/minecraft/tags/item/axes.json"
        root = Path(__file__).resolve().parents[1] / "addon/src/main/resources"
        actual = (root/name).read_bytes()
        release.inspect_jar(make_jar({name:actual}), VERSION)
        for payload in (b'{"replace":true,"values":[]}', b'{"replace":false,"values":["minecraft:iron_axe"]}',
                        b'{"replace":false,"values":["huntersgates:argentite_battleaxe"]}'):
            with self.subTest(payload=payload),self.assertRaisesRegex(release.ReleaseError,"battleaxe"):
                release.inspect_jar(make_jar({name:payload}), VERSION)

    def test_archive_accepts_our_registered_native_mixin_configurations(self):
        for name in ("huntersgates.society.mixins.json", "huntersgates.npc-locomotion.mixins.json"):
            config = Path(__file__).resolve().parents[1] / "addon/src/main/resources" / name
            with self.subTest(name=name):
                release.inspect_jar(make_jar({name: config.read_bytes()}), VERSION)

    def test_archive_accepts_exact_production_aircraft_config_without_admitting_other_root_configs(self):
        name = "huntersgates.aircraft.mixins.json"
        config = Path(__file__).resolve().parents[1] / "addon/src/main/resources" / name
        payload = config.read_bytes()
        self.jar = make_jar({name: payload})
        (self.root / "addon/build/libs" / self.filename).write_bytes(self.jar)
        _, packaged, _ = self.packaged()
        with zipfile.ZipFile(io.BytesIO(packaged)) as archive:
            self.assertEqual(archive.read(name), payload)
        for unreviewed in ("huntersgates.aircraft.test.mixins.json",
                           "huntersgates.client_test.modern_cost.mixins.json",
                           "huntersgates.unreviewed.mixins.json", "other.aircraft.mixins.json"):
            with self.subTest(name=unreviewed), self.assertRaisesRegex(
                    release.ReleaseError, "unexpected bundled file"):
                release.inspect_jar(make_jar({unreviewed: payload}), VERSION)

    def test_current_native_mixin_metadata_passes_strict_archive_gate(self):
        resources = Path(__file__).resolve().parents[1] / "addon/src/main/resources"
        metadata = (resources / "META-INF/neoforge.mods.toml").read_text().replace("${version}", VERSION)
        files = {path.name: path.read_bytes() for path in resources.glob("*.mixins.json")}
        files[release.SLS_MIXIN_CLASS] = CLASS
        files["com/huntersandgates/food/mixin/FoodExhaustionMixin.class"] = CLASS
        for name in (release.KOREAN_PRESSER_MIXIN, release.KOREAN_PRESSER_TABLE, release.KOREAN_PRESSER_BRIDGE):
            files[name] = CLASS
        config = json.loads(files[release.LOST_CITIES_MIXIN_CONFIG])
        for name in [config["plugin"]] + [config["package"] + "." + item for item in config["mixins"]]:
            files[name.replace(".", "/") + ".class"] = CLASS
        for name in SLR_COMPAT_PROVIDERS:
            compatibility_files, _, _ = compatibility_fixture(name)
            files.update(compatibility_files)
        release.inspect_jar(make_jar(files, metadata), VERSION)

    def test_every_bundled_native_mixin_rejects_duplicate_keys_and_class_entries(self):
        resources = Path(__file__).resolve().parents[1] / "addon/src/main/resources"
        metadata = (resources / "META-INF/neoforge.mods.toml").read_text(encoding="utf-8").replace("${version}", VERSION)
        files = {path.name: path.read_bytes() for path in resources.glob("*.mixins.json")}
        files[release.SLS_MIXIN_CLASS] = CLASS
        files["com/huntersandgates/food/mixin/FoodExhaustionMixin.class"] = CLASS
        for name in (release.KOREAN_PRESSER_MIXIN, release.KOREAN_PRESSER_TABLE, release.KOREAN_PRESSER_BRIDGE):
            files[name] = CLASS
        lost = json.loads(files[release.LOST_CITIES_MIXIN_CONFIG])
        for name in [lost["plugin"]] + [lost["package"] + "." + item for item in lost["mixins"]]:
            files[name.replace(".", "/") + ".class"] = CLASS
        for name in SLR_COMPAT_PROVIDERS:
            compatibility_files, _, _ = compatibility_fixture(name)
            files.update(compatibility_files)
        release.inspect_jar(make_jar(files, metadata), VERSION)
        for name in sorted(release.REVIEWED_MIXIN_DECLARATIONS):
            config = json.loads(files[name])
            self.assertIn("required", config)
            duplicate = '{"required": false,' + json.dumps(config)[1:]
            with self.subTest(config=name, kind="duplicate JSON key"), self.assertRaisesRegex(
                    release.ReleaseError, "Duplicate addon mixin configuration key"):
                release.inspect_jar(make_jar(dict(files, **{name: duplicate}), metadata), VERSION)
            side = next(key for key in ("mixins", "client", "server") if config.get(key))
            config[side].append(config[side][0])
            with self.subTest(config=name, kind="duplicate native class"), self.assertRaisesRegex(
                    release.ReleaseError, "Duplicate addon mixin class declaration"):
                release.inspect_jar(make_jar(dict(files, **{name: json.dumps(config)}), metadata), VERSION)

    def test_slr_compatibility_configs_require_exact_owned_classes_and_metadata(self):
        for name in SLR_COMPAT_PROVIDERS:
            files, metadata, _ = compatibility_fixture(name)
            with self.subTest(config=name):
                release.inspect_jar(make_jar(files, metadata), VERSION)
            for missing in files:
                with self.subTest(config=name, missing=missing), self.assertRaisesRegex(
                        release.ReleaseError, "SLR compatibility"):
                    release.inspect_jar(make_jar({key: value for key, value in files.items() if key != missing}, metadata), VERSION)
            with self.subTest(config=name, missing="metadata"), self.assertRaisesRegex(
                    release.ReleaseError, "SLR compatibility"):
                release.inspect_jar(make_jar(files, METADATA), VERSION)

    def test_slr_compatibility_configs_reject_changed_hooks_plugins_and_injector_types(self):
        for name in SLR_COMPAT_PROVIDERS:
            files, metadata, config = compatibility_fixture(name)
            changes = (dict(config, required=False), dict(config, required=1),
                       dict(config, plugin=config["plugin"] + "Other"),
                       dict(config, mixins=config["mixins"] + ["UnreviewedMixin"]),
                       dict(config, client=["UnreviewedClientMixin"]),
                       dict(config, injectors={"defaultRequire": 0}),
                       dict(config, injectors={"defaultRequire": True}),
                       {key: value for key, value in config.items() if key != "injectors"})
            for changed in changes:
                with self.subTest(config=name, changed=changed), self.assertRaisesRegex(
                        release.ReleaseError, "SLR compatibility"):
                    release.inspect_jar(make_jar(dict(files, **{name: json.dumps(changed)}), metadata), VERSION)

    def test_slr_compatibility_configs_reject_changed_or_duplicate_provider_conditions(self):
        for name, providers in SLR_COMPAT_PROVIDERS.items():
            files, metadata, _ = compatibility_fixture(name)
            conditions = ([], providers[:1], providers + ["unexpected"], providers + providers[:1],
                          ["unexpected", providers[1]], providers[0])
            for changed in conditions:
                altered = metadata.replace(json.dumps(providers), json.dumps(changed))
                with self.subTest(config=name, providers=changed), self.assertRaisesRegex(
                        release.ReleaseError, "Unexpected or duplicate addon mixin declaration"):
                    release.inspect_jar(make_jar(files, altered), VERSION)
            with self.subTest(config=name, duplicate=True), self.assertRaisesRegex(
                    release.ReleaseError, "Unexpected or duplicate addon mixin declaration"):
                release.inspect_jar(make_jar(files, metadata + metadata[len(METADATA):]), VERSION)

    def test_slr_compatibility_configs_reject_duplicate_json_keys_and_unreviewed_root_paths(self):
        for name in SLR_COMPAT_PROVIDERS:
            files, metadata, config = compatibility_fixture(name)
            duplicate = json.dumps(config).replace('"required": true', '"required": true, "required": true')
            with self.subTest(config=name, duplicate=True), self.assertRaisesRegex(
                    release.ReleaseError, "Duplicate addon mixin configuration key"):
                release.inspect_jar(make_jar(dict(files, **{name: duplicate}), metadata), VERSION)
            unreviewed = name.replace(".mixins.json", ".test.mixins.json")
            with self.subTest(config=name, unreviewed=unreviewed), self.assertRaisesRegex(
                    release.ReleaseError, "unexpected bundled file"):
                release.inspect_jar(make_jar(dict(files, **{unreviewed: json.dumps(config)}), metadata), VERSION)

    def test_native_mixin_metadata_rejects_unreviewed_conditions_fields_and_duplicates(self):
        declarations = (
            'config="unexpected.mixins.json"',
            'config="huntersgates.society.mixins.json"',
            'config="huntersgates.society.mixins.json"\nrequiredMods=["unexpected"]',
            'config="huntersgates.society.mixins.json"\nrequiredMods=["hunter_society","unexpected"]',
            'config="huntersgates.society.mixins.json"\nrequiredMods="hunter_society"',
            'config="huntersgates.npc-locomotion.mixins.json"',
            'config="huntersgates.npc-locomotion.mixins.json"\nrequiredMods=["hunter_society"]',
            'config="huntersgates.lostcities.mixins.json"\nrequiredMods=["lostcities"]',
            'config="huntersgates.mixins.json"\npriority=1000',
            'config="huntersgates.lostcities.mixins.json"\n[[mixins]]\nconfig="huntersgates.lostcities.mixins.json"',
        )
        for declaration in declarations:
            with self.subTest(declaration=declaration), self.assertRaisesRegex(
                    release.ReleaseError, "Unexpected or duplicate addon mixin declaration"):
                release.inspect_jar(make_jar(metadata=METADATA+'\n[[mixins]]\n'+declaration+'\n'), VERSION)

    def test_lost_cities_config_requires_exact_owned_plugin_classes_and_json(self):
        resources = Path(__file__).resolve().parents[1] / "addon/src/main/resources"
        name = release.LOST_CITIES_MIXIN_CONFIG
        config = json.loads((resources / name).read_text())
        metadata = METADATA+'\n[[mixins]]\nconfig="'+name+'"\n'
        classes = [config["plugin"]] + [config["package"] + "." + item for item in config["mixins"]]
        files = {item.replace(".", "/") + ".class": CLASS for item in classes}
        files[name] = json.dumps(config)
        release.inspect_jar(make_jar(files, metadata), VERSION)
        for bad in (dict(config, plugin="unexpected.Plugin"),
                    dict(config, mixins=config["mixins"]+["UnreviewedMixin"]),
                    dict(config, client=["UnreviewedClientMixin"]),
                    dict(config, required=False), dict(config, required=1),
                    dict(config, injectors={"defaultRequire": True})):
            with self.subTest(config=bad), self.assertRaises(release.ReleaseError):
                release.inspect_jar(make_jar(dict(files, **{name: json.dumps(bad)}), metadata), VERSION)
        for missing in (name, *[item.replace(".", "/") + ".class" for item in classes]):
            incomplete = {key: value for key, value in files.items() if key != missing}
            with self.subTest(missing=missing), self.assertRaises(release.ReleaseError):
                release.inspect_jar(make_jar(incomplete, metadata), VERSION)
        with self.assertRaises(release.ReleaseError):
            release.inspect_jar(make_jar(files, METADATA), VERSION)
        plugin_path = config["plugin"].replace(".", "/") + ".class"
        wrong_case = dict(files)
        wrong_case[plugin_path.lower()] = wrong_case.pop(plugin_path)
        with self.assertRaises(release.ReleaseError):
            release.inspect_jar(make_jar(wrong_case, metadata), VERSION)
        duplicate = json.dumps(config).replace('"required": true', '"required": false, "required": true')
        with self.assertRaises(release.ReleaseError):
            release.inspect_jar(make_jar(dict(files, **{name: duplicate}), metadata), VERSION)

    def test_phase6_mixin_declarations_keep_exact_native_dependency_conditions(self):
        declarations = {
            "huntersgates.modern.mixins.json": None,
            "huntersgates.transport.mixins.json": None,
            "huntersgates.aircraft.mixins.json": None,
            "huntersgates.workshop.mixins.json": ["hunter_society", "slrforge"],
            "huntersgates.dungeons.mixins.json": ["slrdungeons"],
        }
        for name, required in declarations.items():
            declaration = '\n[[mixins]]\nconfig="' + name + '"\n'
            condition = '' if required is None else 'requiredMods=' + json.dumps(required) + '\n'
            with self.subTest(config=name, exact=True):
                release.inspect_jar(make_jar(metadata=METADATA + declaration + condition), VERSION)
            invalid = [condition + 'priority=1000\n', condition + declaration]
            if required is None:
                invalid.extend(('requiredMods=[]\n', 'requiredMods=["unexpected"]\n'))
            else:
                invalid.extend(('', 'requiredMods=[]\n', 'requiredMods=["unexpected"]\n',
                                'requiredMods=' + json.dumps(required + ["unexpected"]) + '\n'))
                if len(required) > 1:
                    invalid.append('requiredMods=' + json.dumps(required[:1]) + '\n')
            for bad in invalid:
                with self.subTest(config=name, invalid=bad), self.assertRaisesRegex(
                        release.ReleaseError, "Unexpected or duplicate addon mixin declaration"):
                    release.inspect_jar(make_jar(metadata=METADATA + declaration + bad), VERSION)

    def test_archive_accepts_only_the_reviewed_animal_notice(self):
        name="META-INF/licenses/Quaternius-Animated-Animals-CC0.txt"
        notice=Path(__file__).resolve().parents[1]/"asset-library/licenses/Quaternius-Animated-Animals-CC0.txt"
        release.inspect_jar(make_jar({name:notice.read_bytes()}),VERSION)
        with self.assertRaises(release.ReleaseError):
            release.inspect_jar(make_jar({"META-INF/licenses/Unverified-Assets.txt":"unknown permission"}),VERSION)
    def test_only_reviewed_optional_client_mixin_configuration_is_permitted(self):
        metadata=METADATA+'\n[[mixins]]\nconfig="'+release.SLS_MIXIN_CONFIG+'"\n'
        config=deepcopy(release.SLS_MIXIN_DEFINITION)
        files={release.SLS_MIXIN_CONFIG:json.dumps(config),release.SLS_MIXIN_CLASS:CLASS}
        release.inspect_jar(make_jar(files,metadata),VERSION)
        for bad in (dict(config,required=True),
                    dict(config,mixins=["server.OtherMixin"]),
                    dict(config,client=["client.OtherMixin"]),
                    dict(config,plugin="unexpected.Plugin"),
                    dict(config,injectors={"defaultRequire":True}),
                    dict(config,injectors={"defaultRequire":0.0})):
            with self.subTest(config=bad),self.assertRaises(release.ReleaseError):
                release.inspect_jar(make_jar(dict(files,**{release.SLS_MIXIN_CONFIG:json.dumps(bad)}),metadata),VERSION)
        for incomplete,descriptor in (
                ({release.SLS_MIXIN_CONFIG:files[release.SLS_MIXIN_CONFIG]},metadata),
                ({release.SLS_MIXIN_CLASS:CLASS},metadata),
                (files,METADATA),
                ({},metadata),
                (dict(files,**{"unexpected.mixins.json":"{}"}),metadata),
                (files,metadata+'\n[[mixins]]\nconfig="unexpected.mixins.json"\n')):
            with self.subTest(files=incomplete,metadata=descriptor),self.assertRaises(release.ReleaseError):
                release.inspect_jar(make_jar(incomplete,descriptor),VERSION)
        duplicate=json.dumps(config).replace('"required": false','"required": true, "required": false')
        with self.assertRaises(release.ReleaseError):
            release.inspect_jar(make_jar(dict(files,**{release.SLS_MIXIN_CONFIG:duplicate}),metadata),VERSION)


    def test_food_mixin_requires_exact_owned_class_and_metadata(self):
        name = "huntersgates.food.mixins.json"
        config = json.loads((Path(__file__).resolve().parents[1] / "addon/src/main/resources" / name).read_text())
        metadata = METADATA + '\n[[mixins]]\nconfig="huntersgates.food.mixins.json"\n'
        contents = {name: json.dumps(config), "com/huntersandgates/food/mixin/FoodExhaustionMixin.class": CLASS}
        release.inspect_jar(make_jar(contents, metadata=metadata), VERSION)
        for invalid in (dict(contents, **{name: json.dumps(dict(config, package="foreign.mixins"))}),
                        {name: json.dumps(config)}):
            with self.assertRaisesRegex(release.ReleaseError, "Food mixin"):
                release.inspect_jar(make_jar(invalid, metadata=metadata), VERSION)
        with self.assertRaisesRegex(release.ReleaseError, "sole metadata"):
            release.inspect_jar(make_jar(contents), VERSION)

    def test_korean_presser_requires_exact_optional_metadata_and_owned_classes(self):
        name = release.KOREAN_PRESSER_CONFIG
        config = release.KOREAN_PRESSER_DEFINITION
        metadata = METADATA + '\n[[mixins]]\nconfig="' + name + '"\nrequiredMods=["korean_food"]\n'
        paths = (release.KOREAN_PRESSER_MIXIN, release.KOREAN_PRESSER_TABLE, release.KOREAN_PRESSER_BRIDGE)
        files = {name: json.dumps(config), **{path: CLASS for path in paths}}
        release.inspect_jar(make_jar(files, metadata=metadata), VERSION)
        for missing in (name, *paths):
            incomplete = {key: value for key, value in files.items() if key != missing}
            with self.subTest(missing=missing), self.assertRaises(release.ReleaseError):
                release.inspect_jar(make_jar(incomplete, metadata=metadata), VERSION)
        for bad in (dict(config, required=False), dict(config, mixins=["Unexpected"]),
                    dict(config, injectors={"defaultRequire": True}), dict(config, client=["Unexpected"])):
            with self.subTest(config=bad), self.assertRaises(release.ReleaseError):
                release.inspect_jar(make_jar(dict(files, **{name: json.dumps(bad)}), metadata=metadata), VERSION)
        for bad_metadata in (METADATA, metadata.replace('requiredMods=["korean_food"]', ''),
                             metadata.replace('["korean_food"]', '["korean_food","unexpected"]')):
            with self.subTest(metadata=bad_metadata), self.assertRaises(release.ReleaseError):
                release.inspect_jar(make_jar(files, metadata=bad_metadata), VERSION)
        duplicate = json.dumps(config).replace('"required": true', '"required": false, "required": true')
        with self.assertRaises(release.ReleaseError):
            release.inspect_jar(make_jar(dict(files, **{name: duplicate}), metadata=metadata), VERSION)

    def test_archive_accepts_only_registered_original_civic_notice(self):
        release.inspect_jar(make_jar({"META-INF/licenses/Civic-Original.txt": b"Original civic artwork"}), VERSION)
        with self.assertRaises(release.ReleaseError):
            release.inspect_jar(make_jar({"META-INF/licenses/Unverified-Donor.txt": b"Unverified"}), VERSION)

    def test_archive_accepts_exact_smartphone_provenance_notice_only(self):
        name = "META-INF/licenses/Smartphone-Original.txt"
        notice = Path(__file__).resolve().parents[1] / "asset-library/licenses/Smartphone-Original.txt"
        release.inspect_jar(make_jar({name: notice.read_bytes()}), VERSION)
        for unknown in ("META-INF/licenses/Smartphone-Unreviewed.txt",
                        "META-INF/licenses/Smartphone-Original.jar",
                        "META-INF/licenses/unverified.txt"):
            with self.subTest(name=unknown), self.assertRaisesRegex(release.ReleaseError, "unexpected bundled file"):
                release.inspect_jar(make_jar({unknown: notice.read_bytes()}), VERSION)

    def test_archive_accepts_exact_immersion_notice_without_widening_license_allowlist(self):
        name = "META-INF/licenses/Immersion-Original.txt"
        notice = Path(__file__).resolve().parents[1] / "addon/src/main/resources" / name
        release.inspect_jar(make_jar({name: notice.read_bytes()}), VERSION)
        for unknown in ("META-INF/licenses/Immersion-Unverified.txt",
                        "META-INF/licenses/extra/Immersion-Original.txt"):
            with self.subTest(name=unknown), self.assertRaisesRegex(
                    release.ReleaseError, "unexpected bundled file"):
                release.inspect_jar(make_jar({unknown: b"unreviewed"}), VERSION)

    def test_archive_accepts_both_combined_original_notices(self):
        root = Path(__file__).resolve().parents[1] / "addon/src/main/resources"
        names = ("META-INF/licenses/Appearance-Original.txt", "META-INF/licenses/Immersion-Original.txt")
        release.inspect_jar(make_jar({name: (root / name).read_bytes() for name in names}), VERSION)
        for name in ("META-INF/licenses/Appearance-Unverified.txt", "META-INF/licenses/extra/Appearance-Original.txt"):
            with self.subTest(name=name), self.assertRaisesRegex(release.ReleaseError, "unexpected bundled file"):
                release.inspect_jar(make_jar({name: b"unreviewed"}), VERSION)

    def test_archive_rejects_wrong_version_mod_dependency_and_bytecode(self):
        for metadata in (METADATA.replace(VERSION, "9.9.9"),
                         METADATA.replace('modId="huntersgates"', 'modId="foreign"', 1),
                         METADATA.replace('[1.3.3]', '[1.2.0]'),
                         METADATA + '\n[[mods]]\nmodId="huntersgates_test"\nversion="1"\n'):
            with self.subTest(metadata=metadata), self.assertRaises(release.ReleaseError):
                release.inspect_jar(make_jar(metadata=metadata), VERSION)
        with self.assertRaises(release.ReleaseError):
            release.inspect_jar(make_jar(bytecode=CLASS[:7] + b"\x3d" + CLASS[8:]), VERSION)

    def test_downloaded_artifact_tampering_cannot_replace_build_job_digest(self):
        record, _, _ = self.packaged()
        modified = make_jar({"assets/huntersgates/changed.txt": "changed"})
        (self.output / self.filename).write_bytes(modified)
        record.update(size=len(modified), sha256=release.digest(modified))
        (self.output / release.RECEIPT).write_text(json.dumps(record))
        (self.output / release.CHECKSUMS).write_text(record["sha256"] + "  " + self.filename + "\n")
        with self.assertRaises(release.ReleaseError):
            release.verify_bundle(self.root, self.output, SOURCE, release.digest(self.jar), len(self.jar))

    def test_unexpected_artifact_file_and_source_substitution_are_rejected(self):
        record, _, _ = self.packaged()
        with self.assertRaises(release.ReleaseError):
            release.verify_bundle(self.root, self.output, MAIN, record["sha256"], record["size"])
        (self.output / "third-party.jar").write_bytes(b"extra")
        with self.assertRaises(release.ReleaseError):
            release.verify_bundle(self.root, self.output, SOURCE, record["sha256"], record["size"])

    def test_success_creates_exact_tag_draft_and_only_two_verified_assets(self):
        record, jar, checksums = self.packaged()
        client = FakeGitHub()
        pin = release.publish_verified(client, record, jar, checksums)
        self.assertEqual(client.tag["object"]["sha"], SOURCE)
        create = next(call for call in client.writes if call[1].endswith("/releases"))
        self.assertTrue(create[2]["payload"]["draft"])
        self.assertTrue(create[2]["payload"]["prerelease"])
        self.assertEqual(create[2]["payload"]["target_commitish"], SOURCE)
        self.assertEqual(set(client.assets), {self.filename, release.CHECKSUMS})
        self.assertEqual(client.writes[-1][0], "PATCH")
        self.assertFalse(client.release["draft"])
        self.assertEqual(pin["sha256"], record["sha256"])
        self.assertEqual(pin["url"], f"https://github.com/{release.REPOSITORY}/releases/download/{record['tag']}/{self.filename}")
        self.assertTrue(client.release["body"].endswith(
            "This download contains only the Hunters & Gates addon. Its third-party dependencies are separate downloads."))
        self.assertNotIn("native Wukong staff", client.release["body"])

    def test_release_description_identifies_bundled_runtime_and_unloaded_corresponding_sources(self):
        record, _, _ = self.packaged()
        runtime = {"version": "1.0.0-neoforge-staff-port.1",
                   "path": "META-INF/jarjar/wukong-native-staff-1.0.0-neoforge-staff-port.1.jar"}
        sources = {"path": "META-INF/sources/wukong-native-staff-1.0.0-neoforge-staff-port.1-sources.jar"}
        record["bundled_providers"] = {"wukong": {"runtime": runtime, "sources": sources}}
        body = release.release_body(record)
        self.assertIn("separately licensed native Wukong staff runtime", body)
        for identity in (runtime["version"], runtime["path"], sources["path"]):
            self.assertIn("`" + identity + "`", body)
        self.assertIn("complete corresponding-source archive", body)
        self.assertIn("is not loaded as a mod", body)
        self.assertIn("license, attribution and asset provenance", body)
        self.assertTrue(body.endswith("Other required mods remain separate downloads."))
        self.assertNotIn("contains only the Hunters & Gates addon", body)

    def test_source_tree_must_match_reviewed_main_before_any_write(self):
        record, jar, checksums = self.packaged()
        client = FakeGitHub()
        client.source_tree = "d" * 40
        with self.assertRaises(release.ReleaseError):
            release.publish_verified(client, record, jar, checksums)
        self.assertEqual(client.writes, [])

    def test_published_versions_and_differently_targeted_tags_are_never_changed(self):
        record, jar, checksums = self.packaged()
        for published in (True, False):
            client = FakeGitHub()
            if published:
                client.release = {"id": 42, "tag_name": record["tag"], "draft": False}
            else:
                client.tag = {"object": {"type": "commit", "sha": MAIN}}
            with self.subTest(published=published), self.assertRaises(release.ReleaseError):
                release.publish_verified(client, record, jar, checksums)
            self.assertEqual(client.writes, [])

    def test_asset_digest_failure_leaves_only_an_unpublished_draft(self):
        record, jar, checksums = self.packaged()
        client = FakeGitHub()
        client.corrupt_upload = True
        with self.assertRaises(release.ReleaseError):
            release.publish_verified(client, record, jar, checksums)
        self.assertTrue(client.release["draft"])
        self.assertFalse(any(call[0] == "PATCH" for call in client.calls))

    def test_matching_interrupted_draft_resumes_without_replacing_existing_asset(self):
        record, jar, checksums = self.packaged()
        client = FakeGitHub()
        client.tag = {"object": {"type": "commit", "sha": SOURCE}}
        client.release = {"id": 42, "tag_name": record["tag"], "draft": True, "prerelease": True,
                          "target_commitish": SOURCE, "body": release.release_body(record)}
        client.assets[self.filename] = {"name": self.filename, "state": "uploaded", "size": len(jar),
                                        "digest": "sha256:" + release.digest(jar)}
        release.publish_verified(client, record, jar, checksums)
        self.assertEqual([call[0] for call in client.writes], ["POST", "PATCH"])
        self.assertIn("?name=SHA256SUMS", client.writes[0][1])

    def test_draft_with_wrong_or_extra_assets_is_not_published_or_overwritten(self):
        record, jar, checksums = self.packaged()
        for name in (self.filename, "unexpected.jar"):
            client = FakeGitHub()
            client.tag = {"object": {"type": "commit", "sha": SOURCE}}
            client.release = {"id": 42, "tag_name": record["tag"], "draft": True, "prerelease": True,
                              "target_commitish": SOURCE, "body": release.release_body(record)}
            client.assets[name] = {"name": name, "state": "uploaded", "size": len(jar), "digest": "sha256:" + "0" * 64}
            with self.subTest(name=name), self.assertRaises(release.ReleaseError):
                release.publish_verified(client, record, jar, checksums)
            self.assertEqual(client.writes, [])


if __name__ == "__main__":
    unittest.main()
