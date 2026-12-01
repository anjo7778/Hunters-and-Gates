"""Verify only dedicated Veil point-light wall and lifetime evidence."""
import hashlib
import json
import math
import os
from pathlib import Path
import struct
from verify_client_smoke import collect

ROOT=Path(__file__).resolve().parents[1]
CLIENT=ROOT/"addon/build/client-veil-test-world"


def verify(evidence,source):
    evidence=Path(evidence)
    result=json.loads((evidence/"result.json").read_text())
    if result.get("status")!="passed" or result.get("source_commit")!=source:
        raise ValueError("Current native Veil experiment failed or is missing")
    expected={"mode":"veil-only","version":"4.5.2",
              "sha256":"e372d963f6b9162b68a5e4caeabde7e7ffbdf9ddaf03ebdf7ec47997e9718d66",
              "iris_loaded":False,"sodium_loaded":False,"oculus_loaded":False}
    if result.get("veil_environment")!=expected or "shader_environment" in result:
        raise ValueError("Incorrect actual native lighting runtime")
    required={"actual Crimson charging construct synchronized","actual native point light handle allocated",
              "native owned light handle released","verify colored stone surface and unchanged Minecraft block light",
              "native light reallocated","source removal releases native handle","clean singleplayer shutdown",
              "all 26 distinct palette snapshots synchronize","all budget handles released on source removal",
              "inspect native registry after all sources removed"}
    if not required.issubset(result.get("checks",[])):
        raise ValueError("Incomplete native lighting lifecycle checks")
    budgets=result.get("veil_budget_receipts",{})
    expected_budgets={"budget-0-balanced":4,"budget-1-high":12,"budget-2-cinematic":24,
                      "budget-3-balanced":4,"budget-4-low":0,"budget-5-high":12,"removed":0}
    if set(budgets)!=set(expected_budgets):
        raise ValueError("Missing native quality-transition receipts")
    for stage,count in expected_budgets.items():
        actual=budgets[stage]
        red,blue=actual.get("red_sources"),actual.get("blue_sources")
        if (actual.get("owned_handles")!=count or actual.get("native_handles")!=count
                or actual.get("occlusion_enabled") is not True
                or type(red) is not int or type(blue) is not int or min(red,blue)<0
                or red+blue!=count or (count>0 and min(red,blue)==0)):
            raise ValueError("Native light budget or palette mismatch: "+stage)
    names=("veil_light_off","veil_light_on","veil_light_restored")
    samples=result.get("veil_wall_samples",{})
    frames=result.get("screenshots",{})
    if set(samples)!=set(names) or not set(names).issubset(frames):
        raise ValueError("Missing actual wall capture")
    for name,count in zip(names,(0,1,0)):
        sample=samples[name]
        if (sample.get("valid_handles")!=count or sample.get("block_light")!=0
                or sample.get("sky_light")!=0):
            raise ValueError("Wrong actual handle count or world light state")
        for region in ("wall","floor","far_wall"):
            patch=sample.get(region,{})
            if type(patch.get("sample_count")) is not int or patch["sample_count"]<=100:
                raise ValueError("Missing fixed lighting region")
            if any(type(patch.get(c)) not in (int,float) or not math.isfinite(patch[c])
                   or not 0<=patch[c]<=255 for c in ("red","green","blue")):
                raise ValueError("Invalid surface measurement")
        frame=frames[name]
        if frame.get("filename")!=name+".png":raise ValueError("Unexpected capture filename")
        raw=(evidence/(name+".png")).read_bytes()
        if (not 1000<=len(raw)<=4_000_000 or raw[:8]!=b"\x89PNG\r\n\x1a\n"
                or hashlib.sha256(raw).hexdigest()!=frame.get("sha256")):
            raise ValueError("Invalid lighting framebuffer bytes")
        w,h=struct.unpack(">II",raw[16:24])
        if (w,h)!=(frame["width"],frame["height"]) or w<640 or h<360:
            raise ValueError("Invalid lighting framebuffer size")
    timestamps=[frames[n].get("world_frame",0) for n in names]
    if not 0<timestamps[0]<timestamps[1]<timestamps[2]:
        raise ValueError("Lighting frames are not ordered")
    off,on,restored=[samples[n] for n in names]
    for region in ("wall","floor","far_wall"):
        dr,dg,db=(on[region][c]-off[region][c] for c in ("red","green","blue"))
        if region=="far_wall":
            if max(abs(dr),abs(dg),abs(db))>3:
                raise ValueError("Distant negative control changed")
        elif dr<3 or dr<dg+2 or dr<db+2:
            raise ValueError("No independent red "+region+" illumination")
        if any(abs(restored[region][c]-off[region][c])>3 for c in ("red","green","blue")):
            raise ValueError("Surface illumination did not restore: "+region)
        print("Native Veil "+region+" response:",dr,dg,db)
    if frames[names[0]]["sha256"]==frames[names[1]]["sha256"]:
        raise ValueError("Light-off and light-on images are identical")
    return result


if __name__=="__main__":
    import argparse
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--collect-only",action="store_true")
    args=parser.parse_args()
    evidence=CLIENT/"client-evidence"
    collect(CLIENT,evidence)
    if not args.collect_only:verify(evidence,os.environ.get("GITHUB_SHA","local"))
