"""Fetch only the exact optional LC trial artifact. Never change pack.lock.json."""
import hashlib
import json
import pathlib
import re
import urllib.request
import zipfile
import io
import tomllib

ROOT=pathlib.Path(__file__).resolve().parents[1]
VERSION="XMHRtEIk"
PROJECT="wvMc8AJt"
NAME="lightmanscurrency-1.21-2.3.0.6.jar"
SHA1="bb16d428902b6d83c5203e9cf50984ef4b9f769a"
URL=f"https://cdn.modrinth.com/data/{PROJECT}/versions/{VERSION}/{NAME}"

def download(url,limit):
    request=urllib.request.Request(url,headers={"User-Agent":"Hunters-and-Gates/currency-compatibility-trial"})
    with urllib.request.urlopen(request,timeout=90) as response:
        data=response.read(limit+1)
    if len(data)>limit:
        raise ValueError("Candidate download exceeded the bounded size")
    return data

def validate_metadata(meta):
    if meta.get("id")!=VERSION or meta.get("project_id")!=PROJECT or meta.get("version_number")!="1.21-2.3.0.6":
        raise ValueError("Wrong candidate identity")
    if "1.21.1" not in meta.get("game_versions",[]) or "neoforge" not in meta.get("loaders",[]):
        raise ValueError("Wrong Minecraft or loader")
    if any(x.get("dependency_type")=="required" for x in meta.get("dependencies",[])):
        raise ValueError("New required dependency needs explicit review")
    records=[x for x in meta["files"] if x.get("filename")==NAME and x.get("url")==URL]
    if len(records)!=1:
        raise ValueError("Expected exactly one pinned candidate file")
    file=records[0]
    if file["hashes"].get("sha1")!=SHA1 or not re.fullmatch(r"[0-9a-f]{128}",file["hashes"].get("sha512","")):
        raise ValueError("Upstream candidate digest mismatch")
    if not 1_000_000<=file["size"]<=20_000_000:
        raise ValueError("Invalid candidate size")
    return file

def main():
    file=validate_metadata(json.loads(download(f"https://api.modrinth.com/v2/version/{VERSION}",100_000)))
    data=download(URL,20_000_000)
    if len(data)!=file["size"] or hashlib.sha1(data).hexdigest()!=SHA1 or hashlib.sha512(data).hexdigest()!=file["hashes"]["sha512"]:
        raise ValueError("Candidate binary digest mismatch")
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        info=tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode())
        if not any(m.get("modId")=="lightmanscurrency" and m.get("version")=="1.21-2.3.0.6" for m in info["mods"]):
            raise ValueError("Wrong native mod descriptor")
    destination=ROOT/"addon/.runtime-libs"/NAME
    destination.parent.mkdir(parents=True,exist_ok=True)
    destination.write_bytes(data)
    print(hashlib.sha256(data).hexdigest())

if __name__=="__main__":
    main()
