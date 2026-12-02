"""Download and inspect two exact upstream candidates, for disposable CI only.
Does not change managed pack/manifest, publish an artifact, or install into Test Studio.
The measured hashes are proposals requiring human/source reconciliation before promotion.
"""
import io
import json
import os
from pathlib import Path
import tomllib
from urllib.parse import quote
import zipfile
import packlib

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "test-results" / "phase2-parkour"
CANDIDATES = [
    ("ParCool", 482378, 7760593, "ParCool-1.21.1-3.4.3.3-NF.jar", "parcool", "parcool"),
    ("Epic ParCool", 1259252, 7490217, "epic x parcool-neoforge-21.0.0-1.21.1.jar", "epicparcool", "official-epic-fight-x-parcool"),
]

def inspect():
    if os.environ.get("CI") != "true" or os.environ.get("GITHUB_REF") != "refs/heads/phase2/parkour-audit":
        raise RuntimeError("The disposable audit is restricted to the isolated GitHub Actions branch.")
    OUT.mkdir(parents=True, exist_ok=True)
    lock_path = ROOT / "addon/dependencies.lock.json"
    lock = packlib.read_json(lock_path)
    _, managed = packlib.validate(ROOT)
    projects = {m["projectID"] for m in lock["mods"] + managed["mods"]}
    report = {"source_commit": os.environ.get("GITHUB_SHA"), "minecraft": "1.21.1",
              "neoforge": managed["neoforge"], "scope": "downloaded bytes and embedded metadata; runtime acceptance separate", "candidates": []}
    entries = []
    for name, pid, fid, filename, expected_id, slug in CANDIDATES:
        if pid in projects:
            raise RuntimeError("Candidate conflicts with an existing pin")
        url = "https://edge.forgecdn.net/files/" + str(fid // 1000) + "/" + str(fid % 1000).zfill(3) + "/" + quote(filename)
        data = packlib.download(url, limit=16*1024*1024)
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            meta_info = jar.getinfo("META-INF/neoforge.mods.toml")
            if meta_info.file_size > 1_000_000:
                raise RuntimeError("Oversized metadata")
            meta = tomllib.loads(jar.read(meta_info).decode("utf-8"))
            mod = [m for m in meta["mods"] if m.get("modId") == expected_id]
            if len(mod) != 1:
                raise RuntimeError("Expected unique mod ID " + expected_id)
        entry = {"name":name,"projectID":pid,"fileID":fid,"filename":filename,"url":url,
                 "sha256":packlib.digest(data),"size":len(data),"side":"both",
                 "source":f"https://www.curseforge.com/minecraft/mc-mods/{slug}/files/{fid}"}
        report["candidates"].append({"pin":entry,"mod":mod[0],"modLoader":meta.get("modLoader"),
                                     "loaderVersion":meta.get("loaderVersion"),
                                     "dependencies":meta.get("dependencies",{})})
        entries.append(entry)
        projects.add(pid)
        target = ROOT / "addon/.runtime-libs" / filename
        target.parent.mkdir(parents=True,exist_ok=True)
        packlib.atomic(target,data)
        packlib.write_json(OUT/"dependency-evidence.json",report)
        print(name, len(data), entry["sha256"], json.dumps(report["candidates"][-1]["dependencies"]))
    lock["mods"].extend(entries)
    packlib.write_json(OUT/"candidate-dependencies.lock.json",lock)
    # Only the ephemeral checkout's development fixture is changed. No git write.
    packlib.write_json(lock_path,lock)
    print("Prepared disposable fixture; published pack remains unchanged.")

if __name__ == "__main__":
    inspect()
