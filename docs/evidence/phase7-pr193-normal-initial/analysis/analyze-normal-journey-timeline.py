"""Read original hosted logs and receipts; never convert partial evidence to acceptance."""
import datetime as dt
import hashlib
import json
from pathlib import Path
import re

JOB = Path('/workspace/scratch/a74b51486894/phase7-ci-193/normal-journeys')
result = json.loads((JOB / 'original-result.json').read_text())
log_bytes = (JOB / 'job.log').read_bytes()
lines = log_bytes.decode('utf-8-sig').splitlines()

def instant(value):
    return dt.datetime.fromisoformat(value.replace('Z', '+00:00'))

def stamp(value):
    return value.isoformat().replace('+00:00', 'Z')

stages = []
for number, line in enumerate(lines, 1):
    if 'Modern verification: ' in line:
        timestamp, name = line.split()[0], line.split('Modern verification: ', 1)[1]
        try:
            instant(timestamp)
        except ValueError:
            continue
        stages.append({'logged_at': timestamp, 'name': name, 'line_number': number})
watchdog_text = (JOB / 'original-diagnostic-watchdog-modern-smoke.txt').read_text()
watchdog_fields = dict(line.split('=', 1) for line in watchdog_text.splitlines() if '=' in line)
failure_time = instant(watchdog_fields['recorded_at'])
fixture_start_estimate = failure_time - dt.timedelta(milliseconds=result['watchdog']['total_elapsed_ms'])
first_failure = next({'line_number': i, 'text': line} for i, line in enumerate(lines, 1)
                     if 'HUNTERS_GATES_CITY_WATCHDOG_FAILED:' in line or 'HUNTERS_GATES_MODERN_SMOKE_FAILED at' in line)
checks = set(result['checks'])

def find(name):
    return next((i for i, stage in enumerate(stages) if stage['name'] == name), None)

def component(label, start_name, end_name=None, next_boundary=None):
    start = find(start_name)
    if start is None:
        return {'component': label, 'started': False, 'completed': False}
    terminal = find(end_name) if end_name else None
    end = find(next_boundary) if next_boundary else None
    completed = end_name in checks if end_name else end is not None
    if end is None and terminal is not None and terminal + 1 < len(stages):
        end = terminal + 1
    finish = instant(stages[end]['logged_at']) if end is not None else failure_time
    return {'component': label, 'started': True, 'completed': completed,
            'start': stages[start], 'end': stages[end] if end is not None else {'logged_at': stamp(failure_time), 'name': 'original total watchdog'},
            'wall_seconds': (finish - instant(stages[start]['logged_at'])).total_seconds(),
            'scope': 'Original log marker interval, including preparation/waits/rendering; not a direct vehicle movement duration.'}

components = [
    component('world_creation_facilities_services', stages[0]['name'], next_boundary='begin observed journey cost window'),
    component('bus', 'select bus from the actual frozen road graph', 'restore the normal camera after bus'),
    component('border_taxi', 'select border_taxi from the actual frozen road graph', 'restore the normal camera after border_taxi'),
    component('six_original_road_vehicles', 'select an actual generated dealership and public parking', next_boundary='require complete generated native rail connections'),
    component('native_network_registration', 'require complete generated native rail connections', next_boundary='select normally generated international_train stops'),
]
for name in ['international_train', 'return_train', 'metro_transfer', 'passenger_flight', 'private_charter']:
    components.append(component(name, 'select normally generated ' + name + ' stops', 'restore normal camera after ' + name))
components += [
    component('three_personal_aircraft_and_two_piloted_flights', 'select an actual generated HANGAR', 'checkpoint the three personally purchased native aircraft'),
    component('common_world_save_reopen', 'checkpoint the original wallet deed and native fleet', 'final native shutdown completed'),
]
for i, stage in enumerate(stages):
    end = instant(stages[i + 1]['logged_at']) if i + 1 < len(stages) else failure_time
    stage['wall_seconds_until_next_marker_or_failure'] = (end - instant(stage['logged_at'])).total_seconds()
availability = next(stage for stage in stages if stage['name'] == 'wait for a real empty charter aircraft with open doors')
availability_seconds = (failure_time - instant(availability['logged_at'])).total_seconds()

journeys = []
for name in ['bus', 'border_taxi', 'international_train', 'return_train', 'metro_transfer', 'passenger_flight', 'private_charter']:
    value = result['journeys'].get(name + '_journey')
    if value is None:
        journeys.append({'name': name, 'completed_receipt_present': False})
        continue
    item = {'name': name, 'completed_receipt_present': True}
    item.update({key: value[key] for key in ['origin', 'destination', 'fare', 'paid', 'gold_before', 'gold_after',
                 'native_ticks', 'observed_distance', 'start_tick', 'arrival_tick', 'route_preload_requests',
                 'route_corridor_preload_requests'] if key in value})
    item['legs'] = [{key: leg.get(key) for key in ['mode', 'native_vehicle', 'native_model', 'start_tick',
                     'arrival_tick', 'travelled_metres', 'maximum_altitude', 'countries']} for leg in value.get('legs', [])]
    journeys.append(item)

native_wait = result.get('native_waits', {}).get('private_charter', {})
wait_scalars = {key: value for key, value in native_wait.items() if isinstance(value, (str, int, float, bool))}
progress = native_wait.get('progress', [])
summary = {
    'schema_version': 1, 'run_id': 47160648485, 'job_id': 144446828835,
    'actual_ci_merge': result['source_commit'], 'source_tree': 'c42c7a3448edbe1c2e4de04b6bac063128dcbfa9',
    'status': 'failed', 'original_current_step': result['current_step'], 'original_error': result['error'],
    'first_harness_failure': first_failure, 'original_watchdog': result['watchdog'],
    'watchdog_recorded_at': watchdog_fields['recorded_at'],
    'fixture_start_estimated_from_watchdog_total': stamp(fixture_start_estimate),
    'first_logged_modern_stage': stages[0],
    'charter_availability': {'start_log_marker': availability, 'wall_seconds_until_total_failure': availability_seconds,
        'start_seconds_after_estimated_fixture_start': (instant(availability['logged_at']) - fixture_start_estimate).total_seconds(),
        'native_wait_scalars': wait_scalars, 'retained_progress_records': len(progress),
        'first_progress': progress[0] if progress else None, 'last_progress': progress[-1] if progress else None},
    'timing_correction': 'The 547 ms watchdog step_elapsed_ms is the age since accepted native progress, not elapsed time since original charter step entry. The original log shows 22 minutes 58.786 seconds of charter availability waiting.',
    'components': components, 'longest_logged_stages': sorted(stages, key=lambda s: s['wall_seconds_until_next_marker_or_failure'], reverse=True)[:15],
    'completed_journey_observations': journeys,
    'unreached': ['paid private charter completion', 'three personal aircraft acquisitions/collections/storages',
                  'two controlled private flights', 'common saved-world reopen and its assertions'],
    'original_checkpoints': len(result['checks']), 'original_captures': len(result['screenshots']),
    'original_reload': result['reload'], 'full_normal_acceptance': False,
    'time_scope': 'Wall intervals derive from original CI log timestamps and watchdog record, which can include stdout buffering; native ticks and waits remain separately reported. No post-failure world query or timing change.',
    'job_log_sha256': hashlib.sha256(log_bytes).hexdigest(),
    'original_result_sha256': hashlib.sha256((JOB / 'original-result.json').read_bytes()).hexdigest(),
    'parser_sha256': hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
}
(JOB / 'failure-timeline.json').write_text(json.dumps(summary, indent=2) + '\n')
(JOB / 'stage-timeline.json').write_text(json.dumps(stages, indent=2) + '\n')
print(json.dumps({'components': components, 'charter_availability_seconds': availability_seconds,
                  'longest_stages': summary['longest_logged_stages'][:7]}, indent=2))
