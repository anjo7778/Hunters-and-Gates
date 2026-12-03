"""Import only the reviewed soul sprites from the already pinned MIT visual archive."""
from pathlib import Path
import argparse,copy,hashlib,json,zipfile,struct

EXPECTED='59b1a53e9f152a9dc6059641aacb0dbb73d9eccfecfda3381f0d06a9459e0bd7'
NAMES=('soul_fill_blue.png','soul_outline_blue.png','soul_monster_white.png')

def main():
    p=argparse.ArgumentParser();p.add_argument('archive',type=Path);args=p.parse_args()
    raw=args.archive.read_bytes()
    if hashlib.sha256(raw).hexdigest()!=EXPECTED:raise ValueError('Unreviewed visual archive')
    root=Path(__file__).resolve().parents[1];manifest_path=root/'asset-library/manifest.json'
    manifest=json.loads(manifest_path.read_text(encoding='utf-8'));template=next(a for a in manifest['assets']if a['source']=='FxUndertale')
    with zipfile.ZipFile(args.archive)as archive:
        for name in NAMES:
            source='assets/fx_undertale/textures/gui/sprites/hud/'+name;data=archive.read(source)
            if data[:8]!=b'\x89PNG\r\n\x1a\n':raise ValueError('Not a PNG')
            dest='addon/src/main/resources/assets/huntersgates/textures/entity/sans/'+name
            (root/dest).write_bytes(data);entry=copy.deepcopy(template)
            entry.update({'id':'fx_undertale/textures/soul/'+name,'source_path':source,'original_sha256':hashlib.sha256(data).hexdigest(),
                'path':dest,'sha256':hashlib.sha256(data).hexdigest(),'modifications':[],
                'purpose':'Standalone Sans mechanical soul-state marker; no donor classes, equipment or runtime mod dependency.'})
            manifest['assets']=[a for a in manifest['assets']if a['id']!=entry['id']];manifest['assets'].append(entry)
            print(name,struct.unpack('>II',data[16:24]),entry['sha256'])
    manifest_path.write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf-8',newline='\n')

if __name__=='__main__':main()
