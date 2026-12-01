"""Read-only inspection of the exact reviewed Veil candidate; no execution."""
import argparse
import hashlib
import io
import json
import subprocess
import tempfile
import tomllib
import zipfile
from pathlib import Path

from audit_shader_candidates import fetch, select_file

CANDIDATE={"role":"veil","project_id":"3KUWeVhG","version_id":"IpGnlNgK",
           "version":"4.5.2","loader":"neoforge","type":"jar"}
API={
    "foundry.veil.api.client.render.VeilRenderSystem":("renderer",),
    "foundry.veil.api.client.render.VeilRenderer":("getLightRenderer",),
    "foundry.veil.api.client.render.light.data.PointLightData":(
        "setPosition","setRadius","setColor","setBrightness","setOcclusionEnabled"),
    "foundry.veil.api.client.render.light.renderer.LightRenderer":("addLight",),
    "foundry.veil.api.client.render.light.renderer.LightRenderHandle":("isValid","markDirty"),
}


def audit():
    version=json.loads(fetch("https://api.modrinth.com/v2/version/"+CANDIDATE["version_id"],
                             2*1024*1024,"api.modrinth.com"))
    selected=select_file(CANDIDATE,version)
    body=fetch(selected["url"],selected["size"],"cdn.modrinth.com")
    if len(body)!=selected["size"] or any(hashlib.new(k,body).hexdigest()!=selected[k] for k in ("sha1","sha512")):
        raise ValueError("Veil publisher hashes do not match")
    with zipfile.ZipFile(io.BytesIO(body)) as archive:
        entries=archive.infolist()
        if len(entries)>20000 or sum(x.file_size for x in entries)>256*1024*1024:
            raise ValueError("Oversized Veil archive")
        names=[x.filename for x in entries]
        descriptor="META-INF/neoforge.mods.toml"
        if names.count(descriptor)!=1 or archive.getinfo(descriptor).file_size>128*1024:
            raise ValueError("Missing or ambiguous Veil metadata")
        parsed=tomllib.loads(archive.read(descriptor).decode())
        mods=[m for m in parsed.get("mods",[]) if m.get("modId")=="veil"]
        if len(mods)!=1:raise ValueError("Wrong Veil mod identity")
    signatures={}
    with tempfile.TemporaryDirectory() as folder:
        jar=Path(folder)/"veil.jar"
        jar.write_bytes(body)
        for cls,methods in API.items():
            result=subprocess.run(["javap","-classpath",str(jar),"-public",cls],
                                  check=True,capture_output=True,text=True,timeout=20)
            signatures[cls]=[line.strip() for line in result.stdout.splitlines()
                             if any(method+"(" in line for method in methods)]
            if not all(any(method+"(" in line for line in signatures[cls]) for method in methods):
                raise ValueError("Documented Veil method absent: "+cls)
    return {"schema":1,"scope":"metadata only; no installation or execution",
            **CANDIDATE,**selected,"sha256":hashlib.sha256(body).hexdigest(),
            "declared_version":mods[0].get("version"),
            "dependencies":parsed.get("dependencies",{}).get("veil",[]),
            "published_dependencies":version.get("dependencies",[]),
            "api_signatures":signatures}


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",required=True,type=Path)
    args=parser.parse_args()
    receipt=audit()
    args.output.parent.mkdir(parents=True,exist_ok=True)
    args.output.write_text(json.dumps(receipt,indent=2,sort_keys=True)+"\n",encoding="utf-8")
    print(json.dumps(receipt,indent=2))
