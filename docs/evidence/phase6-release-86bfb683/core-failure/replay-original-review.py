
from pathlib import Path
from collections import Counter
import hashlib,json,subprocess,xml.etree.ElementTree as ET
base=Path('/home/agent/phase6-ci-release-86b/core-failure');orig=base/'originals';repo=Path('/home/agent/phase6-final-code')
tree=subprocess.check_output(['git','rev-parse','HEAD^{tree}'],cwd=repo,text=True).strip()
assert tree=='6c37101c5bfc0e960ba60a69738298e091f5aa47'
manifest=json.loads((orig/'npc-aegis-acquisition/source-manifest.json').read_bytes())
for name,expected in manifest['source_files'].items():
 p=repo/name
 assert p.is_file() and p.resolve().is_relative_to(repo)
 assert hashlib.sha256(p.read_bytes()).hexdigest()==expected,name
def xml(paths):
 cases=[c for p in paths for c in ET.parse(p).getroot().iter('testcase')]
 ids=Counter((c.get('classname'),c.get('name')) for c in cases)
 bad=[{'class':c.get('classname'),'case':c.get('name'),'tag':tag,'message':c.find(tag).get('message')} for c in cases for tag in ('failure','error','skipped') if c.find(tag) is not None]
 return {'cases':len(cases),'distinct_xml_labels':len(ids),'shared_xml_labels':[{'class':k[0],'case':k[1],'occurrences':n} for k,n in sorted(ids.items()) if n>1],'bad':bad}
unit=xml(list((orig/'test-results/test').glob('*.xml')))
native=xml([orig/'gametest-world/gametest-results.xml'])
player=xml([orig/'god-acquisition/native.xml'])
npc=xml([orig/'npc-aegis-acquisition/native.xml'])
summary=json.loads((orig/'result.json').read_bytes())
assert unit['cases']==unit['distinct_xml_labels']==summary['unit_tests']['tests']==951 and not unit['bad']
assert native['cases']==summary['native_integration']['tests']==1011 and not native['bad']
assert {r['case']:r['occurrences'] for r in native['shared_xml_labels']}=={'allsixstagesareearnedthroughauthorednativeoutcomes':8,'allsixstagesareearnedbynativeoutcomesacrossrealencounterwindows':3}
assert player['cases']==player['distinct_xml_labels']==1 and not player['bad']
assert npc['cases']==npc['distinct_xml_labels']==1 and len(npc['bad'])==1
assert 'The exact registered survival entrant remains connected:' in npc['bad'][0]['message']
assert 'stage=5' in npc['bad'][0]['message'] and 'npcPhase=0' in npc['bad'][0]['message']
diag=json.loads((orig/'npc-aegis-acquisition/diagnostics.json').read_bytes())
for name,row in diag['original_receipts'].items():
 b=(orig/'npc-aegis-acquisition'/name).read_bytes()
 assert len(b)==row['bytes'] and hashlib.sha256(b).hexdigest()==row['sha256']
assert len(diag['original_receipts'])==4 and len(diag['unavailable'])==5
sources={}
for path in ['addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyGodAcquisitionGameTests.java','addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java']:
 b=(repo/path).read_bytes()
 assert manifest['source_files'][path]==hashlib.sha256(b).hexdigest()
 sources[path]={'bytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),'git_blob':hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()}
log=(orig/'npc-aegis-acquisition/latest.scrubbed.log').read_text()
lines=log.splitlines()
timeouts=[i for i,s in enumerate(lines) if 'HG_Test lost connection: Timed out' in s]
assert len(timeouts)==1
i=timeouts[0]
exact_lines=lines[max(0,i-3):i+15]
assert any('HG_Test left the game' in line for line in exact_lines)
assert any('HG_NATIVE_FAILURE huntersgates:npc_aegis_native_acquisition' in line for line in exact_lines)
review={'schema':1,'kind':'failed_release_core_original_review','run_id':47241328903,'job_id':144733224185,'artifact_id':15793796731,'source_commit':'86bfb6838065cc5703cf5fb989d1bc70b76e7c15','equal_tree':tree,'unit':unit,'native':native,'player_acquisition':player,'npc_acquisition':npc,'source_manifest':{'sha256':hashlib.sha256((orig/'npc-aegis-acquisition/source-manifest.json').read_bytes()).hexdigest(),'verified_source_files':len(manifest['source_files']),'declared_compiled_files':len(manifest['compiled_files']),'compiled_bytes_in_artifact':False,'runtime_profile':manifest['runtime_profile'],'fresh_world_run':manifest['fresh_world_run']},'npc_original_receipts_verified':diag['original_receipts'],'unavailable_original_receipts':diag['unavailable'],'source_files':sources,'entrant_guard_source_line':359,'exact_scrubbed_log_excerpt':{'first_line':max(0,i-3)+1,'lines':exact_lines},'without_society':summary['without_optional_society'],'limits':['This failed release NPC case is distinct from the main graph post-discovery deadline failure.','The original log directly records a Timed out disconnect and player departure before the entrant guard fails. It does not observe the underlying pending phase0 branch.','The original guard combines alive, not removed, exact registered player object and connection predicates; no missing individual terminal values are invented.','The original native report has 1011 rows with two shared family test labels; unique-label counts are disclosed separately.','Four original NPC inputs are retained; five missing outputs remain missing and no complete NPC custody pass is claimed.','Compiled class bytes are not included for an independent rehash.','No full-job-log request was needed to establish the original failure; the artifact scrubbed log is retained byte-exactly, including its explicit omitted-line marker.','No source change, retry, authority change, timing extension, native process, ref or release mutation was performed.']}
p=base/'original-failure-review.json';b=(json.dumps(review,indent=2)+'\n').encode();p.write_bytes(b)
print(json.dumps({'path':str(p),'bytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),'git_blob':hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest(),'unit':unit['cases'],'native':native['cases'],'player':player['cases'],'npc_failed':len(npc['bad']),'sources':len(manifest['source_files'])},indent=2))
