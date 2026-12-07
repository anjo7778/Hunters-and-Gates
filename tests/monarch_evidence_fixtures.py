"""Synthetic validator input only; these dictionaries are never native acceptance receipts."""
from family_evidence import (MONARCH_QUALIFICATION_ROOTS, LINEAGE_CERTIFICATES, MONARCH_DEVELOPMENT_CERTIFICATES,
                             CREATION_MATERIAL_COSTS, npc_only_capabilities)
from monarch_development_evidence import MONARCH_DEVELOPMENT_FRAMES


def lineages(catalog,advanced=False):
    certificates=LINEAGE_CERTIFICATES | (MONARCH_DEVELOPMENT_CERTIFICATES if advanced else {})
    ids={ability['id'] for ability in catalog['abilities']}
    return {key:{'setup':'synthetic_earned_certificates','progression_playthrough':False,
                 'monarch_id':identity,'certificate_ids':list(certificates[identity]),
                 'authenticated_identity':True,'original_portfolio_restored_on_close':True}
            for key,identity in MONARCH_QUALIFICATION_ROOTS.items() if key in ids and identity in certificates}


def materials(catalog,npc=False):
    ids={ability['id'] for ability in catalog['abilities']}
    return {key:{'setup':'controlled_initial_materials','natural_procurement_playthrough':False,
                 'initial_iron_ingots':3,'spent_iron_ingots':count,'remaining_iron_ingots':3-count,
                 'native_inventory_owner':'hunter_commerce' if npc else 'player_inventory','no_refill_during_cast':True}
            for key,count in CREATION_MATERIAL_COSTS.items() if key in ids}


def routes(catalog):
    return {key:{'scope':'paid_owned_endpoint_placement','travel_playthrough':False,'recorded_current_position':True,
                 'new_owned_endpoints':1,'prior_owned_routes_restored_on_close':True}
            for key in {'monarch_void_route'} & {a['id'] for a in catalog['abilities']}}


def add_field_outcomes(result):
    gameplay=result.get('family_gameplay',{})
    if 'monarch_plague_domain' in gameplay:
        gameplay['monarch_plague_domain'].update(poison_susceptible_target='minecraft:pillager',actual_poison_infection=True,
                                               target_health_before=500,target_health_after=498)
    if 'monarch_creation_workshop' in gameplay:
        gameplay['monarch_creation_workshop'].update(original_worn_item_repaired=True,item_damage_before=100,item_damage_after=96)


def add_monarch_development(catalog, result, *, focused=False):
    """Model inputs for rejecting false claims; not output from a native test or renderer."""
    ids = {ability['id'] for ability in catalog['abilities']}
    actor = '00000000-0000-4000-8000-000000000101'
    for key, name in MONARCH_DEVELOPMENT_FRAMES.items():
        if key not in ids:
            continue
        phase = {'actor_scope': 'player', 'caster_uuid': actor,
                 'certificate_setup': 'synthetic_earned_certificates',
                 'render_marker_in_frame': True, 'gui_hidden': focused}
        if key.startswith('monarch_frost_'):
            pillar = key == 'monarch_frost_domain'
            count, health = (3, 16) if pillar else (1, 32)
            bodies = [f'00000000-0000-4000-8001-{i:012d}' for i in range(1, count + 1)]
            phase.update(monarch_id='frost', body_kind='cold_bastion' if pillar else 'winter_guardian',
                         render_marker='ice:frost_bastion' if pillar else 'ice:frost_guardian',
                         server_paid_bodies=True, server_body_uuids=bodies, synced_body_uuids=list(bodies),
                         synced_body_count=count, body_health=[health] * count, body_max_health=[health] * count)
        else:
            phase.update(monarch_id='iron_body', demonstrated_specialization='monarch_iron_tempered_counter',
                         render_marker='super_strength:effect_5',
                         aggressor_uuid='00000000-0000-4000-8002-000000000001', native_prevented_damage=2,
                         native_melee_damage=5, velocity_change_squared=.25, ticks_after_guard=20,
                         server_counter_uuid='00000000-0000-4000-8003-000000000001',
                         synced_counter_uuid='00000000-0000-4000-8003-000000000001',
                         native_follow_up={'mode':'controlled_native_key_mapping', 'key_down_observed':True,
                             'released_before_melee':True, 'guard_actor_position':[.5,81,.5],
                             'guard_aggressor_position':[.5,81,2], 'melee_actor_position':[.5,81,2],
                             'melee_aggressor_position':[.5,81,4], 'forward_travel':1.5,
                             'native_interaction_range':3, 'native_reachable':True})
        result.setdefault('screenshots', {}).setdefault(name, {}).update(
                world_frame=30, source_ability=key, close_caster_view=True, family_phase=phase)
        result.setdefault('family_probe_checks', {})[key] = ['Synthetic validator model of the bounded native observation']
        result.setdefault('family_render_audit', {}).setdefault(key, []).append(phase['render_marker'])
    return result


def add_monarch_forms(catalog,result,focused=False):
    npc_ids=set(npc_only_capabilities(catalog))
    for ability in catalog['abilities']:
        key=ability['id'];npc=key in npc_ids
        if key not in MONARCH_QUALIFICATION_ROOTS and not npc:continue
        name=('npc_family_' if npc else 'family_')+key
        frame=result.setdefault('screenshots',{}).setdefault(name,{})
        if focused:
            frame.update(gui_hidden=True,focused_camera_type='FIRST_PERSON' if npc else 'THIRD_PERSON_BACK')
            if npc:frame.update(camera_focus_uuid=frame.get('caster_entity_uuid'),native_actor_center_dot=1)
        for step in ability['operators']:
            mode=step.get('mode','')
            if step['type']=='transformation' and mode.startswith('monarch_'):
                frame.update(monarch_form_mode=mode,monarch_form_in_frame=True)
                result.setdefault('family_render_audit',{}).setdefault(key,[]).append(ability['family']+':form_'+mode)


def add_npc_gallery(catalog,result):
    result['npc_only_capabilities']=npc_only_capabilities(catalog)
    ids=set(result['npc_only_capabilities'])
    result['family_npc_native_casts']=sorted(ids)
    result['family_npc_gameplay']={}
    result['family_npc_qualification_fixtures']={}
    for index,key in enumerate(sorted(ids),1):
        actor=f'00000000-0000-4000-8000-{index:012d}'
        owner=f'00000000-0000-4000-8001-{index:012d}'
        retinue=key=='monarch_shadow_retinue'
        result['family_npc_qualification_fixtures'][key]={
            'setup':'synthetic_earned_state','progression_playthrough':False,'monarch_id':'shadow',
            'native_career_observed':True,'native_unique_claim':True,'restores_original_policy':True,
            'eligible_hostile_defeat_recorded':True,'saved_retainer_count':1}
        result['family_npc_gameplay'][key]={
            'actor_scope':'npc_only','native_cast_path':'paid_native_npc_adapter',
            'caster_entity_uuid':actor,'native_hunter_uuid':owner,'native_monarch_id':'shadow',
            'native_unique_claim':True,'native_cooldown_committed':True,'native_fatigue_before':0,
            'native_fatigue_after':12,'native_skill_uses':1,'base_scale':1,
            'target_health_before':500,'target_health_after':480 if retinue else 500,
            'functional_outcome':'saved_retainer_deployed_and_damaged_hostile' if retinue else 'paid_manifestation_attributes_changed',
            'deployed_body_count':1 if retinue else 0,'deployed_body_types':['minecraft:skeleton'] if retinue else [],
            'fixture_profile_and_claim_removed':True}
        ability=next(a for a in catalog['abilities'] if a['id']==key)
        scale=next((s['scale'] for s in ability['operators'] if s['type']=='transformation' and 'scale' in s),1)
        frame=result.setdefault('screenshots',{}).setdefault('npc_family_'+key,{})
        frame.update({'actor_scope':'npc_only','source_ability':key,'caster_entity_uuid':actor,
                      'native_actor_visible':True,'client_actor_scale':scale,
                      'visible_retainer_types':['minecraft:skeleton'] if retinue else [],
                      'world_frame':20+index,'render_frame':40+index})
        result.setdefault('family_render_audit',{})[key]=['necromancy:effect_4']
    return result
