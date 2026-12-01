"""Import only the reviewed CC0 sprites required by the new family renderers."""
from pathlib import Path
import argparse,hashlib,json,zipfile
ROOT=Path(__file__).resolve().parents[1]
NAMES=('flame_01','smoke_07','slash_01','twirl_01','dirt_01','light_01','trace_01')
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('archive',type=Path);args=parser.parse_args()
    manifest_path=ROOT/'asset-library/manifest.json';manifest=json.loads(manifest_path.read_text())
    template=next(a for a in manifest['assets'] if a['source']=='Kenney Particle Pack')
    archive_hash=hashlib.sha256(args.archive.read_bytes()).hexdigest()
    with zipfile.ZipFile(args.archive) as archive:
        for name in NAMES:
            path='addon/src/main/resources/assets/huntersgates/textures/particle/kenney_'+name+'.png'
            source='PNG (Transparent)/'+name+'.png';data=archive.read(source)
            assert data.startswith(b'\x89PNG\r\n\x1a\n') and len(data)<4_000_000
            record=dict(template);record.update(id='kenney/'+name,path=path,source_path=source,sha256=hashlib.sha256(data).hexdigest(),original_sha256=hashlib.sha256(data).hexdigest(),source_archive_sha256=archive_hash,modifications=[],purpose='Active family spell geometry, trails, flame, dust and transformation effects.')
            destination=ROOT/path;destination.parent.mkdir(parents=True,exist_ok=True);destination.write_bytes(data)
            manifest['assets']=[a for a in manifest['assets'] if a['path']!=path];manifest['assets'].append(record)
    manifest_path.write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf-8',newline='\n')
    print('Imported seven reviewed CC0 family-effect sprites; no donor mod code.')
if __name__=='__main__':main()
