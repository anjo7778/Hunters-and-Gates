#!/usr/bin/env python3
"""Original optional opaque station-side materials for exact Forgeworks pin."""
import argparse
import hashlib
import json
import math
import struct
import zipfile
import zlib
from pathlib import Path

from generate_city_packs import png, noise, clamp, metadata, json_bytes, write_zip, preview
from generate_slr_compat_pack import verify_pin, dimensions, digest, file_hash

ROOT=Path(__file__).resolve().parents[1]
PACK_NAME="HG-Forgeworks-Materials.zip"
PROJECT_ID=1673957
DONOR_FILENAME="slrforge-1.0.0.jar"
DONOR_SIZE=2177802
DONOR_HASH="2bf2a02b9de6238b6aca423aa7448518cafaa90da550e2bf16cf1d8a8eb46f79"
PREFIX="assets/slrforge/textures/block/"
MATERIALS=[["forge_side","Graphite forge housing",[74,79,88],"brushed"],["gem_cutting_station_side","Precision cutter housing",[83,112,116],"precision"],["mana_anvil_side","Dark mana anvil steel",[61,76,102],"brushed"],["mana_pylon_base_side","Pylon base alloy",[77,69,99],"precision"]]


def opaque(data):
    """Conservatively certify opacity without copying any donor pixels.

    RGB/indexed/grayscale with no transparency chunk are opaque. For ordinary
    noninterlaced 8-bit RGBA/GA, decode only to test the alpha channel. Refuse
    unsupported alpha layouts, transparency chunks and malformed rows.
    """
    w,h=dimensions(data)
    depth,kind,comp,filt,interlace=data[24:29]
    if comp or filt or interlace:
        return False
    offset=8;idat=[];ended=False
    while offset+12<=len(data):
        n=struct.unpack(">I",data[offset:offset+4])[0]
        tag=data[offset+4:offset+8]
        if offset+12+n>len(data):return False
        payload=data[offset+8:offset+8+n]
        if zlib.crc32(tag+payload)!=struct.unpack(">I",data[offset+8+n:offset+12+n])[0]:return False
        if tag==b"tRNS":return False
        if tag==b"IDAT":idat.append(payload)
        if tag==b"IEND":
            ended=True
            break
        offset+=12+n
    if not ended or not idat:return False
    if kind in (0,2,3):return True
    if depth!=8 or kind not in (4,6):return False
    channels=4 if kind==6 else 2
    stride=w*channels
    expected=h*(stride+1)
    decoder=zlib.decompressobj()
    raw=decoder.decompress(b"".join(idat),expected+1)
    if len(raw)!=expected or not decoder.eof or decoder.unconsumed_tail:return False
    prior=bytearray(stride)
    for y in range(h):
        start=y*(stride+1)
        method=raw[start]
        if method>4:return False
        row=bytearray(raw[start+1:start+1+stride])
        for i in range(stride):
            a=row[i-channels] if i>=channels else 0
            b=prior[i]
            c=prior[i-channels] if i>=channels else 0
            if method==1:pred=a
            elif method==2:pred=b
            elif method==3:pred=(a+b)//2
            elif method==4:
                p=a+b-c;pa,pb,pc=abs(p-a),abs(p-b),abs(p-c)
                pred=a if pa<=pb and pa<=pc else b if pb<=pc else c
            else:pred=0
            row[i]=(row[i]+pred)&255
        if any(row[i]!=255 for i in range(channels-1,stride,channels)):return False
        prior=row
    return True


def original_specs(z):
    names=z.namelist()
    models={}
    for name in sorted(names):
        if name.startswith("assets/slrforge/models/block/") and name.endswith(".json"):
            info=z.getinfo(name)
            if not 0<info.file_size<=512_000:raise ValueError("Oversized station model")
            model=json.loads(z.read(info))
            if isinstance(model,dict):models[name]=model
    specs={}
    for stem,label,base,style in MATERIALS:
        path=PREFIX+stem+".png"
        if names.count(path)!=1 or any(n.lower()==path.lower() and n!=path for n in names):
            raise ValueError("Missing or ambiguous Forgeworks side material: "+path)
        if path+".mcmeta" in names:raise ValueError("Animated station material not approved: "+path)
        info=z.getinfo(path)
        if not 0<info.file_size<=2_000_000:raise ValueError("Oversized native station texture")
        source=z.read(info)
        w,h=dimensions(source)
        if not opaque(source):raise ValueError("Nonopaque or unsupported station material: "+path)
        target="slrforge:block/"+stem
        bindings=[name for name,model in models.items()
                  if isinstance(model.get("textures"),dict) and target in model["textures"].values()]
        if not bindings:raise ValueError("No conventional block-model texture binding: "+path)
        specs[path]={"dimensions":[w,h],"original_sha256":digest(source),"model_bindings":bindings,
                     "opacity":"opaque"}
    return specs


def render(material,width,height):
    stem,label,base,style=material
    rows=[]
    for y in range(height):
        row=[]
        for x in range(width):
            u=(x+.5)*64/width;v=(y+.5)*64/height
            xx=int(u)%64;yy=int(v)%64
            # Restrained, continuous brushed alloy. No status LEDs, glyphs,
            # bars, fictional vents, or fake emissive heat on side surfaces.
            edge=min(u,v,64-u,64-v)
            brushing=(noise(0,yy,701)-.5)*10+(noise(xx,yy,709)-.5)*3
            reflection=4*math.cos(2*math.pi*u/64)
            delta=brushing+reflection
            if edge<1.5:delta-=16
            elif edge<3:delta+=8
            if style=="precision" and 6<v<58 and (5<u<6.5 or 57.5<u<59):delta-=9
            row.append(tuple(clamp(c+delta) for c in base)+(255,))
        rows.append(row)
    return png(rows)


def catalog(specs):
    paths={PREFIX+m[0]+".png" for m in MATERIALS}
    if set(specs)!=paths:raise ValueError("Unexpected Forgeworks material mapping")
    files={"pack.mcmeta":metadata("HG Forgeworks Materials","Optional original station-side alloys; Forgeworks 1.0.0 only"),
           "pack.png":render(MATERIALS[0],64,64)}
    for m in MATERIALS:
        path=PREFIX+m[0]+".png"
        spec=specs[path]
        w,h=spec["dimensions"]
        if not 16<=w<=512 or not 16<=h<=512 or max(w,h)>2*min(w,h):raise ValueError("Unsupported station dimensions")
        if spec.get("opacity")!="opaque" or not spec.get("model_bindings"):raise ValueError("Unapproved station binding")
        files[path]=render(m,w,h)
        if not opaque(files[path]) or dimensions(files[path])!=(w,h):raise ValueError("Generated material invalid")
    return files


def load_pinned(root):
    lock=json.loads((root/"pack.lock.json").read_text())
    mod=next(m for m in lock["mods"] if m["projectID"]==PROJECT_ID)
    if (mod["filename"],mod["size"],mod["sha256"])!=(DONOR_FILENAME,DONOR_SIZE,DONOR_HASH):
        raise ValueError("Forgeworks pin changed")
    path=root/"addon/.runtime-libs"/DONOR_FILENAME
    verify_pin(path,DONOR_SIZE,DONOR_HASH)
    with zipfile.ZipFile(path) as z:return original_specs(z)


def build(root,output):
    specs=load_pinned(root)
    files=catalog(specs)
    output=Path(output).resolve()
    output.mkdir(parents=True,exist_ok=True)
    write_zip(output/PACK_NAME,files)
    manifest={"schema":1,"minecraft":"1.21.1","pack_format":34,
              "donor":{"project_id":PROJECT_ID,"filename":DONOR_FILENAME,"size":DONOR_SIZE,"sha256":DONOR_HASH},
              "provenance":"Original opaque alloy materials. Donor pixels only inspected for opacity; no donor pixels or model data shipped in ZIP.",
              "pack":{"filename":PACK_NAME,"sha256":file_hash(output/PACK_NAME)},
              "overrides":{path:dict(spec,replacement_sha256=digest(files[path])) for path,spec in specs.items()}}
    (output/"forgeworks-material-manifest.json").write_bytes(json_bytes(manifest))
    gallery=preview([("Forgeworks",m[0],m[1],render(m,64,64)) for m in MATERIALS]).decode()
    gallery=gallery.replace("City materials","Forgeworks materials").replace("City material library","Forgeworks station-side materials")
    gallery=gallery.replace("Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
                            "Original alloy masters. Existing machine models, operating lights and behavior are unchanged.")
    (output/"forgeworks-material-gallery.html").write_text(gallery,encoding="utf-8",newline="\n")
    return manifest


def check():
    specs={PREFIX+m[0]+".png":{"dimensions":[32,32],"opacity":"opaque","model_bindings":["synthetic-test-only"]} for m in MATERIALS}
    files=catalog(specs)
    if len(files)!=6 or len({digest(files[p]) for p in specs})!=4:raise ValueError("Invalid original station material library")
    print("Validated four original station material masters; actual donor bindings require the pinned JAR.")


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    group=parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--check",action="store_true")
    group.add_argument("--output",type=Path)
    args=parser.parse_args()
    if args.check:check()
    else:print(json.dumps(build(ROOT,args.output),indent=2))
