"""One unchanged native selection; prepare Gradle, then run Java after it exits.

This external launcher avoids a concurrent build JVM. It preserves the freshly
captured ModDev Java executable, classpath, VM/program arguments, configured
environment overrides, original test batches, clocks, fixtures and deadlines.
It never invokes a native test manually or changes readiness/ticking behavior.
"""
import argparse
import datetime
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import xml.etree.ElementTree as ET

ROOT = Path('/tmp/phase7-isolated-integration-a74b51486894')
OUT = Path('/tmp/phase7-combined-final-validation/native-focused')
HEAD = '4e9d4b3b40a5f67e2b2f7b45e29544d65e846b58'
TREE = '6389cff839cb30979eb8087c48941223183ee7fc'
JDK = '/workspace/scratch/88cd5a588ced/toolchain/jdk-21.0.13.1+2'
GRADLE_CACHE = '/workspace/scratch/848ad0b8d481/phase7-gradle-cache'
WORLD = ROOT / 'addon/build/gametest-world'
CASES = [
    {'name': 'originalLandmarkWaitsBeyondPatienceBuildsOnceAndReleasesItsTicket',
     'batch': 'huntersgates_native_landmark_readiness', 'timeout_ticks': 1000000},
    {'name': 'huntersgates:native_landmark_waits_and_finishes_with_its_original_ticket',
     'batch': 'native_landmark_ticket', 'timeout_ticks': 2400},
    {'name': 'originalCollectorWalksChopsAndListsFiniteOriginalOak',
     'batch': 'huntersgates_native_timber', 'timeout_ticks': 1000},
    {'name': 'postHarvestCallbackSetupKeepsBusyNavigationDenialAndIsolatesNativeControls',
     'batch': 'huntersgates_native_timber_post_control_isolation', 'timeout_ticks': 1000},
    {'name': 'actualSignalHeadsRespectFullBlockAndEntityTickingWithoutMovingTheClock',
     'batch': 'huntersgates_signal_three_states', 'timeout_ticks': 6000},
]
FILTER = '^(?:' + '|'.join(c['name'] for c in CASES) + ')$'
SOURCES = [
    'pack.lock.json', 'addon/dependencies.lock.json', 'addon/build.gradle',
    'addon/settings.gradle', 'addon/gradle.properties',
    'addon/src/main/java/com/huntersandgates/mixin/NativeLandmarkReadinessMixin.java',
    'addon/src/main/java/com/huntersandgates/city/infrastructure/mixin/NativeLandmarkChunkMixin.java',
    'addon/src/main/java/com/huntersandgates/city/infrastructure/NativeLandmarkChunks.java',
    'addon/src/main/java/com/huntersandgates/city/infrastructure/ModernWorldServer.java',
    'addon/src/main/java/com/huntersandgates/transport/roads/RoadFurnitureServer.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeLandmarkReadinessGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeTransportLandmarkGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeLandmarkTestControl.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeLandmarkBuildObservation.java',
    'addon/src/gameTest/java/com/huntersandgates/test/CityGenerationTestControl.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyTimberGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyCityLifeGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeSignalBlockTickingGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/mixin/DiagnosticGameTestFilterMixin.java',
    'addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeLandmarkTestMixin.java',
    'addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeLandmarkBuildObservationMixin.java',
]

def now():
    return datetime.datetime.now(datetime.timezone.utc).isoformat()

def digest(path):
    with Path(path).open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()

def write(name, value):
    (OUT / name).write_text(json.dumps(value, indent=2) + '\n')

def git(*args):
    return subprocess.check_output(['git', *args], cwd=ROOT, text=True).strip()

def source_state():
    state = {'head': git('rev-parse', 'HEAD'), 'tree': git('rev-parse', 'HEAD^{tree}'),
             'tracked_status': git('status', '--porcelain=v1', '--untracked-files=no')}
    assert state == {'head': HEAD, 'tree': TREE, 'tracked_status': ''}, state
    return state

def env():
    value = dict(os.environ)
    value.update(JAVA_HOME=JDK, GRADLE_USER_HOME=GRADLE_CACHE, GITHUB_SHA=HEAD)
    for name in ['JAVA_TOOL_OPTIONS', 'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS']:
        assert not value.get(name), f'Unexpected JVM-option environment override: {name}'
    return value

def public_env(value):
    return {name: value.get(name) for name in [
        'JAVA_HOME', 'GRADLE_USER_HOME', 'GITHUB_SHA', 'JAVA_TOOL_OPTIONS',
        'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS', 'LANG', 'LC_ALL', 'TZ']}

def resources():
    processes = []
    for item in Path('/proc').glob('[0-9]*'):
        try:
            if (item / 'exe').resolve().name == 'java':
                processes.append({'pid': int(item.name),
                                  'argv': (item / 'cmdline').read_bytes().decode().split('\0')})
        except (OSError, RuntimeError):
            pass
    assert not processes, 'Another Java process is active; preserve runtime isolation'
    memory = {line.split(':')[0]: line.split(':')[1].strip()
              for line in Path('/proc/meminfo').read_text().splitlines()
              if line.startswith(('MemTotal:', 'MemAvailable:', 'SwapTotal:', 'SwapFree:'))}
    return {'memory': memory, 'tmp_free_bytes': shutil.disk_usage('/tmp').free,
            'workspace_free_bytes': shutil.disk_usage('/workspace').free,
            'active_java_processes': processes}

def manifest(paths):
    entries = {}
    for path in paths:
        path = Path(path)
        assert path.exists(), f'Missing native input: {path}'
        for file in (sorted(path.rglob('*')) if path.is_dir() else [path]):
            if file.is_file():
                entries[str(file)] = {'bytes': file.stat().st_size, 'sha256': digest(file)}
    return entries

def prepare():
    assert not (OUT / 'prepare-input.json').exists(), 'Preserve previous preparation evidence'
    assert not WORLD.exists(), 'Fresh disposable native world required; preserve existing artifacts'
    state = source_state()
    environment = env()
    command = [str(ROOT / 'addon/gradlew'), '--offline', '--no-daemon', '--max-workers=1',
               '-Dorg.gradle.jvmargs=-Xmx512m -XX:ActiveProcessorCount=2',
               '-I', str(OUT / 'heap.gradle'), '-I', str(OUT / 'launch-capture.gradle'),
               '-PfullPackRuntime=true', '-PcityRuntime=true', '-PtransportRuntime=true',
               '-PgameTestFilter=' + FILTER,
               'prepareGameTestEnvironment', 'prepareGameTestServerRun',
               'verifyGameTestRuntimeIsolation', 'captureFocusedNativeLaunch']
    write('selection.json', {'diagnostic_only': True, 'filter': FILTER, 'cases': CASES,
          'batch_policy': 'Five unchanged distinct native batches; no specified execution order. '
                          'Pinned runner completes the current batch before the next test body.',
          'original_internal_wall_bounds_and_fixture_controls': 'unchanged'})
    write('prepare-input.json', {'started_utc': now(), 'source': state, 'command': command,
          'cwd': str(ROOT / 'addon'), 'explicit_public_environment': public_env(environment),
          'fresh_world_absent': True, 'resources': resources()})
    with (OUT / 'prepare.log').open('wb') as log:
        result = subprocess.run(command, cwd=ROOT / 'addon', env=environment,
                                stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
    receipt = {'completed_utc': now(), 'exit_code': result.returncode,
               'source_after': source_state(), 'prepare_log_sha256': digest(OUT / 'prepare.log')}
    write('prepare-result.json', receipt)
    print(json.dumps(receipt), flush=True)
    raise SystemExit(result.returncode)

def native():
    assert json.loads((OUT / 'prepare-result.json').read_text())['exit_code'] == 0
    assert not (OUT / 'run-input.json').exists(), 'Preserve previous native-run evidence'
    assert not (WORLD / 'gametest-results.xml').exists()
    assert not (WORLD / 'world').exists(), 'Native world must be fresh'
    state = source_state()
    spec = json.loads((OUT / 'native-launch.json').read_text())
    assert Path(spec['workingDirectory']).resolve() == WORLD.resolve()
    assert spec['executable'] == JDK + '/bin/java'
    assert spec['mainClass'] == 'net.neoforged.devlaunch.Main'
    assert spec['mainModule'] is None and spec['argumentProviders'] == []
    assert '-Xmx1536m' in spec['allJvmArgs'] and '-XX:ActiveProcessorCount=2' in spec['allJvmArgs']
    assert spec['selectedEnvironment'] == {}, 'Inspect any new configured environment override'
    argfiles = [Path(arg[1:]) for arg in spec['allJvmArgs'] + spec['args'] if arg.startswith('@')]
    vmfile = next(p for p in argfiles if p.name == 'gameTestServerRunVmArgs.txt')
    assert '-Dhuntersgates.gameTestFilter=' + FILTER in vmfile.read_text().splitlines()
    assert '-Dhuntersgates.cityTerrainExplore=false' in vmfile.read_text().splitlines()
    assert '-Dhuntersgates.requireTacz=false' in vmfile.read_text().splitlines()
    for path in argfiles:
        shutil.copy2(path, OUT / path.name)
    auxiliaries = [ROOT / 'addon/build/moddev/gameTestServerLegacyClasspath.txt',
                   ROOT / 'addon/build/moddev/gameTestServerLog4j2.xml']
    for path in auxiliaries:
        shutil.copy2(path, OUT / path.name)
    source_manifest = manifest([ROOT / name for name in SOURCES])
    write('source-inputs.json', source_manifest)
    runtime_manifest = manifest([*spec['classpath'], *argfiles, *auxiliaries,
                                 Path(JDK) / 'release', Path(JDK) / 'bin/java'])
    write('runtime-inputs.json', runtime_manifest)
    write('prepared-world-inputs.json', manifest([WORLD]))
    command = [spec['executable'], *spec['allJvmArgs'], '-cp', os.pathsep.join(spec['classpath']),
               spec['mainClass'], *spec['args']]
    environment = env()
    environment.update(spec['selectedEnvironment'])
    launch_resources = resources()
    write('native-preflight.json', {'recorded_utc': now(), 'resources': launch_resources,
                                  'minimum_available_memory_kib': 2621440})
    assert int(launch_resources['memory']['MemAvailable'].split()[0]) >= 2621440, \
        'Less than 2.5 GiB available; preserve preparation instead of risking another memory abort'
    record = {'started_utc': now(), 'source': state, 'command': command,
              'working_directory': str(WORLD), 'resources': launch_resources,
              'classpath_entries': len(spec['classpath']), 'native_input_files': len(runtime_manifest),
              'explicit_public_environment': public_env(environment),
              'environment_note': 'Other executor environment values are inherited; secrets are not recorded. '
                                  'No JVM-option environment override is present.',
              'capture_sha256': digest(OUT / 'native-launch.json'),
              'source_manifest_sha256': digest(OUT / 'source-inputs.json'),
              'runtime_manifest_sha256': digest(OUT / 'runtime-inputs.json'),
              'launch_method': 'Current captured ModDev inputs, invoked once after Gradle exits; '
                               'original batches, fixture behavior, clocks and deadlines unchanged'}
    write('run-input.json', record)
    with (OUT / 'native.log').open('wb') as log:
        process = subprocess.Popen(command, cwd=WORLD, env=environment, stdin=subprocess.DEVNULL,
                                   stdout=log, stderr=subprocess.STDOUT)
        write('native-process.json', {'pid': process.pid, 'started_utc': now()})
        print(json.dumps({'native_pid': process.pid, 'log': str(OUT / 'native.log')}), flush=True)
        returncode = process.wait()
    completed_at = now()
    xml = WORLD / 'gametest-results.xml'
    cases = []
    if xml.exists():
        shutil.copy2(xml, OUT / 'gametest-results.xml')
        for case in ET.parse(xml).getroot().iter('testcase'):
            cases.append({'name': case.get('name'), 'classname': case.get('classname'),
                          'time': case.get('time'),
                          'failures': [e.attrib for e in case.findall('failure')],
                          'errors': [e.attrib for e in case.findall('error')]})
    receipt = {'completed_utc': completed_at, 'native_returncode': returncode,
               'native_log_sha256': digest(OUT / 'native.log'), 'xml_present': xml.exists(),
               'testcases': cases, 'exact_selected_names_match':
                   sorted(c['name'].lower() for c in CASES) == sorted(c['name'].lower() for c in cases),
               'source_after': source_state(),
               'source_hashes_unchanged': source_manifest == manifest([ROOT / name for name in SOURCES]),
               'runtime_hashes_unchanged': runtime_manifest == manifest([*spec['classpath'], *argfiles,
                       *auxiliaries, Path(JDK) / 'release', Path(JDK) / 'bin/java']),
               'diagnostic_only': True}
    write('run-result.json', receipt)
    print(json.dumps(receipt), flush=True)
    raise SystemExit(returncode if returncode >= 0 else 128 - returncode)

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('stage', choices=['prepare', 'native'])
    stage = parser.parse_args().stage
    {'prepare': prepare, 'native': native}[stage]()
