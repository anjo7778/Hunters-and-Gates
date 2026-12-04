"""Real bounded dedicated-server smoke test; never upload mods or generated worlds."""
from pathlib import Path
import argparse
import hashlib
import json
import os
import queue
import re
import secrets
import shutil
import subprocess
import sys
import tempfile
import threading
import time
import tomllib
import zipfile
import packlib


WORLD_NAME = 'disposable-ci-world'
STORAGE_ID = 'huntersgates_release:published_pack_reopen'
PERSISTENCE_FILES = ('level.dat', 'data/command_storage_huntersgates_release.dat')
MAX_LOG_BYTES = 16 * 1024 * 1024
NATIVE_MESSAGE = re.compile(r'^\[[^\]\r\n]+\] \[Server thread/INFO\](?: \[[^\]\r\n]+\])?: (.*)$')


def scrub(text):
    text=re.sub(r'(?i)(authorization|access_token|refresh_token|password|secret|api[_-]?key)(\s*[=:]\s*)\S+',r'\1\2[REDACTED]',text)
    text=re.sub(r'(?i)[A-Z]:[\\/]Users[\\/][^\\/\s]+',r'C:/Users/[REDACTED]',text)
    text=re.sub(r'[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}', '[EMAIL]', text)
    text=re.sub(r'\b(?:[0-9]{1,3}\.){3}[0-9]{1,3}\b','[IP]',text)
    text=re.sub(r'\b[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\b','[UUID]',text)
    return text


class NativeServerPass:
    """Observe native command replies; a command echo cannot prove persistence."""
    def __init__(self, phase, witness):
        if phase not in {'initial', 'reopen'} or not re.fullmatch(r'[a-f0-9]{32}', witness):
            raise packlib.PackError('Invalid disposable server pass identity.')
        self.phase, self.witness = phase, witness
        self.ready_at = None
        self.commands = []
        self.replies = []
        self.stopping = self.modified = self.confirmed = self.saved = False

    def observe(self, line, now):
        match = NATIVE_MESSAGE.fullmatch(line.rstrip('\r\n'))
        if not match:
            return
        message = match.group(1)
        if self.ready_at is None and re.search(r'^Done \([0-9.,]+s\)!', message):
            self.ready_at = now
        if not self.commands:
            return
        if self.phase == 'initial' and message == f'Modified storage {STORAGE_ID}':
            if not self.modified:
                self.replies.append(message)
            self.modified = True
        if (message == f'Storage {STORAGE_ID} has the following contents: "{self.witness}"'
                and (self.phase == 'reopen' or self.modified)):
            if not self.confirmed:
                self.replies.append(message)
            self.confirmed = True
        if self.stopping and message == 'Saved the game':
            if not self.saved:
                self.replies.append(message)
            self.saved = True

    def next_commands(self, now):
        if self.ready_at is None:
            return []
        if not self.commands:
            commands = ['list']
            if self.phase == 'initial':
                commands.append(f'data modify storage {STORAGE_ID} witness set value "{self.witness}"')
            commands.append(f'data get storage {STORAGE_ID} witness')
        elif not self.stopping and now - self.ready_at >= 15:
            # Retain the original fifteen-second tick window and clean-stop commands.
            self.stopping = True
            commands = ['save-all flush', 'stop']
        else:
            return []
        self.commands.extend(commands)
        return commands

    def require_complete(self, returncode):
        if self.ready_at is None or not self.stopping or returncode != 0:
            raise packlib.PackError('Dedicated server failed startup or clean shutdown; see logs / crash reports.')
        if not self.confirmed or self.phase == 'initial' and not self.modified:
            raise packlib.PackError(f'{self.phase}: native storage witness was not confirmed.')
        if not self.saved:
            raise packlib.PackError(f'{self.phase}: native save-all flush did not confirm success.')


def saved_world_snapshot(work):
    """Hash the actual saved level and native command storage, without reading a fixture."""
    world = work / WORLD_NAME
    files = {}
    for name in PERSISTENCE_FILES:
        path = packlib.inside(work, world / name)
        if not path.is_file() or not 0 < path.stat().st_size <= MAX_LOG_BYTES:
            raise packlib.PackError('Missing or oversized saved persistence file: ' + name)
        files[name] = {'size': path.stat().st_size, 'sha256': packlib.file_hash(path)}
    return files


def boot_server(java, argfile, work, output, phase, witness, seconds, receipt, *, saved=None):
    """One original bounded server pass, against the same installed directory."""
    observation = NativeServerPass(phase, witness)
    logfile = output / ('server-console.log' if phase == 'initial' else 'server-reopen-console.log')
    receipt.update(phase=phase, world=WORLD_NAME, timeout_seconds=seconds, tick_seconds=15,
                   storage=STORAGE_ID, witness=witness, log=logfile.name, status='fail')
    proc = None
    thread = None
    try:
        if phase == 'reopen':
            before = saved_world_snapshot(work)
            if saved is None or before != saved:
                raise packlib.PackError('Saved level or native storage changed before the reopen process.')
            receipt['saved_world_before_spawn'] = before
        proc = subprocess.Popen([java,'-Xms1G','-Xmx4G','@'+str(argfile),'nogui'],cwd=work,stdin=subprocess.PIPE,
                                stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,encoding='utf-8',errors='replace',bufsize=1)
        receipt['process_id'] = proc.pid
        lines = queue.Queue()
        def reader():
            for line in proc.stdout:
                lines.put(line)
        thread = threading.Thread(target=reader, daemon=True)
        thread.start()
        deadline = time.monotonic() + seconds
        with logfile.open('w', encoding='utf-8') as log:
            total = 0
            while time.monotonic() < deadline:
                try:
                    line = lines.get(timeout=.25)
                except queue.Empty:
                    line = ''
                if line:
                    total += len(line)
                    if total < MAX_LOG_BYTES:
                        log.write(scrub(line))
                        log.flush()
                    observation.observe(line, time.monotonic())
                commands = observation.next_commands(time.monotonic())
                if commands:
                    proc.stdin.write('\n'.join(commands) + '\n')
                    proc.stdin.flush()
                if proc.poll() is not None and not thread.is_alive() and lines.empty():
                    break
            if proc.poll() is None:
                raise packlib.PackError('Server startup / shutdown timed out.')
        observation.require_complete(proc.returncode)
        receipt['status'] = 'pass'
    finally:
        if proc and proc.poll() is None:
            proc.kill()
            proc.wait()
        if thread:
            thread.join(timeout=5)
        if proc:
            proc.stdin.close()
            proc.stdout.close()
        receipt.update(startup=observation.ready_at is not None, commands=observation.commands,
                       native_storage_write=observation.modified, native_witness_confirmed=observation.confirmed,
                       native_save_confirmed=observation.saved, native_replies=observation.replies,
                       exit_code=proc.returncode if proc else None)
        if logfile.is_file():
            receipt['log_sha256'] = packlib.file_hash(logfile)


def qualify_same_world(java, argfile, work, output, seconds, result):
    if (work / WORLD_NAME).exists():
        raise packlib.PackError('The first server pass requires a fresh disposable world.')
    witness = secrets.token_hex(16)
    initial = {}
    result['server_passes'] = [initial]
    boot_server(java, argfile, work, output, 'initial', witness, seconds, initial)
    result['stages'].update(startup='pass', tick_save_shutdown='pass')
    saved = saved_world_snapshot(work)
    result['saved_world_after_initial_shutdown'] = saved
    reopen = {}
    result['server_passes'].append(reopen)
    # No install, file copy, world replacement or witness write occurs between JVMs.
    boot_server(java, argfile, work, output, 'reopen', witness, seconds, reopen, saved=saved)
    result['saved_world_after_reopen_shutdown'] = saved_world_snapshot(work)
    result['stages']['same_world_reopen'] = 'pass'


def run(source, output, eula=False, seconds=240):
    output=Path(output).absolute();output.mkdir(parents=True,exist_ok=True)
    result={'schema':1,'minecraft':'1.21.1','neoforge':None,'status':'error','stages':{},
            'client_gameplay':'not_tested','note':'Two dedicated-server boots, ticking, save and clean shutdown in the same installed world, with a native persisted storage witness; client rendering and mod gameplay need a separate client test.',
            'commit':os.environ.get('GITHUB_SHA'),'mods':[]}
    work=Path(tempfile.mkdtemp(prefix='hunters-gates-ci-')).resolve()
    started=time.monotonic()
    try:
        manifest,lock=packlib.validate(source);result['neoforge']=lock['neoforge'];result['stages']['manifest']='pass'
        result['pack_version'] = manifest['version']
        result['first_party'] = lock.get('first_party', [])
        result['definition_sha256'] = {name: packlib.file_hash(Path(source) / name)
                                       for name in ('manifest.json', 'pack.lock.json')}
        result['tool_sha256'] = {name: packlib.file_hash(Path(__file__).resolve().with_name(name))
                                 for name in ('compatibility.py', 'packlib.py', 'patch_automobility.py')}
        if not eula:raise packlib.PackError('Minecraft EULA acceptance is required for a server test.')
        mods=work/'mods';mods.mkdir()
        for m in packlib.all_mods(lock):
            data=packlib.mod_bytes(m,work/'cache')
            with zipfile.ZipFile(__import__('io').BytesIO(data)) as z:
                name='META-INF/neoforge.mods.toml'
                if name not in z.namelist(): name='META-INF/mods.toml'
                metadata=tomllib.loads(z.read(name).decode())
            result['mods'].append({'name':m['name'],'filename':m['filename'],'size':m['size'],'sha256':m['sha256'],
                                   'mod_ids':[v['modId'] for v in metadata.get('mods',[])], 'side':m['side']})
            if m['side']!='client':(mods/m['filename']).write_bytes(data)
        result['stages']['mod_downloads']='pass'
        for name in lock['overrides']:
            dest=work/name.removeprefix('overrides/');dest.parent.mkdir(parents=True,exist_ok=True)
            dest.write_bytes((Path(source)/name).read_bytes())
        base=f'https://maven.neoforged.net/releases/net/neoforged/neoforge/{lock["neoforge"]}/neoforge-{lock["neoforge"]}-installer.jar'
        installer=packlib.download(base)
        checksum=packlib.download(base+'.sha256',1024).decode().strip().split()[0]
        if not re.fullmatch(r'[a-fA-F0-9]{64}',checksum) or hashlib.sha256(installer).hexdigest()!=checksum.lower():raise packlib.PackError('NeoForge installer digest mismatch.')
        result['installer_sha256'] = hashlib.sha256(installer).hexdigest()
        (work/'installer.jar').write_bytes(installer)
        java=shutil.which('java')
        if not java:raise packlib.PackError('Java 21 is required.')
        result['java_binary_sha256'] = packlib.file_hash(Path(java).resolve())
        p=subprocess.run([java,'-jar','installer.jar','--installServer'],cwd=work,capture_output=True,timeout=300)
        (output/'installer.log').write_text(scrub(p.stdout.decode(errors='replace')+p.stderr.decode(errors='replace')),encoding='utf-8')
        if p.returncode:raise packlib.PackError('NeoForge installer failed. See installer.log.')
        result['stages']['loader_install']='pass'
        (work/'eula.txt').write_text('eula=true\n')
        (work/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=25565\nonline-mode=false\nlevel-name=disposable-ci-world\nview-distance=3\nsimulation-distance=3\nmax-players=1\nenable-query=false\nenable-rcon=false\nspawn-protection=0\n')
        argfile=work/'libraries/net/neoforged/neoforge'/lock['neoforge']/('win_args.txt' if os.name=='nt' else 'unix_args.txt')
        result['launcher_args_sha256'] = packlib.file_hash(argfile)
        qualify_same_world(java, argfile, work, output, seconds, result)
        result['status']='pass'
    except Exception as e:
        result['status']='fail';result['error']=scrub(str(e))
    finally:
        for folder,pattern in [('logs','*.log'),('crash-reports','crash-*.txt')]:
            for f in (work/folder).glob(pattern):
                if f.stat().st_size<=16*1024*1024:
                    dest=output/folder/f.name;dest.parent.mkdir(parents=True,exist_ok=True)
                    dest.write_text(scrub(f.read_text(errors='replace')),encoding='utf-8')
        result['elapsed_seconds']=round(time.monotonic()-started,2)
        (output/'result.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
        (output/'junit.xml').write_text(__import__('xml.etree.ElementTree',fromlist=['Element']).tostring(junit(result),encoding='unicode'))
        # The OS / hosted runner owns this disposable temp directory. Never include it in artifacts.
    print(json.dumps(result,indent=2))
    return result['status']=='pass'


def junit(result):
    from xml.etree.ElementTree import Element,SubElement
    suite=Element('testsuite',name='NeoForge dedicated server',tests='1',failures='0' if result['status']=='pass' else '1')
    case=SubElement(suite,'testcase',name='startup_tick_save_shutdown_and_same_world_reopen',time=str(result['elapsed_seconds']))
    if result['status']!='pass':SubElement(case,'failure',message=result.get('error','Compatibility failed'))
    return suite


if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--source',type=Path,default=Path(__file__).resolve().parents[1])
    p.add_argument('--output',type=Path,required=True);p.add_argument('--accept-eula',action='store_true')
    p.add_argument('--timeout',type=int,default=240);a=p.parse_args()
    sys.exit(0 if run(a.source,a.output,a.accept_eula,a.timeout) else 1)
