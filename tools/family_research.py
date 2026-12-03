"""Validate family-owned research without changing runtime or provenance bytes.

`assemble(root, manifest=None)` returns the deterministic research aggregate.
The lead generator owns writing asset-library/research.json; this helper never
writes it. Pending scaffolds preserve available approved references without
claiming a new search, comparison, audition or in-game visual acceptance.
"""
from __future__ import annotations

import hashlib
import json
from pathlib import Path, PurePosixPath
import re
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = "asset-library/research.json"
ID = re.compile(r"[a-z][a-z0-9_]{0,79}\Z")
SHA = re.compile(r"[a-f0-9]{64}\Z")
SOURCE_SHA = re.compile(r"[a-f0-9]{40}\Z")
STATUSES = {"pending", "in_progress", "reviewed"}
DECISIONS = {"approved", "rejected", "unresolved", "native_reference", "original", "reused"}
TYPES = {"minecraft_mod", "online_library", "native", "original"}
SELECTED = {"approved", "native_reference", "original", "reused"}
FIELDS = {"schema", "family", "status", "gaps", "candidates", "existing_asset_refs", "preserved_exclusions"}
CANDIDATE_FIELDS = {"id", "source_type", "source_url", "author", "source_version", "source_files",
                    "license", "license_verified", "license_evidence", "decision", "asset_refs", "reason",
                    "comparison", "rendered_artifacts"}
COMPARISON_FIELDS = {"online_vs_mod", "visible_improvement", "technical_suitability"}

# These are preserved decisions from docs/ASSET_RESEARCH.md, not new research or
# permission assertions. An exclusion cannot be silently cleared by a lane.
HISTORICAL_EXCLUSIONS = (
    {"id": "electroblobs_wizardry", "source_url": "https://github.com/Electroblob77/Wizardry/blob/1.12.2/LICENSE.md",
     "author": "Electroblob77", "decision": "rejected", "reason": "Custom redistribution restrictions include art; permission required."},
    {"id": "irons_spells", "source_url": "https://github.com/iron431/irons-spells-n-spellbooks",
     "author": "iron431", "decision": "rejected", "reason": "Art reuse prohibited without permission; no import."},
    {"id": "ars_nouveau", "source_url": "https://github.com/baileyholl/Ars-Nouveau/blob/main/license.txt",
     "author": "baileyholl", "decision": "rejected", "reason": "LGPL code does not establish permission for reserved art; no import."},
    {"id": "spell_engine", "source_url": "https://github.com/ZsoltMolnarrr/SpellEngine",
     "author": "ZsoltMolnarrr", "decision": "unresolved", "reason": "Exact art license scope is not cleared; no import."},
    {"id": "psi", "source_url": "https://github.com/Vazkii/Psi",
     "author": "Vazkii", "decision": "unresolved", "reason": "Custom license requires asset-specific review; no import."},
    {"id": "academycraft", "source_url": "https://github.com/Paindar/AcademyCraft",
     "author": "Paindar / LambdaInnovation", "decision": "unresolved", "reason": "Fork/origin and art permissions remain unresolved; no import."},
    {"id": "tricksy_foxes", "source_url": "https://github.com/Lyinginbedmon/TricksyFoxes",
     "author": "Lyinginbedmon", "decision": "unresolved", "reason": "Metadata alone does not verify origin or per-asset exceptions; no import."},
    {"id": "roots_legacy", "source_url": None,
     "author": None, "decision": "unresolved", "reason": "Historical source lookup was unavailable; no inferred permission or import."},
    {"id": "weapons_of_miracles", "source_url": None,
     "author": None, "decision": "rejected", "reason": "All Rights Reserved compatibility dependency; no art or code extraction authorized."},
)
EXCLUSION_IDS = {record["id"] for record in HISTORICAL_EXCLUSIONS}


class ResearchError(ValueError):
    pass


def fail(message):
    raise ResearchError(message)


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            fail("Duplicate research JSON key: " + key)
        result[key] = value
    return result


def load(path):
    if not path.is_file() or path.is_symlink():
        fail("Missing family research source: " + str(path))
    try:
        return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique_object)
    except (json.JSONDecodeError, UnicodeError) as error:
        raise ResearchError("Invalid research JSON: " + str(path)) from error


def encode(value):
    return (json.dumps(value, ensure_ascii=False, indent=2) + "\n").encode("utf-8")


def text(value, label):
    if not isinstance(value, str) or not value.strip():
        fail("Missing research " + label)
    return value


def unique_strings(values, label):
    if not isinstance(values, list) or any(not isinstance(value, str) or not value.strip() for value in values):
        fail("Invalid research " + label)
    if len(values) != len(set(values)):
        fail("Duplicate research " + label)
    return values


def https(value, label):
    text(value, label)
    try:
        url = urlsplit(value)
    except ValueError as error:
        raise ResearchError("Invalid research URL: " + label) from error
    if url.scheme != "https" or not url.hostname or url.username or url.password or url.query or url.fragment:
        fail("Research links need permanent credential-free HTTPS: " + label)


def relative(value, label):
    text(value, label)
    parts = PurePosixPath(value)
    if parts.is_absolute() or ".." in parts.parts or "\\" in value or ":" in value or parts.as_posix() != value:
        fail("Unsafe research " + label)
    return parts


def asset_key(section, record):
    value = record.get("id") if section == "assets" else record.get("path")
    return section + ":" + text(value, "asset identifier")


def asset_index(manifest):
    if manifest.get("schema") != 1:
        fail("Research requires a versioned canonical asset manifest")
    result = {}
    paths = set()
    for section in ("assets", "first_party_assets"):
        if not isinstance(manifest.get(section), list):
            fail("Missing canonical asset section: " + section)
        for record in manifest[section]:
            key = asset_key(section, record)
            path = text(record.get("path"), "asset path")
            if key in result or path.lower() in paths:
                fail("Duplicate canonical research asset reference")
            result[key] = (section, record)
            paths.add(path.lower())
    return result


def canonical_refs(document):
    if not isinstance(document.get("records"), dict) or set(document["records"]) != {"assets", "first_party_assets"}:
        fail("Missing canonical family provenance sections")
    refs = list(unique_strings(document.get("shared_refs"), "shared asset references"))
    for section in ("assets", "first_party_assets"):
        if not isinstance(document["records"][section], list):
            fail("Invalid canonical family provenance records")
        refs.extend(asset_key(section, record) for record in document["records"][section])
    if len(refs) != len(set(refs)):
        fail("Duplicate canonical family asset references")
    return set(refs)


def verified_asset(root, key, index, checked=None):
    if key not in index:
        fail("Missing verified manifest asset reference: " + key)
    section, record = index[key]
    if checked is not None and key in checked:
        return section, record
    path = relative(record.get("path"), "asset path")
    file = root.joinpath(*path.parts)
    if (not file.is_file() or file.is_symlink() or root not in file.resolve().parents
            or any(parent.is_symlink() for parent in file.parents if parent != root)
            or not isinstance(record.get("sha256"), str) or not SHA.fullmatch(record["sha256"])
            or hashlib.sha256(file.read_bytes()).hexdigest() != record["sha256"]):
        fail("Research asset integrity mismatch: " + key)
    if section == "assets":
        from verify_asset_library import original_asset_allowed, font_asset_allowed
        original = original_asset_allowed(record, path.as_posix())
        font = font_asset_allowed(record, path.as_posix())
        if record.get("license_verified") is not True or (not original and not font and record.get("license") not in {"MIT", "CC0-1.0"}):
            fail("Unverified research asset permission: " + key)
        if not original:
            for field in ("source_url", "license_evidence"):
                https(record.get(field), field)
        for field in ("author", "attribution", "source_path"):
            text(record.get(field), field)
    elif (not isinstance(record.get("source_commit"), str) or not SOURCE_SHA.fullmatch(record["source_commit"])
          or not record.get("provenance")):
        fail("Unverified first-party research provenance: " + key)
    if checked is not None:
        checked.add(key)
    return section, record


def rendered_artifacts(records):
    if not isinstance(records, list):
        fail("Invalid rendered artifact references")
    seen = set()
    for record in records:
        if not isinstance(record, dict) or set(record) != {"reference", "source_commit", "sha256"}:
            fail("Incomplete rendered research artifact")
        reference = text(record["reference"], "rendered artifact reference")
        if reference.startswith("https://"):
            https(reference, "rendered artifact")
        else:
            relative(reference, "rendered artifact reference")
            if not reference.startswith(("test-results/", "docs/", "powers/families/")):
                fail("Unsafe rendered research artifact reference")
        if reference in seen:
            fail("Duplicate rendered research artifact")
        seen.add(reference)
        if (not isinstance(record["source_commit"], str) or not SOURCE_SHA.fullmatch(record["source_commit"])
                or not isinstance(record["sha256"], str) or not SHA.fullmatch(record["sha256"])):
            fail("Rendered research artifacts require exact source and image hashes")


def validate_family(root, family, document, assets, index, checked=None, legacy_refs=None):
    if (not isinstance(document, dict) or set(document) != FIELDS or document.get("schema") != 1
            or document.get("family") != family):
        fail("Cross-family or invalid research envelope: " + family)
    if document["status"] not in STATUSES:
        fail("Invalid research status: " + family)
    unique_strings(document["gaps"], "gaps")
    existing = unique_strings(document["existing_asset_refs"], "existing asset references")
    allowed = canonical_refs(assets)
    if not set(existing) <= allowed:
        fail("Cross-family research asset reference: " + family)
    if set(existing) != allowed:
        fail("Missing preserved canonical asset references: " + family)
    for ref in existing:
        verified_asset(root, ref, index, checked)
    exclusions = unique_strings(document["preserved_exclusions"], "historical exclusions")
    if set(exclusions) != EXCLUSION_IDS:
        fail("Historical asset exclusions must be preserved: " + family)
    candidates = document["candidates"]
    if not isinstance(candidates, list):
        fail("Invalid research candidates: " + family)
    ids = set()
    selected_refs = set()
    new_imports = set()
    new_originals = set()
    selected = 0
    for item in candidates:
        if not isinstance(item, dict) or set(item) != CANDIDATE_FIELDS:
            fail("Incomplete research candidate: " + family)
        key = item["id"]
        if not isinstance(key, str) or not ID.fullmatch(key) or key in ids:
            fail("Duplicate or invalid research candidate ID: " + family)
        ids.add(key)
        decision = item["decision"]
        if decision not in DECISIONS or item["source_type"] not in TYPES or type(item["license_verified"]) is not bool:
            fail("Invalid research candidate decision/type: " + key)
        text(item["reason"], "decision reason")
        if item["source_url"] is not None:
            https(item["source_url"], "candidate source")
        elif item["source_type"] != "original":
            fail("External/native research needs a source link: " + key)
        for field in ("author", "source_version", "license"):
            if item[field] is not None:
                text(item[field], field)
        files = unique_strings(item["source_files"], "exact source files")
        evidence = unique_strings(item["license_evidence"], "license evidence")
        for url in evidence:
            https(url, "license evidence")
        refs = unique_strings(item["asset_refs"], "selected asset references")
        if not set(refs) <= allowed:
            fail("Cross-family selected asset reference: " + key)
        comparison = item["comparison"]
        if not isinstance(comparison, dict) or set(comparison) != COMPARISON_FIELDS:
            fail("Missing mod versus online research comparison: " + key)
        for value in comparison.values():
            if not isinstance(value, str):
                fail("Invalid research comparison: " + key)
        rendered_artifacts(item["rendered_artifacts"])
        if decision in SELECTED:
            selected += 1
            if selected_refs.intersection(refs):
                fail("Duplicate selected research asset reference: " + key)
            selected_refs.update(refs)
            for field in ("online_vs_mod", "technical_suitability"):
                text(comparison[field], "comparison " + field)
            if item["source_type"] == "online_library" and decision != "reused":
                text(comparison["visible_improvement"], "visible improvement over mod candidates")
            if decision in {"approved", "reused"}:
                if not refs or not files or not item["source_version"] or not item["author"]:
                    fail("Approved/reused selection requires exact source version, files and verified references: " + key)
                for ref in refs:
                    section, record = verified_asset(root, ref, index, checked)
                    if (section == "assets" and item["source_type"] not in {"minecraft_mod", "online_library"}
                            or section == "first_party_assets" and item["source_type"] != "original"):
                        fail("Selection origin does not match verified asset provenance: " + key)
                    if section == "assets" and (item["license_verified"] is not True or item["license"] != record["license"] or not evidence):
                        fail("Unverified approved selection permission: " + key)
                    if decision == "approved" and section != "assets":
                        fail("Imported selection must reference imported provenance: " + key)
                    if decision == "approved":
                        if (item["source_url"] != record["source_url"] or item["author"] != record["author"]
                                or record["source_path"] not in files or record["license_evidence"] not in evidence):
                            fail("Approved selection must match exact canonical source/files/permission evidence: " + key)
                        new_imports.add(ref)
            elif decision == "native_reference":
                if item["source_type"] != "native" or refs or not files or not item["source_version"]:
                    fail("Native references must identify runtime resources without copied asset refs: " + key)
            elif decision == "original":
                if item["source_type"] != "original":
                    fail("Original research must identify original authoring: " + key)
                for ref in refs:
                    if verified_asset(root, ref, index, checked)[0] != "first_party_assets":
                        fail("Original research cannot relabel imported art: " + key)
                    new_originals.add(ref)
        elif refs:
            fail("Rejected/unresolved research cannot select imported assets: " + key)
    if document["status"] == "reviewed" and (not candidates or not selected):
        fail("Reviewed family research needs a documented selection, native reference or original plan: " + family)
    if legacy_refs is not None:
        for section, selections in (("assets", new_imports), ("first_party_assets", new_originals)):
            new_owned = {asset_key(section, item) for item in assets["records"][section]} - legacy_refs
            if not new_owned <= selections:
                fail("New family art requires explicit approved/original research selection: " + family)
    return document


def assemble(root=ROOT, manifest=None):
    """Return an index from authored fragments; never acquire assets or write files."""
    root = Path(root).resolve()
    baseline = load(root / "powers/baseline.json")
    families = unique_strings(baseline.get("families"), "baseline family IDs")
    if not families or any(not ID.fullmatch(family) for family in families):
        fail("Invalid research family inventory")
    directories = {path.name for path in (root / "powers/families").iterdir() if path.is_dir()}
    if directories != set(families):
        fail("Missing or unexpected family research directory")
    index = asset_index(manifest if manifest is not None else load(root / "asset-library/manifest.json"))
    legacy_refs = None
    if "asset_order" in baseline:
        if not isinstance(baseline["asset_order"], dict) or set(baseline["asset_order"]) != {"assets", "first_party_assets"}:
            fail("Invalid reviewed legacy research asset inventory")
        legacy_refs = set()
        for section in ("assets", "first_party_assets"):
            legacy_refs.update(unique_strings(baseline["asset_order"][section], "legacy asset references"))
    documents = []
    checked = set()
    for family in sorted(families):
        directory = root / "powers/families" / family
        assets = load(directory / "assets.json")
        if assets.get("schema") != 1 or assets.get("family") != family:
            fail("Cross-family canonical research asset envelope")
        documents.append(validate_family(root, family, load(directory / "research.json"), assets, index, checked, legacy_refs))
    return {"schema": 1, "policy": "mod_first_online_if_demonstrably_better_mit_cc0_only",
            "historical_exclusion_source": "docs/ASSET_RESEARCH.md",
            "historical_exclusions": [dict(record) for record in HISTORICAL_EXCLUSIONS], "families": documents}


def initial_record(family, refs, exclusions=None):
    """Return an honest pending envelope for lead-only migration or a fixture."""
    if not isinstance(family, str) or not ID.fullmatch(family):
        fail("Invalid initial research family ID")
    references = unique_strings(list(refs), "initial asset references")
    preserved = unique_strings(list(EXCLUSION_IDS if exclusions is None else exclusions), "initial exclusions")
    if set(preserved) != EXCLUSION_IDS:
        fail("Historical asset exclusions must be preserved")
    return {"schema": 1, "family": family, "status": "pending",
        "gaps": ["Mandatory family-specific mod search, licensed online comparison and missing-component audit remain pending.",
                 "Preserve existing approved resources; actual family-specific Minecraft visual acceptance remains pending."],
        "candidates": [], "existing_asset_refs": sorted(references), "preserved_exclusions": sorted(preserved)}


def scaffold(root=ROOT):
    """Add honest pending records only; never overwrite an existing research record."""
    root = Path(root).resolve()
    created = []
    for family in sorted(load(root / "powers/baseline.json")["families"]):
        directory = root / "powers/families" / family
        destination = directory / "research.json"
        if destination.exists():
            continue
        document = initial_record(family, canonical_refs(load(directory / "assets.json")))
        destination.write_bytes(encode(document))
        created.append(family)
    return created


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--scaffold", action="store_true", help="Lead-only: add missing pending records without replacing existing ones")
    args = parser.parse_args()
    if args.scaffold:
        print(json.dumps({"created": scaffold()}, indent=2))
    result = assemble()
    print(json.dumps({"status": "passed", "families": len(result["families"]),
        "research_statuses": {status: sum(f["status"] == status for f in result["families"]) for status in sorted(STATUSES)}}, indent=2))
