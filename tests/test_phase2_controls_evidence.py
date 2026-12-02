"""Synthetic verifier regression receipts only; these are NOT native Minecraft evidence."""
import copy
import hashlib
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
from verify_phase2_controls import verify_controls


def framebuffer_fixture():
    def chunk(kind,data):
        return struct.pack(">I",len(data))+kind+data+struct.pack(">I",zlib.crc32(kind+data))
    pixels=b"".join(b"\0"+bytes((x*17+y*31)%256 for x in range(960*3)) for y in range(540))
    return b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",960,540,8,2,0,0,0))+chunk(b"IDAT",zlib.compress(pixels))+chunk(b"IEND",b"")


def binding(identifier,key):
    return {"id":identifier,"label":identifier,"chord":{"key":key,"modifier":"NONE"},"context":"GAME"}


def update(snapshot,identifier,chord):
    next(row for row in snapshot["bindings"] if row["id"]==identifier)["chord"]=copy.deepcopy(chord)


def saved(snapshot):
    return {"key_"+row["id"]:row["chord"]["key"]+("" if row["chord"]["modifier"]=="NONE" else ":"+row["chord"]["modifier"])
            for row in snapshot["bindings"]}


class NativeControlsEvidenceTests(unittest.TestCase):
    def setUp(self):
        directory=tempfile.TemporaryDirectory();self.addCleanup(directory.cleanup);self.root=Path(directory.name)
        original={"bindings":[
            binding("key.forward","key.keyboard.w"),binding("key.huntersgates.appearance","key.keyboard.unknown"),
            binding("key.epicfight.switch_mode","key.keyboard.r"),binding("key.sololeveling.skill_cycle_button","key.keyboard.r"),
            binding("key.sololeveling.ability_2","key.keyboard.c"),binding("key.parcool.Crawl","key.keyboard.c"),
            binding("key.parcool.HideInBlock","key.keyboard.c"),binding("key.epicfight.dodge","key.keyboard.left.alt"),
            binding("key.slrdungeons.power_exchange","key.keyboard.left.alt")],
            "overlaps":[{"first":"GAME","second":"GAME"}],"inGame":["GAME"],
            "modifierKeys":{"NONE":[],"SHIFT":["key.keyboard.left.shift","key.keyboard.right.shift"],
                            "CONTROL":["key.keyboard.left.control","key.keyboard.right.control"],
                            "ALT":["key.keyboard.left.alt","key.keyboard.right.alt"]}}
        changes=[]
        for identifier,old,new in (("key.sololeveling.skill_cycle_button","r","f6"),("key.parcool.Crawl","c","f7"),
                                   ("key.parcool.HideInBlock","c","f8"),("key.slrdungeons.power_exchange","left.alt","f9")):
            changes.append({"ids":[identifier],"label":identifier,"before":{"key":"key.keyboard."+old,"modifier":"NONE"},
                            "after":{"key":"key.keyboard."+new,"modifier":"NONE"},"reason":"Shares an actual native input"})
        applied=copy.deepcopy(original)
        for change in changes:
            update(applied,change["ids"][0],change["after"])
        personal=copy.deepcopy(applied);edit={"key":"key.keyboard.unknown","modifier":"NONE"}
        update(personal,changes[0]["ids"][0],edit)
        undone=copy.deepcopy(original);update(undone,changes[0]["ids"][0],edit)
        stale=copy.deepcopy(original);update(stale,"key.huntersgates.appearance",changes[0]["after"])
        self.report={"original_snapshot":original,"review_changes":changes,"applied_snapshot":applied,
                     "after_personal_edit_snapshot":personal,"undone_snapshot":undone,"restored_snapshot":copy.deepcopy(original),
                     "stale_before_snapshot":stale,"stale_after_snapshot":copy.deepcopy(stale),
                     "stale_rejection":"Bindings changed. Refresh the review before applying.",
                     "skipped_personal_group":changes[0]["ids"].copy(),"personal_edit_id":changes[0]["ids"][0],
                     "personal_edit_chord":edit,"native_editor_returned":True,"appearance_returned":True,
                     "duplicate_inventory_recovery":{"review_unavailable":True,"apply_disabled":True,
                         "native_editor_accessible":True,"appearance_accessible":True,"done_returned":True},
                     "duplicate_inventory_restored":True,
                     "applied_saved_bindings":saved(applied),"undone_saved_bindings":saved(undone),
                     "restored_saved_bindings":saved(original),"screenshots":{}}
        data=framebuffer_fixture()
        for name,scale,page,pages,rows in (("wide",1,0,1,4),("compact",2,0,2,2),("compact_page2",2,1,2,2)):
            filename="phase2_controls_"+name+".png";(self.root/filename).write_bytes(data)
            self.report["screenshots"][name]={"file":filename,"sha256":hashlib.sha256(data).hexdigest(),
                "gui_width":960//scale,"gui_height":540//scale,"gui_scale":scale,"page":page,"pages":pages,"visible_rows":rows,"fits":True}
        self.result={"phase2_controls":self.report,"phase2_appearance":{"key_mappings":[
            {"name":row["id"],"binding":row["chord"]["key"],"category":"key.categories.fixture"} for row in original["bindings"]]}}

    def reject(self,mutate):
        result=copy.deepcopy(self.result);mutate(result["phase2_controls"])
        with self.assertRaises((ValueError,KeyError)):
            verify_controls(result,self.root)

    def test_complete_synthetic_receipt(self):
        verify_controls(self.result,self.root)

    def test_reject_incomplete_duplicate_inventory_recovery(self):
        self.reject(lambda p:p.pop("duplicate_inventory_recovery"))
        self.reject(lambda p:p.update(duplicate_inventory_restored=False))
        for field in self.report["duplicate_inventory_recovery"]:
            with self.subTest(field=field):
                self.reject(lambda p:p["duplicate_inventory_recovery"].update({field:False}))

    def test_reject_changed_unrelated_key_or_saved_options(self):
        self.reject(lambda p:update(p["applied_snapshot"],"key.forward",{"key":"key.keyboard.o","modifier":"NONE"}))
        self.reject(lambda p:p["applied_saved_bindings"].pop("key_key.forward"))
        self.reject(lambda p:p["restored_saved_bindings"].update({"key_key.parcool.Crawl":"key.keyboard.f7"}))

    def test_reject_overwritten_personal_edit_and_wrong_undo_group(self):
        self.reject(lambda p:update(p["undone_snapshot"],p["personal_edit_id"],p["review_changes"][0]["before"]))
        self.reject(lambda p:p.update(skipped_personal_group=["key.parcool.Crawl"]))
        self.reject(lambda p:update(p["undone_snapshot"],"key.parcool.Crawl",p["review_changes"][1]["after"]))

    def test_reject_stale_noop_or_mutation(self):
        self.reject(lambda p:p.update(stale_before_snapshot=copy.deepcopy(p["original_snapshot"]),stale_after_snapshot=copy.deepcopy(p["original_snapshot"])))
        self.reject(lambda p:update(p["stale_after_snapshot"],"key.huntersgates.appearance",{"key":"key.keyboard.f7","modifier":"NONE"}))

    def test_reject_reserved_or_occupied_target_with_consistent_applied_receipt(self):
        def replace_target(p,index,key):
            change=p["review_changes"][index];change["after"]["key"]=key
            identifier=change["ids"][0]
            update(p["applied_snapshot"],identifier,change["after"])
            if index!=0:update(p["after_personal_edit_snapshot"],identifier,change["after"])
            else:
                update(p["stale_before_snapshot"],"key.huntersgates.appearance",change["after"])
                update(p["stale_after_snapshot"],"key.huntersgates.appearance",change["after"])
            p["applied_saved_bindings"]=saved(p["applied_snapshot"])
        self.reject(lambda p:replace_target(p,0,"key.keyboard.f10"))
        self.reject(lambda p:replace_target(p,1,"key.keyboard.w"))

    def test_reject_context_or_modifier_changes(self):
        def context(p):
            p["applied_snapshot"]["bindings"][0]["context"]="GUI"
            p["applied_snapshot"]["overlaps"].append({"first":"GUI","second":"GUI"})
        self.reject(context)
        self.reject(lambda p:p["review_changes"][0]["after"].update(modifier="SHIFT"))

    def test_reject_incomplete_or_mismatched_native_inventory(self):
        result=copy.deepcopy(self.result);result["phase2_appearance"]["key_mappings"].pop()
        with self.assertRaises(ValueError):verify_controls(result,self.root)
        result=copy.deepcopy(self.result);result["phase2_appearance"]["key_mappings"][0]["binding"]="key.keyboard.o"
        with self.assertRaises(ValueError):verify_controls(result,self.root)

    def test_reject_false_geometry_page_and_navigation(self):
        self.reject(lambda p:p["screenshots"]["compact"].update(gui_width=960))
        self.reject(lambda p:p["screenshots"]["compact_page2"].update(page=0))
        self.reject(lambda p:p["screenshots"]["compact"].update(visible_rows=4))
        self.reject(lambda p:p["screenshots"]["wide"].update(fits=False))
        self.reject(lambda p:p.update(native_editor_returned=False))
        self.reject(lambda p:p.update(appearance_returned=False))

    def test_reject_changed_hash_or_unexpected_path(self):
        self.reject(lambda p:p["screenshots"]["compact"].update(sha256="0"*64))
        self.reject(lambda p:p["screenshots"]["wide"].update(file="../phase2_controls_wide.png"))
        (self.root/"phase2_controls_compact.png").write_bytes(b"not a framebuffer")
        with self.assertRaises(ValueError):verify_controls(self.result,self.root)

    def test_reject_symlinked_capture(self):
        target=self.root/"phase2_controls_compact.png";target.unlink()
        try:target.symlink_to(self.root/"phase2_controls_wide.png")
        except (OSError,NotImplementedError):self.skipTest("This platform does not permit symlinks")
        with self.assertRaises(ValueError):verify_controls(self.result,self.root)
