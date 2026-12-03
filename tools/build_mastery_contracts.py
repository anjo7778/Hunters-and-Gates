"""Author reviewed family challenge contracts; this does not mark any full moveset complete."""
from pathlib import Path
import json

# Five distinct milestone names per family, in Intermediate -> Transcendent order.
MILESTONES = {
 'sans':'Bone Geometry|Safe Shortcuts|Crossing Rays|Coordinated Judgment|Independent Sentencing',
 'lightning':'Grounded Flow|Arc Discipline|Moving Conductors|Storm Routing|Living Circuit',
 'spirit_arsenal':'Interposing Steel|Weighted Manifestation|Convergent Edges|Phalanx Coordination|Blade Dominion',
 'kinetic':'Honest Impact|Stored Momentum|Pressure Recovery|Measured Reprisal|Closed Momentum Cycle',
 'fire':'Cinder Control|Safe Flame Front|Distant Ignition|Interleaved Combustion|Primordial Flame Discipline',
 'water':'Undertow Control|Breaking Wave|Current Reading|Tidal Sequencing|Unbroken Water Cycle',
 'earth':'Anchored Stone|Sheltered Ground|Fault Precision|Bastion Counterplay|Continental Resolve',
 'wind':'Cutting Pressure|Slipstream Footwork|Moving Air|Pressure Cycling|Eye of the Tempest',
 'ice':'Frost Precision|Contested Frozen Ground|Glacial Reach|Thaw and Refreeze|Absolute Winter Control',
 'lava':'Molten Point|Crucible Boundaries|Remote Pressure Vent|Cooled Shield and Flow|Living Mantle Discipline',
 'crystal':'Prism Placement|Faceted Protection|Distant Refraction|Lance and Aegis|Perfect Lattice',
 'nature':'Thorn Discipline|Sanctuary Tending|Contested Growth|Briar and Recovery|Worldroot Stewardship',
 'weather':'Storm Boundaries|Pressure Reading|Distant Fronts|Squall Sequencing|Balanced Atmosphere',
 'super_strength':'Measured Force|Controlled Overpower|Threatened Footing|Blow and Reinforcement|Unbreakable Leverage',
 'super_speed':'Collision Safe Burst|Afterimage Timing|Contested Movement|Staggered Footwork|Stillness at Velocity',
 'regeneration':'Recover Real Wounds|Timely Second Wind|Recovery Under Threat|Alternating Repair|Eternal Body Control',
 'bloodcraft':'Measured Blood Price|Sanguine Connection|Distant Crimson Thread|Lance and Recovery|Living Blood Network',
 'poison':'Measured Venom|Miasma Boundaries|Moving Prey|Fang and Field|Selective Toxin Sovereignty',
 'adaptation':'Read an Impact|Earned Recovery|Survive Under Pressure|Carapace and Repair|Perfect Evolution Restraint',
 'ultra_instinct':'Evade a Real Threat|Reflex Response|Threatened Footwork|Dodge and Reposition|Effortless Awareness',
 'predator':'Identify Hostile Prey|Controlled Rush|Moving Quarry|Mark and Pursuit|Apex Hunt Restraint',
 'vector_manipulation':'Read Incoming Vectors|Controlled Impulse|Under Fire|Reflection and Reversal|Vector Frame Control',
 'ki':'Volley Discipline|Sustained Focus|Distant Ki Control|Wave and Volley|Perfect Energy Circulation',
 'chakra':'Thread Connection|Spiral Control|Distant Thread Tension|Thread and Spiral|Inner Path Harmony',
 'nen':'Protective Ren|Useful En|Threatened Resolve|Ren and Awareness|Authored Vow Discipline',
 'light':'Radiant Precision|Controlled Flash|Distant Illumination|Lance and Revelation|Prismatic Continuity',
 'darkness':'Umbral Connection|Nightfall Boundaries|Distant Shadow Binding|Bind and Obscure|Living Umbra Discipline',
 'plasma':'Ion Channel|Safe Ionized Burst|Distant Containment|Beam and Discharge|Stable Starfire',
 'absorption':'Intercept Hostile Energy|Measured Siphon|Pressure Conversion|Absorb and Drain|Selective Energy Conversion',
 'destruction':'Bounded Erasure|Controlled Annihilation|Distant Disintegration|Ray and Pulse|Selective Unmaking',
 'creation':'Useful Fabrication|Repair Under Threat|Contested Constructs|Fabricate and Sustain|Functional Worldcraft',
 'divine_energy':'Sanctified Precision|Grace Under Fire|Distant Benediction|Ray and Sanctuary|Judicious Providence',
 'teleportation':'Safe Blink Strike|Useful Return Anchor|Escape Under Threat|Strike and Return|Instant Step Discipline',
 'portals':'Paired Gate Step|Rift Alignment|Distant Crosscut|Transit and Crossfire|Linked Gate Network',
 'gravity':'Bounded Gravitic Well|Measured Repulsion|Threatened Footing|Attract and Repel|Sovereign Gravity Control',
 'magnetism':'Find Eligible Metal|Rail Alignment|Distant Polarity|Grip and Release|Polar Dominion',
 'telekinesis':'Stable Psychic Grip|Safe Psychic Throw|Distant Manipulation|Lift and Redirect|Dominion of Matter Discipline',
 'limitless':'Intercept a Real Projectile|Convergence Control|Under Fire|Veil and Converge|Infinity Discrimination',
 'dimensional_manipulation':'Rift Geometry|Folded Refuge|Distant Lattice|Cut and Fold|Absolute Space Boundaries',
 'time':'Bounded Temporal Lock|Borrowed Moment|Contested Temporal Control|Pause and Act|Temporal Sovereignty Restraint',
 'probability':'Survive Genuine Risk|Measured Misfortune|Under Pressure|Fortune and Consequence|Causal Accounting',
 'reality':'Rule Boundaries|Restorative Restraint|Contested Rules|Stillness and Rewrite|Consistent Reality Clause',
 'necromancy':'Useful Retainer|Grave Connection|Contested Minions|Retainer and Binding|Organized Deathless Host',
 'soul_manipulation':'Soul Connection|Ward a Real Wound|Under Spiritual Pressure|Tether and Protect|Sovereign Soul Boundary',
 'cursed_energy':'Earned Black Flash|Cursed Reinforcement|Contested Timing|Strike and Reinforce|Refined Cursed Flow',
 'shrine':'Measured Dismantle|Safe Shrine Boundary|Distant Cleave|Slash and Domain|Surgical Malevolence',
 'illusions':'Useful Mirror Image|False Horizon|Under Observation|Image and Misdirection|Manifested Illusion Discipline',
 'telepathy':'Useful Hunter Sense|Mind Lance Timing|Distant Awareness|Sense and Interrupt|Shared Awareness Restraint',
 'mind_manipulation':'Hostile Discord|Psychic Interdiction|Contested Command|Confuse and Disrupt|Bounded Mental Theatre',
 'copy':'Observe a Permitted Technique|Useful Replay|Under Observation|Observe and Reproduce|Faithful Replication',
 'ability_theft':'Seize an Eligible Technique|Useful Stolen Echo|Contested Acquisition|Seize and Apply|Lawful Acquisition Boundary',
 'gate_of_babylon':'Treasury Alignment|Golden Protection|Distant Portal Volley|Treasury and Bulwark|Royal Treasury Coordination',
 'weapon_projection':'Accurate Trace|Traced Protection|Distant Blade Control|Trace and Interpose|Perfect Armament Memory',
 'ten_shadows':'Coordinated Dogs|Nue Targeting|Contested Shadow Summons|Hunt and Aerial Cover|Shadow Dominion Discipline',
 'beast_summoning':'Useful Hunting Pack|Earned Beast Bond|Contested Pack Combat|Hunt and Protect|Wild Concord',
 'puppet_master':'Useful Marionette|Binding Strings|Distant String Control|Puppet and Restrain|Distributed Puppet Awareness',
 'spirit_contract':'Useful Guardian Care|Pact Protection|Contested Covenant|Guardian and Blessing|Concordant Spirit Council',
 'weapon_morphing':'Useful Weapon Form|Elastic Alignment|Distant Morph Control|Form and Reach|Living Armament Discipline',
 'saiyan':'Controlled Super Form|Measured Meteor Rush|Contested Transformation|Form and Momentum|Perfected Ascension',
 'phoenix':'Phoenix Recovery|Earned Rebirth|Contested Flame Form|Mantle and Renewal|Undying Covenant Restraint',
 'dragon':'Controlled Draconic Form|Safe Breath Channel|Distant Breath Control|Form and Breath|Ancient Dragon Discipline',
 'devil':'Controlled Devil Trigger|Infernal Rend|Contested Devil Form|Form and Cleave|Sovereign Devil Restraint',
 'angel':'Controlled Seraphic Form|Judgment Alignment|Distant Judgment|Form and Benediction|Seraphic Concord',
 'titan':'Controlled Giant Form|Stable Stomp|Contested Giant Footing|Form and Ground Shock|Worldbearing Resolve',
 'elemental_body':'Stable Elemental Form|Contained Discharge|Contested Elemental Body|Form and Reconstitution|Perfect Elemental Continuity',
 'beast_transformation':'Controlled Primal Form|Safe Pounce|Contested Beast Form|Form and Pursuit|Primal Integration',
 'healing':'Restore Real Wounds|Useful Sanctuary|Recovery Under Threat|Touch and Recovery Field|Merciful Restoration',
 'barriers':'Intercept a Real Hit|Measured Bulwark Pulse|Protection Under Pressure|Dome and Reprisal|Layered Aegis Discipline',
 'reinforcement':'Useful Reinforced Combat|Fortify Against Impact|Contested Reinforcement|Strike and Brace|Perfect Force Transmission',
 'sealing':'Hostile Binding|Eligible Hex Lock|Contested Binding|Bind and Suppress|Interlocking Seal Script',
 'reflection':'Measured Mirror Ward|Incoming Reversal|Protection Under Pressure|Ward and Redirect|Perfect Reciprocal Mirror',
 'intangibility':'Evade a Real Hit|Safe Spectral Passage|Contested Phasing|Phase and Reposition|Selective Tangibility Discipline',
 'purification':'Restore an Injured Ally|Useful Consecration|Recovery Under Threat|Care and Clean Ground|Immutable Sanctity',
 'nullification':'Interrupt Hostile Power|Bounded Null Field|Contested Disruption|Disrupt and Suppress|Selective Silence Discipline',
}

def kind(ability):
    mapping={'projectile':'hit','formation':'hit','beam':'beam','chain':'chain','summon':'summon_assist','barrier':'guard','domain':'domain',
             'aura':'heal','heal':'heal','buff':'hit','transformation':'transformation','teleport':'teleport','portal':'teleport',
             'dash':'teleport','control':'control','debuff':'control','copy':'control','counter':'hit','area_attack':'hit',
             'kinetic_release':'hit','anchor':'teleport','decoy':'control','phase':'dodge','revive':'guard','repair':'repair','automatic_defense':'guard'}
    first=ability['operators'][0]
    if first['type']=='automatic_defense' and first.get('mode')=='dodge':return 'dodge'
    if first['type']=='automatic_defense' and first.get('mode') in ('infinity','reflect_projectiles'):return 'intercept'
    return mapping[first['type']]

def build():
    repo=Path(__file__).resolve().parents[1]
    catalog=json.loads((repo/'addon/src/main/resources/data/huntersgates/powers/catalog.json').read_text())
    assert set(MILESTONES)=={f['id'] for f in catalog['families']}
    stages=['intermediate','advanced','expert','master','transcendent'];families={}
    ordinal={k:i for i,k in enumerate(['beginner',*stages])}
    for family in catalog['families']:
        fid=family['id'];moves=[a for a in catalog['abilities'] if a['family']==fid and a.get('tier','awakening')=='awakening']
        moves.sort(key=lambda a:ordinal[a.get('npc_mastery','beginner')])
        first,second=moves[:2]
        techniques=[first,second,first,second,first]
        if fid=='sans':techniques=[moves[0],moves[1],moves[2],moves[2],next(a for a in catalog['abilities'] if a['id']=='sans_blaster_wall')]
        rows=[]
        for i,(stage,name,ability)in enumerate(zip(stages,MILESTONES[fid].split('|'),techniques)):
            required=[]
            if i==2:required=['under_pressure']
            if i==3:required=['combination']
            if i==4:required=['under_pressure']
            if fid=='sans' and i==4:required=['formation']
            outcomes=[3,4,6,8,12][i];targets=[2,3,3,4,5][i]
            if kind(ability)=='heal':targets=1 # Self-recovery is legitimate; independent encounters remain mandatory.
            rows.append({'id':fid+'_'+stage,'name':name,'objective':f'Use {ability["name"]} for {outcomes} confirmed useful outcomes across at least {targets} distinct targets and {[1,2,3,4,5][i]} separate encounters.'
                         +({'under_pressure':' Act while eligible hostiles threaten the encounter.','combination':' Alternate this technique with a different owned technique in the same family.','formation':' Land independently coordinated formation beams.'}.get(required[0],'')if required else ''),
                         'unlocks':stage,'kinds':['hit','beam','chain'] if ability['operators'][0].get('mode')=='replay' else [kind(ability)],'abilities':[ability['id']],'outcomes':outcomes,'targets':targets,
                         'encounters':[1,2,3,4,5][i],'minimum_interval':[80,100,140,180,240][i],'minimum_magnitude':.5,
                         'allows_training':i<2,'tactics':required})
        families[fid]=rows
    destination=repo/'addon/src/main/resources/data/huntersgates/powers/mastery_challenges.json'
    destination.write_text(json.dumps({'schema':1,'families':families},indent=2)+'\n',encoding='utf-8',newline='\n')
    print('Authored mastery contracts:',len(families),'families,',sum(map(len,families.values())),'milestones. Full expansion status remains in the roadmap.')

if __name__=='__main__':build()
