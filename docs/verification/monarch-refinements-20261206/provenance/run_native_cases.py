"""Run exact annotation-based native cases and retain/validate their real XML receipt.

Examples:
  python run_native_cases.py NativeSocietyMonarchCombatGameTests MonarchVesselSelectionGameTests
  python run_native_cases.py --name huntersgates:family_player_ice --name huntersgates:family_npc_ice

This is a local checkpoint helper. It never edits a test, resets a world, or treats Gradle exit alone as proof.
"""
from pathlib import Path
import argparse, datetime, json, os, re, shutil, subprocess, sys, time
import xml.etree.ElementTree as ET
from source_checkpoint import capture,changes
from local_output_paths import ADDON_BUILD, paths as output_paths, prepare_output_root, preflight

cache = Path(__file__).resolve().parent
repo = cache.parent / 'hunters-monarchs'
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('holders', nargs='*', help='Simple names of @GameTestHolder source classes')
parser.add_argument('--name', action='append', default=[], help='Exact generated TestFunction testName')
parser.add_argument('--without-society', action='store_true')
parser.add_argument('--label', default='selected-native')
parser.add_argument('--units',action='store_true',help='Run JVM unit tests before the selected real native cases')
parser.add_argument('--compile-client',action='store_true',help='Compile the actual client fixtures in the same Gradle invocation')
args = parser.parse_args()
if not re.fullmatch(r'[a-zA-Z0-9_-]+', args.label):
    parser.error('label must be letters, digits, underscores or hyphens')
names = list(args.name)
for holder in args.holders:
    if not re.fullmatch(r'[A-Za-z0-9_]+', holder):
        parser.error('holder must be a simple class name')
    paths = list((repo/'addon/src/gameTest/java').rglob(holder+'.java'))
    if len(paths) != 1:
        parser.error(f'Expected exactly one source for {holder}, found {len(paths)}')
    source = paths[0].read_text()
    prefix = not re.search(r'@PrefixGameTestTemplate\(\s*(?:value\s*=\s*)?false\s*\)', source)
    methods = re.findall(r'@GameTest\s*\([^)]*\)\s*public\s+static\s+void\s+(\w+)\s*\(', source)
    if not methods:
        parser.error(f'No annotation cases in {holder}; generated names must be supplied with --name')
    names.extend((holder.lower()+'.' if prefix else '')+m.lower() for m in methods)
if not names or len(names) != len(set(names)):
    parser.error('Provide at least one unique exact test name')
if any(not re.fullmatch(r'[a-zA-Z0-9_.:-]+', name) for name in names):
    parser.error('Unsupported character in a native test name')
pattern = '^('+'|'.join(name.replace('.', '[.]') for name in names)+')$'
if len(pattern) > 4096:
    parser.error('Exact selector exceeds the existing 4096-character native bound; split this group')
stamp = datetime.datetime.now(datetime.UTC).strftime('%Y%m%dT%H%M%S')
evidence = prepare_output_root() / f'{args.label}-{stamp}'
evidence.mkdir(exist_ok=False)
preflight(evidence)
arguments = ['python', str(cache/'run_gradle.py'), '-PfullPackRuntime=true', '-PgameTestFilter='+pattern]
if args.without_society:
    arguments.append('-PwithoutSociety=true')
if args.units:arguments.append(':test')
if args.compile_client:arguments.append(':compileClientTestJava')
arguments.append(':runGameTestServer')
(evidence/'selection.json').write_text(json.dumps({'names':names,'regex':pattern,'arguments':arguments},indent=2)+'\n')
before=capture();(evidence/'source-before.json').write_text(json.dumps(before,indent=2)+'\n')
(evidence/'working-tree.patch').write_bytes(subprocess.check_output(
    ['git','diff','--binary','HEAD','--','addon','powers','tools','tests'],cwd=repo))
print(f'Running {len(names)} exact cases; evidence {evidence}', flush=True)
runtime_limits={}
if os.environ.get('HG_NATIVE_HEAP_MIB'):
    runtime_limits={name:os.environ.get(name,default) for name,default in
                    [('HG_NATIVE_HEAP_MIB','3072'),('HG_GRADLE_HEAP_MIB','768'),
                     ('HG_NATIVE_PROCESSORS','2'),('HG_GRADLE_WORKERS','2')]}
    os.environ['HG_NATIVE_GC_LOG']=str(evidence/'native-gc.log')
    (evidence/'runtime-settings.json').write_text(json.dumps({'requested_limits':runtime_limits,
        'scope':'Invocation-only resource limits; original native selectors and test guards are unchanged.'},indent=2)+'\n')
launched_ns=time.time_ns()
with (evidence/'gradle.log').open('w') as log:
    result = subprocess.call(arguments, stdout=log, stderr=subprocess.STDOUT)
world = ADDON_BUILD/('gametest-without-society' if args.without_society else 'gametest-world')
stale=[]
for item in ['gametest-results.xml', 'logs/latest.log', 'family-evidence.json']:
    source = world/item
    if source.exists() and source.stat().st_mtime_ns>=launched_ns:
        shutil.copy2(source, evidence/source.name)
    elif source.exists():stale.append(item)
xml = evidence/'gametest-results.xml'
summary = {'exit':result,'expected_count':len(names),'evidence':str(evidence),'excluded_stale_files':stale,'output_paths':output_paths()}
if runtime_limits:summary['runtime_limits']=runtime_limits
after=capture();(evidence/'source-after.json').write_text(json.dumps(after,indent=2)+'\n')
summary.update(source_digest=before['source_digest'],source_files=len(before['files']),
               source_stable=before['source_digest']==after['source_digest'],source_changes=changes(before,after))
if xml.exists():
    cases = list(ET.parse(xml).getroot().iter('testcase'))
    actual = {c.get('name') for c in cases}
    summary.update(count=len(cases), missing=sorted(set(names)-actual), unexpected=sorted(actual-set(names)),
                   failures=[{'name':c.get('name'),'kind':bad.tag,'message':bad.get('message','')}
                             for c in cases for bad in c if bad.tag in {'failure','error','skipped'}])
    summary['passed'] = result == 0 and len(cases) == len(names) and not summary['missing'] and not summary['unexpected'] and not summary['failures']
else:
    summary.update(passed=False, error='No native XML: process startup/crash is not a passing test run')
(evidence/'summary.json').write_text(json.dumps(summary,indent=2)+'\n')
print(json.dumps(summary,indent=2), flush=True)
sys.exit(0 if summary['passed'] else 1)
