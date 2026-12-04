"""Exercise the actual staff closure matcher with both native path formats.

The inventory preserves the accepted Linux closure, including the exact excluded
source hashes. These are path-policy controls, not a Windows native runtime claim.
"""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import wukong_provider as provider
import test_wukong_provider as provider_fixture


INVENTORY = ROOT / "tests/fixtures/wukong_staff_source_inventory.json"
INVENTORY_SHA256 = "8b410bbcf145d50412dc7bf0a30c67d9daa421f9911d0983d7ba209b8b50a289"
PREFIX = "com/p1nero/wukong/"
NODE_CHECK = r"""
import {readFileSync} from 'node:fs';
import {posix, win32} from 'node:path';
import {pathToFileURL} from 'node:url';
const {canonicalStaffSourcePath, isExcludedStaffSource} =
    await import(pathToFileURL(process.argv[1]).href);
const input = JSON.parse(readFileSync(0, 'utf8'));
const result = {};
for (const [label, paths, root] of [
    ['posix', posix, '/source/java'], ['windows', win32, 'D:\\source\\java']]) {
    const nativeName = name => paths.relative(root, paths.join(root, name));
    const rows = input.names.map(name => {
        const native = nativeName(name);
        return {native, path: canonicalStaffSourcePath(native),
                excluded: isExcludedStaffSource(native)};
    });
    result[label] = {
        retained: rows.filter(row => !row.excluded).map(row => row.path).sort(),
        excluded: rows.filter(row => row.excluded).map(row => row.path).sort(),
        changed: input.changed.map(name => canonicalStaffSourcePath(nativeName(name))),
        probes: input.probes.map(name => ({path: canonicalStaffSourcePath(nativeName(name)),
                                         excluded: isExcludedStaffSource(nativeName(name))})),
        nativeUsesBackslashes: rows.some(row => row.native.includes('\\')),
    };
}
process.stdout.write(JSON.stringify(result));
"""


class StaffMigrationPathTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        raw = INVENTORY.read_bytes()
        if hashlib.sha256(raw).hexdigest() != INVENTORY_SHA256:
            raise AssertionError("The reviewed staff source inventory changed")
        cls.inventory = json.loads(raw)
        cls.retained = cls.inventory["retained"]
        cls.excluded = sorted(row["path"] for row in cls.inventory["excluded"])
        cls.probes = [
            "epicfight/skill/custom/avatar/HeavyAttack.java",
            "entity_helpers/Foreign.java",
            "epicfight/skill/custom/fashu_extra/Foreign.java",
            "mixin/animation_types_mixin_extra/Foreign.java",
        ]
        node = os.environ.get("CODEX_PRIMARY_RUNTIME_NODE") or shutil.which("node")
        if not node:
            raise RuntimeError("Node.js is required to exercise the actual staff source matcher")
        result = subprocess.run(
            [node, "--input-type=module", "-e", NODE_CHECK,
             str(ROOT / "tools/migrate_wukong_staff_runtime.mjs")],
            input=json.dumps({"names": sorted(cls.retained + cls.excluded),
                              "changed": cls.inventory["changed"], "probes": cls.probes}),
            text=True, capture_output=True, check=True, timeout=30,
        )
        cls.actual = json.loads(result.stdout)

    def test_actual_matcher_keeps_the_same_pinned_closure_on_posix_and_windows(self):
        self.assertEqual(self.inventory["upstream"], provider.SOURCE_SHA)
        self.assertEqual((len(self.retained), len(self.excluded)), (61, 36))
        self.assertEqual({PREFIX + name for name in self.retained}, provider.SOURCE_FILES)
        self.assertFalse(set(self.retained) & set(self.excluded))
        self.assertFalse(self.actual["posix"]["nativeUsesBackslashes"])
        self.assertTrue(self.actual["windows"]["nativeUsesBackslashes"])
        for host in ("posix", "windows"):
            with self.subTest(host=host):
                self.assertEqual(self.actual[host]["retained"], self.retained)
                self.assertEqual(self.actual[host]["excluded"], self.excluded)

    def test_changed_receipt_paths_are_canonical_and_preserve_original_order(self):
        for host in ("posix", "windows"):
            with self.subTest(host=host):
                self.assertEqual(self.actual[host]["changed"], self.inventory["changed"])
                self.assertTrue(all("\\" not in name for name in self.actual[host]["changed"]))

    def test_nearby_names_do_not_broaden_the_closed_exclusions(self):
        expected = [{"path": name, "excluded": False} for name in self.probes]
        for host in ("posix", "windows"):
            with self.subTest(host=host):
                self.assertEqual(self.actual[host]["probes"], expected)

    def test_unknown_retained_source_still_fails_the_provider_inventory(self):
        # Use the existing small archive fixture without weakening the actual
        # production source/class inventories or changing their trust anchors.
        fixture = provider_fixture.ProviderTests()
        fixture.setUp()
        self.assertEqual(fixture.inspect_sources()["java_sources"], 61)
        for name in self.probes[1:]:
            package = (PREFIX + name).rpartition("/")[0].replace("/", ".")
            unknown = ("package " + package + "; public class Foreign {}\n").encode()
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "missing or unreviewed files"):
                fixture.inspect_sources(fixture.source_files() | {PREFIX + name: unknown})

    def test_corresponding_source_rebuild_pin_matches_the_reviewed_migration(self):
        path = ROOT / "tools/migrate_wukong_staff_runtime.mjs"
        self.assertEqual(hashlib.sha256(path.read_bytes()).hexdigest(),
                         provider.REBUILD_FILES["rebuild/tools/migrate_wukong_staff_runtime.mjs"])


if __name__ == "__main__":
    unittest.main()
