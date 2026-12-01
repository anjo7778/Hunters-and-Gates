#!/usr/bin/env python3
"""Inventory exact WoM artwork and author a conservative optional trail pilot.

Only existing, conventional item skins using Epic Fight's generic swing
particle and generic trail texture are eligible. No donor models, textures,
animations, custom particle types, weapon capabilities or code are shipped.
The report distinguishes archive evidence from actual renderer acceptance.
"""
import argparse
import hashlib
import json
import math
import re
import zipfile
from pathlib import Path

from generate_city_packs import png, clamp, metadata, json_bytes, write_zip, preview
from generate_combat_compat_packs import PINS, verified_mods
from generate_slr_compat_pack import verify_pin

ROOT=Path(__file__).resolve().parents[1]
PACK="HG-WoM-Weapon-Trails-Pilot.zip"
REPORT="wom-visual-audit.json"
SKIN=re.compile(r"assets/wom/item_skins/([a-z0-9_]+)\.json\Z")
ID=re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+\Z")
REQUIRED={"color","begin_pos","end_pos","lifetime","interpolations","texture_path","particle_type"}
OPTIONAL={"block_light","sky_light"}
GENERIC="epicfight:textures/particle/swing_trail.png"
PRIORITY=("satsujin","moonless","antitheus","ruine","agony","torment")
MAX_SKINS=128
MAX_PILOT=12


def digest(b):return hashlib.sha256(b).hexdigest()
def unique(pairs):
    obj={}
    for k,v in pairs:
        if k in obj:raise ValueError("Duplicate JSON field "+k)
        obj[k]=v
    return obj


def read_json(archive,path):
    info=archive.getinfo(path)
    if not 0<info.file_size<=65536:raise ValueError("Unreviewed JSON size")
    raw=archive.read(info)
    return raw,json.loads(raw,object_pairs_hook=unique,parse_constant=lambda s: (_ for _ in ()).throw(ValueError("Nonfinite JSON")))


def inventory(archive):
    names=archive.namelist()
    if len(names)>50000 or len(set(n.casefold() for n in names))!=len(names):
        raise ValueError("Unexpected or ambiguous donor archive")
    for n in names:
        if n.startswith("/") or "\\" in n or any(p in (".","..") for p in n.rstrip("/").split("/")):
            raise ValueError("Unsafe donor archive path")
    return set(names)


def valid_vector(value):
    return isinstance(value,list) and len(value)==3 and all(
        type(v) in (int,float) and math.isfinite(v) and abs(v)<=4 for v in value)


def rejection(obj,names,epic_names,stem):
    if not isinstance(obj,dict) or set(obj)!={"trail"} or not isinstance(obj["trail"],dict):
        return "custom or additional item skin fields"
    t=obj["trail"]
    if not REQUIRED.issubset(t) or set(t)-REQUIRED-OPTIONAL:
        return "unreviewed trail fields"
    if t["particle_type"]!="epicfight:swing_trail":
        return "custom particle behavior"
    if t["texture_path"]!=GENERIC:
        return "preserve weapon-specific trail texture"
    if "assets/epicfight/textures/particle/swing_trail.png" not in epic_names:
        return "generic native texture absent"
    if not valid_vector(t["begin_pos"]) or not valid_vector(t["end_pos"]):
        return "invalid or out-of-scope joint anchors"
    length=sum((a-b)**2 for a,b in zip(t["begin_pos"],t["end_pos"]))
    if not .0025<=length<=16:return "unreviewed blade length"
    if type(t["lifetime"]) is not int or not 1<=t["lifetime"]<=12:
        return "unreviewed trail lifetime"
    if type(t["interpolations"]) is not int or not 1<=t["interpolations"]<=16:
        return "unreviewed interpolation count"
    c=t["color"]
    if not isinstance(c,list) or len(c)!=3 or any(type(v) is not int or not 0<=v<=255 for v in c):
        return "unreviewed tint"
    for k in OPTIONAL&set(t):
        if type(t[k]) is not int or not 0<=t[k]<=15:return "invalid light channel"
    if "assets/wom/models/item/"+stem+".json" not in names:
        return "no matching conventional item model address"
    return None


def scan(wom,epic):
    names=inventory(wom);epic_names=inventory(epic)
    paths=sorted(n for n in names if n.startswith("assets/wom/item_skins/") and n.endswith(".json"))
    if len(paths)>MAX_SKINS:raise ValueError("Too many item skins for reviewed pilot")
    rows=[];accepted={}
    for path in paths:
        match=SKIN.fullmatch(path)
        if not match:
            rows.append({"path":path,"eligible":False,"reason":"nested or unusual item skin path"})
            continue
        stem=match.group(1)
        try:raw,obj=read_json(wom,path)
        except (ValueError,UnicodeError,TypeError,RecursionError):
            rows.append({"path":path,"eligible":False,"reason":"invalid or unreviewed skin JSON"})
            continue
        t=obj.get("trail") if isinstance(obj,dict) else None
        reason=rejection(obj,names,epic_names,stem)
        model="assets/wom/models/item/"+stem+".json"
        row={"path":path,"item_candidate":"wom:"+stem,"sha256":digest(raw),
             "item_model":model if model in names else None,
             "root_fields":sorted(obj) if isinstance(obj,dict) else [],
             "trail_fields":sorted(t) if isinstance(t,dict) else [],
             "eligible":reason is None,"reason":reason}
        if isinstance(t,dict):
            # Small technical summaries; never export the donor's animation
            # JSON, model geometry, art bytes or arbitrary unknown strings.
            for k in ("particle_type","texture_path"):
                v=t.get(k)
                if isinstance(v,str) and len(v)<=180 and ID.fullmatch(v):row[k]=v
            for k in ("begin_pos","end_pos"):
                if valid_vector(t.get(k)):row[k]=t[k]
            for k in ("lifetime","interpolations","block_light","sky_light"):
                v=t.get(k)
                if type(v) is int and -1<=v<=100:row[k]=v
        rows.append(row)
        if reason is None:accepted[stem]={"source":dict(t),"sha256":digest(raw),"path":path}

    categories={
        "item_models":lambda n:n.startswith("assets/wom/models/item/") and n.endswith(".json"),
        "weapon_skins":lambda n:n.startswith("assets/wom/item_skins/") and n.endswith(".json"),
        "item_textures":lambda n:n.startswith("assets/wom/textures/item/") and n.endswith(".png"),
        "armor_textures":lambda n:n.startswith("assets/wom/textures/") and "/armor/" in n and n.endswith(".png"),
        "particle_textures":lambda n:n.startswith("assets/wom/textures/particle/") and n.endswith(".png"),
        "animation_metadata":lambda n:n.startswith("assets/wom/") and "/animations/" in n and n.endswith(".json"),
    }
    counts={}
    for label,pred in categories.items():
        found=sorted(n for n in names if pred(n))
        counts[label]={"count":len(found),"paths":found[:300],"truncated":len(found)>300}
    ordered=sorted(accepted,key=lambda s:(PRIORITY.index(s) if s in PRIORITY else len(PRIORITY),s))
    chosen=ordered[:MAX_PILOT]
    return {"inventory":counts,"item_skins":rows,"eligible_items":ordered,
            "selected_items":chosen,"selection_limit":MAX_PILOT}, {s:accepted[s] for s in chosen}


def mask_pixel(style,x,y):
    # Neutral original art; existing native tint and minimum light stay intact.
    u=(x+.5)/128;v=(y+.5)/64
    taper=max(0,math.sin(math.pi*u))**.45*min(1,u*6)
    edge=min(1,v*35)*min(1,(1-v)*6)
    ridge=math.exp(-((v-.14)/.075)**2)
    body=math.exp(-((v-.34)/.28)**2)
    if style==0:inner=.18*math.exp(-((v-.35)/.035)**2)
    elif style==1:inner=.29*math.exp(-((v-.34-.055*math.sin(u*22))/.045)**2)
    else:inner=.27*math.exp(-((v-.39-.085*math.sin(u*39)-.02*math.sin(u*97))/.035)**2)
    a=clamp(255*taper*edge*min(1,.70*ridge+.23*body+inner))
    c=clamp(165+90*ridge)
    return (c,c,c,a) if a>=3 else (0,0,0,0)


def mask(style):
    if style not in (0,1,2):raise ValueError("Unknown original mask")
    return png([[mask_pixel(style,x,y) for x in range(128)] for y in range(64)])


def catalog(chosen):
    if not chosen or len(chosen)>MAX_PILOT:raise ValueError("No bounded eligible skin selection")
    files={"pack.mcmeta":metadata("HG Weapons of Miracles Trail Pilot",
              "Optional original art for reviewed generic native sword trails"),
           "pack.png":png([[mask_pixel(2,x+32,y) for x in range(64)] for y in range(64)])}
    gallery=[];records={}
    for i,(stem,spec) in enumerate(chosen.items()):
        if not re.fullmatch(r"[a-z0-9_]+",stem):raise ValueError("Invalid skin stem")
        style=i%3
        path="assets/huntersgates/textures/particle/wom_pilot/"+stem+".png"
        texture="huntersgates:"+path.split("/",2)[2]
        trail=dict(spec["source"]);trail["texture_path"]=texture
        skin="assets/wom/item_skins/"+stem+".json"
        files[skin]=json_bytes({"trail":trail})
        files[path]=mask(style)
        gallery.append((stem,"native tint retained",stem+" — original trail mask",files[path]))
        records[stem]={"item_candidate":"wom:"+stem,"skin":skin,"texture":path,
                       "original_skin_sha256":spec["sha256"],
                       "replacement_skin_sha256":digest(files[skin]),
                       "mask_sha256":digest(files[path]),
                       "changed_fields":["texture_path"],"native_acceptance":"pending"}
    return files,gallery,records


def pins(root):
    locks=verified_mods(root)
    paths={}
    for n in ("wom","epicfight"):
        pin=PINS[n];actual=locks[pin["project_id"]]
        if any(actual[k]!=pin[k] for k in ("filename","size","sha256")):
            raise ValueError("Pinned "+n+" version changed")
        path=root/"addon/.runtime-libs"/pin["filename"]
        verify_pin(path,pin["size"],pin["sha256"]);paths[n]=path
    return paths


def build(root,output):
    output=Path(output);output.mkdir(parents=True,exist_ok=True)
    locked=pins(root)
    with zipfile.ZipFile(locked["wom"]) as wom,zipfile.ZipFile(locked["epicfight"]) as epic:
        report,chosen=scan(wom,epic)
    report.update(schema=1,minecraft="1.21.1",
                  scope="archive audit and opt-in candidate only; not runtime compatibility",
                  donors={n:{k:PINS[n][k] for k in ("project_id","filename","size","sha256")}
                          for n in locked})
    target=output/PACK
    if target.exists():raise ValueError("Use a clean candidate output directory")
    if chosen:
        files,gallery,records=catalog(chosen)
        write_zip(target,files)
        report["candidate"]={"filename":PACK,"sha256":digest(target.read_bytes()),
              "default_enabled":False,"resources":len(files)-2,"skins":records}
        html=preview(gallery).decode().replace("City materials","WoM trails").replace(
            "City material library","Weapons of Miracles — original trail masks").replace(
            "Original 64px repeating textures. These are actual generated texture swatches, not Minecraft screenshots.",
            "Original 128x64 neutral artwork; native weapon tint remains unchanged.").replace(
            "Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
            "Archive compatibility only. Actual item registry, skin reload and attack rendering still need verification.").replace(
            "background-size:74px 74px","background-size:contain;background-repeat:no-repeat;background-position:center")
        (output/"wom-trail-gallery.html").write_text(html,encoding="utf-8",newline="\n")
    else:
        report["candidate"]=None
    (output/REPORT).write_bytes(json_bytes(report))
    return report


if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--output",type=Path,required=True)
    r=build(ROOT,p.parse_args().output)
    print("WoM item skins:",len(r["item_skins"]),"eligible:",len(r["eligible_items"]),
          "selected:",r["selected_items"])
