"""Exact kit coverage gate shared by the native collector and release packager."""
from pathlib import Path
import json
import hashlib


PLAYER_ONLY_ADDITIONS = frozenset({
    "sans_gaster_colossus", "sans_bone_lance", "sans_bone_vortex",
    "sans_soul_crush", "sans_soul_grip", "sans_soul_impact", "sans_soul_restoration",
    "sans_skeletal_reconstruction", "sans_soul_dominion", "sans_blastermination",
    "sans_skeletal_cataclysm",
})


def catalog_at(root: Path):
    return json.loads((root / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_text(encoding="utf-8"))


def catalog_hash_at(root: Path):
    return hashlib.sha256((root / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_bytes()).hexdigest()


def verify_gameplay(catalog, evidence, source, expected_catalog=None, *, with_npcs=True):
    families = {f["id"] for f in catalog["families"] if f["enabled"]}
    if evidence.get("schema") != 1 or evidence.get("source_commit") != source:
        raise ValueError("Family gameplay evidence must match the exact current source.")
    if expected_catalog is not None and evidence.get("catalog_sha256")!=expected_catalog:
        raise ValueError("Family gameplay evidence belongs to different kit definitions.")
    if set(evidence.get("players", {})) != families or with_npcs and set(evidence.get("npcs", {})) != families:
        raise ValueError("Missing player or NPC family gameplay cases.")
    if not with_npcs and (evidence.get("npcs") != {} or evidence.get("npc_authority_denied") != []):
        raise ValueError("Absent-Society evidence must identify its player-only fixture.")
    authority_families={f['id'] for f in catalog['families'] if f['enabled'] and f.get('authority_eligible',False)}
    if with_npcs and set(evidence.get("npc_authority_denied", [])) != authority_families:
        raise ValueError("Every eligible NPC family must reject Authority acquired from mastery alone.")
    for family in families:
        abilities = {a["id"] for a in catalog["abilities"] if a["family"] == family}
        starters = {a["id"] for a in catalog["abilities"] if a["family"] == family and a.get("tier", "awakening") != "authority" and a["id"] not in PLAYER_ONLY_ADDITIONS}
        player_ids=evidence["players"][family]
        npc_ids=evidence["npcs"].get(family,[])
        if (set(player_ids) != abilities or len(player_ids)!=len(abilities)
                or with_npcs and (set(npc_ids) != starters or len(npc_ids)!=len(starters))):
            raise ValueError("Incomplete native gameplay coverage for " + family)
    if not with_npcs:
        return {"status":"pass","families":len(families),"player_abilities":sum(len(v) for v in evidence["players"].values()),"mode":"without_optional_society"}
    return {"status": "pass", "families": len(families), "player_abilities": sum(len(v) for v in evidence["players"].values()),
            "npc_abilities": sum(len(v) for v in evidence["npcs"].values()), "npc_authority_denied": len(authority_families)}
