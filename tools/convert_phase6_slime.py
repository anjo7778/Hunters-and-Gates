"""Reproduce the licensed GreenBlob mesh and 20 Hz skinning payload.
Offline optional dependencies: NumPy 2.3.5 and SciPy 1.17.0.
No third-party runtime dependency is added to the Minecraft addon.
"""
import argparse
import base64
import hashlib
import json
import math
from pathlib import Path
import struct
import zipfile
import zlib

ARCHIVE_SHA="b661df3f6c24a10bafc9c613b2838e9c25eadc63992dac5127acc9c12c95be76"
MEMBER="Ultimate Monsters/Blob/glTF/GreenBlob.gltf"
MEMBER_SHA="e2d2049ebe8d243bd0f60a3f48a7e174444f641ebc40cbea2f6c23cb97a82519"
RAW_SHA="754da9ea1495f53bcb8a25dc61c950d53e1aa702c0a7c8114b4de224d564ead1"
PACKED_SHA="5362277cc252ae3c84315b1999878b0b618dee84ef2f26d3b94b0587e62c5d96"
LICENSE="Ultimate Monsters/License.txt"
LICENSE_SHA="de990ef6fc68cffd7fd1ae342c4d0c823b541b8848d8f76bca5d3339f4de6f6e"
ROOT=Path(__file__).resolve().parents[1]

def sha(data): return hashlib.sha256(data).hexdigest()

def convert(archive):
    import numpy as np
    from scipy.spatial.transform import Rotation,Slerp
    with archive.open("rb") as f:
        if hashlib.file_digest(f,"sha256").hexdigest()!=ARCHIVE_SHA:
            raise ValueError("Unexpected source archive hash")
    with zipfile.ZipFile(archive) as z:
        raw=z.read(MEMBER)
        license_bytes=z.read(LICENSE)
    if sha(raw)!=MEMBER_SHA or sha(license_bytes)!=LICENSE_SHA:
        raise ValueError("Unexpected source model or license hash")
    d=json.loads(raw)
    b=base64.b64decode(d["buffers"][0]["uri"].split(",")[1],validate=True)
    def view(i):
        v=d["bufferViews"][i];off=v.get("byteOffset",0)
        return b[off:off+v["byteLength"]]
    def acc(i):
        a=d["accessors"][i]
        c={"SCALAR":1,"VEC2":2,"VEC3":3,"VEC4":4,"MAT4":16}[a["type"]]
        typ={5126:"<f4",5121:"u1",5123:"<u2"}[a["componentType"]]
        return np.frombuffer(view(a["bufferView"]),dtype=typ,count=a["count"]*c,offset=a.get("byteOffset",0)).reshape(-1,c)
    verts=[]; lookup={}; indices=[]
    for mesh in d["meshes"]:
        p=mesh["primitives"][0];a=p["attributes"];v=[]
        for pos,n,uv,j,w in zip(*(acc(a[k]) for k in ("POSITION","NORMAL","TEXCOORD_0","JOINTS_0","WEIGHTS_0"))):
            weights=np.rint(w*255).astype(int);weights[np.argmax(weights)]+=255-sum(weights)
            vertex=struct.pack("<3h3b2H4B4B",*np.rint(pos*4096).astype(int),*np.rint(n*127).astype(int),*np.rint(uv*65535).astype(int),*j,*weights)
            if vertex not in lookup:lookup[vertex]=len(verts);verts.append(vertex)
            v.append(lookup[vertex])
        indices.extend(v[i] for i in acc(p["indices"]).flatten())
    parents={c:i for i,n in enumerate(d["nodes"]) for c in n.get("children",[])}
    joints=d["skins"][0]["joints"]
    inv=acc(d["skins"][0]["inverseBindMatrices"]).reshape(-1,4,4).transpose(0,2,1)
    def mat(t,r,s):
        m=np.eye(4);m[:3,:3]=Rotation.from_quat(r).as_matrix()@np.diag(s);m[:3,3]=t;return m
    frames=[]
    for name in ("Idle","Walk","Bite_Front","HitRecieve","Death"):
        a=next(x for x in d["animations"] if x["name"]==name)
        tracks={};duration=0
        for c in a["channels"]:
            s=a["samplers"][c["sampler"]];times=acc(s["input"]).flatten();values=acc(s["output"])
            duration=max(duration,float(times[-1]))
            tracks[c["target"]["node"],c["target"]["path"]]=(times,values)
        count=math.ceil(duration*20-1e-5)+1;data=[]
        for t in np.linspace(0,duration,count):
            memo={}
            def world(i):
                if i in memo:return memo[i]
                node=d["nodes"][i];params=[]
                for path,default in (("translation",[0,0,0]),("rotation",[0,0,0,1]),("scale",[1,1,1])):
                    tr=tracks.get((i,path));v=node.get(path,default)
                    if tr:
                        tt,vv=tr;time=np.clip(t,tt[0],tt[-1])
                        v=Slerp(tt,Rotation.from_quat(vv))([time]).as_quat()[0] if path=="rotation" else np.array([np.interp(time,tt,vv[:,k]) for k in range(vv.shape[1])])
                    params.append(v)
                local=mat(*params);memo[i]=world(parents[i])@local if i in parents else local;return memo[i]
            palette=np.array([world(i)@m for i,m in zip(joints,inv)])[:,:3,:]
            q=np.rint(palette*4096)
            if np.max(np.abs(q))>=32768:raise ValueError("Joint matrix out of range")
            data.append(q.astype("<i2").tobytes())
        frames.append((count,b"".join(data)))
    raw=struct.pack("<HH",len(verts),len(indices))+b"".join(verts)+struct.pack("<"+"H"*len(indices),*indices)+b"".join(struct.pack("<H",count)+data for count,data in frames)
    if sha(raw)!=RAW_SHA:raise ValueError("Converted canonical payload differs from reviewed source")
    return raw,view(d["images"][0]["bufferView"]),license_bytes

def verify(archive,root=ROOT):
    raw,atlas,notice=convert(archive)
    assets=root/"addon/src/main/resources/assets/huntersgates"
    parts=assets/"meshes/bestiary/green_slime"
    packed=b"".join(base64.b64decode(json.loads((parts/f"part_{i}.json").read_text())["data"],validate=True) for i in range(4))
    if sha(packed)!=PACKED_SHA or zlib.decompress(packed)!=raw:
        raise ValueError("Committed mesh is not source-derived")
    if (assets/"textures/entity/bestiary/green_slime.png").read_bytes()!=atlas:
        raise ValueError("Embedded atlas differs")
    if (root/"asset-library/licenses/QuaterniusMonsters-CC0.txt").read_bytes()!=notice:
        raise ValueError("License notice differs")
    return len(raw)

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("archive",type=Path)
    print(f"Verified {verify(p.parse_args().archive)} canonical source-derived mesh bytes.")
