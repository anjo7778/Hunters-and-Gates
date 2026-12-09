"""Compare actual saved doorway/sidewalk blocks before and after the observer fix."""
from pathlib import Path
import hashlib,importlib.util,json
BASE=Path('/workspace/scratch/9d34ff152c3f');OUT=Path(__file__).resolve().parent
spec=importlib.util.spec_from_file_location('civic',OUT/'inspect_civic_candidates.py');m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
positions=set()
for z in range(-812,-809):
 for y in range(64,68):positions.add((1230,y,z))
for x in range(1229,1233):
 for y in range(63,69):positions.add((x,y,-811))
rows=[]
for label in ['native-population-04','native-population-05']:
 run=BASE/'native-population-runtime-02/addon/build'/('city-population-native-'+label);m.g.WORLD=run/'world';m.g.CACHE={}
 report=json.loads((run/'population-fresh.json').read_text());blocks=[{'position':list(p),'state':m.state(*p)} for p in sorted(positions)]
 rows.append({'run':label,'source':report['source'],'status':report['status'],'failure':report['failure'],
              'native_house':next(l for l in report['native_metadata'] if l['chunk']==[76,-51]),
              'observed_native_doors':report['observed_native_doors'],'declared_furniture':report['declared_furniture'],
              'blocks':blocks,'canonical_blocks_sha256':hashlib.sha256(json.dumps(blocks,sort_keys=True,separators=(',',':')).encode()).hexdigest()})
assert rows[0]['blocks']==rows[1]['blocks'];assert rows[0]['native_house']==rows[1]['native_house']
assert rows[0]['observed_native_doors']==[] and len(rows[1]['observed_native_doors'])==1
result={'same_original_house_metadata':True,'same_original_door_frame_inside_outside_and_half_slab_blocks':True,
        'scope':'Read-only original stopped block comparison for the actual successful house observation. Population05 did not register the home or create a household. It does not prove full-block +1, waterlogged, blocked-headroom or cold replay controls.',
        'runs':rows}
(OUT/'house-before-after.json').write_text(json.dumps(result,indent=2)+'\n')
print(json.dumps({'identical_physical_positions':len(positions),'block_sha256':rows[0]['canonical_blocks_sha256'],'actual_observed_house_door':rows[1]['observed_native_doors'],'status':rows[1]['status']},indent=2))
