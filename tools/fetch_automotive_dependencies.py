"""Fetch exact smoke-tested automotive artifacts for isolated development runs.

This never edits pack.lock.json, the managed manifest, or activation state.
The recorded pins identify bytes; they do not qualify native gameplay.
"""
from __future__ import annotations

import argparse
from pathlib import Path

import packlib
from stage_global_automotive import cdn_url, select


ROOT = Path(__file__).resolve().parents[1]


def pinned_dependencies(root: Path, cohort: str) -> list[dict]:
    if cohort not in {"engine", "core", "all"}:
        raise packlib.PackError("Unknown automotive runtime cohort.")
    directory = Path(root) / "profiles" / "global-automotive"
    catalog = packlib.read_json(directory / "catalog.json")
    pins = packlib.read_json(directory / "all-smoke-pins.json")
    core = packlib.read_json(directory / "core-smoke-pins.json")
    for receipt in (pins, core):
        if (type(receipt.get("schema")) is not int or receipt["schema"] != 1
                or receipt.get("minecraft") != catalog["minecraft"]
                or receipt.get("neoforge") != catalog["neoforge"]
                or receipt.get("status") != "server_smoke_only_not_native_qualified"):
            raise packlib.PackError("Unsupported automotive smoke pin receipt.")
    all_rows = select(catalog, "all")
    core_rows = select(catalog, "core")
    by_id = {row["id"]: row for row in pins["packs"]}
    core_by_id = {row["id"]: row for row in core["packs"]}
    if (len(by_id) != len(pins["packs"]) or set(by_id) != {r["id"] for r in all_rows}
            or len(core_by_id) != len(core["packs"])
            or set(core_by_id) != {r["id"] for r in core_rows}):
        raise packlib.PackError("Missing or duplicate automotive smoke pins.")
    result = []
    for row in all_rows:
        pin = by_id[row["id"]]
        if any(pin.get(k) != row[k] for k in ("projectID", "fileID", "filename")):
            raise packlib.PackError("Automotive catalog and smoke pin disagree: " + row["id"])
        if row["id"] in core_by_id and any(
                core_by_id[row["id"]].get(k) != pin.get(k)
                for k in ("projectID", "fileID", "filename", "sha256", "size")):
            raise packlib.PackError("Core and all smoke pins disagree: " + row["id"])
        if (not isinstance(pin.get("sha256"), str) or not packlib.HEX.fullmatch(pin["sha256"])
                or type(pin.get("size")) is not int or not 0 < pin["size"] <= packlib.MAX_FILE):
            raise packlib.PackError("Invalid automotive artifact pin: " + row["id"])
        if (cohort == "all" or cohort == "core" and row["id"] in core_by_id
                or cohort == "engine" and row["id"] == "mts"):
            result.append({**row, "url": cdn_url(row), "sha256": pin["sha256"], "size": pin["size"]})
    return result


def prepare(root: Path, cohort: str = "engine") -> list[Path]:
    root = Path(root).resolve()
    rows = pinned_dependencies(root, cohort)
    destination = packlib.inside(root, root / "addon" / ".automotive-libs")
    cache = packlib.inside(root, root / "addon" / ".automotive-cache")
    destination.mkdir(parents=True, exist_ok=True)
    prepared = []
    for mod in rows:
        path = packlib.inside(root, destination / mod["filename"])
        if (not path.is_file() or path.stat().st_size != mod["size"]
                or packlib.file_hash(path) != mod["sha256"]):
            packlib.atomic(path, packlib.mod_bytes(mod, cache))
        prepared.append(path)
        print(f"Verified automotive {mod['id']} ({mod['sha256']})", flush=True)
    return prepared


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cohort", choices=("engine", "core", "all"), default="engine")
    args = parser.parse_args()
    prepare(ROOT, args.cohort)
