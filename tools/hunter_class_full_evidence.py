"""Class-specific metadata gates used beside the original PNG/gameplay reader.

These helpers alone do not establish runtime acceptance or validate image bytes.
"""
import math
from uuid import UUID
from hunter_class_contract import MODEL, CLASS_SKILLS
from verify_hunter_class_rendered import ROLES, verify_advancement_controls

CLASS_BROWSER_FRAMES={'class_creation':'FIGHTER',**{'settings_class_'+role.lower():role for role in ROLES}}
CLASS_OWNER_FRAMES={'class_advancement_draft':('loaded','base_revision'),
    'class_advancement_draft_wide':('loaded','base_revision'),
    'class_advancement_conflict':('conflict','base_revision'),
    'class_advancement_applied':('applied','applied_revision')}
CLASS_EXTRA_FRAMES={'class_fighter_overpower','class_fighter_strike','class_tank_bulwark','npc_tank_bulwark','npc_class_mage'}
CLASS_UI_FRAMES=set(CLASS_BROWSER_FRAMES)|set(CLASS_OWNER_FRAMES)
CLASS_CHECKS={
    'retired assignment command cannot awaken a hunter','ordinary Fighter skill synchronizes without System unlock',
    'creation class draft reaches the real server','open class settings through actual pause entry',
    'unapplied class advancement draft preserves server rules','native class advancement draft survives desktop and normal resize',
    'class advancement conflict keeps the unsaved draft and base revision',
    'stale class advancement payload preserves concurrent server rules','class advancement reload adopts current server revision',
    'actual owner commits reviewed class advancement rules','class advancement owner receives applied reply',
    'Fighter reinforcement changes actual combat attributes','Fighter strike damages all three actual native-valid targets',
    'ordinary Fighter source cleanup restores original combat attributes',
    'actual native Tank shield preserves health without retired charge',
    'native Tank Bulwark damages target and pays its own cooldown',
    'retired Kinetic release cannot follow a legitimate native shield',
    'ordinary native Mage casts through its existing combat AI','ordinary native Mage paid projectile damages actual target',
    'actual native NPC Tank guard cannot create retired charge','native NPC Tank AI pays once for actual class Bulwark',
    'native NPC Tank Bulwark rendered screenshot','native Tank class state saved without retired charge',
    'native Tank class and cooldown survive actual reconnect',
    'restore completed disposable native job scope after all gameplay and saved-world checks',
    *('class card keeps the unawakened native owner '+role for role in ROLES),
}
REPLACED_CHECKS={
    'unawakened command rejects assignment','native skills synchronize before System unlock',
    'mantle buffs actual player attributes','arc damages native-valid target','family change clears mantle',
    'real damage event credits guard energy','kinetic release damages target and spends charge',
    'phase native movement crosses solid wall','phase restores native collision and gravity','phase client collision restores',
    'creation power draft reaches the real server','open world settings through pause entry',
    'implemented power settings are editable','unapplied settings never change the server',
    'stale settings response preserves the unsaved draft','stale payload cannot overwrite current world settings',
    'explicit settings reload adopts current revision','owner payload commits the displayed world settings',
    'actual native NPC guard earns Kinetic energy','native NPC Kinetic AI spends charge and native fatigue',
    'native NPC Kinetic wave rendered screenshot','native Kinetic state saved without transient charge',
    'native Kinetic family and cooldown survive actual reconnect',
}

def identity(raw):
    try:value=UUID(raw) if type(raw) is str else None
    except (ValueError,TypeError,AttributeError) as error:raise ValueError('Missing actual class actor identity') from error
    if value is None or not value.int or str(value)!=raw:raise ValueError('Noncanonical class actor identity')
    return raw

def finite(value):return type(value) in (int,float) and math.isfinite(value)

def npc_job(proof):
    expected={'setup':'synthetic_earned_state','progression_playthrough':False,'monarch_id':'judgment',
        'native_career_observed':True,'native_unique_claim':True,'restores_original_policy':True,
        'eligible_hostile_defeat_recorded':False,'saved_retainer_count':0}
    if type(proof) is not dict or set(proof)!=set(expected) or any(type(proof[k]) is not type(v) or proof[k]!=v for k,v in expected.items()):
        raise ValueError('Rare NPC class offense requires its actual native career, job and unique claim fixture')

def verify_controls(result,shots):
    settings=result.get('world_settings',{});verify_advancement_controls(settings)
    if any(settings.get(k) is not True for k in ('creation_handoff','owner_authorized','owner_packet_apply','save_rejoin_verified',
            'native_class_primary','no_family_assignment','retired_guard_rejected')) or settings.get('character_system')!=MODEL:
        raise ValueError('Class settings require actual read-only preview, owner apply and saved-world behavior')
    keys=('base_revision','conflict_revision','applied_revision','saved_revision','reconnected_revision')
    revisions=[settings.get(k) for k in keys]
    if any(type(v) is not int or v<0 for v in revisions) or not revisions[0]<revisions[1]<revisions[2]<=revisions[3]<=revisions[4]:
        raise ValueError('Class owner revisions must preserve the real conflict, apply and rejoin order')
    for name,role in CLASS_BROWSER_FRAMES.items():
        frame=shots.get(name,{})
        if frame.get('screen')!='hunter_classes' or frame.get('construct_kind')!=-2 or frame.get('selected_role')!=role \
                or frame.get('widgets_in_bounds') is not True or frame.get('creation_draft') is not (name=='class_creation') \
                or frame.get('native_class')!=('creation' if name=='class_creation' else 'sololeveling:none') \
                or any(type(frame.get(k)) is not int or frame[k]<=0 for k in ('gui_width','gui_height')):
            raise ValueError('Every actual native class preview must preserve its unawakened owner and visible bounds: '+name)
    modes=set()
    for name,(status,revision) in CLASS_OWNER_FRAMES.items():
        frame=shots.get(name,{})
        if frame.get('screen')!='class_advancements' or frame.get('construct_kind')!=-2 or frame.get('widgets_in_bounds') is not True \
                or frame.get('result_status')!=status or frame.get('base_revision')!=settings[revision] \
                or type(frame.get('base_revision')) is not int or frame.get('candidate_chance')!=1002 \
                or type(frame.get('candidate_chance')) is not int or frame.get('creation_draft') is not False \
                or frame.get('apply_enabled') is not (status!='conflict') \
                or frame.get('monarch_mode') not in {'LEGACY','PLAYER_EXCLUSIVE','UNIQUE','LIVING_WORLD','UNRESTRICTED'} \
                or any(type(frame.get(k)) is not int or frame[k]<=0 for k in ('gui_width','gui_height')):
            raise ValueError('Class owner frame must show the actual retained draft, base revision and button state: '+name)
        modes.add(frame['monarch_mode'])
    wide=shots['class_advancement_draft_wide']
    if len(modes)!=1 or wide.get('gui_scale')!=1 or type(wide.get('gui_scale')) is not int or wide['gui_width']<600 or wide['gui_height']<274:
        raise ValueError('Class owner controls must retain their mode and actual unsaved draft at desktop scale')

def verify_job_persistence(result):
    proof=result.get('native_hunter_classes',{});rejoin=proof.get('native_job_rejoin_fixture',{})
    expected={'setup':'synthetic_earned_state','progression_playthrough':False,'monarch_id':'judgment',
        'native_selection_committed':True,'native_unique_claim':True,'restores_original_native_state':True}
    if type(rejoin) is not dict or type(rejoin.get('actual_world_rejoins')) is not int or rejoin['actual_world_rejoins']<2 \
            or rejoin.get('qualification')!=expected or type(rejoin.get('qualification')) is not dict \
            or any(type(rejoin['qualification'].get(k)) is not type(v) for k,v in expected.items()):
        raise ValueError('Actual earned native job and world claim must survive both genuine saved-world reopens')
    if any(proof.get(k) is not True for k in ('all_saved_class_archives_preserved','native_job_and_claim_saved',
            'saved_system_player','no_family_assignment','original_native_state_restored')) \
            or proof.get('saved_native_job')!='judgment' or proof.get('saved_native_vessel')!='huntersgates:soul_warden' \
            or proof.get('saved_native_class') not in CLASS_SKILLS:
        raise ValueError('Native class/job/System and every exact archive must persist before final disposable cleanup')
    owner=identity(proof.get('saved_player_uuid'))
    if {p['owner_uuid'] for p in result['class_admission'].values()}!={owner}:
        raise ValueError('Saved native class job must belong to the same actual integrated client gallery owner')

def verify_npc_classes(result,shots):
    rare=result.get('npc_combat',{});squad=result.get('npc_squad',{})
    for proof,role,removed in ((rare,'sololeveling:fighter','fixture_profile_and_claim_removed'),
                                (squad,'sololeveling:support_mage','fixture_profiles_and_claim_removed')):
        if proof.get('native_class')!=role or proof.get('native_job')!='judgment' or proof.get('no_family_assignment') is not True or proof.get(removed) is not True:
            raise ValueError('Original NPC beam/squad needs its real base class, earlier job and owned-claim cleanup')
        npc_job(proof.get('native_job_fixture'))
    mage=result.get('native_class_npc',{});frame=shots.get('npc_class_mage',{})
    ids=[identity(mage.get(k)) for k in ('caster_entity_uuid','construct_uuid','replacement_presence_uuid','original_profile_id')]
    if len(set(ids))!=4 or mage.get('family')!='fire' or mage.get('ability')!='fire_1' or mage.get('native_class')!='sololeveling:combat_mage' \
            or mage.get('native_job')!='' or mage.get('native_job_fixture')!={} \
            or any(mage.get(k) is not True for k in ('normal_native_tick','no_family_assignment','actual_world_rejoined',
                'exact_growth_and_native_xp_preserved','exact_cooldowns_and_fatigue_preserved')):
        raise ValueError('Ordinary native Mage needs actual paid class gameplay and exact saved-profile/replacement persistence')
    before,after=(mage.get(k) for k in ('target_health_before','target_health_after'))
    first,last=(mage.get(k) for k in ('native_fatigue_before','native_fatigue_after'))
    if not all(finite(v) for v in (before,after)) or not 0<=after<before \
            or type(first) is not int or type(last) is not int or not 0<=first<last<=100 \
            or mage.get('native_skill_uses')!=1 or type(mage.get('native_skill_uses')) is not int:
        raise ValueError('Native Mage projectile must damage its real target and pay exactly one native action')
    if frame.get('actor')!='managed_native_class_npc' or frame.get('native_class')!=mage['native_class'] \
            or frame.get('caster_entity_uuid')!=ids[0] or frame.get('construct_uuid')!=ids[1] or frame.get('source_ability')!='fire_1' \
            or frame.get('construct_kind')!=3 or type(frame.get('construct_age')) is not int or not 4<=frame['construct_age']<=70:
        raise ValueError('Native Mage frame cannot substitute another actor, projectile or renderer observation')

def verify_tank_guard(result,shots):
    proof=result.get('native_tank_guard',{});frame=shots.get('npc_tank_bulwark',{})
    ids=[identity(proof.get(k)) for k in ('caster_entity_uuid','target_entity_uuid','effect_uuid')]
    flags=('actual_damage_event','guard_event_canceled','normal_native_tick','transient_charge_cleared','save_rejoin_verified',
        'no_family_assignment','retired_guard_denied')
    values=[proof.get(k) for k in ('incoming_damage','blocked_damage','guard_health_before','guard_health_after',
        'energy_before','energy_after_guard','retired_energy_after_cast','target_health_before','target_health_after')]
    times=[proof.get(k) for k in ('guard_game_tick','cast_game_tick','ability_ready_at','global_ready_at')]
    fatigue=[proof.get(k) for k in ('native_fatigue_before','native_fatigue_after')]
    if proof.get('family')!='barriers' or proof.get('ability')!='barriers_2' or proof.get('native_class')!='sololeveling:tanker' \
            or proof.get('native_job')!='' or proof.get('guard_source')!='slr_hunter_ai_block' or proof.get('fixture_rng_seed')!=4096 \
            or len(set(ids))!=3 or any(proof.get(k) is not True for k in flags) or not all(finite(v) for v in values) \
            or any(type(v) is not int or v<0 for v in times) or any(type(v) is not int for v in fatigue) \
            or proof.get('native_skill_uses')!=1 or type(proof.get('native_skill_uses')) is not int \
            or type(proof.get('defense_cooldown_after_guard')) is not int or not 0<proof['defense_cooldown_after_guard']<=26:
        raise ValueError('Native Tank needs real guard, retired denial, paid Bulwark and exact persistence evidence')
    incoming,blocked,hp,hp_after,empty,after_guard,after_cast,target,target_after=values
    if not 0<blocked<=incoming or not 0<hp==hp_after or (empty,after_guard,after_cast)!=(0,0,0) \
            or not 0<=target_after<target or not 0<=fatigue[0]<fatigue[1]<=100 or not times[0]<=times[1]<min(times[2:]):
        raise ValueError('Native Tank guard cannot revive retired charge; actual Bulwark pays once and damages its target')
    age,life,radius=(frame.get(k) for k in ('effect_age','effect_lifetime','effect_radius'))
    if frame.get('actor')!='managed_native_npc' or frame.get('construct_kind')!=-3 or frame.get('effect_uuid')!=ids[2] \
            or frame.get('effect_style')!=3 or type(age) is not int or type(life) is not int or not 2<=age<=8 or life!=160 \
            or not finite(radius) or not math.isclose(radius,2,abs_tol=1e-6):
        raise ValueError('Native Tank frame must show the exact live synchronized Bulwark dome in its original capture window')
