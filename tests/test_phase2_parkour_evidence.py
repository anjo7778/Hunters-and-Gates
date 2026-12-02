"""Acceptance verifier regressions only. These generated receipts are NOT Minecraft evidence."""
import copy
import hashlib
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
from verify_phase2_appearance import verify_parkour

def png_fixture():
    def chunk(kind,data):
        return struct.pack(">I",len(data))+kind+data+struct.pack(">I",zlib.crc32(kind+data))
    pixels=b"".join(b"\0"+bytes((x*17+y*31)%256 for x in range(640*3)) for y in range(360))
    return b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",640,360,8,2,0,0,0))+chunk(b"IDAT",zlib.compress(pixels))+chunk(b"IEND",b"")

class NativeParkourEvidenceTests(unittest.TestCase):
    def setUp(self):
        directory=tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root=Path(directory.name)
        data=png_fixture()
        self.phase={"crawl_binding":{"original":"key.keyboard.c","temporary":"key.keyboard.f6","mapping":"key.parcool.Crawl","unused_before_rebind":True},
                    "crawl_binding_restored":True,"crawl_released_under_roof":{"z":4.2,"height":.6},
                    "crawl_exit_server":{"doing":False,"pose":"STANDING","z":7.5},"stairs_height_delta":1.0,
                    "vault_exit_server":{"doing":False,"pose":"STANDING","z":10.9},"vault_height_delta":1.65}
        for name,stage,doing,pose,height,x,y,z in (
            ("fast_run","RUN",True,"STANDING",1.8,10.5,81,-4),
            ("slide","SLIDE",True,"SWIMMING",.6,10.5,81,1),
            ("crawl_under_roof","TUNNEL",True,"SWIMMING",.6,12.5,81,4.5),
            ("stairs","STAIRS",False,"STANDING",1.8,-11.5,82,4.5),
            ("vault","VAULT",True,"STANDING",1.8,15.5,81.6,8.5),
        ):
            file="phase2_parkour_"+name+".png"
            (self.root/file).write_bytes(data)
            self.phase[name]={"file":file,"sha256":hashlib.sha256(data).hexdigest(),"native_torso_draws_this_frame":1,
                              "position":[x,y,z],"camera":"THIRD_PERSON_BACK","pose":pose,"height":height,
                              "action_active":doing,"animation":"epicparcool:biped/"+("vault_forward" if name=="vault" else name)}
            self.phase[name+"_server"]={"stage":stage,"doing":doing,"pose":pose,"height":height,"x":x,"y":y,"z":z}
        self.result={"phase2_parkour":self.phase}

    def reject(self,mutate):
        result=copy.deepcopy(self.result)
        mutate(result["phase2_parkour"])
        with self.assertRaises((ValueError,KeyError)):
            verify_parkour(result,self.root)

    def test_complete_receipt(self):
        verify_parkour(self.result,self.root)

    def test_reject_unobserved_server_action_and_wrong_animation(self):
        self.reject(lambda p:p["slide_server"].update(doing=False))
        self.reject(lambda p:p["fast_run"].update(animation="epicfight:biped/run"))
        self.reject(lambda p:p["fast_run"].update(native_torso_draws_this_frame=0))

    def test_reject_tunnel_or_recovery_without_native_state(self):
        self.reject(lambda p:p["crawl_under_roof_server"].update(height=1.8))
        self.reject(lambda p:p["crawl_exit_server"].update(doing=True))
        self.reject(lambda p:p["crawl_released_under_roof"].update(z=1))
        self.reject(lambda p:p.update(stairs_height_delta=.5))
        self.reject(lambda p:p["vault_exit_server"].update(z=8.0))
        self.reject(lambda p:p["vault"].update(animation="epicfight:biped/living/run"))

    def test_reject_unrestored_or_conflicting_binding(self):
        self.reject(lambda p:p.update(crawl_binding_restored=False))
        self.reject(lambda p:p["crawl_binding"].update(temporary="key.keyboard.c"))
        self.reject(lambda p:p["crawl_binding"].update(unused_before_rebind=False))

    def test_reject_changed_image(self):
        (self.root/"phase2_parkour_slide.png").write_bytes(b"not a framebuffer")
        with self.assertRaises(ValueError):
            verify_parkour(self.result,self.root)

    def test_reject_image_link_and_unexpected_path(self):
        self.reject(lambda p:p["slide"].update(file="../phase2_parkour_slide.png"))
        target=self.root/"phase2_parkour_slide.png"
        target.unlink()
        try:
            target.symlink_to(self.root/"phase2_parkour_fast_run.png")
        except (OSError,NotImplementedError):
            self.skipTest("This platform does not permit symlinks")
        with self.assertRaises(ValueError):
            verify_parkour(self.result,self.root)
