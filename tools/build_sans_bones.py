"""Authored bone techniques, using one shared field controller and native resources."""
from pathlib import Path
import json

MOVES=[
 ('bone_spikes','Bone Spikes','intermediate',4,'spikes','offense','none','LOW',110,12,24,6),
 ('bone_wall','Bone Wall','advanced',8,'wall','shield','root','HIGH',200,12,100,0),
 ('bone_prison','Bone Prison','advanced',8,'prison','offense','root','HIGH',220,16,80,2),
 ('bone_wave','Bone Wave','advanced',8,'wave','offense','none','MEDIUM',160,10,50,6),
 ('bone_armor','Bone Armor','intermediate',4,'armor','shield','none','MEDIUM',200,10,100,0),
 ('blue_bones','Blue Bones','advanced',8,'blue','offense','none','HIGH',220,14,100,7),
 ('bone_storm','Bone Storm','master',32,'storm','offense','none','APEX',300,24,80,8),
 ('autonomous_bone_manipulation','Autonomous Bone Manipulation','master',16,'autonomous','offense','none','APEX',280,18,120,5),
]

def main():
    path=Path(__file__).resolve().parents[1]/'addon/src/main/resources/data/huntersgates/powers/catalog.json'
    catalog=json.loads(path.read_text(encoding='utf-8'));ids={'sans_'+m[0]for m in MOVES}
    catalog['abilities']=[a for a in catalog['abilities']if a['id']not in ids]
    for fid,name,stage,count,pattern,behavior,control,cost,cooldown,charge,duration,damage in MOVES:
        step={'type':'bone_field','node_count':count,'bone_pattern':pattern,'mode':control,'behavior':behavior,
              'range':16,'charge_ticks':charge,'duration_ticks':duration,'damage':damage}
        if behavior=='shield':step['capacity']=8
        detail={
          'blue':'Movement-sensitive bones punish actual movement inside a visible finite blue field. Standing still avoids damage. Semantic blue glow remains readable without changing saved appearance.',
          'prison':'A temporary ring binds valid hostile occupants through a canonical control lease. Boundaries punish contact; interruption, expiry and suppression release the control without permanent world blocks.',
          'wall':'A temporary bone rampart binds hostile contact and intercepts finite supported attacks/projectiles. Allies are protected and no physical blocks or inventory items are created.',
          'armor':'A moving mantle of licensed bone models intercepts finite supported hostile attacks/projectiles. It has a charge window, finite reactions and native mana/cooldown costs.',
          'autonomous':'A manually activated finite field coordinates bones against bounded valid threats. It shares exposure/allocation budgets and uses the existing native decision owner; this is not the complete Absolute Judgment system.',
          'wave':'A visible bounded wave advances over loaded terrain with collision-safe origins and a shared per-victim damage budget.',
          'storm':'A finite rotating bone field controls a bounded region. All visible bones share one server controller and one per-character exposure budget.',
          'spikes':'Licensed bones rise around an aimed loaded ground position; collision, native hostility and bounded shared exposure determine actual damage.',
        }[pattern]
        catalog['abilities'].append({'id':'sans_'+fid,'family':'sans','name':'Hunter '+name,'summary':name+' — Sans',
          'detail':detail,'color':'AQUA'if pattern=='blue'else'LIGHT_PURPLE','cost':cost,'cooldown_ticks':cooldown,
          'tier':'signature'if stage=='master'else'mastery','npc_mastery':stage,'operators':[step]})
    path.write_text(json.dumps(catalog,indent=2)+'\n',encoding='utf-8',newline='\n')
    print('Registered eight bone techniques over the bounded shared controller.')

if __name__=='__main__':main()
