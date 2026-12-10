"""Synthetic reader/packaging controls using real isolated Git files.

No network, published-byte, Windows or Minecraft qualification is claimed here.
The original provider and bundled-component validators run on explicitly small
structural fixtures; their artwork trust anchors are patched only in these tests.
"""
from copy import deepcopy
import base64
import io
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import urllib.parse
import uuid
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT/"tools"))
from tests import test_city_provider_package as packages
from tests import test_power_release as core_fixture
from tests import test_wukong_provider as wukong_fixture
import native_city_definition as definition
import native_city_profile as native
import packlib as pack
import publish_city_provider_release as publication
import wukong_provider as wukong


def archive(files):
    stream = io.BytesIO()
    with zipfile.ZipFile(stream, "w", zipfile.ZIP_DEFLATED) as output:
        for name, data in files.items():
            output.writestr(name, data)
    return stream.getvalue()


def published_provider_descriptor():
    """Explicit synthetic bytes for the separately pinned Studio contract.

    The current candidate requires its frontage mixins and twelve classes.
    These historical published-byte reader controls must retain the original
    independently reviewed two-class package; they do not qualify a candidate.
    """
    inspector = definition.inspector
    raw = (ROOT/packages.package.RESOURCES[packages.package.DESCRIPTOR]).read_bytes()
    marker = b'[[mixins]]\nconfig="huntersgates-cityworld-market-frontage.mixins.json"'
    raw = raw.replace(b'\r\n', b'\n')
    if raw.count(marker) != 1:
        raise AssertionError("The candidate must retain its one mandatory frontage mixin declaration")
    raw = raw.replace(marker, b'', 1)
    inspector.validate_resources({name: raw if name == inspector.DESCRIPTOR else (ROOT/source).read_bytes()
                                  for name, source in inspector.RESOURCES.items()})
    return raw


class SourceFixture:
    def __init__(self, root):
        self.root = root
        self.root.mkdir()
        names = set(definition.SOURCE_FILES) | packages.package.SOURCE_INPUTS
        names |= set(json.loads((ROOT/"pack.lock.json").read_bytes())["overrides"])
        for name in names:
            pack.atomic(root/name, (ROOT/name).read_bytes())
        # Change only this synthetic Git source, never the real package.
        pack.atomic(root/packages.package.RESOURCES[packages.package.DESCRIPTOR], published_provider_descriptor())
        self.command("init", "-q")
        self.command("config", "core.autocrlf", "false")
        self.command("config", "user.name", "Definition fixture")
        self.command("config", "user.email", "fixture@example.invalid")
        self.commit()

    def command(self, *args):
        return subprocess.check_output(["git", "-C", str(self.root), *args], stderr=subprocess.PIPE)

    def commit(self):
        self.command("add", "--all")
        self.command("commit", "-qm", "Synthetic source control")
        self.sha = self.command("rev-parse", "HEAD").decode().strip()
        self.tree = self.command("rev-parse", "HEAD^{tree}").decode().strip()

    def source(self):
        return definition.GitSource(self.root, self.sha, self.tree)


class GitNetwork:
    """Serve actual isolated Git objects through the bounded read-only API shape."""
    def __init__(self, source):
        self.source, self.calls, self.mutate = source, [], None

    def fetch(self, url, limit):
        prefix = f"https://api.github.com/repos/{native.REPOSITORY}/git/"
        if not url.startswith(prefix):
            raise AssertionError("Non-Git download in immutable definition reader")
        self.calls.append(url)
        target = url.removeprefix(prefix)
        kind, identity = target.split("/", 1)
        recursive = identity.endswith("?recursive=1")
        identity = identity.removesuffix("?recursive=1")
        if kind == "trees":
            arguments = ["ls-tree", "-z", "-l", "-t"]
            if recursive:
                arguments.append("-r")
            rows = self.source.command(*arguments, identity)
            entries = []
            for row in rows.split(b"\0"):
                if not row:
                    continue
                meta, name = row.split(b"\t", 1)
                mode, kind, sha, size = meta.decode().split()
                entry = {"mode":mode, "type":kind, "sha":sha, "path":name.decode()}
                if size != "-":
                    entry["size"] = int(size)
                entries.append(entry)
            value = {"sha":self.source.command("rev-parse", identity+"^{tree}").decode().strip(),
                     "tree":entries, "truncated":False}
        elif kind == "blobs":
            data = self.source.command("cat-file", "blob", identity)
            value = {"sha":identity, "size":len(data), "encoding":"base64", "content":base64.encodebytes(data).decode()}
        else:
            raise AssertionError(target)
        if self.mutate:
            value = self.mutate(target, value)
        raw = definition.encoded(value)
        if len(raw) > limit:
            raise pack.PackError("Synthetic bounded API response is oversized")
        return raw


class PublishedNetwork:
    """An explicitly synthetic GET-only API/download adapter, never publication."""
    def __init__(self, record, provider_bytes, core_bytes):
        self.record, self.calls, self.fetches = record, [], []
        base = f"https://github.com/{native.REPOSITORY}/releases/download/"
        self.files = {
            base+publication.TAG+"/"+publication.RECEIPT:publication.encoded(record),
            base+publication.TAG+"/"+publication.CHECKSUMS:publication.checksum_bytes(record),
            base+publication.TAG+"/"+record["filename"]:provider_bytes,
            base+publication.CORE_TAG+"/"+publication.CHECKSUMS:publication.checksum_bytes(record["paired_core"]),
            base+publication.CORE_TAG+"/"+record["paired_core"]["filename"]:core_bytes,
        }
        self.responses = {}
        for identifier, row in ((10, record["paired_core"]), (42, record)):
            tag = row["tag"]
            self.responses["/git/ref/tags/"+tag] = {"object":{"type":"commit", "sha":record["source_sha"]}}
            release = {"id":identifier, "draft":False, "prerelease":True, "tag_name":tag,
                       "target_commitish":record["source_sha"]}
            if identifier == 42:
                release["body"] = publication.release_body(record)
            self.responses["/releases/tags/"+tag] = release
            self.responses[f"/releases/{identifier}/assets"] = [
                {"name":url.rsplit("/", 1)[1], "state":"uploaded", "size":len(data),
                 "digest":"sha256:"+pack.digest(data), "browser_download_url":url}
                for url,data in self.files.items() if url.startswith(base+tag+"/")]
        self.responses["/git/commits/"+record["source_sha"]] = {"tree":{"sha":record["source_tree"]}}

    def request(self, method, path, **kwargs):
        self.calls.append((method, path))
        if method != "GET" or kwargs:
            raise AssertionError("Synthetic acquisition attempted a publication")
        prefix = "/repos/"+native.REPOSITORY
        if not path.startswith(prefix+"/"):
            raise AssertionError("Foreign API request")
        return deepcopy(self.responses[path.removeprefix(prefix)])

    def fetch(self, url, limit):
        self.fetches.append((url, limit))
        return self.files[url]


class DefinitionFixture(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.base = Path(self.temporary.name).resolve()
        self.source = SourceFixture(self.base/"source")
        self.component = wukong_fixture.ProviderTests()
        self.component.setUp()
        anchors = patch.multiple(wukong, **self.component.pins)
        anchors.start(); self.addCleanup(anchors.stop)
        self.reset_pair()

    def reset_pair(self):
        package = packages.CityProviderPackageTests()
        package.setUp()
        inspector = definition.inspector
        # Build the explicitly historical fixture from the pinned inspector's
        # closed inventory. Current candidate packaging is tested separately.
        package.files = {name: raw for name, raw in package.files.items() if name in inspector.FILES}
        package.files[inspector.DESCRIPTOR] = published_provider_descriptor()
        package.expected["classes_sha256"] = {
            name: pack.digest(package.files[name]) for name in inspector.CLASSES}
        package.expected["source"].update(revision=self.source.sha, tree=self.source.tree)
        package.expected["source"]["inputs_sha256"] = {
            name:pack.digest((self.source.root/name).read_bytes()) for name in inspector.SOURCE_INPUTS}
        package.files[packages.package.PROVENANCE] = packages.package.canonical(package.expected)
        self.provider_bytes = package.archive()
        declaration = {"jars":[{"identifier":{"group":"com.p1nero.wukong", "artifact":"wukong-native-staff"},
            "version":{"range":"[1.0.0-neoforge-staff-port.1]", "artifactVersion":"1.0.0-neoforge-staff-port.1"},
            "path":wukong.NESTED_PATH, "isObfuscated":False}]}
        self.core_bytes = core_fixture.make_jar({
            wukong.NESTED_PATH:wukong_fixture.archive(self.component.files),
            wukong.SOURCES_PATH:wukong_fixture.archive(self.component.source_files()),
            "META-INF/jarjar/metadata.json":definition.encoded(declaration)},
            metadata=core_fixture.METADATA.replace(core_fixture.VERSION, native.CORE_VERSION))
        self.record = {"schema":1, "scope":publication.SCOPE, "repository":native.REPOSITORY,
            "source_sha":self.source.sha, "source_tree":self.source.tree, "version":publication.VERSION,
            "tag":publication.TAG, "filename":publication.provider.FILENAME,
            "sha256":pack.digest(self.provider_bytes), "size":len(self.provider_bytes), "provider_provenance":package.expected,
            "paired_core":{"version":native.CORE_VERSION, "tag":publication.CORE_TAG, "filename":publication.CORE_FILENAME,
                           "sha256":pack.digest(self.core_bytes), "size":len(self.core_bytes)},
            "qualification":{"status":"passed", "runtime_profile":publication.profiles.PACKAGED,
                "source":self.source.sha, "source_tree":self.source.tree, "run_id":str(uuid.UUID(int=1)),
                "source_manifest_sha256":"1"*64, "independent_verification_sha256":"2"*64,
                "host_sha256":"3"*64, "repeat_checksums_sha256":"4"*64}}
        self.network = PublishedNetwork(self.record, self.provider_bytes, self.core_bytes)
        self.published = definition.acquire_published_pair(self.network, self.network.fetch)

    def commit_definition(self):
        self.files = definition.assemble(self.published.pins, self.source.source())
        for name,data in self.files.items():
            pack.atomic(self.source.root/native.DEFINITION_PATH/name, data)
        # An unrelated large source blob must never be downloaded as a ZIP.
        pack.atomic(self.source.root/"unrelated/never-download.bin", b"x"*(definition.DEFINITION_FILE_LIMIT+1))
        self.source.commit()
        return self.source.sha


class NativeCityDefinitionTests(DefinitionFixture):
    def test_candidate_package_cannot_substitute_for_pinned_published_inventory(self):
        candidate = packages.CityProviderPackageTests()
        candidate.setUp()
        self.assertEqual(len(definition.inspector.CLASSES), 2)
        self.assertEqual(len(packages.package.CLASSES), 12)
        self.assertNotEqual(definition.inspector.SOURCE_INPUTS, packages.package.SOURCE_INPUTS)
        with self.assertRaisesRegex(ValueError, "Incomplete provider source/class provenance"):
            definition.inspector.inspect_provider(candidate.archive(), candidate.expected)
        verified = definition.inspector.inspect_provider(self.provider_bytes, self.record["provider_provenance"])
        self.assertEqual(verified["status"], "package_verified")
        self.assertFalse(verified["native_qualified"])
        self.assertFalse(verified["release_authorized"])
        # Historical acquisition cannot authorize candidate publication, and
        # the candidate's valid record cannot widen the pinned installer.
        with self.assertRaisesRegex(ValueError, "Incomplete provider source/class provenance"):
            publication.validate_record(self.record)
        self.assertEqual(publication.validate_record(self.record, historical_provider=True), self.record)
        candidate_record = deepcopy(self.record)
        candidate.expected["source"].update(revision=self.record["source_sha"], tree=self.record["source_tree"])
        candidate_record["provider_provenance"] = candidate.expected
        self.assertEqual(publication.validate_record(candidate_record), candidate_record)
        with self.assertRaisesRegex(ValueError, "Incomplete provider source/class provenance"):
            publication.validate_record(candidate_record, historical_provider=True)

    def test_mirrors_bind_the_reviewed_studio_source_and_every_byte(self):
        receipt = definition.verify_mirrors(ROOT)
        self.assertEqual(receipt["upstream"]["revision"], definition.STUDIO["revision"])
        mirror = self.base/"mirror"
        for name in (*definition.MIRRORS, "tools/studio-delivery-source.json"):
            pack.atomic(mirror/name, (ROOT/name).read_bytes())
        (mirror/"tools/packlib.py").write_bytes(b"changed")
        with self.assertRaisesRegex(pack.PackError, "code or its source"):
            definition.verify_mirrors(mirror)

    def test_acquisition_hashes_actual_five_assets_and_only_uses_read_api(self):
        self.assertEqual(len(self.published.downloads), 5)
        self.assertEqual(set(method for method,path in self.network.calls), {"GET"})
        self.assertEqual(self.published.pins["city_provider"]["sourceTree"], self.source.tree)
        self.assertEqual(self.published.pins["first_party"][0]["sourceCommit"], self.source.sha)

    def test_actual_bytes_checksums_and_independent_api_must_all_match(self):
        for defect in ("jar", "checksums", "receipt", "direct_tag", "asset_digest", "draft"):
            network = PublishedNetwork(self.record, self.provider_bytes, self.core_bytes)
            if defect in {"jar", "checksums", "receipt"}:
                name = {"jar":self.record["filename"], "checksums":publication.CHECKSUMS, "receipt":publication.RECEIPT}[defect]
                url = f"https://github.com/{native.REPOSITORY}/releases/download/{publication.TAG}/{name}"
                network.files[url] += b"changed"
            elif defect == "direct_tag":
                network.responses["/git/ref/tags/"+publication.CORE_TAG]["object"]["sha"] = "f"*40
            elif defect == "asset_digest":
                network.responses["/releases/42/assets"][0]["digest"] = "sha256:"+"f"*64
            else:
                network.responses["/releases/tags/"+publication.TAG]["draft"] = True
            with self.subTest(defect=defect), self.assertRaises((pack.PackError, ValueError)):
                definition.acquire_published_pair(network, network.fetch)

    def test_source_complete_runtime_union_matches_qualified_baseline(self):
        files = definition.assemble(self.published.pins, self.source.source())
        lock, manifest = json.loads(files["pack.lock.json"]), json.loads(files["manifest.json"])
        self.assertEqual(lock["schema"], 4)
        self.assertEqual(len(lock["mods"]), 12)
        self.assertEqual({pin["projectID"] for pin in lock["external_runtime"]}, {658286, 388908})
        self.assertEqual(len(pack.all_mods(lock)), 19)
        self.assertNotIn(269024, {pin.get("projectID") for pin in pack.all_mods(lock)})
        self.assertEqual(lock["native_runtime"], native.REVIEWED_NATIVE_RUNTIME)
        tellus = next(pin for pin in lock["native_runtime"] if pin["modId"] == "tellus")
        self.assertNotIn("projectID", tellus)
        self.assertEqual({pin["projectID"] for pin in manifest["files"]}, {pin["projectID"] for pin in lock["mods"]})
        original = json.loads((self.source.root/"pack.lock.json").read_bytes())
        addon = json.loads((self.source.root/"addon/dependencies.lock.json").read_bytes())
        source_pins = [*original["mods"], *original.get("external_runtime", []), *addon["mods"]]
        optional = {pack.dependency_identity(pin): pin for pin in source_pins
                    if pin.get("runtimeGroup") in {"food", "currency"}}
        self.assertEqual(sum(pin["runtimeGroup"] == "food" for pin in optional.values()), 9)
        self.assertEqual(sum(pin["runtimeGroup"] == "currency" for pin in optional.values()), 1)
        expected = {pack.dependency_identity(pin): pin for pin in source_pins
                    if pack.dependency_identity(pin) != ("curseforge", 269024)
                    and pin.get("runtimeGroup") not in {"food", "currency"}}
        self.assertEqual({pack.dependency_identity(pin): pin for pin in lock["mods"] + lock["external_runtime"]}, expected)
        install_paths = {"mods/" + pin["filename"] for pin in pack.all_mods(lock)}
        self.assertTrue(install_paths.isdisjoint("mods/" + pin["filename"] for pin in optional.values()))
        self.assertEqual(lock["overrides"], original["overrides"])
        for name in original["overrides"]:
            self.assertEqual(files[name], (self.source.root/name).read_bytes())
        self.assertFalse(any(pin.get("runtimeGroup") in {"food", "currency"} for pin in pack.all_mods(lock)))

    def test_excluded_optional_source_pins_still_require_the_reviewed_identity(self):
        addon = self.source.root/"addon/dependencies.lock.json"
        original = json.loads(addon.read_bytes())
        for group in ("food", "currency"):
            value = deepcopy(original)
            next(pin for pin in value["mods"] if pin.get("runtimeGroup") == group)["sha256"] = "f" * 64
            pack.write_json(addon, value); self.source.commit(); self.reset_pair()
            with self.subTest(group=group), self.assertRaisesRegex(pack.PackError, "Unreviewed external runtime"):
                definition.assemble(self.published.pins, self.source.source())

    def test_source_tree_and_provider_source_inputs_cannot_be_self_replaced(self):
        with self.assertRaisesRegex(pack.PackError, "source tree"):
            definition.GitSource(self.source.root, self.source.sha, "f"*40)
        pair = deepcopy(self.published.pins)
        pair["city_provider"]["provenance"]["source"]["inputs_sha256"]["addon/build.gradle"] = "f"*64
        with self.assertRaisesRegex(pack.PackError, "actual original source"):
            definition.assemble(pair, self.source.source())

    def test_conflicting_ordinary_pin_and_changed_native_source_lock_fail_closed(self):
        addon = self.source.root/"addon/dependencies.lock.json"
        value = json.loads(addon.read_bytes()); value["mods"][0]["sha256"] = "f"*64
        pack.write_json(addon, value); self.source.commit(); self.reset_pair()
        with self.assertRaisesRegex(pack.PackError, "conflict"):
            definition.assemble(self.published.pins, self.source.source())
        pair = deepcopy(self.published.pins)
        pair["city_provider"]["provenance"]["native_dependencies"][0]["sha256"] = "e"*64
        with self.assertRaises(pack.PackError):
            definition.assemble(pair, self.source.source())

    def test_staging_is_outside_source_create_new_and_never_an_active_definition(self):
        # The staged source is a real separate Git commit; helper mirrors stay in ROOT.
        with patch.object(definition, "GitSource", return_value=self.source.source()):
            target = self.base/"staged"
            receipt = definition.stage(ROOT, target, self.published)
            self.assertEqual(receipt["status"], "staged_only")
            self.assertEqual(receipt["windows_published_byte_qualification"], "unexecuted")
            self.assertFalse((target/native.DEFINITION_PATH/".mts-definition.json").exists())
            self.assertEqual((target/native.DEFINITION_PATH/"pack.lock.json").read_bytes(),
                             definition.assemble(self.published.pins, self.source.source())["pack.lock.json"])
            with self.assertRaises(pack.PackError):
                definition.stage(ROOT, target, self.published)
            with self.assertRaises(pack.PackError):
                definition.stage(ROOT, ROOT/"profiles/native-city-parking", self.published)

    def test_exact_commit_selective_reader_uses_only_metadata_and_declared_overrides(self):
        commit = self.commit_definition(); network = GitNetwork(self.source)
        target = definition.definition(self.base/"native-cache", commit, network.fetch)
        _, lock = pack.validate(target, profile=native.PROFILE)
        pack.verify_definition_identity(target, lock, commit)
        for name,data in self.files.items():
            self.assertEqual((target/name).read_bytes(), data)
        oversized_blob = self.source.command("rev-parse", commit+":unrelated/never-download.bin").decode().strip()
        self.assertFalse(any(oversized_blob in url for url in network.calls))
        calls = len(network.calls)
        self.assertEqual(target, definition.definition(self.base/"native-cache", commit, network.fetch))
        self.assertEqual(len(network.calls), calls)

    def test_truncated_aliased_linked_or_substituted_git_responses_cannot_install(self):
        commit = self.commit_definition()
        for defect in ("truncated", "case_alias", "symlink", "hash", "size"):
            network = GitNetwork(self.source)
            def mutate(target, value):
                value = deepcopy(value)
                if target.startswith("trees/"):
                    if defect == "truncated": value["truncated"] = True
                    if defect == "case_alias" and value["tree"]:
                        item = deepcopy(value["tree"][0]); item["path"] = item["path"].upper(); value["tree"].append(item)
                    if defect == "symlink":
                        for item in value["tree"]:
                            if item["path"] == "pack.lock.json": item["mode"] = "120000"
                elif target.startswith("blobs/"):
                    if defect == "hash": value["content"] = base64.b64encode(b"substitution").decode()
                    if defect == "size": value["size"] = True
                return value
            network.mutate = mutate
            root = self.base/defect
            with self.subTest(defect=defect), self.assertRaises(pack.PackError):
                definition.definition(root, commit, network.fetch)
            self.assertFalse((root/"sources"/native.PROFILE/commit).exists())
            self.assertFalse((root/"native-instance.json").exists())

    def test_cache_corruption_and_an_incomplete_definition_never_refetch_or_adopt(self):
        commit = self.commit_definition(); network = GitNetwork(self.source); root = self.base/"cache"
        target = definition.definition(root, commit, network.fetch)
        (target/"manifest.json").write_bytes(b"{}")
        with self.assertRaises(pack.PackError): definition.definition(root, commit, network.fetch)
        other = self.base/"incomplete"; (other/"sources"/native.PROFILE/commit).mkdir(parents=True)
        with self.assertRaisesRegex(pack.PackError, "incomplete cached"):
            definition.definition(other, commit, network.fetch)

    def test_no_committed_profile_is_unexecuted_partial_definition_is_failure(self):
        result = definition.availability(self.source.root, self.source.sha)
        self.assertEqual(result["status"], "unexecuted")
        pack.atomic(self.source.root/native.DEFINITION_PATH/"manifest.json", b"{}")
        self.source.commit()
        with self.assertRaisesRegex(pack.PackError, "partial"):
            definition.availability(self.source.root, self.source.sha)

    def test_real_git_dirty_or_different_checkout_cannot_qualify(self):
        definition.source_state(self.source.root, self.source.sha)
        with self.assertRaises(pack.PackError): definition.source_state(self.source.root, "f"*40)
        pack.atomic(self.source.root/"uncommitted.txt", b"not frozen")
        with self.assertRaisesRegex(pack.PackError, "clean source"):
            definition.source_state(self.source.root, self.source.sha)


if __name__ == "__main__":
    unittest.main()
