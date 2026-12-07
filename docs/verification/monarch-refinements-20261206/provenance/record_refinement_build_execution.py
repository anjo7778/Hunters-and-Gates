"""Record actual final-build task execution, reused JVM provenance and production JAR contents."""
from pathlib import Path
import argparse
import datetime
import gzip
import hashlib
import json
import re
import zipfile
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('archive', type=Path)
parser.add_argument('--origin', type=Path, default=Path('/tmp/hunters-monarchs-verification-20261206/frost-iron-compile-49-20261207T000415'))
args = parser.parse_args()
archive = args.archive.resolve()
origin = args.origin.resolve()
repo = Path(__file__).resolve().parent.parent / 'hunters-monarchs'

def sha(raw):
    return hashlib.sha256(raw).hexdigest()

def read(path):
    raw = path.read_bytes()
    return json.loads(gzip.decompress(raw) if path.suffix == '.gz' else raw)

def manifest(root, stem):
    for suffix in ('.json.gz', '.json'):
        path = root / (stem + suffix)
        if path.is_file():
            return read(path)
    raise RuntimeError('Missing execution source manifest: ' + str(root / stem))

def write(name, value):
    path = archive / name
    if path.exists():
        raise RuntimeError('Refusing to overwrite an existing receipt: ' + str(path))
    path.write_text(json.dumps(value, indent=2) + '\n')

before, after = manifest(archive, 'source-before'), manifest(archive, 'source-after')
summary = read(archive / 'summary.json')
assert summary['profile'] == 'build' and summary['passed'] is True and summary['exit'] == 0
assert summary['actual_head'] == before['head'] == after['head']
assert before['source_digest'] == after['source_digest']
assert before['validation_digest'] == after['validation_digest']
log = (archive / 'gradle.log').read_bytes()
log_lines = log.decode(errors='replace').splitlines()

def task(path):
    pattern = re.compile(r'^> Task ' + re.escape(path) + r'(?: (UP-TO-DATE|FROM-CACHE|SKIPPED|NO-SOURCE|FAILED))?$')
    rows = [(number, line, match.group(1) or 'EXECUTED')
            for number, line in enumerate(log_lines, 1)
            if (match := pattern.fullmatch(line))]
    if len(rows) != 1:
        raise RuntimeError('Expected one exact Gradle task row for ' + path)
    number, line, status = rows[0]
    return dict(path=path, status=status, log_line=number, log_text=line, log_sha256=sha(log))

paths = sorted((archive / 'junit').glob('TEST-*.xml'))
assert paths
cases = [case for path in paths for case in ET.parse(path).getroot().iter('testcase')]
counts = dict(file_count=len(paths), testcase_nodes=len(cases),
              **{tag + '_nodes': sum(len(case.findall(tag)) for case in cases)
                 for tag in ('failure', 'error', 'skipped')})
assert counts['testcase_nodes'] == summary['jvm_tests']
assert not any(counts[key] for key in ('failure_nodes', 'error_nodes', 'skipped_nodes'))
execution = task(':test')
start = datetime.datetime.fromisoformat(before['captured_utc'])
end = datetime.datetime.fromisoformat(after['captured_utc'])
stamps = []
for path in paths:
    values = [suite.get('timestamp') for suite in ET.parse(path).getroot().iter('testsuite') if suite.get('timestamp')]
    assert values, path
    stamps.extend(datetime.datetime.fromisoformat(value.replace('Z', '+00:00')) for value in values)
fresh = execution['status'] == 'EXECUTED' and all(start <= value <= end for value in stamps)
if execution['status'] == 'EXECUTED' and not fresh:
    raise RuntimeError('Executed task lacks fully fresh XML timestamps; do not infer a new test total')
if execution['status'] not in ('EXECUTED', 'UP-TO-DATE', 'FROM-CACHE', 'SKIPPED', 'NO-SOURCE'):
    raise RuntimeError('Unacceptable final test task status: ' + execution['status'])
originals = {path.name: path for path in (origin / 'junit').glob('TEST-*.xml')}
files = {}
for path in paths:
    value = sha(path.read_bytes())
    original_hash = sha(originals[path.name].read_bytes()) if path.name in originals else None
    files[path.name] = dict(sha256=value, compile49_sha256=original_hash,
                            byte_identical_to_compile49=value == original_hash)
identical = set(originals) == set(files) and all(row['byte_identical_to_compile49'] for row in files.values())
if fresh:
    report_origin = dict(execution_commit=before['head'], receipt_path=str(archive), relation='fresh_this_invocation')
elif identical:
    report_origin = dict(execution_commit=manifest(origin, 'source-before')['head'],
                         receipt_path=str(origin), relation='byte_identical_to_compile49')
else:
    raise RuntimeError('Reused XML differs from its known original; source attribution requires investigation')
write('test-execution.json', dict(schema=1, build_execution_commit=before['head'], gradle_task=execution,
      junit_reports=counts, fresh_jvm_execution=dict(performed=fresh, testcase_nodes=len(cases) if fresh else 0,
      source_commit=before['head'] if fresh else None), report_origin=report_origin, files=files,
      no_aggregate_duplicate_count=True))

production = [row for row in summary['artifacts'] if row['name'].startswith('huntersgates-')
              and not row['name'].endswith(('-sources.jar', '-javadoc.jar'))]
assert len(production) == 1, production
record = production[0]
jar = archive / 'artifacts' / record['name']
raw = jar.read_bytes()
assert len(raw) == record['size'] and sha(raw) == record['sha256']
required = [
    'com/huntersandgates/entity/FrostConstructEntity.class',
    'com/huntersandgates/client/FrostConstructRenderer.class',
    'com/huntersandgates/monarch/MonarchFrostDevelopment.class',
    'com/huntersandgates/monarch/MonarchIronDevelopment.class',
]
catalog_path = 'data/huntersgates/powers/catalog.json'
with zipfile.ZipFile(jar) as package:
    names = set(package.namelist())
    assert all(name in names for name in required)
    classes = {name: dict(size=len(package.read(name)), sha256=sha(package.read(name))) for name in required}
    catalog_raw = package.read(catalog_path)
    assert catalog_raw == (repo / 'addon/src/main/resources' / catalog_path).read_bytes()
    catalog = json.loads(catalog_raw)
    monarchs = sorted(row['id'] for row in catalog['abilities'] if row['id'].startswith('monarch_'))
    assert (len(catalog['families']), len(catalog['abilities']), len(monarchs)) == (74, 343, 21)
    forbidden = sorted(name for name in names if name.startswith('com/huntersandgates/test/')
                       or '/clienttest/' in name or '/gametest/' in name)
    assert not forbidden, forbidden
write('artifact-inspection.json', dict(schema=1, execution_commit=before['head'], source_digest=before['source_digest'],
      validation_digest=before['validation_digest'], artifact=dict(path=str(jar), **record), jar_task=task(':jar'),
      required_production_classes=classes, catalog=dict(path=catalog_path, sha256=sha(catalog_raw), families=74,
      abilities=343, monarch_techniques=21, monarch_ability_ids=monarchs, byte_identical_to_checked_source=True),
      test_fixture_paths_present=forbidden, test_fixture_paths_absent=True,
      scope='ZIP content inspection of the exact emitted development artifact; not installed-pack or release acceptance.'))
print(json.dumps(dict(test_status=execution['status'], observed_jvm_cases=len(cases), fresh_jvm_cases=len(cases) if fresh else 0,
                      report_origin=report_origin, artifact=record, jar_status=task(':jar')['status']), indent=2))
