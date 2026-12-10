"""Run the selected existing Monarch/native integration controls, with exact selection retained."""
from pathlib import Path
import json,os,re,runpy,sys
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parent.parent
test_root=root/'addon/src/gameTest/java/com/huntersandgates/test'
files=sorted(p for p in test_root.glob('*GameTests.java') if
        p.name.startswith(('Monarch','NativeSocietyMonarch','NativeSocietyJudgment','NativeSocietyPlague',
                           'NativeSocietyShadowArmy','NativeSocietyGrowth','NativeSocietyAuthorityFragmentCustody'))
        or p.name in ('NativeSocietyCombatGameTests.java','NativeSocietySquadGameTests.java','NativeDungeonFootprintGameTests.java',
                      'IronAuthorityGameTests.java','JudgmentAuthorityEffectsGameTests.java'))
base_files=set(files)
boundary=set(json.loads((root/'work/final-native-boundaries-selection.json').read_text(encoding='utf8')))
for path in sorted(test_root.glob('*GameTests.java')):
    if path not in files and boundary.intersection(re.findall(r'public static void (\w+)\(GameTestHelper \w+\)',path.read_text(encoding='utf8'))):files.append(path)
files.sort()
names=[]
for path in files:
    found=re.findall(r'public static void (\w+)\(GameTestHelper \w+\)',path.read_text(encoding='utf-8'))
    names.extend(found if path in base_files else [name for name in found if name in boundary])
assert names and len(names)==len(set(names))
separate=[name for name in names if name.endswith('NpcEarnsBothStagesAlone')
          or name in ('samePlagueNpcEarnsPartialAndCompleteAcrossDistinctSoloTrials',
                      'plagueNpcEarnsPartialInItsOwnNativeTrialWithoutPartyAssistance')]
names=[name for name in names if name not in separate]
stage=sys.argv[1]
groups=[[]]
for name in names:
    if len('|'.join(groups[-1]+[name]))>3500:groups.append([])
    groups[-1].append(name)
index=int(sys.argv[2]) if len(sys.argv)>2 else 0
names=groups[index]
(root/'work'/(stage+'-selection.json')).write_text(json.dumps(dict(scope='selected-monarch-native-integration',
        source_files=[p.relative_to(root).as_posix() for p in files],batch=index+1,batches=len(groups),methods=names,
        separately_covered_by_actual_nine_campaign_matrix=separate),indent=2)+'\n',encoding='utf-8')
os.environ['HG_MONARCH_TEST_FILTER']='(?:'+'|'.join(names)+')'
print('Requesting',len(names),'existing Monarch/native controls; bounded batch',index+1,'of',len(groups),flush=True)
sys.argv=[str(root/'work/run_stage.py'),stage,':runGameTestServer']
try:runpy.run_path(str(root/'work/run_stage.py'),run_name='__main__')
except SystemExit as result:
    if result.code:raise
folder=root/'work'/stage
launch=json.loads((folder/'launch.json').read_text(encoding='utf-8'))
assert launch['fresh_native_outputs'],'No newly written native result'
report=ET.parse(folder/'native/gametest-results.xml').getroot()
cases=list(report.iter('testcase'))
assert len(cases)==len(names),(len(cases),len(names))
assert not any(list(report.iter(k)) for k in ('failure','error','skipped'))
actual=[c.get('name','').lower() for c in cases]
for name in names:
    assert sum(n==name.lower() or n.endswith('.'+name.lower()) or n.endswith(':'+name.lower()) for n in actual)==1,name
print('Verified exact fresh native cases:',len(cases))
