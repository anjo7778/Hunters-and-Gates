#!/usr/bin/env python3
"""Optional original Epic Fight sword trails, using only native item skins."""
import argparse
import hashlib
import json
import math
import zipfile
from pathlib import Path
from generate_city_packs import png, clamp, metadata, json_bytes, write_zip, preview
from generate_combat_compat_packs import PINS, verified_mods
from generate_slr_compat_pack import verify_pin

ROOT=Path(__file__).resolve().parents[1]
PACK="HG-EpicFight-Weapon-Trails.zip"
PIN=PINS["epicfight"]
PALETTES={"iron":[156,212,255],"diamond":[128,255,226],"netherite":[255,91,104]}
FIELDS={"color","begin_pos","end_pos","lifetime","interpolations","texture_path","particle_type"}


def skin_path(m):return "assets/minecraft/item_skins/"+m+"_sword.json"
def texture_path(m):return "assets/huntersgates/textures/particle/weapon_trails/"+m+".png"
def texture_id(m):return "huntersgates:"+texture_path(m).split("/",2)[2]


def original_specs(archive):
    names=archive.namelist();result={}
    for m in PALETTES:
        path=skin_path(m)
        if names.count(path)!=1 or any(n.lower()==path.lower() and n!=path for n in names):
            raise ValueError("Missing or ambiguous native sword skin "+path)
        info=archive.getinfo(path)
        if not 0<info.file_size<16384:raise ValueError("Oversized native item skin")
        raw=archive.read(info);source=json.loads(raw)
        if not isinstance(source,dict) or set(source)!={"trail"} or not isinstance(source["trail"],dict):
            raise ValueError("Unreviewed item skin fields")
        t=source["trail"]
        if set(t)!=FIELDS or t["begin_pos"]!=[0.0,0.1,-0.1] or t["end_pos"]!=[0.0,-0.05,-0.95]:
            raise ValueError("Unreviewed native trail anchors")
        if t["lifetime"]!=4 or t["interpolations"]!=5 or t["particle_type"]!="epicfight:swing_trail" or t["texture_path"]!="epicfight:textures/particle/swing_trail.png":
            raise ValueError("Unreviewed native trail timing or particle")
        if not isinstance(t["color"],list) or len(t["color"])!=3 or any(type(v) is not int or not 0<=v<=255 for v in t["color"]):
            raise ValueError("Invalid native color")
        result[m]={"original_sha256":hashlib.sha256(raw).hexdigest(),"native":t}
    return result


def mask_pixel(m,x,y):
    # U is old->new; V is tip->base. Preserve native ribbon geometry.
    u=(x+.5)/128;v=(y+.5)/64
    fade=max(0,math.sin(math.pi*min(1,u*1.04)))**.55*min(1,u*5)
    tip=min(1,v*32);root=max(0,min(1,(1-v)*5.2))
    ridge=math.exp(-((v-.13)/.085)**2)
    body=math.exp(-((v-.38)/.34)**2)
    if m=="iron":
        amount=.25*body+.72*ridge;lum=160+95*ridge
    elif m=="diamond":
        split=math.exp(-((v-.34-.055*math.sin(u*18))/.055)**2)
        amount=.22*body+.69*ridge+.23*split;lum=150+105*max(ridge,split)
    elif m=="netherite":
        fracture=math.exp(-((v-.40-.10*math.sin(u*33)-.025*math.sin(u*81))/.045)**2)
        amount=.20*body+.74*ridge+.26*fracture;lum=105+150*max(ridge,fracture)
    else:raise ValueError("Unknown material")
    a=clamp(255*fade*tip*root*min(1,amount));c=clamp(lum)
    return (c,c,c,a) if a>=3 else (0,0,0,0)


def catalog(specs):
    if set(specs)!=set(PALETTES):raise ValueError("Incomplete native sword skins")
    files={"pack.mcmeta":metadata("HG Epic Fight Weapon Trails","Optional original blade trails for iron, diamond and netherite swords")}
    gallery=[]
    for m,rgb in PALETTES.items():
        t=dict(specs[m]["native"])
        t.update(color=rgb,texture_path=texture_id(m),block_light=15,sky_light=15)
        files[skin_path(m)]=json_bytes({"trail":t})
        data=png([[mask_pixel(m,x,y) for x in range(128)] for y in range(64)])
        files[texture_path(m)]=data
        gallery.append((m.title(),"neutral mask",m.title()+" animated trail",data))
    files["pack.png"]=png([[mask_pixel("netherite",x+32,y) for x in range(64)] for y in range(64)])
    return files,gallery


def load_pinned(root):
    actual=verified_mods(root)[PIN["project_id"]]
    if any(actual[k]!=PIN[k] for k in ("filename","size","sha256")):
        raise ValueError("Epic Fight pin changed; review item skin ABI")
    jar=root/"addon/.runtime-libs"/PIN["filename"]
    verify_pin(jar,PIN["size"],PIN["sha256"])
    with zipfile.ZipFile(jar) as archive:return original_specs(archive)


def build(root,output):
    specs=load_pinned(root);files,gallery=catalog(specs)
    output=Path(output);output.mkdir(parents=True,exist_ok=True)
    write_zip(output/PACK,files)
    digest=lambda b:hashlib.sha256(b).hexdigest()
    manifest={"schema":1,"minecraft":"1.21.1","pack_format":34,"optional":True,"default_enabled":False,
              "scope":"experimental Epic Fight native trails; outside managed bundle",
              "donor":{k:PIN[k] for k in ("project_id","filename","size","sha256")},
              "pack":{"filename":PACK,"sha256":digest((output/PACK).read_bytes())},
              "overrides":{skin_path(m):{"original_sha256":r["original_sha256"],
                    "replacement_sha256":digest(files[skin_path(m)])} for m,r in specs.items()},
              "original_masks":{texture_path(m):digest(files[texture_path(m)]) for m in PALETTES}}
    (output/"epic-trails-manifest.json").write_bytes(json_bytes(manifest))
    html=preview(gallery).decode().replace("City materials","Epic Fight trails").replace(
        "City material library","Epic Fight trails — original neutral masks").replace(
        "Original 64px repeating textures. These are actual generated texture swatches, not Minecraft screenshots.",
        "Original 128x64 ribbons, tinted by Epic Fight during native attacks.").replace(
        "Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
        "Native attack timing, joint poses and particle lifecycle remain unchanged.").replace(
        "background-size:74px 74px","background-size:contain;background-repeat:no-repeat;background-position:center")
    (output/"epic-trails-gallery.html").write_text(html,encoding="utf-8",newline="\n")
    return manifest


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",type=Path,required=True)
    args=parser.parse_args();build(ROOT,args.output)
