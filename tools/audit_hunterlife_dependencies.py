"""Read-only HunterLife dependency discovery. Never installs or executes a JAR."""
from __future__ import annotations

import argparse
import hashlib
import io
import json
from pathlib import Path
from urllib.parse import quote, unquote, urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener
import zipfile
import tomllib

from audit_slr_addons import read_metadata

ROOT = Path(__file__).resolve().parents[1]
MAX_JAR = 64 * 1024 * 1024
HOSTS = {"edge.forgecdn.net", "media.forgecdn.net", "mediafilez.forgecdn.net"}

# Exact official release listings, not approved runtime pins. Start with known
# 1.21.1 NeoForge candidates, then review actual dependency constraints.
CANDIDATES = (
    ("mca-crime", 1673888, 9131751, "mcacrime-0.7.9.jar"),
    ("restaurants-and-taverns", 1817824, 9735598, "RestaurantsAndTaverns-1.1.0.jar"),
    ("playerrevive", 266890, 9790494, "PlayerRevive_NEOFORGE_v2.1.3_mc1.21.1.jar"),
    ("creativecore", 257814, 9542277, "CreativeCore_NEOFORGE_v2.13.54_mc1.21.1.jar"),
    ("minecraft-comes-alive-reborn", 535291, 8658484, "mca-neoforge-7.7.36-beta.3+1.21.1.jar"),
    ("brewin-and-chewin", 637808, 8309583, "BrewinAndChewin-neoforge-4.5.0+1.21.1.jar"),
    ("refurbished-furniture", 897116, 7473565, "refurbished_furniture-neoforge-1.21.1-1.0.22.jar"),
    ("framework", 549225, 7530361, "framework-neoforge-1.21.1-0.13.11.jar"),
)


def artifact_path(file_id, name):
    return f"/files/{file_id // 1000}/{file_id % 1000:03d}/{name}"


def check_url(url, path):
    u = urlsplit(url)
    if (u.scheme != "https" or u.netloc not in HOSTS or unquote(u.path) != path
            or u.query or u.fragment):
        raise ValueError("Unexpected artifact redirect host or exact path: " + str(u.hostname))


class Redirects(HTTPRedirectHandler):
    def __init__(self, path):
        self.path = path

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        check_url(newurl, self.path)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def retrieve(file_id, name):
    path = artifact_path(file_id, name)
    url = "https://edge.forgecdn.net" + quote(path)
    check_url(url, path)
    req = Request(url, headers={"User-Agent": "HuntersAndGates-dependency-audit/1.0"})
    with build_opener(Redirects(path)).open(req, timeout=60) as response:
        check_url(response.geturl(), path)
        raw = response.read(MAX_JAR + 1)
    if not 0 < len(raw) <= MAX_JAR:
        raise ValueError("Invalid candidate archive size")
    return raw


def nested_providers(jar, declarations, *, depth=0, budget=None, ancestry=()):
    """Inspect declared nested mod metadata recursively with shared resource bounds."""
    providers = []
    seen = set()
    if budget is None:
        budget = {"bytes": 128 * 1024 * 1024, "count": 128}
    if declarations and depth >= 6:
        raise ValueError("Excessive nested dependency depth")
    if len(declarations) > 32:
        raise ValueError("Excessive nested dependency declarations")
    for declaration in declarations:
        path = declaration["path"]
        if (not path.startswith("META-INF/") or ".." in path.split("/")
                or not path.endswith(".jar") or path in seen):
            raise ValueError("Unsafe or ambiguous declared nested archive")
        seen.add(path)
        entries = [entry for entry in jar.infolist() if entry.filename == path]
        if len(entries) != 1 or not 0 < entries[0].file_size <= MAX_JAR:
            raise ValueError("Missing or oversized declared nested archive")
        budget["bytes"] -= entries[0].file_size
        budget["count"] -= 1
        if budget["bytes"] < 0 or budget["count"] < 0:
            raise ValueError("Excessive total nested archive inspection")
        raw = jar.read(entries[0])
        with zipfile.ZipFile(io.BytesIO(raw)) as nested:
            ids = {}
            dependencies = {}
            if "META-INF/neoforge.mods.toml" in nested.namelist():
                metadata = tomllib.loads(read_metadata(nested, "META-INF/neoforge.mods.toml"))
                mods = metadata.get("mods", [])
                ids = {mod["modId"]: mod["version"] for mod in mods}
                if len(ids) != len(mods):
                    raise ValueError("Duplicate nested mod ID")
                dependencies = metadata.get("dependencies", {})
            # Jar-in-Jar may contain a library rather than a loader-visible mod.
            providers.append({"path": path, "ancestry": list(ancestry),
                              "identifier": declaration.get("identifier"),
                              "artifactVersion": declaration.get("version", {}).get("artifactVersion"),
                              "sha256": hashlib.sha256(raw).hexdigest(), "size": len(raw),
                              "modIds": ids, "dependencies": dependencies})
            children = []
            if "META-INF/jarjar/metadata.json" in nested.namelist():
                children = json.loads(read_metadata(nested, "META-INF/jarjar/metadata.json")).get("jars", [])
            providers.extend(nested_providers(nested, children, depth=depth + 1,
                                              budget=budget, ancestry=(*ancestry, path)))
    return providers


def inspect(raw):
    if not 0 < len(raw) <= MAX_JAR:
        raise ValueError("Invalid candidate archive size")
    with zipfile.ZipFile(io.BytesIO(raw)) as jar:
        data = tomllib.loads(read_metadata(jar, "META-INF/neoforge.mods.toml"))
        mods = data.get("mods", [])
        ids = {m["modId"]: m["version"] for m in mods}
        if not ids or len(ids) != len(mods):
            raise ValueError("Missing or duplicate native mod ID")
        if data.get("modLoader") not in {"javafml", "lowcodefml"}:
            raise ValueError("Unexpected mod loader")
        nested = []
        if "META-INF/jarjar/metadata.json" in jar.namelist():
            nested = json.loads(read_metadata(jar, "META-INF/jarjar/metadata.json")).get("jars", [])
        mixins = []
        for item in data.get("mixins", []):
            name = item["config"]
            if not name.endswith(".json"):
                raise ValueError("Unexpected mixin configuration")
            mixin = json.loads(read_metadata(jar, name))
            mixins.append({"config": name, "required": mixin.get("required"),
                           "package": mixin.get("package"), "plugin": mixin.get("plugin"),
                           "mixins": mixin.get("mixins", []), "client": mixin.get("client", []),
                           "server": mixin.get("server", [])})
        return {"size": len(raw), "sha256": hashlib.sha256(raw).hexdigest(),
                "sha512": hashlib.sha512(raw).hexdigest(), "modIds": ids,
                "license": data.get("license"), "loaderVersion": data.get("loaderVersion"),
                "dependencies": data.get("dependencies", {}), "mixins": mixins,
                "nestedJarDeclarations": nested, "nestedProviders": nested_providers(jar, nested)}


def required_edges(artifacts, active_ids, staged_ids):
    """Inventory only. Maven ranges and nested providers require separate review."""
    providers = {}
    for source, ids in (("active", active_ids), ("staged-not-active", staged_ids)):
        for mod_id, version in ids.items():
            providers.setdefault(mod_id, []).append({"source": source, "version": version})
    for item in artifacts:
        for mod_id, version in item["modIds"].items():
            providers.setdefault(mod_id, []).append({"source": item["role"], "version": version})
    for item in artifacts:
        for nested in item.get("nestedProviders", []):
            for mod_id, version in nested["modIds"].items():
                providers.setdefault(mod_id, []).append({
                    "source": item["role"] + ":nested", "version": version,
                    "sha256": nested["sha256"]})
    edges = []
    for item in artifacts:
        groups = [item["dependencies"]] + [entry["dependencies"] for entry in item.get("nestedProviders", [])]
        for owner, declarations in ((owner, declarations) for group in groups for owner, declarations in group.items()):
            for dep in declarations:
                if dep.get("type") != "required" and dep.get("mandatory") is not True:
                    continue
                target = dep["modId"]
                matches = providers.get(target, [])
                edges.append({"owner": owner, "target": target, "range": dep.get("versionRange"),
                              "side": dep.get("side", "BOTH"), "providers": matches,
                              "status": "missing-provider" if not matches else
                                  "ambiguous-provider" if len(matches) > 1 else "range-review-required"})
    return edges


def run():
    pack = json.loads((ROOT / "pack.lock.json").read_text(encoding="utf-8"))
    deps = json.loads((ROOT / "addon/dependencies.lock.json").read_text(encoding="utf-8"))
    receipt = json.loads((ROOT / "addon/slr-addon-trial.audit.json").read_text(encoding="utf-8"))
    hunter, = [r for r in receipt["artifacts"] if r["role"] == "hunterlife"]
    active = {"minecraft": pack["minecraft"], "neoforge": pack["neoforge"]}
    baseline = []
    # Compare the actual archive version, not the version in the filename.
    for project in (1003429, 1686831, 388172):
        pin, = [m for m in pack["mods"] if m.get("projectID") == project]
        raw = retrieve(pin["fileID"], pin["filename"])
        if len(raw) != pin["size"] or hashlib.sha256(raw).hexdigest() != pin["sha256"]:
            raise ValueError("Baseline artifact no longer matches managed pin")
        observed = inspect(raw)
        baseline.append({"role": "baseline", "filename": pin["filename"], **observed})
        active.update(observed["modIds"])
    staged = {}
    staged_observations = []
    # Verify the already staged Farmer's Delight rather than silently substitute
    # a different release or treat staged mods as part of the active pack.
    import packlib
    for mod in deps["mods"]:
        if mod.get("modId") == "farmersdelight":
            raw = packlib.download(mod["url"])
            if len(raw) != mod["size"] or hashlib.sha256(raw).hexdigest() != mod["sha256"]:
                raise ValueError("Staged food artifact no longer matches its existing pin")
            observed = inspect(raw)
            if observed["modIds"].get("farmersdelight") != mod["modVersion"]:
                raise ValueError("Staged Farmer's Delight native version differs from pin")
            staged.update(observed["modIds"])
            staged_observations.append({"role": "staged-food", "filename": mod["filename"], **observed})
    # Preserve each successful observation if a single provider has bad metadata.
    observations = [hunter]
    failures = []
    for slug, project, file_id, filename in CANDIDATES:
        identity = {"role": slug, "projectID": project, "fileID": file_id, "filename": filename,
                    "sourcePage": f"https://www.curseforge.com/minecraft/mc-mods/{slug}/files/{file_id}"}
        try:
            item = {**identity, **inspect(retrieve(file_id, filename))}
            observations.append(item)
            print("HG_HUNTERLIFE_DEPENDENCY " + json.dumps(item, sort_keys=True), flush=True)
        except Exception as exc:
            failures.append({**identity, "error": type(exc).__name__ + ": " + str(exc)})
    edges = required_edges(observations, active, staged)
    # Retain the baseline versions and staged artifact evidence, not just their filenames.
    return {"schema": 1, "scope": "hunterlife-read-only-dependency-discovery",
            "sourceAudit": receipt["auditEvidence"], "baseline": baseline,
            "activeProviderSubset": active, "stagedProviders": staged,
            "stagedObservations": staged_observations,
            "artifacts": observations, "failures": failures, "requiredEdges": edges,
            "unresolvedProviders": sorted({e["target"] for e in edges if e["status"] == "missing-provider"}),
            "coverage": "selected providers and recursively declared nested metadata; Maven ranges, actual loader selection, full pack and gameplay remain unverified",
            "dependencyClosureApproved": False, "nativeGameplayPassed": False, "approvedForActivation": False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    report = run()
    with args.output.open("x", encoding="utf-8") as stream:
        json.dump(report, stream, indent=2, sort_keys=True)
        stream.write("\n")
    print(json.dumps({key: report[key] for key in ("failures", "unresolvedProviders", "dependencyClosureApproved")}, indent=2))
    if report["failures"]:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
