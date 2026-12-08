from pathlib import Path, PurePosixPath
import collections, hashlib, json, re, stat, xml.etree.ElementTree as E, zipfile
import argparse
parser=argparse.ArgumentParser(description='Verify retained source-bound City Recovery CI artifacts')
parser.add_argument('--root',type=Path,default=Path(__file__).resolve().parent,help='Evidence directory to verify; reports/extracted members are written there')
root=parser.parse_args().root.resolve()
source='81679334eaf1d4c98d56b022017c26df95b47470'
plan=json.loads((root/'expected-plan.json').read_text())
required=[case for cases in plan.values() for case in cases]
def sha(data):return hashlib.sha256(data).hexdigest()
audits=[]
for metadata_path in sorted(root.glob('artifact-*.json'), key=lambda p:int(p.stem.split('-')[1])):
    record=json.loads(metadata_path.read_text());m=record['metadata'];job=record['job']
    number=int(metadata_path.stem.split('-')[1]);expected=plan[str(number)]
    audit={'shard':number,'artifact_id':m['id'],'artifact_name':m['name'],'source':source,'errors':[],'cases':[],'job_id':job['id'],'job_conclusion':job['conclusion']}
    def require(condition,message):
        if not condition:audit['errors'].append(message)
    require(m['name']==f'city-recovery-batched-{number}-{source}','Artifact name/source does not match')
    require(m['workflow_run']['id']==48111412719 and m['workflow_run']['head_sha']==source,'Artifact run/source metadata differs')
    require(job['name']==f'recovery-batch ({number})' and job['conclusion']=='success','Corresponding shard job did not succeed')
    steps={step['name']:step for step in job.get('steps',[])}
    for name in ['Verify exact source and runner contract','Prepare pinned full-pack dependencies once for this worker','Run exact native cases in separate disposable worlds','Retain individual source-bound native diagnostics']:
        require(steps.get(name,{}).get('conclusion')=='success',f'Required job step not successful: {name}')
    path=Path(record['zip'])
    if not path.is_absolute():path=root/path
    data=path.read_bytes()
    require(len(data)==m['size_in_bytes'] and 'sha256:'+sha(data)==m['digest'],'Original ZIP size/digest mismatch')
    audit['zip']={'file':path.relative_to(root).as_posix(),'bytes':len(data),'sha256':sha(data),'api_digest_verified':len(data)==m['size_in_bytes'] and 'sha256:'+sha(data)==m['digest']}
    destination=root/'extracted'/f'shard-{number}'
    with zipfile.ZipFile(path) as z:
        names=z.namelist()
        require(len(names)==len(set(names)),'ZIP contains duplicate member names')
        safe_zip=len(names)==len(set(names))
        for info in z.infolist():
            rel=PurePosixPath(info.filename)
            safe=not rel.is_absolute() and '..' not in rel.parts and not stat.S_ISLNK(info.external_attr>>16)
            require(safe,'Unsafe ZIP path/type')
            safe_zip=safe_zip and safe
        if not safe_zip:
            audit['audit_passed']=False
            (root/f'shard-{number}-audit.json').write_text(json.dumps(audit,indent=2)+'\n')
            audits.append(audit)
            continue
        for info in z.infolist():
            if info.is_dir():continue
            p=destination/info.filename;p.parent.mkdir(parents=True,exist_ok=True)
            raw=z.read(info.filename)
            if p.exists():require(p.read_bytes()==raw,'Previously retained original differs: '+info.filename)
            else:p.write_bytes(raw)
        summary=json.loads(z.read('summary.json'))
        require(summary.get('source')==source and summary.get('shard')==number,'Summary source/shard differs')
        require(summary.get('required')==expected,'Summary omitted/reordered/added required cases')
        results=summary.get('results',[])
        require([r.get('case') for r in results]==expected,'Summary results do not contain all required cases exactly in order')
        actual_dirs={n.split('/')[0] for n in names if '/' in n}
        require(actual_dirs==set(expected),'Native evidence directories are not exact required cases')
        for case in expected:
            entry={'case':case,'source':source,'errors':[]}
            def demand(condition,message):
                if not condition:entry['errors'].append(message)
            try:
                result_bytes=z.read(case+'/result.json');result=json.loads(result_bytes)
                xml=z.read(case+'/gametest-results.xml');log=z.read(case+'/native.log')
                parsed=E.fromstring(xml);nodes=list(parsed.iter('testcase'));text=log.decode('utf-8',errors='replace')
                demand(result.get('source')==source and result.get('case')==case,'Case result source/name differs')
                demand(result.get('passed') is True and result.get('timed_out') is False and result.get('exit_code')==0,'Case process did not pass without timeout at exit0')
                matching=[r for r in results if r.get('case')==case]
                demand(len(matching)==1 and matching[0]==result,'Per-case result disagrees with summary')
                demand(len(nodes)==1,'Native XML does not contain exactly one testcase')
                failures=[]
                if len(nodes)==1:
                    demand(nodes[0].get('name','').casefold() in [case,'huntersgates:'+case],'Native XML case name differs')
                    failures=[{'kind':child.tag,'message':child.get('message'),'text':child.text} for child in nodes[0] if child.tag in ['failure','error','skipped']]
                    demand(not failures,'Native XML contains failure/error/skipped')
                observations={'world_chunks_saved':'ThreadedAnvilChunkStorage (world): All chunks are saved' in text,'chunk_save_precedes_shutdown':0 <= text.rfind('ThreadedAnvilChunkStorage (world): All chunks are saved') < text.rfind('All dimensions are saved') < text.rfind('Game test server shutting down'),'all_dimensions_saved':'All dimensions are saved' in text,'native_server_shutdown':'Game test server shutting down' in text,'gradle_success':'BUILD SUCCESSFUL' in text,'one_required_native_test_passed':'All 1 required tests passed' in text,'one_native_case_completed':bool(re.search(r'\b1 GAME TESTS COMPLETE\b',text))}
                for key,value in observations.items():demand(value,'Missing native log witness: '+key)
                entry.update({'result':result,'xml_cases':len(nodes),'xml_failures':failures,'native_log_observations':observations,'xml_timestamps':[s.get('timestamp') for s in parsed.iter('testsuite') if s.get('timestamp')],'files':{name:{'file':(destination/case/name).relative_to(root).as_posix(),'bytes':len(raw),'sha256':sha(raw)} for name,raw in [('result.json',result_bytes),('gametest-results.xml',xml),('native.log',log)]}})
            except Exception as e:entry['errors'].append(type(e).__name__+': '+str(e))
            entry['audit_passed']=not entry['errors']
            audit['cases'].append(entry)
        audit['summary_file']={'file':(destination/'summary.json').relative_to(root).as_posix(),'sha256':sha(z.read('summary.json'))}
    audit['audit_passed']=not audit['errors'] and len(audit['cases'])==len(expected) and all(c['audit_passed'] for c in audit['cases'])
    audit['fresh_world_basis']='The exact-source job runs the unchanged CI-only runner: absent original world/evidence/archive checks precede each process, and that world is renamed into the unique shard/case archive before a passing result is recorded. Every case has separate retained startup/result/XML/logs. World region files are not included in these artifacts.'
    (root/f'shard-{number}-audit.json').write_text(json.dumps(audit,indent=2)+'\n')
    audits.append(audit)
seen=[c['case'] for a in audits for c in a['cases']]
passing=[c['case'] for a in audits if a.get('audit_passed') for c in a['cases'] if c.get('audit_passed')]
errors=[{'shard':a['shard'],'errors':a['errors'],'cases':[{'case':c['case'],'errors':c['errors'],'xml_failures':c.get('xml_failures')} for c in a['cases'] if c['errors']]} for a in audits if a['errors'] or any(c['errors'] for c in a['cases'])]
run=json.loads((root/'run-current.json').read_text()) if (root/'run-current.json').exists() else None
complete=len(audits)==13 and len(seen)==51 and len(set(seen))==51 and set(seen)==set(required) and len(passing)==51 and not errors and run is not None and run.get('status')=='completed' and run.get('conclusion')=='success' and run.get('head_sha')==source and run.get('id')==48111412719 and run.get('run_attempt')==1
aggregate={'schema':1,'run_id':48111412719,'source':source,'source_tree':'7ba63e7eb2156229bab58baa10f1435527772518','required_shards':13,'required_cases':51,'audited_shards':len(audits),'observed_cases':len(seen),'passing_audited_cases':len(passing),'missing_shards':sorted(set(range(1,14))-{a['shard'] for a in audits}),'missing_cases':[c for c in required if c not in seen],'duplicate_cases':{k:v for k,v in collections.Counter(seen).items() if v>1},'errors':errors,'complete':complete,'overall_workflow':None if run is None else {'status':run.get('status'),'conclusion':run.get('conclusion'),'head_sha':run.get('head_sha'),'id':run.get('id'),'run_attempt':run.get('run_attempt')},'shards':[{'shard':a['shard'],'artifact_id':a['artifact_id'],'audit_passed':a.get('audit_passed',False),'case_count':len(a['cases'])} for a in audits],'qualification_scope':'The required component matrix only. This does not prove generated-city disaster recovery, all physical transport, sustained replenishment, independent crash/restart durability, or combined food/native-locker integration.'}
(root/'aggregate-audit.json').write_text(json.dumps(aggregate,indent=2)+'\n')
print(json.dumps({k:aggregate[k] for k in ['run_id','source','audited_shards','observed_cases','passing_audited_cases','missing_shards','errors','complete']},indent=2))
