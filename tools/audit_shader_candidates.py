#!/usr/bin/env python3
"""Resolve reviewed exact Modrinth versions into a test-only SHA-256 receipt.

Downloads are read and hash-verified, never executed, extracted, installed,
or uploaded. The managed pack lock is not changed. A reviewed receipt must
be promoted into a separately committed test lock before launch.
"""
from __future__ import annotations
import argparse
import hashlib
import io
import json
import re
import tomllib
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path, PurePosixPath

ROOT=Path(__file__).resolve().parents[1]
MAX_ARTIFACT=40*1024*1024
ID=re.compile(r"[A-Za-z0-9]{8}")
SHA512=re.compile(r"[0-9a-f]{128}")
SHA1=re.compile(r"[0-9a-f]{40}")
ROLES={"iris","sodium","complementary","photon"}


def checked_url(url,host):
    u=urllib.parse.urlsplit(url)
    if (u.scheme!="https" or u.netloc!=host or u.username or u.password
            or u.fragment or u.query or not u.path.startswith("/")):
        raise ValueError("Unapproved artifact URL")
    return url


class RestrictedRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,req,fp,code,msg,headers,newurl):
        checked_url(newurl,urllib.parse.urlsplit(req.full_url).netloc)
        return super().redirect_request(req,fp,code,msg,headers,newurl)


def fetch(url,limit,host):
    checked_url(url,host)
    request=urllib.request.Request(url,headers={"User-Agent":"Hunters-and-Gates/shader-audit (github.com/anjo7778/Hunters-and-Gates)"})
    with urllib.request.build_opener(RestrictedRedirect()).open(request,timeout=60) as response:
        checked_url(response.geturl(),host)
        body=response.read(limit+1)
    if not 0<len(body)<=limit:
        raise ValueError("Missing or oversized upstream response")
    return body


def select_file(candidate,version):
    if (version.get("id")!=candidate["version_id"] or version.get("project_id")!=candidate["project_id"]
            or version.get("version_number")!=candidate["version"]
            or version.get("version_type")!="release"
            or "1.21.1" not in version.get("game_versions",[])
            or candidate["loader"] not in version.get("loaders",[])):
        raise ValueError("Exact upstream version identity or supported loader changed: "+candidate["role"])
    files=[f for f in version.get("files",[]) if f.get("primary") is True]
    if len(files)!=1:
        raise ValueError("Expected one primary file")
    f=files[0]
    name=f.get("filename","")
    if (not re.fullmatch(r"[A-Za-z0-9_.+ -]{1,150}",name) or name.startswith(".")
            or Path(name).suffix!="."+candidate["type"] or Path(name).name!=name):
        raise ValueError("Unsafe upstream filename")
    url=checked_url(f["url"],"cdn.modrinth.com")
    expected="/data/"+candidate["project_id"]+"/versions/"+candidate["version_id"]+"/"+name
    if urllib.parse.unquote(urllib.parse.urlsplit(url).path)!=expected:
        raise ValueError("Artifact URL does not identify the approved project and version")
    size=f.get("size")
    hashes=f.get("hashes",{})
    if type(size) is not int or not 0<size<=MAX_ARTIFACT or not SHA512.fullmatch(hashes.get("sha512","")) or not SHA1.fullmatch(hashes.get("sha1","")):
        raise ValueError("Missing upstream digest or size")
    return {"filename":name,"url":url,"size":size,"sha512":hashes["sha512"],"sha1":hashes["sha1"]}


def archive_metadata(role,data):
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        infos=z.infolist()
        if len(infos)>20000 or sum(i.file_size for i in infos)>256*1024*1024:
            raise ValueError("Unexpected upstream archive expansion")
        seen=set()
        for info in infos:
            name=info.filename.rstrip("/")
            if (not name or name in seen or "\\" in name or ":" in name
                    or PurePosixPath(name).is_absolute() or any(x in {"","..","."} for x in name.split("/"))
                    or ((info.external_attr>>16)&0o170000)==0o120000):
                raise ValueError("Unsafe upstream archive path")
            seen.add(name)
        if role in {"iris","sodium"}:
            meta=z.getinfo("META-INF/neoforge.mods.toml")
            if meta.file_size>128*1024:
                raise ValueError("Oversized mod descriptor")
            parsed=tomllib.loads(z.read(meta).decode("utf-8"))
            mods=parsed.get("mods",[])
            match=[m for m in mods if m.get("modId")==role]
            if len(match)!=1:
                raise ValueError("Unexpected NeoForge mod identity")
            return {"mod_id":role,"declared_version":match[0].get("version"),
                    "dependencies":parsed.get("dependencies",{}).get(role,[]),
                    "nested_jar_count":sum(n.endswith(".jar") for n in seen)}
        if "META-INF/neoforge.mods.toml" in seen or not any(n.startswith("shaders/") and n.endswith((".vsh",".fsh")) for n in seen):
            raise ValueError("Expected a root shaders directory")
        return {"shader_program_count":sum(n.startswith("shaders/") and n.endswith((".vsh",".fsh")) for n in seen),
                "shader_properties":"shaders/shaders.properties" in seen}


def audit(root=ROOT,fetcher=fetch):
    plan=json.loads((root/"addon/shader-test-candidates.json").read_text(encoding="utf-8"))
    if plan.get("schema")!=1 or plan.get("minecraft")!="1.21.1" or plan.get("neoforge")!="21.1.259":
        raise ValueError("Unsupported shader candidate plan")
    candidates=plan["artifacts"]
    if len(candidates)!=4 or {c.get("role") for c in candidates}!=ROLES:
        raise ValueError("Unexpected candidate set")
    ids={c["version_id"] for c in candidates}
    projects={c["project_id"] for c in candidates}
    if len(ids)!=4 or len(projects)!=4 or not all(ID.fullmatch(s) for s in ids|projects):
        raise ValueError("Unsafe candidate identifier")
    result=[]
    for c in candidates:
        v=json.loads(fetcher("https://api.modrinth.com/v2/version/"+c["version_id"],2*1024*1024,"api.modrinth.com"))
        selected=select_file(c,v)
        required=[d for d in v.get("dependencies",[]) if d.get("dependency_type")=="required"]
        for d in required:
            if d.get("version_id") and d["version_id"] not in ids:
                raise ValueError("Unreviewed required version: "+c["role"])
            if d.get("project_id") and d["project_id"] not in projects:
                raise ValueError("Unreviewed required dependency: "+c["role"])
            if not d.get("version_id") and not d.get("project_id"):
                raise ValueError("Unresolved required dependency: "+c["role"])
        data=fetcher(selected["url"],selected["size"],"cdn.modrinth.com")
        if (len(data)!=selected["size"] or hashlib.sha512(data).hexdigest()!=selected["sha512"]
                or hashlib.sha1(data).hexdigest()!=selected["sha1"]):
            raise ValueError("Publisher file hash/size mismatch: "+c["role"])
        record={**c,**selected,"sha256":hashlib.sha256(data).hexdigest(),
                "required_dependencies":required,"archive_metadata":archive_metadata(c["role"],data)}
        result.append(record)
        print("Verified candidate",c["role"],record["filename"],record["sha256"],flush=True)
    return {"schema":1,"minecraft":plan["minecraft"],"neoforge":plan["neoforge"],
            "scope":"audit-only; binaries not installed; review required before committing test lock",
            "artifacts":result}


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",type=Path,required=True)
    args=parser.parse_args()
    result=audit()
    args.output.parent.mkdir(parents=True,exist_ok=True)
    args.output.write_text(json.dumps(result,indent=2,sort_keys=True)+"\n",encoding="utf-8")
