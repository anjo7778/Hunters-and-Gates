#!/usr/bin/env python3
"""Prepare a source-only handoff from the exact verified six-pack candidate.

Never installs, publishes or distributes an older gameplay addon JAR.
The calling workflow independently requires successful exact-source CI jobs.
"""
import argparse
import hashlib
import json
import os
import re
import sys
from pathlib import Path
import zipfile

ROOT=Path(__file__).resolve().parents[1]
sys.path[:0]=[str(ROOT/"tools"),str(ROOT/"visuals")]
import index_combat_visual_bundle as combat
import verify_client_smoke
import verify_equipment_shader_smoke as gear
from generate_city_packs import write_zip

MODES=("iris-off","complementary","photon")
BRIDGE_FILES=(
    "addon/src/main/java/com/huntersandgates/client/appearance/NativeArmorGlow.java",
    "addon/src/main/java/com/huntersandgates/mixin/client/NativeArmorGlowMixin.java",
    "addon/src/main/java/com/huntersandgates/mixin/client/EpicFightArmorGlowMixin.java",
    "addon/src/main/resources/huntersgates.equipment_glow.mixins.json",
)
OUTPUT="HG-Equipment-Source-Handoff.zip"


def require(ok,message):
    if not ok:raise ValueError(message)


def digest(data):return hashlib.sha256(data).hexdigest()


def read(path,limit=32*1024*1024):
    path=Path(path)
    require(path.is_file() and not path.is_symlink(),f"Missing or symlinked file: {path.name}")
    require(0<path.stat().st_size<=limit,f"Invalid file size: {path.name}")
    return path.read_bytes()


def version(root):
    rows=(root/"addon/gradle.properties").read_text(encoding="utf-8").splitlines()
    values=[s.removeprefix("mod_version=") for s in rows if s.startswith("mod_version=")]
    require(len(values)==1 and re.fullmatch(r"[0-9A-Za-z.+-]{1,64}",values[0]),"Invalid addon version")
    return values[0]


def verify_baseline(root,source):
    r=verify_client_smoke.verify(root,expected=source,shader_mode="baseline")
    require(r.get("source_commit")==source and r.get("status")=="passed","Wrong baseline identity")
    for frame in gear.FRAMES:
        row=r["screenshots"].get(frame,{})
        require(row.get("filename")==frame+".png","Missing baseline equipment frame")
        require(digest(read(root/(frame+".png"),4_000_000))==row.get("sha256"),"Baseline frame hash mismatch")
    p,t,a,w=[r[k] for k in ("equipment_pilot","epic_trail_pilot","epic_animated_armor","wom_trail_pilot")]
    require(p["combined_equipment_resources"]==36 and p["combined_optout_restored"] is True
            and p["selection_restored"] is True and p["fixture_removed"] is True
            and p["restored_resources"]==21 and p["weapon_glow_restored_resources"]==9,
            "Incomplete combined equipment restoration")
    require(t["loaded_resources"]==6 and t["restored_resources"]==6 and t["native_skins_restored"] is True
            and t["native_render_calls"]>=1 and t["native_edges"]>=2 and t["observed_motion_blocks"]>=.04,
            "Missing native Epic Fight attack")
    require(a["idle_glow_layers"]>=4 and a["attack_glow_layers"]>=4
            and a["attack_pose_signature"]!=a["idle_pose_signature"]
            and a["low_disabled"] is True and a["optout_disabled"] is True
            and a["original_armor_restored"] is True,"Missing animated armor evidence")
    require(w["loaded_resources"]==14 and w["restored_resources"]==14 and w["native_skins_restored"] is True,
            "Missing WoM restoration")
    require(set(w["native_attacks"])=={"netherite_greataxe","satsujin","moonless","antitheus"},"Missing native WoM attacks")
    packs={"file/"+name for name in combat.scopes()}
    for receipt in w["native_attacks"].values():
        require(set(receipt["equipment_packs"])==packs and receipt["armor_base_layers"]>=4
                and receipt["armor_glow_layers"]>=4 and receipt["native_render_calls"]>=1
                and receipt["native_edges"]>=2 and receipt["motion_blocks"]>=.04,
                "Missing simultaneous six-pack attack")
    return r


def stage(bundle,evidence,source,main_version,output):
    bundle,evidence,output=map(Path,(bundle,evidence,output))
    require(re.fullmatch(r"[a-f0-9]{40}",source) is not None,"Exact source commit required")
    require(os.environ.get("GITHUB_SHA")==source,"Checkout/evidence identity mismatch")
    actual=combat.index(bundle)
    require(actual==json.loads(read(bundle/combat.INDEX)) and actual["source_commit"]==source,
            "Candidate index differs from source or bytes")
    receipts={}
    for mode in ("baseline",*MODES):
        folder=evidence/mode
        r=verify_baseline(folder,source) if mode=="baseline" else gear.verify(folder,mode)
        receipts[mode]={"checks":len(r["checks"]),"screenshots":len(r["screenshots"]),
                        "result_sha256":digest(read(folder/"result.json"))}
    source_version=version(ROOT)
    require(re.fullmatch(r"[0-9A-Za-z.+-]{1,64}",main_version) is not None,"Invalid main addon version")
    files={}
    for record in actual["packs"]:
        name=record["filename"];data=read(bundle/name)
        require(len(data)==record["size"] and digest(data)==record["sha256"],"Wrong resource pack bytes")
        files["resourcepacks/"+name]=data
    for path in BRIDGE_FILES:
        files["source-review/"+path]=read(ROOT/path,512*1024)
    files[combat.INDEX]=read(bundle/combat.INDEX)
    files["SOURCE-REVIEW.md"]=(
        "# Equipment visual source review\n\n"
        f"Verified source: {source}\n\nSource addon: {source_version}\n\n"
        f"Main addon at handoff planning: {main_version}\n\n"
        "Do not replace the current gameplay addon with an older visual-branch JAR. "
        "No JAR, launcher profile, world or settings file is included.\n\n"
        "The armor glow bridge requires reviewed integration with the current gameplay "
        "addon, including its shared client quality settings, optional Iris shadow guard "
        "and mixin registration. The included bridge files are source-review inputs, "
        "not a standalone mod. All packs are optional. Test on a disposable profile "
        "with the integrated addon before activation. The original managed nine-pack "
        "inventory remains unchanged. No publication or activation is authorized.\n"
    ).encode("utf-8")
    record={"schema":1,"source_commit":source,"source_addon_version":source_version,
            "main_addon_version_at_planning":main_version,"scope":"source review and optional resource archives only",
            "contains_addon_jar":False,"install_allowed":False,"default_enabled":False,
            "main_port_required":True,"verified_environments":receipts,"resources":actual["resource_count"],
            "files":{n:{"size":len(data),"sha256":digest(data)} for n,data in sorted(files.items())}}
    files["handoff-manifest.json"]=(json.dumps(record,indent=2,sort_keys=True)+"\n").encode()
    output.mkdir(parents=True,exist_ok=True)
    target=output/OUTPUT
    require(not target.is_symlink() and not target.exists(),"Refuse overwrite of existing handoff archive")
    write_zip(target,files)
    with zipfile.ZipFile(target) as z:
        require(set(z.namelist())==set(files) and z.testzip() is None,"Invalid handoff archive")
        for name,data in files.items():require(z.read(name)==data,"Handoff file mismatch")
    return target


if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--bundle",type=Path,required=True)
    p.add_argument("--evidence",type=Path,required=True)
    p.add_argument("--source",required=True)
    p.add_argument("--main-version",required=True)
    p.add_argument("--output",type=Path,required=True)
    a=p.parse_args()
    print(stage(a.bundle,a.evidence,a.source,a.main_version,a.output))
