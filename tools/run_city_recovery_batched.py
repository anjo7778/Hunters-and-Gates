#!/usr/bin/env python3
"""Opt-in CI runner: separate native server/world per exact recovery case."""
import argparse
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys
import xml.etree.ElementTree as ET

LEGACY = (
    ('.github/workflows/city-recovery-focused.yml', 28),
    ('.github/workflows/city-recovery-reserve-settlement.yml', 4),
)
METADATA_CASE = 'reserverecoveryrejectsforeignnativecontainermetadata'
WORKSHOP_METADATA_CASE = 'workshoprepairrejectsforeignnativesupplymetadata'
SEED_DELIVERY_CASE = 'publicseeddeliveryunlocksonenativetimberplanting'
SEED_RETURN_CASE = 'supersededtimberseedreturnstooriginalpublicstock'
COMBINED_TIMBER_CASE = 'combinedtimbershortagerequirescompleterealseedandironsupply'
LOCAL_AXE_CASE = 'seeddeliveryallowscompletelocalaxerecipe'
MUNICIPAL_FREIGHT_CASE = 'municipalfreightdonationunloadsonlymatchingarrivedparcel'
PUBLIC_FREIGHT_CASE = 'publicfreightfundsonefiniteworkshopreplacement'
PUBLIC_FREIGHT_RETURN_CASE = 'cancelledpublicfreightretainsoriginalmaterialandrefund'
REGIONAL_FREIGHT_CASE = 'regionalpublicreservesuppliesonlyenrollednativeintercitystock'
REGIONAL_CRAFT_CASE = 'regionalreservecraftsfinitecontributedbenchwithattendedclerk'
REGIONAL_FURNACE_CASE = 'regionalfurnacereciperequiresversionedintactnativestation'
REGIONAL_LECTERN_CASE = 'regionallecternmanufacturerequirescompletefiniterecipepath'
REGIONAL_STONE_CASE = 'regionalstonestockpilerequiresfinitesupplyandelapsedattendance'
REGIONAL_FORESTRY_CASE = 'regionalforestryplantsrealseedandreusesnativetoolandattendance'
REGIONAL_PICKAXE_CASE = 'regionalreplacementpickaxerequirescompletefinitefurnacepath'
REGIONAL_SMELTING_CASE = 'regionalironsmelterreservesactualrawandfuelwithoutinstantingots'
REGIONAL_ORE_CASE = 'regionaloreandcoalrequirecompletenativetoolbootstrap'
REGIONAL_BOOK_CASE = 'regionalpaperandbooksuseactualfinitelecterningredients'
REGIONAL_CANE_CASE = 'regionalcaneusesnativerootsandharvestsonlygrownupperstalks'
REGIONAL_LEATHER_CASE = 'regionalleatherfreightmovesonlyexactrealpublicbookinputs'
REGIONAL_LEATHER_PRIORITY_CASE = 'regionalleatherfreightprefersonlydeliverablefinishedstock'
FULL_PROFILE = 'originalwaterdemandminesitsmissingironandwaitsfornativecooking'
CASE_TIMEOUT_SECONDS = 35 * 60
CASES_PER_SHARD = 4


def required_cases(root):
    names = []
    for filename, expected in LEGACY:
        source = (root / filename).read_text(encoding='utf-8')
        matrices = re.findall(r'^        case:\n((?:          - [a-z0-9]+\n)+)', source, re.M)
        if len(matrices) != 1:
            raise ValueError(f'Unexpected recovery matrix in {filename}')
        cases = re.findall(r'^          - ([a-z0-9]+)$', matrices[0], re.M)
        if len(cases) != expected or len(set(cases)) != expected:
            raise ValueError(f'Expected {expected} distinct cases in {filename}')
        names.extend(cases)
    names.extend((METADATA_CASE, WORKSHOP_METADATA_CASE, SEED_DELIVERY_CASE, SEED_RETURN_CASE,
                  COMBINED_TIMBER_CASE, LOCAL_AXE_CASE, MUNICIPAL_FREIGHT_CASE,
                  PUBLIC_FREIGHT_CASE, PUBLIC_FREIGHT_RETURN_CASE, REGIONAL_FREIGHT_CASE, REGIONAL_CRAFT_CASE,
                  REGIONAL_FURNACE_CASE, REGIONAL_LECTERN_CASE, REGIONAL_STONE_CASE, REGIONAL_FORESTRY_CASE, REGIONAL_PICKAXE_CASE, REGIONAL_SMELTING_CASE, REGIONAL_ORE_CASE, REGIONAL_BOOK_CASE, REGIONAL_CANE_CASE, REGIONAL_LEATHER_CASE, REGIONAL_LEATHER_PRIORITY_CASE))
    cases = list(dict.fromkeys(names))
    if len(cases) != 51 or FULL_PROFILE not in cases:
        raise ValueError('Expected all fifty-one distinct recovery cases and original full-pack profile')
    return cases


def shards(cases):
    return [cases[i:i + CASES_PER_SHARD] for i in range(0, len(cases), CASES_PER_SHARD)]


def native_command(case):
    if not re.fullmatch(r'[a-z0-9]+', case):
        raise ValueError('Invalid exact test name')
    args = ['./gradlew', '--no-daemon', '-PfullPackRuntime=true']
    if case != FULL_PROFILE:
        args += ['-PcityRuntime=true', '-PtransportRuntime=true', '-PwithoutSociety=false',
                 '-PcityProviderPreview=false']
    args.append(f'-PgameTestFilter={case}$')
    if case != FULL_PROFILE:
        args.append(':verifyGameTestRuntimeIsolation')
    return args + [':runGameTestServer']


def exact_pass(report, case):
    if not report.is_file() or report.is_symlink():
        raise ValueError('Missing fresh native XML')
    cases = list(ET.parse(report).getroot().iter('testcase'))
    if len(cases) != 1:
        raise ValueError(f'Expected exactly one testcase, got {len(cases)}')
    node = cases[0]
    name = node.get('name', '').casefold()
    if name not in (case, 'huntersgates:' + case) or any(
            node.find(tag) is not None for tag in ('failure', 'error', 'skipped')):
        raise ValueError(f'Unexpected or nonpassing native case: {name}')


def absent(path):
    if path.exists() or path.is_symlink():
        raise RuntimeError(f'Refusing existing disposable path: {path}')
    if path.resolve() != path:
        raise RuntimeError(f'Refusing redirected disposable path: {path}')


def verify_checkout(root, sha):
    if not re.fullmatch(r'[0-9a-f]{40}', sha):
        raise RuntimeError('Expected an exact GitHub source SHA')
    actual = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip()
    dirty = subprocess.check_output(['git', 'status', '--porcelain', '--untracked-files=no'],
                                    cwd=root, text=True)
    if actual != sha or dirty:
        raise RuntimeError('Source SHA differs or tracked checkout is dirty')


def run_case(root, case, evidence, archive, sha, command=None):
    world = root / 'addon/build/gametest-world'
    absent(world)
    absent(archive)
    absent(evidence)
    evidence.mkdir(parents=True)
    result = {'source': sha, 'case': case, 'passed': False, 'timed_out': False}
    print(f'Running exact native case {case} on {sha}', flush=True)
    with (evidence / 'native.log').open('xb') as log:
        process = subprocess.Popen(command or native_command(case), cwd=root / 'addon',
                                   stdout=log, stderr=subprocess.STDOUT, start_new_session=True)
        try:
            result['exit_code'] = process.wait(timeout=CASE_TIMEOUT_SECONDS)
        except subprocess.TimeoutExpired:
            result['timed_out'] = True
            try:
                os.killpg(process.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
            result['exit_code'] = process.wait(timeout=30)
    try:
        if world.is_symlink() or (world.exists() and not world.is_dir()):
            raise RuntimeError('Invalid native world directory')
        if world.is_dir():
            report = world / 'gametest-results.xml'
            if report.is_file() and not report.is_symlink():
                shutil.copy2(report, evidence / report.name)
            logs = world / 'logs'
            if logs.is_dir() and not logs.is_symlink():
                shutil.copytree(logs, evidence / 'logs', symlinks=True)
            archive.parent.mkdir(parents=True, exist_ok=True)
            world.rename(archive)  # preserve generated world; never delete any preexisting save
        if result['timed_out'] or result['exit_code'] != 0:
            raise ValueError('Native process timed out or returned nonzero')
        exact_pass(evidence / 'gametest-results.xml', case)
        result['passed'] = True
    except (ValueError, ET.ParseError) as failure:
        result['error'] = str(failure)
    finally:
        (evidence / 'result.json').write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(result), flush=True)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument('--list', action='store_true', help='Print the immutable required case plan without running anything')
    mode.add_argument('--shard', type=int, help='Run one numbered shard in a disposable GitHub Actions checkout')
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    plan = shards(required_cases(root))
    if args.list:
        print(json.dumps({str(i + 1): cases for i, cases in enumerate(plan)}, indent=2))
        return 0
    if not 1 <= args.shard <= len(plan):
        parser.error('Shard is outside the required case plan')
    if (os.environ.get('GITHUB_ACTIONS') != 'true' or os.environ.get('CI') != 'true'
            or Path(os.environ.get('GITHUB_WORKSPACE', '')).resolve() != root or sys.platform != 'linux'):
        raise RuntimeError('Native execution is restricted to the disposable Linux GitHub Actions checkout')
    sha = os.environ.get('GITHUB_SHA', '')
    verify_checkout(root, sha)
    evidence = root / 'test-results/city-recovery-batched' / f'shard-{args.shard}'
    archives = root / 'addon/build/city-recovery-disposable' / f'shard-{args.shard}'
    absent(evidence)
    absent(archives)
    absent(root / 'addon/build/gametest-world')
    evidence.mkdir(parents=True)
    results = []
    for case in plan[args.shard - 1]:
        verify_checkout(root, sha)
        result = run_case(root, case, evidence / case, archives / case, sha)
        results.append(result)
        if result['timed_out']:
            break  # do not reuse this worker after a timed-out native process
    summary = {'source': sha, 'shard': args.shard, 'required': plan[args.shard - 1], 'results': results}
    (evidence / 'summary.json').write_text(json.dumps(summary, indent=2) + '\n', encoding='utf-8')
    return 0 if len(results) == len(summary['required']) and all(r['passed'] for r in results) else 1


if __name__ == '__main__':
    raise SystemExit(main())
