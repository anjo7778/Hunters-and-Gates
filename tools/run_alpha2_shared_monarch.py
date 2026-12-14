"""Qualify one original shared Monarch Authority/God component in a fresh world.

The prior native Job, Transcendent/research and S-licence are declared starts.
S expedition, physical Fragment/consumption, every trial/return and actual donor
God compatibility must run natively. This is not a natural first-Job campaign.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
import math
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time
import uuid

import run_alpha2_monarch_acquisition as original
from run_alpha2_native_components import gradle_launcher, validate_report

ROOT=original.ROOT
IDENTITIES=('destruction','frost','evolution','plague','iron_body','creation','void')
KINDS=('DISCOVERY','ATTUNEMENT','PARTIAL','COMPLETE','DIVINE')
REENTRANT_CASES=('huntersgates:alpha2_shared_paid_hit_rejects_reentrant_unpaid_fatal',
                 'huntersgates:alpha2_shared_paid_hit_rejects_reused_source_unpaid_fatal')
PAID_ATTACKS={'destruction':'monarch_destruction_breath','frost':'monarch_frost_domain',
              'evolution':'monarch_evolution_pack','plague':'monarch_plague_domain',
              'iron_body':'monarch_iron_manifestation','creation':'monarch_creation_construct',
              'void':'monarch_void_domain'}
SUPPORTING=(
    'addon/src/gameTest/java/com/huntersandgates/test/mixin/Alpha2MonarchAdmissionWorldMixin.java',
    'addon/src/gameTest/java/com/huntersandgates/test/mixin/Alpha2SharedMonarchNativeClockMixin.java',
    'addon/src/gameTest/resources/huntersgates.game_test.diagnostic.mixins.json',
    'addon/src/gameTest/resources/META-INF/neoforge.mods.toml',
    'addon/build.gradle',
    'addon/src/gameTest/java/com/huntersandgates/test/TestHunters.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeMonarchAuthorityAdmissionGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeSharedMonarchJourneyGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/ChamberRetreat.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeSharedMonarchDamageSequenceGameTests.java',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeSharedMonarchGodContinuation.java',
    'addon/src/gameTest/java/com/huntersandgates/monarch/god/gametest/NativeGodCompatibilityProbe.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityTrials.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityRules.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityArena.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityDamage.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityGate.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityNativeCheckpoint.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityHomeCustody.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchEndgameQualification.java',
    'addon/src/main/java/com/huntersandgates/policy/MonarchAuthorityJourney.java',
    'addon/src/main/java/com/huntersandgates/policy/AuthorityLedger.java',
    'addon/src/main/java/com/huntersandgates/policy/AuthorityLedgerCodec.java',
    'addon/src/main/java/com/huntersandgates/power/NativeCastCommits.java',
    'addon/src/main/java/com/huntersandgates/progression/PowerMasteryEvents.java',
    'addon/src/main/java/com/huntersandgates/platform/PowerTargets.java',
    'addon/src/main/java/com/huntersandgates/platform/PowerRuntime.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchFrostState.java',
    'addon/src/main/java/com/huntersandgates/mixin/MonarchAuthorityMeleeMixin.java',
    'addon/src/main/java/com/huntersandgates/mixin/NativePaidBroodPurityMixin.java',
    'addon/src/main/java/com/huntersandgates/mixin/NativeSenseDodgeSafetyMixin.java',
    'addon/src/main/java/com/huntersandgates/mixin/NativeWideStatInvestmentMixin.java',
    'addon/src/main/java/com/huntersandgates/progression/NativeStatProjectionConfig.java',
    'addon/src/main/java/com/huntersandgates/progression/UncappedStatChannels.java',
    'addon/src/main/resources/huntersgates.mixins.json',
    'addon/src/main/resources/huntersgates.god_compat.mixins.json',
    'addon/src/main/resources/data/huntersgates/dimension/monarch_trials.json',
    'tools/run_alpha2_shared_monarch.py',
    'tools/verify_native_parking_commission.py',
    'addon/src/gameTest/java/com/huntersandgates/test/NativeStageBankWitness.java',
    'addon/src/gameTest/java/com/huntersandgates/test/TrialSupplyInputs.java',
    'addon/src/gameTest/java/com/huntersandgates/test/TrialSupplyRules.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchTrialSupplies.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchTrialPreparation.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchTrialPreparationRules.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchTrialRewardRules.java',
    'addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityRewards.java',
    'tools/run_alpha2_native_components.py',
    'addon/gradle/wrapper/gradle-wrapper.jar',
    'tools/alpha2_last_judgment_inventory.json',
    'docs/alpha2/sans-native-inventory.json',
    original.PROFILE_FILE,
)
PREFIX='HG_ALPHA2_SHARED_MONARCH_START '
ADMISSION_PREFIX='HG_ALPHA2_SHARED_MONARCH_S_ADMISSION '
CLOCK_PREFIX='HG_ALPHA2_SHARED_NATIVE_CLOCK '
require=original.require
digest=original.digest


def native_clock(console: str) -> dict:
    lines=[line.split(CLOCK_PREFIX,1)[1] for line in console.splitlines() if CLOCK_PREFIX in line]
    require(len(lines)==1,'One original native scheduling observation is required for the whole shared process')
    row=json.loads(lines[0])
    require(isinstance(row,dict) and type(row.get('schema')) is int
            and type(row.get('nanoseconds_per_tick')) is int and type(row.get('tick_rate')) in (int,float)
            and row=={'schema':1,'scope':'shared_monarch_entire_native_process',
                  'wait_owner':'net.minecraft.server.MinecraftServer#waitUntilNextTick',
                  'tick_rate':20.0,'nanoseconds_per_tick':50_000_000},
            'Shared component qualification requires the unchanged ordinary native 20 TPS schedule')
    return row


def original_uuid(value: object,description: str) -> str:
    require(isinstance(value,str) and re.fullmatch('[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}',value) is not None,
            description+' must retain its original UUID')
    require(uuid.UUID(value).int!=0,description+' cannot use the empty UUID')
    return value


def original_file(path: Path,maximum: int) -> bool:
    return (path.is_file() and not path.is_symlink() and path.resolve()==path.absolute()
            and 0<path.stat().st_size<=maximum)


def finite(value: object) -> bool:
    return type(value) in (int,float) and math.isfinite(value)


def cases(identity: str) -> list[str]:
    require(identity in IDENTITIES,'Unknown original Monarch identity')
    return [f'huntersgates:alpha2_{identity}_native_job_cannot_replace_earned_authority',
            f'huntersgates:alpha2_{identity}_original_paid_authority_and_god_journey']+(
                list(REENTRANT_CASES) if identity=='plague' else [])


def profile(console: str,identity: str) -> dict:
    lines=[line.split(PREFIX,1)[1] for line in console.splitlines() if PREFIX in line]
    require(len(lines)==1,'Exactly one original fresh-profile starting record is required')
    row=json.loads(lines[0])
    require(row.get('identity')==identity and row.get('alpha2') is True and row.get('fresh') is True
            and row.get('shared')==1 and row.get('ranged')==1 and row.get('mode')=='LIVING_WORLD' and row.get('seed')==9,
            'Original Alpha2 normal world/profile/identity did not match')
    start=row.get('start',{})
    require(start.get('scope')=='historical_job_mastery_research_license_component'
            and start.get('level')==150 and start.get('intelligence')==180 and start.get('vitality')==180
            and start.get('initial_mana')==19000 and start.get('remaining_skill_points')==390
            and start.get('license')=='S' and start.get('initial_credits')==0
            and start.get('equipment')=='ordinary_unenchanted_diamond'
            and start.get('historical_family_mastery')=='TRANSCENDENT'
            and start.get('initial_iron')==(32 if identity=='creation' else 0)
            and start.get('later_earned_records_supplied') is False,
            'Declared historical component inputs changed or included later earned records')
    expected_research={'destruction':['monarch_destruction_heart'],'frost':['monarch_frost_guardians'],
                       'evolution':['monarch_evolution_predator'],'iron_body':['monarch_iron_tempered_counter']}.get(identity,[])
    require(sorted(start.get('historical_research',[]))==sorted(expected_research),
            'Pre-Authority component research changed')
    return row


def ordinary_s_power(stats: dict) -> int:
    # Exact pinned native S-rank/level-150 leaderboard formula. Durability is
    # not one of its five input attributes; a reported power cannot replace
    # the real conserved point/attribute observations below.
    total=sum(stats[k] for k in ('strength','vitality','intelligence','speed','perception'))
    return math.floor(4400*(.85+.015*150+.9*1.5**1.35)*(1+.55*math.log1p(total/250)+total/4000)+.5)


def validate_s_admission(row: object,identity: str,actor: str) -> dict:
    require(isinstance(row,dict) and row.get('schema')==2
            and row.get('scope')=='original_native_available_points_for_ordinary_s_entry'
            and row.get('identity')==identity and row.get('actor')==actor and row.get('maximum_inputs')==39,
            'Original same-actor S readiness must retain its bounded native input scope')
    gate=original_uuid(row.get('gate'),'Original S Gate')
    require(gate!=actor and row.get('active_gate_after_native_entry')==gate,
            'The original native solo entry must own this exact distinct S Gate')
    initial=row.get('initial',{});final=row.get('final',{});inputs=row.get('inputs')
    stats={'strength':150,'vitality':180,'intelligence':180,'speed':150,'perception':150,'durability':150}
    resource_keys={'health','max_health','absorption','level','previous_level','xp','mana_capacity',
                   'mana_balance','native_mana','gold','food','saturation'}
    for state in (initial,final):
        require(isinstance(state,dict) and isinstance(state.get('stats'),dict) and set(state['stats'])==set(stats)
                and all(finite(v) and v>=0 for v in state['stats'].values()) and finite(state.get('points'))
                and state['points']>=0 and isinstance(state.get('resources'),dict)
                and set(state['resources'])==resource_keys and all(finite(v) and v>=0 for v in state['resources'].values()),
                'Native S input observations must retain every bounded stat, bank and resource')
        require(type(state.get('native_gate_rank')) is int and state['native_gate_rank']==6
                and state.get('native_gate_rank_source')=='DungeonExpansionCompatibility.gateRank'
                and state.get('hunter_rank_score')==6
                and state.get('native_power_requirement') is True and state.get('national_level') is False
                and state.get('target_power')==21000 and type(state.get('power')) is int
                and state['power']==ordinary_s_power(state['stats'])
                and state.get('solo_allowed') is (state['power']>=42000),
                'Unchanged original ordinary S power assessment is mandatory')
        # Native admission owns actual rank. The existing public assessment
        # intentionally under-reports some fresh gates until real entry.
        require(type(state.get('gate_rank')) is int
                and ((state.get('assessment_state')=='PROVISIONAL' and state['gate_rank'] in (5,6))
                     or (state.get('assessment_state') in ('','FIELD_VERIFIED') and state['gate_rank']==6)),
                'The original public estimate cannot replace or fabricate the native S Gate')
    require(initial['points']==390 and initial['stats']==stats and initial['solo_allowed'] is False
            and final['solo_allowed'] is True and initial['resources']==final['resources'],
            'Readiness spends the original bank only and preserves every other observed resource')
    require(initial['gate_rank']==final['gate_rank'] and initial['assessment_state']==final['assessment_state'],
            'Pre-entry stat inputs cannot reroll or rewrite the original public gate assessment')
    resources=initial['resources']
    require(resources['level']==resources['previous_level']==150 and resources['gold']==0
            and resources['mana_capacity']==resources['mana_balance']==resources['native_mana']==19000
            and 0<resources['health']<=resources['max_health'],
            'Original S investment cannot inflate the declared actor level, health or mana')
    require(isinstance(inputs,list) and 0<len(inputs)<=39,'Finite actual native Strength button inputs are required')
    points=390;strength=150;power=initial['power'];previous_tick=-1;position=None
    for sequence,item in enumerate(inputs):
        require(isinstance(item,dict) and type(item.get('sequence')) is int and item['sequence']==sequence
                and type(item.get('native_tick')) is int and item['native_tick']>=previous_tick
                and item.get('button')==0 and type(item['button']) is int
                and item.get('amount')==10 and type(item['amount']) is int
                and item.get('other_native_state_and_owners_unchanged') is True,
                'Every original S input must be one ordered native Strength button with unchanged other owners')
        where=item.get('loaded_position')
        require(isinstance(where,list) and len(where)==3 and all(type(v) is int for v in where)
                and abs(where[0])<=30000000 and -2048<=where[1]<=4096 and abs(where[2])<=30000000
                and (position is None or where==position),'Original S inputs require the same bounded loaded actor position')
        for field in ('points_before','points_after','strength_before','strength_after'):
            require(finite(item.get(field)),'Native point and Strength observations must be finite')
        require(item['points_before']==points and item['points_after']==points-10>=0
                and item['strength_before']==strength and item['strength_after']==strength+10
                and type(item.get('power_before')) is int and item['power_before']==power and power<42000
                and item.get('solo_before') is False,'Original points cannot be refilled, reused or spent after native entry becomes available')
        points-=10;strength+=10;stats['strength']=strength;power=ordinary_s_power(stats)
        require(type(item.get('power_after')) is int and item['power_after']==power
                and item.get('solo_after') is (power>=42000)
                and (sequence==len(inputs)-1 or item['solo_after'] is False),
                'The original loop stops at its first actual qualifying native S snapshot')
        previous_tick=item['native_tick'];position=where
    require(final['points']==points and final['stats']==stats and final['power']==power,
            'Final S readiness must conserve exactly its original input chain')
    return row


def admission_console(console: str,expected: dict) -> dict:
    lines=[line.split(ADMISSION_PREFIX,1)[1] for line in console.splitlines() if ADMISSION_PREFIX in line]
    require(len(lines)==1 and json.loads(lines[0])==expected,
            'One original positive S-admission console observation must match the same journey inputs')
    return expected


CHALLENGE='huntersgates:alpha21_iron_body_contextual_solo'


def contextual_investment(console,actor,points,*,field_balance=False):
    require(type(field_balance) is bool,'Invalid investment profile')
    budget=120 if field_balance else 180
    """The optional controller can spend only the actual final native bank."""
    marker='HG_AUTHORITY_INVESTMENT '
    rows=[json.loads(line.split(marker,1)[1]) for line in console.splitlines() if marker in line]
    require(0<len(rows)<=128 and finite(points) and 180<points<=1000 and int(points)==points,
            'Expected original final bank and bounded panel actions')
    tick=-1
    vitality=strength=None
    spent=0
    for row in rows:
        require(isinstance(row,dict) and row.get('actor')==actor and type(row.get('tick')) is int
                and row['tick']>tick and type(row.get('button')) is int and type(row.get('amount')) is int
                and all(finite(row.get(k)) and row[k]>=0 for k in
                        ('before','after','strength_before','strength_after','vitality_before','vitality_after')),
                'Malformed or repeated native stat input')
        amount=10 if points>=10 else 1
        bolster=spent<budget
        require(row['amount']==amount and row['button']==(3 if bolster else 0)
                and points==row['before'] and points-amount==row['after']
                and (strength is None or (row['strength_before']==strength and row['vitality_before']==vitality))
                and row['strength_after']==row['strength_before']+(0 if bolster else amount)
                and row['vitality_after']==row['vitality_before']+(amount if bolster else 0),
                'Native return stat allocation mismatch')
        tick=row['tick']
        strength,vitality=row['strength_after'],row['vitality_after']
        spent+=amount
        points-=amount
    require(points==0,'Unspent balance or missing native input')
    return dict(vitality=budget,strength=spent-budget,actions=len(rows))


def citadel_bank(console,actor,settled):
    """Reconcile the separate S raid against the same returned Divine owner."""
    marker='HG_ALPHA21_CITADEL '
    samples=[json.loads(line.split(marker,1)[1]) for line in console.splitlines() if marker in line]
    require(3<=len(samples)<=18000 and all(isinstance(s,dict) for s in samples),
            'Missing original Citadel observations')
    require([s['step'] for s in samples if s['step'] not in ('observed','defense')]==['before','entered','returned']
            and samples[0]['step']=='before' and samples[-1]['step']=='returned',
            'Require one ordered complete Citadel return')
    first,last=samples[0],samples[-1]
    require(first['age']==1 and first['points']==0 and settled['kind']=='DIVINE'
            and first['level']==settled['level'] and first['xp']==settled['xp']
            and first['gate'] is None and first['instance'] is None,
            'Expected the original settled Divine bank after investment')
    gate=original_uuid(last['gate'],'Citadel gate')
    instance=original_uuid(last['instance'],'Citadel instance')
    require(len({gate,instance,actor})==3,'Distinct expedition identities required')
    entered=False
    previous=(0,0,0,0,0)
    for s in samples:
        if s['step']=='entered':entered=True
        require(s['actor']==actor and s['identity']=='iron_body' and (s['gate'] in (None,gate))
                and (s['instance']==instance if entered else s['instance'] is None)
                and (not entered or s['gate']==gate)
                and all(type(s[k]) is int and s[k]>=0 for k in ('age','actual_contacts','walk_inputs'))
                and 1<=s['age']<=18000 and all(finite(s[k]) and s[k]>=0 for k in
                    ('level','xp','points','health','mana','cumulative_native_xp_delta'))
                and s['level']==int(s['level']) and s['health']>0,
                'Invalid original Citadel participant or resources')
        delta=s['level']-first['level']
        gain=8*delta*(s['level']+first['level'])+s['xp']-first['xp']
        current=(s['age'],s['level'],s['actual_contacts'],s['walk_inputs'],s['cumulative_native_xp_delta'])
        require(s['points']==3*delta and abs(gain-current[-1])<=1e-6
                and all(a<=b for a,b in zip(previous,current)), 'Citadel XP, points or native counters drifted')
        previous=current
    require(last['actual_contacts']>0 and last['walk_inputs']>0 and last['cumulative_native_xp_delta']>0,
            'No paid physical raid gain observed')
    payments=[json.loads(line.split('HG_CITADEL_PAID ',1)[1]) for line in console.splitlines() if 'HG_CITADEL_PAID ' in line]
    require(0<len(payments)<=128 and len(payments)==sum(s['step']=='defense' for s in samples)
            and len({original_uuid(row['receipt'],'Citadel cost') for row in payments})==len(payments)
            and all(all(finite(row[k]) for k in ('mana_before','mana_after','paid')) and row['mana_after']>=0
                    and row['mana_before']-row['mana_after']==row['paid']>0 for row in payments),
            'Missing or repeated Citadel payments')
    previous_tick=-1
    for row,seen in zip(payments,[s for s in samples if s['step']=='defense'],strict=True):
        require(row['actor']==actor and row['instance']==instance==seen['instance']
                and type(row['native_tick']) is int and row['native_tick']>previous_tick
                and type(row['age']) is int and row['age']==seen['age'] and row['mana_after']==seen['mana']
                and row['ability'] in ('monarch_iron_manifestation','monarch_iron_rebuke','reinforcement_1','reinforcement_2',
                                       'super_strength_1','super_strength_2')
                and type(row['cooldown']) is int and row['cooldown']>0, 'Wrong Citadel actor, action or cooldown')
        previous_tick=row['native_tick']
    return dict(gate=gate,instance=instance,actor=actor,level=last['level'],xp=last['xp'],
                points=last['points'],gain=last['cumulative_native_xp_delta'],contacts=last['actual_contacts'],
                walk_inputs=last['walk_inputs'],payments=len(payments))


def expedition_investment(console,actor,settled):
    """Re-use the original strict panel contract for the first bank.
    After return, every extra point must come from the independently reconciled expedition."""
    before,separator,rest=console.partition('HG_CITADEL_SPLIT ')
    require(separator and 'HG_CITADEL_SPLIT ' not in rest,'Missing or repeated measured split')
    initial=contextual_investment(before,actor,settled['points'])
    result=citadel_bank(console,actor,settled)
    prior=json.loads(before.rsplit('HG_AUTHORITY_INVESTMENT ',1)[1].splitlines()[0])
    points=result['points']
    returned=False
    for line in rest.splitlines():
        if 'HG_ALPHA21_CITADEL ' in line:
            returned=json.loads(line.split('HG_ALPHA21_CITADEL ',1)[1])['step']=='returned'
        if 'HG_AUTHORITY_INVESTMENT ' not in line:continue
        row=json.loads(line.split('HG_AUTHORITY_INVESTMENT ',1)[1])
        amount=10 if points>=10 else 1
        require(returned and points>0 and row['actor']==actor and type(row['tick']) is int and row['tick']>prior['tick']
                and type(row['amount']) is int and row['amount']==amount and type(row['button']) is int and row['button']==0
                and all(finite(row[k]) for k in ('before','after','strength_before','strength_after','vitality_before','vitality_after'))
                and row['before']==points and row['after']==points-amount
                and prior['strength_after']==row['strength_before']==row['strength_after']-amount
                and prior['vitality_after']==row['vitality_before']==row['vitality_after'],
                'Post-raid input must use only the new earned points')
        prior=row
        points-=amount
    require(points==0,'Unspent post-raid bank')
    return dict(initial=initial,expedition=result)


def field_defense(donor, console):
    marker='HG_FIELD_PAID '
    rows=[json.loads(line.split(marker,1)[1]) for line in console.splitlines() if marker in line]
    inputs=donor.get('approach_inputs',[])
    require(type(inputs) is list and inputs==rows and len(inputs)+len(donor['paid_inputs'])<=128,
            'Separate observed approach debits required')
    receipts={item['receipt'] for item in donor['paid_inputs']}
    previous=-24
    for item in inputs:
        event=original_uuid(item.get('receipt'),'Approach receipt')
        target=original_uuid(item.get('target'),'Approach target')
        require(event not in receipts and target not in (donor['actor'],donor['boss'])
                and item.get('actor')==donor['actor'] and item.get('instance')==donor['instance']
                and item.get('ability') in ('monarch_iron_rebuke','super_strength_2','reinforcement_2')
                and type(item.get('age')) is int and 0<item['age']<=donor['native_ticks']
                and type(item.get('native_tick')) is int and item['native_tick']-previous>=24
                and item['native_tick']<donor['paid_inputs'][0]['native_tick']
                and type(item.get('cooldown')) is int and item['cooldown']>0
                and type(item.get('paid')) is int and item['paid']>0
                and finite(item.get('mana_before')) and finite(item.get('mana_after'))
                and item['mana_before']-item['mana_after']==item['paid'] and item['mana_after']>=0,
                'Invalid or recycled field defense')
        receipts.add(event)
        previous=item['native_tick']


def contextual_receipt(donor: dict, console: str) -> dict:
    marker='HG_ALPHA21_CONTEXTUAL_ADMISSION '
    lines=[line.split(marker,1)[1] for line in console.splitlines() if marker in line]
    require(len(lines)==1,'Expected one independent contextual admission observation')
    observed=json.loads(lines[0])
    require(isinstance(observed,dict) and observed==donor.get('contextual')
            and donor.get('identity')=='iron_body' and observed.get('case')==CHALLENGE
            and observed.get('actor')==donor.get('actor') and observed.get('gate')==donor.get('gate')
            and observed.get('native_rank')==9 and observed.get('solo_state')=='SPECIAL_AUTHORIZATION_REQUIRED'
            and observed.get('ordinary_denied') is True and observed.get('challenge_registered') is True
            and type(observed.get('power')) is int and observed['power']>0
            and type(observed.get('gold_before')) is int and type(observed.get('gold_after')) is int
            and observed['gold_before']==observed['gold_after']>=0,
            'Wrong gate, claimant, original refusal or wallet at challenge admission')
    return observed


def evidence(runtime: Path,identity: str,starting: dict,*,challenge_console: str|None=None) -> dict:
    directory=runtime/'shared-monarch-evidence'/identity
    path=directory/'journey.original.json'
    require(original_file(path,1024*1024),'Missing bounded original journey evidence')
    row=json.loads(path.read_text(encoding='utf-8'))
    require(row.get('schema')==1 and row.get('identity')==identity and row.get('status')=='passed'
            and row.get('starting')==starting['start'] and row.get('real_donor_god_continuation') is True
            and row.get('natural_first_job_qualified') is False and row.get('rendered_survival_qualified') is False,
            'Native component scope or completed donor God continuation is absent')
    require(type(row.get('original_paid_casts')) is int and 0<row['original_paid_casts']<=1024
            and type(row.get('original_paid_mana')) is int and row['original_paid_mana']>0
            and type(row.get('native_ticks')) is int and 0<row['native_ticks']<=89000,
            'Actual bounded paid work and native elapsed ticks are required')
    original_uuid(row['actor'],'Original actor')
    validate_s_admission(row.get('ordinary_s_admission'),identity,row['actor'])
    stages=row.get('returned_stages',[])
    require([s.get('kind') for s in stages]==list(KINDS),'Every exact original returned stage is required in order')
    require(len({s['attempt'] for s in stages})==5 and len({s['return'] for s in stages})==5,
            'Original attempts and returns cannot be duplicated')
    require(not {s['attempt'] for s in stages}&{s['return'] for s in stages},
            'An original attempt cannot be reused as a native return receipt')
    for stage in stages:
        original_uuid(stage['attempt'],'Original stage attempt');original_uuid(stage['return'],'Original stage return')
        for source in ('player','world'):
            relative=Path(stage[source+'_file'])
            require(relative==Path('shared-monarch-evidence',identity,stage['kind'].lower()+'-'+source+'.original.nbt'),
                    'Original native checkpoint must remain inside this exact campaign evidence directory')
            artifact=runtime/relative
            require(original_file(artifact,64*1024*1024)
                    and digest(artifact)==stage[source+'_sha256'],'Original saved '+source+' checkpoint is missing or changed')
    for source in ('player','world'):
        require(len({s[source+'_sha256'] for s in stages})==5,'Each original '+source+' return must retain its own changed native checkpoint')
    challenge=challenge_console is not None
    god=directory/('god.contextual.json' if challenge else 'god.original.json')
    if challenge:
        require(identity=='iron_body' and not (directory/'god.original.json').exists(),
                'Separate Iron Body challenge evidence required')
    require(original_file(god,1024*1024),
            'Separate actual donor God original observations are required')
    donor=json.loads(god.read_text(encoding='utf-8'))
    if challenge:
        contextual_receipt(donor,challenge_console)
    else:
        require('contextual' not in donor,'Contextual evidence cannot satisfy the original solo campaign')
    require(donor.get('schema')==1 and donor.get('status')=='passed' and donor.get('identity')==identity and donor.get('actor')==row['actor'],
            'God observations must be from the same original earned actor and identity')
    require(donor.get('scope')=='actual_protected_donor_GOD_combat_routes_not_God_victory_or_loot'
            and donor.get('divine_attempt')==stages[-1]['attempt'] and donor.get('divine_return')==stages[-1]['return']
            and donor.get('original_factory_body') is True and donor.get('native_god_protection') is True
            and donor.get('native_shadow_identity') is False and donor.get('native_divine_blade') is False
            and donor.get('boss_defeated') is False and donor.get('public_scope_rejected') is True
            and donor.get('original_paid_lease_replay_rejected') is True,
            'Protected donor observations require the exact earned Divine parent and original negative controls')
    for key in ('gate','instance','boss'):original_uuid(donor.get(key),'Original donor '+key)
    require(len({donor['gate'],donor['instance'],donor['boss'],row['actor']})==4,
            'The original donor gate, instance, body and actor remain distinct')
    maximum=donor.get('initial_boss_max');health=donor.get('final_boss_health')
    require(finite(maximum) and maximum>0 and donor.get('initial_boss_health')==maximum
            and donor.get('final_boss_max')==maximum and finite(health) and 0<health<=maximum
            and type(donor.get('native_ticks')) is int and 0<donor['native_ticks']<=6000
            and donor.get('maximum_ticks')==6000,
            'An actual surviving original God keeps its unchanged native maximum inside the original time bound')
    required={'NATIVE_MELEE','PAID_MANIFESTATION_MELEE' if identity=='iron_body' else 'PAID_MONARCH'}
    if identity=='frost':required.add('FROST_GUARDIAN')
    routes=donor.get('routes',{});declared=donor.get('required_routes',[])
    require(isinstance(declared,list) and len(declared)==len(required) and set(declared)==required
            and isinstance(routes,dict) and required<=routes.keys()
            and set(routes)<= {'NATIVE_MELEE','PAID_MANIFESTATION_MELEE','PAID_MONARCH','FROST_GUARDIAN'},
            'Each exact claimed protected donor route needs its own original observations')
    for route,observed in routes.items():
        require(isinstance(observed,dict) and type(observed.get('hits')) is int and observed['hits']>0
                and finite(observed.get('damage')) and observed['damage']>0,
                'Original protected donor hit count and actual warded damage are missing: '+route)
    paid=donor.get('paid_inputs',[])
    require(isinstance(paid,list) and 0<len(paid)<=128,'Actual finite native paid donor inputs are required')
    manifestation='monarch_'+('iron' if identity=='iron_body' else identity)+'_manifestation'
    allowed={manifestation,PAID_ATTACKS[identity]}
    identities=set();previous=-1
    for item in paid:
        require(isinstance(item,dict) and isinstance(item.get('ability'),str)
                and item['ability'] in allowed
                and type(item.get('paid')) is int and item['paid']>0
                and type(item.get('native_tick')) is int and item['native_tick']>=previous
                and finite(item.get('mana_before')) and finite(item.get('mana_after')) and item['mana_after']>=0
                and item['mana_before']-item['mana_after']==item['paid'],
                'Every actual donor input must keep its exact positive native resource withdrawal')
        receipt=original_uuid(item.get('receipt'),'Original donor payment')
        require(receipt not in identities,'Original native donor payments cannot be duplicated')
        identities.add(receipt);previous=item['native_tick']
    require({manifestation,PAID_ATTACKS[identity]}<={item['ability'] for item in paid},
            'The original manifestation replay control and actual paid kit input are both required')
    if challenge:
        field_defense(donor,challenge_console)
    return {'journey_sha256':digest(path),'god_sha256':digest(god),'journey':row,'god':donor}


def native_stage_payments(console: str, expected: list[str]) -> dict:
    """Pair each original award with its subsequent post-level save, in order."""
    def unique(pairs):
        row = dict(pairs)
        require(len(row) == len(pairs), 'Repeated native award field')
        return row

    reward, settled = 'HG_AUTHORITY_NATIVE_REWARD', 'HG_AUTHORITY_SETTLED_BANK'
    events = [line for line in console.splitlines() if line.startswith((reward, settled))]
    require(len(events) == len(expected)*2, 'Missing or repeated native award or bank')
    payments = {}
    for idx, stage in enumerate(expected):
        payment, saved = events[2*idx:2*idx+2]
        require(payment.startswith(reward+' ') and len(payment) <= 2048
                and re.fullmatch(settled+' '+stage+' [0-9a-f]{64}', saved) is not None,
                'Unexpected native payment/checkpoint order')
        item = json.loads(payment[len(reward)+1:], object_pairs_hook=unique)
        keys = ('prior_level','prior_xp','prior_points','level','xp','points')
        require(type(item) is dict and set(item) == {'actor','attempt','stage','amount',*keys}
                and item['stage'] == stage and type(item['amount']) is int
                and all(type(item[k]) in (int,float) and 0 <= item[k] <= 2**53 for k in keys),
                'Malformed native award event')
        payments[stage] = item
    return payments


def stage_banks(runtime: Path, row: dict, console: str) -> list[dict]:
    """Independently reconcile saved player checkpoints, including failure prefixes.

    Only for the controlled uncapped profile. No trial kill XP or other earnings
    between Attunement and Divine. Native stat spending resumes after Divine.
    """
    import struct
    from verify_native_parking_commission import read_nbt, tag

    def identifier(compound, name):
        words=tag(compound,name,11)
        require(len(words)==4,'Bad UUID length in '+name)
        return original_uuid(str(uuid.UUID(bytes=struct.pack('>4i',*words))),name)

    identity=row['identity']
    actor=original_uuid(row['actor'],'Original actor')
    stages=row['returned_stages']
    require(identity in IDENTITIES and [s['kind'] for s in stages]==list(KINDS[:len(stages)]),
            'Unexpected order of native stage banks')
    rewards={'PARTIAL':4928,'COMPLETE':13312,'DIVINE':29952}
    hashes=re.findall(r'^HG_AUTHORITY_SETTLED_BANK (PARTIAL|COMPLETE|DIVINE) ([0-9a-f]{64})\r?$',console,re.M)
    require([kind for kind,_ in hashes]==[s['kind'] for s in stages if s['kind'] in rewards],
            'Missing or repeated post-level native checkpoint')
    payments=native_stage_payments(console,[stage['kind'] for stage in stages if stage['kind'] in rewards])
    expected={}
    used={actor}
    previous=None
    result=[]
    for stage in stages:
        kind=stage['kind']
        path=runtime/'shared-monarch-evidence'/identity/(kind.lower()+'-player.original.nbt')
        require(original_file(path,8*1024*1024) and digest(path)==stage['player_sha256'],
                'Missing or changed native player checkpoint')
        data=read_nbt(path,limit=8*1024*1024)
        require(identifier(data,'UUID')==actor,'Stage bank belongs to a different player')
        attempt=original_uuid(stage['attempt'],'Stage attempt')
        receipt=original_uuid(stage['return'],'Stage return')
        require(len(used|{attempt,receipt})==len(used)+2,'Replayed stage identifier')
        used.update((attempt,receipt))
        amount=rewards.get(kind,0)
        if amount:
            expected[identity+'/'+kind]=(actor,attempt,receipt,amount)
        records=data
        for key in ('NeoForgeData','PlayerPersisted','huntersgates:monarch_stage_xp_v1'):
            records=tag(records,key,10) if key in records else {}
        require(records.keys()==expected.keys(),'Missing, early or extraneous stage marker')
        for key,values in expected.items():
            marker=tag(records,key,10)
            require(set(marker)=={'schema','owner','attempt','receipt','xp'} and tag(marker,'schema',3)==1
                    and (identifier(marker,'owner'),identifier(marker,'attempt'),identifier(marker,'receipt'),
                         tag(marker,'xp',3))==values,'Original stage reward receipt mismatch')
        def bank_values(source):
            stats=tag(tag(source,'neoforge:attachments',10),'sololeveling:player_variables',10)
            level,xp,points=[tag(stats,k,6) for k in ('Level','Xp','SkillPoints')]
            require(all(math.isfinite(x) and x>=0 for x in (level,xp,points)) and level.is_integer()
                    and points.is_integer() and 150<=level<=2147483646,'Invalid native progression bank')
            if previous is not None:
                old,bank,unspent=previous
                cost=8*(int(level)**2-int(old)**2)
                require(level>=old and points==unspent+3*(level-old)
                        and abs(xp+cost-bank-amount)<1e-7,'Unexpected native XP, level or point change')
            return level,xp,points
        level,xp,points=bank_values(data)
        if amount:
            settled=path.with_name(kind.lower()+'-bank.original.nbt')
            require(original_file(settled,8*1024*1024) and digest(settled)==dict(hashes)[kind],
                    'Missing or changed settled native player checkpoint')
            saved=read_nbt(settled,limit=8*1024*1024)
            retained=tag(tag(tag(saved,'NeoForgeData',10),'PlayerPersisted',10),'huntersgates:monarch_stage_xp_v1',10)
            require(identifier(saved,'UUID')==actor and retained==records,'Settled player or receipt mismatch')
            level,xp,points=bank_values(saved)
            event=payments[kind]
            require(event['actor']==actor and event['attempt']==attempt and event['amount']==amount
                    and (event['prior_level'],event['prior_xp'],event['prior_points'])==previous
                    and (event['level'],event['xp'],event['points'])==(level,xp,points),
                    'Original native payment differs from the actor, attempt or adjacent saved banks')
        require(xp<8*(2*level+1),'Native leveling has not settled')
        previous=(level,xp,points)
        result.append(dict(kind=kind,level=level,xp=xp,points=points,award=amount))
    return result


def failed_stage_diagnostic(runtime: Path, identity: str, console_path: Path) -> dict:
    """Reconcile an interrupted controlled journey without qualifying it."""
    require(identity in IDENTITIES and original_file(console_path,64*1024*1024),
            'Missing bounded original console or campaign identity')
    path=runtime/'shared-monarch-evidence'/identity/'journey.failure.original.json'
    require(original_file(path,1024*1024),'Missing bounded native failure observation')
    row=json.loads(path.read_text(encoding='utf-8'))
    console=console_path.read_text(encoding='utf-8',errors='replace')
    require(isinstance(row,dict) and type(row.get('schema')) is int and row['schema']==1
            and row.get('identity')==identity and row.get('status')=='failed'
            and row.get('scope')=='diagnostic_only_original_return_checkpoints'
            and row.get('combined_journey_qualified') is False
            and row.get('starting')==profile(console,identity)['start'],
            'Failure observation does not match this controlled campaign')
    stages=row.get('returned_stages')
    require(isinstance(stages,list) and 0<len(stages)<=len(KINDS)
            and type(row.get('completed_return_checkpoints')) is int
            and len(stages)==row['completed_return_checkpoints'],'Missing or inconsistent returned stage count')
    for stage,kind in zip(stages,KINDS):
        require(isinstance(stage,dict) and stage.get('kind')==kind,'Unexpected failed return sequence')
        for source in ('player','world'):
            relative=Path('shared-monarch-evidence',identity,kind.lower()+'-'+source+'.original.nbt')
            require(stage[source+'_file'] in (relative.as_posix(),str(relative).replace('/','\\'))
                    and original_file(runtime/relative,64*1024*1024)
                    and digest(runtime/relative)==stage[source+'_sha256'],
                    'Missing or changed original '+source+' return')
    for source in ('player','world'):
        require(len({s[source+'_sha256'] for s in stages})==len(stages),'Reused checkpoint')
    return {'identity':identity,'actor':row['actor'],'combined_journey_qualified':False,
            'observation_sha256':digest(path),'console_sha256':digest(console_path),
            'returned_banks':stage_banks(runtime,row,console)}


def main() -> int:
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',default=os.environ.get('GITHUB_SHA',''))
    parser.add_argument('--contextual-solo',action='store_true')
    parser.add_argument('--field-balance',action='store_true',
                        help='Separate contextual comparison with 120 of the same returned points invested in Vitality')
    parser.add_argument('--measure-citadel',action='store_true',
                        help='Separate controlled S expedition on the same returned Divine Iron Body character.')
    parser.add_argument('--identity',choices=IDENTITIES,required=True)
    parser.add_argument('--gradle',default='gradlew.bat' if os.name=='nt' else './gradlew')
    parser.add_argument('--timeout',type=int,default=2400)
    args=parser.parse_args();require(60<=args.timeout<=2700,'One native component process remains bounded')
    require(not args.measure_citadel or args.contextual_solo,'The measurement is separate from ordinary solo qualification')
    require(not args.field_balance or (args.contextual_solo and not args.measure_citadel),
            'The field comparison cannot qualify the original direct or Citadel allocation')
    require(not any(k in os.environ for k in ('HG_ALPHA21_MEASURE_CITADEL','HG_ALPHA21_CITADEL_SPLIT','HG_ALPHA21_FIELD_BALANCE')),
            'Use the explicit --measure-citadel profile, not inherited controller flags')
    source=original.git('rev-parse','HEAD')
    require(re.fullmatch('[a-f0-9]{40}',args.source) is not None and args.source==source,'Exact committed source is required')
    require(not original.git('status','--porcelain','--untracked-files=all'),'Native evidence requires clean committed source')
    hashes={p:digest(ROOT/p) for p in SUPPORTING};selected=cases(args.identity)
    if args.contextual_solo:
        require(args.identity=='iron_body','Contextual test has a distinct Iron Body case')
        selected=[CHALLENGE]
    build=ROOT/'addon/build';require(not build.is_symlink(),'Native build cannot be linked');build.mkdir(exist_ok=True)
    run=datetime.now(timezone.utc).strftime('%Y%m%dT%H%M%S%fZ')+'-'+uuid.uuid4().hex[:8]
    output=build/'alpha2-shared-monarch'/args.identity/run;output.mkdir(parents=True,exist_ok=False)
    free=original.reserve(build);lock=build/'.alpha2-shared-monarch.lock'
    with lock.open('x',encoding='utf-8') as stream:stream.write(run+'\n')
    world=build/'alpha2-last-judgment-world';prior=output/'prior-runtime';owns=False;process=None
    expression='^(?:'+'|'.join(re.escape(n) for n in selected)+')$'
    command=[*gradle_launcher(args.gradle),'--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false',
             '-Palpha1Runtime=true','-Palpha2MonarchAdmissionTests=true','-Palpha2LastJudgmentTests=true',
             '-Palpha2SharedMonarchNativeClock=true',
             '-PgameTestFilter='+expression,':verifyPinnedDependencies',':verifyGameTestRuntimeIsolation',':runGameTestServer']
    if args.contextual_solo:
        command.insert(command.index('-Palpha2SharedMonarchNativeClock=true'),'-Palpha21ContextualSolo=true')
    record={'schema':1,'field_balance':args.field_balance,'measure_citadel':args.measure_citadel,'contextual_solo':args.contextual_solo,'source_commit':source,'source_tree':original.git('rev-parse','HEAD^{tree}'),'run':run,'identity':args.identity,
            'status':'failed','source_files':hashes,'required_cases':selected,'command':command,'native_process_exit':None,
            'initial_free_bytes':free,'natural_first_job_qualified':False,'rendered_survival_qualified':False,
            'limitations':['Historical Job, native class, Transcendent/research, S licence and finite initial resources are explicit inputs.',
                           'Ordinary native 20 TPS scheduling applies to this whole process; the unchanged 35-minute wall bound can expire before the 89,000-tick ceiling.',
                           'Every S encounter, physical Fragment, later trial/return and donor God interaction must run through actual native owners.',
                           'Component success is not a natural first-Job campaign or rendered/ordinary Survival acceptance.']}
    try:
        require(not world.is_symlink(),'Original native runtime cannot be linked')
        if world.exists():require(world.is_dir(),'Native runtime must be a directory');world.rename(prior)
        owns=True;(output/'prepared.json').write_text(json.dumps(record,indent=2)+'\n',encoding='utf-8')
        print('Running original '+args.identity+' shared Authority/God journey: '+str(output),flush=True)
        with (output/'console.original.log').open('xb') as log:
            env=os.environ.copy();env['GITHUB_SHA']=source
            if args.field_balance:
                env['HG_ALPHA21_FIELD_BALANCE']='1'
            if args.measure_citadel:
                env.update(HG_ALPHA21_MEASURE_CITADEL='1', HG_ALPHA21_CITADEL_SPLIT='1')
            process=subprocess.Popen(command,cwd=ROOT/'addon',env=env,stdout=log,stderr=subprocess.STDOUT,start_new_session=os.name!='nt')
            deadline=time.monotonic()+args.timeout
            try:
                while process.poll() is None:
                    original.reserve(build);require(time.monotonic()<deadline,'Bounded native process timeout');time.sleep(1)
            finally:original.stop(process,log)
        record['native_process_exit']=process.returncode
        xml=world/'gametest-results.xml';require(xml.stat().st_size<=4*1024*1024,'Native XML exceeds its bound')
        record['native']=validate_report(xml.read_bytes(),selected,process.returncode)
        console=output/'console.original.log';require(console.stat().st_size<=64*1024*1024,'Native console exceeds its bound')
        original_console=console.read_text(encoding='utf-8',errors='replace')
        record['original_native_clock']=native_clock(original_console)
        record['original_profile']=profile(original_console,args.identity)
        record['original_journey']=evidence(world,args.identity,record['original_profile'],
                                              challenge_console=original_console if args.contextual_solo else None)
        record['authority_stage_banks']=stage_banks(world,record['original_journey']['journey'],original_console)
        if args.measure_citadel:
            record['investment']=expedition_investment(original_console,record['original_journey']['journey']['actor'],
                                                         record['authority_stage_banks'][-1])
        elif args.contextual_solo:
            record['investment']=contextual_investment(original_console,record['original_journey']['journey']['actor'],
                                                         record['authority_stage_banks'][-1]['points'],field_balance=args.field_balance)
        record['original_s_admission']=admission_console(original_console,record['original_journey']['journey']['ordinary_s_admission'])
        record['saved_policy']=original.observe_saved(world,original.PHASES[1])
        require(original.git('rev-parse','HEAD')==source and not original.git('status','--porcelain','--untracked-files=all')
                and {p:digest(ROOT/p) for p in SUPPORTING}==hashes,'Original source changed during native qualification')
        record['status']='passed'
    except (OSError,ValueError,KeyError,subprocess.SubprocessError) as failure:
        record['failure']=type(failure).__name__+': '+str(failure)
        if owns and process is not None and process.returncode is not None:
            try:
                record['failed_return_diagnostic']=failed_stage_diagnostic(world,args.identity,output/'console.original.log')
            except Exception as diagnostic:
                # Never mask the original test failure or prevent its archival.
                record['failed_return_diagnostic_error']=type(diagnostic).__name__+': '+str(diagnostic)[:512]
    finally:
        if process is not None:record['native_process_exit']=process.returncode
        if owns and world.exists():world.rename(output/'runtime')
        if prior.exists():prior.rename(world)
        if (output/'console.original.log').is_file():record['console_sha256']=digest(output/'console.original.log')
        lock.unlink();record['final_free_bytes']=shutil.disk_usage(build).free
        (output/'result.json').write_text(json.dumps(record,indent=2)+'\n',encoding='utf-8')
    print(json.dumps({'status':record['status'],'identity':args.identity,'source':source,'evidence':str(output),'failure':record.get('failure')},indent=2),flush=True)
    return 0 if record['status']=='passed' else 1


if __name__=='__main__':
    try:sys.exit(main())
    except (OSError,ValueError,KeyError) as failure:print(str(failure),file=sys.stderr);sys.exit(1)
