#!/usr/bin/env python3
"""Inspect the hash-pinned SLS icon lookup without executing donor code.

Print only bounded class/method signatures, texture metadata and relevant
call-site bytecode lines, not a decompiled donor source tree or its assets.
"""
import hashlib
import json
import re
import struct
import subprocess
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PROJECT_ID = 1666256


def inspect(root=ROOT):
    lock=json.loads((root/"pack.lock.json").read_text(encoding="utf-8"))
    mod=next(m for m in lock["mods"] if m["projectID"]==PROJECT_ID)
    jar=root/"addon"/".runtime-libs"/mod["filename"]
    data=jar.read_bytes()
    if len(data)!=mod["size"] or hashlib.sha256(data).hexdigest()!=mod["sha256"]:
        raise ValueError("SLS dependency failed exact pin verification")
    print(f"Inspecting exact {mod['filename']} {mod['sha256']}",flush=True)
    with zipfile.ZipFile(jar) as z:
        icons=[n for n in z.namelist() if n.endswith("icon_template.png")]
        for n in icons:
            image=z.read(n)
            if image[:8]!=b"\x89PNG\r\n\x1a\n":
                raise ValueError("Invalid native fallback texture")
            print("Native fallback:", n, struct.unpack(">II",image[16:24]))
        classes=[n for n in z.namelist() if n.endswith(".class") and (
            b"icon_template" in z.read(n) or "SkillListWindow" in n or "SkillListHelper" in n)]
    if not icons or not classes or len(classes)>32:
        raise ValueError("Unknown or oversized SLS inspection boundary")
    for entry in sorted(classes):
        name=entry[:-6].replace("/",".")
        signature=subprocess.run(["javap","-classpath",str(jar),"-p","-s",name],
                                 check=True,capture_output=True,text=True,timeout=20).stdout
        code=subprocess.run(["javap","-classpath",str(jar),"-p","-c",name],
                            check=True,capture_output=True,text=True,timeout=20).stdout
        print("\nCLASS",name,"\n",signature[:6500])
        lines=code.splitlines()
        selected=set()
        for i,line in enumerate(lines):
            if re.search(r"icon_template|[Ii]con|[Tt]exture|blit|ResourceLocation",line):
                selected.update(range(max(0,i-3),min(len(lines),i+4)))
        print("Relevant icon call-site instructions:")
        for i in sorted(selected)[:180]:
            print(lines[i])
    return 0


if __name__=="__main__":
    inspect()
