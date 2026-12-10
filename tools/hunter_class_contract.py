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
        jobs = [job for job, values in JOB_FAMILIES.items() if ability['family'] in values]
        if len(jobs) > 1:
            raise ValueError('Ambiguous native job ownership: ' + key)
        if jobs:
            active[key] = {'kind': 'guarded_native_job', 'native_class': '', 'native_job': jobs[0]}
        else:
            retired.add(key)
    if len(ordinary) != 19 or not set(ordinary) <= set(active):
        raise ValueError('Every reviewed ordinary class skill remains mandatory')
    return active, retired
