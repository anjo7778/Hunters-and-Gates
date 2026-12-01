#!/usr/bin/env python3
"""Independent optional original combat skill icon packs, exact donor pins.

No animations, timing indicators, overlays, HUD gauges, models, sounds, data,
or donor artwork are redistributed. The actual skill resource dimensions
are preserved, and the output refuses missing/ambiguous/animated targets.
"""
import argparse
import json
import zipfile
from pathlib import Path

from generate_city_packs import json_bytes, metadata, preview, write_zip
from generate_slr_compat_pack import dimensions, digest, file_hash, render, verify_pin

ROOT=Path(__file__).resolve().parents[1]
PINS={"epicfight":{"project_id":405076,"filename":"epic-fight-21.17.3.1-mc1.21.1-neoforge.jar","size":8578288,"sha256":"8b882554cf10086398340fbdc741819ee72a801a3adce516c7f4768326a39526","pack":"HG-EpicFight-Skill-Art.zip","title":"Epic Fight"},"wom":{"project_id":918614,"filename":"WeaponsOfMiracles-2.0.178.jar","size":20941584,"sha256":"0c36ba17bc812c65f5e37f9227d8b6a5185aac70b82a88d1bf52ee13103592cc","pack":"HG-WoM-Skill-Art.zip","title":"Weapons of Miracles"}}
ART=[{"namespace":"epicfight","stem":"dodge/roll","label":"Roll","rgb":[122,223,188],"lines":[[[5,19],[7,12],[13,7],[21,7],[26,12],[26,20],[21,25],[14,26],[8,23]],[[9,16],[14,12],[20,14],[22,20],[18,23],[13,22],[11,19]],[[6,12],[6,6],[12,6]]],"dots":[[17,16,2]]},{"namespace":"epicfight","stem":"dodge/step","label":"Step","rgb":[142,219,244],"lines":[[[8,7],[13,11],[13,19],[18,24],[12,27],[7,22],[6,15],[8,7]],[[18,8],[27,8],[23,4]],[[27,8],[23,12]],[[18,17],[29,17],[25,13]],[[29,17],[25,21]]],"dots":[]},{"namespace":"epicfight","stem":"guard/guard","label":"Guard","rgb":[133,197,255],"lines":[[[16,4],[27,8],[25,20],[21,25],[16,29],[11,25],[7,20],[5,8],[16,4]],[[16,10],[16,23]],[[10,15],[22,15]]],"dots":[]},{"namespace":"epicfight","stem":"guard/impact_guard","label":"Impact guard","rgb":[255,201,122],"lines":[[[16,5],[25,9],[23,21],[16,27],[9,21],[7,9],[16,5]],[[16,9],[11,17],[16,16],[14,23],[22,13],[17,14],[16,9]],[[3,6],[6,10]],[[29,6],[26,10]],[[2,18],[5,17]],[[30,18],[27,17]]],"dots":[]},{"namespace":"epicfight","stem":"guard/parrying","label":"Parrying","rgb":[235,219,255],"lines":[[[5,27],[24,8],[28,4],[26,11],[10,28]],[[4,21],[11,28]],[[5,7],[12,14],[17,19]],[[15,5],[16,12],[22,11],[18,16],[20,22],[14,18],[9,20],[12,14],[8,9],[15,12],[15,5]]],"dots":[]},{"namespace":"wom","stem":"dodge/precise_roll","label":"Precise roll","rgb":[146,235,183],"lines":[[[4,18],[6,10],[13,5],[21,5],[27,11],[28,19],[23,25],[16,28],[8,25],[4,18]],[[12,12],[18,10],[23,15],[21,21],[16,23],[11,19],[12,12]],[[17,2],[17,7]],[[17,25],[17,30]],[[2,16],[7,16]],[[26,16],[30,16]]],"dots":[]},{"namespace":"wom","stem":"dodge/ender_step","label":"Ender step","rgb":[203,151,255],"lines":[[[6,4],[11,8],[12,24],[6,28],[3,24],[3,8],[6,4]],[[22,4],[28,8],[29,24],[22,28],[18,24],[18,8],[22,4]],[[8,16],[24,16],[20,12]],[[24,16],[20,20]]],"dots":[[15,6,1],[15,26,1]]},{"namespace":"wom","stem":"guard/counter_attack","label":"Counter attack","rgb":[255,185,115],"lines":[[[11,5],[20,8],[18,17],[11,22],[5,17],[3,8],[11,5]],[[9,26],[24,11],[28,5],[27,14],[14,28]],[[8,21],[15,28]],[[21,5],[26,3],[30,5]]],"dots":[]},{"namespace":"wom","stem":"guard/perfect_bulwark","label":"Perfect bulwark","rgb":[156,216,255],"lines":[[[16,3],[28,8],[26,21],[21,27],[16,30],[11,27],[6,21],[4,8],[16,3]],[[16,8],[23,11],[22,19],[16,25],[10,19],[9,11],[16,8]],[[11,16],[16,20],[22,12]]],"dots":[[16,16,1]]},{"namespace":"wom","stem":"guard/vengeful_parry","label":"Vengeful parry","rgb":[255,133,151],"lines":[[[5,26],[21,10],[27,4],[25,13],[10,28]],[[4,21],[12,29]],[[5,5],[8,14],[16,15],[13,9],[19,4],[18,11],[27,18],[21,18],[21,25],[16,20],[10,27]],[[26,8],[29,12],[26,16]]],"dots":[]}]


def entries(namespace):
    if namespace not in PINS:
        raise ValueError("Unknown combat artwork namespace")
    return [a for a in ART if a["namespace"]==namespace]


def texture_path(art):
    return "assets/"+art["namespace"]+"/textures/gui/skills/"+art["stem"]+".png"


def original_specs(archive,namespace):
    specs={}
    names=archive.namelist()
    for art in entries(namespace):
        path=texture_path(art)
        if names.count(path)!=1 or any(n.lower()==path.lower() and n!=path for n in names):
            raise ValueError("Missing or ambiguous pinned combat skill texture: "+path)
        if any(n.lower()==(path+".mcmeta").lower() for n in names):
            raise ValueError("Animated or metadata-bearing combat skill texture: "+path)
        info=archive.getinfo(path)
        if not 0<info.file_size<=2_000_000:
            raise ValueError("Oversized combat skill texture: "+path)
        source=archive.read(info)
        specs[path]={"dimensions":list(dimensions(source)),"original_sha256":digest(source)}
    return specs


def catalog(namespace,specs):
    pin=PINS[namespace]
    artwork=entries(namespace)
    expected={texture_path(a) for a in artwork}
    if set(specs)!=expected:
        raise ValueError("Unexpected combat icon mapping")
    files={"pack.mcmeta":metadata("HG "+pin["title"]+" Skill Art",
                                    "Optional original dodge/guard icons for the exact pinned mod"),
           "pack.png":render(artwork[0],64,64)}
    for a in artwork:
        path=texture_path(a)
        w,h=specs[path]["dimensions"]
        if not 16<=w<=512 or not 16<=h<=512 or max(w,h)>min(w,h)*2:
            raise ValueError("Unsupported native icon dimensions")
        data=render(a,w,h)
        if dimensions(data)!=(w,h):
            raise ValueError("Generated native icon dimensions changed")
        files[path]=data
    return files


def verified_mods(root):
    mods={}
    for lock in ("pack.lock.json","addon/dependencies.lock.json"):
        for mod in json.loads((root/lock).read_text(encoding="utf-8"))["mods"]:
            previous=mods.get(mod["projectID"])
            if previous and any(previous[k]!=mod[k] for k in ("filename","size","sha256")):
                raise ValueError("Conflicting donor lock identity")
            mods[mod["projectID"]]=mod
    return mods


def load_pinned(root,namespace):
    pin=PINS[namespace]
    mod=verified_mods(root)[pin["project_id"]]
    if any(mod[k]!=pin[k] for k in ("filename","size","sha256")):
        raise ValueError("Combat mod pin changed; review artwork mapping")
    jar=root/"addon/.runtime-libs"/pin["filename"]
    verify_pin(jar,pin["size"],pin["sha256"])
    with zipfile.ZipFile(jar) as archive:
        return original_specs(archive,namespace)


def build(root,output):
    output=Path(output).resolve()
    output.mkdir(parents=True,exist_ok=True)
    result={}
    for namespace,pin in PINS.items():
        specs=load_pinned(root,namespace)
        files=catalog(namespace,specs)
        target=output/pin["pack"]
        write_zip(target,files)
        result[namespace]={"donor":{k:pin[k] for k in ("project_id","filename","size","sha256")},
                           "pack":{"filename":pin["pack"],"sha256":file_hash(target)},
                           "overrides":{p:dict(spec,replacement_sha256=digest(files[p])) for p,spec in specs.items()}}
    manifest={"schema":1,"minecraft":"1.21.1","pack_format":34,
              "provenance":"Original generated line art; donor PNGs inspected only for dimensions and digests.",
              "packs":result}
    (output/"combat-skill-art-manifest.json").write_bytes(json_bytes(manifest))
    gallery=preview([(PINS[a["namespace"]]["title"],a["stem"],a["label"],render(a,64,64)) for a in ART]).decode()
    gallery=gallery.replace("City materials","Combat skill artwork").replace("City material library","Combat skill artwork")
    gallery=gallery.replace("Original 64px repeating textures. These are actual generated texture swatches, not Minecraft screenshots.",
                            "Original 64px icon masters. Pack textures use each native image's actual dimensions.")
    gallery=gallery.replace("Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
                            "Dodge and guard artwork only. Existing controls, timing, animations and gameplay remain native.")
    gallery=gallery.replace("background-size:74px 74px","background-size:contain;background-repeat:no-repeat;background-position:center")
    (output/"combat-skill-art-gallery.html").write_text(gallery,encoding="utf-8",newline="\n")
    return manifest


def check():
    seen=set();hashes=set()
    for ns in PINS:
        specs={texture_path(a):{"dimensions":[32,32]} for a in entries(ns)}
        files=catalog(ns,specs)
        if len(files)!=7 or set(specs)&seen:raise ValueError("Overlapping or incomplete combat artwork")
        seen.update(specs)
        hashes.update(digest(files[p]) for p in specs)
    if len(seen)!=10 or len(hashes)!=10:raise ValueError("Combat icon designs are not distinct")
    print("Validated ten original combat skill artwork masters; exact donor check requires pinned JARs.")


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    group=parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--check",action="store_true")
    group.add_argument("--output",type=Path)
    args=parser.parse_args()
    if args.check:check()
    else:print(json.dumps(build(ROOT,args.output),indent=2))
