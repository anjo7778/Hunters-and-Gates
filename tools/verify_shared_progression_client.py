"""Verify actual rendered native stat checkpoints and original packet allocation.
This does not qualify earned levels, raycast input targeting or Sans redesign.
"""
from pathlib import Path
import hashlib
import json
import math
import os
import re
import stat

from verify_native_gui_text import _decode_png

ROOT=Path(__file__).resolve().parents[1]
LEVELS=(10,50,100,250,1000,10000,100000,1000000)
WINDOW='com.nexs.sls.client.hud.StatusWindow'
FIELDS={'strength','agility','perception','vitality','intelligence','points'}
BANK=6_000_000_003

def require(value,message):
    if not value: raise ValueError(message)

def unique(pairs):
    result={}
    for key,value in pairs:
        require(key not in result,'Duplicate evidence field: '+key)
        result[key]=value
    return result

def read(path,limit):
    path=Path(path);info=path.lstat()
    require(stat.S_ISREG(info.st_mode) and not getattr(info,'st_file_attributes',0)&0x400,'Linked or irregular evidence')
    require(0<info.st_size<=limit,'Missing or oversized evidence')
    with path.open('rb') as stream: data=stream.read(limit+1)
    require(len(data)==info.st_size and len(data)<=limit,'Evidence changed while reading')
    return data

def digits(text): return re.sub(r'[^0-9]','',re.sub('§.','',text))

def verify(evidence,expected,*,allow_diagnostic=False):
    evidence=Path(evidence)
    result=json.loads(read(evidence/'result.json',32*1024*1024),object_pairs_hook=unique)
    diagnostic=result.get('status')=='focused_passed' and result.get('verification_scope') in {'focused_progression_hud','focused_progression_both'}
    complete=result.get('status')=='passed' and result.get('verification_scope','full')=='full'
    require(result.get('source_commit')==expected and (complete or allow_diagnostic is True and diagnostic),
            'Unsuccessful, focused-instead-of-complete or wrong-source native client')
    probe=result.get('shared_progression_hud',{})
    require(probe.get('restored') is True,'Original state was not restored')
    rows=probe.get('checkpoints',{})
    require(set(rows)==set(map(str,LEVELS)),'Missing or additional native progression checkpoint')
    screenshots=result.get('screenshots',{})
    hashes=set()
    for level in LEVELS:
        row=rows[str(level)]
        require(row.get('level')==level and row.get('gui_scale')==2 and row.get('native_window')==WINDOW,'Wrong native window, level or GUI scale')
        require(type(row.get('draw_calls')) is int and row['draw_calls']>=2,'Native renderer did not draw real frames')
        texts=row.get('rendered_text',{})
        require(set(texts)==FIELDS and all(type(value) is str and value for value in texts.values()),'Missing actual native render strings')
        require(digits(texts['points'])==str(BANK),'Native point text narrowed the actual bank')
        fitted=row.get('fitted_text',{})
        require(set(fitted)==FIELDS,'Missing actual glyph-bound observations')
        for field in FIELDS:
            fit=fitted[field]
            require(type(fit.get('glyph_pixels')) is int and fit['glyph_pixels']>0
                    and all(type(fit.get(key)) in (int,float) and math.isfinite(fit[key]) and fit[key]>0
                            for key in ('scale','width','maximum')),'Invalid actual glyph bounds')
            require(abs(fit['width']-fit['glyph_pixels']*fit['scale'])<=1e-6
                    and fit['width']<=fit['maximum']+1e-6,'Actual native text overflows its cell')
            require(digits(fit.get('text',''))==digits(texts[field]),'Observed glyph text lost native digits')
        require(row.get('points_before')==BANK and row.get('points_after')==BANK-1
                and row.get('perception_before')==level and row.get('perception_after')==level+1,'Original allocation owner did not spend exactly one native point')
        require(row.get('native_mp_unchanged') is True and row.get('unrelated_progression_unchanged') is True
                and row.get('native_mp_before')==123 and row.get('native_mp_after')==123
                and row.get('native_max_xp')==16*level+8,'Native resource or unrelated progression changed')
        require(row.get('input')=='actual native UIElement activation; no mouse-raycast claim','Unexpected allocation input path')
        name='shared_progression_status_'+str(level)
        require(row.get('screenshot')==name+'.png','Unexpected native capture identity')
        capture=screenshots.get(name,{})
        require(capture.get('filename')==name+'.png' and type(capture.get('render_frame')) is int
                and capture['render_frame']>0 and capture.get('gui_hidden') is False,'Missing actual visible capture frame')
        data=read(evidence/(name+'.png'),40*1024*1024)
        checksum=hashlib.sha256(data).hexdigest()
        require(checksum==capture.get('sha256'),'Changed native framebuffer bytes')
        width,height,channels,pixels=_decode_png(data)
        require((capture.get('width'),capture.get('height'))==(width,height)
                and (capture.get('gui_width'),capture.get('gui_height'))==((width+1)//2,(height+1)//2),'Actual framebuffer GUI scale is not 2')
        colors=set()
        for line in pixels:
            colors.update(tuple(line[i:i+3]) for i in range(0,len(line),channels))
            if len(colors)>64: break
        require(len(colors)>64,'Blank or materially empty native capture')
        hashes.add(checksum)
    require(len(hashes)==len(LEVELS),'Reused framebuffer evidence for different stat checkpoints')
    return {'status':'focused_passed' if diagnostic else 'passed','source_commit':expected,'native_checkpoints':len(LEVELS),
            'scope':'actual controlled SLS render, native packet and stat allocation; no earned-level or raycast-input claim'}

if __name__=='__main__':
    import argparse
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--evidence',type=Path,default=ROOT/'addon/build/client-test-world/client-evidence')
    parser.add_argument('--diagnostic',action='store_true',help='Validate only the explicitly focused HUD receipt; never a full-client pass')
    args=parser.parse_args()
    print(json.dumps(verify(args.evidence,os.environ.get('GITHUB_SHA','local'),allow_diagnostic=args.diagnostic),indent=2))
