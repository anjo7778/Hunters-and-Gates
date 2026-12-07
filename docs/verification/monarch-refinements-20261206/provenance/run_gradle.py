from pathlib import Path
from urllib.parse import urlsplit
import hashlib, json, os, shutil, subprocess, sys
from local_output_paths import ROUTED, EVIDENCE_ROOT, ADDON_BUILD, PROVIDER_BUILD, prepare_output_root
cache=Path(__file__).resolve().parent
root=cache.parent/'hunters-monarchs'
java=cache/'jdk'/'jdk-21.0.13.1+2'
lines=[]
for scheme in ['http','https']:
    proxy=os.environ.get(scheme.upper()+'_PROXY') or os.environ.get(scheme+'_proxy')
    if proxy:
        parsed=urlsplit(proxy)
        if parsed.username or parsed.password: raise RuntimeError('Authenticated proxy requires dedicated handling')
        lines += [f'systemProp.{scheme}.proxyHost={parsed.hostname}',f'systemProp.{scheme}.proxyPort={parsed.port or 80}']
lines += ['systemProp.org.gradle.internal.http.connectionTimeout=15000','systemProp.org.gradle.internal.http.socketTimeout=15000','systemProp.javax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts']
(cache/'gradle'/'gradle.properties').write_text('\n'.join(lines)+'\n')
env=os.environ.copy();env.update(JAVA_HOME=str(java),GRADLE_USER_HOME=str(cache/'gradle'),JAVA_TOOL_OPTIONS='-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts',PATH=str(java/'bin')+os.pathsep+os.environ.get('PATH',''))
limits=[]
if ROUTED:prepare_output_root()
if os.environ.get('HG_NATIVE_HEAP_MIB'):
    native_heap=int(os.environ['HG_NATIVE_HEAP_MIB'])
    gradle_heap=int(os.environ.get('HG_GRADLE_HEAP_MIB','768'))
    processors=int(os.environ.get('HG_NATIVE_PROCESSORS','2'))
    workers=int(os.environ.get('HG_GRADLE_WORKERS','2'))
    client_heap=int(os.environ['HG_CLIENT_HEAP_MIB']) if os.environ.get('HG_CLIENT_HEAP_MIB') else None
    if not (1024<=native_heap<=4096 and 512<=gradle_heap<=2048 and 1<=processors<=8 and 1<=workers<=4):
        raise ValueError('Runtime caps outside this local runner\'s bounded range')
    if client_heap is not None and not 1024<=client_heap<=4096:raise ValueError('Client heap cap outside reviewed range')
    gc_path=Path(os.environ.get('HG_NATIVE_GC_LOG',str(cache/'bounded-native-gc.log'))).resolve()
    if not (cache in gc_path.parents or ROUTED and EVIDENCE_ROOT in gc_path.parents) or any(c in str(gc_path) for c in "'\n\r$"):
        raise ValueError('GC receipt must be a safe path in the approved owned evidence roots')
    routing=r"""gradle.beforeProject { p ->
    if (p.rootProject.projectDir.canonicalPath != '@SOURCE@') throw new GradleException('Unexpected source project for local routing')
    if (p.path == ':') p.layout.buildDirectory.set(new File('@ADDON@'))
    else if (p.path == ':wukongProvider') p.layout.buildDirectory.set(new File('@PROVIDER@'))
    else throw new GradleException('Unexpected subproject for local routing')
}
""".replace('@SOURCE@',str(root/'addon')).replace('@ADDON@',str(ADDON_BUILD)).replace('@PROVIDER@',str(PROVIDER_BUILD)) if ROUTED else ''
    def runtime_task(name,heap,kind):
        return r"""            if (name == '@TASK@') {
                minHeapSize = '256m'
                maxHeapSize = '@HEAP@m'
                jvmArgs '-XX:ActiveProcessorCount=@CPUS@', '-XX:+PrintCommandLineFlags',
                        '-Xlog:gc=info,gc+heap=info:file=@GC@:utctime,uptime,pid,level,tags'
                doFirst {
                    logger.lifecycle('HG_LOCAL_@KIND@_LIMITS heapMiB=@HEAP@ processors=@CPUS@')
                    new File('@RECEIPT@').text = groovy.json.JsonOutput.toJson([task: name,
                        minHeapSize: minHeapSize, maxHeapSize: maxHeapSize,
                        resourceJvmArgs: allJvmArgs.findAll { it.startsWith('-Xmx') || it.startsWith('-Xms') || it.startsWith('-XX:ActiveProcessorCount=') || it.startsWith('-Xlog:gc=') }]) + '\n'
                }
            }
""".replace('@TASK@',name).replace('@HEAP@',str(heap)).replace('@CPUS@',str(processors)).replace('@GC@',str(gc_path)).replace('@KIND@',kind.upper()).replace('@RECEIPT@',str(gc_path.parent/(kind+'-launch-settings.json')))
    body=r"""gradle.projectsEvaluated {
    new File('@PID@').text = groovy.json.JsonOutput.toJson([
        pid: java.lang.ProcessHandle.current().pid(), observedBy: 'owned local Gradle init script'
    ]) + '\n'
    new File('@PATHS@').text = groovy.json.JsonOutput.toJson(rootProject.allprojects.collectEntries { p ->
        [(p.path): [sourceProjectDir: p.projectDir.absolutePath, buildDirectory: p.layout.buildDirectory.get().asFile.absolutePath]]
    }) + '\n'
    allprojects {
        tasks.withType(org.gradle.api.tasks.JavaExec).configureEach {
@RUNTIME@        }
    }
}
""".replace('@PID@',str(gc_path.parent/'owned-gradle-process.json')).replace('@PATHS@',str(gc_path.parent/'effective-build-paths.json'))
    canonical=(cache/'canonical-runtime-paths.gradle.template').read_text().replace('@CACHE@',str(cache)).replace('@EVIDENCE@',str(gc_path.parent)) if ROUTED else ''
    body=body.replace('@RUNTIME@',canonical+runtime_task('runGameTestServer',native_heap,'native')+(runtime_task('runClientSmoke',client_heap,'client') if client_heap is not None else ''))
    init=cache/'bounded-native-runtime.gradle'
    init.write_text('// Local invocation-only resource/output settings; no repository or gameplay inputs are edited.\n'+routing+body)
    if os.environ.get('HG_NATIVE_GC_LOG'):shutil.copy2(init,gc_path.parent/'local-native-runtime.gradle')
    limits=['-Dorg.gradle.jvmargs=-Xmx%sm -XX:ActiveProcessorCount=%s' % (gradle_heap,processors),'--max-workers='+str(workers),'--init-script',str(init)]
    print('HG_LOCAL_RUNTIME_CAPS '+json.dumps({'native_heap_mib':native_heap,'native_processors':processors,'gradle_heap_mib':gradle_heap,'gradle_workers':workers,'client_heap_mib':client_heap,'native_gc_log':str(gc_path),'routed_outputs':ROUTED,'init_sha256':hashlib.sha256(init.read_bytes()).hexdigest()}),flush=True)
if ROUTED:limits.append('--no-build-cache')
command=['./gradlew','--no-daemon','--console=plain',*limits,*sys.argv[1:]]
if os.environ.get('HG_NATIVE_GC_LOG'):
    from owned_process_memory import run_owned
    result=run_owned(command,root/'addon',env,Path(os.environ['HG_NATIVE_GC_LOG']).parent)
else:result=subprocess.call(command,cwd=root/'addon',env=env)
raise SystemExit(result)
