"""Run the fixed shared-progression/Authority native component inventory.

This uses controlled, unadopted legacy fixtures with real pinned dependencies.
It does not certify Alpha 2 activation, natural progression or a release.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import signal
import subprocess
import sys
import uuid
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
INVENTORY = Path('docs/alpha2/progression-authority-native-inventory.json')
ORIGINAL_SHARED_SOURCE = 'af2f6ca6f898b97c5daee42a0d31050cc422ebbf'
BASE = 'addon/src/gameTest/java/com/huntersandgates/test/'
SHARED_FILES = tuple(BASE + name + '.java' for name in (
    'NativeUncappedLevelBatchGameTests', 'NativeUncappedStatChannelGameTests',
    'NativeUncappedAdoptionGameTests', 'NativeUncappedIntegrationGameTests',
    'NativeUncappedEquipmentGameTests', 'NativeCheckedManaGameTests'))
AUTHORITY_FILE = BASE + 'NativeSocietyAuthorityFragmentCustodyGameTests.java'
METHOD = re.compile(r'@GameTest\([^)]*\)\s+public\s+static\s+void\s+(\w+)\s*\(')
PROFILE = re.compile(r'HG_AUTHORITY_PROFILE_OBSERVED alpha2=(true|false) fresh_alpha2=(true|false) shared=(\d+) ranged=(\d+) revision=(\d+)')


def gradle_launcher(launcher: str, *, platform: str = os.name) -> list[str]:
    """Avoid passing anchored filters containing ^ and | through Windows cmd."""
    if platform != 'nt' or launcher not in ('gradlew.bat', str(ROOT / 'addon' / 'gradlew.bat')):
        return [launcher]
    home = os.environ.get('JAVA_HOME')
    java = str(Path(home.strip('"')) / 'bin' / 'java.exe') if home else 'java.exe'
    # Same repository wrapper JAR and JVM defaults as addon/gradlew.bat.
    return [java, '-Xmx64m', '-Xms64m', '-Dorg.gradle.appname=gradlew',
            '-jar', str(ROOT / 'addon' / 'gradle' / 'wrapper' / 'gradle-wrapper.jar')]


def require(ok: bool, message: str) -> None:
    if not ok:
        raise ValueError(message)


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def inventory(root: Path = ROOT) -> tuple[list[str], dict[str, str]]:
    record = json.loads((root / INVENTORY).read_text(encoding='utf-8'))
    require(record['schema'] == 1 and record['original_shared_source'] == ORIGINAL_SHARED_SOURCE,
            'Original shared-progression inventory identity changed')
    require(set(record['original_shared_files']) == set(SHARED_FILES)
            and set(record['authority_files']) == {AUTHORITY_FILE}, 'Native component holder inventory changed')
    required = record['required_shared_cases'] + record['required_authority_cases']
    require(len(record['required_shared_cases']) == 31 and len(record['required_authority_cases']) == 8
            and len(set(required)) == 39, 'Exactly 31 shared and 8 Authority cases are required')
    require(all(isinstance(n, str) and re.fullmatch('[a-z][a-z0-9_]*', n) for n in required),
            'Native case names must be exact lowercase method identities')
    hashes, found, shared = {}, [], []
    for path in (*SHARED_FILES, AUTHORITY_FILE):
        data = (root / path).read_bytes()
        names = sorted(n.lower() for n in METHOD.findall(data.decode('utf-8')))
        original = (record['original_shared_files'] if path in SHARED_FILES else record['authority_files'])[path]
        require(names == sorted(original['cases']) and len(names) == len(set(names)),
                'Required native cases changed in ' + path)
        if path in SHARED_FILES:
            require(re.fullmatch('[a-f0-9]{64}', original['sha256']) is not None, 'Missing original holder hash')
            shared.extend(names)
        hashes[path] = digest(data)
        found.extend(names)
    require(len(found) == 39 and set(found) == set(required)
            and set(shared) == set(record['required_shared_cases']), 'Native inventory has missing, extra or substituted cases')
    return sorted(required), hashes


def validate_report(data: bytes, required: list[str], exit_code: int) -> dict:
    require(0 < len(data) < 8 * 1024 * 1024 and b'<!DOCTYPE' not in data.upper()
            and b'<!ENTITY' not in data.upper(), 'Native XML is missing, oversized or contains declarations')
    root = ET.fromstring(data)
    cases = list(root.iter('testcase'))
    names = [case.get('name') for case in cases]
    require(exit_code == 0, 'Native process did not exit successfully')
    require(len(names) == len(required) and len(set(names)) == len(required) and set(names) == set(required),
            'Native XML must contain every required case exactly once and no extra cases')
    require(not any(list(root.iter(tag)) for tag in ('failure', 'error', 'skipped')),
            'Native XML contains a failed, erroneous or skipped case')
    for suite in root.iter('testsuite'):
        for key in ('failures', 'errors', 'skipped'):
            require(int(suite.get(key, '0')) == 0, 'Native suite reports ' + key)
        if 'tests' in suite.attrib:
            require(int(suite.get('tests')) == len(list(suite.iter('testcase'))), 'Native suite count differs from its cases')
    return {'required_cases': required, 'actual_cases': names, 'xml_sha256': digest(data)}


def validate_profile(console: str) -> dict:
    observed = PROFILE.findall(console)
    require(len(observed) == 1, 'Exactly one original native profile observation is required')
    alpha2, fresh, shared, ranged, revision = observed[0]
    require((alpha2, fresh, shared, ranged) == ('false', 'false', '0', '0'),
            'Legacy comparison fixtures require an actually unadopted native world')
    return {'alpha2': False, 'fresh_alpha2': False, 'shared_progression_version': 0,
            'sans_ranged_version': 0, 'observed_policy_revision': int(revision), 'activation_qualified': False}


def git(*args: str) -> str:
    return subprocess.check_output(['git', *args], cwd=ROOT, text=True).strip()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source', default=os.environ.get('GITHUB_SHA', ''))
    parser.add_argument('--gradle', default='gradlew.bat' if os.name == 'nt' else './gradlew')
    parser.add_argument('--timeout', type=int, default=1800)
    args = parser.parse_args()
    require(60 <= args.timeout <= 3600, 'Native process timeout must remain bounded')
    source = git('rev-parse', 'HEAD')
    require(re.fullmatch('[a-f0-9]{40}', args.source) is not None and args.source == source,
            'An exact current source commit is required')
    require(not git('status', '--porcelain', '--untracked-files=all'), 'Native component evidence requires clean committed source')
    required, hashes = inventory()
    expression = '^(?:' + '|'.join(required) + ')$'
    require(len(expression) <= 4096, 'Fixed inventory exceeds the original native filter limit')
    build = ROOT / 'addon/build'
    require(not build.is_symlink(), 'Disposable build directory must not be a link')
    build.mkdir(parents=True, exist_ok=True)
    run_id = datetime.now(timezone.utc).strftime('%Y%m%dT%H%M%S%fZ') + '-' + uuid.uuid4().hex[:8]
    evidence = build / 'alpha2-native-components' / run_id
    evidence.mkdir(parents=True, exist_ok=False)
    world = build / 'gametest-world'
    require(not world.is_symlink(), 'Disposable GameTest directory must not be a link')
    lock = build / '.alpha2-native-components.lock'
    with lock.open('x', encoding='utf-8') as handle:
        handle.write(run_id + '\n')
    command = [*gradle_launcher(args.gradle), '--no-daemon', '--max-workers=2', '-Dorg.gradle.jvmargs=-Xmx1536m',
               '-Dorg.gradle.parallel=false', '-PfullPackRuntime=true', '-PgameTestFilter=' + expression,
               ':verifyGameTestRuntimeIsolation', ':runGameTestServer']
    record = {'schema': 1, 'source_commit': source, 'source_tree': git('rev-parse', 'HEAD^{tree}'),
              'status': 'failed', 'scope': 'controlled-legacy-native-components',
              'qualification': False, 'activation_qualified': False,
              'required_shared_count': 31, 'required_authority_count': 8,
              'inventory_sha256': digest((ROOT / INVENTORY).read_bytes()), 'prepared_native_sources': hashes,
              'command': command, 'native_process_exit': None,
              'limitations': ['No natural campaign or earned Authority/God qualification.',
                              'Unadopted full-pack component fixtures; not Alpha 2 installed-profile acceptance.']}
    prior = evidence / 'prior-gametest-world'
    owns_world = False
    try:
        if world.exists():
            require(world.is_dir(), 'Existing disposable GameTest path must be a directory')
            world.rename(prior)
        owns_world = True
        (evidence / 'prepared.json').write_text(json.dumps(record, indent=2) + '\n', encoding='utf-8')
        print('Running 31 shared progression + 8 Authority native cases; evidence: ' + str(evidence), flush=True)
        with (evidence / 'console.original.log').open('wb') as log:
            process = subprocess.Popen(command, cwd=ROOT / 'addon', stdout=log, stderr=subprocess.STDOUT,
                                       start_new_session=os.name != 'nt')
            record['native_launcher_pid'] = process.pid
            try:
                process.wait(timeout=args.timeout)
            except (subprocess.TimeoutExpired, KeyboardInterrupt):
                # Stop only this runner's own process group before archiving its
                # world. A detached native server must not keep writing evidence.
                if os.name == 'nt':
                    subprocess.run(['taskkill', '/PID', str(process.pid), '/T', '/F'],
                                   stdout=log, stderr=subprocess.STDOUT, check=False, timeout=30)
                else:
                    try:
                        os.killpg(process.pid, signal.SIGTERM)
                        process.wait(timeout=10)
                    except subprocess.TimeoutExpired:
                        os.killpg(process.pid, signal.SIGKILL)
                    except ProcessLookupError:
                        pass
                process.wait(timeout=30)
                record['native_process_exit'] = process.returncode
                raise
        record['native_process_exit'] = process.returncode
        require(inventory()[1] == hashes and git('rev-parse', 'HEAD') == source
                and not git('status', '--porcelain', '--untracked-files=all'), 'Source changed during native verification')
        record['native'] = validate_report((world / 'gametest-results.xml').read_bytes(), required, process.returncode)
        record['profile_observation'] = validate_profile((evidence / 'console.original.log').read_text(encoding='utf-8', errors='replace'))
        record['status'] = 'passed'
    except (OSError, ValueError, ET.ParseError, subprocess.TimeoutExpired) as failure:
        record['failure'] = type(failure).__name__ + ': ' + str(failure)
    finally:
        if owns_world and world.exists():
            world.rename(evidence / 'runtime')
        if prior.exists():
            prior.rename(world)
        lock.unlink()
        (evidence / 'result.json').write_text(json.dumps(record, indent=2) + '\n', encoding='utf-8')
    print(json.dumps({'status': record['status'], 'source': source, 'evidence': str(evidence),
                      'native_process_exit': record['native_process_exit'], 'failure': record.get('failure')}, indent=2))
    return 0 if record['status'] == 'passed' else 1


if __name__ == '__main__':
    try:
        sys.exit(main())
    except (OSError, ValueError) as failure:
        print(str(failure), file=sys.stderr)
        sys.exit(1)
