"""Eleven exact native cases on an unpublished, hash-frozen main + Phase7 preview.

Preparation and native execution are separate, sequential stages. The native
command uses the freshly captured ModDev executable, classpath, VM arguments,
program arguments and configured environment without editing native fixtures,
batches, clocks or deadlines. No committed-tree claim is made for this preview.
"""
import argparse
import datetime
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

ROOT = Path('/tmp/phase7-main-preview-f9e565903538')
OUT = Path('/tmp/phase7-main-review-evidence-f9e565903538/native-focused-attempt2')
JDK = Path('/workspace/scratch/88cd5a588ced/toolchain/jdk-21.0.13.1+2')
GRADLE_CACHE = '/tmp/phase7-gradle-f9e565903538'
WORLD = ROOT / 'addon/build/gametest-world'
CASES = [
    ('NativeSocietyCityLifeGameTests', 'laboratoryUsesNativeLearnedAbilitiesManaAndSharedEffectCleanup', 160),
    ('NativeSocietyCityLifeGameTests', 'laboratoryRecordsFundedAndRefinedNativeCommitsOnce', 160),
    ('NativeSocietyCityLifeGameTests', 'laboratoryRejectsUnpaidExecutionAndCanceledNativeAllocations', 160),
    ('NativeSocietyCityLifeGameTests', 'laboratoryContainsCurrentPowerOwnersWithoutDeletingAnotherCaster', 240),
    ('NativeSocietyCombatGameTests', 'nativeTrackingLossRevokesCombatWithoutMutatingSectionIteration', 60),
    ('NativeSocietyCombatGameTests', 'nativeTrackingCleanupCannotInvalidateANewerActorSession', 60),
    ('FamilySafetyGameTests', 'finalArtifactsProtectNativeHealthAndRequireLiveSummonOwnership', 50),
    ('FamilySafetyGameTests', 'nullstoneOnlyDispelsReviewedTemporaryHostileBuffs', 50),
    ('NativeSocietyCombatGameTests', 'nativeRepeatedTrackingLossRetiresTheReplacementActorSession', 60),
    ('EntityDepartureGameTests', 'chunkDemotionRetiresNpcEffectsAfterTraversalAndRejectsRapidReuse', 100),
    ('EntityDepartureGameTests', 'nativeTournamentReturnMovesOnlyAfterSectionTraversal', 100),
]
FILTER = '^(?:' + '|'.join(re.escape(name) for _, name, _ in CASES) + ')$'
SOURCE_ROOTS = [
    'addon/src/main', 'addon/src/gameTest', 'addon/src/testSupport', 'addon/src/nativeTestSupport',
    'powers', 'overrides', 'addon/gradle',
    'pack.lock.json', 'manifest.json', 'addon/build.gradle', 'addon/settings.gradle',
    'addon/gradle.properties', 'addon/gradlew', 'addon/dependencies.lock.json',
    'addon/shader-test.lock.json', 'wukong-port-compile/build.gradle',
    'wukong-port-compile/settings.gradle', 'wukong-port-compile/dependencies.lock.json',
    'tools/family_content.py', 'tools/prepare_wukong_provider.py',
    'tools/prepare_wukong_staff_registry.mjs', 'tools/prepare_wukong_staff_neoforge.mjs',
    'tools/migrate_wukong_staff_runtime.mjs', 'tools/prepare_wukong_staff_resources.mjs',
]
MIN_NATIVE_MEMORY_KIB = 2621440
MIN_PREPARE_MEMORY_KIB = 1048576
MIN_TMP_BYTES = 256 * 1024 * 1024


def now():
    return datetime.datetime.now(datetime.timezone.utc).isoformat()


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def digest(path):
    with Path(path).open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def write(name, value):
    (OUT / name).write_text(json.dumps(value, indent=2) + '\n')


def read(name):
    return json.loads((OUT / name).read_text())


def git(*args):
    return subprocess.check_output(['git', '--no-optional-locks', *args], cwd=ROOT, text=True).strip()


def source_context():
    status = git('status', '--porcelain=v1', '--untracked-files=no')
    return {
        'scope': 'Unpublished local merge preview; HEAD/tree identify the base, not the merged files',
        'base_head': git('rev-parse', 'HEAD'),
        'base_tree': git('rev-parse', 'HEAD^{tree}'),
        'merge_heads': git('rev-parse', 'MERGE_HEAD').splitlines(),
        'tracked_status_entries': len(status.splitlines()),
        'tracked_status_sha256': hashlib.sha256(status.encode()).hexdigest(),
        'unmerged_index_paths': git('diff', '--name-only', '--diff-filter=U').splitlines(),
        'identity_authority': 'source-inputs.json plus runtime-inputs.json, not a clean committed tree',
    }


def manifest(paths):
    entries = {}
    for path in paths:
        path = Path(path)
        require(path.exists(), f'Missing frozen native input: {path}')
        for file in (sorted(path.rglob('*')) if path.is_dir() else [path]):
            if file.is_file():
                entries[str(file)] = {'bytes': file.stat().st_size, 'sha256': digest(file)}
    return dict(sorted(entries.items()))


def source_manifest():
    return manifest([ROOT / name for name in SOURCE_ROOTS])


def source_unchanged():
    return read('source-inputs.json') == source_manifest()


def launcher_manifest():
    return manifest([OUT / name for name in ('run-focused.py', 'heap.gradle', 'launch-capture.gradle')])


def environment():
    value = dict(os.environ)
    value.update(JAVA_HOME=str(JDK), GRADLE_USER_HOME=GRADLE_CACHE)
    # A base/candidate SHA would misidentify this unpublished combined worktree.
    value.pop('GITHUB_SHA', None)
    for name in ('JAVA_TOOL_OPTIONS', 'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS'):
        require(not value.get(name), f'Unexpected JVM-option environment override: {name}')
    return value


def public_environment(value):
    return {name: value.get(name) for name in (
        'JAVA_HOME', 'GRADLE_USER_HOME', 'GITHUB_SHA', 'JAVA_TOOL_OPTIONS',
        'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS', 'LANG', 'LC_ALL', 'TZ')}


def resources(minimum_kib):
    processes = []
    for item in Path('/proc').glob('[0-9]*'):
        try:
            if (item / 'exe').resolve().name == 'java':
                processes.append({'pid': int(item.name),
                                  'argv': (item / 'cmdline').read_bytes().decode().split('\0')})
        except (OSError, RuntimeError):
            pass
    memory = {line.split(':')[0]: line.split(':')[1].strip()
              for line in Path('/proc/meminfo').read_text().splitlines()
              if line.startswith(('MemTotal:', 'MemAvailable:', 'SwapTotal:', 'SwapFree:'))}
    record = {'memory': memory, 'tmp_free_bytes': shutil.disk_usage('/tmp').free,
              'workspace_free_bytes': shutil.disk_usage('/workspace').free,
              'active_java_processes': processes, 'minimum_available_memory_kib': minimum_kib,
              'minimum_tmp_free_bytes': MIN_TMP_BYTES}
    require(not processes, 'Another Java process is active; wait for it to finish without killing it')
    require(int(memory['MemAvailable'].split()[0]) >= minimum_kib,
            f'Less than {minimum_kib} KiB available; preserve evidence instead of risking memory failure')
    require(record['tmp_free_bytes'] >= MIN_TMP_BYTES,
            'Less than 256 MiB free in /tmp; preserve existing data and preparation')
    return record


def selected_cases():
    result = []
    for holder, name, ticks in CASES:
        path = ROOT / f'addon/src/gameTest/java/com/huntersandgates/test/{holder}.java'
        source = path.read_text()
        match = re.search(r'@GameTest\(([^)]*)\)\s*public\s+static\s+void\s+' + re.escape(name) + r'\s*\(', source)
        require(match is not None, f'Exact annotated native method missing: {holder}.{name}')
        annotation = match.group(1)
        budget = re.search(r'\btimeoutTicks\s*=\s*(\d+)', annotation)
        require(budget is not None and int(budget.group(1)) == ticks, f'Native deadline changed: {name}')
        batch = re.search(r'\bbatch\s*=\s*("[^"]*"|[A-Z_]+)', annotation)
        batch_value = None
        if batch:
            token = batch.group(1)
            if token.startswith('"'):
                batch_value = token[1:-1]
            else:
                constant = re.search(r'\bString\s+' + re.escape(token) + r'\s*=\s*"([^"]+)"', source)
                require(constant is not None, f'Cannot authenticate batch constant for {name}')
                batch_value = constant.group(1)
        result.append({'holder': holder, 'name': name, 'source': str(path),
                       'source_sha256': digest(path), 'timeout_ticks': ticks,
                       'explicit_batch': batch_value, 'annotation': annotation,
                       'batch_policy': 'Original annotation/default unchanged'})
    require(len(result) == 11 and len({case['name'].lower() for case in result}) == 11,
            'Selection must contain eleven unique exact native methods')
    return result


def prepare():
    require(not (OUT / 'prepare-input.json').exists(), 'Preserve previous preparation evidence')
    require(not WORLD.exists(), 'Fresh disposable native directory required; existing world is preserved')
    available = resources(MIN_PREPARE_MEMORY_KIB)
    env = environment()
    command = [str(ROOT / 'addon/gradlew'), '--offline', '--no-daemon', '--max-workers=1',
               '-Dorg.gradle.jvmargs=-Xmx384m -XX:ActiveProcessorCount=2', '-Dorg.gradle.parallel=false',
               '-I', str(OUT / 'heap.gradle'), '-I', str(OUT / 'launch-capture.gradle'),
               '-PfullPackRuntime=true', '-PcityRuntime=true', '-PtransportRuntime=true',
               '-PgameTestFilter=' + FILTER,
               ':prepareGameTestEnvironment', ':prepareGameTestServerRun',
               ':verifyGameTestRuntimeIsolation', ':captureFocusedNativeLaunch']
    write('selection.json', {'diagnostic_only': True, 'expected_count': 11, 'filter': FILTER,
          'cases': selected_cases(), 'native_batches_clocks_fixtures_deadlines': 'unchanged',
          'acceptance_scope': 'Focused combined integration only; full native/rendered gates remain separate'})
    write('source-inputs.json', source_manifest())
    write('launcher-inputs.json', launcher_manifest())
    write('prepare-input.json', {'started_utc': now(), 'source_context': source_context(),
          'source_manifest_sha256': digest(OUT / 'source-inputs.json'), 'command': command,
          'cwd': str(ROOT / 'addon'), 'public_environment': public_environment(env),
          'resources': available, 'fresh_native_directory_absent': True})
    with (OUT / 'prepare.log').open('wb') as log:
        result = subprocess.run(command, cwd=ROOT / 'addon', env=env, stdin=subprocess.DEVNULL,
                                stdout=log, stderr=subprocess.STDOUT)
    unchanged = source_unchanged() and read('launcher-inputs.json') == launcher_manifest()
    receipt = {'completed_utc': now(), 'exit_code': result.returncode,
               'source_context_after': source_context(), 'source_and_launcher_hashes_unchanged': unchanged,
               'prepare_log_sha256': digest(OUT / 'prepare.log')}
    write('prepare-result.json', receipt)
    print(json.dumps({'prepare_exit_code': result.returncode, 'hashes_unchanged': unchanged,
                      'log': str(OUT / 'prepare.log')}), flush=True)
    require(result.returncode == 0 and unchanged, 'Gradle preparation or frozen-input verification failed')


def captured_runtime(spec):
    require(Path(spec['workingDirectory']).resolve() == WORLD.resolve(), 'Unexpected native directory')
    require(Path(spec['executable']).resolve() == (JDK / 'bin/java').resolve(), 'Unexpected native Java executable')
    require(spec['mainClass'] == 'net.neoforged.devlaunch.Main' and spec['mainModule'] is None,
            'Unexpected ModDev native main identity')
    require(spec['argumentProviders'] == [] and spec['selectedEnvironment'] == {},
            'Review newly configured native arguments/environment before replay')
    require('-Xmx1536m' in spec['allJvmArgs'] and '-XX:ActiveProcessorCount=2' in spec['allJvmArgs'],
            'Native heap or processor bounds differ from the captured configuration')
    argfiles = [Path(arg[1:]) for arg in spec['allJvmArgs'] + spec['args'] if arg.startswith('@')]
    vmfile = next(path for path in argfiles if path.name == 'gameTestServerRunVmArgs.txt')
    lines = vmfile.read_text().splitlines()
    for value in ('-Dhuntersgates.gameTestFilter=' + FILTER, '-Dhuntersgates.cityTerrainExplore=false',
                  '-Dhuntersgates.requireTacz=false', '-Dneoforge.gameTestServer=true',
                  '-Dneoforge.enabledGameTestNamespaces=huntersgates'):
        require(value in lines, f'Fresh native VM configuration missing: {value}')
    auxiliary = [ROOT / 'addon/build/moddev/gameTestServerLegacyClasspath.txt',
                 ROOT / 'addon/build/moddev/gameTestServerLog4j2.xml']
    paths = [*spec['classpath'], *argfiles, *auxiliary, JDK / 'release', JDK / 'bin/java']
    # These paths are actual launch inputs, not extra copied dependencies.
    paths.extend(Path(line.strip()) for line in auxiliary[0].read_text().splitlines() if line.strip())
    for arg in spec['allJvmArgs']:
        if arg.startswith('-Dfml.modFolders='):
            paths.extend(Path(entry.split('%%', 1)[1]) for entry in arg.split('=', 1)[1].split(os.pathsep))
    for path in argfiles + auxiliary:
        require(path.stat().st_size < 1024 * 1024, f'Unexpected oversized argument/configuration file: {path}')
        shutil.copy2(path, OUT / path.name)
    return paths


def native():
    prepared = read('prepare-result.json')
    require(prepared['exit_code'] == 0 and prepared['source_and_launcher_hashes_unchanged'],
            'A completed unchanged Gradle preparation is required')
    require(not (OUT / 'run-input.json').exists(), 'Preserve the previous native invocation and its evidence')
    require(not (WORLD / 'gametest-results.xml').exists() and not (WORLD / 'world').exists(),
            'Native world/report must be fresh; existing evidence is preserved')
    require(source_unchanged() and read('launcher-inputs.json') == launcher_manifest(),
            'Source or launcher changed after preparation; do not reuse stale compiled inputs')
    available = resources(MIN_NATIVE_MEMORY_KIB)
    spec = read('native-launch.json')
    paths = captured_runtime(spec)
    runtime = manifest(paths)
    write('runtime-inputs.json', runtime)
    write('prepared-world-inputs.json', manifest([WORLD]))
    command = [spec['executable'], *spec['allJvmArgs'], '-cp', os.pathsep.join(spec['classpath']),
               spec['mainClass'], *spec['args']]
    env = environment()
    env.update(spec['selectedEnvironment'])
    write('native-preflight.json', {'recorded_utc': now(), 'resources': available})
    write('run-input.json', {'started_utc': now(), 'source_context': source_context(),
          'command': command, 'working_directory': str(WORLD), 'public_environment': public_environment(env),
          'environment_note': 'Other environment values inherited; secrets not recorded. GITHUB_SHA is unset because this is an unpublished merge preview.',
          'resources': available, 'classpath_entries': len(spec['classpath']),
          'runtime_input_files': len(runtime), 'capture_sha256': digest(OUT / 'native-launch.json'),
          'source_manifest_sha256': digest(OUT / 'source-inputs.json'),
          'runtime_manifest_sha256': digest(OUT / 'runtime-inputs.json'),
          'launch_method': 'Current captured ModDev inputs, invoked once after Gradle exits; original native test behavior unchanged'})
    with (OUT / 'native.log').open('wb') as log:
        process = subprocess.Popen(command, cwd=WORLD, env=env, stdin=subprocess.DEVNULL,
                                   stdout=log, stderr=subprocess.STDOUT)
        write('native-process.json', {'pid': process.pid, 'started_utc': now()})
        print(json.dumps({'native_pid': process.pid, 'log': str(OUT / 'native.log')}), flush=True)
        returncode = process.wait()
    xml = WORLD / 'gametest-results.xml'
    cases = []
    parse_error = None
    if xml.exists():
        shutil.copy2(xml, OUT / xml.name)
        try:
            for case in ET.parse(xml).getroot().iter('testcase'):
                cases.append({'name': case.get('name'), 'classname': case.get('classname'), 'time': case.get('time'),
                              'failures': [dict(e.attrib, text=e.text) for e in case.findall('failure')],
                              'errors': [dict(e.attrib, text=e.text) for e in case.findall('error')],
                              'skipped': [dict(e.attrib, text=e.text) for e in case.findall('skipped')]})
        except ET.ParseError as error:
            parse_error = str(error)
    partial = WORLD / 'gametest-results.partial.xml'
    if partial.exists():
        shutil.copy2(partial, OUT / partial.name)
    log_text = (OUT / 'native.log').read_text(errors='replace')
    observations = [{'selected': int(match.group(1)), 'registered': int(match.group(2)), 'filter': match.group(3)}
                    for match in re.finditer(r'HG_DIAGNOSTIC_ONLY: (\d+) of (\d+) native tests selected by (.*); this is not a full acceptance run', log_text)]
    exact_names = sorted(name.lower() for _, name, _ in CASES) == sorted(case['name'].lower() for case in cases)
    exact_filter = bool(observations) and all(row['selected'] == 11 and row['registered'] >= 11 and row['filter'] == FILTER for row in observations)
    clean_cases = len(cases) == 11 and not any(case['failures'] or case['errors'] or case['skipped'] for case in cases)
    sources_same = source_unchanged()
    runtime_same = runtime == manifest(paths)
    launcher_same = read('launcher-inputs.json') == launcher_manifest()
    passed = returncode == 0 and xml.exists() and parse_error is None and exact_names and exact_filter and clean_cases and sources_same and runtime_same and launcher_same
    receipt = {'completed_utc': now(), 'passed': passed, 'diagnostic_only': True,
               'native_returncode': returncode, 'native_log_sha256': digest(OUT / 'native.log'),
               'xml_present': xml.exists(), 'xml_parse_error': parse_error,
               'xml_sha256': digest(xml) if xml.exists() else None, 'testcases': cases,
               'expected_count': 11, 'observed_count': len(cases), 'exact_selected_names_match': exact_names,
               'native_filter_observations': observations, 'native_filter_count_and_expression_match': exact_filter,
               'zero_failures_errors_skips': clean_cases, 'source_hashes_unchanged': sources_same,
               'runtime_hashes_unchanged': runtime_same, 'launcher_hashes_unchanged': launcher_same,
               'source_context_after': source_context()}
    write('run-result.json', receipt)
    print(json.dumps({'passed': passed, 'native_returncode': returncode, 'test_count': len(cases),
                      'exact_names': exact_names, 'exact_filter': exact_filter,
                      'receipt': str(OUT / 'run-result.json')}), flush=True)
    return 0 if passed else (returncode if returncode > 0 else 1)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('stage', choices=('prepare', 'native'))
    stage = parser.parse_args().stage
    try:
        if stage == 'prepare':
            prepare()
        else:
            raise SystemExit(native())
    except (OSError, RuntimeError, ValueError) as error:
        print(json.dumps({'stage': stage, 'error': str(error), 'recorded_utc': now()}), file=sys.stderr, flush=True)
        raise SystemExit(1)
