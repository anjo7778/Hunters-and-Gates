"""Register authored native skills over the bounded shared formation controller."""
from pathlib import Path
import json

# ID, title, stage, count, shape, aiming, behavior, native cost, cooldown, charge, duration, damage
MOVES=[
 ('twin_blasters','Twin Blasters','intermediate',2,'wall','converge','offense','LOW',100,20,16,8),
 ('quad_blasters','Quad Blasters','intermediate',4,'crossfire','simultaneous','offense','MEDIUM',130,24,18,10),
 ('crossfire','Crossfire','advanced',4,'crossfire','independent','offense','MEDIUM',140,24,20,12),
 ('blaster_barrage','Blaster Barrage','advanced',8,'wedge','sequential','offense','HIGH',200,24,16,11),
 ('tracking_blasters','Tracking Blasters','advanced',4,'wall','tracking','offense','HIGH',180,26,28,12),
 ('blaster_shield','Blaster Shield','advanced',4,'dome','tracking','shield','HIGH',220,18,90,0),
 ('counter_blaster','Counter Blaster','advanced',2,'crossfire','tracking','counter','MEDIUM',180,16,70,16),
 ('orbital_blasters','Orbital Blasters','expert',8,'orbit','independent','offense','HIGH',240,28,32,14),
 ('blaster_formation','Blaster Formation','expert',16,'wedge','independent','offense','APEX',280,32,28,16),
 ('concentrated_judgment','Concentrated Judgment','expert',8,'wall','converge','offense','APEX',260,60,8,32),
 ('blaster_dome','Blaster Dome','master',16,'dome','independent','shield','APEX',320,28,100,0),
 ('blaster_tunnel','Blaster Tunnel','master',32,'tunnel','independent','offense','APEX',340,38,24,18),
 ('judgment_rain','Judgment Rain','transcendent',64,'rain','independent','offense','APEX',440,48,24,20),
]

def main():
    path=Path(__file__).resolve().parents[1]/'addon/src/main/resources/data/huntersgates/powers/catalog.json'
    catalog=json.loads(path.read_text(encoding='utf-8'))
    updated={'sans_'+row[0]for row in MOVES}
    catalog['abilities']=[a for a in catalog['abilities'] if a['id']not in updated]
    for fid,name,stage,count,shape,aim,behavior,cost,cooldown,charge,duration,damage in MOVES:
        description={
          'offense':'Independently animated skulls share native costs and a per-character exposure budget. Rays clip loaded terrain; the actor retains ordinary movement.',
          'shield':'Charged skulls intercept hostile trajectories and a finite number of supported real attacks. Every interception spends a node reaction; reserves, terrain, startup and cooldown remain counters.',
          'counter':'A charged finite guard intercepts a supported attack, then directs a counter beam at its actual attacker. No counter damage is emitted before a real eligible interception.',
        }[behavior]
        step={'type':'beam','visual':'sans_blaster','node_count':count,'columns':8 if count>=32 else min(6,count),
              'spacing':1.25,'formation':shape,'mode':aim,'behavior':behavior,'range':32,
              'damage':damage,'charge_ticks':charge,'duration_ticks':duration,'firing_gap':2}
        if behavior!='offense':step['capacity']=10
        catalog['abilities'].append({'id':'sans_'+fid,'family':'sans','name':'Hunter '+name,'summary':name+' — Sans',
          'detail':description,'color':'LIGHT_PURPLE','cost':cost,'cooldown_ticks':cooldown,
          'tier':'signature'if stage in {'expert','master'}else'mastery','npc_mastery':stage,'operators':[step]})
    path.write_text(json.dumps(catalog,indent=2)+'\n',encoding='utf-8',newline='\n')
    print('Registered 13 additional blaster skills; Blaster Wall retains its existing stable ID.')

if __name__=='__main__':main()
