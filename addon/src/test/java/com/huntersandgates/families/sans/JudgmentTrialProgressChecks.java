package com.huntersandgates.families.sans;

import java.util.UUID;
import static com.huntersandgates.families.sans.JudgmentTrialRules.*;
import static com.huntersandgates.families.sans.JudgmentTrialProgress.Trial;

public final class JudgmentTrialProgressChecks {
    private static int checks;
    private static long ids=20;
    private static UUID id(){return new UUID(1,ids++);}
    private static void check(boolean condition){if(!condition)throw new AssertionError("Check "+checks);checks++;}
    private static boolean send(Attempt a,Kind kind,UUID source,long tick,String detail){return a.accept(new Witness(a.owner(),a.id(),a.chamber(),kind,source,tick,detail));}
    private static void distinct(Attempt a,Kind kind,int count,long tick){for(int i=0;i<count;i++)check(send(a,kind,id(),tick+i,""));}
    private static void chamber(Attempt a){
        switch(a.chamber()){
            case BONES -> {
                distinct(a,Kind.GUARDIAN_DEFEAT,8,0);
                UUID receipt=id();check(!send(a,Kind.PAID_TECHNIQUE,null,8,"bone_barrage"));
                check(send(a,Kind.PAID_TECHNIQUE,receipt,8,"bone_barrage"));
                check(!send(a,Kind.PAID_TECHNIQUE,receipt,9,"sans_bone_lance"));
                check(!send(a,Kind.PAID_TECHNIQUE,id(),7,"sans_bone_lance"));
                check(!send(a,Kind.PAID_TECHNIQUE,id(),9,"bone_barrage"));
                check(send(a,Kind.PAID_TECHNIQUE,id(),9,"sans_bone_lance"));
                check(send(a,Kind.PAID_TECHNIQUE,id(),10,"sans_bone_spikes"));
            }
            case ARSENAL -> {distinct(a,Kind.MELEE_HIT,12,0);distinct(a,Kind.GUARD,3,12);distinct(a,Kind.DUELIST_DEFEAT,1,15);}
            case ENDURANCE -> {
                check(!send(a,Kind.WAVE_CLEAR,id(),0,"wave_3"));
                for(int i=0;i<3;i++)check(send(a,Kind.WAVE_CLEAR,id(),i,"wave_"+(i+1)));
                for(int tick=3;tick<1802;tick++){
                    check(send(a,Kind.ACTIVE_TICK,null,tick,""));check(!send(a,Kind.ACTIVE_TICK,null,tick,""));
                }
                check(a.chamber()==Chamber.ENDURANCE);check(send(a,Kind.ACTIVE_TICK,null,1802,""));
            }
            case SPACE -> {distinct(a,Kind.SEAL,4,0);distinct(a,Kind.SAFE_EVASION,4,4);}
            case SOUL -> {distinct(a,Kind.GUARDIAN_DEFEAT,3,0);distinct(a,Kind.SOUL_OUTCOME,3,3);}
            case COLOSSUS -> {
                UUID boss=id();check(!send(a,Kind.BOSS_DEFEAT,boss,0,""));
                check(!send(a,Kind.BOSS_PHASE,boss,0,"phase_2"));
                check(send(a,Kind.BOSS_PHASE,boss,0,"phase_1"));
                check(!send(a,Kind.BOSS_PHASE,boss,1,"phase_1"));
                check(!send(a,Kind.BOSS_PHASE,id(),1,"phase_2"));
                check(send(a,Kind.BOSS_PHASE,boss,1,"phase_2"));
                check(!send(a,Kind.BOSS_DEFEAT,boss,2,""));
                check(send(a,Kind.BOSS_PHASE,boss,2,"phase_3"));
                check(!send(a,Kind.BOSS_DEFEAT,id(),3,""));
                check(send(a,Kind.BOSS_DEFEAT,boss,3,""));
            }
        }
    }
    public static void main(String[] args){
        UUID owner=id(),other=id();var state=JudgmentTrialProgress.initial(owner);
        check(state.next().orElseThrow()==Trial.JOB_CHANGE);
        check(state.begin(Trial.AUTHORITY,id()).isEmpty());
        check(state.begin(Trial.JOB_CHANGE,owner).isEmpty());
        check(JudgmentTrialProgress.decode(other,state.encode()).isEmpty());
        for(String invalid:new String[]{"","2:"+owner+":0:-:0","1:"+owner+":4:-:0","1:"+owner+":0:-:1",
                "1:"+owner+":0:"+owner+":0","1:"+owner+":3:"+id()+":0","1:"+owner+":00:-:0",
                "1:"+owner+":0:"+id()+":6","1:"+owner+":0:00000000-0000-0000-0000-000000000000:0","x".repeat(97)})
            check(JudgmentTrialProgress.decode(owner,invalid).isEmpty());
        for(var trial:Trial.values()){
            UUID attempt=id();var started=state.begin(trial,attempt).orElseThrow();
            check(started.begin(trial,id()).isEmpty());check(started.abandon(id()).isEmpty());
            check(started.abandon(attempt).orElseThrow().equals(state));
            check(started.afterInterruption().equals(trial==Trial.AUTHORITY?state:started));
            check(started.advance(Attempt.resume(other,attempt,1)).isEmpty());
            check(started.advance(Attempt.resume(owner,id(),1)).isEmpty());
            check(started.advance(Attempt.resume(owner,attempt,2)).isEmpty());
            check(started.advance(Attempt.resume(owner,attempt,1)).isEmpty());
            var partial=started.resume().orElseThrow();check(send(partial,Kind.GUARDIAN_DEFEAT,id(),0,""));
            check(started.advance(partial).isEmpty());
            state=JudgmentTrialProgress.decode(owner,started.encode()).orElseThrow();
            for(int i=0;i<Chamber.values().length;i++){
                var proof=state.resume().orElseThrow();check(proof.checkpoint()==i);
                chamber(proof);check(proof.checkpoint()==i+1);
                var next=state.advance(proof).orElseThrow();check(next.advance(proof).isEmpty());
                state=JudgmentTrialProgress.decode(owner,next.encode()).orElseThrow();check(state.equals(next));
                if(i<5){
                    check(!state.certified(trial));
                    check(state.afterInterruption().equals(trial==Trial.AUTHORITY?started.abandon(attempt).orElseThrow():state));
                }
            }
            check(state.certified(trial));check(state.attempt()==null&&state.chambers()==0);
        }
        check(state.next().isEmpty());check(state.begin(Trial.AUTHORITY,id()).isEmpty());
        check(stage(false,true,100,63,true,true,true,true)==Stage.UNCLAIMED);
        check(stage(true,true,100,63,true,false,true,true)==Stage.SOUL_WARDEN);
        check(stage(true,true,100,63,true,true,false,true)==Stage.SOVEREIGN_OF_JUDGMENT);
        check(stage(true,true,100,63,true,true,true,true)==Stage.ABSOLUTE_JUDGMENT);
        System.out.println("Judgment trial checkpoint: "+checks+" checks passed");
    }
}
