#!/usr/bin/env python3
"""Generate original optional replacements for a narrowly pinned SLR icon set.

Only metadata, paths, source dimensions and digests are read from donor JARs.
No donor art, code, model, sound or bytecode is copied into the pack.
"""
import argparse
import hashlib
import json
import math
import re
import struct
import sys
import zipfile
from pathlib import Path

from generate_city_packs import png, json_bytes, metadata, write_zip, preview, clamp

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/"tools"))
from packlib import PackError, dependency_identity

PACK_NAME="HG-SLR-Skill-Art.zip"
PROJECT_ID=1003429
DONOR_FILENAME="SLR1.3.3.jar"
DONOR_SIZE=42573194
DONOR_HASH="06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb"
PREFIX="assets/sololeveling/textures/screens/"
ART=[{"stem":"icon_magicmissiles","label":"Magic missiles","rgb":[149,205,255],"lines":[[[5,22],[17,10],[20,7]],[[13,19],[24,8]],[[13,27],[26,14]],[[17,10],[13,10]],[[20,7],[20,12]],[[24,8],[24,13]],[[26,14],[21,14]]],"dots":[[9,13,1],[22,23,1.2]]},{"stem":"icon_shadowstep","label":"Shadow step","rgb":[201,151,255],"lines":[[[7,22],[12,12],[17,8],[21,11],[20,16],[15,20],[19,26]],[[12,12],[8,10]],[[17,15],[24,15],[21,18]],[[24,15],[21,12]],[[4,27],[12,27]],[[23,5],[28,5],[28,12]]],"dots":[[17,6,2]]},{"stem":"icon_telekinesis","label":"Telekinesis","rgb":[106,231,225],"lines":[[[8,23],[8,15],[11,14],[12,19],[12,10],[15,9],[15,17],[16,8],[19,9],[19,18],[21,12],[24,13],[23,22],[19,26],[12,26],[8,23]],[[5,7],[9,5],[13,5]],[[24,5],[28,9],[28,13]]],"dots":[[16,4,1.5]]},{"stem":"icon_swordbeam","label":"Sword beam","rgb":[255,222,151],"lines":[[[6,24],[21,9],[27,4],[23,13],[11,26]],[[5,19],[13,27]],[[8,25],[4,29]],[[14,10],[24,2]],[[20,22],[30,12]],[[23,27],[29,21]]],"dots":[]},{"stem":"icon_slashfury","label":"Slash fury","rgb":[255,153,154],"lines":[[[5,24],[11,12],[18,6],[26,4]],[[7,28],[17,20],[23,12],[26,4]],[[15,29],[25,23],[29,16]],[[4,16],[8,8],[13,4]]],"dots":[[27,7,1],[6,25,1]]},{"stem":"icon_groundslam","label":"Ground slam","rgb":[255,194,111],"lines":[[[11,4],[21,4],[21,12],[18,15],[18,20],[14,20],[14,15],[11,12],[11,4]],[[16,20],[7,27],[13,25],[16,29],[19,25],[25,27],[16,20]],[[3,23],[7,21]],[[25,21],[29,23]],[[16,2],[16,6]]],"dots":[]}]


def digest(data):
    return hashlib.sha256(data).hexdigest()


def file_hash(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream,"sha256").hexdigest()


def verify_pin(path, size, sha):
    if (not path.is_file() or path.stat().st_size!=size or file_hash(path)!=sha):
        raise ValueError("Donor JAR does not match its exact verified pin: "+path.name)


def dimensions(data):
    if len(data)<33 or data[:8]!=b"\x89PNG\r\n\x1a\n" or data[8:16]!=b"\0\0\0\rIHDR":
        raise ValueError("Invalid native PNG header")
    w,h=struct.unpack(">II",data[16:24])
    if not 16<=w<=512 or not 16<=h<=512 or max(w,h)>min(w,h)*2:
        raise ValueError("Unsupported native icon dimensions")
    return w,h


def original_specs(archive):
    """A metadata-only inspection. Refuse missing, ambiguous or animated targets."""
    result={}
    names=archive.namelist()
    for art in ART:
        path=PREFIX+art["stem"]+".png"
        if names.count(path)!=1 or any(n.lower()==path.lower() and n!=path for n in names):
            raise ValueError("Missing or ambiguous pinned SLR icon: "+path)
        if path+".mcmeta" in names:
            raise ValueError("Animated or metadata-bearing icon not approved: "+path)
        info=archive.getinfo(path)
        if not 0<info.file_size<=2_000_000:
            raise ValueError("Unexpected donor icon size: "+path)
        source=archive.read(info)
        result[path]={"dimensions":list(dimensions(source)),"original_sha256":digest(source)}
    return result


def line_distance(x,y,a,b):
    dx,dy=b[0]-a[0],b[1]-a[1]
    t=max(0,min(1,((x-a[0])*dx+(y-a[1])*dy)/(dx*dx+dy*dy or 1)))
    return math.hypot(x-a[0]-dx*t,y-a[1]-dy*t)


def master(art):
    """64px original line art, with colored fill, bright center and a soft rim."""
    rows=[]
    rgb=art["rgb"]
    segments=[(a,b) for line in art["lines"] for a,b in zip(line,line[1:])]
    for y in range(64):
        row=[]
        for x in range(64):
            xx=(x+.5)/2;yy=(y+.5)/2
            # Original rectangular icon frame with a transparent 1.5px margin.
            edge=min(xx,yy,32-xx,32-yy)
            if edge<1.0:
                row.append((0,0,0,0));continue
            d=min([line_distance(xx,yy,a,b) for a,b in segments]+
                  [max(0,math.hypot(xx-cx,yy-cy)-r+.6) for cx,cy,r in art["dots"]])
            gradient=max(0,1-math.hypot(xx-16,yy-16)/24)
            base=(12+round(10*gradient),18+round(16*gradient),28+round(24*gradient))
            if edge<1.7:
                row.append(tuple(clamp(c*.47) for c in rgb)+(255,));continue
            if d<.65:
                row.append(tuple(clamp(c*.36+255*.64) for c in rgb)+(255,))
            elif d<1.35:
                row.append(tuple(rgb)+(255,))
            elif d<2.35:
                amount=.24*(2.35-d)
                row.append(tuple(clamp(a+(b-a)*amount) for a,b in zip(base,rgb))+(255,))
            else:
                row.append(tuple(base)+(255,))
        rows.append(row)
    return rows


def render(art,width,height):
    # Preserve native aspect ratio and pixel dimensions. Artwork is generated
    # independently; we never scale the donor image itself.
    rows=master(art)
    scale=min(width,height)/64
    ox=(width-64*scale)/2;oy=(height-64*scale)/2
    result=[]
    for y in range(height):
        row=[]
        for x in range(width):
            u=int(math.floor((x+.5-ox)/scale));v=int(math.floor((y+.5-oy)/scale))
            row.append(rows[v][u] if 0<=u<64 and 0<=v<64 else (0,0,0,0))
        result.append(row)
    return png(result)


def catalog(specs):
    expected={PREFIX+a["stem"]+".png" for a in ART}
    if set(specs)!=expected:
        raise ValueError("Unexpected compatibility mapping")
    files={"pack.mcmeta":metadata("HG SLR Skill Art","Optional original skill icons; SLR 1.3.3 only")}
    files["pack.png"]=render(ART[3],64,64)
    for art in ART:
        path=PREFIX+art["stem"]+".png"
        w,h=specs[path]["dimensions"]
        if not 16<=w<=512 or not 16<=h<=512 or max(w,h)>min(w,h)*2:
            raise ValueError("Unsupported replacement dimensions")
        files[path]=render(art,w,h)
        if dimensions(files[path])!=(w,h):
            raise ValueError("Native dimensions changed")
    return files


def load_pinned(root):
    lock=json.loads((root/"pack.lock.json").read_text(encoding="utf-8"))
    mod=next(m for m in lock["mods"] if m["projectID"]==PROJECT_ID)
    if (mod["filename"],mod["size"],mod["sha256"])!=(DONOR_FILENAME,DONOR_SIZE,DONOR_HASH):
        raise ValueError("SLR pack pin changed; review the compatibility mapping")
    jar=root/"addon/.runtime-libs"/DONOR_FILENAME
    verify_pin(jar,DONOR_SIZE,DONOR_HASH)
    with zipfile.ZipFile(jar) as archive:
        return original_specs(archive)


def locked_mods(root):
    """Merge exact donor pins without treating a Modrinth ID as a CurseForge ID."""
    mods={}
    for path in ("pack.lock.json","addon/dependencies.lock.json"):
        lock=json.loads((root/path).read_text(encoding="utf-8"))
        for m in lock["mods"]+lock.get("external_runtime",[]):
            try:identity=dependency_identity(m)
            except PackError as error:raise ValueError("Invalid visual donor project identity") from error
            previous=mods.get(identity)
            if previous and any(m[k]!=previous[k] for k in ("filename","size","sha256")):
                raise ValueError("Conflicting donor lock identity")
            mods[identity]=m
    return mods


def inventory(root):
    """Bounded read-only inventory of the actually locked mod files."""
    records=[]
    for identity,m in sorted(locked_mods(root).items()):
        name=m["filename"]
        if Path(name).name!=name or not re.fullmatch(r"[a-f0-9]{64}",m["sha256"]):
            raise ValueError("Unsafe donor pin")
        path=root/"addon/.runtime-libs"/name
        verify_pin(path,m["size"],m["sha256"])
        with zipfile.ZipFile(path) as z:
            names=sorted(n for n in z.namelist() if n.startswith("assets/") and not n.endswith("/"))
            # Inspect names, not donor art. Dungeon mods may store environment
            # textures outside textures/block; do not infer bindings from names.
            models=[n for n in names if "/models/block/" in n and n.endswith(".json")]
            blockstates=[n for n in names if "/blockstates/" in n and n.endswith(".json")]
            geos=[n for n in names if ("/geo/" in n or "/geckolib/models/" in n) and n.endswith(".json")]
        textures=[n for n in names if "/textures/" in n and n.endswith(".png")]
        computer_audit=None
        if identity==("curseforge",1686831):
            model_path="assets/hunter_society/models/block/guild_computer.json"
            with zipfile.ZipFile(path) as archive:
                model=json.loads(archive.read(model_path))
                bindings=model.get("textures",{})
                face_count=0;keys=set();uv_min=16.0;uv_max=0.0
                for element in model.get("elements",[]):
                    for face in element.get("faces",{}).values():
                        face_count+=1
                        keys.add(face.get("texture",""))
                        for uv in face.get("uv",[]):
                            if isinstance(uv,(int,float)):
                                uv_min=min(uv_min,uv);uv_max=max(uv_max,uv)
                images=[]
                for resource in textures:
                    if "/textures/block/computer/" not in resource:continue
                    image=archive.read(resource)
                    if len(image)>=33 and image[:8]==b"\x89PNG\r\n\x1a\n":
                        images.append({"path":resource,"dimensions":list(struct.unpack(">II",image[16:24])),
                                       "png_color_type":image[25],"sha256":digest(image),
                                       "metadata":resource+".mcmeta" in names})
                computer_audit={"model":model_path,"bindings":bindings,"face_count":face_count,
                                "face_texture_keys":sorted(keys),"uv_range":[uv_min,uv_max],
                                "images":images,"status":"inspection_only_no_overrides"}
        record={"project_id":m.get("projectID"),"filename":name,"sha256":m["sha256"],
                        "namespaces":sorted({n.split("/")[1] for n in names if len(n.split("/"))>2}),
                        "asset_count":len(names),"texture_count":len(textures),
                        "guild_computer_audit":computer_audit,
                        "block_model_count":len(models),"blockstate_count":len(blockstates),"geo_count":len(geos),
                        "block_model_candidates":models[:80],"blockstate_candidates":blockstates[:80],
                        "material_name_candidates":[n for n in textures if re.search(r"(?:floor|wall|brick|stone|tile|pillar|plank|metal|wood|pavement)",n.rsplit("/",1)[-1],re.I)][:80],
                        "block_candidates":[n for n in textures if "/textures/block/" in n][:64],
                        "gui_candidates":[n for n in textures if any(p in n for p in
                                          ("/textures/gui/","/textures/screens/","/textures/hud/"))][:64]}
        if "modrinthProjectID" in m:
            record.update(modrinth_project_id=m["modrinthProjectID"],modrinth_version_id=m["modrinthVersionID"])
        records.append(record)
    return {"schema":1,"scope":"read-only names/counts from exact locked JARs; not approved overrides","mods":records}


def build(root,output):
    specs=load_pinned(root)
    files=catalog(specs)
    output=Path(output).resolve()
    output.mkdir(parents=True,exist_ok=True)
    write_zip(output/PACK_NAME,files)
    manifest={"schema":1,"minecraft":"1.21.1","pack_format":34,
        "donor":{"project_id":PROJECT_ID,"filename":DONOR_FILENAME,"size":DONOR_SIZE,"sha256":DONOR_HASH},
        "provenance":"Original procedural artwork; donor PNGs inspected for dimensions and hashes only.",
        "pack":{"filename":PACK_NAME,"sha256":file_hash(output/PACK_NAME)},
        "overrides":{path:dict(spec,replacement_sha256=digest(files[path])) for path,spec in specs.items()}}
    (output/"slr-skill-art-manifest.json").write_bytes(json_bytes(manifest))
    desc=[("SLR skill artwork",a["stem"],a["label"],render(a,64,64)) for a in ART]
    gallery=preview(desc).decode().replace("City materials","SLR skill artwork").replace(
        "City material library","Native SLR skill artwork").replace(
        "Original 64px repeating textures. These are actual generated texture swatches, not Minecraft screenshots.",
        "Original icon design masters. Pack images retain the pinned donor's native dimensions.").replace(
        "Road marks are top-face textures; the underlying blocks and their behavior are unchanged.",
        "Optional artwork only; no skill behavior or access changes.").replace(
        "background-size:74px 74px","background-size:contain;background-repeat:no-repeat;background-position:center")
    (output/"slr-skill-art-gallery.html").write_text(gallery,encoding="utf-8",newline="\n")
    (output/"mod-visual-inventory.json").write_bytes(json_bytes(inventory(root)))
    return manifest


def check():
    specs={PREFIX+a["stem"]+".png":{"dimensions":[64,64]} for a in ART}
    files=catalog(specs)
    if len(files)!=8 or len({digest(files[p]) for p in specs})!=6:
        raise ValueError("Original skill-art catalog failed")
    print("Validated six original SLR artwork masters. Exact donor validation requires pinned JAR.")


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    group=parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--check",action="store_true")
    group.add_argument("--output",type=Path)
    args=parser.parse_args()
    if args.check:check()
    else:print(json.dumps(build(ROOT,args.output),indent=2))
