"""Extract reviewed MIT wing art and convert its model description; no donor Java is bundled."""
from pathlib import Path
import argparse,hashlib,json,re,zipfile
ROOT=Path(__file__).resolve().parents[1]
COMMIT='174929878d09490b012dbfa4e8d23d56f02b5add'
ARCHIVE='8147df5fe15def72904e1712afb410f78dc24a41ae3353879f299de120c4213d'

def number(value):return float(value.strip().rstrip('Ff'))
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('archive',type=Path);args=parser.parse_args()
    archive=args.archive.read_bytes();assert hashlib.sha256(archive).hexdigest()==ARCHIVE
    z=zipfile.ZipFile(args.archive);prefix='Wings-'+COMMIT+'/'
    source='src/main/java/me/paulf/wings/client/model/ModelWingsAvian.java';text=z.read(prefix+source).decode()
    parts={}
    for match in re.finditer(r'ModelRenderer (\w+) = new ModelRenderer\(this(?:, (\d+), (\d+))?\);',text):parts[match[1]]={'name':match[1],'parent':'root','uv':[int(match[2] or 0),int(match[3] or 0)],'offset':[0,0,0]}
    for match in re.finditer(r'(\w+)\.setPos\(([^)]+)\);',text):
        if match[1] in parts:parts[match[1]]['offset']=[number(v) for v in match[2].split(',')]
    for match in re.finditer(r'(\w+)\.addBox\(([^)]+)\);',text):
        values=[number(v) for v in match[2].split(',')];parts[match[1]]['cube']=values[:6]
    for match in re.finditer(r'add3DTexture\((\w+), ([^;]+)\);',text):
        values=[number(v) for v in match[2].split(',')];parts[match[1]]['sheet']=values
    for match in re.finditer(r'(\w+)\.addChild\((\w+)\);',text):
        if match[2] in parts:parts[match[2]]['parent']=match[1]
    assert len(parts)==16 and all('cube' in part or 'sheet' in part for part in parts.values())
    # Parent order is explicit and the renderer animates only these visual bones.
    model={'schema':1,'texture_size':[64,64],'parts':list(parts.values())}
    manifest_path=ROOT/'asset-library/manifest.json';manifest=json.loads(manifest_path.read_text())
    def save(path,data,origin,modifications):
        dest=ROOT/path;dest.parent.mkdir(parents=True,exist_ok=True);dest.write_bytes(data)
        record={'id':'wings/'+dest.name,'source':'Wings','source_url':'https://github.com/pau101/Wings/tree/'+COMMIT,'source_path':origin,'author':'Paul Fulham (pau101)','license':'MIT','license_verified':True,'license_evidence':'https://github.com/pau101/Wings/blob/'+COMMIT+'/LICENSE.md','attribution':'Copyright (c) 2018 Paul Fulham; retain MIT notice.','source_archive_sha256':ARCHIVE,'original_sha256':hashlib.sha256(z.read(prefix+origin)).hexdigest(),'path':path,'sha256':hashlib.sha256(data).hexdigest(),'modifications':modifications,'purpose':'Animated visual mantle wings only; no flight system, equipment, donor class or mod dependency.'}
        manifest['assets']=[a for a in manifest['assets'] if a['path']!=path];manifest['assets'].append(record)
    for kind in ['angel','fire','evil','dragon']:
        origin='src/main/resources/assets/wings/textures/entity/'+kind+'_wings.png'
        save('addon/src/main/resources/assets/huntersgates/textures/entity/forms/'+kind+'_wings.png',z.read(prefix+origin),origin,[])
    save('addon/src/main/resources/assets/huntersgates/meshes/wing_rig.json',(json.dumps(model,indent=2)+'\n').encode(),source,['Converted original visual model offsets, cubes and UV sheets into declarative geometry; no donor Java code or flight mechanics.'])
    license=z.read(prefix+'LICENSE.md')
    for name in ['asset-library/licenses/Wings-MIT.txt','addon/src/main/resources/META-INF/licenses/Wings-MIT.txt']:
        path=ROOT/name;path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(license)
    manifest_path.write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf-8',newline='\n')
    print('Imported four wing textures and the converted 16-part visual rig, with MIT notices.')
if __name__=='__main__':main()
