"""Authenticate and independently verify the original frozen PR193 normal journey artifact."""
import argparse
import datetime
import hashlib
import importlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import traceback

sys.dont_write_bytecode = True
SOURCE = '7601a7ccb14a9cfb22bfa9ae116a8c6868fb6660'
BASE = '7adf219002cff76d2a66c2263a24d47625cc30bc'
TREE = 'c42c7a3448edbe1c2e4de04b6bac063128dcbfa9'
p = argparse.ArgumentParser()
p.add_argument('--job', type=Path, required=True)
p.add_argument('--source-repo', type=Path, required=True)
a = p.parse_args()
job, repo = a.job.resolve(), a.source_repo.resolve()
source = job / 'frozen-verifier-source'
assert source.is_dir(), 'Prepare exact frozen Git-object verifier/input copies first'
assert not (job / 'verification-receipt.json').exists(), 'Do not replace a completed verification'
assert subprocess.check_output(['git', 'rev-parse', BASE + '^{tree}'], cwd=repo, text=True).strip() == TREE
merge = json.loads((job.parent / 'orders-coastal-merge-object.json').read_text())
assert merge['sha'] == SOURCE and merge['tree']['sha'] == TREE
artifact = json.loads((job / 'artifact.json').read_text())
status = json.loads((job / 'job-final.json').read_text())
assert status['id'] == 144446828835 and status['run_id'] == 47160648485 and status['status'] == 'completed'
download = json.loads((job / 'download-receipt.json').read_text())
archive = job / download['original_zip']
assert archive.stat().st_size == artifact['size_in_bytes']
assert hashlib.sha256(archive.read_bytes()).hexdigest() == download['sha256']
assert artifact['digest'] == 'sha256:' + download['sha256']
members = json.loads((job / 'original-members.json').read_text())
original = Path(download['disposable_extraction'])

def verify_members():
    for item in members:
        path = original / item['path']
        assert path.is_file() and not path.is_symlink() and path.stat().st_size == item['bytes']
        assert hashlib.sha256(path.read_bytes()).hexdigest() == item['sha256']

verify_members()
log_bytes = (job / 'job.log').read_bytes()
lines = log_bytes.decode('utf-8-sig').splitlines()
checkouts = [lines[i:i+2] for i, line in enumerate(lines[:-1]) if 'git log -1 --format=%H' in line]
assert any(pair[1].split()[-1] == SOURCE for pair in checkouts)
assert (original / 'result.json').is_file(), 'Expected original artifact root result.json'

def pin_file(relative):
    path = source / relative
    current = path.read_bytes()
    pinned = subprocess.check_output(['git', 'show', BASE + ':' + relative], cwd=repo)
    assert current == pinned, 'Frozen verifier input differs: ' + relative
    return {'sha256': hashlib.sha256(current).hexdigest(),
            'git_blob': subprocess.check_output(['git', 'rev-parse', BASE + ':' + relative], cwd=repo, text=True).strip()}

inputs = {name: pin_file(name) for name in ['asset-library/modern-infrastructure.json',
          'addon/src/main/resources/data/huntersgates/powers/catalog.json',
          '.github/workflows/modern-world.yml', 'tools/verify_modern_journeys.py']}
sys.path.insert(0, str(source / 'tools'))
validator = importlib.import_module('verify_modern_journeys')

def pin_modules():
    files = {}
    for module in list(sys.modules.values()):
        filename = getattr(module, '__file__', None)
        if not filename:
            continue
        path = Path(filename).resolve()
        if path.is_relative_to(source / 'tools'):
            relative = str(path.relative_to(source))
            files[relative] = pin_file(relative)
    return dict(sorted(files.items()))

modules_before = pin_modules()
result = json.loads(validator._read_file(original / 'result.json', 64, 2_000_000),
                    object_pairs_hook=validator._unique_object, parse_constant=validator._invalid_constant)
assert result.get('source_commit') == SOURCE
print('Authenticated original artifact, full job log and frozen verifier inputs.', flush=True)
validation_error = None
facts = None
try:
    facts = validator.verify(original, SOURCE, 24, 1024)
except Exception as error:
    validation_error = {'type': type(error).__name__, 'message': str(error), 'traceback': traceback.format_exc()}
modules_after = pin_modules()
assert all(modules_after[path] == value for path, value in modules_before.items())
verify_members()

# Keep useful original bytes and observations even if the original strict gate fails.
selected = job / 'original-selected'
selected.mkdir(exist_ok=False)
shutil.copyfile(original / 'result.json', selected / 'result.json')
readiness = []
captures = result.get('screenshots', {})
facilities = result.get('facilities', {})
for kind in validator.foundation.KINDS:
    name = kind.lower()
    capture = captures.get(name)
    row = {'kind': kind, 'capture_name': name, 'present': isinstance(capture, dict)}
    if isinstance(capture, dict):
        row.update({'capture': capture, 'scan': facilities.get(capture.get('facility'))})
        if validation_error is None:
            row['readiness_validation'] = {'status': 'passed', 'basis': 'Included in the successful unchanged full verifier.'}
        else:
            try:
                decoded = validator.foundation._capture(original, capture, name)
                validator.require(decoded['width'] >= 960 and decoded['height'] >= 540,
                                  'Modern capture is below the fixture resolution.')
                validator.require(decoded.get('view') == 'unmodified generated facility'
                                  and decoded.get('facility') in facilities,
                                  'Facility image is not bound to its actual scan.')
                validator.require(facilities[decoded['facility']]['kind'] == kind,
                                  'Facility image label does not match its actual scanned kind.')
                validator.foundation.facility_readiness(decoded, facilities[decoded['facility']])
                row['readiness_validation'] = {'status': 'passed', 'basis': 'Original per-frame readiness and PNG predicates only; full journey verifier remains failed.'}
            except Exception as error:
                row['readiness_validation'] = {'status': 'failed', 'type': type(error).__name__, 'message': str(error)}
        image = original / (name + '.png')
        if image.is_file():
            shutil.copyfile(image, selected / image.name)
            row['retained_original_png'] = 'original-selected/' + image.name
            row['retained_original_png_sha256'] = hashlib.sha256(image.read_bytes()).hexdigest()
    readiness.append(row)
(job / 'facility-readiness-observations.json').write_text(json.dumps({
    'source_commit': SOURCE, 'full_original_validator_passed': validation_error is None,
    'human_visual_acceptance': 'not_claimed', 'facilities': readiness}, indent=2) + '\n')

journeys = result.get('journeys', {})
observed = []
for name in ['bus', 'border_taxi', 'international_train', 'return_train', 'metro_transfer', 'passenger_flight', 'private_charter']:
    value = journeys.get(name + '_journey')
    if not isinstance(value, dict):
        observed.append({'name': name, 'receipt_present': False})
        continue
    row = {'name': name, 'receipt_present': True}
    for key in ['ticket', 'mode', 'origin', 'destination', 'fare', 'paid', 'gold_before', 'gold_after',
                'native_vehicle', 'native_entity', 'road_distance', 'observed_distance', 'native_ticks',
                'maximum_observed_step', 'countries_observed', 'start_tick', 'arrival_tick',
                'route_preload_requests', 'route_corridor_preload_requests']:
        if key in value:
            row[key] = value[key]
    row['road_sample_count'] = len(value.get('samples', []))
    row['legs'] = []
    for leg in value.get('legs', []):
        item = {key: leg.get(key) for key in ['mode', 'origin', 'destination', 'native_vehicle', 'native_model',
                'start_tick', 'arrival_tick', 'travelled_metres', 'maximum_observed_step', 'maximum_altitude',
                'countries', 'door', 'alighting', 'native_wait'] if key in leg}
        item['sample_count'] = len(leg.get('samples', []))
        row['legs'].append(item)
    observed.append(row)
(job / 'journey-observations.json').write_text(json.dumps({
    'source_commit': SOURCE, 'full_original_validator_passed': validation_error is None,
    'original_status': result.get('status'), 'original_current_step': result.get('current_step'),
    'original_error': result.get('error'), 'journeys': observed, 'reload': result.get('reload'),
    'native_passenger_reload': journeys.get('native_passenger_reload'),
    'road_vehicle_reload': journeys.get('road_vehicle_reload'),
    'private_aircraft_reload': journeys.get('private_aircraft_reload')}, indent=2) + '\n')

receipt = {'schema_version': 1, 'recorded_utc': datetime.datetime.now(datetime.timezone.utc).isoformat(),
           'repository': 'anjo7778/Hunters-and-Gates', 'pr': 193, 'run_id': 47160648485,
           'job_id': status['id'], 'job_name': status['name'], 'job_conclusion': status['conclusion'],
           'artifact_id': artifact['id'], 'artifact_sha256': download['sha256'], 'artifact_bytes': download['bytes'],
           'actual_ci_merge': SOURCE, 'remote_head': BASE, 'source_tree': TREE,
           'checkout_proof_from_original_job_log': checkouts, 'job_log_sha256': hashlib.sha256(log_bytes).hexdigest(),
           'validator': 'verify_modern_journeys.verify(original, SOURCE, 24, 1024)',
           'validator_source_files': modules_after, 'additional_frozen_inputs': inputs,
           'verifier_script_sha256': hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
           'validation_method': 'Unchanged original verifier including foundation, all paid journeys, native waits/motion/fares, aircraft and reload; no collection hooks or assertion changes.',
           'original_member_count': len(members), 'original_member_bytes_unchanged': True,
           'original_status': result.get('status'), 'original_current_step': result.get('current_step'),
           'original_error': result.get('error'), 'independent_validation_exit_code': int(validation_error is not None),
           'validation_error': validation_error, 'facts': facts,
           'facility_readiness_records_observed': sum(row['present'] for row in readiness),
           'all_eight_readiness_records_validated': all(row.get('readiness_validation', {}).get('status') == 'passed' for row in readiness),
           'human_visual_acceptance': 'not_claimed', 'full_phase7_matrix_acceptance': False}
(job / 'verification-receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
print(json.dumps({'status': 'passed' if validation_error is None else 'failed', 'facts': facts,
                  'original_status': result.get('status'), 'original_current_step': result.get('current_step'),
                  'original_error': result.get('error'), 'validation_error': validation_error,
                  'receipt': str(job / 'verification-receipt.json')}, indent=2), flush=True)
raise SystemExit(int(validation_error is not None))
