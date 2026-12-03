"""Authored projected-weapon techniques; retain every historical native ID and name."""
from pathlib import Path
import json

def main():
    path=Path(__file__).resolve().parents[1]/'addon/src/main/resources/data/huntersgates/powers/catalog.json'
    catalog=json.loads(path.read_text(encoding='utf-8'));moves=[]
    def add(key,title,stage,cost,cooldown,detail,*operators):
        moves.append({'id':'arsenal_'+key,'family':'spirit_arsenal','name':'Hunter '+title,
            'summary':title+' — Spirit Arsenal','detail':detail,'color':'AQUA','cost':cost,'cooldown_ticks':cooldown,
            'tier':'transcendence'if key=='infinite_blade_dominion'else'signature'if stage in {'master','transcendent'}else'mastery',
            'npc_mastery':stage,'operators':list(operators)})
    def formation(mode,count,shape,damage,charge,duration,capacity=8):
        return {'type':'formation','behavior':'armament','mode':mode,'node_count':count,'formation':shape,
            'columns':8,'spacing':1.1,'damage':damage,'charge_ticks':charge,'duration_ticks':duration,
            'range':24,'speed':1.2,'capacity':capacity}
    add('blade_guard','Blade Guard','intermediate','MEDIUM',180,
        'Four conserved projected blades orbit as finite guards. A real hostile trajectory or supported melee blow consumes one blade; projections never become inventory items.',
        formation('guard',4,'orbit',0,10,100,6))
    add('recall','Arsenal Recall','intermediate','NOMINAL',80,
        'Recall the remaining in-flight, pinned or ready blades from existing owned formations. A recalled blade leaves its previous role, releases its own binding and returns to guard duty. Nothing is conjured or refunded; no eligible allocation means no payment.',
        {'type':'formation','behavior':'arsenal_recall'})
    add('guided_volley','Guided Volley','advanced','MEDIUM',200,
        'Eight distinct blades travel along server-clipped trajectories toward eligible visible threats. Cover and a shared per-victim exposure budget prevent overlapping projections multiplying damage.',
        formation('volley',8,'wedge',6,14,100))
    add('pinning_lances','Pinning Lances','advanced','MEDIUM',220,
        'Four finite lances must actually hit before creating brief native binding leases. Pins occupy their blades; recall, expiry, suppression and owner cleanup release the binding.',
        formation('pinning',4,'crossfire',4,14,140))
    add('blade_step','Blade Step','advanced','LOW',160,
        'Advance through a short collision-safe dash and release a close blade impact only at its actual endpoint. The impact shares the original native payment and disappears if the dash is canceled.',
        {'type':'dash','range':7,'duration_ticks':7,'speed':1.1},
        {'type':'area_attack','radius':2.5,'damage':4,'knockback':.4,'target_limit':4})
    add('parrying_constellation','Parrying Constellation','expert','HIGH',260,
        'Eight defensive blades prepare a finite constellation. A successful real interception consumes a guard and assigns a different remaining blade to counter its actual attacker. There is no counter without a threat.',
        formation('parry',8,'orbit',6,10,120,7))
    add('escort_blades','Escort Blades','expert','HIGH',260,
        'Assign a finite projected guard to the most wounded visible native ally within six blocks. Losing range or native friendship returns protection to the caster; ordinary class support retains its native decision priority.',
        formation('escort',8,'dome',0,12,160,7))
    add('thousandfold_phalanx','Thousandfold Phalanx','master','APEX',400,
        'Thirty-two separately positioned licensed weapons launch as a manually activated phalanx. One server entity handles their trajectories, clips, damage budget and cleanup; the name does not imply a thousand ticking entities.',
        formation('volley',32,'wall',9,24,160))
    add('citadel','Arsenal Citadel','master','APEX',420,
        'A visible dome of thirty-two finite guards intercepts supported incoming trajectories and attacks. Overwhelming pressure depletes the allocation, and walls still block projected interception.',
        formation('citadel',32,'dome',0,20,180,10))
    add('infinite_blade_dominion','Infinite Blade Dominion','transcendent','APEX',600,
        'Conserve a configurable finite allocation between defensive reserves, coordinated flights and returning weapons. Useful new volleys and interceptions spend existing native energy and respect reserves. Recall is a manual ceasefire; spent guards are never regenerated for free.',
        formation('dominion',16,'orbit',7,16,400,7))
    add('skyfall','Skyfall Arsenal','transcendent','APEX',700,
        'Manually arrange sixty-four projected weapons overhead and release a coordinated rain of real clipped trajectories. It shares exposure, geometry and lifecycle budgets, remains separate from the smaller persistent dominion, and cannot become loot or mine terrain.',
        formation('volley',64,'rain',9,30,160))
    ids={a['id']for a in moves};catalog['abilities']=[a for a in catalog['abilities']if a['id']not in ids]+moves
    path.write_text(json.dumps(catalog,indent=2)+'\n',encoding='utf-8',newline='\n')
    print('Registered eleven authored Arsenal techniques; all historical native IDs and names retained.')

if __name__=='__main__':main()
