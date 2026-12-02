"""Verify source-matched Phase 2 mesh evidence independently of general client smoke.

This proves submitted weighted geometry, settings reload, real framebuffer hashes,
and loaded dependency identities; it does not certify human visual acceptance.
"""
from pathlib import Path
import argparse
import base64
import binascii
import os
import json
import hashlib
import struct
import math
import re
import subprocess
from verify_phase2_controls import verify_controls
from verify_phase2_render_budget import verify_render_budget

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
    "phase2_agony_chain":(1024,"slim","THIRD_PERSON_FRONT"),
    "phase2_moonless_chain":(1024,"slim","THIRD_PERSON_FRONT"),
    "phase2_agony_innate":(1024,"slim","THIRD_PERSON_FRONT"),
    "phase2_moonless_innate":(1024,"slim","THIRD_PERSON_FRONT"),
    "phase2_shaped_first":(1024,"slim","FIRST_PERSON"),
    "phase2_shaped_armor":(1024,"slim","THIRD_PERSON_BACK"),
    "phase2_rejoined":(1024,"slim","THIRD_PERSON_BACK"),
}
COUNTERS=("draws","torsoDraws","jacketDraws","armDraws","armoredDraws","firstPersonDraws","edgeTriangles","jacketEdgeDraws","hatEdgeDraws","armEdgeDraws")
SYNTHETIC_SOURCE="original synthetic PNG in Studio v2 format"
LOCAL_SOURCE="local user fixture"
SYNTHETIC_SETTINGS={"enabled":True,"layers":True,"connectedLayers":True,"chestProjection":.85,"chestWidth":1.0,
    "chestHeight":7.85,"waistContour":.06,"hipWidth":1.075,"shoulderWidth":1.025,"limbTaper":.12,"layerGap":.08,"clothShell":.14}
PROJECT_CASES=frozenset(CASES)-{"phase2_64_classic","phase2_1024_slim_third","phase2_1024_slim_first","phase2_8192_slim_third"}
BODY_NUMBERS={
    "chestProjection":(.85,0,1.8),"chestWidth":(1.0,.75,1.25),"chestHeight":(7.8,6.75,8.75),
    "waistContour":(.06,0,.18),"hipWidth":(1.075,.85,1.35),"shoulderWidth":(1.025,.85,1.35),
    "limbTaper":(.12,0,.35),"layerGap":(.08,.02,.35),"clothShell":(.14,.02,.45),
}
def check(condition,message):
    if not condition:
        raise ValueError(message)

def require_local_environment():
    # Match the native probe: even an empty or "false" CI marker is forbidden.
    check(not any(key in os.environ for key in ("CI","GITHUB_ACTIONS")),
          "Private appearance verification is permitted only outside CI")

def local_profile_from_environment():
    require_local_environment()
    value=os.environ.get("HG_PHASE2_APPEARANCE_PROJECT","")
    check(bool(value.strip()),"Local mode requires the same HG_PHASE2_APPEARANCE_PROJECT used by the native test")
    return Path(value)

def local_source_commit(explicit=None):
    """Use a specified exact source, or a clean checkout; never the generic 'local' label."""
    require_local_environment()
    source=explicit or os.environ.get("GITHUB_SHA")
    if source is None:
        try:
            status=subprocess.run(["git","status","--porcelain"],cwd=ROOT,capture_output=True,text=True,check=True)
            check(not status.stdout,"Local evidence needs an explicit source commit when the checkout has changes")
            source=subprocess.run(["git","rev-parse","--verify","HEAD"],cwd=ROOT,capture_output=True,text=True,check=True).stdout.strip()
        except (OSError,subprocess.SubprocessError):
            raise ValueError("Could not identify the exact local test source") from None
    check(type(source) is str and re.fullmatch(r"[0-9a-f]{40}",source),"Local evidence requires an exact 40-character source commit")
    return source

def read_local_profile(path):
    """Read only bounded Studio v2 input; return hashes/accepted fields, never art or a path."""
    require_local_environment()
    try:
        path=Path(path)
        check(path.is_file() and path.suffix.lower()==".json","Select a local Studio v2 JSON project")
        with path.open("rb") as stream:
            raw=stream.read(100*1024*1024+1)
        check(len(raw)<=100*1024*1024,"Local appearance project exceeds 100 MiB")
        root=json.loads(raw.decode("utf-8"))
        check(type(root) is dict,"Invalid local appearance project")
        def primitive(obj,name,fallback):
            value=obj.get(name,fallback)
            check(type(value) in (str,int,float),"Invalid local appearance field: "+name)
            return str(value)
        def flag(obj,name,fallback):
            value=obj.get(name,fallback)
            check(type(value) is bool,"Invalid local appearance flag: "+name)
            return value
        check(primitive(root,"schema","")=="hd-skin-studio" and primitive(root,"version","")=="2",
              "Expected a local HD Skin Studio v2 project")
        settings=root.get("settings")
        check(type(settings) is dict,"Missing local appearance settings")
        model=primitive(settings,"body","classic")
        check(model in ("classic","slim"),"Unknown local appearance arm model")
        shape={"enabled":flag(settings,"bodyContour",False) or
                (primitive(root,"mode","")=="cinematic" and not flag(settings,"artworkFirst",False)),
               "layers":flag(settings,"layers",True),"connectedLayers":flag(settings,"connectedLayers",True)}
        for key,(default,lo,hi) in BODY_NUMBERS.items():
            try:
                value=float(primitive(settings,key,default))
            except ValueError:
                raise ValueError("Invalid local appearance value: "+key) from None
            check(math.isfinite(value) and lo<=value<=hi,"Invalid local appearance value: "+key)
            shape[key]=value
        check(shape["enabled"] and shape["layers"] and shape["connectedLayers"],
              "Local native fixture requires contour and connected clothing layers; native alpha-edge checks remain required")
        data=primitive(root,"sourcePNG","")
        prefix="data:image/png;base64,"
        check(data.startswith(prefix) and len(data)-len(prefix)<=4*((64*1024*1024+2)//3),
              "Missing or oversized local embedded PNG")
        payload=data[len(prefix):]
        png=base64.b64decode(payload+"="*((-len(payload))%4),validate=True)
        check(33<=len(png)<=64*1024*1024 and png[:16]==b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR",
              "Invalid local embedded PNG header")
        width,height=struct.unpack(">II",png[16:24])
        check(width==height and 64<=width<=8192 and width&(width-1)==0,"Invalid local UV texture dimensions")
        identity={"source_mode":"local","project_sha256":hashlib.sha256(raw).hexdigest(),
                  "png_sha256":hashlib.sha256(png).hexdigest(),"project_bytes":len(raw),"png_bytes":len(png),
                  "resolution":width,"model":model}
        return identity,shape
    except (OSError,UnicodeError,json.JSONDecodeError,binascii.Error,OverflowError,TypeError):
        # Exceptions from local IO and decoders can contain filenames or private
        # content. Do not echo them, chain them or include them in a receipt.
        raise ValueError("Could not read the selected local Studio v2 appearance project") from None

def same_body_settings(actual,expected):
    if type(actual) is not dict or actual.keys()!=expected.keys():
        return False
    return all(type(actual[key]) is bool and actual[key] is value if type(value) is bool
               else type(actual[key]) in (int,float) and math.isfinite(actual[key]) and actual[key]==value
               for key,value in expected.items())

def project_cases(phase,local_profile=None):
    """Select explicit local expectations without weakening the default CI fixture."""
    cases=dict(CASES)
    if local_profile is None:
        check(phase.get("project_source")==SYNTHETIC_SOURCE,"CI must use the original synthetic fixture")
        shape=SYNTHETIC_SETTINGS
        identity=phase.get("project_identity")
        if identity is not None:
            check(type(identity) is dict and identity.get("source_mode")=="synthetic"
                  and identity.get("resolution")==1024 and identity.get("model")=="slim",
                  "Synthetic evidence contains a different project source mode/model/resolution")
    else:
        identity,shape=read_local_profile(local_profile)
        check(phase.get("project_source")==LOCAL_SOURCE,"Local verification requires an explicitly recorded local fixture")
        check(phase.get("project_identity")==identity,"Local evidence does not identify the exact selected project and embedded PNG")
        for name in PROJECT_CASES:
            cases[name]=(identity["resolution"],identity["model"],cases[name][2])
        check(phase.get("model_after_rejoin")==identity["model"]
              and phase.get("resolution_after_rejoin")==identity["resolution"]
              and phase.get("png_sha256_after_rejoin")==identity["png_sha256"],
              "Selected local texture/model identity did not survive actual reconnect")
    check(same_body_settings(phase.get("project_settings"),shape),"Incorrect imported project settings")
    return cases,shape

def verify(evidence=EVIDENCE,expected=None,local_profile=None):
    if local_profile is not None:
        require_local_environment()
        check(type(expected) is str and re.fullmatch(r"[0-9a-f]{40}",expected),"Local evidence requires an exact 40-character source commit")
    result=json.loads((evidence/"result.json").read_text())
    check(result.get("status")=="passed" and result.get("source_commit")==expected,"Wrong source or unsuccessful client")
    phase=result.get("phase2_appearance",{})
    check(phase.get("loaded_mods")==dict.fromkeys(("epicfight","wom","parcool","epicparcool"),True),"Combined native dependencies not loaded")
    cases,shape=project_cases(phase,local_profile)
    check(same_body_settings(phase.get("body_settings_after_rejoin"),shape) and phase.get("fresh_texture_after_rejoin") is True,"Shape not preserved through actual reconnect")
    check(phase.get("invalid_import_preserved_selection") is True and phase.get("account_fallback_restored") is True,"Import/reset regression")
    walk=phase.get("shaped_walk",{})
    jump=phase.get("shaped_jump",{})
    check(walk.get("blocks",0)>.6 and walk.get("native_torso_frames",0)>0 and walk.get("mode")=="VANILLA","Ordinary walking not established")
    check(jump.get("height_delta",0)>.12 and jump.get("native_torso_frames",0)>0,"Jump not established")
    for weapon in ("agony","moonless"):
        mapped=phase.get("native_"+weapon+"_mapped",[])
        check(mapped and phase.get("native_"+weapon+"_server_animation") in mapped and phase.get("native_"+weapon+"_client_animation") in mapped,"Native weapon combo not observed: "+weapon)
        neutral=phase.get("native_"+weapon+"_neutral_mapping",[])
        check(len(neutral)==(4 if weapon=="agony" else 3) and len(set(neutral))==len(neutral) and set(neutral).issubset(mapped),"Incomplete native neutral mapping")
        check(phase.get("native_"+weapon+"_chain_server")==neutral and phase.get("native_"+weapon+"_chain_client")==neutral,"Native neutral combo sequence not observed on both sides")
        innate=phase.get("native_"+weapon+"_innate_mapping",{})
        check(innate.get("skill") and innate.get("resource") and innate.get("activation") and innate.get("class"),"Native innate slot mapping not observed")
        paid=phase.get("native_"+weapon+"_innate_execution",{})
        check(paid.get("skill")==innate.get("skill") and paid.get("animation","").startswith("wom:") and paid.get("animation") not in mapped and phase.get("native_"+weapon+"_innate_client")==paid.get("animation"),"Native innate execution not synchronized")
        check(paid.get("fixture_charge") is True and paid.get("stack_before")==1 and (paid.get("stack_after",999)<paid["stack_before"] or paid.get("stamina_after",999)<paid.get("stamina_before",0)-.01),"Native innate cost not paid")
    for name,(res,model,view) in cases.items():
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
        if name.startswith("phase2_shaped") or name in ("phase2_rejoined","phase2_agony","phase2_moonless","phase2_agony_chain","phase2_moonless_chain","phase2_agony_innate","phase2_moonless_innate"):
            before=phase.get(name+"_native_mesh_before",{})
            after=phase.get(name+"_native_mesh",{})
            check(all(type(before.get(k)) is int and type(after.get(k)) is int and 0<=before[k]<=after[k] for k in COUNTERS),"Missing native draw counters")
            check(after["draws"]>before["draws"] and after.get("lastVertices",0)>0,"No native geometry submitted")
            if name in ("phase2_shaped_third","phase2_shaped_front","phase2_rejoined","phase2_agony","phase2_moonless","phase2_agony_chain","phase2_moonless_chain","phase2_agony_innate","phase2_moonless_innate"):
                check(after["torsoDraws"]>before["torsoDraws"] and after["jacketDraws"]>before["jacketDraws"] and after["jacketEdgeDraws"]>before["jacketEdgeDraws"] and after["edgeTriangles"]>before["edgeTriangles"],"No shaped torso/clothing/edge draw")
            elif name=="phase2_shaped_first":
                check(after["firstPersonDraws"]>before["firstPersonDraws"] and after["armDraws"]>before["armDraws"] and after["armEdgeDraws"]>before["armEdgeDraws"],"No first-person native arm/edge draw")
            else:
                check(after["armoredDraws"]>before["armoredDraws"] and after["torsoDraws"]==before["torsoDraws"] and after["jacketEdgeDraws"]==before["jacketEdgeDraws"] and after["armEdgeDraws"]==before["armEdgeDraws"],"Armor-covered contour/edges were not suppressed")
    verify_parkour(result,evidence)
    verify_camera(result,evidence)
    verify_live_defense(result,evidence)
    verify_hand_lifecycle(result,evidence)
    verify_controls(result,evidence)
    verify_render_budget(result,evidence)
    print("Verified source-matched Studio import, native contour submissions, first/third person, armor fallback, fresh saved texture/shape and native traversal.")
    return phase

def verify_parkour(result,evidence):
    p=result.get("phase2_parkour",{})
    binding=p.get("crawl_binding",{})
    check(binding.get("unused_before_rebind") is True and binding.get("mapping")=="key.parcool.Crawl"
        and binding.get("temporary")!=binding.get("original") and p.get("crawl_binding_restored") is True,
        "Native crawl remapping/restoration not proven")
    for case in ("fast_run","slide","crawl_under_roof","stairs","vault"):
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
        elif case=="vault":
            check(row.get("action_active") is True and s.get("doing") is True and s.get("stage")=="VAULT" and row.get("animation","").startswith("epicparcool:biped/vault_"),"Native vault action/bridge not established")
            exit=p.get("vault_exit_server",{})
            check(exit.get("doing") is False and exit.get("z",0)>9.3 and p.get("vault_height_delta",0)>=.8,"Native vault did not cross obstacle")
        else:
            check(row.get("action_active") is False and row["position"][1]>=81.9 and s.get("y",0)>=81.9
                and s.get("z",0)>4 and p.get("stairs_height_delta",0)>=.9,"Ordinary stair climb not observed")
    exit=p.get("crawl_exit_server",{})
    check(exit.get("doing") is False and exit.get("pose")=="STANDING" and exit.get("z",0)>7.35,
        "Server crawl exit did not recover standing")
    check(3.35<p.get("crawl_released_under_roof",{}).get("z",0)<6.65,"Crawl input was not released under roof")

def verify_camera(result,evidence):
    p=result.get("phase2_camera",{})
    for name,mode in (("camera_open","THIRD_PERSON_BACK"),("camera_wall","THIRD_PERSON_BACK"),("camera_first","FIRST_PERSON")):
        row=p.get(name,{})
        check(row.get("camera")==mode and row.get("outside_wall") is True and row.get("native_draws_this_frame",0)>0,"Camera/shape evidence missing")
        path=evidence/("phase2_"+name+".png")
        check(path.is_file() and not path.is_symlink() and row.get("file")==path.name,"Camera framebuffer missing")
        image=path.read_bytes()
        check(image[:8]==b"\x89PNG\r\n\x1a\n" and hashlib.sha256(image).hexdigest()==row.get("sha256"),"Camera framebuffer checksum mismatch")
    check(p["camera_open"]["eye_distance"]>=2.5 and .1<=p["camera_wall"]["eye_distance"]<p["camera_open"]["eye_distance"]-.5,
        "Third person obstruction did not bring camera inward")
    check(p["camera_first"]["eye_distance"]<=.5,"First-person camera displaced from eyes")
    turn=p.get("turn",{})
    check(abs((turn.get("after",0)-turn.get("before",0)+180)%360-180)>=80,"Native player turn not observed")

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

def verify_hand_lifecycle(result,evidence):
    phase=result.get("phase2_hand_lifecycle",{})
    binding=phase.get("swap_binding",{})
    check(binding.get("unused_before_rebind") is True and binding.get("original")!=binding.get("temporary")
        and phase.get("swap_binding_restored") is True,"Missing native offhand binding restoration")
    check(phase.get("client_mainhand")==phase.get("server_mainhand")=="MAIN_HAND"
        and phase.get("client_offhand")==phase.get("server_offhand")=="OFF_HAND","Native primary hand transition not observed")
    for name,hand,camera in (("offhand","OFF_HAND","FIRST_PERSON"),("interrupt","MAIN_HAND","THIRD_PERSON_FRONT"),("recovery","MAIN_HAND","THIRD_PERSON_FRONT")):
        row=phase.get(name,{})
        check(row.get("primary_hand")==hand and row.get("camera")==camera and row.get("native_draws_this_frame",0)>0,"Native hand render evidence absent")
        path=evidence/("phase2_hands_"+name+".png")
        check(path.is_file() and not path.is_symlink() and row.get("file")==path.name,"Native hand screenshot missing")
        data=path.read_bytes()
        check(len(data)>1000 and data[:8]==b"\x89PNG\r\n\x1a\n" and hashlib.sha256(data).hexdigest()==row.get("sha256"),"Native hand screenshot checksum mismatch")
        check(row.get("client_animation") and row["client_animation"]==row.get("server_animation"),"Native hand animation mismatch")
        mapped=phase.get(name+"_mapped",[])
        if name=="interrupt":
            check(row.get("interrupted_attack") in mapped and row["client_animation"]!=row["interrupted_attack"]
                and row.get("native_hurt") is True and row.get("health_after",999)<row.get("health_before",0)
                and abs(row.get("client_health",-999)-row["health_after"])<.01,"Actual native damage interruption not established")
        else:
            check(row["client_animation"] in mapped,"Native hand attack not mapped")
        
if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--local-profile",action="store_true",
                        help="Verify the exact HG_PHASE2_APPEARANCE_PROJECT selected by a local native run; forbidden in CI")
    parser.add_argument("--expected-source",help="Exact tested Git commit; local mode otherwise uses GITHUB_SHA or a clean checkout")
    args=parser.parse_args()
    try:
        verify(expected=local_source_commit(args.expected_source) if args.local_profile else
               args.expected_source or os.environ.get("GITHUB_SHA","local"),
               local_profile=local_profile_from_environment() if args.local_profile else None)
    except (ValueError,OSError,KeyError,TypeError) as exc:
        # No private file path or decoder content is written to stdout/stderr.
        if args.local_profile and isinstance(exc,OSError):
            parser.error("Missing or unreadable local native evidence")
        parser.error(str(exc))
