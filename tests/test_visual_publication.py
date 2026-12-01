"""Read-only/fake-API regression tests; never create a real release."""
import hashlib
import json
from pathlib import Path
import sys
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
import publish_visual_release as release
from test_visual_delivery import visual_zip,pin


class FakeGitHub:
    def __init__(self,record):
        self.record=record
        self.tag=None
        self.draft=None
        self.assets={}
        self.writes=[]
        self.bad_digest=False
    def request(self,method,path,*,payload=None,data=None,upload=False,missing=False):
        from urllib.parse import parse_qs,urlsplit
        if method!="GET":self.writes.append((method,path))
        if "/releases/tags/" in path:return self.draft
        if path.endswith("/releases?per_page=100&page=1"):return []
        if "/git/ref/tags/" in path:return self.tag
        if method=="POST" and path.endswith("/git/refs"):
            self.tag={"object":{"type":"commit","sha":payload["sha"]}}
            return self.tag
        if method=="POST" and path.endswith("/releases"):
            self.draft=dict(payload,id=1)
            return self.draft
        if "/releases/1/assets?" in path:
            if method=="GET":return list(self.assets.values())
            name=parse_qs(urlsplit(path).query)["name"][0]
            asset={"name":name,"state":"uploaded","size":len(data),
                   "digest":"sha256:"+hashlib.sha256(data).hexdigest()}
            if self.bad_digest:asset["digest"]="sha256:"+"0"*64
            self.assets[name]=asset
            return asset
        if method=="PATCH" and path.endswith("/releases/1"):
            self.draft.update(payload)
            return self.draft
        raise AssertionError((method,path))


class VisualPublicationTests(unittest.TestCase):
    def setUp(self):
        self.record={"schema":1,"source_sha":"a"*40,"release_tag":"huntersgates-visuals-v1.0.0",
                     "minimum_studio":"0.5.2","resource_packs":[],"scope":"prepared pins; release publication and managed activation not performed"}
        self.assets={}
        for i,(name,namespaces) in enumerate(release.index_packs.PROFILES["full"].items()):
            raw=visual_zip(namespaces[0],str(i))
            self.assets[name]=raw
            self.record["resource_packs"].append(pin(name,raw))
        self.assets[release.RECEIPT]=json.dumps(self.record).encode()
        self.assets[release.index_packs.INDEX_NAME]=b"fixture index"
        self.assets[release.CHECKSUMS]="".join(f"{release.digest(raw)}  {name}\n"
                                              for name,raw in sorted(self.assets.items())).encode("ascii")
        self.client=FakeGitHub(self.record)
    def test_explicit_context_required(self):
        env={"GITHUB_ACTIONS":"true","GITHUB_EVENT_NAME":"workflow_dispatch",
             "GITHUB_REPOSITORY":release.REPOSITORY,"GITHUB_REF":"refs/heads/development/visual-delivery",
             "HG_VISUAL_PUBLISH_APPROVED":"true","GITHUB_SHA":"a"*40}
        release.require_context(env,"a"*40)
        for key in env:
            with self.subTest(key=key),self.assertRaises(release.ReleaseError):
                release.require_context(dict(env,**{key:"wrong"}),"a"*40)
    def test_publish_all_nine_and_never_overwrite(self):
        result=release.publish_verified(self.client,self.record,self.assets)
        self.assertEqual(len(result["resource_packs"]),9)
        self.assertFalse(result["managed_pack_modified"])
        self.assertFalse(self.client.draft["draft"])
        self.assertTrue(self.client.draft["prerelease"])
        self.assertEqual(set(self.client.assets),set(self.assets))
        writes=list(self.client.writes)
        with self.assertRaisesRegex(release.ReleaseError,"immutable"):
            release.publish_verified(self.client,self.record,self.assets)
        self.assertEqual(self.client.writes,writes)
    def test_wrong_tag_or_unverified_asset_does_not_publish(self):
        self.client.tag={"object":{"type":"commit","sha":"b"*40}}
        with self.assertRaisesRegex(release.ReleaseError,"different source"):
            release.publish_verified(self.client,self.record,self.assets)
        self.assertFalse(self.client.writes)
        self.client.tag=None
        self.client.bad_digest=True
        with self.assertRaisesRegex(release.ReleaseError,"digest/size"):
            release.publish_verified(self.client,self.record,self.assets)
        self.assertTrue(self.client.draft["draft"])
        self.assertFalse(any(method=="PATCH" for method,_ in self.client.writes))
    def test_bad_bundle_rejected_before_privileged_calls(self):
        bad=dict(self.assets)
        bad.pop(release.CHECKSUMS)
        with self.assertRaisesRegex(release.ReleaseError,"inventory"):
            release.publish_verified(self.client,self.record,bad)
        self.assertFalse(self.client.writes)


if __name__=="__main__":unittest.main()
