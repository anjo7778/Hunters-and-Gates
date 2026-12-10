"""Run three bounded ordinary Minecraft processes in a new disposable world.
Uses the existing verified ModDev launcher; retains original player files/logs.
"""
from pathlib import Path
import argparse,hashlib,json,os,shutil,subprocess,time,uuid
from run_workshop_restart import atomic_json,committed_source
from verify_workshop_restart import ROOT,bounded,digest,require,verify_manifest
from verify_shared_progression_journey import STAGES,SCOPE,verify
import adopt_shared_progression

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--source',required=True);p.add_argument('--output',type=Path,required=True)
    p.add_argument('--heap-mib',type=int,default=2048);a=p.parse_args()
    require(1024<=a.heap_mib<=4096,'Bounded native heap required')
    source,mode=committed_source(a.source);output=a.output.resolve();require(not output.exists(),'Retain prior evidence')
    prepared=ROOT/'addon/build/workshop-restart';manifest_path=prepared/'prepared-source.json';manifest=verify_manifest(manifest_path,ROOT)
    raw=json.loads(bounded(manifest_path,16*1024*1024));config=raw['launch']
    for name in ('tools/run_shared_progression_journey.py','tools/verify_shared_progression_journey.py',
                 'addon/src/gameTest/java/com/huntersandgates/test/NativeProgressionJourneyServer.java'):
        require(name in raw['source_files'],'Prepared source omitted journey input '+name)
    require(any(k.endswith('/NativeProgressionJourneyServer.class') for k in raw['compiled_files']),'Native checkpoint server was not compiled')
    vm=Path(config['vm_file']);program=Path(config['program_file'])
    require('forgeserverdev' in bounded(program).decode() and 'neoforge.gameTestServer' not in bounded(vm).decode(),'Ordinary dedicated Main required')
    java=Path(os.environ['JAVA_HOME'])/'bin'/('java.exe' if os.name=='nt' else 'java');require(java.is_file(),'Java 21 required')
    run=str(uuid.uuid4());root=ROOT/'addon/build/shared-progression-journey'/run
    require(not output.is_relative_to(root),'Evidence output must be separate')
    shutil.copytree(prepared/'template',root);require(not (root/'native-world').exists(),'Fresh isolated native world required')
    (root/'progression-journey.marker').write_text(run+'\n',encoding='ascii')
    cp=root/'classpath.txt';cp.write_text('-classpath\n"'+os.pathsep.join(config['classpath']).replace('\\','/')+'"\n',encoding='utf-8')
    host={'schema':1,'status':'running','source':source,'source_mode':mode,'scope':SCOPE,'run':run,
          'prepared_manifest_sha256':manifest['sha256'],'processes':[],'native_player_files':{}}
    shutil.copyfile(manifest_path,root/'prepared-source.json');failure=None
    try:
        for stage in STAGES:
            committed_source(source);require(verify_manifest(manifest_path,ROOT)['sha256']==manifest['sha256'],'Prepared native source changed')
            if stage=='adopted':
                receipt=adopt_shared_progression.adopt(root/'native-world',root/'verified-backup',True,
                    invoke=lambda world,backup,apply: adopt_shared_progression.native(world,backup,apply,
                        gradle_args=('-PfullPackRuntime=true','-PcityRuntime=true','-PtransportRuntime=true')))
                atomic_json(root/'adoption.json',receipt)
                require(receipt.get('status')=='ADOPTED_FOR_NEXT_START','Offline adoption did not run')
                shutil.copyfile(root/'native-world/data/huntersgates_world_powers.dat',root/'adopted-policy.dat')
            command=[str(java),f'-Xmx{a.heap_mib}m','-Xms256m','-XX:ActiveProcessorCount=4','-XX:MaxDirectMemorySize=256m',
                     '@'+str(cp),'@'+str(vm),*config['jvm_provider_arguments'],'-Dhuntersgates.workshopRestart=false',
                     '-Dhuntersgates.progressionJourney=true','-Dhuntersgates.progressionJourneyStage='+stage,
                     '-Dhuntersgates.progressionJourneyRun='+run,'-Dhuntersgates.progressionJourneySource='+source,
                     config['main_class'],'@'+str(program)]
            env=os.environ.copy();env['MOD_CLASSES']=config['mod_classes'];began=time.monotonic()
            row={'stage':stage,'timed_out':False};host['processes'].append(row);log=root/(stage+'-console.log')
            print(stage+': actual native numerical checkpoint process',flush=True)
            with log.open('wb') as stream:
                process=subprocess.Popen(command,cwd=root,env=env,stdin=subprocess.DEVNULL,stdout=stream,stderr=subprocess.STDOUT);row['pid']=process.pid
                try:row['exit_code']=process.wait(timeout=300)
                except subprocess.TimeoutExpired:
                    row['timed_out']=True;process.kill();row['exit_code']=process.wait(timeout=30);raise
                except BaseException:
                    if process.poll() is None:process.kill()
                    row['exit_code']=process.wait(timeout=30);raise
                finally:row['wall_seconds']=time.monotonic()-began
            row['log_sha256']=digest(log);require(row['exit_code']==0,'Native process failed '+stage)
            result=json.loads(bounded(root/(stage+'-result.json')));require(result.get('status')=='passed','Native checkpoint assertions failed '+stage)
            target=root/'player-files'/stage;target.mkdir(parents=True)
            files={}
            for checkpoint in result['checkpoints'].values():
                name=checkpoint['uuid']+'.dat';original=root/'native-world/playerdata'/name
                shutil.copyfile(original,target/name);files[name]=digest(original)
            host['native_player_files'][stage]=files;atomic_json(root/'host-result.json',host)
        host['status']='passed';atomic_json(root/'host-result.json',host)
        atomic_json(root/'qualification.json',verify(root/'host-result.json',source,'Windows' if os.name=='nt' else 'Linux'))
    except BaseException as e:
        failure=e;host['status']='failed';host['failure']=str(e);atomic_json(root/'host-result.json',host)
    finally:
        shutil.copytree(root,output);print('Native progression evidence: '+str(output/'host-result.json'),flush=True)
    if failure:raise failure

if __name__=='__main__':main()
