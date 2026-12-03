"""No network: verify the exact-version resolver rejects changed identities and URLs."""
import io
import json
import sys
import unittest
import zipfile
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
import audit_shader_candidates as audit


class ShaderAuditTests(unittest.TestCase):
    def setUp(self):
        self.candidate=json.loads((audit.ROOT/"addon/shader-test-candidates.json").read_text())["artifacts"][0]
        c=self.candidate
        self.file={"primary":True,"filename":"iris-test.jar","size":123,
                   "url":"https://cdn.modrinth.com/data/"+c["project_id"]+"/versions/"+c["version_id"]+"/iris-test.jar",
                   "hashes":{"sha512":"a"*128,"sha1":"b"*40}}
        self.version={"id":c["version_id"],"project_id":c["project_id"],"version_number":c["version"],
                      "version_type":"release","game_versions":["1.21.1"],"loaders":["neoforge"],"files":[self.file]}

    def test_exact_version_and_digest_metadata(self):
        self.assertEqual(audit.select_file(self.candidate,self.version)["size"],123)
        for key,bad in (("id","wrong"),("project_id","wrong"),("version_number","latest"),
                        ("loaders",["fabric"]),("game_versions",["1.21.4"]),("version_type","beta")):
            with self.subTest(key=key),self.assertRaises(ValueError):
                audit.select_file(self.candidate,dict(self.version,**{key:bad}))
        for key,bad in (("url","https://example.org/iris.jar"),("filename","../iris.jar"),
                        ("size",True),("hashes",{})):
            with self.subTest(key=key),self.assertRaises(ValueError):
                audit.select_file(self.candidate,dict(self.version,files=[dict(self.file,**{key:bad})]))

    def test_archive_scope(self):
        buffer=io.BytesIO()
        with zipfile.ZipFile(buffer,"w") as z:
            z.writestr("META-INF/neoforge.mods.toml",'[[mods]]\nmodId="iris"\nversion="test"\n')
        self.assertEqual(audit.archive_metadata("iris",buffer.getvalue())["mod_id"],"iris")
        with self.assertRaises(ValueError):
            audit.archive_metadata("sodium",buffer.getvalue())
        with self.assertRaises(ValueError):
            audit.archive_metadata("photon",buffer.getvalue())
        buffer=io.BytesIO()
        with zipfile.ZipFile(buffer,"w") as z:z.writestr("shaders/test.fsh","void main(){}")
        self.assertEqual(audit.archive_metadata("photon",buffer.getvalue())["shader_program_count"],1)


if __name__=="__main__":unittest.main()
