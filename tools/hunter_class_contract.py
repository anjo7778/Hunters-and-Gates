"""Reviewed native class/job admission inventory for independent evidence readers.

These declarations describe eligibility, never a runtime success or a granted job.
Retired identifiers remain in the catalogue and require explicit negative evidence.
"""

MODEL = 'native_hunter_classes_v1'
CLASS_SKILLS = {
    'sololeveling:fighter': frozenset(('reinforcement_1', 'super_strength_1', 'super_strength_2')),
    'sololeveling:tanker': frozenset(('barriers_1', 'barriers_2', 'reinforcement_2')),
    'sololeveling:combat_mage': frozenset(('fire_1', 'fire_2', 'ice_1', 'ice_2', 'wind_1', 'earth_1')),
    'sololeveling:assassin': frozenset(('poison_1', 'super_speed_1', 'super_speed_2')),
    'sololeveling:ranger': frozenset(('wind_2',)),
    'sololeveling:support_mage': frozenset(('healing_1', 'healing_2', 'purification_1')),
}
JOB_FAMILIES = {
    'shadow': frozenset(('necromancy', 'darkness')),
    'destruction': frozenset(('destruction', 'dragon')),
    'judgment': frozenset(('sans',)),
    'frost': frozenset(('ice',)),
    'evolution': frozenset(('adaptation', 'beast_transformation', 'beast_summoning')),
    'plague': frozenset(('poison', 'regeneration')),
    'iron_body': frozenset(('super_strength', 'reinforcement')),
    'creation': frozenset(('creation', 'weapon_projection', 'spirit_arsenal')),
    'void': frozenset(('dimensional_manipulation', 'portals', 'teleportation')),
}
# Exact native-route ownership takes precedence over a stable legacy family ID.
JOB_SKILLS = {'sans_dimensional_shortcut': 'shadow'}

# These new player roots belong to Judgment but are unavailable to the legacy
# full matrix/gallery. Their positive native evidence belongs to the separately
# configured adopted Alpha2 utility holder, not a fabricated legacy cast.
ADOPTED_ONLY_PLAYER_SKILLS = frozenset(('sans_awakened_eye', 'sans_sovereign_break_free'))

JOB_VESSELS = {
    'shadow':'sololeveling:ashborn','destruction':'sololeveling:antares',
    'judgment':'huntersgates:soul_warden','frost':'sololeveling:sillad',
    'evolution':'sololeveling:rakan','plague':'huntersgates:plague',
    'iron_body':'huntersgates:iron_body','creation':'huntersgates:creation','void':'huntersgates:void',
}


def inventory(catalog):
    """An independent, closed inventory; malformed or silently changed ordinary kits fail."""
    abilities = catalog.get('abilities')
    if type(abilities) is not list or any(type(a) is not dict for a in abilities):
        raise ValueError('A complete registered ability catalogue is required')
    by_id = {a['id']: a for a in abilities}
    if len(by_id) != len(abilities):
        raise ValueError('Duplicate registered ability identifiers')
    ordinary = {skill: native for native, skills in CLASS_SKILLS.items() for skill in skills}
    for skill in ordinary:
        value = by_id.get(skill)
        if value is None or value.get('tier', 'awakening') != 'awakening' or value.get('npc_mastery', 'beginner') != 'beginner':
            raise ValueError('Missing or changed reviewed ordinary native class technique: ' + skill)
    families = {f['id'] for f in catalog['families'] if f['enabled']}
    active = {}; retired = set()
    for key, ability in by_id.items():
        if ability['family'] not in families:
            continue
        if key in ordinary:
            active[key] = {'kind': 'ordinary_class', 'native_class': ordinary[key], 'native_job': ''}
            continue
        jobs = [JOB_SKILLS[key]] if key in JOB_SKILLS else [job for job, values in JOB_FAMILIES.items() if ability['family'] in values]
        if len(jobs) > 1:
            raise ValueError('Ambiguous native job ownership: ' + key)
        if jobs:
            active[key] = {'kind': 'guarded_native_job', 'native_class': '', 'native_job': jobs[0]}
        else:
            retired.add(key)
    if len(ordinary) != 19 or not set(ordinary) <= set(active):
        raise ValueError('Every reviewed ordinary class skill remains mandatory')
    return active, retired


def verify_admission(proofs, required, active):
    """Verify exact observed class/job owners; declarations alone cannot fill gameplay."""
    from uuid import UUID
    if type(proofs) is not dict or set(proofs)!=set(required):
        raise ValueError('Every eligible class/job technique needs its own actual native actor proof')
    for key,proof in proofs.items():
        expected=active[key]
        if type(proof) is not dict or set(proof)!={'kind','native_class','native_job','native_vessel','native_claim_confirmed','owner_uuid','progression_playthrough'}:
            raise ValueError('Exact native class/job qualification fields are required: '+key)
        if any(type(proof[field]) is not str for field in ('kind','native_class','native_job','native_vessel','owner_uuid')) \
                or proof['kind']!=expected['kind'] or proof['native_class'] not in CLASS_SKILLS \
                or type(proof['native_claim_confirmed']) is not bool or proof['progression_playthrough'] is not False:
            raise ValueError('A family grant cannot replace native class/job authority: '+key)
        try:owner=UUID(proof['owner_uuid'])
        except (TypeError,ValueError,AttributeError) as error:raise ValueError('Missing actual native owner: '+key) from error
        if str(owner)!=proof['owner_uuid'] or owner.int==0:raise ValueError('Invalid native owner: '+key)
        if proof['native_job'] not in ('',*JOB_FAMILIES) or proof['native_claim_confirmed'] is not bool(proof['native_job']) \
                or proof['native_vessel']!=JOB_VESSELS.get(proof['native_job'],''):
            raise ValueError('The exact native job and canonical claimed Vessel are required: '+key)
        if expected['kind']=='ordinary_class':
            if proof['native_class']!=expected['native_class']:raise ValueError('Wrong native class: '+key)
        elif proof['native_job']!=expected['native_job'] or proof['native_claim_confirmed'] is not True:
            raise ValueError('Wrong or unclaimed native job: '+key)


def verify_retirement(proofs, required):
    if type(proofs) is not dict or set(proofs)!=set(required):
        raise ValueError('Every retained retired technique needs separate actual rejection evidence')
    flags={'registered_runtime_denied','resource_unchanged','cooldown_unchanged','native_state_unchanged','no_effects'}
    for key,proof in proofs.items():
        if type(proof) is not dict or set(proof)!=flags|{'native_class','native_job'} \
                or type(proof['native_class']) is not str or type(proof['native_job']) is not str \
                or proof['native_class'] not in CLASS_SKILLS or proof['native_job']!='' \
                or any(proof[field] is not True for field in flags):
            raise ValueError('Retired techniques require real unchanged-state, no-payment, no-effect denial: '+key)
