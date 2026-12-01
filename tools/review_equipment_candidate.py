#!/usr/bin/env python3
"""Verify a Test Studio candidate against its independently obtained SHA-256.

Optional staging creates a NEW review folder only. Never installs to Prism,
launches Minecraft, edits options, or enables resource packs.
"""
import argparse
import hashlib
import io
import json
import re
import shutil
import stat
import sys
import tempfile
import zipfile
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
sys.path[:0]=[str(ROOT/"tools"),str(ROOT/"visuals")]
import index_combat_visual_bundle as combat
import publish_power_release as release
import prepare_equipment_candidate as candidate
import packlib

MANIFEST="candidate-manifest.json"
VERSION=candidate.VERSION
JAR="mods/huntersgates-"+VERSION+".jar"
SHA=re.compile("[0-9a-f]{40}")
DIGEST=re.compile("[0-9a-f]{64}")
MAX_ARCHIVE=32*1024*1024
MAX_TOTAL=64*1024*1024
MODES=set(candidate.MODES)
EXPECTED={MANIFEST,combat.INDEX,"addon-build-receipt.json","REVIEW-FIRST.txt",JAR}|{
    "resourcepacks/"+name for name in combat.scopes()}


def require(ok,message):
    if not ok:raise ValueError(message)


def digest(data):return hashlib.sha256(data).hexdigest()


def receipt(data):
    return {"size":len(data),"sha256":digest(data)}


def verify(path,expected_sha256,expected_source):
    require(DIGEST.fullmatch(expected_sha256) is not None and SHA.fullmatch(expected_source) is not None,
            "Supply the independently verified artifact SHA-256 and source commit")
    path=Path(path)
    require(path.is_file() and not packlib.linked(path) and 0<path.stat().st_size<=MAX_ARCHIVE,
            "Invalid candidate archive file")
    with path.open("rb") as stream:
        raw=stream.read(MAX_ARCHIVE+1)
    require(len(raw)<=MAX_ARCHIVE and digest(raw)==expected_sha256,
            "Candidate archive does not match the trusted download SHA-256")
    files={}
    with zipfile.ZipFile(io.BytesIO(raw)) as z:
        entries=z.infolist()
        require(len(entries)==len(EXPECTED) and {e.filename for e in entries}==EXPECTED,
                "Unexpected, missing or duplicate candidate member")
        total=0
        for e in entries:
            require(e.filename==e.orig_filename and not e.is_dir()
                    and ((e.external_attr>>16)&0o170000) in (0,stat.S_IFREG)
                    and not e.flag_bits&1,
                    "Nonregular or encrypted candidate member")
            require(0<e.file_size<=MAX_ARCHIVE,"Oversized candidate member")
            total+=e.file_size
            require(total<=MAX_TOTAL,"Oversized uncompressed candidate")
            with z.open(e) as stream:
                data=stream.read(e.file_size+1)
            require(len(data)==e.file_size,"Candidate member size mismatch")
            files[e.filename]=data
    m=json.loads(files[MANIFEST])
    require(m["schema"]==1 and m["source_sha"]==expected_source and m["version"]==VERSION
            and m["scope"]=="verified disposable Test Studio review candidate; no managed delivery"
            and m["resources"]==56
            and all(m.get(k) is False for k in ("publication_performed","automatic_install","managed_profile_allowed","default_enabled")),
            "Unexpected source, version or installation policy")
    require(m["files"]=={n:receipt(v) for n,v in files.items() if n!=MANIFEST},
            "Candidate contents do not match manifest")
    require(set(m["renderer_receipts"])==MODES,"Missing renderer receipts")
    for mode,row in m["renderer_receipts"].items():
        require(type(row["checks"]) is int and row["checks"]>=100 and row["screenshots"]==19
                and DIGEST.fullmatch(row["result_sha256"]) is not None,"Incomplete renderer receipt: "+mode)
    require(type(m["gameplay_checks"]) is int and m["gameplay_checks"]>0
            and DIGEST.fullmatch(m["gameplay_result_sha256"]) is not None,
            "Missing full gameplay receipt")
    # Reinspect production classes and every nested resource archive using
    # the same exact allowlists as the source candidate, rather than trusting
    # the outer manifest alone.
    release.inspect_jar(files[JAR],VERSION)
    b=json.loads(files["addon-build-receipt.json"])
    require(b["schema"]==1 and b["source_sha"]==expected_source and b["version"]==VERSION
            and b["filename"]==Path(JAR).name and b["size"]==len(files[JAR])
            and b["sha256"]==digest(files[JAR]),"Addon receipt mismatch")
    require(type(b["tests"].get("unit_tests")) is int and b["tests"]["unit_tests"]>=16
            and type(b["tests"].get("native_integration")) is int and b["tests"]["native_integration"]>=33
            and isinstance(b["tests"].get("society_coverage"),dict),"Incomplete production build receipt")
    with tempfile.TemporaryDirectory(prefix="hg-visual-review-") as tmp:
        folder=Path(tmp)
        for name in combat.scopes():
            (folder/name).write_bytes(files["resourcepacks/"+name])
        current=combat.index(folder)
        # The index producer normally gets this from its exact CI checkout.
        # Local verification substitutes the already verified source identity,
        # not a mutable local environment value.
        current["source_commit"]=expected_source
        require(current==json.loads(files[combat.INDEX]),"Nested resource inventory differs")
    return m,files


def stage_new(output,files):
    output=Path(output).absolute()
    require(output.name.startswith("HG-Equipment-Review-") and len(output.name)>len("HG-Equipment-Review-"),
            "Choose a new folder named HG-Equipment-Review-<name>")
    forbidden={".minecraft","minecraft","instances","mods","resourcepacks","saves","config","shaderpacks"}
    require(not any(part.casefold() in forbidden for part in output.parts),
            "Do not stage inside a launcher or live game folder")
    parent=output.parent
    require(parent.is_dir() and parent.resolve()==parent,
            "Choose an existing, canonical review parent directory")
    for ancestor in (parent,*parent.parents):
        require(not packlib.linked(ancestor),"Linked or redirected review directory")
    require(not output.exists() and not output.is_symlink(),"Refuse to overwrite any existing folder")
    # No archive-controlled paths: verify() accepted only the fixed names.
    # The directory is created exclusively and removed only on our own
    # failed staging transaction; never mutate an existing profile.
    output.mkdir(exist_ok=False)
    try:
        for name,data in files.items():
            require(name in EXPECTED,"Unexpected staging member")
            path=packlib.inside(output,output/name)
            path.parent.mkdir(parents=True,exist_ok=True)
            with path.open("xb") as stream:stream.write(data)
        for name,data in files.items():
            require(packlib.file_hash(output/name)==digest(data),"Staged bytes differ")
    except BaseException:
        shutil.rmtree(output)
        raise
    return output


if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("archive",type=Path)
    p.add_argument("--sha256",required=True,help="Trusted SHA-256 of the downloaded candidate, obtained separately")
    p.add_argument("--source",required=True,help="Exact successful workflow source commit")
    p.add_argument("--stage",type=Path,help="Optional fresh HG-Equipment-Review-* folder outside game directories")
    args=p.parse_args()
    m,files=verify(args.archive,args.sha256,args.source)
    print(json.dumps({"verified":True,"version":m["version"],"source":m["source_sha"],
                      "resources":m["resources"],"renderer_receipts":m["renderer_receipts"],
                      "installation_performed":False},indent=2))
    if args.stage:print("Staged review files only:",stage_new(args.stage,files))
