#!/usr/bin/env python3
"""Original optional guild computer mounting materials, no display changes."""
import argparse
import json
import zipfile
from pathlib import Path

from generate_city_packs import metadata, json_bytes, write_zip, preview
from generate_forgeworks_pack import opaque, render
from generate_slr_compat_pack import verify_pin, dimensions, digest, file_hash

ROOT=Path(__file__).resolve().parents[1]
PACK_NAME="HG-HunterSociety-Office-Materials.zip"
PROJECT_ID=1686831
DONOR_FILENAME="SLHS-1.0.11.jar"
DONOR_SIZE=2664252
DONOR_HASH="f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd"
PREFIX="assets/hunter_society/textures/block/computer/"
MODEL="assets/hunter_society/models/block/guild_computer.json"
# Exact original metadata from verified inventory run 46583407101.
SOURCE_HASH="4013d0600fa544ddcb31c912fda7504b3e5dc59dbd89a35425edb5663932d286"
BINDINGS={"bras":"3","supp":"4","connect":"5"}
LABELS={"bras":"Monitor arm","supp":"Monitor support","connect":"Connector housing"}
PROTECTED={
    "clavier":"d84789e3707cc43581aed275afcea9eaa532f1e0ab6a1b61f6f8da4fdf1691a8",
    "souris":"24c80b5acb733d06a3894fd3eee2761c389c67e6ec46dcef3da3d68c582d0039",
    "ecran":"7cb799787d0d832d6af668d2448455e11d642aeb8f2d7b1172b686b14f073896",
}
# All three original materials are byte-identical, so retain a common finish.
MATERIAL=("mount","Graphite computer mounting alloy",(65,73,83),"brushed")


def inspect_model(model):
    expected={str(i):"hunter_society:block/computer/"+stem for i,stem in
              enumerate(("clavier","souris","ecran","bras","supp","connect"))}
    expected["particle"]=expected["0"]
    if model.get("textures")!=expected:
        raise ValueError("Guild computer texture bindings changed")
    faces=[face for element in model.get("elements",[]) for face in element.get("faces",{}).values()]
    keys={face.get("texture") for face in faces}
    if len(faces)!=36 or keys!={"#"+str(i) for i in range(6)}:
        raise ValueError("Guild computer model face mapping changed")
    for face in faces:
        uv=face.get("uv")
        if uv is not None and (len(uv)!=4 or any(type(x) not in (float,int) or not 0<=x<=16 for x in uv)):
            raise ValueError("Unsupported guild computer UV")
    return {stem:sum(f["texture"]=="#"+key for f in faces) for stem,key in BINDINGS.items()}


def original_specs(archive,source_hash=SOURCE_HASH,protected=PROTECTED):
    names=archive.namelist()
    def read_exact(path):
        if names.count(path)!=1 or any(n.lower()==path.lower() and n!=path for n in names):
            raise ValueError("Missing or ambiguous guild computer resource: "+path)
        if any(n.lower()==(path+".mcmeta").lower() for n in names):
            raise ValueError("Metadata-bearing computer image: "+path)
        info=archive.getinfo(path)
        if not 0<info.file_size<=512_000:
            raise ValueError("Unexpected guild computer resource size")
        return archive.read(info)
    counts=inspect_model(json.loads(read_exact(MODEL)))
    for stem,sha in protected.items():
        if digest(read_exact(PREFIX+stem+".png"))!=sha:
            raise ValueError("Protected computer image changed: "+stem)
    specs={}
    for stem,key in BINDINGS.items():
        path=PREFIX+stem+".png"
        data=read_exact(path)
        if digest(data)!=source_hash or dimensions(data)!=(16,16) or not opaque(data):
            raise ValueError("Unapproved computer mount source: "+stem)
        specs[path]={"dimensions":[16,16],"original_sha256":digest(data),
                     "model":MODEL,"texture_key":key,"face_count":counts[stem],"opacity":"opaque"}
    return specs


def catalog(specs):
    expected={PREFIX+stem+".png" for stem in BINDINGS}
    if set(specs)!=expected:
        raise ValueError("Unexpected computer mounting material mapping")
    files={"pack.mcmeta":metadata("HG Hunter Society Office Materials",
            "Optional original computer mounting alloy; SLHS 1.0.11 only"),
           "pack.png":render(MATERIAL,64,64)}
    material=render(MATERIAL,16,16)
    for stem,key in BINDINGS.items():
        path=PREFIX+stem+".png"
        spec=specs[path]
        if (spec.get("dimensions")!=[16,16] or spec.get("texture_key")!=key
                or spec.get("opacity")!="opaque" or spec.get("model")!=MODEL
                or type(spec.get("face_count")) is not int or spec["face_count"]<=0):
            raise ValueError("Unapproved mount mapping")
        files[path]=material
    if not opaque(material):
        raise ValueError("Generated mount is not opaque")
    return files


def load_pinned(root):
    lock=json.loads((root/"pack.lock.json").read_text(encoding="utf-8"))
    mod=next(m for m in lock["mods"] if m["projectID"]==PROJECT_ID)
    if (mod["filename"],mod["size"],mod["sha256"])!=(DONOR_FILENAME,DONOR_SIZE,DONOR_HASH):
        raise ValueError("Hunter Society pin changed")
    jar=root/"addon/.runtime-libs"/DONOR_FILENAME
    verify_pin(jar,DONOR_SIZE,DONOR_HASH)
    with zipfile.ZipFile(jar) as archive:
        return original_specs(archive)


def build(root,output):
    specs=load_pinned(root)
    files=catalog(specs)
    output=Path(output).resolve()
    output.mkdir(parents=True,exist_ok=True)
    target=output/PACK_NAME
    write_zip(target,files)
    manifest={"schema":1,"minecraft":"1.21.1","pack_format":34,
              "donor":{"project_id":PROJECT_ID,"filename":DONOR_FILENAME,"size":DONOR_SIZE,"sha256":DONOR_HASH},
              "provenance":"Original generated graphite alloy. Donor PNGs inspected for dimensions, opacity and digest; no original donor pixels or model included.",
              "protected_resources":{PREFIX+stem+".png":sha for stem,sha in PROTECTED.items()},
              "pack":{"filename":PACK_NAME,"sha256":file_hash(target)},
              "overrides":{path:dict(spec,replacement_sha256=digest(files[path])) for path,spec in specs.items()}}
    (output/"hunter-society-material-manifest.json").write_bytes(json_bytes(manifest))
    gallery=preview([("Hunter Society",stem,LABELS[stem],files[PREFIX+stem+".png"]) for stem in BINDINGS]).decode()
    gallery=gallery.replace("City materials","Hunter Society office materials").replace("City material library","Guild computer mounting alloy")
    gallery=gallery.replace("Original 64px repeating textures.","Original 16px shared mounting material.")
    gallery=gallery.replace("Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
                            "Screen, keyboard, mouse and native operating interfaces remain original.")
    (output/"hunter-society-material-gallery.html").write_text(gallery,encoding="utf-8",newline="\n")
    return manifest


def check():
    specs={PREFIX+stem+".png":{"dimensions":[16,16],"texture_key":key,
            "face_count":6,"opacity":"opaque","model":MODEL} for stem,key in BINDINGS.items()}
    files=catalog(specs)
    if len(files)!=5 or len({digest(files[p]) for p in specs})!=1:
        raise ValueError("Unexpected shared mounting material")
    print("Validated original shared computer mounting material and exact three-path scope.")


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    group=parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--check",action="store_true")
    group.add_argument("--output",type=Path)
    args=parser.parse_args()
    if args.check:check()
    else:print(json.dumps(build(ROOT,args.output),indent=2))
