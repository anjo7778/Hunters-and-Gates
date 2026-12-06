
from pathlib import Path
from collections import Counter
import hashlib,json,subprocess,xml.etree.ElementTree as ET
base=Path('/home/agent/phase6-ci-main-86b-core-failure');orig=base/'originals';repo=Path('/home/agent/phase6-final-code')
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
expected_shared={'allsixstagesareearnedthroughauthorednativeoutcomes':8,'allsixstagesareearnedbynativeoutcomesacrossrealencounterwindows':3}
assert {r['case']:r['occurrences'] for r in native['shared_xml_labels']}==expected_shared
source_names={'allSixStagesAreEarnedThroughAuthoredNativeOutcomes':8,'allSixStagesAreEarnedByNativeOutcomesAcrossRealEncounterWindows':3}
for name,count in source_names.items():
 matches=[str(p.relative_to(repo)) for p in (repo/'addon/src/gameTest').rglob('*.java') if 'void '+name+'(' in p.read_text()]
 assert len(matches)==count,(name,matches)
 for r in native['shared_xml_labels']:
  if r['case']==name.lower():r['matching_declaring_sources']=matches
assert player['cases']==player['distinct_xml_labels']==1 and not player['bad']
assert npc['cases']==npc['distinct_xml_labels']==1 and len(npc['bad'])==1
diag=json.loads((orig/'npc-aegis-acquisition/diagnostics.json').read_bytes())
for name,row in diag['original_receipts'].items():
 b=(orig/'npc-aegis-acquisition'/name).read_bytes()
 assert len(b)==row['bytes'] and hashlib.sha256(b).hexdigest()==row['sha256']
assert len(diag['original_receipts'])==4 and len(diag['unavailable'])==5
fixture='addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java'
f=(repo/fixture).read_bytes()
review={'schema':1,'kind':'failed_main_graph_original_review','run_id':47241475108,'job_id':144733601727,'artifact_id':15792451682,'source_commit':'86bfb6838065cc5703cf5fb989d1bc70b76e7c15','equal_tree':tree,'unit':unit,'native':native,'player_acquisition':player,'npc_acquisition':npc,'source_manifest':{'sha256':hashlib.sha256((orig/'npc-aegis-acquisition/source-manifest.json').read_bytes()).hexdigest(),'verified_source_files':len(manifest['source_files']),'declared_compiled_files':len(manifest['compiled_files']),'compiled_bytes_in_artifact':False,'runtime_profile':manifest['runtime_profile'],'fresh_world_run':manifest['fresh_world_run']},'npc_original_receipts_verified':diag['original_receipts'],'unavailable_original_receipts':diag['unavailable'],'fixture':{'path':fixture,'bytes':len(f),'sha256':hashlib.sha256(f).hexdigest(),'git_blob':hashlib.sha1(b'blob '+str(len(f)).encode()+b'\0'+f).hexdigest(),'assertion_line':596,'unchanged_post_discovery_limit_ticks':4000},'without_society':summary['without_optional_society'],'limits':['The original NPC case failed; its missing acquisition receipt and custody checkpoints are not reconstructed or promoted to a pass.','The complete native XML has 1011 passing rows with two shared display labels across eleven distinct authored family classes; this review does not claim all labels are unique.','Terminal stage5/npcPhase0 does not distinguish pending core collection, original return portal readiness, or bounded movement to that portal.','One decoded full-job-log request returned Transport closed; retained original scrubbed diagnostic log is used instead.','Main graph failure is separate from the actual release graph, although their source tree is identical.','No source change, retry, timeout extension, native execution or release mutation was performed.']}
p=base/'original-failure-review.json';b=(json.dumps(review,indent=2)+'\n').encode();p.write_bytes(b)
print(json.dumps({'path':str(p),'bytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),'git_blob':hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest(),'unit':unit['cases'],'native':native['cases'],'player':player['cases'],'npc_failed':len(npc['bad']),'sources':len(manifest['source_files'])},indent=2))
