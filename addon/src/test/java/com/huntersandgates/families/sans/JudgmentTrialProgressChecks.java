package com.huntersandgates.families.sans;

import java.util.*;
import static com.huntersandgates.families.sans.JudgmentTrialRules.*;
import static com.huntersandgates.families.sans.JudgmentTrialProgress.Trial;

public final class JudgmentTrialProgressChecks {
    private static int checks;private static long ids=20,tick;
    private static UUID id(){return new UUID(1,ids++);}
    private static void check(boolean condition){if(!condition)throw new AssertionError("Check "+checks);checks++;}
    private static void send(Attempt a,Kind kind,UUID source,String detail){tick+=20;check(a.accept(new Witness(a.owner(),a.id(),a.chamber(),kind,source,tick,detail)));}
    private static void many(Attempt a,Kind kind,int count){for(int i=0;i<count;i++)send(a,kind,id(),"");}
    private static void time(Attempt a,int count){for(int i=0;i<count;i++){tick++;check(a.accept(new Witness(a.owner(),a.id(),a.chamber(),Kind.ACTIVE_TICK,null,tick,"")));}}
    private static void room(Attempt a){
        boolean advanced=a.trial()==Trial.TRANSCENDENCE;
        switch(a.chamber()){
            case BONES -> {
                many(a,Kind.GUARDIAN_DEFEAT,advanced?3:8);
                for(int i=0;i<(advanced?6:3);i++)send(a,Kind.PAID_TECHNIQUE,id(),List.of("bone_barrage","sans_bone_lance","sans_bone_spikes").get(i%(advanced?2:3)));
                if(advanced)many(a,Kind.HAZARD_EVASION,3);
            }
            case ARSENAL -> {many(a,Kind.MELEE_HIT,12);many(a,Kind.GUARD,3);many(a,Kind.DUELIST_DEFEAT,1);}
            case ENDURANCE -> {for(int i=1;i<=3;i++)send(a,Kind.WAVE_CLEAR,id(),"wave_"+i);time(a,1800);}
            case SPACE -> {many(a,Kind.SEAL,4);many(a,Kind.SAFE_EVASION,4);if(advanced)many(a,Kind.GUARD,2);}
            case SOUL -> {many(a,Kind.GUARDIAN_DEFEAT,3);many(a,Kind.SOUL_OUTCOME,3);if(advanced)many(a,Kind.CHANNEL_INTERRUPT,1);}
            case BLASTERS -> {
                many(a,Kind.FORMATION_OUTCOME,3);
                check(!a.accept(new Witness(a.owner(),a.id(),a.chamber(),Kind.COLOSSUS_OUTCOME,id(),tick,"legacy")));
                for(int i=0;i<6;i++)send(a,Kind.PERSONAL_OUTCOME,id(),"bone");
                for(int i=0;i<20;i++)send(a,Kind.PERSONAL_SECOND,a.owner(),"recent_personal_outcome");many(a,Kind.ROOM_CLEAR,1);
            }
            case OSTEOFORGE -> {
                for(String form:List.of("spear","staff","eclipse"))for(int i=0;i<2;i++)send(a,Kind.WEAPON_HIT,id(),form);
                many(a,Kind.GUARD,2);many(a,Kind.SAFE_SWITCH,2);many(a,Kind.DUELIST_DEFEAT,1);
            }
            case VITALITY -> {for(int i=1;i<=2;i++)send(a,Kind.WAVE_CLEAR,id(),"wave_"+i);many(a,Kind.WOUND_HEAL,2);time(a,1200);}
            case COLOSSUS -> {
                if(advanced){
                    for(String root:List.of("bone_barrage:bone","sans_bone_lance:bone","gaster_blaster:blaster","sans_soul_impact:soul"))send(a,Kind.ROOT_OUTCOME,id(),root);
                    time(a,2400);
                }
                UUID boss=id();
                check(!a.accept(new Witness(a.owner(),a.id(),a.chamber(),Kind.BOSS_DEFEAT,boss,tick,"")));
                check(!a.accept(new Witness(a.owner(),a.id(),a.chamber(),Kind.BOSS_PHASE,boss,tick,"phase_2")));
                for(int i=1;i<=3;i++)send(a,Kind.BOSS_PHASE,boss,"phase_"+i);send(a,Kind.BOSS_DEFEAT,boss,"");
            }
            default -> throw new AssertionError("Only implemented native trials are exercised");
        }
    }
    private static JudgmentTrialProgress finish(JudgmentTrialProgress before,Trial trial){
        var state=before.begin(trial,id()).orElseThrow();
        check(state.begin(trial,id()).isEmpty());check(state.abandon(id()).isEmpty());
        check(state.afterInterruption().equals(state));
        for(int i=0;i<chamberCount(trial);i++){
            var proof=state.resume().orElseThrow();check(proof.checkpoint()==i);
            check(state.advance(Attempt.resume(id(),proof.id(),trial,i)).isEmpty());
            check(state.advance(proof).isEmpty());room(proof);check(proof.checkpoint()==i+1);
            var next=state.advance(proof).orElseThrow();check(next.advance(proof).isEmpty());
            state=JudgmentTrialProgress.decode(state.owner(),next.encode()).orElseThrow();check(state.equals(next));
        }
        check(state.certified(trial));check(state.activeTrial()==null&&state.attempt()==null);return state;
    }
    public static void main(String[] args){
        UUID owner=id();var empty=JudgmentTrialProgress.initial(owner);
        check(empty.begin(Trial.AUTHORITY,id()).isEmpty());check(empty.begin(Trial.ASCENSION,id()).isEmpty());
        check(JudgmentTrialProgress.decode(id(),empty.encode()).isEmpty());
        for(String bad:List.of("","1:"+owner+":0:-:1","1:"+owner+":3:"+id()+":0","2:"+owner+":16:-:-:0","2:"+owner+":0:TRANSCENDENCE:-:0","2:"+owner+":0:JOB_CHANGE:"+id()+":6","2:"+owner+":0:TRANSCENDENCE:"+id()+":7"))
            check(JudgmentTrialProgress.decode(owner,bad).isEmpty());
        // T is intentionally first: another native job, or no job, cannot create a certificate cycle.
        var t=finish(empty,Trial.TRANSCENDENCE);check(t.certificateMask()==Trial.TRANSCENDENCE.bit());check(!t.certified(Trial.JOB_CHANGE));
        var nativeJobAdmission=t.begin(Trial.AUTHORITY,id()).orElseThrow();
        check(!nativeJobAdmission.certified(Trial.JOB_CHANGE));
        check(nativeJobAdmission.afterInterruption().equals(t));
        var both=finish(t,Trial.JOB_CHANGE);check(both.certificateMask()==3);
        var continuous=both.begin(Trial.AUTHORITY,id()).orElseThrow();check(continuous.afterInterruption().equals(both));
        var authority=new JudgmentTrialProgress(owner,7,null,null,0);
        var ascension=authority.begin(Trial.ASCENSION,id()).orElseThrow();check(ascension.afterInterruption().equals(authority));
        for(int count=0;count<=3;count++){
            var migrated=JudgmentTrialProgress.decode(owner,"1:"+owner+":"+count+":-:0").orElseThrow();
            check(migrated.certificateMask()==(1<<count)-1);check(JudgmentTrialProgress.decode(owner,migrated.encode()).orElseThrow().equals(migrated));
        }
        for(int cap:new int[]{0,1,2,40,60,99,100,150,-1}){
            int previous=0;
            for(int level=1;level<=100;level++){int effective=SansProgressionLevels.effective(level,cap);check(effective>=previous);check(effective>=1);previous=effective;}
            check(SansProgressionLevels.effective(100,cap)==(cap>=1&&cap<100?cap:100));
        }
        check(SansProgressionLevels.effective(40,60)==24);
        check(stage(false,true,100,63,true,true,true,true)==Stage.UNCLAIMED);
        check(stage(true,true,100,63,true,false,true,true)==Stage.SOUL_WARDEN);
        check(stage(true,true,100,63,true,true,false,true)==Stage.SOVEREIGN_OF_JUDGMENT);
        System.out.println("Judgment independent progression: "+checks+" checks passed");
    }
}
