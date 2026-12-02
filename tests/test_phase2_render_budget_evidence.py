"""Negative acceptance-receipt fixtures; no generated data is native gameplay evidence."""
import copy
import hashlib
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
from verify_phase2_render_budget import COUNTERS,LAST,FIXTURE,verify_render_budget
from test_phase2_private_appearance_evidence import original_png


class RenderBudgetEvidenceTests(unittest.TestCase):
    def setUp(self):
        directory=self.enterContext(tempfile.TemporaryDirectory())
        self.root=Path(directory)
        self.shape={"enabled":True,"layers":True,"connectedLayers":True,"chestProjection":.62,
                    "chestWidth":1.,"chestHeight":8.1,"waistContour":.06,"hipWidth":1.075,
                    "shoulderWidth":1.025,"limbTaper":.12,"layerGap":.08,"clothShell":.14}
        image=original_png(640,360)
        self.report={"fixture":FIXTURE}
        before=dict.fromkeys(COUNTERS,100)
        before.update(dict.fromkeys(LAST,0))
        fallback=dict(before,draws=101,torsoDraws=101,jacketDraws=101,preparations=101,wallFallbacks=101,
                      lastVertices=2000,lastOuterVertices=1000)
        cached=dict(fallback,draws=131,torsoDraws=131,jacketDraws=131)
        hidden=dict(cached,draws=136,preparations=102,layersHiddenDraws=105,lastVertices=1000,lastOuterVertices=0)
        recovered=dict(hidden,draws=141,torsoDraws=136,jacketDraws=136,preparations=103,edgeTriangles=200,
                       jacketEdgeDraws=105,lastVertices=2000,lastOuterVertices=1000,lastEdgeTriangles=20)
        for name,start,end,frames in (("fallback",before,fallback,1),("cached",before,cached,30),
                                      ("hidden_layers",cached,hidden,5),("recovered",hidden,recovered,5)):
            filename="phase2_render_budget_"+name+".png"
            (self.root/filename).write_bytes(image)
            shape=dict(self.shape)
            if name=="hidden_layers":
                shape.update(enabled=False,layers=False)
            self.report[name]={"before":dict(start),"after":dict(end),"observed_frames":frames,
                "native_draws_this_frame":1,"native_torso_draws_this_frame":0 if name=="hidden_layers" else 1,
                "native_override":True,"exploration_mode":name=="hidden_layers",
                "resolution":128 if name=="recovered" else 1024,"model":"classic" if name=="recovered" else "slim",
                "camera":"THIRD_PERSON_BACK" if name=="recovered" else "THIRD_PERSON_FRONT","shape":shape,
                "file":filename,"sha256":hashlib.sha256(image).hexdigest()}
        self.result={"phase2_render_budget":self.report,"phase2_appearance":{
            "project_identity":{"resolution":128,"model":"classic"},"project_settings":self.shape}}

    def reject(self,mutate):
        result=copy.deepcopy(self.result)
        mutate(result["phase2_render_budget"])
        with self.assertRaises(ValueError):
            verify_render_budget(result,self.root)

    def test_complete_fallback_cache_visibility_and_original_profile_recovery(self):
        self.assertIs(self.report,verify_render_budget(self.result,self.root))

    def test_reject_repeated_preparation_or_unobserved_fallback(self):
        self.reject(lambda r:r["cached"]["after"].update(preparations=102))
        self.reject(lambda r:r["cached"]["after"].update(wallFallbacks=102))
        self.reject(lambda r:r["fallback"]["after"].update(wallFallbacks=100))
        self.reject(lambda r:r["cached"].update(observed_frames=29))
        self.reject(lambda r:r["cached"]["before"].update(draws=99))
        self.reject(lambda r:r["cached"]["after"].update(failedPreparations=101))

    def test_reject_native_draw_or_remaining_surface_loss(self):
        self.reject(lambda r:r["fallback"].update(native_draws_this_frame=0))
        self.reject(lambda r:r["cached"].update(native_torso_draws_this_frame=0))
        self.reject(lambda r:r["fallback"]["after"].update(lastOuterVertices=0))
        self.reject(lambda r:r["cached"]["after"].update(lastEdgeTriangles=2))
        self.reject(lambda r:r["fallback"]["after"].update(jacketDraws=100))
        self.reject(lambda r:r["fallback"].update(native_override=False))

    def test_reject_layer_visibility_without_exploration_and_real_base_draws(self):
        self.reject(lambda r:r["hidden_layers"].update(exploration_mode=False))
        self.reject(lambda r:r["hidden_layers"]["shape"].update(layers=True))
        self.reject(lambda r:r["hidden_layers"]["shape"].update(enabled=True))
        self.reject(lambda r:r["hidden_layers"]["after"].update(lastOuterVertices=6))
        self.reject(lambda r:r["hidden_layers"]["after"].update(torsoDraws=132))
        self.reject(lambda r:r["hidden_layers"]["after"].update(layersHiddenDraws=100))

    def test_reject_changed_profile_or_stale_fallback_during_recovery(self):
        self.reject(lambda r:r["recovered"].update(model="slim"))
        self.reject(lambda r:r["recovered"].update(resolution=1024))
        self.reject(lambda r:r["recovered"]["shape"].update(chestProjection=.85))
        self.reject(lambda r:r["recovered"]["after"].update(lastEdgeTriangles=0))
        self.reject(lambda r:r["recovered"]["after"].update(jacketEdgeDraws=100))
        self.reject(lambda r:r["recovered"]["after"].update(wallFallbacks=102))

    def test_reject_replaced_screenshot_wrong_path_and_symlink(self):
        self.reject(lambda r:r["cached"].update(sha256="f"*64))
        self.reject(lambda r:r["fallback"].update(file="../private.png"))
        filename=self.root/self.report["cached"]["file"]
        filename.unlink()
        try:
            filename.symlink_to(self.root/self.report["fallback"]["file"])
        except (OSError,NotImplementedError):
            self.skipTest("No symlink support")
        with self.assertRaises(ValueError):
            verify_render_budget(self.result,self.root)
