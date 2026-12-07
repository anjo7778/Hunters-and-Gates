"""Preserve scoped refinement receipts with original source identities and byte hashes."""
from pathlib import Path
import argparse, datetime, gzip, hashlib, io, json, re, subprocess, tarfile
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--qualification', required=True)
parser.add_argument('--gate', action='append', default=[], help='label=/absolute/completed/archive')
parser.add_argument('--attempt', action='append', default=[], help='label=/absolute/failed/archive')
args = parser.parse_args()
repo = Path(__file__).resolve().parent.parent / 'hunters-monarchs'
target = repo / 'docs/verification/monarch-refinements-20261206'
if target.exists(): raise RuntimeError('Use a new evidence destination; never overwrite preserved receipts')
if subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=repo, text=True).strip() != args.qualification:
    raise RuntimeError('Qualification is not the current reviewed commit')

def digest(raw): return hashlib.sha256(raw).hexdigest()
def json_read(path):
    return json.loads(gzip.decompress(path.read_bytes()) if path.suffix == '.gz' else path.read_bytes())
def manifest(directory, stem):
    for suffix in ('.json.gz', '.json'):
        path = directory / (stem + suffix)
        if path.is_file(): return json_read(path)
    return None
def write(path, raw):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(raw)
    if path.read_bytes() != raw: raise RuntimeError('Archive write differs: ' + str(path))
def compress(raw):
    stream = io.BytesIO()
    with gzip.GzipFile(filename='', fileobj=stream, mode='wb', mtime=0) as output: output.write(raw)
    packed = stream.getvalue()
    if gzip.decompress(packed) != raw: raise RuntimeError('Compression is not lossless')
    return packed

def gradle_log_bytes(source):
    path = source / 'gradle.log'
    if path.is_file(): return path.read_bytes()
    compressed = source / 'gradle.log.gz'
    if compressed.is_file(): return gzip.decompress(compressed.read_bytes())
    return None

def task_evidence(source, task):
    raw = gradle_log_bytes(source)
    if raw is None: return {'path': task, 'status': 'UNOBSERVED'}
    pattern = re.compile(r'^> Task ' + re.escape(task) + r'(?: (UP-TO-DATE|FROM-CACHE|SKIPPED|NO-SOURCE|FAILED))?$')
    matches = [(number, line, match.group(1) or 'EXECUTED')
               for number, line in enumerate(raw.decode(errors='replace').splitlines(), 1)
               if (match := pattern.fullmatch(line))]
    result = {'path': task, 'status': 'UNOBSERVED', 'log_sha256': digest(raw)}
    if matches:
        number, line, status = matches[-1]
        result.update(status=status, log_line=number, log_text=line)
    return result

def report_counts(paths):
    cases = [case for path in paths for case in ET.parse(path).getroot().iter('testcase')]
    return {'file_count': len(paths), 'testcase_nodes': len(cases),
            **{tag + '_nodes': sum(len(case.findall(tag)) for case in cases)
               for tag in ('failure', 'error', 'skipped')}}

def reports_within_execution(paths, before, after):
    if not paths or not before or not after: return False
    start = datetime.datetime.fromisoformat(before['captured_utc'])
    end = datetime.datetime.fromisoformat(after['captured_utc'])
    for path in paths:
        stamps = [suite.get('timestamp') for suite in ET.parse(path).getroot().iter('testsuite')
                  if suite.get('timestamp')]
        if not stamps: return False
        if any(not start <= datetime.datetime.fromisoformat(stamp.replace('Z', '+00:00')) <= end
               for stamp in stamps): return False
    return True

def case_execution(source, paths, task, before, after, jvm=False):
    counts = report_counts(paths)
    evidence = task_evidence(source, task)
    performed = evidence['status'] in {'EXECUTED', 'FAILED'}
    fresh = performed and reports_within_execution(paths, before, after)
    reused = evidence['status'] in {'UP-TO-DATE', 'FROM-CACHE', 'SKIPPED', 'NO-SOURCE'}
    result = {'gradle_task': evidence, 'xml_reports': counts,
              'fresh_case_execution_confirmed': fresh,
              'executed_case_count': counts['testcase_nodes'] if fresh else (0 if reused or not paths else None),
              'case_execution_commit': before['head'] if fresh else None,
              'report_origin': {'execution_commit': before['head'] if fresh else None,
                                'relation': 'fresh_this_invocation' if fresh else 'unresolved'},
              'count_scope': 'Observed XML cases are not automatically fresh execution; unknown report origins remain null.'}
    metadata_path = source / 'test-execution.json'
    if jvm and metadata_path.is_file():
        metadata = json_read(metadata_path)
        if not before or metadata['build_execution_commit'] != before['head']:
            raise RuntimeError('JVM execution receipt names a different build commit: ' + str(source))
        recorded_task = metadata['gradle_task']
        if any(recorded_task.get(key) != evidence.get(key)
               for key in ('path', 'status', 'log_line', 'log_text', 'log_sha256')):
            raise RuntimeError('JVM execution receipt disagrees with the actual task log: ' + str(source))
        if metadata['junit_reports'] != counts:
            raise RuntimeError('JVM execution receipt disagrees with copied XML counts: ' + str(source))
        execution = metadata['fresh_jvm_execution']
        if execution['performed'] != fresh or execution['testcase_nodes'] != result['executed_case_count']:
            raise RuntimeError('JVM execution receipt disagrees with task/timestamp evidence: ' + str(source))
        if execution['source_commit'] != result['case_execution_commit']:
            raise RuntimeError('JVM execution receipt relabels report execution: ' + str(source))
        files = metadata['files']
        if set(files) != {path.name for path in paths}:
            raise RuntimeError('JVM execution receipt has a different report inventory: ' + str(source))
        for path in paths:
            if files[path.name]['sha256'] != digest(path.read_bytes()):
                raise RuntimeError('JVM report hash disagrees with execution receipt: ' + str(path))
        origin = metadata['report_origin']
        if origin['relation'] == 'byte_identical_to_compile49':
            original = Path(origin['receipt_path'])
            original_manifest = manifest(original, 'source-before')
            if not original_manifest or original_manifest['head'] != origin['execution_commit']:
                raise RuntimeError('Reused JVM report origin has no matching original source: ' + str(source))
            originals = {path.name: path for path in (original / 'junit').glob('TEST-*.xml')}
            if set(originals) != set(files):
                raise RuntimeError('Reused JVM reports have a different original inventory: ' + str(source))
            for name, original_path in originals.items():
                original_hash = digest(original_path.read_bytes())
                if (files[name]['sha256'] != original_hash or files[name]['compile49_sha256'] != original_hash
                        or files[name]['byte_identical_to_compile49'] is not True):
                    raise RuntimeError('Claimed reused JVM report differs from original: ' + name)
        elif origin['relation'] == 'fresh_this_invocation':
            if not fresh or origin['execution_commit'] != before['head']:
                raise RuntimeError('Fresh JVM origin contradicts actual execution: ' + str(source))
        elif origin['relation'] != 'unresolved':
            raise RuntimeError('Unknown JVM report-origin relation: ' + str(source))
        result['report_origin'] = origin
        result['execution_metadata'] = {'path': metadata_path.name, 'sha256': digest(metadata_path.read_bytes())}
    return result

def execution_classification(source, completed, summary, before, problems):
    if completed: return {'status': 'completed', 'basis': 'Original passing terminal summary and preserved execution inputs.'}
    space_path = source / 'filesystem-space-before.json'
    if (space_path.is_file() and before is None and gradle_log_bytes(source) is None
            and not any(source.glob('source-before*')) and not any(source.glob('source-after*'))):
        space = json_read(space_path)
        blocked = [name for name in ('workspace', 'output')
                   if isinstance(space.get(name + '_free_bytes'), int)
                   and isinstance(space.get(name + '_minimum_free_bytes'), int)
                   and space[name + '_free_bytes'] < space[name + '_minimum_free_bytes']]
        if (isinstance(space.get('free_bytes'), int) and isinstance(space.get('minimum_free_bytes'), int)
                and space['free_bytes'] < space['minimum_free_bytes']):
            blocked.append('recorded_path')
        if blocked and not (source / 'command.json').exists() and not (source / 'selection.json').exists():
            return {'status': 'not_started', 'stage': 'preflight', 'blocked_space_floors': blocked,
                    'basis': 'Recorded disk floor failed before command, source snapshot, or Gradle execution was recorded.'}
    termination_path = source / 'termination-summary.json'
    if termination_path.is_file():
        termination = json_read(termination_path)
        raw_log = gradle_log_bytes(source)
        log = raw_log.decode(errors='replace') if raw_log is not None else ''
        if (termination.get('no_fresh_xml') is True and termination.get('native_tests_executed') == 0
                and termination.get('native_failure') and termination['native_failure'] in log
                and task_evidence(source, ':runGameTestServer')['status'] == 'FAILED'
                and not (source / 'gametest-results.xml').exists()):
            return {'status': 'failed_before_discovery', 'stage': 'native_startup',
                    'basis': 'Original termination receipt and native startup error agree; no native cases executed.',
                    'termination_receipt': termination_path.name}
    if problems: return {'status': 'failed_tests', 'basis': 'Original XML contains recorded failure/error/skipped nodes.'}
    if summary and summary.get('passed') is False:
        return {'status': 'failed_validation' if summary.get('profile') == 'gallery' and summary.get('exit') == 0 else 'failed_execution',
                'basis': 'Original terminal summary records failure; no additional cause is inferred.'}
    return {'status': 'incomplete_or_unclassified', 'basis': 'No supported terminal execution classification is recorded.'}

records = []
for completed, entries in ((True, args.gate), (False, args.attempt)):
    for spec in entries:
        label, directory = spec.split('=', 1)
        if not label or any(c not in 'abcdefghijklmnopqrstuvwxyz0123456789-_' for c in label):
            raise RuntimeError('Unsafe evidence label')
        source = Path(directory).resolve()
        summary_path = source / 'summary.json'
        summary = json_read(summary_path) if summary_path.exists() else None
        before, after = manifest(source, 'source-before'), manifest(source, 'source-after')
        if completed:
            if not summary or summary.get('passed') is not True or summary.get('exit') != 0:
                raise RuntimeError('Completed gate is not a recorded pass: ' + label)
            if not before or not after or before['files'] != after['files'] or before['validation_files'] != after['validation_files']:
                raise RuntimeError('Execution inputs changed or are missing: ' + label)
        elif summary and summary.get('passed') is True:
            raise RuntimeError('Passing result cannot be filed as a failed attempt: ' + label)
        destination = target / ('gates' if completed else 'attempts') / label
        inventory = []
        for path in sorted(source.rglob('*')):
            if not path.is_file() or path.is_symlink(): continue
            relative = path.relative_to(source)
            if relative.parts[0] in {'artifacts', 'junit'}: continue
            if path.suffix not in {'.json', '.xml', '.log', '.jsonl', '.gradle', '.patch', '.gz', '.png', '.txt'}: continue
            raw = path.read_bytes()
            original = {'source_path': str(path), 'original_bytes': len(raw), 'original_sha256': digest(raw)}
            packed = raw
            if path.suffix in {'.log', '.jsonl'} or path.name in {'source-before.json', 'source-after.json'}:
                packed = compress(raw)
                relative = Path(str(relative) + '.gz')
                original['encoding'] = 'lossless-gzip'
            else: original['encoding'] = 'original'
            write(destination / relative, packed)
            inventory.append(original | {'path': str(relative), 'bytes': len(packed), 'sha256': digest(packed)})
        reports = sorted((source / 'junit').glob('TEST-*.xml'))
        native = source / 'gametest-results.xml'
        all_reports = reports + ([native] if native.exists() else [])
        cases = [case for path in all_reports for case in ET.parse(path).getroot().iter('testcase')]
        problems = [{'name': case.get('name'), 'kind': child.tag, 'message': child.get('message', '')}
                    for case in cases for child in case if child.tag in {'failure', 'error', 'skipped'}]
        if completed and problems: raise RuntimeError('XML has failures/errors/skips: ' + label)
        if completed and summary.get('profile') != 'gallery' and not cases:
            raise RuntimeError('Completed non-gallery gate has no XML cases: ' + label)
        if completed and summary.get('jvm_tests') is not None and summary['jvm_tests'] != report_counts(reports)['testcase_nodes']:
            raise RuntimeError('JVM summary differs from observed XML count: ' + label)
        if completed and summary.get('count') is not None and summary['count'] != report_counts([native] if native.exists() else [])['testcase_nodes']:
            raise RuntimeError('Native summary differs from observed XML count: ' + label)
        if completed and native.exists() and (source / 'selection.json').exists():
            selected = json_read(source / 'selection.json').get('names')
            observed = [case.get('name') for case in ET.parse(native).getroot().iter('testcase')]
            if selected is not None and (len(selected) != len(observed) or set(selected) != set(observed)):
                raise RuntimeError('Native XML does not match the exact selected cases: ' + label)
        executions = {'jvm': case_execution(source, reports, ':test', before, after, jvm=True),
                      'native': case_execution(source, [native] if native.exists() else [], ':runGameTestServer', before, after)}
        executed_counts = [item['executed_case_count'] for item in executions.values()]
        if reports:
            stream = io.BytesIO(); xml_inventory = []
            with tarfile.open(fileobj=stream, mode='w') as archive:
                for path in reports:
                    raw = path.read_bytes()
                    info = tarfile.TarInfo(path.name); info.size = len(raw); info.mode = 0o644; info.mtime = 0
                    archive.addfile(info, io.BytesIO(raw))
                    xml_inventory.append({'path': path.name, 'bytes': len(raw), 'sha256': digest(raw)})
            packed = compress(stream.getvalue())
            with tarfile.open(fileobj=io.BytesIO(packed), mode='r:gz') as archive:
                for row in xml_inventory:
                    raw = archive.extractfile(row['path']).read()
                    if len(raw) != row['bytes'] or digest(raw) != row['sha256']: raise RuntimeError('XML archive mismatch')
            write(destination / 'junit.tar.gz', packed)
            write(destination / 'junit-index.json', (json.dumps(xml_inventory, indent=2) + '\n').encode())
            inventory.append({'path': 'junit.tar.gz', 'bytes': len(packed), 'sha256': digest(packed),
                              'encoding': 'lossless-tar-gzip', 'original_files': len(xml_inventory), 'all_xml_bytes_verified': True})
        commit = before['head'] if before else None
        delta = subprocess.check_output(['git', 'diff', '--name-only', commit, args.qualification], cwd=repo, text=True).splitlines() if commit else None
        record = {'label': label, 'passed': completed, 'original_archive': str(source), 'execution_commit': commit,
                  'execution_commit_scope': 'Archive invocation identity only; reused XML report origins are recorded separately.',
                  'execution_classification': execution_classification(source, completed, summary, before, problems),
                  'qualification_commit': args.qualification, 'qualification_changed_files': delta,
                  'source_digest': before['source_digest'] if before else None,
                  'validation_digest': before['validation_digest'] if before else None,
                  'xml_cases': len(cases), 'xml_case_count_scope': 'Observed preserved reports, not a fresh-execution count.',
                  'xml_reports_present': bool(all_reports), 'xml_report_count': len(all_reports),
                  'actually_executed_xml_cases': sum(executed_counts) if all(count is not None for count in executed_counts) else None,
                  'case_execution': executions, 'xml_problems': problems, 'files': inventory}
        write(destination / 'archive-index.json', (json.dumps(record, indent=2) + '\n').encode())
        records.append(record | {'directory': str(destination.relative_to(target))})
write(target / 'completed-gates.json', (json.dumps({'schema_version': 2,
    'packaged_utc': datetime.datetime.now(datetime.UTC).isoformat(), 'qualification_commit': args.qualification,
    'records': records, 'scope': 'Original executions retain their exact commits. XML presence is distinct from fresh execution; reused reports are not additional tests. Failed, unclassified and preflight-only attempts are excluded from passing totals. JARs remain separate artifacts.'}, indent=2) + '\n').encode())
print(json.dumps({'destination': str(target), 'gates': sum(r['passed'] for r in records),
                  'attempts': sum(not r['passed'] for r in records)}, indent=2))
