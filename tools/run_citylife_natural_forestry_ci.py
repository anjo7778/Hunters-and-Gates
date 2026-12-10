"""Observe one fresh ordinary native forestry lifecycle at unchanged vanilla rates.

Uses the original prepared source/class/runtime/argument hashes. Never retries,
resets a world, changes random ticks, advances time or invokes a tree grower.
"""
from pathlib import Path
import argparse, datetime, json, os, shutil, subprocess, time, uuid
from run_citylife_casualty_restart_ci import sha, require, owned


def verify_inputs(repo, prepared, manifest):
    compiled = Path(manifest['compiled_root']).resolve()
    require(compiled == prepared.parent, 'Original compiled owner mismatch')
    require(manifest['purpose'] == 'municipal_physical_continuity_restart_v1'
            and manifest['runtime_profile'] == 'pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz',
            'Exact prepared native profile required')
    require(any(k.endswith('/NativeSocietyForestryNaturalDedicatedGameTests.class')
                for k in manifest['compiled_files']), 'Natural observer was not compiled')
    for group, root in [('source_files', repo), ('compiled_files', compiled)]:
        for relative, digest in manifest[group].items():
            require(sha(owned(root, relative)) == digest, 'Immutable input changed: ' + relative)
    for mod in manifest['runtime_mods']:
        require(sha(owned(repo/'addon/.runtime-libs', mod['name'])) == mod['sha256'],
                'Pinned native runtime changed')
    launch = manifest['launch']
    vm, program = Path(launch['vm_file']).resolve(), Path(launch['program_file']).resolve()
    require(vm.parent == compiled/'moddev' and program.parent == compiled/'moddev',
            'Arguments escaped prepared owner')
    require(set(launch['argument_files_sha256']) == {str(vm), str(program)}, 'Argument authority mismatch')
    for name, digest in launch['argument_files_sha256'].items():
        require(sha(Path(name)) == digest, 'Prepared argument changed')
    require('-Dhuntersgates.developmentRestart=true' in vm.read_text()
            and 'neoforge.gameTestServer' not in vm.read_text()
            and 'forgeserverdev' in program.read_text(), 'Ordinary dedicated native Main required')
    return compiled, vm, program


def accepted(native, lifecycle, pid):
    require(native.get('pid') == pid and native.get('status') == 'passed'
            and native.get('native_stop_returned') is True
            and native.get('natural_native_test_passed') is True, 'No actual normal native acceptance')
    require(native.get('world_seed') == 606 and native.get('tick_rate') == 20 and native.get('random_tick_speed') == 3
            and native.get('daylight_cycle') is True and native.get('weather_cycle') is True,
            'Original vanilla rates/rules changed')
    require(lifecycle.get('passed') is True and lifecycle.get('natural_growth') is True
            and lifecycle.get('work_limit') == 8000, 'Original natural lifecycle absent')
    start, end = lifecycle['work_started'], lifecycle['finished_tick']
    require(start >= 0 and 0 <= end-start < 8000, 'Original work budget changed')
    require(lifecycle['actual_firm_with_wages_stock'] == lifecycle['baseline_firm_with_wages_stock']+1
            and lifecycle['actual_sales'] == lifecycle['baseline_sales']
            and lifecycle.get('market_problem') is None, 'Original fee/market boundary failed')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--case', type=Path, required=True)
    parser.add_argument('--prepared', type=Path)
    args = parser.parse_args()
    repo = Path(__file__).resolve().parent.parent
    prepared = (args.prepared or repo/'addon/build/municipal-conduit-restart').resolve()
    manifest_path = prepared/'prepared-source.json'
    manifest = json.loads(manifest_path.read_text())
    compiled, vm, program = verify_inputs(repo, prepared, manifest)
    case = args.case.resolve()
    require(case.name.startswith('completion-') and all(c.isalnum() or c == '-' for c in case.name), 'Explicit owned case required')
    require(case != repo and not repo.is_relative_to(case) and not case.is_relative_to(compiled), 'Case overlaps source/build')
    require(not case.exists(), 'Never reset/retry an existing native world')
    case.parent.mkdir(parents=True, exist_ok=True)
    require(shutil.disk_usage(case.parent).free >= 4*1024**3, 'Unchanged4GiB native launch reserve required')
    shutil.copytree(prepared/'template', case)
    (case/'natural-forestry.marker').write_text(str(uuid.uuid4())+'\n')
    shutil.copyfile(manifest_path, case/'prepared-source.json')
    cp = case/'launch-classpath.txt'
    cp.write_text('-cp\n"'+os.pathsep.join(manifest['launch']['classpath']).replace('\\','\\\\').replace('"','\\"')+'"\n')
    java = Path(os.environ['JAVA_HOME'])/'bin'/('java.exe' if os.name == 'nt' else 'java')
    require(java.is_file(), 'Java21 unavailable')
    command = [str(java), '-Xmx3G', '-Xms128m', '-XX:MaxDirectMemorySize=256m', '@'+str(cp), '@'+str(vm),
               *manifest['launch']['jvm_provider_arguments'], '-Dhuntersgates.municipalForestryNatural=true',
               '-Dhuntersgates.municipalRoadCasualtyRestart=false', '-Dhuntersgates.municipalRoadWorkRestart=false',
               '-Dhuntersgates.municipalConduitRestart=false', manifest['launch']['main_class'], '@'+str(program)]
    env = os.environ.copy()
    env['MOD_CLASSES'] = manifest['launch']['mod_classes']
    temporary = case/'temporary'; temporary.mkdir()
    env['TEMP'] = env['TMP'] = str(temporary)
    env['JAVA_TOOL_OPTIONS'] = '-XX:ActiveProcessorCount=2 -Xms128m -Djava.io.tmpdir='+str(temporary)
    record = {'source': subprocess.check_output(['git','rev-parse','HEAD'], cwd=repo, text=True).strip(),
              'host_sha256': sha(Path(__file__)), 'prepared_sha256': sha(manifest_path),
              'started_utc': datetime.datetime.now(datetime.timezone.utc).isoformat(), 'command': command,
              'scope': 'One actual ordinary native natural-growth/bench lifecycle; not full Citylife acceptance'}
    started = time.monotonic(); samples = []; stopped = None
    with (case/'process.log').open('wb') as log:
        child = subprocess.Popen(command, cwd=case, env=env, stdout=log, stderr=subprocess.STDOUT)
        record['pid'] = child.pid
        try:
            while child.poll() is None:
                free = shutil.disk_usage(case).free
                samples.append({'elapsed_seconds': time.monotonic()-started, 'disk_free': free})
                if free < 1024**3 or time.monotonic()-started > 80*60:
                    stopped = 'disk_reserve' if free < 1024**3 else '80minute_host_bound'
                    child.terminate(); break
                try: child.wait(timeout=5)
                except subprocess.TimeoutExpired: pass
            child.wait(timeout=30)
        finally:
            if child.poll() is None: child.terminate(); child.wait(timeout=30)
            record.update(exit_code=child.returncode, stopped_for_resource=stopped,
                          resource_samples=samples, finished_utc=datetime.datetime.now(datetime.timezone.utc).isoformat())
            (case/'process.json').write_text(json.dumps(record, indent=2)+'\n')
    require(child.returncode == 0 and stopped is None, 'Native test failed; preserve world/logs')
    verify_inputs(repo, prepared, manifest)
    require(sha(manifest_path) == record['prepared_sha256'], 'Prepared manifest changed')
    accepted(json.loads((case/'natural-forestry-result.json').read_text()),
             json.loads((case/'road-custody-evidence/native-natural-forestry-bench.json').read_text()), child.pid)
    record.update(source_unchanged=True, native_acceptance=True)
    (case/'process.json').write_text(json.dumps(record, indent=2)+'\n')
    print(json.dumps({'passed': True, 'source': record['source'], 'pid': child.pid, 'native_normal_stop': True}))


if __name__ == '__main__':
    main()
