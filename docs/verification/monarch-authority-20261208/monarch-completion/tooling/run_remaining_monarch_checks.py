"""Sequential final checks; each underlying runner retains actual source and outputs."""
from pathlib import Path
import json,subprocess,sys
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parent.parent
def run(script,*args):
    subprocess.run([sys.executable,str(root/'work'/script),*args],cwd=root,check=True)
for index in range(3):
    run('run_fresh_monarch_controls.py',f'finish-monarch-solo-final-integration-pass-{index+1}',str(index))
run('run_stage.py','finish-monarch-solo-final-without-society-1',':runGameTestServer','-PwithoutSociety=true')
folder=root/'work/finish-monarch-solo-final-without-society-1'
launch=json.loads((folder/'launch.json').read_text())
report=ET.parse(folder/'native/gametest-results.xml').getroot()
cases=list(report.iter('testcase'))
assert launch['fresh_native_outputs'] and launch['exit_code']==0 and len(cases)>=633
assert not any(list(report.iter(k)) for k in ('failure','error','skipped'))
(folder/'independent-case-count.json').write_text(json.dumps(dict(cases=len(cases),failed=0,skipped=0,scope='fresh full Society-absent native suite'),indent=2)+'\n')
run('run_final_monarch_restart.py','finish-monarch-solo-final-restart-1')
run('run_monarch_gallery.py','finish-monarch-solo-final-client-1')
print('All remaining final checks executed successfully',flush=True)
