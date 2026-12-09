"""Audit all nine actual saved personal campaigns, native payments and original rosters.

Earlier mastery, identity, learned techniques, discovery and finite owned gear are
explicit fixtures. This checks frozen native journals and debit observations;
amount/kind admission remains the callback runtime's responsibility, tested by JVM controls.
"""
import argparse, hashlib, json, re
from pathlib import Path
import xml.etree.ElementTree as ET
from verify_monarch_solo_trial import require, derived, load, REALM
from verify_monarch_authority_expedition import field, rows, records, uid, fact

# objective, ability, maximum gap, optional target/cast relation (index, same), self patient
# The table is independent of runtime source parsing and applies to v6 and Complete Evolution v7.
def goal(name, ability, gap=600, target=None, cast=None, patient=False):
    return name, ability, gap, target, cast, patient

def sequences(identity, stage):
    p=stage=="PARTIAL"
    form=lambda root:"monarch_"+root+"_manifestation"
    if identity=="shadow":
        r="monarch_shadow_retinue"; m=form("shadow")
        return [goal("retinue_pressure",r,2400),goal("mantle_reckoning",m)] if p else [goal("mantle_lead",m,2400),goal("retinue_follow",r),goal("retinue_flank",r,target=(1,False),cast=(1,True)),goal("mantle_finish",m,cast=(0,True))]
    if identity=="destruction":
        b="monarch_destruction_breath";m=form(identity)
        return [goal("ruin_front",b,2400),goal("ruin_sweep",b,60,(0,False),(0,True)),goal("dragon_advance",m,240)] if p else [goal("legion_marks",m,2400),goal("ruin_follows",b),goal("ruin_flank",b,60,(1,False),(1,True)),goal("dragon_heart_strikes",m,cast=(0,True))]
    if identity=="frost":
        d="monarch_frost_domain";m=form(identity)
        return [goal("winter_holds",d,2400),goal("guardian_reaches",m)] if p else [goal("winter_front",d,2400),goal("winter_second_front",d,200,(0,False),(0,True)),goal("guardian_advances",m),goal("winter_mantle_strikes",m,cast=(2,True))]
    if identity=="evolution":
        a="adaptation_1";m=form(identity);pack="monarch_evolution_pack"
        return [goal("carapace_reads",a,2400),goal("predator_answers",m,120,(0,True))] if p else [goal("carapace_reads_alone",a,2400),goal("predator_leads",m),goal("pack_follows",pack),goal("pack_changes_front",pack,target=(2,False),cast=(2,True))]
    if identity=="plague":
        d="monarch_plague_domain";b="monarch_plague_brood";m=form(identity)
        return [goal("colony_takes_hold_infection_v2",d,2400),goal("brood_converges",b,200,(0,True))] if p else [goal("colony_origin_infection_v2",d,2400),goal("colony_spreads_infection_v2",d,120,(0,False),(0,True)),goal("brood_reinforces",b,160,(0,True)),goal("living_colony_strikes",m,160,(1,True))]
    if identity=="iron_body":
        r="monarch_iron_rebuke";m=form("iron")
        return [goal("rebuke_absorbs",r,2400),goal("iron_answers_alone",m)] if p else [goal("rampart_endures_alone",r,2400),goal("tempered_counter",r,80,(0,True),(0,True)),goal("iron_advance",m)]
    if identity=="creation":
        c="monarch_creation_construct";w="monarch_creation_workshop";m=form(identity)
        return [goal("construct_engages",c,2400),goal("workshop_restores",w,240,patient=True)] if p else [goal("construct_engages_alone",c,2400),goal("own_equipment_restored",w,patient=True),goal("maker_answers",m),goal("construct_rebuilt",c,cast=(0,False))]
    if identity=="void":
        e="dimensional_manipulation_2";d="monarch_void_domain"
        return [goal("spatial_evasion",e,2400),goal("boundary_contains",d,240,(0,True))] if p else [goal("first_spatial_evasion",e,2400),goal("first_boundary",d,240,(0,True)),goal("second_spatial_evasion",e,1200,(0,False),(0,False)),goal("second_boundary",d,600,(2,True),(1,False))]
    if identity=="judgment":
        base=[goal("native_harm",None,2400),goal("verdict_personal_response","monarch_judgment_domain")]
        return base+[goal("bone_guard_alone",form(identity))] if p else base+[goal("own_wounds_restored","monarch_judgment_domain",160,cast=(1,True),patient=True),goal("personal_bone_guard",form(identity))]
    raise ValueError("Unknown Monarch")

IDS={"shadow","destruction","frost","evolution","plague","iron_body","creation","void","judgment"}

def audit(run):
    launch=json.loads((run/"launch.json").read_text(encoding="utf8"))
    require(launch.get("exit_code")==0 and launch.get("fresh_native_outputs") is True and not launch.get("verification_error") and not launch.get("interrupted"),"Native batch did not finish successfully")
    require(not launch.get("diff"),"Final matrix requires a clean committed checkout")
    xml=ET.parse(run/"native/gametest-results.xml")
    cases=list(xml.iter("testcase")); names=[c.get("name") for c in cases]
    expected={"same"+i.replace("_","")+"npcearnsbothstagesalone" for i in IDS-{"plague"}}|{"sameplaguenpcearnspartialandcompleteacrossdistinctsolotrials"}
    require(len(cases)==9 and set(names)==expected and len(set(names))==9 and not any(list(xml.iter(k)) for k in ("failure","error","skipped","disabled")),"Expected exactly nine executed passing solo journeys")
    saved=run/"actual-native-save";capture=json.loads((saved/"capture.json").read_text(encoding="utf8"))
    require(capture["source"]==launch["source"] and capture["completed_native_exit"]==0 and capture["fresh_xml"] is True,"Saved capture is not from the passing source")
    captured=[item["name"] for item in capture["files"]]
    require(len(captured)==len(set(captured)) and {"huntersgates_world_powers.dat","huntersgates_monarch_solo_trials.dat","sololeveling_dungeon_instances.dat"}<=set(captured),"Missing or repeated actual save capture")
    for item in capture["files"]:
        require(Path(item["name"]).name==item["name"],"Capture path escapes the saved directory")
        raw=(saved/item["name"]).read_bytes()
        require(len(raw)==item["bytes"] and hashlib.sha256(raw).hexdigest()==item["sha256"],"Changed actual save")
    authority=field(load(saved/"huntersgates_world_powers.dat"),"authority_v1",10)
    private=load(saved/"huntersgates_monarch_solo_trials.dat")
    require(field(authority,"schema",3)==1 and field(private,"schema",3)==1,"Unknown saved schema")
    progress=rows(authority,"progress");attempts=records(rows(authority,"attempts"),"id");fragments=records(rows(authority,"fragments"),"id");transactions=records(rows(authority,"transactions"),"id");visits=records(rows(private,"visits"),"instance")
    require(len(progress)==9 and {field(p,"monarch",8) for p in progress}==IDS,"Expected nine original completed owners")
    log=(run/"gradle.log").read_text(encoding="utf8",errors="replace")
    payments={}
    for m in re.finditer(r"HG_SOLO_NATIVE_PAYMENT holder=(\S+) body=(\S+) event=(\S+) ability=(\S+) paid=(\d+) tick=(\d+) world=(\S+) session=(\S+) fingerprint=([0-9a-f]{64})",log):
        h,b,e,a,n,t,w,s,f=m.groups();row=dict(holder=h,body=b,ability=a,paid=int(n),tick=int(t),world=w,session=s,fingerprint=f)
        require(e not in payments or payments[e]==row,"Changed native payment event");payments[e]=row
    require(payments and len({p["fingerprint"] for p in payments.values()})==1,"Missing debit observations or changed catalogue")
    spawns={}
    for m in re.finditer(r"HG_MONARCH_SOLO_ORIGINAL_SPAWN instance=(\S+) body=(\S+) encounter=(\S+) marker=(\S+) role=(\S+) level=(\d+) type=(\S+)",log):
        i,b,e,k,r,l,t=m.groups();require(b not in spawns,"Reused original enemy body");spawns[b]=dict(instance=i,encounter=e,marker=k,role=r,level=int(l),type=t)
    result=[];all_bodies=set();all_fragments=set();all_instances=set()
    for p in progress:
        identity=field(p,"monarch",8);holder=field(p,"holder",8);fragment=uid(p,"fragment");attune=attempts[uid(p,"attunement")]
        require(re.fullmatch(r"NATIVE_HUNTER:[0-9a-f-]{36}",holder),"Wrong typed owner or incomplete progression")
        require(fragment not in all_fragments,"Shared original fragment");all_fragments.add(fragment)
        f=fragments[fragment];require(field(f,"consumed",1)==1 and field(f,"issued",1)==1 and "reservation" not in f,"Unconsumed original fragment")
        require(field(attune,"status",8)=="COMPLETED" and field(attune,"stage",8)=="ATTUNED" and field(attune,"holder",8)==holder and uid(attune,"fragment")==fragment,"Changed original attunement")
        consumes=[t for t in transactions.values() if field(t,"kind",8)=="CONSUME" and uid(t,"fragment")==fragment]
        require(len(consumes)==1 and field(consumes[0],"status",8)=="COMMITTED" and uid(consumes[0],"native_receipt") and uid(consumes[0],"attempt")==uid(p,"attunement"),"Fragment consumption is not one original native receipt")
        custody=field(consumes[0],"from",10)
        require(field(custody,"kind",8)=="HUNTER_LOT" and uid(custody,"owner")==holder.split(":",1)[1],"Changed original owned material custody")
        af=[fact(x) for x in rows(attune,"facts")]
        require(len(af)==1 and af[0]["objective"]=="authority_"+identity+"_attuned_original_v1" and af[0]["target"]==fragment and af[0]["encounter"]==derived("authority_attunement:"+uid(p,"attunement")) and {af[0]["event"]}=={uid(x,"event") for x in rows(attune,"qualifying")},"Changed original attunement proof")
        require(sum(field(a,"holder",8)==holder for a in attempts.values())<=13,"Unbounded retry campaign")
        stages=[]
        for stage,key in (("PARTIAL","partial"),("COMPLETE","complete")):
            aid=uid(p,key);a=attempts[aid];fs=[fact(x) for x in rows(a,"facts")];by_event={x["event"]:x for x in fs}
            require(len(by_event)==len(fs) and field(a,"status",8)=="COMPLETED" and field(a,"stage",8)==stage and field(a,"holder",8)==holder and field(a,"monarch",8)==identity and uid(a,"fragment")==fragment and uid(a,"consumed_by")==uid(attune,"consumed_by"),"Changed completed stage custody")
            prefix="authority_"+identity+"_"+stage.lower()+"/"
            def one(objective):
                found=[x for x in fs if x["objective"]==objective];require(len(found)==1,"Missing or repeated objective: "+objective);return found[0]
            header=one(prefix+("solo_expedition_v7" if identity=="evolution" and stage=="COMPLETE" else "solo_expedition_v6"));instance=header["encounter"];body=header["target"]
            require(header["event"]==aid and header["native_cast"] is None and header["tick"]==field(a,"started_at",4) and all(x["encounter"]==instance for x in fs),"Changed original body, clock or instance")
            require(instance not in all_instances,"Reused trial instance");all_instances.add(instance)
            require(log.count("HG_MONARCH_SOLO_BOSS_GATE instance="+instance+" original_vanguard=4 confirmed_dead=4")==1,
                    "Guardian did not open through the original vanguard death gate")
            visit=visits[instance]
            require(field(visit,"holder",8)==holder and uid(visit,"body")==body and field(visit,"monarch",8)==identity and field(visit,"stage",8)==stage and field(visit,"status",8)=="CLOSED" and field(visit,"victory",1)==1,"Not a closed same-body personal victory")
            require(field(field(visit,"home",10),"dimension",8)=="minecraft:overworld","Changed original return realm")
            roster={b:s for b,s in spawns.items() if s["instance"]==instance}
            require(len(roster)==5 and all(s["level"]==(75 if stage=="PARTIAL" else 100) for s in roster.values()),"Changed personal native roster level/count")
            require({(s["encounter"],s["marker"],s["role"],s["type"]) for s in roster.values()}=={("vanguard","vanguard_"+str(n),"ELITE","minecraft:vindicator") for n in range(4)}|{("sovereign","sovereign_0","BOSS","minecraft:ravager")},"Changed original roster")
            used={aid};sessions=set();prior=[];last=header["tick"];paid=set()
            def debit(outcome,ability):
                cast=outcome["native_cast"];require(cast is not None,"Unpaid action")
                payment=by_event.get(derived("authority_payment:"+cast));observed=payments.get(cast)
                require(payment and payment["objective"]=="authority_paid_fatigue/"+ability and payment["target"]==body and payment["native_cast"]==cast and header["tick"]<payment["tick"]<=outcome["tick"],"Changed same-body saved payment")
                require(observed and observed["holder"]==holder and observed["body"]==body and observed["ability"]==ability and observed["world"]==REALM and 0<observed["paid"]<=100 and observed["tick"]==payment["tick"],"Missing actual native debit")
                used.add(payment["event"]);sessions.add(observed["session"]);paid.add(cast)
            seq=sequences(identity,stage)
            for name,ability,gap,target,cast,patient in seq:
                o=one(prefix+name);require(0<=o["tick"]-last<=gap,"Late or unordered objective")
                require(o["target"]==body if patient else o["target"] in roster,"Not an original hostile or original self patient")
                if target:require((o["target"]==prior[target[0]]["target"])==target[1],"Changed target relation")
                if cast:require((o["native_cast"]==prior[cast[0]]["native_cast"])==cast[1],"Changed original paid source relation")
                if ability is None:require(o["native_cast"] is None,"Incoming harm was relabeled as a cast")
                else:debit(o,ability)
                used.add(o["event"]);prior.append(o);last=o["tick"]
            allowed={g[1] for g in seq if g[1]}
            for index in range(1,31):
                continuation=[x for x in fs if x["objective"].startswith(prefix+"continuation_"+str(index)+"/")]
                if not continuation:break
                require(len(continuation)==1,"Duplicate continuation");o=continuation[0];ability=o["objective"].rsplit("/",1)[1]
                require(ability in allowed and o["target"] in roster and 0<o["tick"]-last<=2400,"Foreign or late continuation")
                debit(o,ability);used.add(o["event"]);last=o["tick"]
            terminal=one(prefix+"exceptional_defeat_v1");boss=roster.get(terminal["target"])
            require(boss and boss["role"]=="BOSS" and terminal["event"]==derived("authority_terminal:"+holder+":"+instance) and terminal["native_cast"] is None and 0<=terminal["tick"]-last<=2400 and terminal["tick"]-header["tick"]<=18000 and terminal["tick"]==field(a,"ended_at",4),"Not the original chronological guardian defeat")
            used.add(terminal["event"])
            require(used==set(by_event)=={uid(q,"event") for q in rows(a,"qualifying")} and len(sessions)==1,"Frozen proof contains unrelated/missing facts or replacement sessions")
            stages.append(dict(stage=stage,attempt=aid,instance=instance,body=body,session=next(iter(sessions)),paid_casts=len(paid),elapsed=terminal["tick"]-header["tick"]))
        require(stages[0]["body"]==stages[1]["body"] and stages[0]["session"]!=stages[1]["session"],"Different character or reused continuous session")
        require(stages[0]["body"] not in all_bodies,"Shared original character");all_bodies.add(stages[0]["body"])
        result.append(dict(monarch=identity,holder=holder,original_fragment=fragment,stages=stages))
    require({i for i,v in visits.items() if field(v,"victory",1)}==all_instances,"Unexplained victory outside the frozen awards")
    require(len(all_fragments)==len(fragments)==9 and all(field(v,"status",8)=="CLOSED" for v in visits.values()),"Extra fragments or unfinished reservations")
    return dict(status="pass",scope="nine_actual_saved_solo_campaigns_and_observed_native_debits",source_commit=launch["source"],campaigns=sorted(result,key=lambda x:x["monarch"]),full_game_acquisition_claim=False,process_restart_claim=False)

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("run",type=Path);p.add_argument("--output",type=Path);a=p.parse_args();result=audit(a.run.resolve());raw=json.dumps(result,indent=2)+"\n"
    if a.output:a.output.write_text(raw,encoding="utf8")
    print(raw,end="")
if __name__=="__main__":main()
