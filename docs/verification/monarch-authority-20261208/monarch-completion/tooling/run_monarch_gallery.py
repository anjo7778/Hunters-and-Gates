from pathlib import Path
import datetime,hashlib,json,os,shutil,subprocess,sys
root=Path(__file__).resolve().parent.parent
sys.path.insert(0,str(root/'tools'))
from verify_monarch_gallery import MONARCH_IDS,verify
stage=sys.argv[1];out=root/'work'/stage;out.mkdir(exist_ok=False)
source=subprocess.check_output(['git','rev-parse','HEAD'],cwd=root,text=True,encoding="utf-8").strip()
env=dict(os.environ);env['JAVA_HOME']=r'E:\MinecraftTestStudio\prism-sandbox\java\java-runtime-delta'
env['PATH']=env['JAVA_HOME']+'/bin;'+env['PATH'];env['GRADLE_USER_HOME']=r'E:\CodexBuildCache\gradle'
env['JAVA_TOOL_OPTIONS']='-XX:ActiveProcessorCount=4 -Djava.io.tmpdir=E:/CodexBuildCache/gradle/monarch-jvm-tmp';env['GITHUB_SHA']=source
selected=','.join(sorted(MONARCH_IDS))
env['ORG_GRADLE_PROJECT_clientSmokeGallery']=selected
command=[str(root/'addon/gradlew.bat'),'--offline','--no-daemon','--no-parallel','--max-workers=2','--console=plain',
         '-Dorg.gradle.jvmargs=-Xmx2G','-PfullPackRuntime=true',':runClientSmoke']
record=dict(source=source,selection=sorted(MONARCH_IDS),command=command,started=datetime.datetime.now(datetime.timezone.utc).isoformat(),
            diff=subprocess.check_output(['git','diff','HEAD'],cwd=root,text=True,encoding="utf-8"),scope='focused_actual_monarch_client_rendering')
(out/'launch.json').write_text(json.dumps(record,indent=2)+'\n',encoding='utf-8')
with (out/'gradle.log').open('wb') as stream:result=subprocess.run(command,cwd=root/'addon',env=env,stdout=stream,stderr=subprocess.STDOUT)
record.update(exit_code=result.returncode,finished=datetime.datetime.now(datetime.timezone.utc).isoformat())
native=root/'addon/build/client-gallery-test-world'
if (native/'client-evidence').is_dir():shutil.copytree(native/'client-evidence',out/'client-evidence')
if (native/'logs').is_dir():shutil.copytree(native/'logs',out/'logs')
try:
    if result.returncode:raise ValueError('The actual client launch failed')
    verified=verify(out/'client-evidence',source)
    (out/'independent-audit.json').write_text(json.dumps(verified,indent=2)+'\n',encoding='utf-8')
    print(json.dumps(verified,indent=2))
except Exception as error:record['verification_error']=str(error);print('Unverified actual rendering:',error)
(out/'launch.json').write_text(json.dumps(record,indent=2)+'\n',encoding='utf-8')
print('\n'.join((out/'gradle.log').read_text(errors='replace').splitlines()[-12:]))
sys.exit(result.returncode or (2 if record.get('verification_error') else 0))
