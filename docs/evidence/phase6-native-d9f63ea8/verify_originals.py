"""Read-only replay of retained d9 core/native evidence; never starts a JVM."""
from __future__ import annotations

import collections
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

SOURCE = Path('/home/agent/phase6-final-code')
ROOT = Path('/home/agent/phase6-native-d9-evidence')
HEAD = 'd9f63ea8931cc8e4d7614caf3db3be11f8bd1c36'
TREE = '6c37101c5bfc0e960ba60a69738298e091f5aa47'
MERGE = '3726d7c709efcf73698f6be857a79bca257968d6'


def git(*args: str) -> str:
    return subprocess.check_output(['git', '-C', str(SOURCE), *args], text=True).strip()


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def digest(path: Path) -> str:
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def load(path: Path):
    return json.loads(path.read_bytes())


def xml_summary(path: Path) -> dict:
    raw = path.read_bytes()
    require(b'<!DOCTYPE' not in raw.upper() and b'<!ENTITY' not in raw.upper(), 'Unexpected XML declaration')
    document = ET.fromstring(raw)
    cases = list(document.iter('testcase'))
    counts = collections.Counter((row.get('classname'), row.get('name')) for row in cases)
    bad = {tag: len(list(document.iter(tag))) for tag in ('failure', 'error', 'skipped')}
    require(not any(bad.values()), 'Rejected original XML record: ' + str(path))
    for suite in document.iter('testsuite'):
        require(all(int(suite.get(key, '0')) == 0 for key in ('failures', 'errors', 'skipped', 'disabled')),
                'Rejected XML suite counter: ' + str(path))
    require(all(row.get('status', 'run') in ('run', 'pass', 'passed') for row in cases), 'Rejected testcase status')
    return {
        'path': path.relative_to(ROOT).as_posix(), 'sha256': digest(path),
        'testcase_records': len(cases), 'unique_classname_name_pairs': len(counts), **bad,
        'repeated_display_identities': [
            {'classname': key[0], 'name': key[1], 'records': count}
            for key, count in sorted(counts.items()) if count > 1
        ],
        'focused_cases': [dict(row.attrib) for row in cases if any(name in row.get('name', '') for name in (
            'nativetankerusespaidwornwarhammerwithoutrankgrant', 'family_npc_gate_of_babylon',
            'native_landmark_waits_and_finishes_with_its_original_ticket'))],
    }


def copy_original(source: Path, destination: Path) -> None:
    require(source.is_file() and not source.is_symlink(), 'Missing original input: ' + str(source))
    destination.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, destination)
    require(digest(source) == digest(destination), 'Replay mapping changed original bytes')


def acquisition_replay(kind: str, module) -> dict:
    original = ROOT / 'core/originals' / kind
    run = ROOT / 'receipt-replay' / module.WORLD
    run.mkdir(parents=True, exist_ok=True)
    stem = 'god-acquisition' if kind == 'god-acquisition' else 'npc-aegis-acquisition'
    for name, mapped in (
        ('native.xml', 'gametest-results.xml'), ('evidence.json', stem + '-evidence.json'),
        ('source-manifest.json', stem + '-source.json'), ('fresh-world.marker', 'fresh-world.marker'),
    ):
        copy_original(original / name, run / mapped)
    for path in sorted((original / 'native-data').iterdir()):
        destination = run / path.name
        if kind == 'god-acquisition' and path.suffix == '.dat':
            destination = run / 'world/data' / path.name
        elif kind != 'god-acquisition' and path.name == 'huntersgates_unique_aegis.dat':
            destination = run / 'world/data' / path.name
        copy_original(path, destination)
    result, _ = module.verify_run(run, source_root=None)
    hosted = load(original / 'result.json')
    require(hosted['source_commit'] == MERGE and hosted['committed_source_clean'] is True,
            'Original acquisition source binding differs')
    require(hosted['workspace_bytes_verified'] is True, 'Hosted run lacks its original compiled/source verification')
    for key, value in result.items():
        if key != 'workspace_bytes_verified':
            require(hosted.get(key) == value, 'Original strict receipt differs at ' + kind + ':' + key)
    manifest = load(original / 'source-manifest.json')
    for relative, expected in manifest['source_files'].items():
        path = SOURCE / relative
        require(path.is_file() and not path.is_symlink() and digest(path) == expected,
                'Committed source differs from original native manifest: ' + relative)
    evidence = load(original / 'evidence.json')
    return {
        'scope': kind, 'strict_receipt_replay': 'pass', 'original_hosted_result': hosted,
        'independent_replay_result': result,
        'committed_source_files_independently_verified': len(manifest['source_files']),
        'compiled_hash_rows_retained': len(manifest['compiled_files']),
        'compiled_class_bytes_recompiled_or_locally_verified': False,
        'compiled_scope': 'Original hosted verifier checked its actual class bytes. This local replay checks retained manifests, original receipt/NBT hashes and every committed source byte; it performs no compilation.',
        'selected_original_facts': {key: evidence[key] for key in (
            'native_elapsed_ticks', 'npc_melee_geometry_unavailable_observations', 'npc_melee_geometry_recoveries',
            'first_unavailable_melee_geometry', 'first_melee_geometry_recovery_elapsed_ticks',
            'npc_altar_geometry_unavailable_observations', 'npc_altar_geometry_recoveries',
            'first_unavailable_altar_geometry', 'first_altar_geometry_recovery_elapsed_ticks',
            'actual_player_altar_strikes', 'native_npc_attacks', 'native_npc_damage_hits', 'native_npc_damage',
            'native_combat_tick_limit', 'native_npc_attack_limit', 'fixture_loaded_chunks',
            'peak_fixture_loaded_chunks', 'navigation_tickets_released', 'actual_death_events', 'actual_drop_events',
            'npc_first_owner', 'sole_final_original', 'original_use_and_resale',
        ) if key in evidence},
    }


def main() -> None:
    require(git('rev-parse', 'HEAD') == HEAD and git('rev-parse', 'HEAD^{tree}') == TREE, 'Unexpected source checkout')
    require(git('status', '--porcelain', '--untracked-files=no') == '', 'Tracked source was modified')
    core = ROOT / 'core/originals'
    modern = ROOT / 'modern/originals'
    core_result = load(core / 'result.json')
    require(core_result['commit'] == MERGE and load(modern / 'source.json')['source_commit'] == MERGE,
            'Original artifact source commits differ')
    require(git('rev-parse', MERGE + '^{tree}') == TREE, 'Original executed merge has a different tree')
    unit = [xml_summary(path) for path in sorted((core / 'test-results/test').glob('*.xml'))]
    require(len(unit) == 232 and sum(row['testcase_records'] for row in unit) == 951, 'Unexpected original unit count')
    expected = {
        'core/originals/gametest-world/gametest-results.xml': 1011,
        'core/originals/gametest-without-society/gametest-results.xml': 595,
        'core/originals/god-acquisition/native.xml': 1,
        'core/originals/npc-aegis-acquisition/native.xml': 1,
        'modern/originals/full-native.xml': 1111,
        'modern/originals/without-society.xml': 681,
    }
    native = []
    for relative, count in expected.items():
        row = xml_summary(ROOT / relative)
        require(row['testcase_records'] == count, 'Unexpected original native count: ' + relative)
        native.append(row)
    for key, count in (('unit_tests', 951), ('native_integration', 1011), ('without_optional_society', 595)):
        require(core_result[key] == {'status': 'pass', 'tests': count, 'failed': 0, 'skipped': 0}, 'Original collector count differs')
    sys.path.insert(0, str(SOURCE / 'tools'))
    import verify_god_acquisition
    import verify_npc_aegis_acquisition
    acquisitions = [acquisition_replay('god-acquisition', verify_god_acquisition),
                    acquisition_replay('npc-aegis-acquisition', verify_npc_aegis_acquisition)]
    for kind in ('core', 'modern'):
        manifest = load(ROOT / kind / 'archive-verification.json')
        require(digest(ROOT / kind / 'original.zip') == manifest['archive_sha256'], 'Original archive changed')
        for row in manifest['members']:
            path = ROOT / kind / 'originals' / row['path']
            require(path.stat().st_size == row['size'] and digest(path) == row['sha256'], 'Original extracted input changed')
    require(git('status', '--porcelain', '--untracked-files=no') == '', 'Verification modified tracked source')
    result = {
        'schema': 1, 'kind': 'independent_original_native_evidence_verification', 'status': 'pass',
        'candidate': HEAD, 'executed_merge': MERGE, 'tree': TREE, 'run_id': 47227833394,
        'core_job_id': 144686736973, 'modern_job_id': 144686737924,
        'archives': {kind: {key: value for key, value in load(ROOT / kind / 'archive-verification.json').items()
                            if key != 'members'} for kind in ('core', 'modern')},
        'unit_summary': {'xml_files': len(unit), 'testcase_records': sum(row['testcase_records'] for row in unit),
                         'failure': 0, 'error': 0, 'skipped': 0},
        'unit_xml': unit, 'native_xml': native, 'acquisitions': acquisitions,
        'funds_log_retention_original': load(modern / 'weapon-funds-retention.json'),
        'no_local_jvm_or_native_execution': True, 'original_files_unchanged_after_verification': True,
        'source_tracked_files_unchanged': True,
        'limits': [
            'Native XML testcase records and unique display identities are reported separately; duplicate generic method display names are not silently deduplicated.',
            'The successful NPC acquisition observed zero unavailable altar candidates and zero recoveries; it does not exercise the retry branch.',
            'The original modern funds collector retained no matching observation lines, so no new wallet snapshots are claimed.',
            'Local receipt replay verifies original saved bytes and committed source hashes, not an independent recompilation of the hosted class manifest.',
            'The separate first Linux preflight remains failed; these different successful jobs do not rewrite that outcome.',
            'This native evidence does not qualify the remaining rendered journey or release gates.',
        ],
    }
    output = ROOT / 'verification.json'
    output.write_text(json.dumps(result, indent=2) + '\n')
    print(json.dumps({'status': 'pass', 'receipt': str(output), 'sha256': digest(output),
                      'unit_cases': 951, 'native_records': [row['testcase_records'] for row in native],
                      'acquisition_replays': [row['strict_receipt_replay'] for row in acquisitions],
                      'source_rows': [row['committed_source_files_independently_verified'] for row in acquisitions]}))


if __name__ == '__main__':
    main()
