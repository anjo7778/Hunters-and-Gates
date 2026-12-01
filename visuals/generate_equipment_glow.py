#!/usr/bin/env python3
"""Optional fullbright armor-UV masks, authored from the original accent geometry.

Requires the separate HG-Equipment-Pilot.zip and the Hunters & Gates native
visual adapter. No material override, shaders, models or gameplay metadata.
"""
import argparse
import hashlib
from pathlib import Path

import generate_equipment_pilot as gear
from generate_city_packs import png, metadata, json_bytes, write_zip, preview

PACK="HG-Equipment-Glow-Pilot.zip"
GLOW={
    "iron":(156,212,255),
    "diamond":(128,255,226),
    "netherite":(255,91,104),
}
PREFIX="assets/huntersgates/textures/appearance/equipment/pilot/"


def mask_path(material,layer):
    return PREFIX+material+"_layer_"+str(layer)+".png"


def mask_pixel(material,layer,x,y):
    palette=gear.MATERIALS[material]
    # Only the exact authored accent pixels emit; no guessed material tier,
    # magic element, metal highlights, eye openings or transparent gaps.
    if gear.armor_pixel(palette,layer,x,y)==gear.rgba(palette[2]):
        return GLOW[material]+(255,)
    return gear.TRANSPARENT


def catalog():
    files={"pack.mcmeta":metadata("HG Equipment Glow Pilot",
           "Optional fullbright engravings; requires HG Equipment Pilot and native adapter")}
    gallery=[]
    for name in gear.MATERIALS:
        for layer in (1,2):
            data=png([[mask_pixel(name,layer,x,y) for x in range(128)] for y in range(64)])
            files[mask_path(name,layer)]=data
            gallery.append((name.title(),"layer "+str(layer),name.title()+" glow mask "+str(layer),data))
    files["pack.png"]=png([[mask_pixel("netherite",1,x+32,y) for x in range(64)] for y in range(64)])
    return files,gallery


def build(output):
    output=Path(output);output.mkdir(parents=True,exist_ok=True)
    files,gallery=catalog()
    write_zip(output/PACK,files)
    digest=lambda b:hashlib.sha256(b).hexdigest()
    manifest={"schema":1,"minecraft":"1.21.1","pack_format":34,"optional":True,
              "default_enabled":False,"requires":[gear.PACK,"Hunters & Gates native glow adapter"],
              "scope":"experimental cosmetic armor glow; outside managed bundle",
              "pack":{"filename":PACK,"sha256":digest((output/PACK).read_bytes())},
              "resources":{p:{"sha256":digest(files[p]),"size":len(files[p]),
                              "base_texture":gear.layer_path(material,layer)}
                           for material in gear.MATERIALS for layer in (1,2)
                           for p in [mask_path(material,layer)]}}
    (output/"equipment-glow-manifest.json").write_bytes(json_bytes(manifest))
    html=preview(gallery).decode().replace("City materials","Equipment glow").replace(
        "City material library","Equipment glow — UV mask library").replace(
        "Original 64px repeating textures. These are actual generated texture swatches, not Minecraft screenshots.",
        "Six 128x64 cutout glow masks aligned to the original worn armor UV sheets.").replace(
        "Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
        "Only engraved accents are fullbright. Native runtime and the base artwork pack are required.").replace(
        "background-size:74px 74px","background-size:contain;background-repeat:no-repeat;background-position:center")
    (output/"equipment-glow-gallery.html").write_text(html,encoding="utf-8",newline="\n")
    return manifest


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",type=Path,required=True)
    args=parser.parse_args()
    build(args.output)
