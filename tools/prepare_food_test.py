"""Prepare exact external food mods in an isolated development directory only.

This tool never changes the managed pack, Test Studio, a release pin or a world.
Metadata verification is not a claim that the combined mods run successfully.
"""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import tomllib
import urllib.parse
import urllib.request
import zipfile


MAX_JAR = 64 * 1024 * 1024
EXPECTED_MODS = frozenset({"farmersdelight", "korean_food", "culturaldelights",
                          "youkaisfeasts", "roll_delight", "bakery",
                          "architectury", "farm_and_charm", "foundation"})


class FoodFixtureError(ValueError):
    pass


def validate_lock(lock: dict) -> list[dict]:
    if (lock.get("schema") != 1 or lock.get("purpose") != "isolated-food-development-only"
            or lock.get("integrationAllowed") is not False
            or lock.get("minecraft") != "1.21.1" or lock.get("neoforge") != "21.1.259"
            or lock.get("java") != 21):
        raise FoodFixtureError("Expected the isolated Minecraft 1.21.1 / NeoForge 21.1.259 fixture.")
    mods = lock.get("mods")
    if not isinstance(mods, list) or {m.get("modId") for m in mods} != EXPECTED_MODS or len(mods) != len(EXPECTED_MODS):
        raise FoodFixtureError("Food fixture must contain each selected mod and dependency exactly once.")
    names = set()
    for mod in mods:
        name = mod.get("filename", "")
        if (not isinstance(name, str) or "/" in name or "\\" in name or name in ("", ".", "..")
                or not name.endswith(".jar") or name.lower() in names):
            raise FoodFixtureError("Invalid or duplicate food fixture filename.")
        names.add(name.lower())
        if not re.fullmatch(r"[a-f0-9]{64}", mod.get("sha256", "")):
            raise FoodFixtureError("Invalid SHA-256 in food fixture.")
        if not re.fullmatch(r"[a-f0-9]{128}", mod.get("sha512", "")):
            raise FoodFixtureError("Invalid published SHA-512 in food fixture.")
        if type(mod.get("size")) is not int or not 0 < mod["size"] <= MAX_JAR:
            raise FoodFixtureError("Invalid food artifact size.")
        checked_url(mod.get("url", ""))
        if mod.get("loader") != "neoforge" or mod.get("minecraft") != "1.21.1" or mod.get("side") != "both":
            raise FoodFixtureError("Food artifact has the wrong platform.")
        if not re.fullmatch(r"[A-Za-z0-9]{8}", mod.get("projectId", "")) or not re.fullmatch(r"[A-Za-z0-9]{8}", mod.get("versionId", "")):
            raise FoodFixtureError("Food artifact requires exact Modrinth project/version identities.")
        path = urllib.parse.unquote(urllib.parse.urlsplit(mod["url"]).path)
        if path != f"/data/{mod['projectId']}/versions/{mod['versionId']}/{name}":
            raise FoodFixtureError("Artifact URL does not match its pinned identity.")
    return mods


def checked_url(url: str) -> str:
    parsed = urllib.parse.urlsplit(url)
    if (parsed.scheme != "https" or parsed.netloc != "cdn.modrinth.com"
            or parsed.query or parsed.fragment or not parsed.path.startswith("/data/")):
        raise FoodFixtureError("Food fixture only downloads exact HTTPS Modrinth CDN artifacts.")
    return url


class PinnedRedirects(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        checked_url(newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def verify_artifact(mod: dict, data: bytes) -> dict:
    if (len(data) != mod["size"] or hashlib.sha256(data).hexdigest() != mod["sha256"]
            or hashlib.sha512(data).hexdigest() != mod["sha512"]):
        raise FoodFixtureError(f"Food artifact byte verification failed: {mod['filename']}")
    try:
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            metadata = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8"))
            entries = metadata.get("mods", [])
            if len(entries) != 1 or entries[0].get("modId") != mod["modId"] or entries[0].get("version") != mod["modVersion"]:
                raise FoodFixtureError("Food artifact native mod identity/version does not match the lock.")
            if metadata.get("modLoader") != "javafml":
                raise FoodFixtureError("Food artifact is not a NeoForge Java mod.")
            recipe_ids = []
            recipe_types = set()
            for name in jar.namelist():
                if name.startswith("data/") and "/recipe/" in name and name.endswith(".json"):
                    # This is a factual inventory, not copying upstream recipes into our addon.
                    namespace = name.split("/")[1]
                    recipe_ids.append(namespace + ":" + name.split("/recipe/", 1)[1][:-5])
                    recipe_types.add(json.loads(jar.read(name)).get("type", ""))
            dependencies = metadata.get("dependencies", {}).get(mod["modId"], [])
            return {"modId": mod["modId"], "version": mod["modVersion"],
                    "artifactLicense": metadata.get("license", ""),
                    "dependencies": dependencies, "recipeIds": sorted(recipe_ids),
                    "recipeTypes": sorted(recipe_types), "sha256": mod["sha256"]}
    except (KeyError, ValueError, zipfile.BadZipFile, UnicodeDecodeError) as exc:
        if isinstance(exc, FoodFixtureError):
            raise
        raise FoodFixtureError(f"Invalid food artifact metadata: {mod['filename']}") from exc


def numeric_version(value: str) -> tuple[int, ...]:
    match = re.fullmatch(r"(\d+(?:\.\d+)*)(?:[-+][A-Za-z0-9.+-]+)?", value)
    if not match:
        raise FoodFixtureError("Unsupported dependency version: " + value)
    parts = tuple(int(part) for part in match.group(1).split("."))
    return parts + (0,) * (6 - len(parts))


def within_range(version: str, requirement: str) -> bool:
    if requirement in ("*", ""):
        return True
    if re.fullmatch(r"\[[^,]+\]", requirement):
        return version == requirement[1:-1].strip()
    if not re.fullmatch(r"[\[(][^,]*,[^,]*[\])]", requirement):
        raise FoodFixtureError("Unsupported dependency range: " + requirement)
    lower, upper = (part.strip() for part in requirement[1:-1].split(","))
    current = numeric_version(version)
    if lower and (current < numeric_version(lower) or current == numeric_version(lower) and requirement[0] == "("):
        return False
    if upper and (current > numeric_version(upper) or current == numeric_version(upper) and requirement[-1] == ")"):
        return False
    return True


def audit_dependencies(lock: dict, observations: list[dict]) -> list[str]:
    versions = {mod["modId"]: mod["modVersion"] for mod in lock["mods"]}
    versions.update(minecraft=lock["minecraft"], neoforge=lock["neoforge"])
    findings = []
    for observation in observations:
        for dep in observation["dependencies"]:
            requirement = dep.get("versionRange", "*")
            actual = versions.get(dep["modId"])
            required = dep.get("type") == "required" or dep.get("mandatory") is True
            if required and (actual is None or not within_range(actual, requirement)):
                raise FoodFixtureError(f"{observation['modId']} requires {dep['modId']} {requirement}; found {actual}")
            if dep.get("type") == "incompatible" and actual is not None and within_range(actual, requirement):
                raise FoodFixtureError(f"Incompatible food dependency: {observation['modId']} / {dep['modId']}")
        for mod in lock["mods"]:
            if mod["modId"] == observation["modId"]:
                for dep in mod.get("requiredDependencies", []):
                    actual = versions.get(dep["modId"])
                    if actual is None or not within_range(actual, dep["versionRange"]):
                        raise FoodFixtureError("Missing pinned source dependency: " + dep["modId"])
                project_license = mod.get("projectLicense", {}).get("id", "")
                if project_license == "MIT" and "Reserved" in observation["artifactLicense"]:
                    findings.append(mod["modId"] + ": project MIT / artifact ARR mismatch; external artifact only, no asset extraction")
    return findings


def prepare(root: Path, *, offline: bool = False) -> dict:
    root = Path(root).resolve()
    lock = json.loads((root / "addon/food-test.lock.json").read_text(encoding="utf-8"))
    mods = validate_lock(lock)
    destination = root / "addon/.food-test-libs"
    if destination.is_symlink():
        raise FoodFixtureError("The isolated food fixture directory must not be a symlink.")
    destination.mkdir(parents=True, exist_ok=True)
    if destination.resolve() != root / "addon/.food-test-libs":
        raise FoodFixtureError("Food fixture path escaped the development directory.")
    expected = {mod["filename"] for mod in mods}
    extra = {path.name for path in destination.glob("*.jar")} - expected
    if extra:
        raise FoodFixtureError("Unexpected food fixture JARs: " + ", ".join(sorted(extra)))
    observed = []
    opener = urllib.request.build_opener(PinnedRedirects())
    for mod in mods:
        path = destination / mod["filename"]
        if path.is_symlink():
            raise FoodFixtureError("Food fixture artifact must not be a symlink.")
        data = path.read_bytes() if path.is_file() else None
        try:
            if data is None:
                raise FoodFixtureError("Missing isolated food artifact")
            observation = verify_artifact(mod, data)
        except FoodFixtureError:
            if offline:
                raise
            request = urllib.request.Request(checked_url(mod["url"]), headers={"User-Agent": "HuntersAndGates-food-fixture/1.0"})
            with opener.open(request, timeout=60) as response:
                data = response.read(mod["size"] + 1)
            observation = verify_artifact(mod, data)
            with tempfile.NamedTemporaryFile(dir=destination, delete=False, prefix="food-", suffix=".part") as out:
                staging = Path(out.name)
                out.write(data)
            staging.replace(path)
        observed.append(observation)
    findings = audit_dependencies(lock, observed)
    owners: dict[str, list[str]] = {}
    for observation in observed:
        for recipe in observation["recipeIds"]:
            owners.setdefault(recipe, []).append(observation["modId"])
    report = {"schema": 1, "scope": "isolated-food-development-only", "artifactsVerified": len(observed),
              "nativeGameplayPassed": False, "findings": findings, "mods": observed,
              "recipeOverrides": {key: value for key, value in sorted(owners.items()) if len(value) > 1}}
    (destination / "metadata-report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    return report


def presser_symbolic_facts(disassembly: str) -> list[str]:
    """Retain bounded ABI/call-site facts, not donor code or constants."""
    groups: list[tuple[str, list[str]]] = []
    member = ""
    facts: list[str] = []
    for line in disassembly.splitlines():
        if re.match(r"^  \S.*;$", line):
            member = line.strip()
            facts = []
            groups.append((member, facts))
            if "(" in member or "java.util." in member or "Presser" in member:
                facts.append(member)
        elif line.strip().startswith("descriptor:") and "(" in member:
            facts.append(line.strip())
        else:
            match = re.match(r"^\s+(\d+):\s+(getstatic|putstatic|getfield|putfield|invoke\w+)\s+.*//\s+(?:Field|Method|InterfaceMethod)\s+(.+)$", line)
            if match:
                offset, opcode, reference = match.groups()
                if (opcode in ("getstatic", "putstatic") or "java/util/" in reference
                        or "Presser" in reference or "findActiveRecipe" in reference):
                    facts.append(f"{offset}: {opcode} {reference}")
            elif "findActiveRecipe(" in member and re.match(r"^\s+line 127:\s+\d+$", line):
                facts.append(line.strip())

    def priority(group: tuple[str, list[str]]) -> int:
        name, rows = group
        if "findActiveRecipe(" in name:
            return 0
        if any(token in name for token in ("serverTick(", "init(", "PresserBlockEntity(", "PresserRecipe(")):
            return 1
        if any("java/util/" in row or "getstatic" in row or "putstatic" in row for row in rows):
            return 2
        return 3

    ordered = [row for _, rows in sorted(groups, key=priority) for row in rows]
    return ordered[:120] + (["[symbolic facts capped at 120]"] if len(ordered) > 120 else [])


PRESSER_OWNER = "club/someoneice/koreanfood/common/PresserRecipe"
PRESSER_CLASS_LIMIT = 64
PRESSER_REFERENCE_LIMIT = 300


def presser_reference_candidates(jar: zipfile.ZipFile) -> list[str]:
    """Conservative byte-token prefilter; javap resolves actual references.

    The JVM constant pool encodes these ASCII names literally. Include all
    matching class entries, even alternate classfile versions. String
    literals can cause false positives. No class is loaded or executed.
    """
    candidates = []
    for entry in jar.infolist():
        if not entry.filename.endswith(".class"):
            continue
        blob = jar.read(entry)
        if (entry.filename.endswith(PRESSER_OWNER + ".class")
                or PRESSER_OWNER.encode("ascii") in blob
                and (b"RECIPES" in blob or b"init" in blob)):
            candidates.append(entry.filename)
    if len(set(candidates)) != len(candidates):
        raise FoodFixtureError("Duplicate presser-reference class entry")
    return sorted(candidates)


def presser_reference_facts(disassembly: str, *, owner: bool) -> list[str]:
    """Return direct owner-field/init caller groups, not donor method bodies."""
    groups = []
    current = None
    for line in disassembly.splitlines():
        if re.match(r"^  \S.*;$", line):
            current = {"member": line.strip(), "descriptor": "", "direct": [], "related": []}
            groups.append(current)
            continue
        if current is None:
            continue
        if line.strip().startswith("descriptor:"):
            current["descriptor"] = line.strip()
            continue
        match = re.match(r"^\s+(\d+):\s+(getstatic|putstatic|invoke\w+)\s+.*//\s+(?:Field|Method|InterfaceMethod)\s+(.+)$", line)
        if not match:
            continue
        offset, opcode, reference = match.groups()
        qualified = reference.startswith(PRESSER_OWNER + ".")
        member = reference.removeprefix(PRESSER_OWNER + ".")
        direct = (qualified or owner and "/" not in reference.split(":", 1)[0]) and (
            opcode in ("getstatic", "putstatic") and member.startswith("RECIPES:")
            or opcode == "invokestatic" and member.startswith("init:"))
        fact = f"{offset}: {opcode} {reference}"
        if direct:
            current["direct"].append(fact)
        elif "java/util/" in reference or qualified:
            current["related"].append(fact)
    facts = []
    for group in groups:
        if group["direct"]:
            facts.extend([group["member"], group["descriptor"],
                          *group["direct"], *group["related"]])
    return facts


def inspect_presser_references(data: bytes) -> None:
    """Enumerate the exact donor's direct owner references and init callers.

    Does not prove absence of reflection, inherited owner references,
    indirect aliases, method handles or readers in other mods. Failed or
    capped scans are explicitly incomplete. Only symbolic member facts leave
    the temporary classfile directory.
    """
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        candidates = presser_reference_candidates(jar)
        print(f"HG_PRESSER_REFERENCE_CANDIDATES {len(candidates)}")
        if len(candidates) > PRESSER_CLASS_LIMIT or not any(
                name.endswith(PRESSER_OWNER + ".class") for name in candidates):
            print("HG_PRESSER_REFERENCE_INCOMPLETE candidate_count_or_owner")
            return
        complete = True
        total = 0
        with tempfile.TemporaryDirectory(prefix="hg-presser-symbols-") as tmp:
            for name in candidates:
                blob = jar.read(name)
                classfile = Path(tmp) / "donor.class"
                classfile.write_bytes(blob)
                try:
                    result = subprocess.run(["javap", "-p", "-s", "-c", str(classfile)],
                                            capture_output=True, text=True, check=True, timeout=10)
                except (OSError, subprocess.SubprocessError) as exc:
                    print(f"HG_PRESSER_REFERENCE_INCOMPLETE {name}: {type(exc).__name__}")
                    complete = False
                    continue
                facts = presser_reference_facts(result.stdout,
                                                owner=name.endswith(PRESSER_OWNER + ".class"))
                if total + len(facts) > PRESSER_REFERENCE_LIMIT:
                    print("HG_PRESSER_REFERENCE_INCOMPLETE fact_limit")
                    return
                total += len(facts)
                print(f"HG_PRESSER_REFERENCE_CLASS {name} sha256={hashlib.sha256(blob).hexdigest()} facts={len(facts)}")
                for fact in facts:
                    print(f"HG_PRESSER_REFERENCE {fact}")
        print(f"HG_PRESSER_REFERENCE_COMPLETE {str(complete).lower()} candidates={len(candidates)} facts={total}")


def inspect_presser(root: Path) -> None:
    """Inspect the exact verified donor in hosted CI without redistributing its JAR."""
    lock = json.loads((root / "addon/food-test.lock.json").read_text(encoding="utf-8"))
    mod = next(mod for mod in validate_lock(lock) if mod["modId"] == "korean_food")
    path = root / "addon/.food-test-libs" / mod["filename"]
    data = path.read_bytes()
    verify_artifact(mod, data)
    print(f"HG_PRESSER_PIN {mod['filename']} size={len(data)} sha256={mod['sha256']}")
    inspect_presser_references(data)
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        names = {name: hashlib.sha256(jar.read(name)).hexdigest() for name in jar.namelist()
                 if name in {"club/someoneice/koreanfood/common/PresserBlockEntity.class",
                             "club/someoneice/koreanfood/common/PresserRecipe.class"}}
    for cls in ("club.someoneice.koreanfood.common.PresserBlockEntity",
                "club.someoneice.koreanfood.common.PresserRecipe"):
        if cls.replace(".", "/") + ".class" not in names:
            print(f"HG_PRESSER_CLASS_ABSENT {cls}")
            continue
        try:
            result = subprocess.run(["javap", "-p", "-s", "-c", "-l", "-classpath", str(path), cls],
                                    capture_output=True, text=True, check=True, timeout=10)
        except (OSError, subprocess.SubprocessError) as exc:
            print(f"HG_PRESSER_INSPECTION_UNAVAILABLE {cls}: {type(exc).__name__}")
            continue
        print(f"HG_PRESSER_SYMBOLS {cls} class_sha256={names[cls.replace('.', '/') + '.class']}")
        for fact in presser_symbolic_facts(result.stdout):
            print(f"HG_PRESSER_SYMBOL {fact}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--offline", action="store_true", help="Verify previously downloaded bytes without network access.")
    arguments = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    report = prepare(root, offline=arguments.offline)
    if os.environ.get("GITHUB_ACTIONS") == "true":
        inspect_presser(root)
    print(f"Verified {report['artifactsVerified']} isolated food artifacts; native gameplay remains a separate gate.")
    for finding in report["findings"]:
        print(finding)
    print(f"Reported {len(report['recipeOverrides'])} recipe IDs supplied by multiple artifacts.")
