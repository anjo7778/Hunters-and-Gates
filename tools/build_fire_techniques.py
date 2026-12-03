"""Authored Fire moves over shared native operations; no terrain fires or replacement mana pool."""
from pathlib import Path
import json

def main():
    path=Path(__file__).resolve().parents[1]/'addon/src/main/resources/data/huntersgates/powers/catalog.json';catalog=json.loads(path.read_text(encoding='utf-8'));moves=[]
    def add(key,title,stage,cost,cooldown,detail,*steps):
        moves.append({'id':'fire_'+key,'family':'fire','name':'Hunter '+title,'summary':title+' — Fire','detail':detail,
            'color':'GOLD','cost':cost,'cooldown_ticks':cooldown,'tier':'transcendence'if stage=='transcendent'else'signature'if stage=='master'else'mastery',
            'npc_mastery':stage,'operators':list(steps)})
    def field(mode,count,shape,damage,charge,duration,height=3):
        return {'type':'field','mode':mode,'node_count':count,'formation':shape,'range':16,'radius':1.7,'height':height,
            'damage':damage,'fire_ticks':60 if damage else 0,'capacity':8,'charge_ticks':charge,'duration_ticks':duration,'pulse_ticks':20}
    add('firebreak','Firebreak','intermediate','MEDIUM',180,'A charged forward arc of four low flame wards intercepts a finite number of real hostile trajectories or supported attacks. Wards consume their own cells and never place burning world blocks.',field('firebreak',4,'front',0,10,120,2.8))
    add('flame_jet','Flame Jet','intermediate','LOW',140,'A collision-safe burst closes a short gap and releases its flame impact only at the actual dash destination. One native payment covers both operations; cancellation removes the pending impact.',
        {'type':'dash','range':6,'duration_ticks':6,'speed':1.1},{'type':'area_attack','radius':3,'damage':4,'fire_ticks':40,'target_limit':6})
    add('flame_pillar','Flame Pillar','advanced','MEDIUM',180,'Raise an anchored five-block column around an eligible visible hostile. Bounded pulses respect terrain, native friendship, wetness, freezing and fire immunity; the column never replaces terrain.',field('pillar',1,'pillar',6,12,80,5))
    add('ash_veil','Ash Veil','advanced','MEDIUM',200,'A short local ash cloud applies owned blindness to eligible hostile occupants. It deals no invented damage, protects native allies and ends its owned status leases on leaving the field, suppression or cleanup.',
        {'type':'domain','mode':'ash','radius':5,'duration_ticks':80,'pulse_ticks':20,'damage':0,'effect':'minecraft:blindness','amplifier':0,'target_limit':6})
    add('kindled_mark','Kindled Mark','advanced','LOW',100,'Place a finite owned ember imprint on an eligible visible hostile. A real column hit can consume it to ignite one nearby visible hostile; placing a mark alone earns no mastery. Wet targets disrupt ignition, and the imprint coexists with soul/gravity controls.',
        {'type':'field_action','mode':'kindle','range':14,'duration_ticks':140})
    add('backdraft_counter','Backdraft Counter','expert','HIGH',240,'Prepare a finite heat guard that mitigates a real incoming blow and returns a bounded portion to a native-valid attacker, igniting that attacker. Existing native guard priorities and reflection-recursion protection remain active.',
        {'type':'barrier','mode':'backdraft','capacity':6,'reflection':.5,'fire_ticks':80,'duration_ticks':80})
    add('warmth_transfer','Warmth Transfer','expert','LOW',140,'Consume a charged owned offensive flame zone to recover the most wounded eligible nearby ally. No owned zone or no wounded ally means no payment. Under Primordial Flame, the extinguished zone becomes a short-lived finite firebreak instead of simply disappearing.',
        {'type':'field_action','mode':'warmth_transfer','range':16,'heal':3})
    add('crown_of_embers','Crown of Embers','master','APEX',320,'Eight separately positioned columns form a finite crown. All columns share one server controller and a per-victim exposure budget rather than multiplying overlapping damage.',field('crown',8,'ring',7,24,180,4))
    add('controlled_firestorm','Controlled Firestorm','master','APEX',380,'A nine-cell forward storm creates a large readable battlefield pattern. Loaded origins, walls, water, freezing, fire immunity and native resource/cooldown rules remain meaningful counters.',field('firestorm',9,'storm',8,30,140,5))
    add('primordial_flame','Primordial Flame','transcendent','APEX',500,'A finite nine-cell dominion spends existing native energy on useful combustion. Steer its open retreat corridor through ordinary aim. Separate ember marks coexist with physical controls; transferring warmth recycles an offensive cell into a finite defensive ward. No terrain fire, free mana or Authority is created.',field('primordial',9,'ring',8,20,300,4))
    ids={a['id']for a in moves};catalog['abilities']=[a for a in catalog['abilities']if a['id']not in ids]+moves
    path.write_text(json.dumps(catalog,indent=2)+'\n',encoding='utf-8',newline='\n');print('Registered ten authored Fire techniques; original native IDs and names retained.')

if __name__=='__main__':main()
