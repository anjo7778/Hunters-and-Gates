
from pathlib import Path
import hashlib,json,subprocess,xml.etree.ElementTree as ET
root=Path('/home/agent/phase6-ci-release-86b/modern-native-failure');repo=Path('/home/agent/phase6-final-code')
from collections import Counter
original=json.loads((root/'originals/full-landmark-failure-observation.json').read_bytes())
assert len(original['snapshots'])==1
snap=original['snapshots'][0];rows=snap['held_region_chunks'];assert len(rows)==25
summary={k:v for k,v in snap.items() if k!='held_region_chunks'}
summary['held_region_summary']={'count':len(rows),'full_chunk_now':sum(r['full_chunk_now'] is True for r in rows),'visible_holder_count':sum(isinstance(r.get('visible_holder'),dict) for r in rows),'updating_is_visible_object':sum(r.get('updating_is_visible_object') is True for r in rows)}
for key in ['ticket_level','queue_level','generation_reference_count','ticket_target_full_status','latest_completed_generation_status','persisted_status','full_future','ticking_future','entity_ticking_future']:
 summary['held_region_summary'][key]=dict(Counter(str(r['visible_holder'].get(key)) for r in rows))
summary['held_region_summary']['generation_future_statuses']={key:dict(Counter(r['visible_holder']['existing_generation_futures'].get(key,'absent') for r in rows)) for key in rows[0]['visible_holder']['existing_generation_futures']}
cases0=list(ET.parse(root/'originals/full-native.xml').getroot().iter('testcase'))
bad0=[{'class':c.get('classname'),'name':c.get('name'),'time':c.get('time'),'message':c.find('failure').get('message')} for c in cases0 if c.find('failure') is not None]
d={'header':{k:v for k,v in original.items() if k!='snapshots'},'summary':summary,'failed_cases':bad0,'source_json':json.loads((root/'originals/source.json').read_bytes()),'retention':json.loads((root/'originals/weapon-funds-retention.json').read_bytes())}
assert d['source_json']['source_commit']=='86bfb6838065cc5703cf5fb989d1bc70b76e7c15'
h=d['header'];s=d['summary'];v=s['held_region_summary']
assert h['original_observation_bound']==2300 and h['original_test_timeout_ticks']==2400 and h['original_sequence_ticks']==2301
assert h['snapshot_limit']==1 and h['scheduled_observation_counts']==[2300]
assert h['original_ticket_identity_captured_at_admission'] is False
assert s['observation_count']==2300 and s['game_test_tick']==2299 and s['builds']==0
assert s['pending_kind']==s['expected_kind']==s['first_unraised']=='FARWATCH'
assert s['pending_position']==s['expected_position']==s['saved_kind_position']
assert v['count']==25 and v['full_chunk_now']==0 and v['visible_holder_count']==25
assert v['latest_completed_generation_status']=={'minecraft:structure_references':25} and v['full_future']=={'pending':25}
assert s['native_ticket']['exact_native_type_and_key_matches']==1 and s['native_ticket']['native_timeout_ticks']==0
assert s['native_ticket']['matches'][0]['ticket_level']==31
assert h['total_capture_nanos']==s['capture_nanos']==2284266
cases=list(ET.parse(root/'originals/full-native.xml').getroot().iter('testcase'))
failed=[c for c in cases if c.find('failure') is not None]
assert len(cases)==1111 and len(failed)==2
assert all(c.find('error') is None and c.find('skipped') is None for c in cases)
assert {c.get('name') for c in failed}=={'diagonalnativebodiespassoutsidetheactualforwardsweep','huntersgates:native_landmark_waits_and_finishes_with_its_original_ticket'}
tree=subprocess.check_output(['git','rev-parse','HEAD^{tree}'],cwd=repo,text=True).strip()
assert tree=='6c37101c5bfc0e960ba60a69738298e091f5aa47'
sources={}
for name in ['addon/src/gameTest/java/com/huntersandgates/test/NativeTransportLandmarkGameTests.java','addon/src/gameTest/java/com/huntersandgates/test/NativeLandmarkFailureObservation.java','addon/src/gameTest/java/com/huntersandgates/test/NativeTransportTrafficSpacingGameTests.java','.github/workflows/modern-world.yml']:
 b=subprocess.check_output(['git','show','HEAD:'+name],cwd=repo)
 assert b==(repo/name).read_bytes()
 sources[name]={'bytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),'git_blob':hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()}
funds=(root/'originals/full-weapon-funds-observations.log').read_bytes()
ret=d['retention']['profiles']['full']
assert len(funds)==ret['retained_bytes']==65194 and len(funds.splitlines())==ret['retained_lines']==ret['matched_lines']==21
review={'schema':1,'kind':'failed_release_native_modern_original_review','run_id':47241328903,'job_id':144733225004,'artifact_id':15793112251,'source_commit':'86bfb6838065cc5703cf5fb989d1bc70b76e7c15','tree':tree,'native_xml':{'rows':len(cases),'passed':len(cases)-len(failed),'failed':len(failed),'errors':0,'skipped':0,'failures':d['failed_cases']},'readiness_snapshot':d,'source_files':sources,'limits':['This is a failed native-modern job; the passing prior source qualification is not substituted for it.','The original failure-only snapshot was created after the bound was already reached. Its elapsed_nanos_since_failure_observer_creation is not admission-to-failure elapsed time.','Snapshot reads are non-atomic. Capture duration excludes setup, serialization and output and does not measure total fixture overhead.','The terminal native ticket type/key/level is observed; original object continuity from admission was not recorded.','Target FULL/BLOCK_TICKING/ENTITY_TICKING statuses are not evidence of completed native futures.','Diagonal failure occurs before vehicle creation. Its original message does not distinguish the 4000-observation bound from its 30-second wall guard or retain individual pending-chunk predicates. XML time is retained as reported, without reinterpreting it as a measured terminal predicate.','The artifact contains no Society-absence report; no later profile acceptance is claimed.','One full-job-log connector request returned Transport closed and was not repeated.','No production cause, timeout change, source fix, rerun or publication is established by this review.']}
p=root/'original-failure-review.json';b=(json.dumps(review,indent=2)+'\n').encode();p.write_bytes(b)
print(json.dumps({'path':str(p),'bytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),'git_blob':hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest(),'sources':sources},indent=2))
