"""Build a disposable automotive candidate, never modify the managed pack.
The catalog contains publisher file IDs, not approved byte pins. Download each
exact file from CurseForge, record its SHA-256 and size, then validate the
generated definition with the existing packlib. No game is started by this tool.
"""
from __future__ import annotations

import argparse
import copy
import io
import shutil
import tempfile
import zipfile
from pathlib import Path
from urllib.parse import quote

import packlib
import mts_inventory

ROOT = Path(__file__).resolve().parents[1]
CATALOG = ROOT / "profiles" / "global-automotive" / "catalog.json"


def cdn_url(row):
    number = row["fileID"]
    return (f"https://edge.forgecdn.net/files/{number // 1000}/"
            f"{number % 1000:03d}/{quote(row['filename'], safe='')}")


def select(catalog, cohort):
    if cohort not in {"core", "all"}:
        raise packlib.PackError("Unknown automotive cohort.")
    rows = catalog["packs"]
    ids = set()
    projects = set()
    filenames = set()
    for row in rows:
        name = row["filename"]
        if (row["id"] in ids or row["projectID"] in projects
                or name.casefold() in filenames
                or len(packlib.relative(name).parts) != 1
                or not name.endswith(".jar")
                or any(type(row[k]) is not int or row[k] <= 0
                       for k in ("projectID", "fileID"))):
            raise packlib.PackError("Invalid or duplicate automotive identity.")
        ids.add(row["id"])
        projects.add(row["projectID"])
        filenames.add(name.casefold())
    selected = [r for r in rows if cohort == "all" or r["tier"] != "experimental"]
    available = set()
    for row in selected:
        if not set(row["requires"]).issubset(available):
            raise packlib.PackError("Missing or out-of-order dependency: " + row["id"])
        available.add(row["id"])
    return selected


def build(source, output, cohort="all", fetch=packlib.download):
    source = Path(source).resolve()
    output = Path(output).absolute()
    if output.exists() or output.is_symlink():
        raise packlib.PackError("Output must be a new disposable directory.")
    if output.resolve() == source or source in output.resolve().parents:
        raise packlib.PackError("Candidate output must be outside the source checkout.")
    if not output.parent.is_dir() or output.parent.resolve() != output.parent:
        raise packlib.PackError("Output parent must exist and not be redirected.")
    manifest, lock = packlib.validate(source)
    catalog = packlib.read_json(CATALOG)
    if (catalog["minecraft"] != lock["minecraft"]
            or catalog["neoforge"] != lock["neoforge"]):
        raise packlib.PackError("Candidate loader differs from base; review before testing.")
    manifest, lock = copy.deepcopy(manifest), copy.deepcopy(lock)
    existing = packlib.all_mods(lock)
    projects = {m.get("projectID") for m in existing}
    filenames = {m["filename"].casefold() for m in existing}
    rows = select(catalog, cohort)
    # Reject conflicts before downloading anything; never replace an existing mod.
    if any(r["projectID"] in projects or r["filename"].casefold() in filenames
           for r in rows):
        raise packlib.PackError("Automotive candidate conflicts with a base mod.")
    receipt = {"schema": 1, "cohort": cohort, "status": "downloaded_not_qualified",
               "source": str(source), "packs": []}
    inventories = []
    for row in rows:
        url = cdn_url(row)
        data = fetch(url)
        if (not isinstance(data, bytes) or not 0 < len(data) <= packlib.MAX_FILE
                or not zipfile.is_zipfile(io.BytesIO(data))):
            raise packlib.PackError("Invalid automotive JAR: " + row["id"])
        inventories.append(mts_inventory.inventory(data, row["id"]))
        mod = {k: row[k] for k in ("name", "projectID", "fileID", "filename", "side", "source")}
        mod.update(url=url, sha256=packlib.digest(data), size=len(data))
        lock["mods"].append(mod)
        manifest["files"].append({"projectID": row["projectID"],
                                  "fileID": row["fileID"], "required": True})
        receipt["packs"].append({"id": row["id"], "fileID": row["fileID"],
                                 "sha256": mod["sha256"], "size": mod["size"]})
    with tempfile.TemporaryDirectory(prefix="hg-automotive-", dir=output.parent) as temp:
        candidate = Path(temp) / "definition"
        candidate.mkdir()
        shutil.copytree(source / "overrides", candidate / "overrides")
        packlib.write_json(candidate / "manifest.json", manifest)
        packlib.write_json(candidate / "pack.lock.json", lock)
        packlib.validate(candidate)
        packlib.write_json(candidate / "automotive-receipt.json", receipt)
        packlib.write_json(candidate / "mts-inventory.json", mts_inventory.summarize(inventories))
        if output.exists() or output.is_symlink():
            raise packlib.PackError("Output appeared during preparation.")
        candidate.rename(output)
    return receipt


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, default=ROOT)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--cohort", choices=("core", "all"), default="all")
    args = parser.parse_args()
    result = build(args.source, args.output, args.cohort)
    print(f"Prepared {len(result['packs'])} exact-file automotive candidates; not activated.")
