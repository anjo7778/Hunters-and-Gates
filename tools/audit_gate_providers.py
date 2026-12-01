"""Bounded ABI and relevant call-site inventory of the exact pinned gate providers.

Read the reviewed local donor JARs; never execute, extract, redistribute or
modify them. Output public signatures and selected field/accessor call
sites only. An inventory is not permission to expose hidden gate state.
"""
import argparse
import hashlib
import json
import re
import subprocess
import zipfile
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
PROJECTS={1003429:"SLR",1679201:"Dungeon Expansion",1686831:"Hunter Society"}
GECKOLIB_PROJECT=388172
FOCUSED={
    1003429:("net.solocraft.entity.DatapackGateEntity","net.solocraft.entity.RedGateEntity",
             "net.solocraft.client.renderer.RedGateRenderer","net.solocraft.guild.GuildGateHelper",
             "net.solocraft.entity.Portal1Entity","net.solocraft.client.renderer.Portal1Renderer",
             "net.solocraft.client.renderer.DatapackGateRenderer","net.solocraft.init.SololevelingModEntities"),
    1679201:("fr.saruki.slrdungeons.compat.solocraft.GateAppearance",
             "fr.saruki.slrdungeons.compat.solocraft.GateOpener"),
    1686831:("com.nexshey.huntersociety.client.GateEntryScreen","com.nexshey.huntersociety.gate.GateEntryManager"),
    GECKOLIB_PROJECT:("software.bernie.geckolib.event.GeoRenderEvent$Entity$Post",
                      "software.bernie.geckolib.renderer.GeoEntityRenderer",
                      "software.bernie.geckolib.cache.object.BakedGeoModel",
                      "software.bernie.geckolib.util.RenderUtil"),
}
MAX_CLASSES=40
MAX_CLASS_BYTES=512*1024
SAFE_CLASS=re.compile(r"[A-Za-z0-9_$/]+[.]class")
RELEVANT=re.compile(r"gate|dungeon|rank|unstable|break|timer|remaining|synched|entitydata|render|visible|discover|permit",re.I)
HELPERS=("GuildGateHelper","GateEntryManager","GateRaidPartyManager","GateManager","GateData")
FIELD_PATTERN=re.compile(r"(?:SynchedEntityData|EntityDataAccessor|EntityDataSerializers|GuildGateHelper|[Gg]ate[Rr]ank|[Gg]ate[Tt]ype|[Gg]ate[Ss]tate|[Bb]reak[Tt]imer|[Rr]emaining[Tt]icks|[Ii]s[Rr]ed[Gg]ate|[Ii]s[Bb]reak|[Ii]s[Dd]eployable|[Dd]iscover|[Vv]isible)")


def read_lock(root):
    lock=json.loads((root/"pack.lock.json").read_text(encoding="utf-8"))
    if lock["minecraft"]!="1.21.1" or lock["neoforge"]!="21.1.259":
        raise ValueError("Unexpected gate audit game version")
    mods=[m for m in lock["mods"] if m["projectID"] in PROJECTS]
    if len(mods)!=len(PROJECTS) or {m["projectID"] for m in mods}!=set(PROJECTS):
        raise ValueError("Gate provider inventory requires all three exact pins")
    return mods


def focused(root):
    """Exact bounded API signatures and only relevant disclosure/render call sites."""
    lock=json.loads((root/"pack.lock.json").read_text(encoding="utf-8"))
    results=[]
    for project,classes in FOCUSED.items():
        pin=next(m for m in lock["mods"] if m["projectID"]==project)
        jar=root/"addon/.runtime-libs"/pin["filename"]
        if not jar.is_file() or jar.is_symlink() or jar.stat().st_size!=pin["size"]:
            raise ValueError("Focused provider pin missing")
        with jar.open("rb") as stream:
            if hashlib.file_digest(stream,"sha256").hexdigest()!=pin["sha256"]:
                raise ValueError("Focused provider bytes changed")
        with zipfile.ZipFile(jar) as archive:
            names=set(archive.namelist())
        for cls in classes:
            entry=cls.replace(".","/")+".class"
            if entry not in names:
                results.append({"class":cls,"present":False})
                continue
            declarations=run_javap(jar,cls,"-s")
            code=run_javap(jar,cls,"-c")
            selected=[]
            lines=code.splitlines()
            for i,line in enumerate(lines):
                if re.search(r"// String (?:gate[A-Za-z]+|rank[A-Za-z]*|redGate|isRed|break[A-Za-z]*|remaining[A-Za-z]*|[Ee]ntry[A-Za-z]*)\b|// (?:Method|InterfaceMethod) .*?(?:getCustomName|setCustomName|getName|setCustomNameVisible|setTexture|setGate|setRank|isInvisible|setInvisible|getGuiGraphics|postRender|renderFinal|actuallyRender|firePostRenderEvent)|// (?:Field|Method|InterfaceMethod) .*?(?:DatapackGateEntity|EntityType|DeferredHolder|DatapackDungeonEntities)",line):
                    selected.extend(lines[max(0,i-2):i+3])
            results.append({"class":cls,"present":True,"declarations":declarations[:18000],
                            "focused_callsites":list(dict.fromkeys(s.strip()[:500] for s in selected))[:180]})
    return results


def class_priority(name):
    simple=name.rsplit("/",1)[-1].removesuffix(".class")
    return (0 if simple in HELPERS else
            1 if "gate" in simple.lower() and "renderer" in simple.lower() else
            2 if "gate" in simple.lower() and "entity" in simple.lower() else
            3 if "gate" in simple.lower() and any(s in simple.lower() for s in ("data","state","rank","type","packet","screen","overlay")) else
            4)


def run_javap(jar,name,flag):
    return subprocess.run(["javap","-classpath",str(jar),"-p",flag,name],
                          check=True,capture_output=True,text=True,timeout=15).stdout


def inspect(root=ROOT):
    root=Path(root).resolve()
    inventory=[]
    for mod in read_lock(root):
        filename=mod["filename"]
        if Path(filename).name!=filename or not filename.endswith(".jar"):
            raise ValueError("Invalid donor filename")
        jar=root/"addon/.runtime-libs"/filename
        if jar.is_symlink() or not jar.is_file() or jar.stat().st_size!=mod["size"]:
            raise ValueError("Missing or changed exact donor "+filename)
        with jar.open("rb") as stream:
            if hashlib.file_digest(stream,"sha256").hexdigest()!=mod["sha256"]:
                raise ValueError("Donor hash changed "+filename)
        with zipfile.ZipFile(jar) as archive:
            names=archive.namelist()
            if len(names)>50000 or len(names)!=len(set(names)):
                raise ValueError("Unexpected donor inventory "+filename)
            candidates=[name for name in names if SAFE_CLASS.fullmatch(name) and "$" not in name
                        and "gate" in name.rsplit("/",1)[-1].lower()
                        and archive.getinfo(name).file_size<=MAX_CLASS_BYTES]
            candidates.sort(key=lambda n:(class_priority(n),n))
            selected=candidates[:MAX_CLASSES]
        records=[]
        for entry in selected:
            name=entry[:-6].replace("/",".")
            signature=run_javap(jar,name,"-s")
            lines=signature.splitlines()
            declarations=[]
            for i,line in enumerate(lines):
                if ("(" in line or ";" in line) and RELEVANT.search(line):
                    # Retain declarations and their JVM descriptors, not implementations.
                    declarations.append(line.strip()[:500])
                    if i+1<len(lines) and "descriptor:" in lines[i+1]:
                        declarations.append(lines[i+1].strip()[:500])
            code=run_javap(jar,name,"-c") if class_priority(entry)<=3 else ""
            callsites=[line.strip()[:500] for line in code.splitlines()
                       if "//" in line and FIELD_PATTERN.search(line)][:48]
            records.append({"class":name,"priority":class_priority(entry),
                            "declarations":declarations[:80],"relevant_callsites":callsites})
        inventory.append({"project":PROJECTS[mod["projectID"]],"filename":filename,
                          "sha256":mod["sha256"],"candidate_count":len(candidates),
                          "candidate_classes":candidates[:160],"inspected":records})
        print("Verified gate provider",filename,len(candidates),"candidates;",len(records),"inspected",flush=True)
    if not any(x["inspected"] for x in inventory):
        raise ValueError("No native gate signatures found")
    return {"schema":1,"minecraft":"1.21.1","neoforge":"21.1.259",
            "scope":"ABI inventory only; no runtime gate state, disclosure approval or renderer binding",
            "providers":inventory,"focused":focused(root)}


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",type=Path,required=True)
    args=parser.parse_args()
    receipt=inspect()
    args.output.parent.mkdir(parents=True,exist_ok=True)
    args.output.write_text(json.dumps(receipt,indent=2)+"\n",encoding="utf-8")
    for provider in receipt["providers"]:
        print(provider["project"],"priority gate classes:")
        for item in provider["inspected"][:8]:
            print(item["class"])
            for declaration in item["declarations"][:16]:print(" ",declaration)
