#!/usr/bin/env python3
"""Same-run verified equipment candidate for manual disposable-profile review only."""
import argparse
import hashlib
import json
import os
import re
import sys
import zipfile
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
sys.path[:0]=[str(ROOT/"tools"),str(ROOT/"visuals")]
import index_combat_visual_bundle as combat
from generate_city_packs import write_zip
import publish_power_release as release
import verify_equipment_port_smoke as equipment
import verify_client_smoke as gameplay

MODES=("baseline","iris-off","complementary","photon")
VERSION="0.5.0-alpha.3.visual.1"
NAME="HG-Equipment-TestStudio-Candidate.zip"
RECEIPT="tested-equipment-archives.json"


def require(ok,message):
    if not ok:raise ValueError(message)


def source():
    value=os.environ.get("GITHUB_SHA","")
    require(re.fullmatch(r"[0-9a-f]{40}",value) is not None,"Exact CI source required")
    return value


def read(path,limit=32*1024*1024):
    path=Path(path)
    require(path.is_file() and not path.is_symlink(),"Missing or linked file: "+path.name)
    require(0<path.stat().st_size<=limit,"Unexpected candidate file size")
    return path.read_bytes()


def digest(data):return hashlib.sha256(data).hexdigest()


def index_rows(folder):
    rows={}
    for name in combat.scopes():
        data=read(Path(folder)/name)
        rows[name]={"size":len(data),"sha256":digest(data)}
    return rows


def record(client,mode):
    client=Path(client)
    require(mode in MODES,"Unknown equipment fixture mode")
    evidence=client/"client-evidence"
    equipment.verify(evidence,mode)
    result=source()
    rows=index_rows(client/"resourcepacks")
    receipt={"schema":1,"source_sha":result,"mode":mode,"packs":rows,
             "result_sha256":digest(read(evidence/"result.json"))}
    target=evidence/RECEIPT
    require(not target.exists() and not target.is_symlink(),"Refuse stale fixture receipt")
    target.write_text(json.dumps(receipt,indent=2,sort_keys=True)+"\n",encoding="utf-8")
    return receipt


def verify_pack_receipt(folder,mode,rows,sha):
    expected={"schema":1,"source_sha":sha,"mode":mode,"packs":rows,
              "result_sha256":digest(read(folder/"result.json"))}
    require(json.loads(read(folder/RECEIPT))==expected,"Tested pack bytes differ: "+mode)
    return expected


def prepare(review,output):
    review,output=map(Path,(review,output))
    sha=source()
    require(release.version_at(ROOT)==VERSION,"Unexpected disposable candidate version")
    packs=review/"packs"
    recorded=json.loads(read(packs/combat.INDEX))
    actual=combat.index(packs)
    require(actual==recorded and actual["source_commit"]==sha,"Generated pack index mismatch")
    rows=index_rows(packs)
    environments={}
    for mode in MODES:
        folder=review/"evidence"/mode
        r=equipment.verify(folder,mode)
        evidence=verify_pack_receipt(folder,mode,rows,sha)
        environments[mode]={"checks":len(r["checks"]),"screenshots":len(r["screenshots"]),
                            "result_sha256":evidence["result_sha256"]}
    ordinary=gameplay.verify(review/"gameplay",expected=sha)
    require(ordinary.get("verification_scope")!="main-equipment-port-only","Wrong gameplay regression")
    addon=review/"addon"
    receipt=json.loads(read(addon/release.RECEIPT))
    info,data,_=release.verify_bundle(ROOT,addon,sha,receipt["sha256"],receipt["size"])
    require(info["version"]==VERSION and info["source_sha"]==sha,"Wrong candidate addon")
    for name,minimum in (("unit_tests",16),("native_integration",33)):
        require(type(info["tests"].get(name)) is int and info["tests"][name]>=minimum,"Missing packaged tests")
    require(isinstance(info["tests"].get("society_coverage"),dict),"Missing optional Society regression")
    files={"mods/"+info["filename"]:data,combat.INDEX:read(packs/combat.INDEX),
           "addon-build-receipt.json":read(addon/release.RECEIPT)}
    for name in rows:files["resourcepacks/"+name]=read(packs/name)
    files["REVIEW-FIRST.txt"]=(
        "Hunters & Gates visual equipment disposable test candidate\n\n"
        "Do not install over the managed gameplay profile. This is not a release, "
        "and the managed modpack and launcher metadata are unchanged.\n"
        "Use a separate disposable Test Studio profile with the exact locked "
        "Minecraft 1.21.1 / NeoForge 21.1.259 full modpack. This archive contains "
        "one first-party addon and six optional packs, not third-party dependencies.\n"
        "The candidate version is distinct. Never run it beside another Hunters & Gates "
        "addon; preserve the original JAR, pack selection, options and worlds. "
        "Enable packs manually only after verifying the disposable profile. "
        "All six are off by default. Human visual approval and local hardware "
        "performance have not been established. Photon was tested with SH_SKYLIGHT=false "
        "in an isolated software-renderer configuration.\n"
    ).encode()
    manifest={"schema":1,"source_sha":sha,"version":VERSION,
              "scope":"verified disposable Test Studio review candidate; no managed delivery",
              "publication_performed":False,"automatic_install":False,
              "managed_profile_allowed":False,"default_enabled":False,
              "resources":56,"renderer_receipts":environments,
              "gameplay_result_sha256":digest(read(review/"gameplay"/"result.json")),
              "gameplay_checks":len(ordinary["checks"]),
              "files":{name:{"size":len(value),"sha256":digest(value)} for name,value in sorted(files.items())}}
    files["candidate-manifest.json"]=(json.dumps(manifest,indent=2,sort_keys=True)+"\n").encode()
    output.mkdir(parents=True,exist_ok=True)
    target=output/NAME
    require(not target.exists() and not target.is_symlink(),"Candidate already exists")
    write_zip(target,files)
    with zipfile.ZipFile(target) as z:
        require(len(z.namelist())==len(files) and set(z.namelist())==set(files) and z.testzip() is None,
                "Invalid candidate archive")
        for name,data in files.items():require(z.read(name)==data,"Candidate byte mismatch")
    return target


if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    sub=p.add_subparsers(dest="command",required=True)
    r=sub.add_parser("record");r.add_argument("--client",type=Path,required=True);r.add_argument("--mode",choices=MODES,required=True)
    b=sub.add_parser("package");b.add_argument("--review",type=Path,required=True);b.add_argument("--output",type=Path,required=True)
    a=p.parse_args()
    if a.command=="record":print(json.dumps(record(a.client,a.mode),indent=2))
    else:print(prepare(a.review,a.output))
