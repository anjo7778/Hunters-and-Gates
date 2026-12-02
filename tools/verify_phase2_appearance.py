"""Verify source-matched Phase 2 mesh evidence independently of general client smoke.

This proves submitted weighted geometry, settings reload, real framebuffer hashes,
and loaded dependency identities; it does not certify human visual acceptance.
"""
from pathlib import Path
import os
import json
import hashlib
import struct
import math

ROOT=Path(__file__).resolve().parents[1]
EVIDENCE=ROOT/"addon/build/client-test-world/client-evidence"
CASES={
    "phase2_64_classic":(64,"classic","THIRD_PERSON_BACK"),
    "phase2_1024_slim_third":(1024,"slim","THIRD_PERSON_BACK"),
    "phase2_1024_slim_first":(1024,"slim","FIRST_PERSON"),
    "phase2_8192_slim_third":(8192,"slim","THIRD_PERSON_BACK"),
    "phase2_shaped_third":(1024,"slim","THIRD_PERSON_BACK"),
    "phase2_shaped_front":(1024,"slim","THIRD_PERSON_FRONT"),
    "phase2_flat_front":(1024,"slim","THIRD_PERSON_FRONT"),
    "phase2_agony":(1024,"slim","THIRD_PERSON_FRONT"),
    "phase2_moonless":(1024,"slim","THIRD_PERSON_FRONT"),
    "phase2_shaped_first":(1024,"slim","FIRST_PERSON"),
    "phase2_shaped_armor":(1024,"slim","THIRD_PERSON_BACK"),
    "phase2_rejoined":(1024,"slim","THIRD_PERSON_BACK"),
}
COUNTERS=("draws","torsoDraws","jacketDraws","armDraws","armoredDraws","firstPersonDraws","edgeTriangles","jacketEdgeDraws","hatEdgeDraws","armEdgeDraws")
def check(condition,message):
    if not condition:
        raise ValueError(message)
def verify(evidence=EVIDENCE,expected=None):
    result=json.loads((evidence/"result.json").read_text())
    check(result.get("status")=="passed" and result.get("source_commit")==expected,"Wrong source or unsuccessful client")
    phase=result.get("phase2_appearance",{})
    check(phase.get("loaded_mods")==dict.fromkeys(("epicfight","wom","parcool","epicparcool"),True),"Combined native dependencies not loaded")
    check(phase.get("project_source")=="original synthetic PNG in Studio v2 format","CI must use the original synthetic fixture")
    shape=phase.get("project_settings",{})
    check(shape=={"enabled":True,"layers":True,"connectedLayers":True,"chestProjection":.85,"chestWidth":1.0,
        "chestHeight":7.85,"waistContour":.06,"hipWidth":1.075,"shoulderWidth":1.025,"limbTaper":.12,"layerGap":.08,"clothShell":.14},"Incorrect imported project settings")
    check(phase.get("body_settings_after_rejoin")==shape and phase.get("fresh_texture_after_rejoin") is True,"Shape not preserved through actual reconnect")
    check(phase.get("invalid_import_preserved_selection") is True and phase.get("account_fallback_restored") is True,"Import/reset regression")
    walk=phase.get("shaped_walk",{})
    jump=phase.get("shaped_jump",{})
    check(walk.get("blocks",0)>.6 and walk.get("native_torso_frames",0)>0 and walk.get("mode")=="VANILLA","Ordinary walking not established")
    check(jump.get("height_delta",0)>.12 and jump.get("native_torso_frames",0)>0,"Jump not established")
    for weapon in ("agony","moonless"):
        mapped=phase.get("native_"+weapon+"_mapped",[])
        check(mapped and phase.get("native_"+weapon+"_server_animation") in mapped and phase.get("native_"+weapon+"_client_animation") in mapped,"Native weapon combo not observed: "+weapon)
    for name,(res,model,view) in CASES.items():
        entry=phase.get(name,{})
        check((entry.get("resolution"),entry.get("model"),entry.get("camera"))==(res,model,view),"Wrong resolution/model/camera: "+name)
        check(entry.get("file")==name+".png","Unexpected screenshot filename")
        data=(evidence/entry["file"]).read_bytes()
        check(len(data)>1000 and data[:8]==b"\x89PNG\r\n\x1a\n","Missing actual PNG")
        check(hashlib.sha256(data).hexdigest()==entry.get("sha256"),"Screenshot checksum mismatch")
        width,height=struct.unpack(">II",data[16:24])
        check(width>=640 and height>=360,"Screenshot too small")
        check(entry.get("decoded_rgba_bytes")==res*res*4 and entry.get("frame_samples",0)>=2,"Missing frame/memory measurement")
        for k in ("import_ms","frame_mean_ms","frame_p95_ms"):
            value=entry.get(k)
            check(type(value) in (int,float) and math.isfinite(value) and value>=0,"Invalid "+k)
        if name=="phase2_flat_front":
            check(entry.get("contour_enabled") is False,"Flat comparison is not disabled")
        if name.startswith("phase2_shaped") or name in ("phase2_rejoined","phase2_agony","phase2_moonless"):
            before=phase.get(name+"_native_mesh_before",{})
            after=phase.get(name+"_native_mesh",{})
            check(all(type(before.get(k)) is int and type(after.get(k)) is int and 0<=before[k]<=after[k] for k in COUNTERS),"Missing native draw counters")
            check(after["draws"]>before["draws"] and after.get("lastVertices",0)>0,"No native geometry submitted")
            if name in ("phase2_shaped_third","phase2_shaped_front","phase2_rejoined","phase2_agony","phase2_moonless"):
                check(after["torsoDraws"]>before["torsoDraws"] and after["jacketDraws"]>before["jacketDraws"] and after["jacketEdgeDraws"]>before["jacketEdgeDraws"] and after["edgeTriangles"]>before["edgeTriangles"],"No shaped torso/clothing/edge draw")
            elif name=="phase2_shaped_first":
                check(after["firstPersonDraws"]>before["firstPersonDraws"] and after["armDraws"]>before["armDraws"] and after["armEdgeDraws"]>before["armEdgeDraws"],"No first-person native arm/edge draw")
            else:
                check(after["armoredDraws"]>before["armoredDraws"] and after["torsoDraws"]==before["torsoDraws"] and after["jacketEdgeDraws"]==before["jacketEdgeDraws"] and after["armEdgeDraws"]==before["armEdgeDraws"],"Armor-covered contour/edges were not suppressed")
    verify_parkour(result,evidence)
    verify_live_defense(result,evidence)
    print("Verified source-matched Studio import, native contour submissions, first/third person, armor fallback, fresh saved texture/shape and native traversal.")
    return phase

def verify_parkour(result,evidence):
    p=result.get("phase2_parkour",{})
    binding=p.get("crawl_binding",{})
    check(binding.get("unused_before_rebind") is True and binding.get("mapping")=="key.parcool.Crawl"
        and binding.get("temporary")!=binding.get("original") and p.get("crawl_binding_restored") is True,
        "Native crawl remapping/restoration not proven")
    for case in ("fast_run","slide","crawl_under_roof","stairs"):
        row=p.get(case,{})
        check(row.get("file")=="phase2_parkour_"+case+".png","Wrong parkour framebuffer")
        path=evidence/row["file"]
        check(path.is_file() and not path.is_symlink(),"Missing or linked parkour framebuffer")
        data=path.read_bytes()
        check(len(data)>1000 and data[:8]==b"\x89PNG\r\n\x1a\n" and hashlib.sha256(data).hexdigest()==row.get("sha256"),
            "Parkour framebuffer checksum mismatch")
        width,height=struct.unpack(">II",data[16:24])
        check(width>=640 and height>=360,"Parkour screenshot too small")
        check(row.get("native_torso_draws_this_frame",0)>0,"No shaped geometry submitted during traversal")
        check(len(row.get("position",[]))==3 and all(type(x) in (int,float) and math.isfinite(x) for x in row["position"]),"Invalid native player position")
        check(row.get("camera")=="THIRD_PERSON_BACK","Unexpected traversal camera")
        s=p.get(case+"_server",{})
        if case in ("fast_run","slide"):
            check(row.get("action_active") is True and s.get("doing") is True and s.get("stage")==("RUN" if case=="fast_run" else "SLIDE"),"Action not observed on both sides: "+case)
            check(row.get("animation")=="epicparcool:biped/"+case,"Wrong bridge animation: "+case)
        elif case=="crawl_under_roof":
            check(row.get("action_active") is True and row.get("pose")=="SWIMMING" and 0<row.get("height",99)<1 and 3.35<row["position"][2]<6.65,"Client not crawling below roof")
            check(s.get("doing") is True and s.get("pose")=="SWIMMING" and 0<s.get("height",99)<1 and 3.35<s.get("z",99)<6.65,"Server did not retain crawl below roof after input release")
        else:
            check(row.get("action_active") is False and row["position"][1]>=81.9 and s.get("y",0)>=81.9
                and s.get("z",0)>4 and p.get("stairs_height_delta",0)>=.9,"Ordinary stair climb not observed")
    exit=p.get("crawl_exit_server",{})
    check(exit.get("doing") is False and exit.get("pose")=="STANDING" and exit.get("z",0)>7.35,
        "Server crawl exit did not recover standing")
    check(3.35<p.get("crawl_released_under_roof",{}).get("z",0)<6.65,"Crawl input was not released under roof")

def verify_live_defense(result,evidence):
    data=result.get("phase2_live_defense",{})
    binding=data.get("bindings",{})
    check(binding.get("distinct_unused") is True and data.get("bindings_restored") is True
        and binding.get("guard_temporary")!=binding.get("dodge_temporary"),"Native live defense bindings missing or not restored")
    for name,view in (("guard","THIRD_PERSON_FRONT"),("parry","FIRST_PERSON"),("rear","THIRD_PERSON_FRONT"),("dodge","THIRD_PERSON_FRONT")):
        row=data.get(name,{})
        s=row.get("server",{})
        check(s.get("stage")==name.upper() and row.get("camera")==view and row.get("native_draws_this_frame",0)>0,"Missing live defense rendered state")
        file=evidence/("phase2_live_"+name+".png")
        check(row.get("file")==file.name and file.is_file() and not file.is_symlink(),"Missing live defense screenshot")
        image=file.read_bytes()
        check(len(image)>1000 and image[:8]==b"\x89PNG\r\n\x1a\n" and hashlib.sha256(image).hexdigest()==row.get("sha256"),"Bad live defense screenshot")
        check(abs(row.get("client_health",-999)-s.get("healthAfter",999))<.01,"Client health does not match actual server result")
        if name=="rear":
            incoming=s.get("incoming",{})
            check(incoming.get("result")=="SUCCESS" and incoming.get("canceled") is False and s.get("hurtReturned") is True
                and s.get("healthAfter",999)<s.get("healthBefore",0),"Rear hit not applied in actual health pipeline")
        else:
            check(s.get("animation") and row.get("client_animation")==s["animation"] and s.get("staminaAfter",999)<s.get("staminaBefore",0),
                "Native defense animation/cost not observed")
            if name in ("guard","parry"):
                incoming=s.get("incoming",{})
                check(incoming.get("result")=="BLOCKED" and incoming.get("canceled") is True and incoming.get("parried")== (name=="parry")
                    and s.get("hurtReturned") is False and s.get("healthBefore")==s.get("healthAfter"),"Actual logged-in guard/parry health result missing")

if __name__=="__main__":
    verify(expected=os.environ.get("GITHUB_SHA","local"))
