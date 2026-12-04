"""Verify exact uploaded voxel GLB geometry and reproduce its packed Minecraft source."""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import struct
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE_ROOT = "Voxel_Weapons_Loot_171_RPG_Items_Icon_Renders/"
DIR = ("west", "east", "down", "up", "north", "south")

def sha(data):
    return hashlib.sha256(data).hexdigest()

def extract(raw):
    if len(raw) > 4_000_000 or raw[:4] != b"glTF":
        raise ValueError("Invalid or oversized GLB")
    version, length, json_len = struct.unpack_from("<III", raw, 4)
    if version != 2 or length != len(raw) or raw[16:20] != b"JSON":
        raise ValueError("Invalid GLB header")
    d = json.loads(raw[20:20+json_len])
    bin_offset = 20 + json_len
    blen, btype = struct.unpack_from("<I4s", raw, bin_offset)
    b = raw[bin_offset+8:]
    if btype != b"BIN\x00" or len(b) != blen:
        raise ValueError("Invalid GLB binary chunk")
    if len(d["nodes"]) != 1 or set(d["nodes"][0]) != {"name","mesh"}:
        raise ValueError("Unsupported transforms")
    if len(d["meshes"]) != 1 or len(d["meshes"][0]["primitives"]) != 1:
        raise ValueError("Unsupported mesh structure")
    prim = d["meshes"][0]["primitives"][0]
    if prim.get("mode",4) != 4:
        raise ValueError("Expected triangles")
    def view(i):
        v = d["bufferViews"][i]
        if v["buffer"] != 0 or "byteStride" in v:
            raise ValueError("Unsupported buffer view")
        off,n = v.get("byteOffset",0),v["byteLength"]
        if off < 0 or n < 0 or off+n > len(b):
            raise ValueError("Buffer bounds")
        return b[off:off+n]
    def accessor(i):
        a = d["accessors"][i]
        if a.get("byteOffset",0) != 0 or "sparse" in a or a.get("normalized",False):
            raise ValueError("Unsupported accessor")
        f = "<" + {5126:"f",5125:"I",5123:"H"}[a["componentType"]] * {"SCALAR":1,"VEC2":2,"VEC3":3}[a["type"]]
        payload = view(a["bufferView"])
        if len(payload) != struct.calcsize(f)*a["count"]:
            raise ValueError("Accessor length mismatch")
        return list(struct.iter_unpack(f,payload))
    p,n,uv = [accessor(prim["attributes"][key]) for key in ("POSITION","NORMAL","TEXCOORD_0")]
    idx = accessor(prim["indices"])
    if len(p)%4 or not len(p)==len(n)==len(uv) or len(idx)!=len(p)//4*6:
        raise ValueError("Not a quad mesh")
    result = bytearray()
    for i in range(0,len(p),4):
        pos,norm,tex=p[i:i+4],n[i:i+4],uv[i:i+4]
        if [x[0] for x in idx[i//4*6:i//4*6+6]] != [i,i+1,i+2,i,i+2,i+3] or len(set(norm))!=1 or len(set(tex))!=1:
            raise ValueError("Unexpected quad layout")
        xyz=[round(x*20) for x in (*map(min,zip(*pos)),*map(max,zip(*pos)))]
        if any(abs(x*20-round(x*20))>1e-4 for v in pos for x in v):
            raise ValueError("Unexpected grid")
        normal=norm[0]
        axes=[k for k in range(3) if abs(normal[k])==1]
        if len(axes)!=1 or sum(abs(x) for x in normal)!=1:
            raise ValueError("Non-axis-aligned normal")
        a=axes[0]
        if xyz[a]!=xyz[a+3] or any(xyz[k]>=xyz[k+3] for k in range(3) if k!=a):
            raise ValueError("Nonrectangular face bounds")
        corners={tuple(round(v*20) for v in q) for q in pos}
        if len(corners)!=4 or any(any(q[k] not in (xyz[k],xyz[k+3]) for k in range(3)) for q in corners):
            raise ValueError("Invalid rectangle corners")
        u,v=tex[0]
        if not(0<=u<1 and 0<=v<1) or abs(u*8%1-.5)>1e-5 or abs(v*8%1-.5)>1e-5:
            raise ValueError("Non-palette UV")
        result.extend(x+128 for x in (*xyz,a*2+int(normal[a]>0),int(u*8)+8*int(v*8)))
    if len(d["images"])!=1 or d["images"][0]["mimeType"]!="image/png":
        raise ValueError("Expected one embedded PNG")
    palette=view(d["images"][0]["bufferView"])
    if palette[:8]!=b"\x89PNG\r\n\x1a\n" or palette[16:24]!=struct.pack(">II",128,128):
        raise ValueError("Unexpected palette dimensions")
    return base64.b64encode(result).decode(), palette

def elements(entry):
    raw=[x-128 for x in base64.b64decode(entry["packed"],validate=True)]
    if len(raw)!=8*entry["face_count"]:
        raise ValueError("Face count mismatch")
    result=[]
    for i in range(0,len(raw),8):
        f=raw[i:i+8]
        d,tile=f[6:]
        a=d//2
        if not 0<=d<6 or not 0<=tile<64 or f[a]!=f[a+3]:
            raise ValueError("Invalid packed face")
        def coords(v):
            return [round(8+(x-(entry["grip"] if j==1 else -1 if j==2 else 0))*.24,4) for j,x in enumerate(v)]
        lo,hi=coords(f[:3]),coords(f[3:6])
        if d%2: lo[a]=round(lo[a]-.001,4)
        else: hi[a]=round(hi[a]+.001,4)
        u,v=tile%8*2,tile//8*2
        result.append({"from":lo,"to":hi,"faces":{DIR[d]:{"uv":[u+.25,v+.25,u+1.75,v+1.75],"texture":"#palette"}}})
    return result

def verify(archive, root=ROOT):
    catalogue=json.loads((root/"asset-library/phase6-weapon-faces.json").read_text())
    with archive.open("rb") as f:
        if hashlib.file_digest(f,"sha256").hexdigest()!=catalogue["source_archive_sha256"]:
            raise ValueError("Source archive hash mismatch")
    with zipfile.ZipFile(archive) as z:
        for entry in catalogue["entries"]:
            info=z.getinfo(SOURCE_ROOT+"GLB/"+entry["source"]+".glb")
            if info.file_size>4_000_000:
                raise ValueError("Oversized source")
            raw=z.read(info)
            if sha(raw)!=entry["source_sha256"]:
                raise ValueError("Source mesh hash mismatch")
            packed,palette=extract(raw)
            if packed!=entry["packed"] or sha(palette)!=catalogue["palette_sha256"]:
                raise ValueError("Derived source or palette mismatch")
            model=json.loads((root/"addon/src/main/resources/assets/huntersgates/models/item"/(entry["id"]+".json")).read_text())
            if model["elements"]!=elements(entry):
                raise ValueError("Derived model mismatch")
    return len(catalogue["entries"])

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("archive",type=Path)
    print(f"Verified {verify(p.parse_args().archive)} source-derived weapon models.")
