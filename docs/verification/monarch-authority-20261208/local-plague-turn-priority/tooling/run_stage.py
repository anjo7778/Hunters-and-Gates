import datetime, hashlib, json, os, shutil, subprocess, sys
from pathlib import Path

root = Path(__file__).resolve().parent.parent
out = root / 'work' / sys.argv[1]
out.mkdir(exist_ok=False)
env = dict(os.environ)
env['JAVA_HOME'] = r'E:\MinecraftTestStudio\prism-sandbox\java\java-runtime-delta'
env['PATH'] = env['JAVA_HOME'] + '/bin;' + env['PATH']
env['GRADLE_USER_HOME'] = r'E:\CodexBuildCache\gradle'
env['JAVA_TOOL_OPTIONS'] = '-XX:ActiveProcessorCount=4'
if 'HG_MONARCH_TEST_FILTER' in env:
    env['ORG_GRADLE_PROJECT_gameTestFilter'] = env['HG_MONARCH_TEST_FILTER']
env['GITHUB_SHA'] = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip()
args = sys.argv[2:] or ['compileJava', 'compileTestJava', 'compileGameTestJava', 'test', '--tests', 'com.huntersandgates.monarch.*', '--tests', 'com.huntersandgates.society.NativeMonarchStateTest', 'runMonarchNpcTrialPrefixGameTest']
command = [str(root/'addon/gradlew.bat'), '--offline', '--no-daemon', '--no-parallel', '--max-workers=2', '--console=plain', '-Dorg.gradle.jvmargs=-Xmx2G', '-PfullPackRuntime=true'] + args
native = root/'addon/build/gametest-monarch-npc-trial-prefix'
if any(x.lstrip(':') == 'runGameTestServer' for x in args):
    native = root/'addon/build/gametest-world'
marker = native/'fresh-world.marker'
old_marker = marker.read_bytes() if marker.is_file() else None
xml = native/'gametest-results.xml'
old_xml = (xml.stat().st_mtime_ns, hashlib.sha256(xml.read_bytes()).hexdigest()) if xml.is_file() else None
record = dict(source=env['GITHUB_SHA'], diff=subprocess.check_output(['git', 'diff', 'HEAD'], cwd=root, text=True), command=command, filter=env.get('ORG_GRADLE_PROJECT_gameTestFilter',''), started=datetime.datetime.now(datetime.timezone.utc).isoformat(), ci_acceptance=False)
(out/'launch.json').write_text(json.dumps(record,indent=2))
with (out/'gradle.log').open('wb') as stream:
    result = subprocess.run(command, cwd=root/'addon', env=env, stdout=stream, stderr=subprocess.STDOUT)
record.update(exit_code=result.returncode, finished=datetime.datetime.now(datetime.timezone.utc).isoformat())
jvm = root/'addon/build/test-results/test'
if jvm.is_dir() and 'test' in args: shutil.copytree(jvm,out/'jvm')
new_xml = (xml.stat().st_mtime_ns, hashlib.sha256(xml.read_bytes()).hexdigest()) if xml.is_file() else None
fresh_native = marker.is_file() and marker.read_bytes() != old_marker
if any(x.lstrip(':') == 'runGameTestServer' for x in args):
    fresh_native = new_xml is not None and new_xml != old_xml
record.update(native_directory=str(native),fresh_native_outputs=fresh_native)
if fresh_native:
    (out/'native').mkdir()
    for f in native.iterdir():
        if f.is_file() and f.suffix in ('.json','.xml','.marker'): shutil.copyfile(f,out/'native'/f.name)
    if (native/'logs').is_dir(): shutil.copytree(native/'logs',out/'native/logs')
    saved = native/'world/data/huntersgates_world_powers.dat'
    if saved.is_file(): shutil.copyfile(saved,out/'native'/saved.name)
(out/'launch.json').write_text(json.dumps(record,indent=2))
print('\n'.join((out/'gradle.log').read_text(errors='replace').splitlines()[-22:]))
sys.exit(result.returncode)
