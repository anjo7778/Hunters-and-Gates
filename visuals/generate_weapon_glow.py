#!/usr/bin/env python3
"""Standalone optional fullbright sword accents using the NeoForge 1.21.1 model loader.

The two layers use the original equipment pilot sword art; no copied donor
assets, gameplay data, shaders or Java renderer. Only three vanilla item
model addresses are overridden, in all normal item display contexts.
"""
import argparse
import hashlib
from pathlib import Path

import generate_equipment_pilot as gear
from generate_city_packs import png, metadata, json_bytes, write_zip, preview

PACK="HG-Weapon-Glow-Pilot.zip"
GLOW={"iron":(156,212,255),"diamond":(128,255,226),"netherite":(255,91,104)}
PREFIX="assets/huntersgates/textures/item/equipment/pilot/"


def model_path(material):
    return "assets/minecraft/models/item/"+material+"_sword.json"


def texture_path(material,layer):
    return PREFIX+material+"_sword_"+layer+".png"


def mask_pixel(material,x,y):
    palette=gear.MATERIALS[material]
    return GLOW[material]+(255,) if gear.sword_pixel(palette,x,y)==gear.rgba(palette[2]) else gear.TRANSPARENT


def model(material):
    return {"loader":"neoforge:item_layers","parent":"minecraft:item/handheld",
            "textures":{"layer0":"huntersgates:item/equipment/pilot/"+material+"_sword_base",
                        "layer1":"huntersgates:item/equipment/pilot/"+material+"_sword_glow"},
            "render_types":{"minecraft:cutout":[0,1]},
            "neoforge_data":{"layers":{"1":{"block_light":15,"sky_light":15,"ambient_occlusion":False}}}}


def catalog():
    files={};gallery=[]
    for material,palette in gear.MATERIALS.items():
        base=png([[gear.sword_pixel(palette,x,y) for x in range(64)] for y in range(64)])
        glow=png([[mask_pixel(material,x,y) for x in range(64)] for y in range(64)])
        files[texture_path(material,"base")]=base
        files[texture_path(material,"glow")]=glow
        files[model_path(material)]=json_bytes(model(material))
        gallery.extend([(material.title(),"ordinary layer",material.title()+" sword material",base),
                        (material.title(),"fullbright layer",material.title()+" sword engraving",glow)])
    files["pack.mcmeta"]=metadata("HG Weapon Glow Pilot","Optional NeoForge 1.21.1 fullbright sword artwork")
    files["pack.png"]=files[texture_path("netherite","base")]
    return files,gallery


def build(output):
    output=Path(output);output.mkdir(parents=True,exist_ok=True)
    files,gallery=catalog()
    write_zip(output/PACK,files)
    digest=lambda b:hashlib.sha256(b).hexdigest()
    manifest={"schema":1,"minecraft":"1.21.1","pack_format":34,"optional":True,
              "default_enabled":False,"scope":"experimental, outside managed bundle",
              "requires":["NeoForge 21.1.x native item_layers loader"],
              "pack":{"filename":PACK,"sha256":digest((output/PACK).read_bytes())},
              "resources":{p:{"sha256":digest(files[p]),"size":len(files[p])}
                           for p in sorted(files) if p.startswith("assets/")}}
    (output/"weapon-glow-manifest.json").write_bytes(json_bytes(manifest))
    html=preview(gallery).decode().replace("City materials","Weapon glow").replace(
        "City material library","Weapon glow — separate ordinary and luminous layers").replace(
        "Original 64px repeating textures. These are actual generated texture swatches, not Minecraft screenshots.",
        "Original 64x64 sword textures and matching cutout glow masks.").replace(
        "Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
        "Native NeoForge item layers preserve the handheld transform and apply fullbright only to engraving pixels.").replace(
        "background-size:74px 74px","background-size:contain;background-repeat:no-repeat;background-position:center")
    (output/"weapon-glow-gallery.html").write_text(html,encoding="utf-8",newline="\n")
    return manifest


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",type=Path,required=True)
    args=parser.parse_args()
    build(args.output)
