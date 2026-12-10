package com.huntersandgates.monster;

import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import java.util.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Actual ecology ownership and scheduler scenarios for the intelligence extension. */
public final class MonsterIntelligenceSocietyAssertions {
    private static final Region HOME=new Region(0,0);
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static void clock(MonsterSocietyState state,long tick,long day){state.configureIntelligenceClock(Optional.of(new ColonyIntelligence.Clock(tick,day)));}
    private static void advance(MonsterSocietyState state,long day){while(state.completedDay()<day){long next=state.completedDay()+1;clock(state,next*24_000L,next);check(state.advance(next,MAX_VISITS)>0,"Bounded ecology must progress");}}
    public static void authenticatedWitnessAndPreparedDefense(){
        var state=new MonsterSocietyState(31,0);state.found(HOME,Species.GOBLIN,0);advance(state,30);
        var lease=state.reservePresence(HOME).orElseThrow();UUID individual=state.presenceVitals(HOME).orElseThrow().individualId();
        var control=MonsterSocietyState.decode(state.encode());UUID opponent=new UUID(1,8);long tick=30*24_000L+30;clock(state,tick,30);
        var first=new ColonyIntelligence.Report(new UUID(4,1),individual,opponent,"attack:beam",tick-2,90,true);
        check(!state.reportPresenceKnowledge(HOME,new UUID(4,99),individual,first,tick),"Stale or invented lease cannot report knowledge");
        check(!state.reportPresenceKnowledge(HOME,lease.id(),new UUID(5,99),first,tick),"Foreign individual cannot impersonate existing representative");
        clock(state,tick-3,30);check(!state.reportPresenceKnowledge(HOME,lease.id(),individual,first,tick-3),"Future perception cannot be reported");
        clock(state,tick,30);check(state.reportPresenceKnowledge(HOME,lease.id(),individual,first,tick),"Actual conserved witness may report");
        check(!state.reportPresenceKnowledge(HOME,lease.id(),individual,first,tick),"Replay cannot double exposure");
        var second=new ColonyIntelligence.Report(new UUID(4,2),individual,opponent,"attack:beam",tick-1,90,true);
        check(state.reportPresenceKnowledge(HOME,lease.id(),individual,second,tick),"Independent repeated harm is learned");
        check(state.groupKnowledge(HOME,tick).getFirst().harmfulExposures()==2,"Group remembers evidence rather than inventing immunity");
        var saved=MonsterSocietyState.decode(state.encode());check(Arrays.equals(state.encode(),saved.encode()),"Native lease and knowledge share durable ownership");
        advance(state,31);advance(control,31);
        check(state.preparingDefense(HOME,31)&&state.campaign(HOME).orElseThrow().objective()==MonsterCampaigns.Objective.DEFEND,"Learned danger changes real campaign decisions");
        check(state.castes(HOME).defenders()>=control.castes(HOME).defenders(),"Existing guards are reassigned to defense");
        check(state.totalRegionPopulation(HOME)==control.totalRegionPopulation(HOME),"Intelligence creates no extra defenders");
        state.configureIntelligence(IntelligenceSettings.defaults().withSophistication(IntelligenceSettings.Sophistication.BASIC));
        check(!state.preparingDefense(HOME,31),"Basic preset disables learned strategic preparation");
        check(state.cancelPresence(HOME,lease.id()),"Original reserved guard is returned once");
        check(!state.reportPresenceKnowledge(HOME,lease.id(),individual,new ColonyIntelligence.Report(new UUID(4,3),individual,opponent,"attack:beam",31*24_000L,90,true),31*24_000L),
                "Released lease cannot submit further observations");
    }
    public static void legacyMigrationAndStrictDecode(){
        var original=new MonsterSocietyState(77,0);original.found(HOME,Species.ORC,0);
        byte[] current=original.encode();check(current[current.length-1]==0,"Empty appended knowledge ledger");
        byte[] schema9=Arrays.copyOf(current,current.length-8);schema9[3]=9;
        var migrated=MonsterSocietyState.decode(schema9);
        check(migrated.colony(HOME).equals(original.colony(HOME))&&migrated.intelligence().groups()==0,"Schema9 migrates real colony with no fabricated memories");
        clock(migrated,0,0);var lease=migrated.reservePresence(HOME).orElseThrow();var id=migrated.presenceVitals(HOME).orElseThrow().individualId();
        check(migrated.reportPresenceKnowledge(HOME,lease.id(),id,new ColonyIntelligence.Report(new UUID(2,3),id,new UUID(1,1),"melee",0,80,true),0),"Migrated real creature can acquire new experience");
        byte[] invalid=migrated.encode();invalid[invalid.length-5]=127;
        boolean rejected=false;try{MonsterSocietyState.decode(invalid);}catch(IllegalArgumentException expected){rejected=true;}
        check(rejected,"Malformed knowledge enum is rejected instead of resetting the save");
    }
    public static void disabledIntelligencePreservesNativeOwner(){
        var state=new MonsterSocietyState(31,0);state.found(HOME,Species.GOBLIN,0);advance(state,30);
        var lease=state.reservePresence(HOME).orElseThrow();UUID individual=state.presenceVitals(HOME).orElseThrow().individualId();
        var control=MonsterSocietyState.decode(state.encode());UUID opponent=new UUID(1,8);long tick=30*24_000L+30;clock(state,tick,30);
        for(int n=0;n<2;n++)check(state.reportPresenceKnowledge(HOME,lease.id(),individual,
                new ColonyIntelligence.Report(new UUID(7,n),individual,opponent,"attack:beam",tick-2+n,90,true),tick),
                "An enabled representative learns actual repeated danger");
        clock(state,31*24_000L,31);check(state.preparingDefense(HOME,31),"Learned strategy is available before disabling");
        byte[] retained=knowledgeBytes(state);
        state.configureIntelligence(IntelligenceSettings.defaults(),false);
        control.configureIntelligence(IntelligenceSettings.defaults(),false);
        state.configureIntelligence(IntelligenceSettings.defaults());
        check(!state.preparingDefense(HOME,31),"One-argument refresh cannot re-enable a disabled world");
        check(!state.reportPresenceKnowledge(HOME,lease.id(),individual,
                new ColonyIntelligence.Report(new UUID(7,9),individual,opponent,"attack:beam",tick,90,true),tick),
                "Disabled cognition accepts no new witnessed learning");
        advance(state,36);advance(control,36);
        check(Arrays.equals(retained,knowledgeBytes(state)),"Disabled daily contacts and returning missions preserve the ledger without learning");
        check(state.colonies().equals(control.colonies())&&state.campaign(HOME).equals(control.campaign(HOME))
                &&state.expedition(HOME).equals(control.expedition(HOME)),"Native population and strategic owner continue without intelligence overrides");
        check(state.presence(HOME).filter(p->p.id().equals(lease.id())).isPresent(),"Disabling does not consume or replace the original physical lease");
        state.configureIntelligence(IntelligenceSettings.defaults(),true);
        check(state.preparingDefense(HOME,36),"Re-enabling restores still-valid learned evidence without fabricating history");
    }
    private static byte[] knowledgeBytes(MonsterSocietyState state){
        try{
            var bytes=new java.io.ByteArrayOutputStream();var out=new java.io.DataOutputStream(bytes);
            state.intelligence().write(out);return bytes.toByteArray();
        }catch(java.io.IOException impossible){throw new AssertionError(impossible);}
    }
    public static void escapedFounderDebriefsWithoutGivingAReplacementItsIdentity(){
        var state=new MonsterSocietyState(87,0);UUID incident=new UUID(80,1),source=new UUID(80,2),opponent=new UUID(80,3);
        var anchor=new MonsterDisasters.BlockAnchor(8,64,8);
        check(state.disasters().observeEscape(incident,source,Species.GOBLIN,2,"Observed escape",anchor,0),"Actual source enters existing native provenance ledger");
        var report=new ColonyIntelligence.Report(new UUID(80,4),source,opponent,"attack:beam",10,90,true);
        check(!state.reportEscapeKnowledge(incident,source,HOME,report,20),"A still-physical tracked source cannot remotely seed an unowned colony");
        check(state.disasters().transfer(state,incident,source,HOME,2),"Existing transfer admits exactly one native survivor");
        clock(state,48_000,2);check(state.reportEscapeKnowledge(incident,source,HOME,report,48_000),"The exact surviving founder debriefs its own actual pre-founding experience");
        check(state.groupKnowledge(HOME,20).isEmpty(),"A report is unavailable before its genuine delivery day");
        check(!state.reportEscapeKnowledge(incident,source,HOME,report,48_000),"Handoff replay cannot duplicate learning");
        check(!state.reportEscapeKnowledge(new UUID(90,1),source,HOME,
                new ColonyIntelligence.Report(new UUID(80,5),source,opponent,"attack:beam",11,90,true),48_000),"A foreign operation cannot claim the source witness");
        check(state.totalRegionPopulation(HOME)==1&&state.groupKnowledge(HOME,48_000).getFirst().sourceId().equals(source)
                &&state.groupKnowledge(HOME,48_000).getFirst().origin()==ColonyIntelligence.Origin.ESCAPE_DEBRIEF,
                "Report preserves source provenance while population stays in the one existing census");
        var restored=MonsterSocietyState.decode(state.encode());check(Arrays.equals(state.encode(),restored.encode()),"Transfer receipt and original report persist in the same owner checkpoint");
        check(state.reservePresence(HOME).isEmpty(),"The lone transferred founder does not create a free guard");
        for(int n=0;n<2;n++){
            UUID added=new UUID(81,n);check(state.disasters().observeEscape(incident,added,Species.GOBLIN,2,"Observed escape",anchor,0)
                    &&state.disasters().transfer(state,incident,added,HOME,2),"Each additional native resident enters through its own real transfer");
        }
        var lease=state.reservePresence(HOME).orElseThrow();
        check(!state.presenceVitals(HOME).orElseThrow().individualId().equals(source),"A separately conserved sentry does not impersonate the native founder or inherit firsthand history");
        state.cancelPresence(HOME,lease.id());
    }
    public static void returningScoutDeliversOnlyAfterArrival(){
        var state=new MonsterSocietyState(9,0);state.found(HOME,Species.GOBLIN,0);
        for(var region:List.of(new Region(1,0),new Region(-1,0),new Region(0,1),new Region(0,-1)))state.found(region,Species.ORC,0);
        MonsterExpeditions.Mission witnessed=null;
        for(long day=1;day<=180&&witnessed==null;day++){
            advance(state,day);var mission=state.expedition(HOME).orElse(null);
            if(mission!=null&&mission.kind()==MonsterExpeditions.Kind.SCOUT&&mission.status()==MonsterExpeditions.Status.RETURNING
                    &&mission.observation()==MonsterExpeditions.Observation.RIVAL){
                witnessed=mission;
                UUID event=mission.id();check(state.groupKnowledge(HOME,day*24_000L).stream().noneMatch(k->k.eventId().equals(event)),
                        "Home has no scout debrief while messenger is still away");
            }
        }
        check(witnessed!=null,"A natural funded expedition scouts a nearby rival");
        advance(state,witnessed.due());UUID event=witnessed.id();
        check(state.groupKnowledge(HOME,state.completedDay()*24_000L).stream().anyMatch(k->k.eventId().equals(event)
                &&k.origin()==ColonyIntelligence.Origin.SCOUT_DEBRIEF&&k.sourceId().equals(event)),"Actual returning scout delivers provenance-bearing observation");
        var restored=MonsterSocietyState.decode(state.encode());
        check(Arrays.equals(state.encode(),restored.encode()),"Delivered report and mission settlement persist together");
    }
}
