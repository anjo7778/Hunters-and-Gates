"""Import only the two visually reviewed CC0 animal models and their useful animations."""
from pathlib import Path
import argparse,hashlib,json
from convert_creature_assets import convert

ROOT=Path(__file__).resolve().parents[1]
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('source_directory',type=Path);args=parser.parse_args()
    candidates=json.loads((ROOT/'asset-library/candidates/creature-models.json').read_text(encoding='utf-8'))
    candidates['status']='reviewed_packaged_animals_and_unshipped_research_candidates'
    manifest_path=ROOT/'asset-library/manifest.json';manifest=json.loads(manifest_path.read_text(encoding='utf-8'))
    manifest['assets']=[a for a in manifest['assets']if a.get('source')!='Quaternius Animated Animals']
    notice=(args.source_directory/'animals_license.txt').read_bytes()
    if b'CC0 1.0 Universal'not in notice or b'@Quaternius'not in notice:raise ValueError('Missing original artist CC0 notice')
    for folder in (ROOT/'asset-library/licenses',ROOT/'addon/src/main/resources/META-INF/licenses'):
        (folder/'Quaternius-Animated-Animals-CC0.txt').write_bytes(notice)
    for name in ('wolf','stag'):
        origin=next(a for a in candidates['assets']if a['name']==name)
        relative=f'addon/src/main/resources/assets/huntersgates/meshes/creatures/{name}.json';destination=ROOT/relative
        convert(args.source_directory/(name+'.gltf'),name,destination)
        manifest['assets'].append({'id':'quaternius/animated_animals/'+name,'source':'Quaternius Animated Animals',
            'source_url':origin['pack_url'],'download_file_url':origin['source_url'],'source_path':name+'.gltf',
            'author':'Quaternius','license':'CC0-1.0','license_verified':True,'license_evidence':origin['license_evidence'][1],
            'attribution':'CC0 requires no attribution. Voluntary credit: animated animal model and original animations by Quaternius.',
            'source_archive_sha256':origin['sha256'],'original_sha256':origin['sha256'],'path':relative,
            'sha256':hashlib.sha256(destination.read_bytes()).hexdigest(),
            'modifications':['Extracted original triangle geometry, skin weights and material colors; converted selected authored idle/walk/attack animation transforms into bounded 20 Hz joint frames.','Retained the stag antlers as a rigid head attachment. No source scripts, donor code or additional animations packaged.'],
            'purpose':'Animated power summon presentation; no equippable item or donor mod dependency. Minecraft acceptance tracked separately.'})
        origin['status']='converted_visual_candidate_pending_minecraft_acceptance';origin['redistribution']='reviewed_CC0_geometry_and_three_useful_animations_only'
    for name in ('frog','dragon','goleling'):
        origin=next(a for a in candidates['assets']if a['name']==name)
        origin['status']='inspected_rejected_for_reference_power_visuals';origin['redistribution']='not_packaged'
        origin['decision']='The cartoon silhouette does not fit the intended reference shikigami/dragon/golem; retain only research provenance.'
    manifest_path.write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf-8',newline='\n')
    (ROOT/'asset-library/candidates/creature-models.json').write_text(json.dumps(candidates,indent=2)+'\n',encoding='utf-8',newline='\n')

if __name__=='__main__':main()
