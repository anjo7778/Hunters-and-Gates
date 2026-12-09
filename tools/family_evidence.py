"""Exact kit coverage gate shared by the native collector and release packager."""
from pathlib import Path
import json
import hashlib


PLAYER_ONLY_ADDITIONS = frozenset({
    "sans_gaster_colossus", "sans_bone_lance", "sans_bone_vortex",
    "sans_soul_crush", "sans_soul_grip", "sans_soul_impact", "sans_soul_restoration",
    "sans_skeletal_reconstruction", "sans_soul_dominion", "sans_blastermination",
    "sans_skeletal_cataclysm",
    "sans_osteoforge",
    "sans_bone_platform", "sans_shortcut_anchor", "sans_bone_cage",
    "sans_spatial_pursuit", "sans_spatial_exchange", "sans_phantom_step",
    "sans_orange_bones", "sans_soul_drain", "sans_soul_levitation", "sans_soul_marionette",
    "sans_bone_fortress", "sans_soul_overdrive", "sans_spatial_prison",
    "sans_dimensional_shortcut", "sans_battle_trance", "sans_causality_lock",
    "sans_gaster_constellation", "sans_absolute_dominion", "sans_final_judgment",
    "sans_infinite_corridor", "sans_gaster_armageddon",
})

# Compatibility IDs remain enumerated; retirement requires actual refusal evidence.
RETIRED_ABILITIES = frozenset({"sans_gaster_colossus"})
RETIRED_REASON = "retired player Colossus compatibility identity"

# These four authored roots require unavailable pinned native qualifications.
# Negative admission evidence is separate from successfully executed gameplay.
NATIVE_QUALIFICATION_DENIALS = {
    "sans_absolute_dominion": "native true Authority qualification unavailable",
    "sans_final_judgment": "native true Authority qualification unavailable",
    "sans_infinite_corridor": "native true Authority qualification unavailable",
    "sans_gaster_armageddon": "native God qualification unavailable",
}
NATIVE_ROUTE_DENIALS = {
    "sans_dimensional_shortcut": "native discovered route unavailable in fixture",
}
NATIVE_ADMISSION_DENIALS = {**NATIVE_QUALIFICATION_DENIALS, **NATIVE_ROUTE_DENIALS}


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
    denied=evidence.get("player_native_qualification_denied",{})
    catalog_ids={a["id"] for a in catalog["abilities"] if a["family"] in families}
    if not isinstance(denied,dict) or any(key not in catalog_ids or key not in NATIVE_ADMISSION_DENIALS
            or reason!=NATIVE_ADMISSION_DENIALS[key] for key,reason in denied.items()):
        raise ValueError("Native qualification denials must identify exact supported unavailable gates.")
    retired={a["id"] for a in catalog["abilities"] if a["family"]=="sans" and a["id"] in RETIRED_ABILITIES}
    if evidence.get("player_retired_denied",{}) != {key:RETIRED_REASON for key in retired}:
        raise ValueError("Every retired compatibility identity requires exact native refusal evidence.")
    for family in families:
        abilities = {a["id"] for a in catalog["abilities"] if a["family"] == family}
        starters = {a["id"] for a in catalog["abilities"] if a["family"] == family and a.get("tier", "awakening") != "authority" and a["id"] not in PLAYER_ONLY_ADDITIONS}
        player_ids=evidence["players"][family]
        npc_ids=evidence["npcs"].get(family,[])
        family_denied=(abilities & denied.keys()) | (abilities & retired)
        if (set(player_ids) != abilities-family_denied or len(player_ids)!=len(abilities)-len(family_denied)
                or with_npcs and (set(npc_ids) != starters or len(npc_ids)!=len(starters))):
            raise ValueError("Incomplete native gameplay coverage for " + family)
    if not with_npcs:
        return {"status":"pass","families":len(families),"player_abilities":sum(len(v) for v in evidence["players"].values()),"player_retired_denied":len(retired),"player_native_qualification_denied":len(denied),"mode":"without_optional_society"}
    return {"status": "pass", "families": len(families), "player_abilities": sum(len(v) for v in evidence["players"].values()),
            "player_retired_denied":len(retired),"player_native_qualification_denied":len(denied),"npc_abilities": sum(len(v) for v in evidence["npcs"].values()), "npc_authority_denied": len(authority_families)}
