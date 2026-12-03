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
import tomllib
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
        metadata=tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        declared=next(m for m in metadata["mods"] if m["modId"]=="sls")["version"]
        if declared!="1.2.0":
            raise ValueError("Pinned SLS internal metadata changed")
        print("Verified SLS internal version",declared,"for release file",mod["filename"])
        print("Jar namespaces:", sorted({n.split("/")[1] for n in z.namelist() if n.startswith("assets/") and len(n.split("/"))>2}))
        icons=[n for n in z.namelist() if n.lower().endswith(".png") and ("icon" in n.lower() or "skill" in n.lower())]
        print("Native icon paths:", icons[:100])
        print("Native skill classes:", [n for n in z.namelist() if n.endswith(".class") and ("skill" in n.lower() or "icon" in n.lower())][:100])
        fallback=[n for n in icons if "template" in n.lower()]
        icons=fallback or icons[:8]
        for n in icons:
            image=z.read(n)
            if image[:8]!=b"\x89PNG\r\n\x1a\n":
                raise ValueError("Invalid native fallback texture")
            print("Native fallback:", n, struct.unpack(">II",image[16:24]))
        classes=[n for n in z.namelist() if n.endswith(".class") and (
            b"icon_template" in z.read(n).lower() or "skilllistwindow" in n.lower() or "skilllisthelper" in n.lower() or "systemhudmanager" in n.lower()
            or ("skill" in n.lower() and (b"icon" in z.read(n).lower() or b"ResourceLocation" in z.read(n))))]
    print("Selected resolver inspection classes:", classes[:32])
    if not classes:
        raise ValueError("Pinned SLS resolver class missing")
    classes=classes[:32]
    found_resolver=False
    callers=set()
    for entry in sorted(classes):
        name=entry[:-6].replace("/",".")
        signature=subprocess.run(["javap","-classpath",str(jar),"-p","-s",name],
                                 check=True,capture_output=True,text=True,timeout=20).stdout
        code=subprocess.run(["javap","-classpath",str(jar),"-p","-c",name],
                            check=True,capture_output=True,text=True,timeout=20).stdout
        if name=="com.nexs.sls.slr.SLRSkillIcons":
            found_resolver=("public static net.minecraft.resources.ResourceLocation texture(java.lang.String);" in signature
                            and "(Ljava/lang/String;)Lnet/minecraft/resources/ResourceLocation;" in signature)
        if "com/nexs/sls/slr/SLRSkillIcons.texture:(Ljava/lang/String;)Lnet/minecraft/resources/ResourceLocation;" in code:
            callers.add(name)
        print("\nCLASS",name,"\n",signature[:6500])
        lines=code.splitlines()
        selected=set()
        for i,line in enumerate(lines):
            if re.search(r"icon_template|[Ii]con|[Tt]exture|blit|ResourceLocation",line):
                selected.update(range(max(0,i-3),min(len(lines),i+4)))
        print("Relevant icon call-site instructions:")
        for i in sorted(selected)[:180]:
            print(lines[i])
    if not found_resolver or not {"com.nexs.sls.client.hud.SkillListWindow","com.nexs.sls.client.hud.SkillsWindow"}.issubset(callers):
        raise ValueError("Pinned SLS icon adapter signature or window call sites changed")
    print("Verified exact SLS resolver and both native skill window call sites.")
    return 0


if __name__=="__main__":
    inspect()
