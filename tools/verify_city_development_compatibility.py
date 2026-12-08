"""Verify nonphysical native city compatibility and separate detached capability tests.

This reader does not accept full HG construction, services, traffic or a generated
HG shop claim. The original physical construction readers remain separate gates.
"""
import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import xml.etree.ElementTree as ET


SCOPE = 'native_nonphysical_city_compatibility'
COMPONENT_SCOPE = 'detached_native_development_components'
NATIVE_VERSION = '7.3.1+hg.civilization.2'
POLICY = 'huntersgates:country-aligned-cityworld/v2/native-7.3.1+hg.civilization.2/cities'
OWNERS = ('huntersgates_physical_cities', 'huntersgates_city_provider', 'huntersgates_countries')
PHYSICAL_OWNERS = ('huntersgates_modern_world', 'huntersgates_infrastructure',
                   'huntersgates_road_construction', 'huntersgates_rail_infrastructure')
COMPONENT_CASES = frozenset({
    'freshabsentdevelopmentownerkeepsfulloriginalshopandexactreservations',
    'dependencychangespreservesaveddevelopmentandstructuralpolicies',
})
CAPABILITIES = {
    'society_loaded': False,
    'external_cities': True,
    'external_construction': False,
    'full_infrastructure': False,
    'modern_world_enabled': False,
    'infrastructure_plan_present': False,
    'infrastructure_checkpoint_present': False,
    'provider_policy': POLICY,
}
IDENTITIES = ('geometry', 'survey', 'configuration', 'physical_sha256')
COMMON_CHECKS = {
    'hg_saved_sites_bound_before_native_planning',
    'actual_saved_native_checkpoint_and_provider',
    'actual_generated_city_blocks_persist',
    'actual_native_road_surfaces_match_saved_grade',
    'unbound_and_conflicting_native_policy_denied',
    'frozen_native_policy_and_negative_coordinates',
} | {f'actual_native_chunk_{i}' for i in range(9)}
FRESH_CHECK = 'actual_detached_native_terrain_survey'
REOPEN_CHECK = 'real_reopen_restores_without_terrain_resurvey'


def sha256(raw):
    return hashlib.sha256(raw).hexdigest()


def bounded(path):
    if not path.is_file() or not 0 < path.stat().st_size <= 1_048_576:
        raise ValueError(f'Missing or oversized native evidence: {path}')
    raw = path.read_bytes()
    if not 0 < len(raw) <= 1_048_576:
        raise ValueError('Native evidence changed size while reading')
    return raw


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f'Duplicate evidence key: {key}')
        result[key] = value
    return result


def read_result(path):
    raw = bounded(path)
    data = json.loads(raw, object_pairs_hook=unique_object)
    if not isinstance(data, dict):
        raise ValueError('Native result must be an object')
    return data, raw


def digest(value):
    return isinstance(value, str) and re.fullmatch('[0-9a-f]{64}', value) is not None


def verify_components(path):
    """Read final native XML, never Gradle success or compiled holder existence."""
    raw = bounded(path)
    if b'<!DOCTYPE' in raw.upper() or b'<!ENTITY' in raw.upper():
        raise ValueError('Native GameTest XML cannot contain external/entity declarations')
    root = ET.fromstring(raw)
    suite, suites = root, (root,)
    # The pinned native JUnitLikeTestReporter emits one testsuite wrapper
    # around its actual suite. Accept only that exact extra level, preserving
    # the complete document and original raw-byte hash for all checks.
    if root.tag == 'testsuite' and len(root) == 1 and root[0].tag == 'testsuite':
        suite = root[0]
        suites = (root, suite)
    if root.tag != 'testsuite' or any(node.tag != 'testcase' for node in suite):
        raise ValueError('Expected the final native GameTest suite')
    cases = list(suite)
    if len(cases) != 2 or {node.get('name') for node in cases} != COMPONENT_CASES:
        raise ValueError('Both exact unchanged capability GameTests must execute once, with no other cases')
    for reported_suite in suites:
        for key, expected in [('tests', 2), ('failures', 0), ('errors', 0), ('skipped', 0)]:
            if key in reported_suite.attrib and reported_suite.get(key) != str(expected):
                raise ValueError('Native GameTest suite reports missing, failed or skipped work')
    for node in cases:
        if node.get('classname') != 'huntersgates:empty' or list(node):
            raise ValueError('A capability GameTest failed, errored, skipped or used another fixture')
        try:
            elapsed = float(node.attrib['time'])
        except (KeyError, ValueError) as error:
            raise ValueError('Native GameTest has no elapsed execution observation') from error
        if not math.isfinite(elapsed) or elapsed < 0:
            raise ValueError('Invalid native GameTest execution duration')
    return {'scope': COMPONENT_SCOPE, 'xml_sha256': sha256(raw), 'cases': sorted(COMPONENT_CASES)}


def validate_result(data, source, native_sha, component_sha, reopen):
    required = {
        'schema', 'status', 'mode', 'source', 'scope', 'native_stop_completed', 'native_version',
        'native_jar_sha256', 'component_xml_sha256', 'elapsed_ms', 'capabilities', 'checks',
        'world_root', 'world_seed', 'initialized_at_load', 'jvm_pid', 'jvm_started_ms', 'level_dat_sha256',
    } | set(IDENTITIES) | {name + '_sha256' for name in OWNERS}
    if reopen:
        required.add('previous_result_sha256')
    if set(data) != required:
        raise ValueError('Native compatibility result has missing or unsupported fields')
    if (type(data.get('schema')) is not int or data['schema'] != 1 or data.get('status') != 'passed'
            or data.get('mode') != ('reopen' if reopen else 'fresh') or data.get('source') != source
            or data.get('scope') != SCOPE or data.get('native_stop_completed') is not True):
        raise ValueError('Missing, failed, stale, wrongly scoped or unfinished native compatibility evidence')
    if (data.get('native_version') != NATIVE_VERSION or data.get('native_jar_sha256') != native_sha
            or data.get('component_xml_sha256') != component_sha):
        raise ValueError('Wrong source-built native binary or separately executed component XML')
    capabilities = data.get('capabilities')
    if not isinstance(capabilities, dict) or capabilities.keys() != CAPABILITIES.keys():
        raise ValueError('Missing explicit native absence/nonphysical capability observations')
    if any(type(capabilities[key]) is not type(value) or capabilities[key] != value
           for key, value in CAPABILITIES.items()):
        raise ValueError('Physical construction or Society is active; this is not nonphysical compatibility')
    if type(data.get('elapsed_ms')) is not int or not 0 < data['elapsed_ms'] <= 600_000:
        raise ValueError('Native compatibility exceeded the unchanged ten-minute observer bound')
    if type(data.get('world_seed')) is not int or data['world_seed'] != 9 or data.get('initialized_at_load') is not reopen:
        raise ValueError('Wrong actual native seed or fresh/reopen lifecycle')
    world_root = data.get('world_root')
    if not isinstance(world_root, str) or not world_root.startswith('/') or '..' in Path(world_root).parts:
        raise ValueError('Missing actual original native world path')
    if any(type(data.get(key)) is not int or data[key] <= 0 for key in ('jvm_pid', 'jvm_started_ms')):
        raise ValueError('Missing native JVM identity')
    hashes = list(IDENTITIES) + ['level_dat_sha256'] + [name + '_sha256' for name in OWNERS]
    if reopen:
        hashes.append('previous_result_sha256')
    if any(not digest(data.get(key)) for key in hashes):
        raise ValueError('Missing saved/native compatibility identity')

    checks = data.get('checks')
    expected = COMMON_CHECKS | {REOPEN_CHECK if reopen else FRESH_CHECK}
    if (not isinstance(checks, list) or len(checks) != len(expected)
            or any(not isinstance(check, dict) or not isinstance(check.get('name'), str) for check in checks)
            or {check['name'] for check in checks} != expected):
        raise ValueError('Missing or duplicated actual native placement checks')
    values = {check['name']: check for check in checks}
    sites = values['hg_saved_sites_bound_before_native_planning']
    if (type(sites.get('logical_sites')) is not int or type(sites.get('admitted_sites')) is not int
            or not 1 <= sites['admitted_sites'] <= sites['logical_sites'] <= 288
            or any(type(sites.get(key)) is not int or sites[key] != 0 for key in ('loaded_chunks', 'native_platmaps'))
            or sites.get('geometry') != data['geometry'] or sites.get('survey') != data['survey']):
        raise ValueError('Original saved cities were not bound before actual chunk/native lot planning')
    for name in ('unbound_and_conflicting_native_policy_denied', 'frozen_native_policy_and_negative_coordinates'):
        calls = values[name].get('random_height_calls')
        if type(calls) is not int or calls != 0:
            raise ValueError('Native policy denial or frozen lookup invoked random terrain planning')
    saved = values['actual_saved_native_checkpoint_and_provider']
    if (type(saved.get('schema')) is not int or saved['schema'] != 4
            or saved.get('configuration') != data['configuration'] or saved.get('provider') != POLICY):
        raise ValueError('Wrong native saved schema or nonphysical provider binding')
    chunks = []
    grade = None
    for i in range(9):
        chunk = values[f'actual_native_chunk_{i}']
        position = chunk.get('chunk')
        if not isinstance(position, list) or len(position) != 2 or any(type(n) is not int for n in position):
            raise ValueError('Invalid actual FULL chunk geometry')
        if (type(chunk.get('ground_y')) is not int or not 71 <= chunk['ground_y'] <= 119
                or (chunk['ground_y'] - 71) % 6 or type(chunk.get('metadata_y')) is not int
                or chunk['metadata_y'] != chunk['ground_y'] or type(chunk.get('logical_native_y')) is not int
                or not isinstance(chunk.get('native_type'), str) or not chunk['native_type']):
            raise ValueError('Missing actual native shifted-ground/lot observation')
        if grade is None:
            grade = chunk['ground_y']
        if chunk['ground_y'] != grade or chunk.get('metadata_api_ready') is not True:
            raise ValueError('Frozen grade changed or native metadata API was not observed')
        if (type(chunk.get('native_road')) is not bool
                or any(type(chunk.get(key)) is not int or not 0 <= chunk[key] <= 256
                       for key in ('ground_support_blocks', 'first_floor_support_blocks'))
                or chunk['ground_support_blocks'] + chunk['first_floor_support_blocks'] <= 0):
            raise ValueError('Actual native support planes were not measured')
        if chunk['native_road'] and chunk['ground_support_blocks'] <= 0:
            raise ValueError('An actual native road lacks support at its saved grade')
        chunks.append(tuple(position))
    if chunks != [(chunks[0][0] + i % 3, chunks[0][1] + i // 3) for i in range(9)]:
        raise ValueError('The unchanged nine adjacent FULL chunks were not actually observed in order')
    roads = sum(values[f'actual_native_chunk_{i}']['native_road'] for i in range(9))
    reported_roads = values['actual_native_road_surfaces_match_saved_grade'].get('road_chunks')
    if not roads or type(reported_roads) is not int or reported_roads != roads:
        raise ValueError('No actual native road-grade/clearance observation')
    if values['actual_generated_city_blocks_persist'].get('sha256') != data['physical_sha256']:
        raise ValueError('Missing actual generated native block fingerprint')
    if reopen:
        if values[REOPEN_CHECK] != {'name': REOPEN_CHECK}:
            raise ValueError('Unexpected replacement for the native no-resurvey observation')
    else:
        survey = values[FRESH_CHECK]
        count = survey.get('coordinates')
        if (type(count) is not int or not 1 <= count <= 7200
                or type(survey.get('native_height_calls')) is not int or survey['native_height_calls'] != count * 2):
            raise ValueError('Missing bounded actual native terrain height measurements')
    return values


def verify(result, world, source, native_sha, component_xml, reopen=False, original=None):
    if not re.fullmatch('[0-9a-f]{40}', source) or not digest(native_sha):
        raise ValueError('Exact source commit and verified construction binary SHA-256 are required')
    if reopen != (original is not None):
        raise ValueError('Only a real reopen requires its original fresh result')
    components = verify_components(component_xml)
    data, raw = read_result(result)
    values = validate_result(data, source, native_sha, components['xml_sha256'], reopen)
    for path, expected in [(world / 'level.dat', data['level_dat_sha256'])] + [
            (world / 'data' / f'{owner}.dat', data[owner + '_sha256']) for owner in OWNERS]:
        if not path.is_file() or sha256(path.read_bytes()) != expected:
            raise ValueError('Actual saved owner/main-world bytes differ from final native shutdown')
    for owner in PHYSICAL_OWNERS:
        if any((world / 'data' / (owner + suffix)).exists() for suffix in ('.dat', '.dat_old')):
            raise ValueError('Nonphysical compatibility has a full physical saved owner')
    if reopen:
        prior, prior_raw = read_result(original)
        prior_values = validate_result(prior, source, native_sha, components['xml_sha256'], False)
        if data['previous_result_sha256'] != sha256(prior_raw):
            raise ValueError('Reopen is not bound to the exact successful original result bytes')
        if any(prior[key] != data[key] for key in (*IDENTITIES, 'world_root', 'world_seed', 'capabilities')):
            raise ValueError('Actual original city world, saved policy or generated blocks changed on reopen')
        if (prior['jvm_pid'], prior['jvm_started_ms']) == (data['jvm_pid'], data['jvm_started_ms']):
            raise ValueError('Reopen did not observe an actual replacement JVM')
        if any(prior_values[key] != values[key] for key in COMMON_CHECKS):
            raise ValueError('Original saved native geometry or actual FULL chunk observations changed')
    return {
        'schema': 1, 'status': 'passed', 'scope': SCOPE, 'source': source,
        'mode': data['mode'], 'native_result_sha256': sha256(raw), 'native_jar_sha256': native_sha,
        'native_checks': len(values), 'native_full_chunks': 9, 'detached_components': components,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest='command', required=True)
    components = commands.add_parser('components', help='Require both unchanged native component cases')
    components.add_argument('component_xml', type=Path)
    components.add_argument('--source', required=True)
    components.add_argument('--receipt', type=Path)
    native = commands.add_parser('native', help='Verify the actual nonphysical generated/reopened world')
    native.add_argument('result', type=Path)
    native.add_argument('--world', type=Path, required=True)
    native.add_argument('--source', required=True)
    native.add_argument('--native-sha', required=True)
    native.add_argument('--components-xml', type=Path, required=True)
    native.add_argument('--reopen', action='store_true')
    native.add_argument('--original', type=Path)
    native.add_argument('--receipt', type=Path)
    args = parser.parse_args()
    if args.command == 'components':
        if not re.fullmatch('[0-9a-f]{40}', args.source):
            raise ValueError('Exact source commit is required')
        receipt = dict(schema=1, status='passed', source=args.source, **verify_components(args.component_xml))
    else:
        receipt = verify(args.result, args.world, args.source, args.native_sha,
                         args.components_xml, args.reopen, args.original)
    if args.receipt:
        # Never replace earlier evidence on a rerun. A new run needs a new output.
        with args.receipt.open('x', encoding='utf-8') as output:
            output.write(json.dumps(receipt, indent=2) + '\n')
    print(json.dumps(receipt, indent=2))


if __name__ == '__main__':
    main()
