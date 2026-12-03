"""Verifier unit fixtures only: generated receipts and pixels are NOT native gameplay evidence."""
import base64
import copy
import hashlib
import io
import json
import os
from pathlib import Path
import struct
import sys
import tempfile
import unittest
from contextlib import ExitStack,redirect_stdout
from unittest import mock
import zlib

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
import verify_phase2_appearance as verifier


def original_png(width,height):
    def chunk(kind,data):
        return struct.pack(">I",len(data))+kind+data+struct.pack(">I",zlib.crc32(kind+data))
    rows=b"".join(b"\0"+bytes((x*17+y*31)%256 for x in range(width*3)) for y in range(height))
    return (b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",width,height,8,2,0,0,0))
            +chunk(b"IDAT",zlib.compress(rows))+chunk(b"IEND",b""))


class PrivateAppearanceEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.enterContext(mock.patch.dict(os.environ,{},clear=True))
        directory=self.enterContext(tempfile.TemporaryDirectory())
        self.root=Path(directory)
        self.file=self.root/"selected.appearance (1).json"
        self.png=original_png(128,128)
        self.project={"schema":"hd-skin-studio","version":2,"mode":"cinematic",
            "sourcePNG":"data:image/png;base64,"+base64.b64encode(self.png).decode("ascii"),
            "settings":{"body":"classic","bodyContour":False,"artworkFirst":False,
                        "layers":True,"connectedLayers":True,"chestProjection":"0.62","chestHeight":"8.10"}}
        self.write_project()
        self.shape={"enabled":True,"layers":True,"connectedLayers":True,"chestProjection":.62,
                    "chestWidth":1.,"chestHeight":8.1,"waistContour":.06,"hipWidth":1.075,
                    "shoulderWidth":1.025,"limbTaper":.12,"layerGap":.08,"clothShell":.14}
        raw=self.file.read_bytes()
        self.identity={"source_mode":"local","project_sha256":hashlib.sha256(raw).hexdigest(),
                       "png_sha256":hashlib.sha256(self.png).hexdigest(),"project_bytes":len(raw),
                       "png_bytes":len(self.png),"resolution":128,"model":"classic"}
        self.phase={"project_source":"local user fixture","project_settings":self.shape,
                    "project_identity":self.identity,"model_after_rejoin":"classic","resolution_after_rejoin":128,
                    "png_sha256_after_rejoin":self.identity["png_sha256"]}

    def write_project(self):
        self.file.write_text(json.dumps(self.project),encoding="utf-8")

    def rejected_phase(self,mutate):
        phase=copy.deepcopy(self.phase)
        mutate(phase)
        with self.assertRaises(ValueError):
            verifier.project_cases(phase,self.file)

    def test_exact_classic_cinematic_project_retains_selected_values(self):
        self.assertEqual((self.identity,self.shape),verifier.read_local_profile(self.file))
        cases,shape=verifier.project_cases(self.phase,self.file)
        self.assertEqual(self.shape,shape)
        for name in verifier.PROJECT_CASES:
            self.assertEqual((128,"classic"),cases[name][:2])
            self.assertEqual(verifier.CASES[name][2],cases[name][2])
        for name in set(verifier.CASES)-verifier.PROJECT_CASES:
            self.assertEqual(verifier.CASES[name],cases[name])

    def test_different_profile_and_even_browser_only_edits_are_rejected(self):
        self.project["browserOnlyNote"]="Changed local project"
        self.write_project()
        with self.assertRaisesRegex(ValueError,"exact selected project"):
            verifier.project_cases(self.phase,self.file)

    def test_wrong_hashes_sizes_model_resolution_and_settings_are_rejected(self):
        for key,value in (("project_sha256","0"*64),("png_sha256","f"*64),("project_bytes",12),
                          ("png_bytes",15),("resolution",1024),("model","slim")):
            with self.subTest(field=key):
                self.rejected_phase(lambda phase:phase["project_identity"].update({key:value}))
        for key,value in (("chestProjection",.85),("chestHeight",7.8),("layers",False),("connectedLayers",1)):
            with self.subTest(field=key):
                self.rejected_phase(lambda phase:phase["project_settings"].update({key:value}))

    def test_private_rejoin_requires_same_texture_model_and_dimensions(self):
        for key,value in (("model_after_rejoin","slim"),("resolution_after_rejoin",64),
                          ("png_sha256_after_rejoin","0"*64)):
            with self.subTest(field=key):
                self.rejected_phase(lambda phase:phase.update({key:value}))

    def test_forged_source_modes_are_rejected_in_both_directions(self):
        self.rejected_phase(lambda phase:phase.update(project_source=verifier.SYNTHETIC_SOURCE))
        self.rejected_phase(lambda phase:phase["project_identity"].update(source_mode="synthetic"))
        with self.assertRaisesRegex(ValueError,"original synthetic"):
            verifier.project_cases(self.phase)
        synthetic={"project_source":verifier.SYNTHETIC_SOURCE,"project_settings":verifier.SYNTHETIC_SETTINGS,
                   "project_identity":dict(self.identity,resolution=1024,model="slim")}
        with self.assertRaisesRegex(ValueError,"different project source mode"):
            verifier.project_cases(synthetic)

    def test_default_synthetic_expectations_remain_fixed(self):
        phase={"project_source":verifier.SYNTHETIC_SOURCE,"project_settings":copy.deepcopy(verifier.SYNTHETIC_SETTINGS)}
        cases,shape=verifier.project_cases(phase)
        self.assertEqual(verifier.CASES,cases)
        self.assertEqual(verifier.SYNTHETIC_SETTINGS,shape)
        phase["project_settings"]["chestHeight"]=8.1
        with self.assertRaisesRegex(ValueError,"settings"):
            verifier.project_cases(phase)

    def test_ci_rejects_local_mode_before_reading_a_file(self):
        for marker in ("CI","GITHUB_ACTIONS"):
            for value in ("","false","true"):
                with self.subTest(marker=marker,value=value),mock.patch.dict(os.environ,{marker:value}):
                    with self.assertRaisesRegex(ValueError,"outside CI"):
                        verifier.read_local_profile(self.root/"does-not-exist.json")
                    with self.assertRaisesRegex(ValueError,"outside CI"):
                        verifier.verify(self.root,expected="test",local_profile=self.file)
                    with self.assertRaisesRegex(ValueError,"outside CI"):
                        verifier.local_profile_from_environment()

    def test_local_mode_must_be_explicit_and_use_selected_environment(self):
        with self.assertRaisesRegex(ValueError,"same HG_PHASE2"):
            verifier.local_profile_from_environment()
        with mock.patch.dict(os.environ,{"HG_PHASE2_APPEARANCE_PROJECT":str(self.file)}):
            self.assertEqual(self.file,verifier.local_profile_from_environment())
            with self.assertRaisesRegex(ValueError,"original synthetic"):
                verifier.project_cases(self.phase)

    def test_local_mode_requires_an_exact_source_commit(self):
        for value in (None,"local","short","A"*40):
            with self.subTest(source=value),self.assertRaisesRegex(ValueError,"exact 40-character"):
                verifier.verify(self.root,expected=value,local_profile=self.file)
        with mock.patch.dict(os.environ,{"GITHUB_SHA":"1"*40}):
            self.assertEqual("1"*40,verifier.local_source_commit())
        with mock.patch.object(verifier.subprocess,"run",side_effect=[
                mock.Mock(stdout=""),mock.Mock(stdout="2"*40+"\n")]):
            self.assertEqual("2"*40,verifier.local_source_commit())
        with mock.patch.object(verifier.subprocess,"run",return_value=mock.Mock(stdout=" M modified.java\n")):
            with self.assertRaisesRegex(ValueError,"checkout has changes"):
                verifier.local_source_commit()
        (self.root/"result.json").write_text(json.dumps({"status":"passed","source_commit":"1"*40}))
        with self.assertRaisesRegex(ValueError,"Wrong source"):
            verifier.verify(self.root,expected="2"*40,local_profile=self.file)

    def test_unsupported_or_non_shaped_projects_still_fail(self):
        for field,value in (("layers",False),("connectedLayers",False),("artworkFirst",True),
                            ("body","unknown"),("chestProjection","NaN"),("chestHeight",20)):
            original=copy.deepcopy(self.project)
            with self.subTest(field=field):
                self.project["settings"][field]=value
                self.write_project()
                with self.assertRaises(ValueError):
                    verifier.read_local_profile(self.file)
            self.project=original
        self.project["sourcePNG"]="https://example.invalid/private.png"
        self.write_project()
        with self.assertRaises(ValueError):
            verifier.read_local_profile(self.file)

    def test_invalid_input_errors_do_not_echo_private_path_or_content(self):
        marker="do-not-print-this-private-content"
        self.project["settings"]["chestProjection"]=marker
        self.write_project()
        with self.assertRaises(ValueError) as rejected:
            verifier.read_local_profile(self.file)
        self.assertNotIn(marker,str(rejected.exception))
        self.assertNotIn(str(self.file),str(rejected.exception))
        self.file.unlink()
        with self.assertRaises(ValueError) as rejected:
            verifier.read_local_profile(self.file)
        self.assertNotIn(str(self.file),str(rejected.exception))

    def receipt(self):
        """Complete appearance section for testing verifier control flow, never native evidence."""
        phase=copy.deepcopy(self.phase)
        phase.update(loaded_mods=dict.fromkeys(("epicfight","wom","parcool","epicparcool"),True),
                     body_settings_after_rejoin=self.shape,fresh_texture_after_rejoin=True,
                     invalid_import_preserved_selection=True,account_fallback_restored=True,
                     shaped_walk={"blocks":.8,"native_torso_frames":2,"mode":"VANILLA"},
                     shaped_jump={"height_delta":.7,"native_torso_frames":2})
        for weapon,count in (("agony",4),("moonless",3)):
            mapping=["wom:fixture/"+weapon+"_"+str(i) for i in range(count)]
            prefix="native_"+weapon
            phase[prefix+"_mapped"]=phase[prefix+"_neutral_mapping"]=mapping
            phase[prefix+"_chain_server"]=phase[prefix+"_chain_client"]=mapping
            phase[prefix+"_server_animation"]=phase[prefix+"_client_animation"]=mapping[0]
            phase[prefix+"_innate_mapping"]={"skill":weapon,"resource":"charge","activation":"one-shot","class":"fixture"}
            phase[prefix+"_innate_execution"]={"skill":weapon,"animation":"wom:fixture/innate_"+weapon,
                                             "fixture_charge":True,"stack_before":1,"stack_after":0}
            phase[prefix+"_innate_client"]="wom:fixture/innate_"+weapon
        image=original_png(640,360)
        cases,_=verifier.project_cases(phase,self.file)
        for name,(res,model,view) in cases.items():
            filename=name+".png"
            (self.root/filename).write_bytes(image)
            phase[name]={"resolution":res,"model":model,"camera":view,"file":filename,
                         "sha256":hashlib.sha256(image).hexdigest(),"decoded_rgba_bytes":res*res*4,
                         "frame_samples":2,"import_ms":1.,"frame_mean_ms":30.,"frame_p95_ms":33.,
                         "contour_enabled":name!="phase2_flat_front"}
            before=dict.fromkeys(verifier.COUNTERS,0)
            after=dict(before,draws=1,lastVertices=200)
            if name=="phase2_shaped_armor":
                after["armoredDraws"]=1
            elif name=="phase2_shaped_first":
                after.update(firstPersonDraws=1,armDraws=1,armEdgeDraws=1,edgeTriangles=20)
            else:
                after.update(torsoDraws=1,jacketDraws=1,jacketEdgeDraws=1,edgeTriangles=20)
            phase[name+"_native_mesh_before"]=before
            phase[name+"_native_mesh"]=after
        return {"status":"passed","source_commit":"1"*40,"phase2_appearance":phase}

    def verify_receipt(self,result):
        (self.root/"result.json").write_text(json.dumps(result))
        with ExitStack() as stack:
            # Other native validators have their own fixture tests. Spies here
            # prove explicit local mode still invokes every unchanged validator.
            probes=[stack.enter_context(mock.patch.object(verifier,name)) for name in
                    ("verify_parkour","verify_camera","verify_live_defense","verify_hand_lifecycle","verify_controls","verify_render_budget")]
            captured=stack.enter_context(redirect_stdout(io.StringIO()))
            verifier.verify(self.root,expected="1"*40,local_profile=self.file)
            for probe in probes:
                probe.assert_called_once_with(result,self.root)
            self.assertNotIn(str(self.file),captured.getvalue())
            self.assertNotIn(self.project["sourcePNG"],captured.getvalue())

    def test_local_mode_keeps_all_other_native_validators(self):
        self.verify_receipt(self.receipt())

    def test_local_mode_keeps_camera_resolution_mesh_edge_and_persistence_checks(self):
        result=self.receipt()
        changes=(lambda p:p["phase2_shaped_third"].update(resolution=1024),
                 lambda p:p["phase2_shaped_first"].update(model="slim"),
                 lambda p:p["phase2_rejoined"].update(camera="FIRST_PERSON"),
                 lambda p:p["phase2_shaped_third_native_mesh"].update(jacketEdgeDraws=0),
                 lambda p:p["phase2_shaped_first_native_mesh"].update(armEdgeDraws=0),
                 lambda p:p["phase2_shaped_armor_native_mesh"].update(torsoDraws=1),
                 lambda p:p.update(fresh_texture_after_rejoin=False),
                 lambda p:p["body_settings_after_rejoin"].update(chestProjection=.85))
        for index,mutate in enumerate(changes):
            changed=copy.deepcopy(result)
            mutate(changed["phase2_appearance"])
            with self.subTest(index=index),self.assertRaises(ValueError):
                self.verify_receipt(changed)
