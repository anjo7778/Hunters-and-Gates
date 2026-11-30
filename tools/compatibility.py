"""Real bounded dedicated-server smoke test; never upload mods or generated worlds."""
from pathlib import Path
import argparse
import hashlib
import json
import os
import queue
import re
import shutil
import subprocess
import sys
import tempfile
import threading
import time
import tomllib
import zipfile
import packlib


def scrub(text):
    text=re.sub(r'(?i)(authorization|access_token|refresh_token|password|secret|api[_-]?key)(\s*[=:]\s*)\S+',r'\1\2[REDACTED]',text)
    text=re.sub(r'(?i)[A-Z]:[\\/]Users[\\/][^\\/\s]+',r'C:/Users/[REDACTED]',text)
    text=re.sub(r'[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}', '[EMAIL]', text)
    text=re.sub(r'\b(?:[0-9]{1,3}\.){3}[0-9]{1,3}\b','[IP]',text)
    text=re.sub(r'\b[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\b','[UUID]',text)
    return text


def run(source, output, eula=False, seconds=240):
    output=Path(output).absolute();output.mkdir(parents=True,exist_ok=True)
    result={'schema':1,'minecraft':'1.21.1','neoforge':None,'status':'error','stages':{},
            'client_gameplay':'not_tested','note':'Dedicated-server startup, ticking, save and clean shutdown; client rendering and mod gameplay need a separate client test.',
            'commit':os.environ.get('GITHUB_SHA'),'mods':[]}
    work=Path(tempfile.mkdtemp(prefix='hunters-gates-ci-')).resolve()
    proc=None;started=time.monotonic()
    try:
        manifest,lock=packlib.validate(source);result['neoforge']=lock['neoforge'];result['stages']['manifest']='pass'
        if not eula:raise packlib.PackError('Minecraft EULA acceptance is required for a server test.')
        mods=work/'mods';mods.mkdir()
        for m in packlib.all_mods(lock):
            data=packlib.mod_bytes(m,work/'cache')
            with zipfile.ZipFile(__import__('io').BytesIO(data)) as z:
                name='META-INF/neoforge.mods.toml'
                if name not in z.namelist(): name='META-INF/mods.toml'
                metadata=tomllib.loads(z.read(name).decode())
            result['mods'].append({'name':m['name'],'sha256':m['sha256'],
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
        (work/'installer.jar').write_bytes(installer)
        java=shutil.which('java')
        if not java:raise packlib.PackError('Java 21 is required.')
        p=subprocess.run([java,'-jar','installer.jar','--installServer'],cwd=work,capture_output=True,timeout=300)
        (output/'installer.log').write_text(scrub(p.stdout.decode(errors='replace')+p.stderr.decode(errors='replace')),encoding='utf-8')
        if p.returncode:raise packlib.PackError('NeoForge installer failed. See installer.log.')
        result['stages']['loader_install']='pass'
        (work/'eula.txt').write_text('eula=true\n')
        (work/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=25565\nonline-mode=false\nlevel-name=disposable-ci-world\nview-distance=3\nsimulation-distance=3\nmax-players=1\nenable-query=false\nenable-rcon=false\nspawn-protection=0\n')
        argfile=work/'libraries/net/neoforged/neoforge'/lock['neoforge']/('win_args.txt' if os.name=='nt' else 'unix_args.txt')
        proc=subprocess.Popen([java,'-Xms1G','-Xmx4G','@'+str(argfile),'nogui'],cwd=work,stdin=subprocess.PIPE,
                              stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,encoding='utf-8',errors='replace',bufsize=1)
        lines=queue.Queue()
        def reader():
            for line in proc.stdout:lines.put(line)
        thread=threading.Thread(target=reader,daemon=True);thread.start()
        ready=None;stopping=False;deadline=time.monotonic()+seconds
        with (output/'server-console.log').open('w',encoding='utf-8') as log:
            total=0
            while time.monotonic()<deadline:
                try:line=lines.get(timeout=.25)
                except queue.Empty:line=''
                if line:
                    total+=len(line)
                    if total<16*1024*1024:log.write(scrub(line));log.flush()
                    if re.search(r'Done \([0-9.,]+s\)!',line):
                        ready=time.monotonic();result['stages']['startup']='pass'
                        proc.stdin.write('list\n');proc.stdin.flush()
                if ready and not stopping and time.monotonic()-ready>=15:
                    proc.stdin.write('save-all flush\nstop\n');proc.stdin.flush();stopping=True
                if proc.poll() is not None and not thread.is_alive() and lines.empty():break
            if proc.poll() is None:proc.kill();proc.wait();raise packlib.PackError('Server startup / shutdown timed out.')
        if not ready or not stopping or proc.returncode:raise packlib.PackError('Dedicated server failed startup or clean shutdown; see logs / crash reports.')
        result['stages']['tick_save_shutdown']='pass';result['status']='pass'
    except Exception as e:
        result['status']='fail';result['error']=scrub(str(e))
    finally:
        if proc and proc.poll() is None:proc.kill();proc.wait()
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
    case=SubElement(suite,'testcase',name='startup_tick_save_shutdown',time=str(result['elapsed_seconds']))
    if result['status']!='pass':SubElement(case,'failure',message=result.get('error','Compatibility failed'))
    return suite


if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--source',type=Path,default=Path(__file__).resolve().parents[1])
    p.add_argument('--output',type=Path,required=True);p.add_argument('--accept-eula',action='store_true')
    p.add_argument('--timeout',type=int,default=240);a=p.parse_args()
    sys.exit(0 if run(a.source,a.output,a.accept_eula,a.timeout) else 1)
