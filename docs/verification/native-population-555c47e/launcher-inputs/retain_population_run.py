"""Retain a completed native population attempt without modifying its source or world."""
import argparse,gzip,hashlib,json,shutil,subprocess,sys
from pathlib import Path

def sha(path):return hashlib.sha256(path.read_bytes()).hexdigest()
def write(path,value):path.write_text(json.dumps(value,indent=2)+"\n")
def main():
 p=argparse.ArgumentParser();p.add_argument('--repo',required=True,type=Path);p.add_argument('--run',required=True);p.add_argument('--prefix',required=True,type=Path);p.add_argument('--output',required=True,type=Path);a=p.parse_args()
 repo=a.repo.resolve();directory=repo/'addon/build'/('city-population-native-'+a.run);prefix=a.prefix.resolve();out=a.output.resolve()
 if out.exists():raise SystemExit('Preserve existing retained evidence')
 launch=json.loads(Path(str(prefix)+'-launch.json').read_text());assert 'exit_code' in launch,'Wait for normal launcher completion'
 source=subprocess.check_output(['git','rev-parse','HEAD'],cwd=repo,text=True).strip();assert source==launch['source'] and not subprocess.check_output(['git','status','--porcelain'],cwd=repo,text=True).strip()
 out.mkdir(parents=True);payloads=[]
 def retain(path,rel,compress=False):
  if not path.exists():return
  dest=out/rel;dest.parent.mkdir(parents=True,exist_ok=True);raw=path.read_bytes();dest.write_bytes(gzip.compress(raw,mtime=0) if compress else raw)
  payloads.append({'original':str(path),'retained':rel,'original_sha256':hashlib.sha256(raw).hexdigest(),'retained_sha256':sha(dest)})
 for file in directory.glob('population-*.json'):retain(file,file.name+'.gz' if file.name=='population-source.json' else file.name,file.name=='population-source.json')
 for suffix,rel,compress in [('.log','native-runtime.log.gz',True),('-memory.jsonl','native-memory.jsonl.gz',True),('-launch.json','launch.json',False)]:retain(Path(str(prefix)+suffix),rel,compress)
 for file in (directory/'population-original-owners').rglob('*.dat'):retain(file,'original-owners/'+file.relative_to(directory/'population-original-owners').as_posix())
 runtime=Path(__file__).resolve().parent
 for name in ['monitor_native_run.py','run_regional_gradle.py','declared-artifacts.init.gradle','retain_population_run.py']:retain(runtime/name,'launcher-inputs/'+name)
 world=directory/'world';world_files={f.relative_to(world).as_posix():{'bytes':f.stat().st_size,'sha256':sha(f)} for f in sorted(world.rglob('*')) if f.is_file()}
 write(out/'world-file-sha256.json',{'world':str(world),'files':world_files,'total_files':len(world_files),'total_bytes':sum(f['bytes'] for f in world_files.values())})
 sys.path.insert(0,str(repo/'tools'));import verify_native_population as checker
 input_check={}
 try:input_check={'status':'verified',**checker.verify_inputs(directory,repo,repo/'addon/build',repo/checker.BUILT_PROVIDER,source)}
 except Exception as error:input_check={'status':'rejected','reason':str(error)}
 write(out/'source-input-check.json',input_check)
 try:result=checker.verify(directory,source,repo)
 except Exception as error:result={'status':'rejected','reason':str(error)}
 write(out/'independent-check.json',result)
 report=json.loads((directory/'population-fresh.json').read_text()) if (directory/'population-fresh.json').is_file() else {}
 samples=[json.loads(line) for line in Path(str(prefix)+'-memory.jsonl').read_text().splitlines()];memory={}
 for sample in samples:
  for row in sample.get('processes',[]):
   item=memory.setdefault(row['role'],{'pids':set(),'peak_rss_kib':0,'max_observed_hwm_kib':0});item['pids'].add(row['pid'])
   for original,target in [('VmRSS','peak_rss_kib'),('VmHWM','max_observed_hwm_kib')]:
    if row.get(original):item[target]=max(item[target],int(row[original].split()[0]))
 for row in memory.values():row['pids']=sorted(row['pids'])
 summary={'source':source,'run':a.run,'phase':report.get('phase'),'qualification':report.get('status','not_executed'),'failure':report.get('failure'),'launcher_exit_code':launch['exit_code'],'elapsed_seconds':launch['elapsed_seconds'],'termination':launch['termination'],'declared_scene_chunks':len(report.get('chunks',[])),'observed_native_doors':report.get('observed_native_doors',[]),'observed_walks':len(report.get('walks',[])),'resource_samples':len(samples),'memory_by_role':memory,'minimum_mem_available_kib':min(int(s['MemAvailable'].split()[0]) for s in samples if s.get('MemAvailable')),'measurement_limits':launch['measurement_limits'],'source_inputs':input_check,'independent_check':result,'retained_payloads':payloads,'world_file_count':len(world_files),'world_file_bytes':sum(v['bytes'] for v in world_files.values())}
 write(out/'summary.json',summary)
 (out/'SHA256SUMS').write_text(''.join(sha(f)+'  '+f.relative_to(out).as_posix()+'\n' for f in sorted(out.rglob('*')) if f.is_file() and f.name!='SHA256SUMS'))
 print(json.dumps({k:summary[k] for k in ['source','run','qualification','failure','launcher_exit_code','elapsed_seconds','source_inputs','independent_check']}))
if __name__=='__main__':main()
