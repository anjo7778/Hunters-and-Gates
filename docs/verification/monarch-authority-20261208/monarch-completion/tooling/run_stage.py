import datetime, hashlib, json, os, shutil, subprocess, sys
from pathlib import Path

root = Path(__file__).resolve().parent.parent
out = root / 'work' / sys.argv[1]
assert shutil.disk_usage(root).free > 1024**3, 'At least 1 GiB workspace reserve is required with JVM temporary files on the separate build-cache drive'
assert shutil.disk_usage(r'E:/CodexBuildCache/gradle/monarch-jvm-tmp').free > 4*1024**3, 'At least 4 GiB build-cache temporary storage is required'
out.mkdir(exist_ok=False)
env = dict(os.environ)
env['JAVA_HOME'] = r'E:\MinecraftTestStudio\prism-sandbox\java\java-runtime-delta'
env['PATH'] = env['JAVA_HOME'] + '/bin;' + env['PATH']
env['GRADLE_USER_HOME'] = r'E:\CodexBuildCache\gradle'
env['JAVA_TOOL_OPTIONS'] = '-XX:ActiveProcessorCount=4 -Djava.io.tmpdir=E:/CodexBuildCache/gradle/monarch-jvm-tmp'
if 'HG_MONARCH_TEST_FILTER' in env:
    env['ORG_GRADLE_PROJECT_gameTestFilter'] = env['HG_MONARCH_TEST_FILTER']
env['GITHUB_SHA'] = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True, encoding='utf-8').strip()
args = sys.argv[2:] or ['compileJava', 'compileTestJava', 'compileGameTestJava', 'test', '--tests', 'com.huntersandgates.monarch.*', '--tests', 'com.huntersandgates.society.NativeMonarchStateTest', 'runMonarchNpcTrialPrefixGameTest']
for argument in args:
    if argument.startswith('-PgameTestFilter='):
        env['ORG_GRADLE_PROJECT_gameTestFilter']=argument.split('=',1)[1]
args=[argument for argument in args if not argument.startswith('-PgameTestFilter=')]
command = [str(root/'addon/gradlew.bat'), '--offline', '--no-daemon', '--no-parallel', '--max-workers=2', '--console=plain', '-Dorg.gradle.jvmargs=-Xmx2G', '-PfullPackRuntime=true'] + args
native = root/'addon/build/gametest-monarch-npc-trial-prefix'
native_tasks={x.lstrip(':') for x in args if x.lstrip(':').startswith('run')}
expects_native=bool(native_tasks & {'runGameTestServer','runMonarchNpcTrialPrefixGameTest','runMonarchAuthorityExpeditionGameTest','runMonarchAuthorityExpiryGameTest'})
if '-PmonarchNpcCompleteTrial=true' in args:
    native = root/'addon/build/gametest-monarch-npc-plague-complete'
elif '-PmonarchNpcFullTrial=true' in args:
    native = root/'addon/build/gametest-monarch-npc-plague-authority'
if '-PmonarchNpcVoidPursuit=true' in args:
    native = root/'addon/build/gametest-monarch-npc-void-pursuit'
if any(x.lstrip(':') == 'runGameTestServer' for x in args):
    native = root/('addon/build/gametest-without-society' if '-PwithoutSociety=true' in args else 'addon/build/gametest-world')
if 'runMonarchAuthorityExpeditionGameTest' in native_tasks:native=root/'addon/build/gametest-monarch-authority-expedition'
if 'runMonarchAuthorityExpiryGameTest' in native_tasks:native=root/'addon/build/gametest-monarch-authority-expiry'
marker = native/'fresh-world.marker'
old_marker = marker.read_bytes() if marker.is_file() else None
xml = native/'gametest-results.xml'
old_xml = (xml.stat().st_mtime_ns, hashlib.sha256(xml.read_bytes()).hexdigest()) if xml.is_file() else None
record = dict(source=env['GITHUB_SHA'], diff=subprocess.check_output(['git', 'diff', 'HEAD'], cwd=root, text=True, encoding='utf-8'), command=command, filter=env.get('ORG_GRADLE_PROJECT_gameTestFilter',''), started=datetime.datetime.now(datetime.timezone.utc).isoformat(), ci_acceptance=False)
(out/'launch.json').write_text(json.dumps(record,indent=2))
with (out/'gradle.log').open('wb') as stream:
    result = subprocess.run(command, cwd=root/'addon', env=env, stdout=stream, stderr=subprocess.STDOUT)
record.update(exit_code=result.returncode, finished=datetime.datetime.now(datetime.timezone.utc).isoformat())
raw_log=(out/'gradle.log').read_text(errors='replace')
if any(message in raw_log for message in ('Diagnostic GameTest filter selected no native tests',
        'Diagnostic GameTest filter is too large','No native GameTest matches')):
    record['verification_error']='Native selection failed; any fallback/default tests do not qualify the requested launch.'
jvm = root/'addon/build/test-results/test'
if jvm.is_dir() and 'test' in args: shutil.copytree(jvm,out/'jvm')
new_xml = (xml.stat().st_mtime_ns, hashlib.sha256(xml.read_bytes()).hexdigest()) if xml.is_file() else None
fresh_native = marker.is_file() and marker.read_bytes() != old_marker and new_xml is not None and new_xml != old_xml
if any(x.lstrip(':') == 'runGameTestServer' for x in args):
    fresh_native = new_xml is not None and new_xml != old_xml
record.update(native_directory=str(native),fresh_native_outputs=fresh_native)
if expects_native and not fresh_native:
    record['verification_error']='No fresh native result was written; Gradle exit alone is not acceptance.'
if fresh_native:
    (out/'native').mkdir()
    for f in native.iterdir():
        if f.is_file() and f.suffix in ('.json','.xml','.marker','.dat','.nbt'): shutil.copyfile(f,out/'native'/f.name)
    if (native/'native-data').is_dir():shutil.copytree(native/'native-data',out/'native/native-data')
    if (native/'logs').is_dir(): shutil.copytree(native/'logs',out/'native/logs')
    saved = native/'world/data/huntersgates_world_powers.dat'
    if saved.is_file(): shutil.copyfile(saved,out/'native'/saved.name)
(out/'launch.json').write_text(json.dumps(record,indent=2))
print('\n'.join((out/'gradle.log').read_text(errors='replace').splitlines()[-22:]))
sys.exit(result.returncode or (2 if record.get('verification_error') else 0))
