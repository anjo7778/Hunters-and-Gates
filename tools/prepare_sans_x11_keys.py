"""Stable function keys on the dedicated disposable CI X server only."""
from pathlib import Path
import argparse,json,os,re,subprocess,sys,uuid
import run_sans_native_journey as native

ROOT=Path(__file__).resolve().parents[1]
EXPECTED={191+i:'F'+str(13+i) for i in range(12)}

def keymap(text):
    native.require(isinstance(text,str) and 0<len(text)<=65536,'Bounded original X keymap required')
    result={}
    for line in text.splitlines():
        if not line.strip():continue
        match=re.fullmatch(r'keycode\s+(\d+)\s*=\s*(.*)',line.strip())
        native.require(match is not None,'Malformed original keycode row')
        code=int(match[1]);native.require(8<=code<=255 and code not in result,'Invalid or duplicate native keycode')
        result[code]=match[2].split()
    return result

def verify(text):
    rows=keymap(text)
    native.require(all(rows.get(code) and rows[code][0]==name for code,name in EXPECTED.items()),'Actual disposable X server must expose every original F13-F24 symbol')
    return {str(code):rows[code] for code in EXPECTED}

def command(*args):
    result=subprocess.run(['xmodmap',*args],capture_output=True,text=True,timeout=5)
    native.require(result.returncode==0 and len(result.stdout)+len(result.stderr)<=65536,'Bounded native X keymap command failed')
    return result.stdout

def client_command(original,marker,source,variant):
    """Closed argv/marker validation only; no display, input or process action."""
    native.require(variant in ('standard','titan','levitation','association') and re.fullmatch('[0-9a-f]{40}',source),'Known exact-source visual profile required')
    native.require(marker['source']==source and str(uuid.UUID(marker['owner']))==marker['owner']
            and marker['visual_variant']==variant and marker['native_development']==('master' if variant=='levitation' else 'advanced' if variant=='titan' else 'beginner'),
            'The declared visual profile must use its exact verified original native marker')
    expected=['./gradlew','--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-PfullPackRuntime=true',
              '-PsansRangedClientOwner='+marker['owner'],'-PsansRangedClientVariant='+variant,':runSansRangedClient']
    native.require(original==expected,'Only the exact verified Standard/Titan dedicated client command is allowed')
    return expected

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--source',required=True);parser.add_argument('--variant',choices=('standard','titan','levitation','association'),default='standard');parser.add_argument('command',nargs=argparse.REMAINDER);args=parser.parse_args()
    native.require(os.environ.get('CI')=='true' and os.name=='posix' and re.fullmatch(r':\d+(?:\.\d+)?',os.environ.get('DISPLAY','')),'Dedicated local disposable Linux CI display required')
    native.require(Path.cwd().resolve()==ROOT/'addon' and re.fullmatch('[0-9a-f]{40}',args.source),'Exact dedicated checkout/source required')
    native.exact_source(args.source)
    directory=ROOT/'addon/build'/('sans-ranged-client-ci' if args.variant=='standard' else 'sans-ranged-client-'+args.variant+'-ci');marker=json.loads((directory/'sans-ranged-client.marker.json').read_text())
    original=args.command[1:] if args.command[:1]==['--'] else args.command
    expected=client_command(original,marker,args.source,args.variant)
    path=directory/'x11-function-key-layout.json';native.require(not path.exists(),'Preserve original X layout receipt')
    receipt={'source':args.source,'visual_variant':args.variant,'display':os.environ['DISPLAY'],'status':'running','scope':'Disposable CI keyboard setup before GLFW initialization only; never Windows settings, a Minecraft binding, key press, packet, native cast or rendered acceptance.'}
    native.write(path,receipt)
    try:
        receipt['before']=command('-pke');keymap(receipt['before'])
        changes=[]
        for code,name in EXPECTED.items():changes+=['-e',f'keycode {code} = {name}']
        command(*changes);receipt['after']=command('-pke');receipt['verified']=verify(receipt['after']);receipt['status']='configured_only'
        native.write(path,receipt)
    except BaseException as failure:
        receipt.update(status='failed',failure=str(failure));native.write(path,receipt);raise
    os.execv('./gradlew',expected)

if __name__=='__main__':main()
