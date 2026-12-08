"""Synthetic release/integrity controls; never contact GitHub or qualify Minecraft."""
from copy import deepcopy
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import urllib.parse
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import publish_city_provider_release as release
import verify_native_parking_transport as parking
from tests import test_city_provider_package as packages

SOURCE, TREE, MAIN = "a" * 40, "b" * 40, "c" * 40
ENV = {"GITHUB_ACTIONS":"true", "GITHUB_EVENT_NAME":"push", "GITHUB_REPOSITORY":release.REPOSITORY,
       "GITHUB_SHA":SOURCE, "GITHUB_REF":"refs/heads/release/" + release.TAG}


def bundle():
    fixture = packages.CityProviderPackageTests()
    fixture.setUp()
    data = fixture.archive()
    record = {"schema":1, "scope":release.SCOPE, "repository":release.REPOSITORY, "source_sha":SOURCE,
              "source_tree":TREE, "version":release.VERSION, "tag":release.TAG, "filename":release.provider.FILENAME,
              "size":len(data), "sha256":release.digest(data), "provider_provenance":fixture.expected,
              "paired_core":{"version":release.CORE_VERSION, "tag":release.CORE_TAG, "filename":release.CORE_FILENAME,
                             "size":100, "sha256":"d"*64},
              "qualification":{"status":"passed", "runtime_profile":release.profiles.PACKAGED, "source":SOURCE,
                  "source_tree":TREE, "run_id":str(uuid.UUID(int=1)), "source_manifest_sha256":"1"*64,
                  "independent_verification_sha256":"2"*64, "host_sha256":"3"*64, "repeat_checksums_sha256":"4"*64}}
    return record, data, release.checksum_bytes(record), release.encoded(record)


def asset(tag, name, checksum, size):
    return {"name":name, "state":"uploaded", "size":size, "digest":"sha256:"+checksum,
            "browser_download_url":f"https://github.com/{release.REPOSITORY}/releases/download/{tag}/{name}"}


class FakeGitHub:
    """The complete mutation transcript is inspectable; this client has no network."""
    def __init__(self, record):
        self.calls = []
        self.main_tree = self.source_tree = TREE
        self.core_tag = {"object":{"type":"commit", "sha":SOURCE}}
        self.provider_tag = None
        self.core_release = {"id":10, "tag_name":release.CORE_TAG, "draft":False, "prerelease":True, "target_commitish":SOURCE}
        checksums = release.checksum_bytes(record["paired_core"])
        self.core_assets = [asset(release.CORE_TAG, release.CORE_FILENAME, record["paired_core"]["sha256"], record["paired_core"]["size"]),
                            asset(release.CORE_TAG, release.CHECKSUMS, release.digest(checksums), len(checksums))]
        self.provider_release = None
        self.provider_assets = {}
        self.corrupt_upload = False
        self.change_main_after_upload = False
        self.withdraw_core_after_upload = False
        self.change_provider_tag_after_upload = False

    @property
    def writes(self):
        return [row for row in self.calls if row[0] != "GET"]

    def request(self, method, path, **options):
        self.calls.append((method, path, deepcopy(options)))
        prefix = "/repos/" + release.REPOSITORY
        if not path.startswith(prefix + "/"):
            raise AssertionError("foreign API repository")
        endpoint = path[len(prefix):]
        payload = options.get("payload", {})
        if method == "GET":
            if endpoint == "/git/ref/heads/main": return {"object":{"type":"commit", "sha":MAIN}}
            if endpoint == "/git/commits/" + MAIN: return {"tree":{"sha":self.main_tree}}
            if endpoint == "/git/commits/" + SOURCE: return {"tree":{"sha":self.source_tree}}
            if endpoint == "/git/ref/tags/" + release.CORE_TAG: return deepcopy(self.core_tag)
            if endpoint == "/git/ref/tags/" + release.TAG: return deepcopy(self.provider_tag)
            if endpoint == "/releases/tags/" + release.CORE_TAG: return deepcopy(self.core_release)
            if endpoint == "/releases/tags/" + release.TAG: return deepcopy(self.provider_release)
            if endpoint.startswith("/releases?per_page=100&page="):
                return [deepcopy(self.provider_release)] if self.provider_release else []
            if endpoint == "/releases/10/assets": return deepcopy(self.core_assets)
            if endpoint == "/releases/42/assets": return list(deepcopy(self.provider_assets).values())
        if method == "POST":
            if endpoint == "/git/refs":
                self.provider_tag = {"object":{"type":"commit", "sha":payload["sha"]}}
                return deepcopy(self.provider_tag)
            if endpoint == "/releases":
                self.provider_release = {**payload, "id":42}
                return deepcopy(self.provider_release)
            if endpoint.startswith("/releases/42/assets?name="):
                name = urllib.parse.parse_qs(urllib.parse.urlparse(endpoint).query)["name"][0]
                data = options["data"]
                row = asset(release.TAG, name, "0"*64 if self.corrupt_upload else release.digest(data), len(data))
                self.provider_assets[name] = row
                if self.change_main_after_upload: self.main_tree = "f"*40
                if self.withdraw_core_after_upload: self.core_release["draft"] = True
                if self.change_provider_tag_after_upload: self.provider_tag["object"]["sha"] = MAIN
                return deepcopy(row)
        if method == "PATCH" and endpoint == "/releases/42":
            self.provider_release.update(payload)
            return deepcopy(self.provider_release)
        raise AssertionError("Unexpected API call: " + method + " " + endpoint)


class CityProviderReleaseTests(unittest.TestCase):
    def setUp(self):
        self.record, self.jar, self.checksums, self.receipt = bundle()

    def publish(self, client, **kwargs):
        return release.publish_verified(client, self.record, self.jar, self.checksums, self.receipt,
                                        environment=kwargs.get("environment", ENV))

    def test_only_exact_provider_push_context_is_eligible(self):
        release.publish_context(SOURCE, ENV)
        for key, value in (("GITHUB_EVENT_NAME", "pull_request"), ("GITHUB_EVENT_NAME", "workflow_dispatch"),
                           ("GITHUB_ACTIONS", "false"), ("GITHUB_REPOSITORY", "foreign/project"),
                           ("GITHUB_SHA", MAIN), ("GITHUB_REF", "refs/heads/main"),
                           ("GITHUB_REF", "refs/heads/release/" + release.CORE_TAG),
                           ("GITHUB_REF", "refs/tags/" + release.TAG)):
            client = FakeGitHub(self.record)
            with self.subTest(key=key, value=value), self.assertRaises(release.ReleaseError):
                self.publish(client, environment={**ENV, key:value})
            self.assertEqual([], client.calls)

    def test_completed_package_scope_source_tree_and_bounds_are_mandatory(self):
        for field, value in (("schema", True), ("size", True), ("size", release.provider.MAX_JAR+1),
                             ("source_sha", "short"), ("source_tree", MAIN), ("version", "other"), ("tag", release.CORE_TAG)):
            changed = deepcopy(self.record); changed[field] = value
            with self.subTest(field=field), self.assertRaises((release.ReleaseError, ValueError)):
                release.validate_record(changed)
        for field, value in (("status", "running"), ("runtime_profile", release.profiles.LOOSE),
                             ("source", MAIN), ("source_tree", MAIN), ("run_id", "missing"),
                             ("independent_verification_sha256", None), ("repeat_checksums_sha256", "")):
            changed = deepcopy(self.record); changed["qualification"][field] = value
            with self.subTest(field=field), self.assertRaises((release.ReleaseError, ValueError)):
                release.validate_record(changed)
        changed = deepcopy(self.record); changed["paired_core"]["size"] = release.core.MAX_JAR+1
        with self.assertRaises(release.ReleaseError): release.validate_record(changed)

    def test_success_publishes_only_three_verified_assets_and_exact_studio_pin_keys(self):
        client = FakeGitHub(self.record)
        pair = self.publish(client)
        self.assertEqual(set(client.provider_assets), {release.provider.FILENAME, release.CHECKSUMS, release.RECEIPT})
        self.assertEqual(client.provider_tag["object"], {"type":"commit", "sha":SOURCE})
        self.assertFalse(client.provider_release["draft"])
        self.assertEqual([row[0] for row in client.writes], ["POST", "POST", "POST", "POST", "POST", "PATCH"])
        keys = {"name", "repository", "modId", "version", "tag", "filename", "url", "sha256", "size", "side",
                "sourceCommit", "sourceTree", "releaseProvenance"}
        self.assertEqual(set(pair["first_party"][0]), keys)
        self.assertEqual(set(pair["city_provider"]), keys | {"provenance"})
        self.assertEqual(pair["city_provider"]["provenance"], self.record["provider_provenance"])
        self.assertEqual(pair["first_party"][0]["sourceCommit"], pair["city_provider"]["sourceCommit"])
        self.assertEqual(pair["city_provider"]["releaseProvenance"]["sourceTree"], TREE)

    def test_missing_draft_foreign_or_corrupt_published_core_blocks_all_mutations(self):
        for defect in ("missing", "draft", "not_prerelease", "wrong_target", "wrong_tag", "annotated", "different_commit",
                       "digest", "size", "url", "missing_asset", "extra_asset", "duplicate_asset"):
            client = FakeGitHub(self.record)
            if defect == "missing": client.core_release = None
            elif defect == "draft": client.core_release["draft"] = True
            elif defect == "not_prerelease": client.core_release["prerelease"] = False
            elif defect == "wrong_target": client.core_release["target_commitish"] = MAIN
            elif defect == "wrong_tag": client.core_release["tag_name"] = release.TAG
            elif defect == "annotated": client.core_tag["object"]["type"] = "tag"
            elif defect == "different_commit": client.core_tag["object"]["sha"] = MAIN
            elif defect == "digest": client.core_assets[0]["digest"] = "sha256:" + "f"*64
            elif defect == "size": client.core_assets[0]["size"] = True
            elif defect == "url": client.core_assets[0]["browser_download_url"] = "https://foreign.invalid/core.jar"
            elif defect == "missing_asset": client.core_assets.pop()
            elif defect == "extra_asset": client.core_assets.append(asset(release.CORE_TAG, "extra.jar", "f"*64, 1))
            else: client.core_assets.append(deepcopy(client.core_assets[0]))
            with self.subTest(defect=defect), self.assertRaises(release.ReleaseError): self.publish(client)
            self.assertEqual([], client.writes)

    def test_current_main_and_tested_commit_trees_must_both_match(self):
        for attribute in ("main_tree", "source_tree"):
            client = FakeGitHub(self.record); setattr(client, attribute, "f"*40)
            with self.subTest(attribute=attribute), self.assertRaises(release.ReleaseError): self.publish(client)
            self.assertEqual([], client.writes)

    def test_published_versions_tags_and_different_drafts_are_never_changed(self):
        for defect in ("published", "foreign_body", "foreign_target", "not_prerelease", "annotated_tag", "different_tag_commit"):
            client = FakeGitHub(self.record)
            if defect.endswith("tag") or defect == "different_tag_commit":
                client.provider_tag = {"object":{"type":"tag" if defect == "annotated_tag" else "commit", "sha":MAIN}}
            else:
                client.provider_release = {"id":42, "tag_name":release.TAG, "target_commitish":SOURCE,
                    "draft":True, "prerelease":True, "body":release.release_body(self.record)}
                key, value = {"published":("draft",False), "foreign_body":("body","changed"),
                              "foreign_target":("target_commitish",MAIN), "not_prerelease":("prerelease",False)}[defect]
                client.provider_release[key] = value
            with self.subTest(defect=defect), self.assertRaises(release.ReleaseError): self.publish(client)
            self.assertEqual([], client.writes)

    def test_only_matching_draft_and_matching_existing_assets_can_resume(self):
        client = FakeGitHub(self.record)
        client.provider_tag = {"object":{"type":"commit", "sha":SOURCE}}
        client.provider_release = {"id":42, "tag_name":release.TAG, "target_commitish":SOURCE, "draft":True,
                                   "prerelease":True, "body":release.release_body(self.record)}
        client.provider_assets[release.provider.FILENAME] = asset(release.TAG, release.provider.FILENAME, release.digest(self.jar), len(self.jar))
        self.publish(client)
        uploaded = [row[1] for row in client.writes if "?name=" in row[1]]
        self.assertEqual(len(uploaded), 2)
        self.assertFalse(any(release.provider.FILENAME in path for path in uploaded))
        self.assertTrue(all(row[0] not in {"PUT", "DELETE"} for row in client.calls))

    def test_bad_upload_and_late_prerequisite_drift_leave_provider_unpublished(self):
        for attribute in ("corrupt_upload", "change_main_after_upload", "withdraw_core_after_upload", "change_provider_tag_after_upload"):
            client = FakeGitHub(self.record); setattr(client, attribute, True)
            with self.subTest(attribute=attribute), self.assertRaises(release.ReleaseError): self.publish(client)
            self.assertTrue(client.provider_release["draft"])
            self.assertFalse(any(row[0] == "PATCH" for row in client.writes))

    def test_pair_verifier_is_read_only_and_cannot_relabel_an_asset_or_receipt(self):
        client = FakeGitHub(self.record); self.publish(client); client.calls.clear()
        self.assertIn("city_provider", release.verify_published_pair(client, self.record, self.receipt))
        self.assertEqual([], client.writes)
        for field, value in (("digest", "sha256:" + "e"*64), ("size", 2), ("state", "new"),
                             ("browser_download_url", "https://foreign.invalid/provider.jar")):
            original = deepcopy(client.provider_assets[release.provider.FILENAME])
            client.provider_assets[release.provider.FILENAME][field] = value
            with self.subTest(field=field), self.assertRaises(release.ReleaseError):
                release.verify_published_pair(client, self.record, self.receipt)
            client.provider_assets[release.provider.FILENAME] = original
        with self.assertRaises(release.ReleaseError): release.verify_published_pair(client, self.record, self.receipt+b" ")
        self.assertEqual([], client.writes)

    def test_repeat_inventory_requires_both_exact_original_paths_and_bytes(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary); manifest = {"artifacts":{}}
            first = b""
            for name, filename, data in (("huntersgates", release.CORE_FILENAME, b"synthetic core"),
                                         (release.provider.MOD_ID, release.provider.FILENAME, self.jar)):
                path = root / "addon/build/libs" / filename; path.parent.mkdir(parents=True,exist_ok=True); path.write_bytes(data)
                relative = path.relative_to(root).as_posix(); checksum = release.digest(data)
                manifest["artifacts"][name] = {"path":relative, "sha256":checksum, "size":len(data)}
                first += (checksum+"  "+relative+"\n").encode()
            transcript = root / "repeat.txt"; transcript.write_bytes(first)
            self.assertEqual(release.verify_repeated_artifacts(root,manifest,transcript), release.digest(first))
            for bad in (first.splitlines(keepends=True)[0], first+first, first.replace(b"  addon/",b" *addon/"),
                        first.replace(b"libs/",b"libs/../libs/"), first[::-1]):
                transcript.write_bytes(bad)
                with self.subTest(bad=bad[:40]), self.assertRaises(release.ReleaseError):
                    release.verify_repeated_artifacts(root,manifest,transcript)
            transcript.write_bytes(first)
            (root / "addon/build/libs" / release.CORE_FILENAME).write_bytes(b"different repeated core")
            with self.assertRaises(release.ReleaseError): release.verify_repeated_artifacts(root,manifest,transcript)

    def test_package_calls_the_complete_packaged_verifier_and_rejects_stale_independent_result(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary); proof = root / "proof"; proof.mkdir()
            result = {"schema":1, "status":"passed", "source":SOURCE, "run_id":str(uuid.UUID(int=1)),
                      "runtime_profile":release.profiles.PACKAGED, "errors":[]}
            (proof / release.INDEPENDENT_FILE).write_bytes(release.encoded({**result,"runtime_profile":release.profiles.LOOSE}))
            with patch.object(parking,"ROOT",root), patch.object(parking,"exact_source",return_value=TREE), \
                 patch.object(parking,"verify_files",return_value=result) as checker:
                with self.assertRaises(release.ReleaseError): release.package(root,root/"bundle",proof,SOURCE,root/"repeat.txt")
                checker.assert_called_once_with(proof,SOURCE,runtime_profile=release.profiles.PACKAGED)
                self.assertFalse((root/"bundle").exists())

    def test_bundle_receipt_hash_is_an_independent_output_not_self_authorization(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary); folder = root / "bundle"; folder.mkdir()
            for name, data in ((release.provider.FILENAME,self.jar),(release.CHECKSUMS,self.checksums),(release.RECEIPT,self.receipt)):
                (folder/name).write_bytes(data)
            changed = deepcopy(self.record); changed["qualification"]["host_sha256"] = "f"*64
            (folder/release.RECEIPT).write_bytes(release.encoded(changed))
            with self.assertRaises(release.ReleaseError):
                release.verify_bundle(root,folder,SOURCE,self.record["sha256"],len(self.jar),release.digest(self.receipt),"d"*64,100)

    def test_provider_draft_extra_or_changed_assets_are_not_deleted_or_replaced(self):
        for extra in (False, True):
            client = FakeGitHub(self.record)
            client.provider_tag = {"object":{"type":"commit", "sha":SOURCE}}
            client.provider_release = {"id":42, "tag_name":release.TAG, "target_commitish":SOURCE, "draft":True,
                                       "prerelease":True, "body":release.release_body(self.record)}
            name = "unexpected.jar" if extra else release.provider.FILENAME
            client.provider_assets[name] = asset(release.TAG,name,"f"*64,1)
            with self.subTest(extra=extra), self.assertRaises(release.ReleaseError): self.publish(client)
            self.assertEqual([], client.writes)

    def test_bundle_checks_every_actual_git_source_input_against_independent_receipt(self):
        fixture = packages.CityProviderPackageTests(); fixture.setUp()
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            for name in release.provider.SOURCE_INPUTS:
                path = root/name; path.parent.mkdir(parents=True,exist_ok=True)
                path.write_bytes((packages.ROOT/name).read_bytes())
            def git(*args):
                return subprocess.check_output(["git","-C",str(root),*args],stderr=subprocess.DEVNULL,text=True).strip()
            git("init");git("config","core.autocrlf","false");git("config","core.longpaths","true");git("add",".")
            git("-c","user.name=Release policy test","-c","user.email=release-test@invalid.example","commit","-m","Synthetic source fixture")
            source,tree=git("rev-parse","HEAD"),git("rev-parse","HEAD^{tree}")
            record=deepcopy(self.record);record.update(source_sha=source,source_tree=tree)
            record["qualification"].update(source=source,source_tree=tree)
            fixture.expected["source"].update(revision=source,tree=tree)
            record["provider_provenance"]=deepcopy(fixture.expected)
            fixture.files[release.provider.PROVENANCE]=release.provider.canonical(fixture.expected)
            jar=fixture.archive();record.update(size=len(jar),sha256=release.digest(jar))
            folder=root/"bundle";folder.mkdir()
            def write():
                receipt=release.encoded(record)
                for name,data in ((release.provider.FILENAME,jar),(release.CHECKSUMS,release.checksum_bytes(record)),(release.RECEIPT,receipt)):
                    (folder/name).write_bytes(data)
                return receipt
            receipt=write()
            result=release.verify_bundle(root,folder,source,record["sha256"],len(jar),release.digest(receipt),"d"*64,100)
            self.assertEqual(result[0],record)
            name="addon/src/cityProvider/java/com/huntersandgates/cityprovider/CityWorldProvider.java"
            record["provider_provenance"]["source"]["inputs_sha256"][name]="f"*64
            receipt=write()
            # Even a matching receipt checksum cannot invent another Git input.
            with self.assertRaises(release.ReleaseError):
                release.verify_bundle(root,folder,source,record["sha256"],len(jar),release.digest(receipt),"d"*64,100)

    def test_package_reconstructs_provider_provenance_and_emits_an_immutable_bundle(self):
        """Mock the external native gate only; this does not simulate Minecraft."""
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);proof=root/"proof";proof.mkdir();folder=root/"bundle"
            core_data=b"explicit synthetic core dependency for publisher component testing"
            artifacts={}
            transcript=b""
            for mod,filename,data in (("huntersgates",release.CORE_FILENAME,core_data),
                                      (release.provider.MOD_ID,release.provider.FILENAME,self.jar)):
                path=root/"addon/build/libs"/filename;path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(data)
                relative=path.relative_to(root).as_posix();checksum=release.digest(data)
                artifacts[mod]={"path":relative,"sha256":checksum,"size":len(data)}
                transcript+=(checksum+"  "+relative+"\n").encode()
            artifacts[release.provider.MOD_ID]["provenance"]=self.record["provider_provenance"]
            repeat=root/"repeat.txt";repeat.write_bytes(transcript)
            result={"schema":1,"status":"passed","source":SOURCE,"run_id":str(uuid.UUID(int=1)),
                    "runtime_profile":release.profiles.PACKAGED,"errors":[]}
            manifest={"source_commit":SOURCE,"source_tree":TREE,"runtime_profile":release.profiles.PACKAGED,
                      "run_id":result["run_id"],"artifacts":artifacts}
            for name,value in ((release.INDEPENDENT_FILE,result),("city-parking-source.json",manifest),("city-parking-host.json",{"status":"passed"})):
                (proof/name).write_bytes(release.encoded(value))
            with patch.object(parking,"ROOT",root),patch.object(parking,"exact_source",return_value=TREE), \
                 patch.object(parking,"verify_files",return_value=result) as checker, \
                 patch.object(release.provider,"source_provenance",return_value=deepcopy(self.record["provider_provenance"])) as provenance, \
                 patch.object(release.core,"inspect_jar") as core_inspector:
                record=release.package(root,folder,proof,SOURCE,repeat)
                checker.assert_called_once_with(proof,SOURCE,runtime_profile=release.profiles.PACKAGED)
                provenance.assert_called_once_with(root,root/"addon/build/classes/java/cityProvider",verify_dependencies=True)
                core_inspector.assert_called_once_with(core_data,release.CORE_VERSION,require_provider=True)
                self.assertEqual(release.validate_record(record),record)
                self.assertEqual((folder/release.provider.FILENAME).read_bytes(),self.jar)
                self.assertEqual((folder/release.RECEIPT).read_bytes(),release.encoded(record))
                with self.assertRaises(release.ReleaseError):release.package(root,folder,proof,SOURCE,repeat)


if __name__ == "__main__":
    unittest.main()
