"""Read-only inventory of MTS archive definitions, not a native registry dump.

Never extract or redistribute assets. Record only definition paths, pack IDs,
counts and bounded diagnostics. The inventory does not infer road vehicles from
file names or treat aircraft, skins, variants, trailers or conditional content
as independently drivable vehicles.
"""
from __future__ import annotations

import collections
import io
import json
from pathlib import PurePosixPath
import re
import zipfile

MAX_ENTRIES = 120_000
MAX_MASTER = 256 * 1024
MAX_DEFINITION = 2 * 1024 * 1024
PACK_ID = re.compile(r"[a-z0-9_.-]+\Z")
STRUCTURES = {0, 1, 2}
CATEGORIES = {"vehicles", "parts", "decors", "items", "skins", "poles", "instruments", "bullets"}


def inventory(data, source_id):
    """Report archive candidates; missing/ambiguous metadata stays visible."""
    result = {"source_id": source_id, "status": "static_only", "packs": [],
              "issues": [], "unassigned_master_paths": []}
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        entries = archive.infolist()
        if len(entries) > MAX_ENTRIES:
            raise ValueError("Automotive archive exceeds entry limit")
        counts = collections.Counter(e.filename for e in entries)
        names = sorted(counts)
        duplicates = [n for n in names if counts[n] > 1]
        if duplicates:
            result["issues"].append({"kind": "duplicate_zip_paths", "count": len(duplicates)})
        for name in names:
            path = PurePosixPath(name)
            if path.name != "packdefinition.json":
                continue
            # MTS has used both namespace-root and assets namespace layouts.
            # The actual master ID is authoritative for this static inventory.
            info = archive.getinfo(name)
            if counts[name] != 1 or info.file_size > MAX_MASTER:
                result["issues"].append({"kind": "ambiguous_or_large_master", "path": name})
                continue
            try:
                obj = json.loads(archive.read(info).decode("utf-8-sig"))
                if not isinstance(obj, dict):
                    raise ValueError("master not an object")
                pack_id = obj["packID"]
                structure = obj.get("fileStructure", 0)
                if (not isinstance(pack_id, str) or not PACK_ID.fullmatch(pack_id)
                        or type(structure) is not int or structure not in STRUCTURES):
                    raise ValueError("unknown pack identity or layout")
            except (ValueError, UnicodeError, KeyError):
                result["issues"].append({"kind": "unparsed_master", "path": name})
                result["unassigned_master_paths"].append(name)
                continue
            prefix = f"assets/{pack_id}/"
            definitions = []
            categories = collections.Counter()
            for candidate in names:
                if not candidate.startswith(prefix) or not candidate.endswith(".json"):
                    continue
                tail = candidate[len(prefix):].split("/")
                if structure in (0, 1):
                    if "jsondefs" not in tail:
                        continue
                    index = tail.index("jsondefs") + 1
                else:
                    index = next((i for i, v in enumerate(tail[:-1]) if v in CATEGORIES), -1)
                    if index < 0 or any(v in {"models", "textures", "language", "sounds", "jsondefs"}
                                        for v in tail[:index]):
                        continue
                    if tail[-1].endswith("_item.json"):
                        continue
                if index >= len(tail) - 1 or tail[index] not in CATEGORIES:
                    continue
                category = tail[index]
                categories[category] += 1
                if category == "vehicles":
                    definitions.append({"path": candidate, "conditional": index > (1 if structure in (0, 1) else 0),
                                        "oversized": archive.getinfo(candidate).file_size > MAX_DEFINITION})
            result["packs"].append({"pack_id": pack_id, "master_path": name,
                                     "file_structure": structure,
                                     "category_counts": dict(sorted(categories.items())),
                                     "vehicle_definition_candidates": definitions})
    if source_id != "mts" and not result["packs"]:
        result["issues"].append({"kind": "no_parsed_content_master"})
    return result


def summarize(reports):
    """Detect duplicate master identities across the whole selected cohort."""
    owners = collections.defaultdict(list)
    for report in reports:
        for pack in report["packs"]:
            owners[pack["pack_id"]].append(report["source_id"])
    conflicts = [{"pack_id": k, "sources": v}
                 for k, v in sorted(owners.items()) if len(v) > 1]
    return {"schema": 1, "status": "static_inventory_not_native_registry",
            "archives": reports, "duplicate_pack_ids": conflicts,
            "vehicle_definition_candidates": sum(
                len(pack["vehicle_definition_candidates"])
                for report in reports for pack in report["packs"]),
            "requires_native_review": True}
