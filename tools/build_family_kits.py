"""Author the complete family kits; existing seven native skill identities stay stable.

This is source generation, not evidence that a kit passed its Minecraft tests.
Release gates require every generated ability to have gameplay and render evidence.
"""
from copy import deepcopy
from pathlib import Path
import json

ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/'addon/src/main/resources/data/huntersgates/powers'
BASE={'bone_barrage','shortcut','gaster_blaster','lightning_mantle','arc_lightning','spirit_arsenal','kinetic_release'}

def op(kind,**parameters):return {'type':kind.lower(),**parameters}
def shot(damage=5,**kw):return op('projectile',**({'damage':damage,'count':1,'speed':1.1,'lifetime':70}|kw))
def beam(damage=10,**kw):return op('beam',**({'damage':damage,'range':20,'charge_ticks':16,'duration_ticks':10}|kw))
def field(mode='damage',**kw):return op('domain',**({'mode':mode,'radius':5,'damage':2,'duration_ticks':120,'pulse_ticks':20,'target_limit':8}|kw))
def area(damage=6,**kw):return op('area_attack',**({'damage':damage,'radius':5,'target_limit':8}|kw))
def buff(**kw):return op('buff',**({'duration_ticks':160}|kw))
def ward(capacity=5,**kw):return op('barrier',**({'capacity':capacity,'duration_ticks':160}|kw))
def control(mode,**kw):return op('control',**({'mode':mode,'range':14,'duration_ticks':80,'target_limit':4}|kw))
def aura(**kw):return op('aura',**({'radius':5,'duration_ticks':160,'pulse_ticks':20}|kw))
def summon(entity,count=1,**kw):return op('summon',**({'entity':'minecraft:'+entity,'count':count,'duration_ticks':200,'damage':3}|kw))
def form(name,**kw):return op('transformation',**({'mode':name,'duration_ticks':180,'movement_speed':.15,'attack_damage':.25}|kw))
def dash(**kw):return op('dash',**({'range':7,'speed':1.4,'duration_ticks':6}|kw))
def blink(**kw):return op('teleport',**({'range':10}|kw))

# Explicit ability kits; different control, targeting and reactive mechanics are
# implemented by operators, not by merely recoloring the Sans projectile.
KITS={
 'fire': [('Cinder Lance',[shot(6,fire_ticks=80)]),('Flame Front',[field('damage',fire_ticks=40)])],
 'water': [('Undertow',[control('pull',strength=.3)]),('Tidal Break',[area(5,knockback=1.2,effect='minecraft:slowness',amplifier=1,duration_ticks=60)])],
 'earth': [('Stone Spear',[shot(7,knockback=.5)]),('Earth Bastion',[ward(7,movement_speed=0,mode='earth')])],
 'wind': [('Wind Cutter',[shot(5,knockback=1)]),('Slipstream',[dash(),buff(movement_speed=.25,slow_falling=1)])],
 'ice': [('Frost Lance',[shot(5,effect='minecraft:slowness',amplifier=2,duration_ticks=80,frost_ticks=100)]),('Frozen Ground',[field('root',effect='minecraft:slowness',amplifier=3)])],
 'lava': [('Molten Spear',[shot(8,fire_ticks=100)]),('Magma Crucible',[field('damage',fire_ticks=60),ward(3)])],
 'crystal': [('Prism Lance',[shot(7,pierce=2)]),('Prism Aegis',[ward(5,reflection=.35,mode='crystal')])],
 'nature': [('Thorn Bind',[shot(4,effect='minecraft:slowness',amplifier=2,duration_ticks=80)]),('Verdant Sanctuary',[aura(heal=2,cleanse=1)])],
 'weather': [('Storm Front',[field('storm',knockback=.35)]),('Pressure Squall',[area(6,knockback=1.2)])],
 'super_strength': [('Seismic Blow',[area(10,knockback=1.1,range=4,mode='cone')]),('Overpower',[buff(attack_damage=.5,knockback_resistance=.5)])],
 'super_speed': [('Velocity Burst',[dash(),buff(movement_speed=.45)]),('Afterimage Rush',[op('decoy',count=2,duration_ticks=70),dash(damage=5)])],
 'regeneration': [('Accelerated Recovery',[aura(heal=2,cleanse=1)]),('Second Wind',[op('heal',heal=8,cleanse=1)])],
 'bloodcraft': [('Crimson Lance',[shot(8,lifesteal=.3,self_cost=2)]),('Sanguine Tether',[control('drain',damage=3,lifesteal=.5)])],
 'poison': [('Venom Fang',[shot(3,effect='minecraft:poison',amplifier=0,duration_ticks=100)]),('Toxic Miasma',[field('poison',effect='minecraft:poison',amplifier=0)])],
 'adaptation': [('Adaptive Carapace',[ward(2,mode='adaptation',chance=.1)]),('Adaptive Recovery',[op('heal',heal=4,cleanse=1),buff(armor=4)])],
 'ultra_instinct': [('Autonomous Evasion',[op('automatic_defense',mode='dodge',chance=.75,duration_ticks=160,capacity=4)]),('Reflex Counter',[control('blink_strike',damage=9)])],
 'predator': [('Prey Mark',[control('mark',effect='minecraft:glowing',duration_ticks=100,execute_bonus=.4)]),('Predatory Rush',[dash(damage=7,execute_bonus=.5)])],
 'vector_manipulation': [('Vector Reversal',[op('automatic_defense',mode='reflect_projectiles',capacity=5,duration_ticks=140)]),('Vector Impulse',[area(7,knockback=1.5)])],
 'ki': [('Ki Volley',[op('projectile',count=3,spread=.07,damage=4,speed=1.25,lifetime=70)]),('Focused Wave',[beam(11)])],
 'chakra': [('Chakra Threads',[control('tether',strength=.15)]),('Chakra Spiral',[shot(8,knockback=.7)])],
 'nen': [('Ren',[ward(4),buff(attack_damage=.2)]),('En',[control('sense',radius=12),buff(attack_speed=.2)])],
 'light': [('Radiant Lance',[shot(7,effect='minecraft:glowing',duration_ticks=100)]),('Radiant Flash',[area(4,effect='minecraft:blindness',duration_ticks=60)])],
 'darkness': [('Umbral Bind',[control('root',effect='minecraft:weakness',amplifier=1)]),('Nightfall',[field('confuse')])],
 'plasma': [('Plasma Lance',[beam(13)]),('Ionized Burst',[area(8,fire_ticks=40,knockback=.5)])],
 'absorption': [('Absorption Mantle',[ward(5,mode='mana_absorption')]),('Siphon Pulse',[control('mana_drain',damage=4,drain=20)])],
 'destruction': [('Erasure Ray',[beam(15)]),('Annihilation Pulse',[area(12,radius=6)])],
 'creation': [('Guardian Fabrication',[summon('iron_golem',1,damage=5)]),('Mend Matter',[op('repair',amount=80),ward(3)])],
 'divine_energy': [('Sanctified Ray',[beam(10,undead_bonus=.5)]),('Divine Grace',[aura(heal=2,cleanse=1),ward(3)])],
 'teleportation': [('Blink Strike',[control('blink_strike',damage=7)]),('Return Anchor',[op('anchor',duration_ticks=300,range=16)])],
 'portals': [('Gate Step',[op('portal',range=12,duration_ticks=140)]),('Rift Crosscut',[beam(8,mode='crosscut')])],
 'gravity': [('Gravitic Well',[field('pull',strength=.2)]),('Repulsion',[area(7,knockback=1.5)])],
 'magnetism': [('Magnetic Grip',[control('metal_pull',strength=.35)]),('Rail Spike',[shot(10,pierce=2)])],
 'telekinesis': [('Psychic Grip',[control('lift',strength=.12)]),('Psychic Throw',[control('throw',damage=8,strength=1.2)])],
 'limitless': [('Infinity Veil',[op('automatic_defense',mode='infinity',capacity=5,duration_ticks=120)]),('Convergence',[field('pull',strength=.2),beam(12)])],
 'dimensional_manipulation': [('Rift Lattice',[beam(9,mode='crosscut')]),('Folded Refuge',[ward(7),blink()])],
 'time': [('Temporal Lock',[field('stasis',radius=5,target_limit=6,damage=0,duration_ticks=80)]),('Borrowed Moment',[buff(movement_speed=.4,attack_speed=.5)])],
 'probability': [('Fortune Ward',[op('automatic_defense',mode='chance',chance=.6,capacity=8,duration_ticks=160)]),('Misfortune Field',[field('weakness',effect='minecraft:weakness',amplifier=1)])],
 'reality': [('Rule of Stillness',[field('suppress',strength=.1)]),('Restorative Rewrite',[op('heal',heal=8,cleanse=1),ward(4)])],
 'necromancy': [('Skeletal Retainer',[summon('skeleton',2,mode='ranged')]),('Grave Grasp',[control('root',damage=5)])],
 'soul_manipulation': [('Soul Tether',[control('drain',damage=4,lifesteal=.4)]),('Soul Ward',[ward(6),op('heal',heal=3)])],
 'cursed_energy': [('Black Flash',[op('counter',mode='melee_charge',damage=12,duration_ticks=120)]),('Cursed Reinforcement',[buff(attack_damage=.3),ward(4)])],
 'shrine': [('Dismantle',[beam(9,mode='slash')]),('Malevolent Shrine',[field('shrine',radius=6,damage=3)])],
 'illusions': [('Mirror Images',[op('decoy',count=3,duration_ticks=120)]),('False Horizon',[control('confuse',effect='minecraft:blindness',duration_ticks=70)])],
 'telepathy': [('Hunter Sense',[control('sense',radius=16)]),('Mind Lance',[control('interrupt',damage=7)])],
 'mind_manipulation': [('Discord Command',[control('confuse')]),('Psychic Interdiction',[control('suppress',damage=3)])],
 'copy': [('Observe Technique',[op('copy',mode='copy',range=16,duration_ticks=300)]),('Replay Technique',[op('copy',mode='replay')])],
 'ability_theft': [('Seize Technique',[op('copy',mode='steal',range=14,duration_ticks=180)]),('Stolen Echo',[op('copy',mode='replay')])],
 'gate_of_babylon': [('Royal Treasury',[op('formation',count=6,damage=5,speed=1.4,lifetime=80,charge_ticks=16,interval_ticks=4,mode='portal_volley')]),('Golden Bulwark',[ward(7,reflection=.25)])],
 'weapon_projection': [('Traced Blade',[op('formation',count=1,damage=11,speed=1.6,lifetime=70,charge_ticks=8,interval_ticks=1)]),('Traced Guard',[ward(5,reflection=.35)])],
 'ten_shadows': [('Divine Dogs',[summon('wolf',2,mode='shadow_dogs')]),('Nue',[summon('phantom',1,mode='ranged',damage=5)])],
 'beast_summoning': [('Hunting Pack',[summon('wolf',3)]),('Beast Bond',[aura(heal=2),buff(attack_damage=.2)])],
 'puppet_master': [('Marionette',[summon('armor_stand',2,mode='puppet')]),('Binding Strings',[control('tether',strength=.1)])],
 'spirit_contract': [('Bound Guardian',[summon('allay',1,mode='healer')]),('Pact Blessing',[aura(heal=1),buff(attack_damage=.15),ward(3)])],
 'weapon_morphing': [('Morphing Edge',[buff(attack_damage=.35,attack_speed=.15,mode='weapon_form')]),('Elastic Slash',[beam(8,mode='slash')])],
 'saiyan': [('Super Saiyan',[form('saiyan',attack_damage=.5,movement_speed=.3)]),('Meteor Rush',[dash(damage=8),area(5)])],
 'phoenix': [('Phoenix Mantle',[form('phoenix',heal=1,slow_falling=1)]),('Rebirth Covenant',[op('revive',duration_ticks=400,heal=8)])],
 'dragon': [('Draconic Ascension',[form('dragon',attack_damage=.4,armor=5,slow_falling=1)]),('Dragon Breath',[beam(13,fire_ticks=60)])],
 'devil': [('Devil Trigger',[form('devil',attack_damage=.4)]),('Infernal Rend',[area(9,fire_ticks=60,lifesteal=.15,mode='cone')])],
 'angel': [('Seraphic Mantle',[form('angel',heal=1,slow_falling=1)]),('Judgment Lance',[beam(10,undead_bonus=.5)])],
 'titan': [('Titan Form',[form('titan',scale=2,armor=6,attack_damage=.6)]),('Titan Stomp',[area(11,knockback=1.2)])],
 'elemental_body': [('Elemental Body',[form('elemental',resistance=1)]),('Elemental Discharge',[area(9,knockback=.5)])],
 'beast_transformation': [('Primal Form',[form('beast',movement_speed=.3,attack_damage=.4)]),('Rending Pounce',[dash(damage=10,execute_bonus=.25)])],
 'healing': [('Restoring Touch',[op('heal',heal=8)]),('Sanctuary',[aura(heal=2,cleanse=1)])],
 'barriers': [('Aegis Dome',[ward(8)]),('Bulwark Pulse',[area(3,knockback=1),ward(4)])],
 'reinforcement': [('Body Reinforcement',[buff(attack_damage=.25,armor=5)]),('Impact Fortification',[ward(6),buff(knockback_resistance=.7)])],
 'sealing': [('Binding Sigil',[control('root')]),('Hex Lock',[control('suppress',damage=3)])],
 'reflection': [('Mirror Ward',[ward(7,reflection=.8)]),('Reversal Field',[op('automatic_defense',mode='reflect_projectiles',capacity=4,duration_ticks=140)])],
 'intangibility': [('Phase Walk',[op('phase',duration_ticks=60)]),('Spectral Passage',[blink(),ward(4)])],
 'purification': [('Purifying Light',[op('heal',heal=4,cleanse=1)]),('Consecration',[field('purify',damage=4,undead_bonus=.75)])],
 'nullification': [('Disrupt',[control('suppress')]),('Null Field',[field('suppress',damage=0)])],
}

# Primary/secondary colors, geometry, neutral licensed texture, model preset.
THEMES={
 'sans':'9eeaff ffffff soul magic_01 none','lightning':'53bfff e9fbff storm spark_01 none','spirit_arsenal':'a874ff f5dd9a metal circle_03 none','kinetic':'ffad42 fff0c7 energy trace_01 none',
 'fire':'ff661c ffe699 flame flame_01 none','water':'248eff b0fff2 water twirl_01 none','earth':'b8874e f1d39b rock dirt_01 none','wind':'70eadb eaffff wind trace_01 none','ice':'63d7ff e9ffff crystal star_01 none','lava':'e33e12 ffa62f flame flame_01 none','crystal':'aa9fff f1edff crystal star_01 none','nature':'4bc65b c7ff98 leaf magic_02 none','weather':'809bc7 edfaff storm smoke_07 none',
 'super_strength':'ed9a55 ffe3b0 rock dirt_01 none','super_speed':'6beaff f3ffff wind trace_01 none','regeneration':'e97d93 ffe7de leaf light_01 none','bloodcraft':'af123b ff8fa0 blood twirl_01 none','poison':'76c529 d2ff6d venom smoke_07 none','adaptation':'99a89a f2e9bd crystal magic_02 none','ultra_instinct':'c8dcff ffffff wind trace_01 none','predator':'d6a33e fff3aa slash slash_01 none','vector_manipulation':'dfeeff ff6b70 spatial trace_01 none',
 'ki':'ffcf38 fffae3 energy light_01 none','chakra':'52b8ef d3f8ff energy twirl_01 none','nen':'e3e4e4 ffffff soul magic_01 none','light':'ffeb84 ffffff energy light_01 none','darkness':'51286f b48bf0 void smoke_07 none','plasma':'b451fc ffe5ff storm spark_01 none','absorption':'379d9d a6f4ef vortex twirl_01 none','destruction':'8e38bc f9adff void star_01 none','creation':'55ddcd f8ffbc rune magic_02 none','divine_energy':'f5d17e fffff5 soul magic_01 none',
 'teleportation':'6899ff dbedff spatial magic_02 none','portals':'716bdb d7d3ff spatial circle_03 none','gravity':'7957b5 d8b4ff spatial twirl_01 none','magnetism':'61a7cc ff7777 metal spark_01 none','telekinesis':'cb8cef fbe8ff spatial magic_01 none','limitless':'635dff ff779e void twirl_01 none','dimensional_manipulation':'9563df b9ffff spatial magic_02 none','time':'48c8b8 e5ffde rune circle_03 none','probability':'e9bd50 ffffda rune star_01 none','reality':'de7dcf e9ffff rune magic_02 none',
 'necromancy':'88bda2 dcf6c6 soul smoke_07 none','soul_manipulation':'5ae1dd eaffff soul light_01 none','cursed_energy':'d552a2 65c9dd storm spark_01 none','shrine':'b8272c ffe0b4 slash slash_01 none','illusions':'af83d0 edddff spatial magic_01 none','telepathy':'a9a2f4 e7e3ff soul magic_02 none','mind_manipulation':'b865ba ffdcf5 rune magic_01 none','copy':'a7c5dc ffffff rune magic_02 none','ability_theft':'844b92 e8b3f7 void magic_02 none',
 'gate_of_babylon':'e2aa32 fff2b0 metal circle_03 none','weapon_projection':'8ac9e2 e9faff metal trace_01 none','ten_shadows':'29354b 9aaacf void smoke_07 none','beast_summoning':'b78c51 eaffb9 leaf magic_02 none','puppet_master':'bd966d e7daf6 metal trace_01 none','spirit_contract':'a6a4f4 eeecff soul magic_01 none','weapon_morphing':'9eb7c9 f0f4ff metal slash_01 none',
 'saiyan':'ffcd26 ffffac flame flame_01 saiyan','phoenix':'ff772b ffe89d flame flame_01 phoenix','dragon':'47b8a5 e3ffd1 crystal magic_02 dragon','devil':'c93154 f2b2dd void flame_01 devil','angel':'fff0bc ffffff soul light_01 angel','titan':'aa8c70 f6caa5 rock dirt_01 titan','elemental_body':'62d3e6 fff8b0 storm spark_01 elemental','beast_transformation':'c59b57 e6f4b8 slash slash_01 beast',
 'healing':'66dca3 ecfff2 leaf light_01 none','barriers':'81bde3 eafaff crystal circle_03 none','reinforcement':'c6b388 fff1d3 metal magic_01 none','sealing':'bd7364 ffe3bc rune magic_02 none','reflection':'a8d3ed ffffff crystal star_01 none','intangibility':'9fbed6 eefaff soul smoke_07 none','purification':'ffecb6 ffffff soul light_01 none','nullification':'818b9c e1e7ef void magic_02 none',
}

def build():
    catalog=json.loads((DATA/'catalog.json').read_text(encoding='utf-8'))
    existing=[a for a in catalog['abilities'] if a['id'] in BASE]
    families={f['id']:f for f in catalog['families']}
    assert set(KITS)==set(families)-{'sans','lightning','spirit_arsenal','kinetic'}
    assert set(THEMES)==set(families)
    additions=[]
    for family,kits in KITS.items():
        for index,(name,operators) in enumerate(kits,1):
            additions.append({'id':family+'_'+str(index),'family':family,'name':'Hunter '+name,'summary':name+' — '+families[family]['name'],
                'detail':'Uses native hunter mana and cooldowns. '+', '.join(o['type'].replace('_',' ') for o in operators)+'.',
                'color':'AQUA' if index==1 else 'LIGHT_PURPLE','cost':'HIGH' if family in {'copy','ability_theft'} and index==2 else 'MEDIUM',
                'cooldown_ticks':160 if any(o['type'] in {'domain','summon','transformation','revive','phase'} for o in operators) else 100,
                'tier':'awakening','operators':operators})
    additions.append({'id':'kinetic_brace','family':'kinetic','name':'Impact Brace','summary':'Catch real impacts in a kinetic guard.','detail':'Stores energy only when an incoming hit is actually reduced.','color':'GOLD','cost':'MEDIUM','cooldown_ticks':240,'tier':'awakening','operators':[ward(4,mode='kinetic_guard')]})
    additions.append({'id':'arsenal_guard','family':'spirit_arsenal','name':'Hunter Arsenal Guard','summary':'A defensive spirit-weapon formation.','detail':'A temporary ward reflects a bounded portion of a real incoming hit.','color':'LIGHT_PURPLE','cost':'MEDIUM','cooldown_ticks':240,'tier':'awakening','operators':[ward(5,reflection=.25,mode='weapon_form')]})
    for family in families:
        # Authorities are real upgraded compositions, gated by native System
        # ownership and native level. They never change native class/rank or XP.
        base=next((a for a in additions+existing if a['family']==family),None)
        operators=deepcopy(base['operators'])
        for o in operators:
            if 'damage' in o:o['damage']=min(40,o['damage']*2)
            if 'capacity' in o:o['capacity']=min(24,o['capacity']*2)
            if 'heal' in o:o['heal']=min(8,o['heal']*2)
            if 'duration_ticks' in o:o['duration_ticks']=min(400,o['duration_ticks']*2)
        operators.append(ward(8,duration_ticks=160,mode='authority'))
        additions.append({'id':family+'_authority','family':family,'name':'Hunter '+families[family]['name']+' Authority','summary':'God-class expression of '+families[family]['name']+'.','detail':'Player-only evolution earned through native System progression; no separate XP or mana pool.','color':'LIGHT_PURPLE','cost':'APEX','cooldown_ticks':600,'tier':'authority','operators':operators})
    for f in families.values():
        f['enabled']=True;f['status']='development_kit'
        # Runtime implementation is separate from automatic acquisition. Keep
        # the original natural pool until shared world-policy settings land.
        f['automatic_awakening']=f['id'] in {'sans','lightning','spirit_arsenal','kinetic'}
    catalog['abilities']=existing+additions
    (DATA/'catalog.json').write_text(json.dumps(catalog,indent=2)+'\n',encoding='utf-8',newline='\n')
    visuals=[]
    for family,definition in THEMES.items():
        a,b,shape,glyph,form_name=definition.split()
        if shape=='vortex':shape='spatial'
        visuals.append({'family':family,'primary':'#'+a,'secondary':'#'+b,'shape':shape,'glyph':glyph,'form':form_name})
    (DATA/'visuals.json').write_text(json.dumps({'schema':1,'families':visuals},indent=2)+'\n',encoding='utf-8',newline='\n')
    print(f"Authored {len(families)} family kits, {len(catalog['abilities'])} abilities including {len(families)} progression-gated Authorities. Testing still required.")

if __name__=='__main__':build()
