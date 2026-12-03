#!/usr/bin/env python3
"""Read-only comparison of specific upstream Iris releases and their declared dependencies."""
import argparse
import hashlib
import json
import re
import subprocess
import tempfile
from pathlib import Path
from audit_shader_candidates import fetch, select_file, archive_metadata

ROOT=Path(__file__).resolve().parents[1]
ALTERNATES=[{"role":"iris","project_id":"YL57xq9U","version_id":"oXIoDcGE","version":"1.8.8+1.21.1-neoforge","loader":"neoforge","type":"jar","source":"https://modrinth.com/mod/iris/version/1.8.8%2B1.21.1-neoforge"},{"role":"iris","project_id":"YL57xq9U","version_id":"RJ6B9OeB","version":"1.8.7+1.21.1-neoforge","loader":"neoforge","type":"jar","source":"https://modrinth.com/mod/iris/version/1.8.7%2B1.21.1-neoforge"},{"role":"iris","project_id":"YL57xq9U","version_id":"pgeobnib","version":"1.8.6+1.21.1-neoforge","loader":"neoforge","type":"jar","source":"https://modrinth.com/mod/iris/version/1.8.6%2B1.21.1-neoforge"}]


def numeric(v):
    if not re.fullmatch(r"\d+(?:\.\d+)*",v):raise ValueError("Unsupported version bound: "+v)
    values=tuple(map(int,v.split(".")))
    return values+(0,)*max(0,4-len(values))


def accepts_numeric_range(rule,target):
    """Only the simple exact/interval syntax encountered here, not all Maven qualifiers."""
    v=numeric(target)
    if rule=="*":return True
    if re.fullmatch(r"\d+(?:\.\d+)*",rule):
        return numeric(rule)==v
    if rule.startswith("[") and rule.endswith("]") and "," not in rule:
        return numeric(rule[1:-1])==v
    if len(rule)<3 or rule[0] not in "[(" or rule[-1] not in "])" or rule.count(",")!=1:
        raise ValueError("Unsupported Maven range: "+rule)
    lo,hi=rule[1:-1].split(",")
    if lo:
        x=numeric(lo.strip())
        if v<x or (v==x and rule[0]=="("):return False
    if hi:
        x=numeric(hi.strip())
        if v>x or (v==x and rule[-1]==")"):return False
    return True


def get_release(candidate,fetcher):
    v=json.loads(fetcher("https://api.modrinth.com/v2/version/"+candidate["version_id"],2*1024*1024,"api.modrinth.com"))
    f=select_file(candidate,v)
    body=fetcher(f["url"],f["size"],"cdn.modrinth.com")
    if len(body)!=f["size"] or hashlib.sha1(body).hexdigest()!=f["sha1"] or hashlib.sha512(body).hexdigest()!=f["sha512"]:
        raise ValueError("Upstream file hash mismatch")
    record={**candidate,**f,"sha256":hashlib.sha256(body).hexdigest(),
            "required_dependencies":[d for d in v.get("dependencies",[]) if d.get("dependency_type")=="required"],
            "archive_metadata":archive_metadata(candidate["role"],body)}
    return record,body


def audit(fetcher=fetch):
    rows=[]
    for candidate in ALTERNATES:
        iris,body=get_release(candidate,fetcher)
        required=iris["archive_metadata"]["dependencies"]
        mc=[d["versionRange"] for d in required if d.get("modId")=="minecraft" and d.get("type")=="required"]
        iris["minecraft_range_accepts_1_21_1"]=bool(mc) and all(accepts_numeric_range(r,"1.21.1") for r in mc)
        print("Iris",candidate["version"],"Minecraft ranges:",mc,"accepts 1.21.1:",iris["minecraft_range_accepts_1_21_1"],flush=True)
        # Public API signatures, no third-party code is loaded.
        with tempfile.TemporaryDirectory() as folder:
            jar=Path(folder)/"iris.jar"
            jar.write_bytes(body)
            signatures={}
            for cls,methods in {
                    "net.irisshaders.iris.api.v0.IrisApi":("getInstance","isShaderPackInUse","getConfig"),
                    "net.irisshaders.iris.api.v0.IrisApiConfig":("areShadersEnabled","setShadersEnabledAndApply"),
                    "net.irisshaders.iris.Iris":("getCurrentPackName","isFallback")
            }.items():
                r=subprocess.run(["javap","-classpath",str(jar),"-public",cls],capture_output=True,text=True,timeout=20,check=True)
                signatures[cls]=[line.strip() for line in r.stdout.splitlines() if any(name+"(" in line for name in methods)]
            iris["api_signatures"]=signatures
        sodium_dependencies=[d for d in iris["required_dependencies"] if d.get("project_id")=="AANobbMI"]
        sodium=None
        if len(sodium_dependencies)==1 and sodium_dependencies[0].get("version_id"):
            version_id=sodium_dependencies[0]["version_id"]
            if not re.fullmatch(r"[A-Za-z0-9]{8}",version_id):raise ValueError("Invalid Sodium version ID")
            v=json.loads(fetcher("https://api.modrinth.com/v2/version/"+version_id,2*1024*1024,"api.modrinth.com"))
            s={"role":"sodium","project_id":"AANobbMI","version_id":version_id,"version":v["version_number"],
               "loader":"neoforge","type":"jar","source":"https://modrinth.com/mod/sodium/version/"+version_id}
            sodium,_=get_release(s,fetcher)
            sd=[d["versionRange"] for d in sodium["archive_metadata"]["dependencies"] if d.get("modId")=="minecraft" and d.get("type")=="required"]
            sodium["minecraft_range_accepts_1_21_1"]=bool(sd) and all(accepts_numeric_range(r,"1.21.1") for r in sd)
            print("Exact required Sodium",sodium["version"],"Minecraft ranges:",sd,flush=True)
        else:
            print("No exact Sodium version specified by the published release; further review required.",flush=True)
        rows.append({"iris":iris,"sodium":sodium})
    return {"schema":1,"scope":"read-only candidate evidence, not permission to execute","alternates":rows}


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",type=Path,required=True)
    args=parser.parse_args()
    result=audit()
    args.output.parent.mkdir(parents=True,exist_ok=True)
    args.output.write_text(json.dumps(result,indent=2,sort_keys=True)+"\n",encoding="utf-8")
