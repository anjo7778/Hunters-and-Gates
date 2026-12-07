"""Bounded, source-matched rendered evidence for explicitly prepared Frost/Iron specializations."""
import math
from uuid import UUID


MONARCH_DEVELOPMENT_FRAMES = {
    'monarch_frost_domain': 'probe_monarch_frost_domain_constructs',
    'monarch_frost_manifestation': 'probe_monarch_frost_manifestation_constructs',
    'monarch_iron_rebuke': 'probe_monarch_iron_rebuke_counter',
}


def _uuid(value):
    try:
        return type(value) is str and str(UUID(value)) == value and UUID(value).int != 0
    except (ValueError, AttributeError):
        return False


def _positive(value):
    return type(value) in (int, float) and math.isfinite(value) and value > 0


def _verify_native_follow_up(value):
    fields = {'mode', 'key_down_observed', 'released_before_melee', 'guard_actor_position',
              'guard_aggressor_position', 'melee_actor_position', 'melee_aggressor_position',
              'forward_travel', 'native_interaction_range', 'native_reachable'}
    if (type(value) is not dict or set(value) != fields
            or value.get('mode') != 'controlled_native_key_mapping'
            or value.get('key_down_observed') is not True
            or value.get('released_before_melee') is not True
            or value.get('native_reachable') is not True
            or not _positive(value.get('forward_travel')) or not .01 < value['forward_travel'] <= 64
            or not _positive(value.get('native_interaction_range')) or value['native_interaction_range'] > 64):
        raise ValueError('Iron follow-up requires bounded native movement input, release and actual interaction reach.')
    for field in ('guard_actor_position', 'guard_aggressor_position', 'melee_actor_position', 'melee_aggressor_position'):
        position = value[field]
        if (type(position) is not list or len(position) != 3
                or any(type(number) not in (int, float) or not math.isfinite(number)
                       or abs(number) > 30_000_000 for number in position)):
            raise ValueError('Iron follow-up positions must be three finite native world coordinates.')
    for stage in ('guard', 'melee'):
        actor, aggressor = value[stage + '_actor_position'], value[stage + '_aggressor_position']
        if sum((left - right) ** 2 for left, right in zip(actor, aggressor)) > 25:
            raise ValueError('Iron follow-up must retain the original five-block counter geometry.')
    # Native reach measures eye-to-bounding-box distance, not these body origins.
    # Preserve its actual boolean/range observation without substituting a center-distance rule.


def verify_monarch_development_frames(catalog, result, *, focused=False):
    """The gallery supplies certificates; its real payment, bodies, damage and frames remain required."""
    ids = {ability['id'] for ability in catalog['abilities']}
    required = {key: name for key, name in MONARCH_DEVELOPMENT_FRAMES.items() if key in ids}
    casters = set()
    for key, name in required.items():
        frame = result.get('screenshots', {}).get(name, {})
        phase = frame.get('family_phase', {})
        checks = result.get('family_probe_checks', {}).get(key)
        if (type(frame) is not dict or frame.get('source_ability') != key
                or frame.get('close_caster_view') is not True
                or type(frame.get('world_frame')) is not int or frame['world_frame'] < 1
                or type(phase) is not dict or not 1 <= len(phase) <= 16
                or type(checks) is not list or not 1 <= len(checks) <= 32
                or any(type(check) is not str or not check.strip() or len(check) > 256 for check in checks)):
            raise ValueError('Learned Monarch effects require their own bounded actual world-frame probe: ' + key)
        if (phase.get('actor_scope') != 'player'
                or phase.get('certificate_setup') != 'synthetic_earned_certificates'
                or not _uuid(phase.get('caster_uuid'))
                or phase.get('render_marker_in_frame') is not True
                or type(phase.get('gui_hidden')) is not bool
                or focused and phase['gui_hidden'] is not True):
            raise ValueError('Learned Monarch rendering must preserve the explicit fixture and current-frame boundary: ' + key)
        casters.add(phase['caster_uuid'])
        if key.startswith('monarch_frost_'):
            pillar = key == 'monarch_frost_domain'
            count, health = (3, 16) if pillar else (1, 32)
            marker = 'ice:frost_bastion' if pillar else 'ice:frost_guardian'
            fields = {'actor_scope', 'caster_uuid', 'monarch_id', 'certificate_setup', 'body_kind',
                      'render_marker', 'render_marker_in_frame', 'server_paid_bodies', 'server_body_uuids',
                      'synced_body_uuids', 'synced_body_count', 'body_health', 'body_max_health', 'gui_hidden'}
            server_ids, client_ids = phase.get('server_body_uuids'), phase.get('synced_body_uuids')
            actual, maxima = phase.get('body_health'), phase.get('body_max_health')
            if (set(phase) != fields or phase.get('monarch_id') != 'frost'
                    or phase.get('body_kind') != ('cold_bastion' if pillar else 'winter_guardian')
                    or phase.get('server_paid_bodies') is not True
                    or type(phase.get('synced_body_count')) is not int or phase['synced_body_count'] != count
                    or type(server_ids) is not list or type(client_ids) is not list
                    or len(server_ids) != count or server_ids != client_ids
                    or any(not _uuid(value) or value == phase['caster_uuid'] for value in server_ids)
                    or len(set(server_ids)) != count
                    or type(actual) is not list or type(maxima) is not list or len(actual) != count or len(maxima) != count
                    or any(not _positive(value) or value > health for value in actual)
                    or any(not _positive(value) or value != health for value in maxima)):
                raise ValueError('Frost renderer evidence must match the exact finite paid native bodies and synchronized health: ' + key)
        else:
            marker = 'super_strength:effect_5'
            fields = {'actor_scope', 'caster_uuid', 'monarch_id', 'certificate_setup', 'demonstrated_specialization',
                      'render_marker', 'render_marker_in_frame', 'aggressor_uuid', 'native_prevented_damage',
                      'native_melee_damage', 'velocity_change_squared', 'ticks_after_guard', 'server_counter_uuid',
                      'synced_counter_uuid', 'gui_hidden', 'native_follow_up'}
            ticks = phase.get('ticks_after_guard')
            if (set(phase) != fields or phase.get('monarch_id') != 'iron_body'
                    or phase.get('demonstrated_specialization') != 'monarch_iron_tempered_counter'
                    or any(not _uuid(phase.get(field)) for field in ('aggressor_uuid', 'server_counter_uuid', 'synced_counter_uuid'))
                    or phase['server_counter_uuid'] != phase['synced_counter_uuid']
                    or len({phase['caster_uuid'], phase['aggressor_uuid'], phase['server_counter_uuid']}) != 3
                    or any(not _positive(phase.get(field)) for field in ('native_prevented_damage', 'native_melee_damage', 'velocity_change_squared'))
                    or phase['native_prevented_damage'] > 36 or phase['velocity_change_squared'] <= 1.0e-8
                    or type(ticks) is not int or not 0 <= ticks < 60):
                raise ValueError('Iron rendering requires real finite guard prevention, native melee and the same synchronized counter burst: ' + key)
            _verify_native_follow_up(phase['native_follow_up'])
        if phase.get('render_marker') != marker or marker not in result.get('family_render_audit', {}).get(key, []):
            raise ValueError('The actual learned Monarch renderer marker must match its exact paid source: ' + key)
    if len(casters) > 1:
        raise ValueError('The rendered player development scenes must retain the same actual player owner.')
    return set(required.values())
