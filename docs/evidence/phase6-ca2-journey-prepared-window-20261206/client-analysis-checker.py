"""Saved local originals only. No network, native runtime, or mutation of inputs."""
from pathlib import Path
import hashlib,json,re,sys
ROOT=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parent.parent
OUT=ROOT/'ca3-held-window-carry'
def identity(s):
 b=s.encode('utf-8');return {'size_bytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),'git_blob':hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()}
def write(name,value):
 text=json.dumps(value,indent=2,ensure_ascii=False)+'\n';(OUT/name).write_text(text);return identity(text)
checks=[]
def check(name,value):
 assert value,name
 checks.append(name)
raw=(ROOT/'ca2-journey-original-files/result.json').read_text()
watchdog=(ROOT/'ca2-journey-original-files/diagnostic-watchdog-modern-smoke.txt').read_text()
source=(OUT/'Transit.before.java').read_text()
log_packet_raw=(OUT/'log-literals.json').read_text();log_packet=json.loads(log_packet_raw)
log_facts_raw=(OUT/'log-facts.json').read_text();log_facts=json.loads(log_facts_raw)
source_packet_raw=(OUT/'deadline-source-literals.json').read_text();source_packet=json.loads(source_packet_raw)
for label,text,expected in [
 ('whole saved report',raw,'52d1143b4969f58074c160207a68c93e8a194647'),
 ('whole saved watchdog',watchdog,'14a73a85603bc02cfbcc9c569e503d3bf9f437bd'),
 ('tested Transit',source,'09240dc4eed5e9c862ffe8adacd934ecbe4aa81b'),
 ('bounded log literals',log_packet_raw,'6b31422fecc4aa14aa0dc4f001f83837f2113381'),
 ('initial log facts',log_facts_raw,'36a7cd5ffa6422483d4c8948f3c202a17ffc93d1'),
 ('deadline source literals',source_packet_raw,'8fff6a887626780e3ddc71555ff83271c9b3c5b1')]:check(label+' identity',identity(text)['git_blob']==expected)
for i,row in enumerate(log_packet['literals']):check('log literal '+str(i),identity(row['raw'])==row['identity'])
for i,row in enumerate(source_packet['spans']):check('source literal '+str(i),identity(row['literal'])==row['literal_identity'])
report=json.loads(raw);wait=report['native_waits']['international_train'];w=report['watchdog']
obs=report['native_journey_observations'];fresh=obs['international_train_leg1_fresh_rail_window'];suffix=fresh['history']
boarding=obs['international_train_leg1_boarding']
check('actual checkout',report['source_commit']=='4249c1af89252c315faf63b328c1b3ab01365184')
check('failed native schedule',report['status']=='failed' and w['reason']=='native-schedule' and 'native-schedule' in report['error'])
check('exact terminal step',report['current_step']=='walk through the actual native open doors for international_train leg 1')
check('stall and total scopes',w['step_elapsed_ms']==53 and w['total_elapsed_ms']==3481375 and w['step_limit_ms']==240000 and w['total_limit_ms']==4500000)
check('watchdog agreement',all(str(k)+'='+str(w[k]) in watchdog for k in ['reason','step_sequence','step_elapsed_ms','total_elapsed_ms','step_limit_ms','total_limit_ms']))
check('active native interval',wait['entry_native_millis']==1796536177336 and wait['deadline_native_millis']==1796538384436 and wait['budget_millis']==2207100 and wait['budget_ticks']==44142)
check('budget subtraction',wait['deadline_native_millis']-wait['entry_native_millis']==wait['budget_millis']==wait['budget_ticks']*50)
stable_schedule=lambda rows:[{k:v for k,v in row.items() if k not in ['active_at_entry','active_at_capture']} for row in rows]
check('finite normalized schedules',len(wait['schedules'])==2 and stable_schedule(wait['schedules'])==stable_schedule(wait['final_schedules']))
check('finite components',wait['component_section_count']==30 and [s['path_sections'] for s in wait['schedules']]==[108,32])
check('unchanged bound arithmetic',(593584+10050)==wait['residual_millis'] and 600000+593584+10050+200000+189780+10050==wait['rotation_millis'])
check('rounded budget',((wait['residual_millis']+wait['rotation_millis']+49)//50)*50==wait['budget_millis'])
check('progress retained',len(wait['progress'])==wait['schedule_revalidations']==1085)
check('progress first',wait['progress'][0]=={'native_millis':1796536177336,'server_tick':18357,'riding_native_vehicle':'','wall_elapsed_millis':0})
check('progress last',wait['progress'][-1]=={'native_millis':1796538374286,'server_tick':62296,'riding_native_vehicle':'','wall_elapsed_millis':2196904})
check('no positive riding string in retained progress',all(x['riding_native_vehicle']=='' for x in wait['progress']))
check('separate diagnostic entry',boarding['computed_timetable_deadline_is_diagnostic_only'] is True and boarding['entry']['entry_native_millis']==wait['entry_native_millis']-50 and boarding['entry']['deadline_native_millis']==wait['deadline_native_millis']-50)
check('exact rolling suffix',fresh['events_total']==22 and fresh['events_omitted']==14 and fresh['history_limit']==8 and len(suffix)==8)
expected=[(7,'supported_goal_prepared',43230),(7,'actual_crouched_hold',43232),(7,'positive_same_vehicle_closure',43283),(8,'supported_goal_prepared',56699),(8,'held_support_or_actor_invalidated',56700),(9,'supported_goal_prepared',56709),(9,'actual_crouched_hold',56711),(9,'positive_same_vehicle_closure',56756)]
check('contiguous suffix transitions',[(x['preparation'],x['phase'],x['client_tick']) for x in suffix]==expected)
early=[];eligible=[]
for row in log_packet['literals']:
 if row['role']=='first_eight_logged_fresh_window_transition':early.append(json.loads(row['raw'].split('HG_RAIL_FRESH_OPENING ',1)[1]))
 if row['role']=='eligible_open_boarding_sample':eligible.append(json.loads(row['raw'].split('Native passenger boarding diagnostic ',1)[1]))
check('first eight logged',len(early)==8 and [(x['preparation'],x['phase'],x['client_tick']) for x in early[-3:]]==[(3,'actual_crouched_hold',19210),(3,'positive_same_vehicle_closure',19282),(4,'supported_goal_prepared',32698)])
check('two explicit silent-between-event pairs',early[6]['positive_closure_observed'] is True and suffix[2]['positive_closure_observed'] is True and early[6]['actual_crouched_hold'] is True and suffix[2]['actual_crouched_hold'] is True)
check('eight eligible samples',len(eligible)==8 and [x['sample'] for x in eligible]==[22,23,355,356,614,615,947,948])
check('eligible gates',all(x['counts']==[1,1,1,1,3,3] and x['selected']!='none' for x in eligible))
check('same two bodies across visits',[x['selected'] for x in eligible]==['-4982992940804945966']*2+['87296267509468984']*2+['-4982992940804945966']*2+['87296267509468984']*2)
check('six absent middle events',fresh['events_total']-len(early)-len(suffix)==6)
check('known silent clear',source.count('if(owner.prepared!=null&&leg.railPreparedWindow==owner.prepared)leg.railPreparedWindow=null;')==1)
check('support invalidation event precedes clear','recordRailPreparation(ride,leg,prepared,"held_support_or_actor_invalidated",null);\n            leg.railPreparedWindow=null;' in source)
check('fresh event precedes clear','recordRailPreparation(ride,leg,prepared,"fresh_same_door_revalidated",null);\n                leg.railPreparedWindow=null;' in source)
check('no ad hoc held release',source.count('railPreparedWindow=null')==4)

# Record exact value substrings, including offsets; no reserialized report is substituted.
decoder=json.JSONDecoder();positions={}
def ws(i):
 while i<len(raw) and raw[i].isspace():i+=1
 return i
def walk(i,path):
 i=ws(i);start=i
 if raw[i]=='{':
  i=ws(i+1)
  while raw[i]!='}':
   key,i=decoder.raw_decode(raw,i);i=ws(i);assert raw[i]==':'
   i=walk(i+1,path+(key,));i=ws(i)
   if raw[i]==',':i=ws(i+1)
   else:break
  assert raw[i]=='}';i+=1
 elif raw[i]=='[':
  i=ws(i+1);j=0
  while raw[i]!=']':
   i=walk(i,path+(j,));j+=1;i=ws(i)
   if raw[i]==',':i=ws(i+1)
   else:break
  assert raw[i]==']';i+=1
 else:_,i=decoder.raw_decode(raw,i)
 positions[path]=(start,i);return i
check('whole raw JSON location pass',ws(walk(0,()))==len(raw))
paths=[(k,) for k in ['status','source_commit','current_step','error','watchdog']]
paths += [('native_waits','international_train',k) for k in ['entry_native_millis','deadline_native_millis','budget_millis','budget_ticks','entry_server_tick','residual_millis','rotation_millis','schedules','schedule_revalidations']]
paths += [('native_waits','international_train','progress',i) for i in [0,len(wait['progress'])-1]]
paths += [('native_journey_observations','international_train_leg1_fresh_rail_window'),('native_journey_observations','international_train_leg1_boarding','entry','entry_native_millis'),('native_journey_observations','international_train_leg1_boarding','entry','deadline_native_millis'),('native_journey_observations','international_train_leg1_boarding','computed_timetable_deadline_is_diagnostic_only')]
spans=[]
for path in paths:
 a,b=positions[path];literal=raw[a:b]
 spans.append({'path':list(path),'utf16_start':len(raw[:a].encode('utf-16-le'))//2,'utf16_end_exclusive':len(raw[:b].encode('utf-16-le'))//2,'byte_start':len(raw[:a].encode()),'byte_end_exclusive':len(raw[:b].encode()),'identity':identity(literal),'raw':literal})
source_lines=source.splitlines(True)
source_spans=[]
for role,a,b in [('prepared_and_active_visit_context',188,233),('entry_context_and_hold_order',625,641),('current_only_open_selection_and_fresh_release',701,816),('closed_visit_reset',1246,1320),('prepared_creation_hold_closure_and_history',1412,1511),('journey_failure_cleanup',581,593)]:
 text=''.join(source_lines[a-1:b]);source_spans.append({'role':role,'source':identity(source),'start_line':a,'end_line':b,'identity':identity(text),'raw':text})
literals={'schema':1,'kind':'CA2_journey_native_schedule_report_and_context_literals','report':identity(raw),'watchdog':identity(watchdog),'log_packet':identity(log_packet_raw),'source':identity(source),'report_values':spans,'source_spans':source_spans,'watchdog_header':watchdog.split('\n\n',1)[0]+'\n'}
lit_id=write('report-source-literals.json',literals)
events=lambda rows:[{'preparation':x['preparation'],'phase':x['phase'],'client_tick':str(x['client_tick']),'vehicle':x['native_vehicle'],'held':x['actual_crouched_hold'],'closed':x['positive_closure_observed'],'goal':x['supported_goal']} for x in rows]
facts={'schema':1,'kind':'CA2_journey_native_schedule_evidence_bound_facts','source_head':'e210d901071405b682af9888d9efe6c5acc4f430','checkout':report['source_commit'],'run':'47613277149','job':'145967599163','terminal_packet':'597fe0394fb415061a9cde18382cd4e8d8ef8a47','report':identity(raw),'watchdog_original':identity(watchdog),'archive_inventory':'28d03b65d6813ba70405770e5129092206ecac18','archive_custody':'d2c0e26c68c8cd92304511e71eb914a9944ef56e','no_source_json_in_complete_archive':True,'bounded_literals':lit_id,'log_facts':identity(log_facts_raw),'log_literal_packet':identity(log_packet_raw),'deadline_source_literals':identity(source_packet_raw),'terminal':w,'step':report['current_step'],'native_wait':{'entry_millis':str(wait['entry_native_millis']),'deadline_millis':str(wait['deadline_native_millis']),'budget_millis':str(wait['budget_millis']),'budget_ticks':str(wait['budget_ticks']),'schedule_count':len(wait['schedules']),'retained_progress':len(wait['progress']),'retained_first':wait['progress'][0],'retained_last':wait['progress'][-1],'positive_riding_strings_in_retained_progress':0,'riding_limit':'Empty string does not prove an evaluated negative authority query; requested vehicle zero omits the original query.','separate_diagnostic_entry_delta_millis':-50},'eligible_samples':log_facts['eligible_open_samples'],'fresh_events':{'total':22,'first_logged':events(early),'report_suffix':events(suffix),'report_suffix_event_ordinals':[15,22],'unobserved_middle_event_ordinals':[9,14],'limits':'No lifetime history is invented between the first-eight log and contiguous final-eight report; no exact reset tick/owner reference was captured.'},'source_supported_inference':{'mechanism':'Reset of the current visit also silently clears its prepared support; ordinary hold invalidation and fresh release emit events first.','retained_pairs':[[19282,32698],[43283,56699]],'strength':'Actual contiguous phase pairs and exact source writes support silent prepared-window loss; the specific reset invocation and reason are inferred, not a captured call.','correction_domain':'Separate a validated held-and-closed support wait from the current visit/path owner while preserving paid client context, per-callback support validation and exact same-door fresh-open release.'},'limits':['Native-schedule expiry is distinct from the 75-minute total or 240-second native-clock-stall limit.','53 ms is the watchdog age since accepted native progress, not boarding-step duration.','Final logged native time equals the limit; the later exact Reading responsible for the strict > expiry is not retained.','Eligible-open selection is not native attachment/admission.','An alternative body cannot release a retained same-door wait.','No native schedule, dwell, clock, deadline, actor, forced boarding, or additional query correction is selected.','The proposed lifecycle correction does not establish future qualification success.']}
facts_id=write('journey-facts.json',facts)
proof={'schema':1,'kind':'CA2_journey_saved_only_analysis_proof','status':'PASS','checks':checks,'check_count':len(checks),'inputs':{'report':identity(raw),'watchdog':identity(watchdog),'transit':identity(source),'log_packet':identity(log_packet_raw),'log_facts':identity(log_facts_raw),'source_packet':identity(source_packet_raw)},'outputs':{'literals':lit_id,'facts':facts_id},'no_original_or_native_invocation':True,'inference_limit':'This verifies literal identities, arithmetic, phase ordering and source shape, not an unobserved runtime reset invocation.'}
print(json.dumps({'literals':lit_id,'facts':facts_id,'proof':write('analysis-proof.json',proof),'checks':len(checks)},indent=2))
