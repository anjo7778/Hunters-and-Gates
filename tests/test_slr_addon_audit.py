"""Offline controls for the read-only SLR addon archive audit."""
import io
from pathlib import Path
import sys
import tempfile
import unittest
import warnings
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import audit_slr_addons as audit

META = """
modLoader="javafml"
loaderVersion="[4,)"
license="All Rights Reserved"
[[mods]]
modId="testauras"
version="1.0.0"
[[dependencies.testauras]]
modId="minecraft"
type="required"
versionRange="[1.21.1]"
[[mixins]]
config="test.mixins.json"
"""


def jar(meta=META, mixin=True, duplicate=False):
    out = io.BytesIO()
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as archive:
        archive.writestr(audit.METADATA, meta)
        if duplicate:
            with warnings.catch_warnings():
                warnings.simplefilter("ignore", UserWarning)
                archive.writestr(audit.METADATA, meta)
        if mixin:
            archive.writestr("test.mixins.json", '{"package":"example","client":["HudMixin"]}')
    return out.getvalue()


class AuditTests(unittest.TestCase):
    def test_exact_official_paths(self):
        self.assertEqual(audit.official_url("auras"),
            "https://edge.forgecdn.net/files/8794/713/SLR%20Aura%20-%201.0.0.jar")
        self.assertIn("/files/10027/175/SLR-HunterLife-1.3.0.jar", audit.official_url("hunterlife"))
        for role in audit.CANDIDATES:
            audit.check_url(role, audit.official_url(role))
            audit.check_url(role, audit.official_url(role).replace("edge.", "media."))
            audit.check_url(role, audit.official_url(role).replace("edge.", "mediafilez."))

    def test_wrong_url_rejected(self):
        url = audit.official_url("auras")
        for wrong in (url.replace("https:", "http:"), url.replace("edge.forgecdn.net", "example.com"),
                      url.replace("/713/", "/714/"), url + "?x=1", url.replace("edge.", "user@edge.")):
            with self.subTest(wrong=wrong), self.assertRaises(ValueError):
                audit.check_url("auras", wrong)

    def test_metadata_inventory_not_approval(self):
        obs = audit.inspect("auras", jar(), "synthetic")
        self.assertEqual(obs["modIds"], {"testauras": "1.0.0"})
        self.assertEqual(obs["dependencies"]["testauras"][0]["modId"], "minecraft")
        self.assertEqual(obs["mixins"][0]["client"], ["HudMixin"])
        self.assertEqual(len(obs["sha256"]), 64)
        self.assertFalse(audit.report([obs])["approvedForRuntime"])
        self.assertFalse(audit.report([obs])["nativeGameplayPassed"])

    def test_bad_archive_or_metadata(self):
        for data in (b"not a jar", jar(META.replace("javafml", "fabric")), jar(mixin=False),
                     jar(duplicate=True), jar(META + "\n#" + "a" * audit.MAX_METADATA)):
            with self.subTest(size=len(data)), self.assertRaises((ValueError, zipfile.BadZipFile)):
                audit.inspect("auras", data, "synthetic")

    def test_duplicate_and_reserved_identity(self):
        obs = audit.inspect("auras", jar(), "synthetic")
        with self.assertRaises(ValueError):
            audit.report([obs, dict(obs, role="hunterlife")])
        with self.assertRaises(ValueError):
            audit.report([dict(obs, modIds={"huntersgates": "1"})])

    def test_local_file_name(self):
        with tempfile.TemporaryDirectory() as directory:
            p = Path(directory) / "wrong.jar"
            p.write_bytes(jar())
            with self.assertRaises(ValueError):
                audit.inspect_local("auras", p)
            correct = p.with_name(audit.CANDIDATES["auras"][2])
            p.rename(correct)
            self.assertEqual(audit.inspect_local("auras", correct)["observationSource"], "local-unverified")


if __name__ == "__main__":
    unittest.main()
