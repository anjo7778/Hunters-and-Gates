from pathlib import Path
import argparse,copy,hashlib,json,math,re,sys,uuid

PHASES=('checkpoint','published','resume','verify')
def require(ok,message):
 if not ok:raise ValueError(message)
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def owned(root,relative):
 p=(root/relative).resolve();require(p.is_relative_to(root.resolve()) and p.is_file(),'Native owner escaped/missing: '+relative);return p
def uid(value):
 require(isinstance(value,list)and len(value)==4,'Native actual UUID missing');return str(uuid.UUID(int=sum((int(n)&0xffffffff)<<(96-i*32)for i,n in enumerate(value))))
def block_at(chunk,x,y,z):
 section=next(s for s in chunk['sections']if s['Y']==y//16);states=section['block_states'];palette=states['palette']
 if len(palette)==1:return palette[0]
 bits=max(4,(len(palette)-1).bit_length());per=64//bits;index=((y&15)*16+(z&15))*16+(x&15);word=states['data'][index//per]&((1<<64)-1)
 return palette[(word>>((index%per)*bits))&((1<<bits)-1)]

def validate(reports,processes,actual):
 first=reports['checkpoint'];last=reports['verify'];source=processes['checkpoint']['source'];run=first['run'];pids=[];previous=None;published_ids=[]
 require(re.fullmatch('[0-9a-f]{40}',source)is not None and str(uuid.UUID(run))==run,'Original committed source/run missing')
 for phase in PHASES:
  r=reports[phase];p=processes[phase];a=actual[phase];w=a['witness'];city=a['city'];job=a['job'];body=a['body'];stock=a['stock']
  require(r['stage']==p['phase']==phase and r['run']==run and r['status']==('checkpoint_saved'if phase=='checkpoint'else'passed')and r['native_stop_returned']is True,'Not an actual accepted normal native stop: '+phase)
  require(p['source']==source and p['exit_code']==0 and p['stopped_for_resource']is False and r['pid']==p['pid'],'Failed/replaced original native process')
  require(p['prepared_sha256']==processes['checkpoint']['prepared_sha256']and p['host_sha256']==processes['checkpoint']['host_sha256'],'Changed original source/host across JVMs');pids.append(p['pid'])
  require('-Dhuntersgates.municipalRoadCasualtyRestart=true'in p['command'] and '-Dhuntersgates.developmentRestartStage='+phase in p['command']and '-Dhuntersgates.developmentRestartRun='+run in p['command'],'Wrong ordinary native observer invocation')
  require(r['world_seed']==606 and r['work_started']==first['work_started']and r['job']==first['job']and r['worker']==first['worker']and r['deceased']==first['deceased']and r['worker']!=r['deceased'],'Native baseline/biography replaced')
  require(r['observer_type']=='huntersgates_test:saved_journey_villager'and r['schema']==1 and r['saved_time']==a['level_time']==w['saved_time'],'Actual stopped native clock differs')
  require(uid(w['job'])==r['job']and uid(w['worker'])==r['worker']and uid(w['deceased'])==r['deceased']and w['run']==run and w['world_seed']==606 and w['work_started']==r['work_started']and w['casualty_policy']=='native_road_casualty_v1','Witness replaced original native owners')
  require(a['services']==w['services']and a['services']['citylife']==w['citylife'],'Actual original Society bytes differ from native witness')
  require(job['id']==r['job'] and job['roadAccess']==r['casualty_access'],'Actual saved original road claim differs')
  deceased=next(c for c in city['civilians']if c['id']==r['deceased']);require(deceased['health']==0 and deceased['routine']=='DECEASED','Actual deceased biography was recreated or healed')
  if phase in ('checkpoint','published'):
   require(body is not None and body['id']==r['observer_type']and uid(body['UUID'])==r['worker']and body.get('Health',0)>0 and not body.get('NoAI',False)and not body.get('NoGravity',False),'Actual same native saved custody body/physics missing')
   require(all(body.get(k)==w['native_body'].get(k)for k in ['Pos','Inventory','HandItems','HandDropChances']),'Actual native body custody/pose differs from its stopped witness')
  else:
   # Returning the real tool releases the existing transient city view.
   # Original persistence policy must not save/recreate a second ordinary
   # actor after physical custody has ended. The actual resumed native loop
   # already observed every live frame up to that verified release.
   native=w['native_body'];require(body is None and uid(native['UUID'])==r['worker']and native.get('Health',0)>0
       and not native.get('NoAI',False)and not native.get('NoGravity',False)and not native.get('Inventory')
       and all(not hand for hand in native.get('HandItems',[]))and 'huntersgates:road_work_body'not in native.get('NeoForgeData',{}),'Released ordinary native view was duplicated or still holds original custody')
  # ChunkSerializer adds its own unpacked-record marker; it is not a barrel
  # inventory/property. Admit only the exact native false marker, then compare
  # every original full-metadata barrel field and reject any other extra data.
  require(stock.get('keepPacked')==0 and {k:v for k,v in stock.items()if k!='keepPacked'}==w['source_barrel'],'Actual source barrel differs from its stopped witness')
  require(0<=r['largest_ordinary_step']<=1.5 and r['walked_after_reload']>=0,'Native movement bound changed')
  access=job['roadAccess'];require(access['placed']is True and access['uncertain']is False,'Actual paid original conduit claim is uncertain/unplaced')
  company=next(c for c in city['businesses']if c['facility']==access['settledMaterial']['supplier']);require(company['totalSales']==w['baseline_sales']+18,'Original material sale repeated or disappeared')
  if previous is not None:
   require(r['exact_saved_owners_loaded']is True and r['actual_saved_casualty_owners_loaded']is True,'Cold original native owners were not accepted')
   require(r['saved_time']>=previous['saved_time']and r['original_work_ticks_remaining']==8000-(previous['saved_time']-r['work_started']),'Original8000 work budget reset between processes')
  if phase in ('published','resume'):require(0<=r['native_body_ticks_at_first_observation']<=1 and r['native_casualty_frames_after_reload']>0,'Hidden/unobserved native body ticks were skipped')
  if phase=='checkpoint':
   require(r['actual_full_work_native_death_pending']is True and r['initial_stock_or_funds_added_after_publication']is False and r['native_publication_refused_before_pending_checkpoint']is True and r['complete']is False,'No actual full-work native death/pending checkpoint')
   recovery=access['recovery'];require(len(recovery['pending'])==3 and not recovery['drops']and recovery['successor']==r['worker'],'Original pending lots/successor not sole custody')
  elif phase=='published':
   require(r['actual_published_native_item_identities']is True and r['complete']is False,'No actual original native published phase')
   recovery=access['recovery'];require(not recovery['pending']and len(recovery['drops'])==3,'Actual pending-to-native identity transition incomplete')
   require([d['stack']for d in recovery['drops']]==reports['checkpoint']['casualty_access']['recovery']['pending'],'Native published lots changed original escrow')
   for drop in recovery['drops']:
    ident=drop['entity'];require(ident not in published_ids,'Repeated published native identity');published_ids.append(ident);entity=a['entities'].get(ident);saved=drop['stack']
    require(entity is not None and entity['id']=='minecraft:item'and entity['Item']['id']==saved['item']and entity['Item']['count']==saved['count'],'Actual original native ItemEntity/stack missing')
    component=entity['Item'].get('components',{});require(component.get('minecraft:damage',0)==saved['damage']and entity.get('Age')==-32768,'Actual native item wear/finite ownership lifetime differs')
    custom=component.get('minecraft:custom_data',{});tag=custom.get('huntersgates_municipal_road_tool'if saved['kind']=='TOOL'else'huntersgates_municipal_road_material')
    require(isinstance(tag,dict)and tag['infrastructure']==city['infrastructure'],'Published actual native item lost original infrastructure custody')
    if saved['kind']=='TOOL':require(uid(tag['lease'])==access['tool']['id']and tag['supplier']==access['tool']['supplier'],'Actual native tool lease replaced')
    else:require(uid(tag['job'])==r['job'],'Actual native material belongs to another original job')
    rows=[row for row in r['publication_ownership']if row['uuid']==ident];require(rows,'No exact native section observations')
    for row in rows:
     require(row['count']==saved['count']and row['damage']==saved['damage']and row['item']==saved['item']and row['section_count']==1,'Actual publication section/stack changed')
     require(all(row[k]is True for k in ['level_matches','alive','added','known_uuid','exact_section_member'])and all(row[k]is False for k in ['removed','always_ticking','event_canceled']),'Invalid original native section ownership')
     visible=row['section_status']!='HIDDEN';require(row['visible_same']is visible and row['visible_absent']is(not visible)and row['section_accessible']is visible,'Native lookup disagrees with actual section accessibility')
    end=rows[-1];require(end['section_status']=='TICKING'and end['entities_loaded']is True and end['position_ticking']is True and end['tick']==r['saved_time'],'Final exact native publication is not ticking')
  else:
   require(r['complete']is True and job['cursor']==job['restored']==1 and not any(k in job for k in ['repairCargo','repairWorker']),'Original paid repair not complete once')
   require('recovery'not in access and 'tool'not in access and access['backfill']==len(access['parts']),'Native recovery/tool/backfill still pending')
   require(not set(published_ids).intersection(a['entities']),'Previously collected actual native drop still exists')
   tools=[i for i in stock.get('Items',[])if i.get('id')=='minecraft:iron_pickaxe'];require(len(tools)==1 and tools[0]['count']==1 and tools[0].get('components',{})=={'minecraft:damage':w['death_tool_wear']}and r['actual_native_tool_damage']==w['death_tool_wear'],'Same actual native source tool did not return exactly once with original wear')
   for index,part in enumerate(access['parts']):
    expected=part['after']if access['harvested']&(1<<index)else part['before'];p=expected['position'];value=a['block'](p['x'],p['y'],p['z']);require(value['Name']==expected['block']and value.get('Properties',{})==expected['properties'],'Actual stopped native road cover differs')
   target=job['blocks'][0];p=target['position'];require(a['block'](p['x'],p['y'],p['z'])['Name']==target['block'],'Actual restored native original conduit missing')
   require(r['actual_casualty_continuation_complete']is True if phase=='resume'else r['completed_casualty_not_replayed']is True,'Missing actual continuation/no-replay receipt')
  previous=r
 require(len(set(pids))==4 and last['saved_time']-first['work_started']<8000,'Not four independent JVMs within original shared work budget')
 return {'source':source,'run':run,'native_pids':pids,'work_ticks_through_final_reopen':last['saved_time']-first['work_started'],'original_limit':8000,'published_native_items':published_ids,'same_returned_tool_wear':last['actual_native_tool_damage'],'successor_walked_after_reload':reports['resume']['walked_after_reload'],'largest_ordinary_step':max(r['largest_ordinary_step']for r in reports.values()),'normal_native_stops':4}

def main():
 parser=argparse.ArgumentParser();parser.add_argument('--case',type=Path,required=True);parser.add_argument('--repository',type=Path,required=True);parser.add_argument('--output',type=Path,required=True);args=parser.parse_args();case=args.case.resolve();require(not args.output.exists(),'Never replace an earlier independent receipt')
 sys.path.insert(0,str(args.repository/'tools'));from verify_confirmed_cargo_restart import Nbt,nbt,region_chunk
 Nbt.string=lambda self:self.take(self.number('H')).replace(b'\xc0\x80',b'\0').decode('utf8','surrogatepass')
 reports={};processes={};actual={};hashes={};previous=None
 for phase in PHASES:
  root=case/'phase-evidence'/phase;rp=root/f'municipal-road-casualty-{phase}.json';r=json.loads(rp.read_text());reports[phase]=r;pp=root/'process.json';processes[phase]=json.loads(pp.read_text());snapshot=root/'stopped-owner-bytes';wp=root/'road-work-checkpoint.nbt'
  require(sha(wp)==r['witness_sha256'],'Stopped original native witness hash differs');require(sha(root/'prepared-source.json')==processes[phase]['prepared_sha256'],'Native prepared source changed')
  if previous is not None:require(sha(root/'prior-road-work-checkpoint.nbt')==previous['witness_sha256'],'Actual cross-process witness continuity broke')
  for relative,digest in r['owner_sha256'].items():
   p=owned(snapshot,relative);require(sha(p)==digest,'Actual stopped original native owner bytes differ: '+relative);hashes[str(p)]=digest
   if phase=='verify':require(sha(owned(case/'native-world',relative))==digest,'Final actual native world changed after accepted stop')
  w=nbt(wp);services=nbt(snapshot/'data/hunter_society.dat')['data']['huntersgates_society_services'];city=json.loads(services['citylife']);job=next(j for j in city['repairs']if j['id']==r['job']);entities={};chunks={}
  for relative in r['owner_sha256']:
   if not relative.startswith('entities/')or not relative.endswith('.mca'):continue
   path=snapshot/relative;match=re.fullmatch(r'r\.(-?\d+)\.(-?\d+)\.mca',path.name);require(match is not None,'Invalid native entity region name');rx,rz=map(int,match.groups());header=path.read_bytes()[:4096]
   for index in range(1024):
    if int.from_bytes(header[index*4:index*4+3],'big')==0:continue
    chunk=region_chunk(path,rx*32+index%32,rz*32+index//32)
    for e in chunk.get('Entities',[]):
     ident=uid(e['UUID']);require(ident not in entities,'Duplicate actual native entity identity');entities[ident]=e
  def block(x,y,z,snapshot=snapshot,chunks=chunks):
   key=x//16,z//16
   if key not in chunks:chunks[key]=region_chunk(snapshot/f'region/r.{key[0]>>5}.{key[1]>>5}.mca',*key)
   return block_at(chunks[key],x,y,z)
  b=w['source_barrel'];key=b['x']//16,b['z']//16;chunk=region_chunk(snapshot/f'region/r.{key[0]>>5}.{key[1]>>5}.mca',*key);stocks=[e for e in chunk.get('block_entities',[])if(e.get('x'),e.get('y'),e.get('z'))==(b['x'],b['y'],b['z'])and e.get('id')=='minecraft:barrel'];require(len(stocks)==1,'Actual original native source barrel missing')
  actual[phase]={'witness':w,'services':services,'city':city,'job':job,'stock':stocks[0],'body':entities.get(r['worker']),'entities':entities,'block':block,'level_time':nbt(snapshot/'level.dat')['Data']['Time']}
  for path in [rp,pp,wp,root/'prepared-source.json']:hashes[str(path)]=sha(path)
  previous=r
 observed=validate(reports,processes,actual);rejected=0
 mutations=[lambda r,p:r['checkpoint'].update(native_stop_returned=False),lambda r,p:r['published'].update(native_body_ticks_at_first_observation=2),lambda r,p:r['published']['casualty_access']['recovery']['drops'].pop(),lambda r,p:r['resume'].update(original_work_ticks_remaining=8000),lambda r,p:r['verify'].update(completed_casualty_not_replayed=False),lambda r,p:p['resume'].update(source='0'*40),lambda r,p:p['verify'].update(pid=p['checkpoint']['pid']),lambda r,p:r['resume'].update(largest_ordinary_step=1.6),lambda r,p:r['verify'].update(actual_native_tool_damage=0),lambda r,p:r['published']['publication_ownership'][-1].update(visible_same=False)]
 for mutate in mutations:
  rs=copy.deepcopy(reports);ps=copy.deepcopy(processes);mutate(rs,ps)
  try:validate(rs,ps,actual)
  except (ValueError,KeyError):rejected+=1
  else:raise ValueError('Hostile four-process casualty evidence was accepted')
 result={'passed':True,'scope':'Read-only four actual stopped native owner/witness chains, original saved body, real published ItemEntity UUIDs/stacks, same source barrel/tool, physical cover/conduit and original shared work budget. Executed native drivers own per-frame financial/movement assertions. No crash atomicity, unpaid/repeated casualty restart, natural generation, or full combined Citylife acceptance.','observed':observed,'hostile_receipts_rejected':rejected,'sha256':hashes};args.output.write_text(json.dumps(result,indent=2)+'\n');print(json.dumps({k:v for k,v in result.items()if k!='sha256'},indent=2))
if __name__=='__main__':main()
