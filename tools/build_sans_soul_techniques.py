"""Distinct native soul, gravity and movement techniques; no equipment or new resource pool."""
from pathlib import Path
import json

def main():
    path=Path(__file__).resolve().parents[1]/'addon/src/main/resources/data/huntersgates/powers/catalog.json'
    catalog=json.loads(path.read_text(encoding='utf-8'));moves=[]
    def add(key,name,stage,cost,cooldown,detail,*steps):
        moves.append({'id':'sans_'+key,'family':'sans','name':'Hunter '+name,'summary':name+' — Sans','detail':detail,
            'color':'AQUA','cost':cost,'cooldown_ticks':cooldown,'tier':'signature'if stage=='master'else'mastery',
            'npc_mastery':stage,'operators':list(steps)})
    def control(mode,duration,damage=0):return {'type':'control','mode':mode,'range':16,'duration_ticks':duration,'damage':damage}
    add('blue_soul','Blue Soul','advanced','MEDIUM',160,
        'A visible licensed blue soul marks a finite downward-gravity lease. Upward motion is constrained while ordinary horizontal movement remains available. Cleanup removes the marker and stops the imposed force.',control('blue_soul',100))
    add('soul_slam','Soul Slam','advanced','HIGH',180,
        'Commit a native-valid soul strike and a finite downward impulse. The target keeps native collision and damage protections; this does not replace blocks or teleport a victim through terrain.',control('soul_slam',35,6))
    add('gravity_reversal','Gravity Reversal','expert','HIGH',220,
        'Reverse a bounded target gravity interval, lifting at most three blocks through loaded unobstructed space. No permanent no-gravity flag or flight state is written.',control('gravity_reverse',60))
    add('soul_immobilization','Soul Immobilization','expert','HIGH',200,
        'A short visible soul binding suppresses horizontal movement through an owned transient attribute lease. Expiry, suppression, invalid targets and lifecycle cleanup restore native movement.',control('soul_lock',40))
    add('chain_shortcut','Chain Shortcut','expert','HIGH',220,
        'Three consecutive short native teleports share one resource payment. Every segment validates loaded footing and collision; an unsafe segment is skipped without crossing walls.',
        *[{'type':'teleport','range':4}for _ in range(3)])
    add('emergency_shortcut','Emergency Shortcut','expert','HIGH',300,
        'Prepare one finite emergency response to a lethal or critical-health hostile hit. Teleport only to a loaded supported escape position; no safe route means the hit is not prevented.',
        {'type':'automatic_defense','mode':'emergency_shortcut','duration_ticks':180,'range':6,'capacity':1024,'count':1,'chance':1})
    add('instinctive_dodge','Instinctive Dodge','expert','HIGH',220,
        'Prepare at most two collision-safe evasions against real hostile damage, with a recovery interval. The native stance has finite duration, mana and cooldown; standing in blocked terrain is not immunity.',
        {'type':'automatic_defense','mode':'sans_dodge','duration_ticks':120,'range':1.5,'capacity':12,'count':2,'chance':1})
    add('karmic_retribution','Karmic Retribution','expert','HIGH',260,
        'Place a visible finite retribution lease on a valid hostile. Bounded attributed pulses use native damage protection and cease when the source, target or policy becomes invalid; no arbitrary health or progression rewrite.',control('karma',120))
    add('judgment_domain','Judgment Domain','master','APEX',360,
        'A finite visible local judgment field applies bounded hostile damage and renewed blue-soul gravity to eligible occupants. Allies are protected; leaving the radius or ending the lease removes its control.',
        {'type':'domain','mode':'judgment','radius':8,'duration_ticks':140,'pulse_ticks':20,'damage':3,'target_limit':8})
    ids={a['id']for a in moves};catalog['abilities']=[a for a in catalog['abilities']if a['id']not in ids]+moves
    path.write_text(json.dumps(catalog,indent=2)+'\n',encoding='utf-8',newline='\n');print('Registered nine authored soul/gravity/movement techniques.')

if __name__=='__main__':main()
