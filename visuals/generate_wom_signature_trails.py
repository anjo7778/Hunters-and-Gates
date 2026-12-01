#!/usr/bin/env python3
"""Exactly reviewed signature weapon item skins, retaining every non-art field."""
import argparse
import copy
import json
import zipfile
from pathlib import Path
from generate_city_packs import png, metadata, json_bytes, write_zip, preview
from generate_slr_compat_pack import dimensions
import audit_wom_visuals as audit

PACK="HG-WoM-Signature-Trails-Pilot.zip"
# From exact pinned WoM archive audit run 46701408354, not name inference.
REVIEWED={
    "satsujin":("a28271876cec1a27ff69d5c1d2b37150f5bf5cf1e8ebe295e9091ac996fb6b4f",
                "wom:textures/particle/satsujin/weapon_trail/basic.png",
                {"appeared_in_afterimage","lefthand_model","renderer","trail"},0),
    "moonless":("06de276cc1b07d7259810ff7875c5d208b98575ab19fdbd57a7073486051446c",
                "wom:textures/particle/moonless/weapon_trail/basic.png",
                {"appeared_in_afterimage","renderer","trail"},1),
    "antitheus":("03629f5ce1acb04ce285aaa13d903431cb64cc7c7f1dbe276b771b4660a3c0ad",
                "wom:textures/particle/antitheus/weapon_trail/basic.png",
                {"appeared_in_afterimage","trail"},2),
}


def skin(m):return "assets/wom/item_skins/"+m+".json"
def texture(m):return "assets/huntersgates/textures/particle/wom_signature/"+m+".png"


def rewrite(m,source,expected_texture):
    if set(source)!=REVIEWED[m][2] or not isinstance(source.get("trail"),dict):
        raise ValueError("Signature skin root fields changed: "+m)
    t=source["trail"]
    if set(t)!=audit.REQUIRED or t["texture_path"]!=expected_texture or t["particle_type"]!="epicfight:swing_trail":
        raise ValueError("Signature trail contract changed: "+m)
    result=copy.deepcopy(source)
    result["trail"]["texture_path"]="huntersgates:"+texture(m).split("/",2)[2]
    return result


def catalog(archive):
    names=audit.inventory(archive)
    files={"pack.mcmeta":metadata("HG WoM Signature Trails",
             "Optional original default trail artwork; exact custom renderers preserved"),
           "pack.png":png([[audit.mask_pixel(2,x+32,y) for x in range(64)] for y in range(64)])}
    records={};gallery=[]
    for m,(sha,source_texture,fields,style) in REVIEWED.items():
        path=skin(m)
        if path not in names or "assets/wom/models/item/"+m+".json" not in names:
            raise ValueError("Reviewed signature weapon skin/model missing: "+m)
        raw,source=audit.read_json(archive,path)
        if audit.digest(raw)!=sha:raise ValueError("Reviewed signature item skin bytes changed: "+m)
        result=rewrite(m,source,source_texture)
        namespace,relative=source_texture.split(":",1)
        original_texture="assets/"+namespace+"/"+relative
        if original_texture not in names or original_texture+".mcmeta" in names:
            raise ValueError("Unreviewed animated or missing signature texture")
        if not 0<archive.getinfo(original_texture).file_size<=2_000_000:raise ValueError("Texture file size")
        w,h=dimensions(archive.read(original_texture))
        if not (16<=w<=512 and 16<=h<=512):raise ValueError("Unreviewed texture dimensions")
        new_texture=texture(m)
        art=png([[audit.mask_pixel(style,min(127,int(x*128/w)),min(63,int(y*64/h))) for x in range(w)] for y in range(h)])
        files[path]=json_bytes(result);files[new_texture]=art
        records[m]={"item":"wom:"+m,"source_skin_sha256":sha,
                    "replacement_skin_sha256":audit.digest(files[path]),
                    "source_texture":source_texture,"original_dimensions":[w,h],
                    "mask_sha256":audit.digest(art),"retained_root_fields":sorted(fields),
                    "changed_fields":["trail.texture_path"],"native_acceptance":"pending"}
        gallery.append((m,"original mask",m+" — native default trail",art))
    return files,records,gallery


def build(root,output):
    locked=audit.pins(root)
    output=Path(output);output.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(locked["wom"]) as archive:files,records,gallery=catalog(archive)
    write_zip(output/PACK,files)
    receipt={"schema":1,"minecraft":"1.21.1","optional":True,"default_enabled":False,
             "scope":"exact reviewed signature default trails; not all special attack effects",
             "pack":{"filename":PACK,"sha256":audit.digest((output/PACK).read_bytes())},
             "weapons":records,"resources":len(files)-2}
    (output/"wom-signature-trails-manifest.json").write_bytes(json_bytes(receipt))
    html=preview(gallery).decode().replace("City materials","WoM signature trails").replace(
        "City material library","Original signature trail artwork").replace(
        "Original 64px repeating textures. These are actual generated texture swatches, not Minecraft screenshots.",
        "Original neutral masks at each reviewed weapon's native texture dimensions.").replace(
        "Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
        "Native tint, renderer, offhand model, afterimage and animation data are retained.").replace(
        "background-size:74px 74px","background-size:contain;background-repeat:no-repeat;background-position:center")
    (output/"wom-signature-trails-gallery.html").write_text(html,encoding="utf-8",newline="\n")
    return receipt


if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--output",type=Path,required=True)
    print(json.dumps(build(audit.ROOT,p.parse_args().output),indent=2))
