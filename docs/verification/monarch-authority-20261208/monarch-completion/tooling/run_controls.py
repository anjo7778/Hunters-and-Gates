from pathlib import Path
import os, re, runpy, sys,json
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parent.parent
names=[]
for filename in ('NativeSocietyCombatGameTests.java','NativeSocietyPlagueMonarchGameTests.java','NativeSocietyMonarchBroodAdmissionGameTests.java',
                 'NativeSocietySquadGameTests.java','MonarchTrialPositioningGameTests.java'):
    source=(root/'addon/src/gameTest/java/com/huntersandgates/test'/filename).read_text()
    names.extend(re.findall(r'public static void (\w+)\(GameTestHelper helper\)',source))
os.environ['HG_MONARCH_TEST_FILTER']='(?:'+'|'.join(names)+')'
print('Requesting',len(names),'explicit native controls',flush=True)
stage=sys.argv[1]
extra=sys.argv[2:]
sys.argv=[str(root/'work/run_stage.py'),stage,*extra,':runGameTestServer']
try:runpy.run_path(str(root/'work/run_stage.py'),run_name='__main__')
except SystemExit as result:
    if result.code:raise
folder=root/'work'/stage
launch=json.loads((folder/'launch.json').read_text())
assert launch['fresh_native_outputs'] and not launch.get('verification_error')
report=ET.parse(folder/'native/gametest-results.xml').getroot()
actual=[c.get('name','').lower() for c in report.iter('testcase')]
assert sorted(actual)==sorted(n.lower() for n in names),(actual,names)
assert not any(list(report.iter(k)) for k in ('failure','error','skipped'))
print('Verified exact fresh native cases:',len(actual))
