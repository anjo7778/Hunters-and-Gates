#!/usr/bin/env python3
"""Stage the native level batching candidate in a clean, isolated development checkout.

Default is read-only preflight. --apply copies candidate sources and registers the mixin.
This is not a build, runtime acceptance, publication or pack activation tool.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys

BASE = "65fd35aeec8200cf58aff5d9ad180e502e28e757"
JAR_SIZE = 42_573_194
JAR_HASH = "06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb"
CANDIDATE = Path(__file__).resolve().parents[1]
CONFIG = Path("addon/src/main/resources/huntersgates.mixins.json")
MIXIN = "NativeLevelBatchMixin"
ANCHOR = '    "NativeUnlimitedLevelDefaultMixin",\n'


def require(condition, message):
    if not condition:
        raise ValueError(message)


def run(*args, cwd=None):
    return subprocess.run(args, cwd=cwd, capture_output=True, text=True,
                          check=True, timeout=45).stdout.strip("\n")


def verify_disassembly(output):
    # javap methods are indented two spaces; code/descriptor/table lines more deeply.
    methods = re.split(r"(?m)^  (?=\S)", output)
    candidates = [m for m in methods if re.match(r"private static void lambda\$execute\$0\(", m)]
    require(len(candidates) == 1, "Expected exact source-derived synthetic level-up method")
    m = candidates[0]
    descriptor = re.search(r"(?m)^\s+descriptor:\s*(\([^\n]+\)V)\s*$", m)
    require(descriptor is not None, "Native level-up descriptor missing")
    for argument in ("Lnet/minecraft/world/level/LevelAccessor;", "Lnet/minecraft/world/entity/Entity;",
                     "Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;"):
        require(descriptor.group(1).count(argument) == 1, "Unique captured argument missing: " + argument)
    calls = list(re.finditer(r"(?m)^\s*(\d+):\s+invokestatic\s+#[^\n]*// Method net/solocraft/util/LevelCapRules\.isCapped:\(II\)Z\s*$", m))
    require(len(calls) == 2, "Expected exactly two native cap predicate sites")
    first, second = (int(x.group(1)) for x in calls)
    multiplications = [int(x) for x in re.findall(r"(?m)^\s*(\d+):\s+imul\s*$", m)]
    require(any(first < offset < second for offset in multiplications),
            "First cap predicate must precede original integer XP multiplication and second cap predicate")
    for name, signature in (("newLevel", "I"), ("remainingXp", "D")):
        locals_ = re.findall(r"(?m)^\s*(\d+)\s+(\d+)\s+(\d+)\s+" + name + r"\s+" + signature + r"\s*$", m)
        live = [(int(start), int(length), int(slot)) for start, length, slot in locals_
                if int(start) <= first < int(start) + int(length)]
        require(len(live) == 1, "No unique named live local at the loop boundary: " + name)
    return {"method": "lambda$execute$0", "descriptor": descriptor.group(1),
            "loop_cap_site": first, "announcement_cap_site": second}


def verify_jar(jar):
    require(jar.is_file(), "Pinned SLR JAR not present")
    require(jar.stat().st_size == JAR_SIZE, "SLR JAR size does not match the reviewed pack lock")
    with jar.open("rb") as f:
        digest = hashlib.file_digest(f, "sha256").hexdigest()
    require(digest == JAR_HASH, "SLR JAR SHA-256 does not match the reviewed pack lock")
    text = run("javap", "-p", "-c", "-l", "-s", "-classpath", str(jar),
               "net.solocraft.procedures.LevelUpProcedure")
    return verify_disassembly(text)


def stage(checkout, jar, apply):
    require(checkout.is_dir(), "Checkout not present")
    require(run("git", "rev-parse", "HEAD", cwd=checkout) == BASE,
            "Checkout must start at the exact reviewed base; reconcile newer branches separately")
    require(not run("git", "status", "--porcelain", cwd=checkout).strip(), "Checkout must be clean")
    branch = run("git", "branch", "--show-current", cwd=checkout).strip()
    require(branch and branch not in {"main", "master"}, "Use an independent development branch")
    proof = verify_jar(jar)
    confpath = checkout / CONFIG
    original = confpath.read_bytes().decode("utf-8")
    parsed = json.loads(original)
    require(MIXIN not in parsed["mixins"] and original.count(ANCHOR) == 1,
            "Mixin list must retain the exact existing native default-level anchor")
    proposed = original.replace(ANCHOR, ANCHOR + '    "NativeLevelBatchMixin",\n')
    updated = json.loads(proposed)
    expected = parsed["mixins"].copy()
    expected.insert(expected.index("NativeUnlimitedLevelDefaultMixin") + 1, MIXIN)
    require(updated == {**parsed, "mixins": expected}, "Unexpected mixin configuration changes")
    files = [(p, p.relative_to(CANDIDATE)) for p in (CANDIDATE / "addon").rglob("*.java")]
    staged = CANDIDATE / "native-staging"
    files += [(p, p.relative_to(staged)) for p in staged.rglob("*.java")]
    require(len({str(rel) for _, rel in files}) == len(files), "Duplicate destination")
    for _, rel in files:
        require(not (checkout / rel).exists(), "Refusing to overwrite existing source: " + str(rel))
    if apply:
        created = []
        try:
            for src, rel in files:
                dest = checkout / rel
                dest.parent.mkdir(parents=True, exist_ok=True)
                # Exclusive creation also rejects an unexpected concurrent writer.
                with dest.open("xb") as f:
                    created.append(dest)
                    f.write(src.read_bytes())
            require(confpath.read_bytes() == original.encode("utf-8"), "Concurrent configuration change")
            confpath.write_bytes(proposed.encode("utf-8"))
        except Exception:
            if confpath.exists() and confpath.read_bytes() == proposed.encode("utf-8"):
                confpath.write_bytes(original.encode("utf-8"))
            for p in reversed(created):
                p.unlink(missing_ok=True)
            raise
    return {"status": "STAGED_UNVERIFIED" if apply else "PREFLIGHT_ONLY", "base": BASE,
            "branch": branch, "pin_sha256": JAR_HASH, "class_shape": proof,
            "new_files": [str(rel) for _, rel in files], "mixin_config": str(CONFIG),
            "runtime_acceptance": False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--checkout", required=True, type=Path)
    parser.add_argument("--jar", required=True, type=Path)
    parser.add_argument("--apply", action="store_true")
    args = parser.parse_args()
    try:
        result = stage(args.checkout.resolve(), args.jar.resolve(), args.apply)
    except (ValueError, OSError, subprocess.SubprocessError) as error:
        print("PRECONDITION FAILED: " + str(error), file=sys.stderr)
        return 1
    print(json.dumps(result, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
