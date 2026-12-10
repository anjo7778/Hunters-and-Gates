#!/usr/bin/env python3
"""Read-only preflight by default; explicitly stage BOTH native candidates on exact reviewed base.
No compile, test, world mutation, commit or activation. Config defaults false.
"""
import argparse
import json
from pathlib import Path
import re
import subprocess
import sys
import stage_native_level_batch as level

ROOT = Path(__file__).resolve().parents[1]
MIXINS = ["NativeProjectedManaBasisMixin", "NativeProjectedRegenMixin", "NativeProjectedStrengthMixin",
          "NativeProjectedVitalsMixin", "NativeProjectedMovementMixin", "NativeWideStatInvestmentMixin", "NativeProjectedNpcMonarchMixin"]
BOOT = Path("addon/src/main/java/com/huntersandgates/HuntersGates.java")
BOOT_ANCHOR = "        com.huntersandgates.platform.extensions.FamilyModules.bootstrap(modBus);\n"
BOOT_REGISTRATION = ('        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER,\n'
                     '                com.huntersandgates.progression.NativeStatProjectionConfig.SPEC,\n'
                     '                com.huntersandgates.progression.NativeStatProjectionConfig.FILE);\n')

# Exact upstream source-derived candidate boundaries. The verified pinned binary, not
# this list, must supply the actual method bodies and exact call/field cardinalities.
CONTRACTS = {
 "net.solocraft.util.ManaRules": [("maximumManaFor", "(D)D", []),
   ("costFor", "(DLnet/solocraft/util/ManaRules$Band;IID)I", [("maximumManaFor:(D)D", 1)]),
   ("costBasis", "(Lnet/minecraft/world/entity/Entity;)D", [("maximumManaFor:(D)D", 1)])],
 "net.solocraft.procedures.ManaRegenProcedure": [("execute", "(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/entity/Entity;)V", [("TemporaryStatBonusManager.effectiveIntelligence:(Lnet/minecraft/world/entity/Entity;)D", 1)])],
 "net.solocraft.procedures.StrengthUpdateProcedure": [("execute", "(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;)V", [("TemporaryStatBonusManager.effectiveStrength:(Lnet/minecraft/world/entity/Entity;)D",1)])],
 "net.solocraft.util.PlayerVitalSync": [("lambda$applyDerivedAttributes$0", None, [("PlayerVariables.Vitality:D",2)]),
   ("lambda$restoreAfterRespawn$1",None,[("PlayerVariables.syncPlayerVariables:(Lnet/minecraft/world/entity/Entity;)V",1)])],
 "net.solocraft.procedures.SpeedUpdateProcedure": [("agilityMovementMultiplier", "(DDDZ)D", [])],
 "net.solocraft.util.StatInvestmentHelper": [("invest", "(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/util/StatInvestmentHelper$Stat;I)V", [("PlayerVariables.perception:D",1)]), ("lambda$invest$0",None,[("PlayerVariables.perception:D",2)])],
}

def verify_class(output, contracts):
    methods = re.split(r"(?m)^  (?=\S)", output)
    verified = []
    for name, descriptor, markers in contracts:
        matches = [m for m in methods if re.search(r"\b"+re.escape(name)+r"\(", m.splitlines()[0] if m.splitlines() else "")
                   and (descriptor is None or re.search(r"(?m)^\s+descriptor:\s*"+re.escape(descriptor)+r"\s*$",m))]
        level.require(len(matches)==1, "Missing/ambiguous method: "+name+" "+str(descriptor))
        method = matches[0]
        for marker, count in markers:
            actual = sum(marker in line for line in method.splitlines() if re.match(r"\s*\d+:\s", line))
            level.require(actual==count, f"Unexpected {name} {marker}: {actual}, expected {count}")
        verified.append(name+" "+str(descriptor))
    return verified

def stage(checkout, jar, apply):
    original_proof = level.stage(checkout, jar, False)
    verified = {}
    for cls, contracts in CONTRACTS.items():
        dis = level.run("javap", "-p", "-c", "-l", "-s", "-classpath", str(jar), cls)
        verified[cls] = verify_class(dis, contracts)
    confpath = checkout / level.CONFIG
    conf = confpath.read_bytes().decode("utf-8")
    parsed = json.loads(conf)
    names = [level.MIXIN]+MIXINS
    level.require(all(x not in parsed["mixins"] for x in names) and conf.count(level.ANCHOR)==1,"Native mixin configuration already differs")
    proposed = conf.replace(level.ANCHOR, level.ANCHOR+"".join('    "'+n+'",\n' for n in names))
    expected=parsed["mixins"].copy(); pos=expected.index("NativeUnlimitedLevelDefaultMixin")+1;expected[pos:pos]=names
    level.require(json.loads(proposed)=={**parsed,"mixins":expected},"Unexpected registry edit")
    bootstrap=(checkout/BOOT).read_bytes().decode("utf-8")
    level.require(bootstrap.count(BOOT_ANCHOR)==1 and BOOT_REGISTRATION not in bootstrap,"Native server config registration anchor differs")
    boot_new=bootstrap.replace(BOOT_ANCHOR,BOOT_REGISTRATION+BOOT_ANCHOR)
    sources=[(p,p.relative_to(ROOT)) for p in (ROOT/"addon").rglob("*.java")]
    for scope in [ROOT/"native-staging",ROOT/"stat-staging"]:
        sources.extend((p,p.relative_to(scope)) for p in scope.rglob("*.java"))
    level.require(len(set(r for _,r in sources))==len(sources),"Duplicate staged source")
    for _,rel in sources: level.require(not (checkout/rel).exists(),"Source already present: "+str(rel))
    created=[]; edits=[(confpath,conf.encode(),proposed.encode()),(checkout/BOOT,bootstrap.encode(),boot_new.encode())]; written=[]
    if apply:
        try:
            for src,rel in sources:
                dest=checkout/rel;dest.parent.mkdir(parents=True,exist_ok=True)
                with dest.open("xb") as f: created.append(dest); f.write(src.read_bytes())
            for path,old,new in edits:
                level.require(path.read_bytes()==old,"Concurrent checkout modification: "+str(path))
                written.append((path,old,new));path.write_bytes(new)
        except Exception:
            for path,old,new in reversed(written):
                if path.read_bytes()==new:path.write_bytes(old)
            for p in reversed(created):p.unlink(missing_ok=True)
            raise
    return {"status":"STAGED_UNVERIFIED" if apply else "PREFLIGHT_ONLY", "base":original_proof["base"],"pin_sha256":original_proof["pin_sha256"],"level_proof":original_proof["class_shape"],"stat_class_shapes":verified,"files":[str(r) for _,r in sources],"config_default":False,"runtime_acceptance":False}

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("--checkout",required=True,type=Path);parser.add_argument("--jar",required=True,type=Path);parser.add_argument("--apply",action="store_true");args=parser.parse_args()
    try: print(json.dumps(stage(args.checkout.resolve(),args.jar.resolve(),args.apply),indent=2))
    except (ValueError,OSError,subprocess.SubprocessError) as e: print("PRECONDITION FAILED: "+str(e),file=sys.stderr);sys.exit(1)
