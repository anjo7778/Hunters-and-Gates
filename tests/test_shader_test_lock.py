"""Shader test-only preparation must never use drifting release identities."""
import copy
import hashlib
import io
import json
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
import prepare_shader_test as shader


class ShaderTestLockTests(unittest.TestCase):
    def setUp(self):
        self.lock=json.loads((shader.ROOT/"addon/shader-test.lock.json").read_text())
        self.items=shader.validate_lock(self.lock)

    def test_scoped_exact_artifacts_and_modes(self):
        self.assertEqual(set(self.items),shader.ROLES)
        self.assertEqual(shader.MODE_ROLES["iris-off"],{"iris","sodium"})
        self.assertEqual(shader.MODE_ROLES["complementary"],{"iris","sodium","complementary"})
        self.assertEqual(shader.MODE_ROLES["photon"],{"iris","sodium","photon"})
        self.assertEqual(self.items["iris"]["minecraft_range"],"[1.21,1.21.1)")
        for field,value in (("filename","../iris.jar"),("url","https://example.org/iris.jar"),
                            ("size",True),("sha256","a"*63),("version_id","latest")):
            altered=copy.deepcopy(self.lock)
            altered["artifacts"][0][field]=value
            with self.subTest(field=field),self.assertRaises(ValueError):
                shader.validate_lock(altered)

    def test_changed_bytes_are_rejected_before_archive_read(self):
        with self.assertRaisesRegex(ValueError,"bytes differ"):
            shader.verify_bytes(self.items["iris"],b"wrong file")

    def test_metadata_is_not_rewritten(self):
        raw=io.BytesIO()
        with zipfile.ZipFile(raw,"w") as z:
            z.writestr("META-INF/neoforge.mods.toml",'''
[[mods]]
modId="iris"
version="test"
[[dependencies.iris]]
modId="minecraft"
type="required"
versionRange="[1.21,1.21.1)"
''')
        data=raw.getvalue()
        item=dict(self.items["iris"],size=len(data),declared_version="test")
        for key in ("sha1","sha256","sha512"):item[key]=hashlib.new(key,data).hexdigest()
        self.assertEqual(shader.verify_bytes(item,data)["dependencies"][0]["versionRange"],"[1.21,1.21.1)")
        with self.assertRaisesRegex(ValueError,"metadata changed"):
            shader.verify_bytes(dict(item,minecraft_range="[1.21,1.21.2)"),data)

    def test_prepare_never_writes_managed_pack(self):
        with tempfile.TemporaryDirectory() as folder:
            root=Path(folder)
            (root/"addon").mkdir()
            (root/"addon/shader-test.lock.json").write_text(json.dumps(self.lock))
            sentinel=root/"pack.lock.json"
            sentinel.write_bytes(b"unchanged")
            def wrong(*args):return b"wrong bytes"
            with self.assertRaises(ValueError):shader.prepare(root,"iris-off",wrong)
            self.assertEqual(sentinel.read_bytes(),b"unchanged")
            self.assertFalse((root/"mods").exists())
            self.assertFalse(any((root/"addon/.shader-test-libs").iterdir()))


if __name__=="__main__":unittest.main()
