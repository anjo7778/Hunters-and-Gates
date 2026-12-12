"""Exact kit coverage gate shared by the native collector and release packager."""
from pathlib import Path
import json
import hashlib
from hunter_class_contract import ADOPTED_ONLY_PLAYER_SKILLS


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
}) | ADOPTED_ONLY_PLAYER_SKILLS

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
NATIVE_ADOPTED_MODE_DENIALS = {
    key: "native adopted ranged utility unavailable in legacy fixture" for key in ADOPTED_ONLY_PLAYER_SKILLS
}
NATIVE_ADMISSION_DENIALS = {**NATIVE_QUALIFICATION_DENIALS, **NATIVE_ROUTE_DENIALS, **NATIVE_ADOPTED_MODE_DENIALS}


def require_legacy_mode_denials(present, denied):
    """A legacy matrix cannot turn adopted-only additions into positive casts."""
    if not ADOPTED_ONLY_PLAYER_SKILLS.intersection(present) <= set(denied):
        raise ValueError('Every adopted-only utility needs actual unavailable-mode denial in the legacy fixture.')

MONARCH_QUALIFICATION_ROOTS = {
    "monarch_frost_domain": "frost",
    "monarch_frost_manifestation": "frost",
    "monarch_iron_rebuke": "iron_body",
    "monarch_iron_manifestation": "iron_body",
    "monarch_destruction_breath": "destruction",
    "monarch_destruction_manifestation": "destruction",
    "monarch_evolution_manifestation": "evolution",
    "monarch_evolution_pack": "evolution",
    "monarch_judgment_domain": "judgment",
    "monarch_judgment_manifestation": "judgment",
    "monarch_plague_domain": "plague",
    "monarch_plague_brood": "plague",
    "monarch_plague_manifestation": "plague",
    "monarch_creation_workshop": "creation",
    "monarch_creation_construct": "creation",
    "monarch_creation_manifestation": "creation",
    "monarch_void_domain": "void",
    "monarch_void_route": "void",
    "monarch_void_manifestation": "void",
}

# These adapters supply the native Hunter NPC path only. The original Ashborn
# player kit remains owned by SLR; a capability declaration is not a player cast
# or an unavailable-qualification exemption.
NPC_ONLY_CAPABILITIES = {
    "monarch_shadow_retinue": {"actor_scope": "npc_only", "native_player_owner": "sololeveling:ashborn"},
    "monarch_shadow_manifestation": {"actor_scope": "npc_only", "native_player_owner": "sololeveling:ashborn"},
}

LINEAGE_CERTIFICATES = {
    "destruction": ["monarch_destruction_heart", "monarch_destruction_legion", "monarch_destruction_vanguard"],
    "evolution": ["monarch_evolution_carapace", "monarch_evolution_lineage", "monarch_evolution_predator"],
    "judgment": ["monarch_judgment_discipline", "monarch_judgment_guard", "monarch_judgment_verdict"],
}

# Explicit advanced effect/render setup only. Ordinary family matrices retain
# their unearned Frost/Iron baseline; real earning scenarios supply no certificates.
MONARCH_DEVELOPMENT_CERTIFICATES = {
    "frost": ["monarch_frost_bastion", "monarch_frost_guardians"],
    "iron_body": ["monarch_iron_breach_counter", "monarch_iron_living_rampart", "monarch_iron_tempered_counter"],
}

CREATION_MATERIAL_COSTS = {"monarch_creation_workshop": 1, "monarch_creation_construct": 2}


def verify_route_fixtures(catalog, fixtures):
    required={'monarch_void_route'} & {ability['id'] for ability in catalog['abilities']}
    if type(fixtures) is not dict or set(fixtures)!=required:
        raise ValueError("Void route gameplay requires its exact paid owned-endpoint receipt.")
    expected={'scope':'paid_owned_endpoint_placement','travel_playthrough':False,'recorded_current_position':True,
              'new_owned_endpoints':1,'prior_owned_routes_restored_on_close':True}
    for key,receipt in fixtures.items():
        if type(receipt) is not dict or set(receipt)!=set(expected) or any(
                type(receipt[field]) is not type(value) or receipt[field]!=value for field,value in expected.items()):
            raise ValueError("Void route fixture must prove its owned placement and retain the travel boundary: "+key)


def verify_material_fixtures(catalog, fixtures, *, npc=False):
    ids={ability['id'] for ability in catalog['abilities']}
    required={key:count for key,count in CREATION_MATERIAL_COSTS.items() if key in ids}
    if type(fixtures) is not dict or set(fixtures)!=set(required):
        raise ValueError("Creation gameplay requires its exact finite original-material fixture receipts.")
    for key,count in required.items():
        expected={"setup":"controlled_initial_materials","natural_procurement_playthrough":False,
                  "initial_iron_ingots":3,"spent_iron_ingots":count,"remaining_iron_ingots":3-count,
                  "native_inventory_owner":"hunter_commerce" if npc else "player_inventory","no_refill_during_cast":True}
        receipt=fixtures[key]
        if type(receipt) is not dict or set(receipt)!=set(expected) or any(
                type(receipt[field]) is not type(value) or receipt[field]!=value for field,value in expected.items()):
            raise ValueError("Creation materials must debit their exact original owner without a cast refill: "+key)


def verify_lineage_fixtures(catalog, fixtures, *, advanced=False):
    certificates = LINEAGE_CERTIFICATES | (MONARCH_DEVELOPMENT_CERTIFICATES if advanced else {})
    ids = {ability['id'] for ability in catalog['abilities']}
    required = {key: monarch for key, monarch in MONARCH_QUALIFICATION_ROOTS.items()
                if key in ids and monarch in certificates}
    if type(fixtures) is not dict or set(fixtures) != set(required):
        raise ValueError("Monarch lineage gameplay requires exact declared earned-certificate fixtures.")
    for key, monarch in required.items():
        expected = {"setup": "synthetic_earned_certificates", "progression_playthrough": False,
                    "monarch_id": monarch, "certificate_ids": certificates[monarch],
                    "authenticated_identity": True, "original_portfolio_restored_on_close": True}
        receipt = fixtures[key]
        if type(receipt) is not dict or set(receipt) != set(expected) or any(
                type(receipt[field]) is not type(value) or receipt[field] != value
                for field, value in expected.items()):
            raise ValueError("Lineage render/gameplay fixtures must preserve exact ownership and earning boundaries: " + key)


def npc_only_capabilities(catalog):
    ids = {ability['id'] for ability in catalog['abilities']}
    return {key: dict(receipt) for key, receipt in NPC_ONLY_CAPABILITIES.items() if key in ids}


def verify_npc_only_capabilities(catalog, receipts):
    expected = npc_only_capabilities(catalog)
    if type(receipts) is not dict or set(receipts) != set(expected):
        raise ValueError("NPC-only adapters require their exact declared actor capability contract.")
    for key, expected_receipt in expected.items():
        receipt = receipts[key]
        if type(receipt) is not dict or set(receipt) != set(expected_receipt) or any(
                type(receipt[field]) is not str or receipt[field] != value
                for field, value in expected_receipt.items()):
            raise ValueError("NPC-only adapters cannot claim player casts or native player ownership: " + key)
    return set(expected)


def verify_monarch_qualification_fixtures(catalog, fixtures):
    """These casts need real native identity/claim fixtures; ordinary family mastery is insufficient."""
    required = set(MONARCH_QUALIFICATION_ROOTS) & {ability['id'] for ability in catalog['abilities']}
    if type(fixtures) is not dict or set(fixtures) != required:
        raise ValueError("Monarch gameplay requires every exact native qualification fixture.")
    for key, receipt in fixtures.items():
        expected = {"setup": "synthetic_earned_state", "progression_playthrough": False,
                    "monarch_id": MONARCH_QUALIFICATION_ROOTS[key], "native_selection_committed": True,
                    "native_unique_claim": True, "restores_original_native_state": True}
        if type(receipt) is not dict or set(receipt) != set(expected) or any(
                type(receipt[field]) is not type(value) or receipt[field] != value for field, value in expected.items()):
            raise ValueError("Monarch qualification must prove native selection/ownership and retain the fixture boundary: " + key)


def catalog_at(root: Path):
    return json.loads((root / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_text(encoding="utf-8"))


def catalog_hash_at(root: Path):
    return hashlib.sha256((root / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_bytes()).hexdigest()


def verify_gameplay(catalog, evidence, source, expected_catalog=None, *, with_npcs=True):
    if catalog.get('character_system') is not None:
        from hunter_class_contract import MODEL
        if catalog['character_system'] != MODEL:
            raise ValueError('Unknown character-system contract; original evidence must be preserved.')
        return verify_class_gameplay(catalog,evidence,source,expected_catalog,with_npcs=with_npcs)
    families = {f["id"] for f in catalog["families"] if f["enabled"]}
    if evidence.get("schema") != 1 or evidence.get("source_commit") != source:
        raise ValueError("Family gameplay evidence must match the exact current source.")
    if expected_catalog is not None and evidence.get("catalog_sha256")!=expected_catalog:
        raise ValueError("Family gameplay evidence belongs to different kit definitions.")
    verify_monarch_qualification_fixtures(catalog, evidence.get("player_monarch_qualification_fixtures", {}))
    npc_only = verify_npc_only_capabilities(catalog, evidence.get("npc_only_capabilities", {}))
    verify_lineage_fixtures(catalog, evidence.get("player_lineage_fixtures", {}))
    verify_lineage_fixtures(catalog if with_npcs else {"abilities": []}, evidence.get("npc_lineage_fixtures", {}))
    verify_material_fixtures(catalog, evidence.get("player_material_fixtures", {}))
    verify_material_fixtures(catalog if with_npcs else {"abilities": []}, evidence.get("npc_material_fixtures", {}), npc=True)
    verify_route_fixtures(catalog, evidence.get("player_route_fixtures", {}))
    verify_route_fixtures(catalog if with_npcs else {"abilities": []}, evidence.get("npc_route_fixtures", {}))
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
    require_legacy_mode_denials(catalog_ids,denied)
    for family in families:
        abilities = {a["id"] for a in catalog["abilities"] if a["family"] == family}
        starters = {a["id"] for a in catalog["abilities"] if a["family"] == family and a.get("tier", "awakening") != "authority" and a["id"] not in PLAYER_ONLY_ADDITIONS}
        player_ids=evidence["players"][family]
        npc_ids=evidence["npcs"].get(family,[])
        family_denied=abilities & denied.keys()
        expected_players = abilities-family_denied-npc_only
        if (set(player_ids) != expected_players or len(player_ids)!=len(expected_players)
                or with_npcs and (set(npc_ids) != starters or len(npc_ids)!=len(starters))):
            raise ValueError("Incomplete native gameplay coverage for " + family)
    if not with_npcs:
        return {"status":"pass","families":len(families),"player_abilities":sum(len(v) for v in evidence["players"].values()),"player_native_qualification_denied":len(denied),"npc_only_capabilities":len(npc_only),"mode":"without_optional_society"}
    return {"status": "pass", "families": len(families), "player_abilities": sum(len(v) for v in evidence["players"].values()),
            "player_native_qualification_denied":len(denied),"npc_abilities": sum(len(v) for v in evidence["npcs"].values()), "npc_authority_denied": len(authority_families), "npc_only_capabilities":len(npc_only)}


def verify_class_gameplay(catalog,evidence,source,expected_catalog=None,*,with_npcs=True):
    """Current class contract: complete positive gameplay and explicit retired-skill denials.

    The old catalogue remains the inventory. A retired technique cannot satisfy
    a positive gameplay requirement, and an active class/job cannot be labelled
    retired to avoid its original payment, physics or native qualification gates.
    """
    from hunter_class_contract import MODEL, CLASS_SKILLS, JOB_FAMILIES, JOB_VESSELS, inventory
    import uuid
    if type(evidence) is not dict or type(evidence.get('schema')) is not int or evidence.get('schema')!=2 \
            or evidence.get('character_system')!=MODEL or evidence.get('source_commit')!=source:
        raise ValueError('Class gameplay evidence must match the exact current source and character-system contract.')
    if expected_catalog is not None and evidence.get('catalog_sha256')!=expected_catalog:
        raise ValueError('Class gameplay evidence belongs to different kit definitions.')
    active,retired=inventory(catalog)
    families={f['id'] for f in catalog['families'] if f['enabled']}
    abilities={a['id']:a for a in catalog['abilities'] if a['family'] in families}
    verify_monarch_qualification_fixtures(catalog,evidence.get('player_monarch_qualification_fixtures',{}))
    npc_only=verify_npc_only_capabilities(catalog,evidence.get('npc_only_capabilities',{}))
    verify_lineage_fixtures(catalog,evidence.get('player_lineage_fixtures',{}))
    verify_lineage_fixtures(catalog if with_npcs else {'abilities':[]},evidence.get('npc_lineage_fixtures',{}))
    verify_material_fixtures(catalog,evidence.get('player_material_fixtures',{}))
    verify_material_fixtures(catalog if with_npcs else {'abilities':[]},evidence.get('npc_material_fixtures',{}),npc=True)
    verify_route_fixtures(catalog,evidence.get('player_route_fixtures',{}))
    verify_route_fixtures(catalog if with_npcs else {'abilities':[]},evidence.get('npc_route_fixtures',{}))
    denied=evidence.get('player_native_qualification_denied',{})
    if type(denied) is not dict or any(key not in active or key not in NATIVE_ADMISSION_DENIALS
            or reason!=NATIVE_ADMISSION_DENIALS[key] for key,reason in denied.items()):
        raise ValueError('Native qualification denials must retain the exact reviewed unavailable gates.')
    require_legacy_mode_denials(active,denied)
    authority_families={f['id'] for f in catalog['families'] if f['enabled'] and f.get('authority_eligible',False)}
    expected_authority=authority_families if with_npcs else set()
    authority=evidence.get('npc_authority_denied')
    if type(authority) is not list or len(authority)!=len(expected_authority) or set(authority)!=expected_authority:
        raise ValueError('Every original NPC Authority denial remains mandatory in the class contract.')
    admission=evidence.get('class_admission');negative=evidence.get('retired_class_denied')
    if type(admission) is not dict or set(admission)!={'players','npcs'} or type(negative) is not dict or set(negative)!={'players','npcs'}:
        raise ValueError('Both actor scopes must explicitly identify class admission and retired-skill denials.')
    totals={}
    for scope,enabled in (('players',True),('npcs',with_npcs)):
        eligible=set(abilities) if scope=='players' else {key for key,a in abilities.items()
            if a.get('tier','awakening')!='authority' and key not in PLAYER_ONLY_ADDITIONS}
        positive=(set(active)&eligible)-(set(denied)|npc_only if scope=='players' else set()) if enabled else set()
        rejected=retired&eligible if enabled else set()
        cases=evidence.get(scope)
        if type(cases) is not dict or set(cases)!=(families if enabled else set()):
            raise ValueError('Every original catalogue family requires an explicit actor case: '+scope)
        for family,values in cases.items():
            expected={key for key in positive if abilities[key]['family']==family}
            if type(values) is not list or len(values)!=len(expected) or set(values)!=expected:
                raise ValueError('Incomplete native class/job gameplay coverage for '+scope+'/'+family)
        proofs=admission[scope];failures=negative[scope]
        if type(proofs) is not dict or set(proofs)!=positive or type(failures) is not dict or set(failures)!=rejected:
            raise ValueError('Missing, extra or misclassified native class/job/retired evidence: '+scope)
        for key,proof in proofs.items():
            expected=active[key]
            if type(proof) is not dict or set(proof)!={'kind','native_class','native_job','native_vessel','native_claim_confirmed','owner_uuid','progression_playthrough'}:
                raise ValueError('Exact actual native actor qualification is required: '+key)
            if any(type(proof[field]) is not str for field in ('kind','native_class','native_job','native_vessel','owner_uuid')) \
                    or proof['kind']!=expected['kind'] or proof['native_class'] not in CLASS_SKILLS \
                    or type(proof['native_claim_confirmed']) is not bool or proof['progression_playthrough'] is not False:
                raise ValueError('Native class/job fixture boundaries cannot be replaced by a family grant: '+key)
            try:owner=uuid.UUID(proof['owner_uuid'])
            except (TypeError,ValueError,AttributeError) as error:raise ValueError('Missing actual native owner identity: '+key) from error
            if str(owner)!=proof['owner_uuid'] or owner.int==0:raise ValueError('Invalid native owner identity: '+key)
            if proof['native_job'] not in ('',*JOB_FAMILIES) or proof['native_claim_confirmed'] is not bool(proof['native_job']) \
                    or proof['native_vessel']!=JOB_VESSELS.get(proof['native_job'],''):
                raise ValueError('A native job requires its actual canonical claim: '+key)
            if expected['kind']=='ordinary_class':
                if proof['native_class']!=expected['native_class']:raise ValueError('Wrong native class for ordinary technique: '+key)
            elif proof['native_job']!=expected['native_job'] or proof['native_claim_confirmed'] is not True:
                raise ValueError('Wrong or unclaimed native job for advanced technique: '+key)
        for key,proof in failures.items():
            required={'registered_runtime_denied','resource_unchanged','cooldown_unchanged','native_state_unchanged','no_effects'}
            if type(proof) is not dict or set(proof)!=required|{'native_class','native_job'} \
                    or type(proof['native_class']) is not str or type(proof['native_job']) is not str \
                    or proof['native_class'] not in CLASS_SKILLS or proof['native_job']!='' \
                    or any(proof[field] is not True for field in required):
                raise ValueError('Retired skills require actual rejection with no resource, cooldown, native-state or effect change: '+key)
        totals[scope]=len(positive);totals[scope+'_retired_denied']=len(rejected)
    return {'status':'pass','character_system':MODEL,'families':len(families),
        'player_abilities':totals['players'],'npc_abilities':totals['npcs'],
        'player_retired_denied':totals['players_retired_denied'],'npc_retired_denied':totals['npcs_retired_denied'],
        'player_native_qualification_denied':len(denied),'npc_authority_denied':len(expected_authority),
        'npc_only_capabilities':len(npc_only),'mode':'with_optional_society' if with_npcs else 'without_optional_society'}
