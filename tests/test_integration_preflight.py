import copy
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from integration_preflight import RES, RESOURCE_ROOTS, rehearse, source_errors


def fixture():
    pin = {"projectID": 1, "filename": "mod.jar", "url": "https://example.invalid/mod.jar",
           "fileID": 2, "sha256": "a" * 64, "size": 10, "side": "both"}
    return {
        "pack.lock.json": json.dumps({"minecraft": "1.21.1", "neoforge": "21.1.259", "mods": [pin]}),
        "manifest.json": json.dumps({"minecraft": {"version": "1.21.1",
            "modLoaders": [{"id": "neoforge-21.1.259", "primary": True}]}}),
        "addon/gradle.properties": "minecraft_version=1.21.1\nneo_version=21.1.259\n",
        "addon/dependencies.lock.json": json.dumps({"minecraft": "1.21.1", "mods": [pin]}),
        RES + "META-INF/neoforge.mods.toml": '[[mixins]]\nconfig="hg.mixins.json"\n',
        RES + "hg.mixins.json": json.dumps({"package": "hg", "mixins": ["One"]}),
        RESOURCE_ROOTS[1] + "META-INF/neoforge.mods.toml": '[[mixins]]\nconfig="game.mixins.json"\n',
        RESOURCE_ROOTS[1] + "game.mixins.json": json.dumps({"package": "hg.game", "mixins": ["One"]}),
        RESOURCE_ROOTS[2] + "META-INF/neoforge.mods.toml": '[[mixins]]\nconfig="client.mixins.json"\n',
        RESOURCE_ROOTS[2] + "client.mixins.json": json.dumps({"package": "hg.client", "client": ["One"]}),
        "shared.txt": "base\n",
    }


class ContractTests(unittest.TestCase):
    def test_current_checkout(self):
        self.assertEqual(source_errors(lambda p: (ROOT / p).read_text(encoding="utf-8")), [])

    def test_lock_disagreement_and_duplicate(self):
        f = fixture()
        addon = json.loads(f["addon/dependencies.lock.json"])
        addon["mods"][0]["sha256"] = "b" * 64
        addon["mods"].append(copy.deepcopy(addon["mods"][0]))
        f["addon/dependencies.lock.json"] = json.dumps(addon)
        errors = source_errors(f.__getitem__)
        self.assertIn("project 1: lock disagreement in sha256", errors)
        self.assertIn("addon: duplicate project 1", errors)

    def test_launcher_and_gradle_runtime_version_disagreements(self):
        f = fixture()
        self.assertEqual(source_errors(f.__getitem__), [])
        manifest = json.loads(f["manifest.json"])
        manifest["minecraft"]["version"] = "1.21.2"
        manifest["minecraft"]["modLoaders"][0]["id"] = "neoforge-21.1.258"
        f["manifest.json"] = json.dumps(manifest)
        f["addon/gradle.properties"] = "minecraft_version=1.21.2\nneo_version=21.1.258\n"
        errors = source_errors(f.__getitem__)
        self.assertIn("Minecraft version disagreement between manifest and pack", errors)
        self.assertIn("NeoForge loader disagreement between manifest and pack", errors)
        self.assertIn("Gradle minecraft_version missing, ambiguous or disagrees with pack", errors)
        self.assertIn("Gradle neo_version missing, ambiguous or disagrees with pack", errors)

    def test_missing_or_duplicate_runtime_property_blocks(self):
        for properties in ("minecraft_version=1.21.1\n",
                           "minecraft_version=1.21.1\nneo_version=21.1.259\nneo_version=21.1.259\n",
                           "minecraft_version=1.21.1\nneo_version=21.1.259\nneo_version:21.1.258\n",
                           "minecraft_version=1.21.1\nneo_version=21.1.259\nneo_version 21.1.258\n"):
            with self.subTest(properties=properties):
                f = fixture()
                f["addon/gradle.properties"] = properties
                self.assertIn("Gradle neo_version missing, ambiguous or disagrees with pack",
                              source_errors(f.__getitem__))

    def test_duplicate_mixin_and_dependency(self):
        f = fixture()
        m = RES + "META-INF/neoforge.mods.toml"
        f[m] *= 2
        f[m] += '[[mixins]]\nconfig="other.json"\n'
        f[m] += '[[dependencies.hg]]\nmodId="native"\n' * 2
        f[RES + "other.json"] = f[RES + "hg.mixins.json"]
        errors = source_errors(f.__getitem__)
        self.assertIn("duplicate mixin config: hg.mixins.json", errors)
        self.assertIn("duplicate mixin class: hg.One", errors)
        self.assertIn("duplicate NeoForge dependency: hg/native", errors)

    def test_duplicate_json_keys_including_nested_and_escaped_aliases(self):
        for path, content, key in (
            (RES + "hg.mixins.json", '{"package":"hg","mixins":["One"],"injectors":{"defaultRequire":1,"defaultRequire":0}}', "defaultRequire"),
            (RESOURCE_ROOTS[1] + "game.mixins.json", '{"package":"hg.game","mixins":[],"mixins":["One"]}', "mixins"),
            (RESOURCE_ROOTS[2] + "client.mixins.json", r'{"package":"hg.client","client":[],"clie\u006et":["One"]}', "client"),
        ):
            with self.subTest(path=path):
                f = fixture()
                f[path] = content
                self.assertIn(f"invalid or missing integration input: duplicate JSON key: {path}: {key}", source_errors(f.__getitem__))
        for path, key in (("pack.lock.json", "minecraft"), ("addon/dependencies.lock.json", "mods"), ("manifest.json", "minecraft")):
            with self.subTest(path=path):
                f = fixture()
                f[path] = '{"' + key + '":null,' + f[path][1:]
                self.assertIn(f"invalid or missing integration input: duplicate JSON key: {path}: {key}", source_errors(f.__getitem__))

    def test_duplicate_dev_mixin_config_and_class(self):
        f = fixture()
        game, client = RESOURCE_ROOTS[1:]
        f[game + "META-INF/neoforge.mods.toml"] *= 2
        f[client + "META-INF/neoforge.mods.toml"] += '[[mixins]]\nconfig="extra.mixins.json"\n'
        f[client + "extra.mixins.json"] = f[client + "client.mixins.json"]
        errors = source_errors(f.__getitem__)
        self.assertIn("duplicate mixin config: game.mixins.json", errors)
        self.assertIn("duplicate mixin class: hg.client.One", errors)

    def test_cross_profile_collision_and_missing_dev_metadata(self):
        f = fixture()
        client = RESOURCE_ROOTS[2]
        f[client + "client.mixins.json"] = f[RES + "hg.mixins.json"]
        self.assertIn("duplicate mixin class: hg.One", source_errors(f.__getitem__))
        del f[client + "META-INF/neoforge.mods.toml"]
        self.assertTrue(source_errors(f.__getitem__))

    def test_missing_input_fails_closed(self):
        f = fixture()
        del f[RES + "hg.mixins.json"]
        self.assertTrue(source_errors(f.__getitem__))


class RehearsalTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.git("init", "-q")
        self.git("config", "user.name", "Fixture")
        self.git("config", "user.email", "fixture@example.invalid")
        self.git("config", "commit.gpgsign", "false")
        for path, content in fixture().items():
            self.write(path, content)
        self.base = self.commit()

    def git(self, *args):
        return subprocess.check_output(["git", "-C", str(self.root), *args], text=True).strip()

    def write(self, path, content):
        p = self.root / path
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(content, encoding="utf-8")

    def commit(self):
        self.git("add", ".")
        self.git("commit", "-qm", "fixture")
        return self.git("rev-parse", "HEAD")

    def branch(self, path, content):
        self.git("checkout", "-q", "--detach", self.base)
        self.write(path, content)
        return self.commit()

    def test_ordered_clean_merge_does_not_touch_refs_or_dirty_checkout(self):
        a = self.branch("a", "a")
        b = self.branch("b", "b")
        self.write("shared.txt", "dirty\n")
        refs = self.git("show-ref")
        head = self.git("rev-parse", "HEAD")
        status = self.git("status", "--porcelain")
        r = rehearse(self.root, self.base, [a, b])
        self.assertEqual(r["status"], "clean")
        self.assertEqual(r["scope"], "source-preflight-only")
        self.assertEqual(self.git("show", r["candidate_tree"] + ":a"), "a")
        self.assertEqual(self.git("show", r["candidate_tree"] + ":b"), "b")
        self.assertEqual(self.git("show-ref"), refs)
        self.assertEqual(self.git("rev-parse", "HEAD"), head)
        self.assertEqual(self.git("status", "--porcelain"), status)
        self.assertEqual((self.root / "shared.txt").read_text(), "dirty\n")
        self.assertEqual(rehearse(self.root, self.base, [a, b])["candidate_tree"], r["candidate_tree"])

    def test_conflict_blocks_following_sources(self):
        a = self.branch("shared.txt", "left\n")
        b = self.branch("shared.txt", "right\n")
        c = self.branch("c", "c")
        r = rehearse(self.root, self.base, [a, b, c])
        self.assertEqual(r["status"], "blocked")
        self.assertEqual(len(r["steps"]), 2)
        self.assertEqual(r["steps"][-1]["status"], "conflict")
        self.assertNotIn("candidate_tree", r)

    def test_clean_git_merge_can_still_break_contract(self):
        path = "addon/dependencies.lock.json"
        f = fixture()
        addon = json.loads(f[path])
        addon["mods"][0]["size"] = 11
        a = self.branch(path, json.dumps(addon))
        r = rehearse(self.root, self.base, [a])
        self.assertEqual(r["status"], "blocked")
        self.assertEqual(r["steps"][0]["status"], "contract_failure")

    def test_rejects_floating_reference(self):
        with self.assertRaises(ValueError):
            rehearse(self.root, self.base, ["HEAD"])


if __name__ == "__main__":
    unittest.main()
