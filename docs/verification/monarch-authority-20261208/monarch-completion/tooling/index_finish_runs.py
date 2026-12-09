"""Inventory retained originals. This is not a substitute for a source-specific acceptance verifier."""
import hashlib,json
from pathlib import Path
import xml.etree.ElementTree as ET
results=[]
for folder in sorted(Path('work').glob('finish-*')):
    launchfile=folder/'launch.json'
    if not launchfile.is_file():continue
    launch=json.loads(launchfile.read_text());report=folder/'native/gametest-results.xml'
    row=dict(run=folder.name,source=launch.get('source'),gradle_exit=launch.get('exit_code'),
             finished=launch.get('finished'),marker_freshness=launch.get('fresh_native_outputs'),
             verification_error=launch.get('verification_error'),native_cases=0,failed_cases=0,
             scope='retained run inventory only')
    if report.is_file():
        data=report.read_bytes();root=ET.fromstring(data);cases=list(root.iter('testcase'))
        row.update(native_cases=len(cases),failed_cases=sum(bool(list(c.iter('failure'))+list(c.iter('error'))+list(c.iter('skipped'))) for c in cases),
                   native_xml_sha256=hashlib.sha256(data).hexdigest(),native_case_names=[c.get('name') for c in cases])
    review=folder/'independent-launch-review.json'
    if review.is_file():row['independent_launch_review']=json.loads(review.read_text())['status']
    row['status']=('interrupted_unaccepted' if launch.get('interrupted') else 'unfinished_launch_record' if row['finished'] is None else 'failed' if row['gradle_exit']!=0 or row['verification_error']
                   or row['failed_cases'] or review.is_file() else 'executed')
    for audit in (folder/'independent-audit.json',folder/'independent-audit/result.json'):
        if audit.is_file():
            value=json.loads(audit.read_text());row['independent_audit']=dict(path=audit.as_posix(),status=value.get('status'),scope=value.get('scope'))
    results.append(row)
Path('work/finish-run-index.json').write_text(json.dumps(dict(scope='retained diagnostic inventory; no new acceptance claim',runs=results),indent=2)+'\n',encoding='utf-8')
print(json.dumps(dict(runs=len(results),failed=sum(r['status']=='failed' for r in results),unfinished_launch_records=[r['run'] for r in results if r['status']=='unfinished_launch_record'])))
