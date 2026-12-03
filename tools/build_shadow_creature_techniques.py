"""Add only the shikigami techniques with reviewed animated models and implemented roles."""
from pathlib import Path
import json

def main():
    path=Path(__file__).resolve().parents[1]/'addon/src/main/resources/data/huntersgates/powers/catalog.json';catalog=json.loads(path.read_text(encoding='utf-8'))
    moves=[
      {'id':'ten_shadows_round_deer','family':'ten_shadows','name':'Hunter Round Deer','summary':'Round Deer — Ten Shadows',
       'detail':'An attackable licensed animated stag supports the most wounded eligible nearby ally. A finite native-cost activation and bounded recovery pulses prevent a permanent healing pet. Its antlers retain their original animated head attachment. It neither owns powers nor replaces the native SLR shadow army.',
       'color':'DARK_PURPLE','cost':'HIGH','cooldown_ticks':300,'tier':'mastery','npc_mastery':'advanced',
       'operators':[{'type':'summon','entity':'huntersgates:power_summon','model':'stag','mode':'healer','count':1,'duration_ticks':160,'heal':1.5,'damage':0,'health':32}]},
    ]
    ids={a['id']for a in moves}|{'ten_shadows_divine_dogs'};catalog['abilities']=[a for a in catalog['abilities']if a['id']not in ids]+moves
    for ability in catalog['abilities']:
        if ability['id']in {'ten_shadows_1','ten_shadows_authority'}:
            for step in ability['operators']:
                if step['type']=='summon'and step.get('entity')in {'minecraft:wolf','huntersgates:power_summon'}:
                    step.update({'entity':'huntersgates:power_summon','model':'wolf'})
    path.write_text(json.dumps(catalog,indent=2)+'\n',encoding='utf-8',newline='\n');print('Upgraded original Divine Dogs without changing ID/name/cost/timing; registered Round Deer. Remaining shikigami stay pending.')

if __name__=='__main__':main()
