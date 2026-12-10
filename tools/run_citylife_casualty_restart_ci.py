"""Run one immutable ordinary dedicated native casualty restart phase.

The original prepared environment owns class/source/mod/argument hashes.
Every phase has a fresh process, original world, explicit predecessor normal
stop, unchanged native clocks and actual owner-file hashes. Never reset a case.
"""
from pathlib import Path
import argparse,datetime,hashlib,json,os,shutil,subprocess,sys,time,uuid

def sha(path):
    h=hashlib.sha256()
    with path.open('rb') as f:
        for chunk in iter(lambda:f.read(1024*1024),b''):h.update(chunk)
    return h.hexdigest()
def require(ok,message):
    if not ok:raise RuntimeError(message)
def owned(root,relative):
    root=root.resolve();name=Path(relative);p=(root/name).resolve()
    require(not name.is_absolute() and p.is_relative_to(root),'Path escaped its original owner: '+str(relative));return p
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--phase',required=True,choices=['checkpoint','published','resume','verify']);parser.add_argument('--case',type=Path,required=True);parser.add_argument('--prepared',type=Path);parser.add_argument('--java',type=Path)
    args=parser.parse_args();repo=Path(__file__).resolve().parent.parent;prepared=(args.prepared or repo/'addon/build/municipal-conduit-restart').resolve();case=args.case.resolve();manifest_path=prepared/'prepared-source.json';manifest=json.loads(manifest_path.read_text());launch=manifest['launch'];compiled=Path(manifest['compiled_root']).resolve()
    require(manifest['purpose']=='municipal_physical_continuity_restart_v1' and manifest['runtime_profile']=='pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz','Original exact prepared native profile required')
    require(any(k.endswith('/NativeSocietyRoadCasualtyRestartGameTests.class') for k in manifest['compiled_files']),'Actual casualty observer not compiled')
    require(compiled==prepared.parent,'Prepared compiled root mismatch')
    for group,root in [('source_files',repo),('compiled_files',compiled)]:
        for relative,digest in manifest[group].items():require(sha(owned(root,relative))==digest,'Prepared original input changed: '+relative)
    for mod in manifest['runtime_mods']:require(sha(owned(repo/'addon/.runtime-libs',mod['name']))==mod['sha256'],'Pinned runtime changed: '+mod['name'])
    vm=Path(launch['vm_file']).resolve();program=Path(launch['program_file']).resolve();require(vm.parent==compiled/'moddev' and program.parent==compiled/'moddev','Native arguments escaped original compiled owner')
    require(set(launch['argument_files_sha256'])=={str(vm),str(program)},'Native argument authority mismatch')
    for name,digest in launch['argument_files_sha256'].items():require(sha(Path(name))==digest,'Native argument file changed')
    require('-Dhuntersgates.developmentRestart=true' in vm.read_text() and 'neoforge.gameTestServer' not in vm.read_text() and 'forgeserverdev' in program.read_text(),'Ordinary dedicated native Main required')
    require(case.name.startswith('completion-') and all(c.isalnum() or c=='-' for c in case.name),'Explicit owned fresh case name required')
    require(case!=repo and not repo.is_relative_to(case) and not case.is_relative_to(compiled),'Case cannot overwrite source or compiled inputs')
    case.parent.mkdir(parents=True,exist_ok=True);require(shutil.disk_usage(case.parent).free>=4*1024**3,'Native restart guard requires4GiB free; preserve existing worlds')
    if args.phase=='checkpoint':
        require(not case.exists(),'Never reset, overwrite or reuse an existing native case');shutil.copytree(prepared/'template',case);(case/'municipal-run.marker').write_text(str(uuid.uuid4())+'\n');shutil.copyfile(manifest_path,case/'prepared-source.json')
    else:
        previous={'published':'checkpoint','resume':'published','verify':'resume'}[args.phase];prior=json.loads((case/f'municipal-road-casualty-{previous}.json').read_text())
        require(prior.get('status')==('checkpoint_saved' if previous=='checkpoint' else 'passed') and prior.get('native_stop_returned') is True,'Actual predecessor normal native stop required')
        flag={'published':'actual_full_work_native_death_pending','resume':'actual_published_native_item_identities','verify':'actual_casualty_continuation_complete'}[args.phase];require(prior.get(flag) is True,'Actual previous native casualty phase absent: '+flag)
        require(sha(case/'road-work-checkpoint.nbt')==prior['witness_sha256'],'Original native witness changed')
        for relative,digest in prior['owner_sha256'].items():require(sha(owned(case/'native-world',relative))==digest,'Original stopped owner changed before reopen: '+relative)
        require(sha(case/'prepared-source.json')==sha(manifest_path),'Prepared launch changed between native processes')
    phase=case/'phase-evidence'/args.phase;phase.mkdir(parents=True,exist_ok=False);shutil.copyfile(manifest_path,phase/'prepared-source.json')
    if args.phase!='checkpoint':shutil.copyfile(case/'road-work-checkpoint.nbt',phase/'prior-road-work-checkpoint.nbt')
    cp=case/f'launch-classpath-{args.phase}.txt';require(not cp.exists(),'Native phase may not be retried in the same world');cp.write_text('-cp\n"'+os.pathsep.join(launch['classpath']).replace('\\','\\\\').replace('"','\\"')+'"\n')
    java=args.java or Path(os.environ['JAVA_HOME'])/'bin'/('java.exe' if os.name=='nt' else 'java');require(java.is_file(),'Original Java executable unavailable')
    run=(case/'municipal-run.marker').read_text().strip();require(run==str(uuid.UUID(run)),'Original actual run UUID required')
    command=[str(java),'-Xmx3G','-Xms128m','-XX:MaxDirectMemorySize=256m','@'+str(cp),'@'+str(vm),*launch['jvm_provider_arguments'],'-Dhuntersgates.municipalRoadCasualtyRestart=true','-Dhuntersgates.municipalConduitCountryRestart=false','-Dhuntersgates.developmentRestartStage='+args.phase,'-Dhuntersgates.developmentRestartRun='+run,launch['main_class'],'@'+str(program)]
    env=os.environ.copy();env['MOD_CLASSES']=launch['mod_classes'];env['JAVA_TOOL_OPTIONS']='-XX:ActiveProcessorCount=2 -Xms128m';temporary=phase/'temporary';temporary.mkdir();env['TEMP']=env['TMP']=str(temporary);env['JAVA_TOOL_OPTIONS']+=' -Djava.io.tmpdir='+str(temporary)
    process={'phase':args.phase,'source':subprocess.check_output(['git','rev-parse','HEAD'],cwd=repo,text=True).strip(),'started_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'host_sha256':sha(Path(__file__)),'prepared_sha256':sha(manifest_path),'command':command,'scope':'Actual ordinary native dedicated casualty process only; no completion without exact normal-stop/owner receipt'}
    samples=[];stopped_for_resource=False
    with (phase/'process.log').open('wb') as log:
        child=subprocess.Popen(command,cwd=case,env=env,stdout=log,stderr=subprocess.STDOUT);process['pid']=child.pid
        try:
            while child.poll() is None:
                free=shutil.disk_usage(case).free;samples.append({'utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'disk_free':free})
                if free<1024**3:
                    stopped_for_resource=True;child.terminate();break
                try:child.wait(timeout=5)
                except subprocess.TimeoutExpired:pass
            code=child.wait(timeout=30)
        except BaseException:
            if child.poll() is None:child.terminate();child.wait(timeout=30)
            raise
        finally:
            process.update(exit_code=child.returncode,stopped_for_resource=stopped_for_resource,resource_samples=samples,finished_utc=datetime.datetime.now(datetime.timezone.utc).isoformat());(phase/'process.json').write_text(json.dumps(process,indent=2)+'\n')
    require(code==0 and not stopped_for_resource,'Native process failed; keep original world and logs')
    report=case/f'municipal-road-casualty-{args.phase}.json';require(report.is_file(),'No actual normal native stop report');data=json.loads(report.read_text());require(data.get('status')==('checkpoint_saved' if args.phase=='checkpoint' else 'passed') and data.get('native_stop_returned') is True,'Original native stop was not accepted')
    require(sha(case/'road-work-checkpoint.nbt')==data['witness_sha256'],'Stopped witness changed');shutil.copyfile(report,phase/report.name);shutil.copyfile(case/'road-work-checkpoint.nbt',phase/'road-work-checkpoint.nbt')
    total=sum(owned(case/'native-world',relative).stat().st_size for relative in data['owner_sha256']);require(shutil.disk_usage(case).free>=1024**3+total,'Preserve original world; insufficient headroom for stopped-owner evidence')
    for relative,digest in data['owner_sha256'].items():
        original=owned(case/'native-world',relative);require(sha(original)==digest,'Actual stopped native owner differs: '+relative);target=owned(phase/'stopped-owner-bytes',relative);target.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(original,target);require(sha(target)==digest,'Stopped owner evidence copy changed')
    for group,root in [('source_files',repo),('compiled_files',compiled)]:
        for relative,digest in manifest[group].items():require(sha(owned(root,relative))==digest,'Immutable original native inputs changed during process')
    print(json.dumps({'phase':args.phase,'pid':child.pid,'source':process['source'],'normal_native_stop':True,'saved_time':data['saved_time'],'complete':data['complete'],'owned_files':len(data['owner_sha256'])}))
if __name__=='__main__':main()
