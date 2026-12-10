from pathlib import Path
import os,subprocess,sys
root=Path(__file__).resolve().parent.parent
stage,previous=sys.argv[1:]
subprocess.run([sys.executable,str(root/'work/archive-native-solo-world.py'),stage],cwd=root,check=True)
xml=root/'addon/build/gametest-world/gametest-results.xml'
retained=root/'work'/previous/'native/gametest-results.xml'
if xml.exists():
    assert retained.is_file() and xml.read_bytes()==retained.read_bytes(),'Preserve the actual previous report before fresh matrix launch'
    xml.unlink()
env=dict(os.environ)
env['JAVA_HOME']=r'E:\MinecraftTestStudio\prism-sandbox\java\java-runtime-delta'
env['PATH']=env['JAVA_HOME']+'/bin;'+env['PATH']
env['GRADLE_USER_HOME']=r'E:\CodexBuildCache\gradle'
env['JAVA_TOOL_OPTIONS']='-XX:ActiveProcessorCount=4 -Djava.io.tmpdir=E:/CodexBuildCache/gradle/monarch-jvm-tmp'
sys.exit(subprocess.run([sys.executable,str(root/'tools/run_monarch_solo_matrix.py'),str(root/'work'/stage),'--offline'],cwd=root,env=env).returncode)
