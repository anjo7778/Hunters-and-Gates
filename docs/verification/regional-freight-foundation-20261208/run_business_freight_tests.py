#!/usr/bin/env python3
"""Original Java domain and NBT codec tests with actual mapped Minecraft classes.

This does not compile the full addon or qualify NeoForge/native gameplay.
No project sources or dependencies are replaced with test doubles.
"""
from pathlib import Path
import argparse
import hashlib
import json
import subprocess
import time
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument('--repo', required=True, type=Path)
parser.add_argument('--name', required=True)
parser.add_argument('--revision', help='Read exact committed source objects instead of the working tree')
parser.add_argument('--runtime', type=Path, help='Validation runtime containing original pinned dependencies')
args = parser.parse_args()
if not args.name or any(c not in 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_' for c in args.name):
    parser.error('A safe run name is required')
repo = args.repo.resolve()
runtime = args.runtime.resolve() if args.runtime else Path(__file__).resolve().parent
revision = subprocess.check_output(['git', 'rev-parse', args.revision + '^{commit}'], cwd=repo, text=True).strip() if args.revision else None
revision_paths = set(subprocess.check_output(['git', 'ls-tree', '-r', '--name-only', revision], cwd=repo, text=True).splitlines()) if revision else None
def read_source(relative):
    return subprocess.check_output(['git', 'show', revision + ':' + str(relative)], cwd=repo) if revision else (repo / relative).read_bytes()
native = runtime.parent / 'native-runtime'
mapped = native / 'gradle-home/caches/neoformruntime/intermediate_results/rename_07ad7369474177a0ebce35ed6fc45147848ed748_output.jar'
assert hashlib.sha256(mapped.read_bytes()).hexdigest() == 'bc811b3368ca4e056672ab7425682247a68ab72210f14b0ba68b91eeae040ce3'
libraries = native / 'source-6d4a2fa/addon/build/tmp/neoformruntime/20261208-174243_decompile/libraries.txt'
junit = runtime / 'libs/junit-platform-console-standalone-1.11.4.jar'
dependencies = [mapped, junit] + [Path(s.removeprefix('-e=')) for s in libraries.read_text().splitlines() if s]
for dependency in json.loads((runtime / 'libs/dependencies.json').read_text()):
    assert hashlib.sha256((runtime / 'libs' / dependency['name']).read_bytes()).hexdigest() == dependency['sha256']
run = runtime / args.name
run.mkdir(exist_ok=False)
(run / 'classes').mkdir(); (run / 'reports').mkdir()
if revision:
    paths = [repo / path for path in sorted(revision_paths) if path.endswith('.java') and
             any(path.startswith(prefix) and '/' not in path[len(prefix):] for prefix in
                 ['addon/src/main/java/com/huntersandgates/food/economy/', 'addon/src/test/java/com/huntersandgates/food/economy/'])]
else:
    paths = sorted(repo.glob('addon/src/main/java/com/huntersandgates/food/economy/*.java'))
    paths += sorted(repo.glob('addon/src/test/java/com/huntersandgates/food/economy/*.java'))
required = [
    'addon/src/main/java/com/huntersandgates/citylife/CityLifeState.java',
    'addon/src/main/java/com/huntersandgates/citylife/CityLifeCodec.java',
    'addon/src/main/java/com/huntersandgates/transport/service/TransportState.java',
    'addon/src/main/java/com/huntersandgates/transport/service/TransportCodec.java',
    'addon/src/main/java/com/huntersandgates/transport/service/MedicalPickup.java',
    'addon/src/main/java/com/huntersandgates/transport/service/BusinessFreightManifest.java',
    'addon/src/main/java/com/huntersandgates/transport/service/FoodFreightBooking.java',
    'addon/src/main/java/com/huntersandgates/transport/service/TransportPaymentSettlement.java',
    'addon/src/test/java/com/huntersandgates/citylife/CityLifeStateTest.java',
    'addon/src/test/java/com/huntersandgates/citylife/CityLifeBusinessAccountTest.java',
    'addon/src/test/java/com/huntersandgates/transport/service/FoodFreightBookingTest.java',
    'addon/src/test/java/com/huntersandgates/transport/service/TransportStateTest.java',
    'addon/src/test/java/com/huntersandgates/transport/service/TransportPaymentSettlementTest.java',
]
paths += [repo / path for path in required]
for path in [
    'addon/src/main/java/com/huntersandgates/citylife/FiniteGoodsSupplyCoordinator.java',
    'addon/src/test/java/com/huntersandgates/citylife/FiniteGoodsSupplyTest.java',
]:
    present = path in revision_paths if revision else (repo / path).exists()
    if present: paths.append(repo / path)
manifest = {
    'parent_commit': subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=repo, text=True).strip(),
    'source_revision': revision or 'working-tree',
    'scope': 'Original Java domain and original TransportCodec/NbtIo with real vanilla mapped Minecraft 1.21.1 bytecode; not full NeoForge addon/native gameplay proof',
    'dependencies': [{'path': str(p), 'sha256': hashlib.sha256(p.read_bytes()).hexdigest()} for p in dependencies],
    'files': [],
    'integration_sources_not_compiled': [],
}
for path in paths:
    relative = path.relative_to(repo); data = read_source(relative); target = run / 'source' / relative
    target.parent.mkdir(parents=True, exist_ok=True); target.write_bytes(data)
    manifest['files'].append({'path': str(relative), 'sha256': hashlib.sha256(data).hexdigest()})
for relative in ['addon/src/main/java/com/huntersandgates/transport/service/TransportService.java',
                 'addon/src/main/java/com/huntersandgates/citylife/CityLifeService.java']:
    manifest['integration_sources_not_compiled'].append({'path': relative, 'sha256': hashlib.sha256(read_source(relative)).hexdigest()})
(run / 'manifest.json').write_text(json.dumps(manifest, indent=2) + '\n')
classpath = ':'.join(str(p) for p in dependencies)
compile_command = ['java', '-Xmx512m', '-m', 'jdk.compiler/com.sun.tools.javac.Main', '-source', '21', '-target', '21',
                   '-cp', classpath, '-d', str(run / 'classes')] + [str(run / 'source' / p.relative_to(repo)) for p in paths]
test_command = ['java', '-Xmx512m', '-jar', str(junit), 'execute', '--class-path', str(run / 'classes') + ':' + classpath,
                '--scan-class-path', '--include-package', 'com.huntersandgates', '--fail-if-no-tests', '--reports-dir', str(run / 'reports'),
                '--details', 'summary', '--disable-ansi-colors']
summary = {'scope': manifest['scope'], 'runs': {}}
for stage, command in [('compile', compile_command), ('test', test_command)]:
    (run / (stage + '-command.json')).write_text(json.dumps(command, indent=2) + '\n')
for stage, command in [('compile', compile_command), ('test', test_command)]:
    started = time.monotonic(); result = subprocess.run(command, text=True, capture_output=True)
    (run / (stage + '.log')).write_text(result.stdout + result.stderr)
    summary['runs'][stage] = {'exit_code': result.returncode, 'seconds': round(time.monotonic() - started, 3)}
    print(stage + ': ' + str(result.returncode)); print(result.stdout + result.stderr)
    if result.returncode: break
summary['totals'] = {field: 0 for field in ['tests', 'failures', 'errors', 'skipped']}
for path in (run / 'reports').glob('*.xml'):
    root = ET.parse(path).getroot()
    for field in summary['totals']: summary['totals'][field] += int(root.attrib.get(field, 0))
(run / 'summary.json').write_text(json.dumps(summary, indent=2) + '\n')
print(json.dumps(summary, indent=2))
raise SystemExit(result.returncode)
