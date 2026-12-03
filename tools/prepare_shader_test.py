#!/usr/bin/env python3
"""Stage immutable shader test artifacts outside the managed pack and user profile."""
from __future__ import annotations
import argparse
import hashlib
import json
import os
import re
import tempfile
import urllib.parse
from pathlib import Path

from audit_shader_candidates import checked_url, fetch, archive_metadata, MAX_ARTIFACT

ROOT=Path(__file__).resolve().parents[1]
ROLES={"iris","sodium","complementary","photon"}
MODE_ROLES={"iris-off":{"iris","sodium"},"complementary":{"iris","sodium","complementary"},
            "photon":{"iris","sodium","photon"}}


def validate_lock(lock):
    if (lock.get("schema")!=1 or lock.get("minecraft")!="1.21.1"
            or lock.get("neoforge")!="21.1.259"
            or lock.get("scope")!="disposable client test only; not managed delivery"):
        raise ValueError("Unexpected shader test lock identity")
    items=lock["artifacts"]
    if len(items)!=4 or {a.get("role") for a in items}!=ROLES:
        raise ValueError("Unexpected shader artifact set")
    seen=set()
    for a in items:
        name=a["filename"]
        suffix=".jar" if a["role"] in {"iris","sodium"} else ".zip"
        if (not re.fullmatch(r"[A-Za-z0-9_.+ -]{1,150}",name)
                or name.startswith(".") or Path(name).name!=name or Path(name).suffix!=suffix
                or name.lower() in seen):
            raise ValueError("Invalid shader test filename")
        seen.add(name.lower())
        if any(not re.fullmatch(r"[A-Za-z0-9]{8}",a[k]) for k in ("project_id","version_id")):
            raise ValueError("Invalid shader artifact identity")
        if type(a["size"]) is not int or not 0<a["size"]<=MAX_ARTIFACT:
            raise ValueError("Invalid shader artifact size")
        for key,n in (("sha1",40),("sha256",64),("sha512",128)):
            if not re.fullmatch("[0-9a-f]{"+str(n)+"}",a[key]):
                raise ValueError("Invalid locked artifact digest")
        checked_url(a["url"],"cdn.modrinth.com")
        expected="/data/"+a["project_id"]+"/versions/"+a["version_id"]+"/"+name
        if urllib.parse.unquote(urllib.parse.urlsplit(a["url"]).path)!=expected:
            raise ValueError("Shader URL does not match locked version")
    return {a["role"]:a for a in items}


def verify_bytes(a,data):
    if len(data)!=a["size"] or any(hashlib.new(k,data).hexdigest()!=a[k]
                                      for k in ("sha1","sha256","sha512")):
        raise ValueError("Pinned shader artifact bytes differ: "+a["role"])
    metadata=archive_metadata(a["role"],data)
    if a["role"] in {"iris","sodium"}:
        if metadata["declared_version"]!=a["declared_version"]:
            raise ValueError("Pinned internal mod version changed")
        minecraft=[d["versionRange"] for d in metadata["dependencies"]
                   if d.get("modId")=="minecraft" and d.get("type")=="required"]
        if minecraft!=[a["minecraft_range"]]:
            raise ValueError("Pinned Minecraft dependency metadata changed")
    return metadata


def prepare(root=ROOT,mode="iris-off",fetcher=fetch):
    root=Path(root).resolve()
    items=validate_lock(json.loads((root/"addon/shader-test.lock.json").read_text(encoding="utf-8")))
    if mode not in MODE_ROLES:
        raise ValueError("Unknown shader experiment")
    destination=root/"addon/.shader-test-libs"
    if destination.resolve()!=destination:
        raise ValueError("Shader test directory cannot be a symlink")
    destination.mkdir(parents=True,exist_ok=True)
    result=[]
    for role in sorted(MODE_ROLES[mode]):
        a=items[role]
        path=destination/a["filename"]
        if path.is_symlink():
            raise ValueError("Shader test artifact path cannot be a symlink")
        data=path.read_bytes() if path.is_file() and path.stat().st_size==a["size"] else b""
        if not data or hashlib.sha256(data).hexdigest()!=a["sha256"]:
            data=fetcher(a["url"],a["size"],"cdn.modrinth.com")
        verify_bytes(a,data)
        if not path.is_file() or path.read_bytes()!=data:
            with tempfile.NamedTemporaryFile(dir=destination,delete=False) as stream:
                temporary=Path(stream.name)
                stream.write(data)
            try:os.replace(temporary,path)
            finally:temporary.unlink(missing_ok=True)
        result.append(path)
        print("Staged test-only",role,a["filename"],a["sha256"],flush=True)
    return result


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mode",choices=tuple(MODE_ROLES),default="iris-off")
    args=parser.parse_args()
    prepare(mode=args.mode)
