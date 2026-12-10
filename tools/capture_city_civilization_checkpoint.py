"""Archive only actual stopped native checkpoint evidence; never replace a test world."""
from pathlib import Path
import argparse
import hashlib
import importlib.util
import json

SPEC=importlib.util.spec_from_file_location('original_city_placement_reader',Path(__file__).with_name('verify_city_civilization_native.py'))
READER=importlib.util.module_from_spec(SPEC);SPEC.loader.exec_module(READER)

def plain(path):
    for item in (path,*path.parents):
        if item.is_symlink() or (hasattr(item,'is_junction') and item.is_junction()):
            raise ValueError('Native checkpoint evidence cannot use redirected paths')

def capture(result,world,output,source):
    result,world,output=(Path(value).absolute() for value in (result,world,output))
    for path in (result,world,output):plain(path)
    if output==world or output.is_relative_to(world) or world.is_relative_to(output):
        raise ValueError('Evidence must remain separate from the original native world')
    if output.exists():raise FileExistsError('Preserve earlier checkpoint evidence')
    READER.verify(result,world,source,False)
    paths={'city-civilization-native-result.json':result,'world/level.dat':world/'level.dat'}
    paths.update({'world/data/'+name+'.dat':world/'data'/(name+'.dat') for name in READER.OWNERS})
    content={}
    for relative,path in paths.items():
        plain(path)
        if not path.is_file() or path.stat().st_size>16*1024*1024:raise ValueError('Missing or oversized native checkpoint file')
        content[relative]=path.read_bytes()
    output.mkdir(parents=True,exist_ok=False)
    for relative,data in content.items():
        destination=output/relative;destination.parent.mkdir(parents=True,exist_ok=True)
        with destination.open('xb') as target:target.write(data)
    # Both the original stopped bytes and independent copies must still satisfy
    # the unmodified reader. Partial failed snapshots remain, without a manifest.
    READER.verify(result,world,source,False)
    READER.verify(output/'city-civilization-native-result.json',output/'world',source,False)
    for relative,path in paths.items():
        if path.read_bytes()!=content[relative] or (output/relative).read_bytes()!=content[relative]:
            raise ValueError('Native checkpoint changed during evidence capture')
    manifest=dict(schema=1,source=source,scope='evidence_only_not_a_playable_or_reopened_world',
                  files={relative:dict(bytes=len(data),sha256=hashlib.sha256(data).hexdigest()) for relative,data in content.items()})
    with (output/'checkpoint-manifest.json').open('x',encoding='utf-8') as target:json.dump(manifest,target,indent=2)
    return manifest

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('result',type=Path);p.add_argument('--world',type=Path,required=True);p.add_argument('--output',type=Path,required=True);p.add_argument('--source',required=True);a=p.parse_args()
    capture(a.result,a.world,a.output,a.source)
    print('Preserved independent original checkpoint evidence; the actual reopen must use the untouched original world')
