from pathlib import Path
import os, re, runpy, sys
root=Path(__file__).resolve().parent.parent
names=[]
for filename in ('NativeSocietyCombatGameTests.java','NativeSocietyPlagueMonarchGameTests.java'):
    source=(root/'addon/src/gameTest/java/com/huntersandgates/test'/filename).read_text()
    names.extend(re.findall(r'public static void (\w+)\(GameTestHelper helper\)',source))
os.environ['HG_MONARCH_TEST_FILTER']='(?:'+'|'.join(names)+')'
print('Requesting',len(names),'explicit native controls',flush=True)
sys.argv=[str(root/'work/run_stage.py'),sys.argv[1],':runGameTestServer']
runpy.run_path(str(root/'work/run_stage.py'),run_name='__main__')
