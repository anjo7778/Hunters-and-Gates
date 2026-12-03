package com.huntersandgates.families.sans;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import static com.huntersandgates.families.sans.JudgmentTrialRules.*;

/** Test-source-only ordered witness fixture. This is not actual hall gameplay evidence. */
public final class JudgmentSelectionFixture {
    private JudgmentSelectionFixture(){}
    private static void send(Attempt a,Kind kind,String detail,long tick,UUID source){
        if(!a.accept(new Witness(a.owner(),a.id(),a.chamber(),kind,source,tick,detail)))
            throw new AssertionError("Cannot seed ordered selection fixture "+kind);
    }
    private static void many(Attempt a,Kind kind,int n,long tick){
        for(int i=0;i<n;i++)send(a,kind,"",tick+i,UUID.randomUUID());
    }
    public static void certify(ServerPlayer player){
        for(int room=0;room<Chamber.values().length;room++){
            var a=JudgmentTrialStore.beginOrResumeJob(player).orElseThrow();
            if(a.checkpoint()!=room)throw new AssertionError("Unexpected fixture checkpoint");
            switch(a.chamber()){
                case BONES -> {
                    many(a,Kind.GUARDIAN_DEFEAT,8,0);
                    send(a,Kind.PAID_TECHNIQUE,"bone_barrage",8,UUID.randomUUID());
                    send(a,Kind.PAID_TECHNIQUE,"sans_bone_lance",9,UUID.randomUUID());
                    send(a,Kind.PAID_TECHNIQUE,"sans_bone_spikes",10,UUID.randomUUID());
                }
                case ARSENAL -> {many(a,Kind.MELEE_HIT,12,0);many(a,Kind.GUARD,3,12);many(a,Kind.DUELIST_DEFEAT,1,15);}
                case ENDURANCE -> {
                    for(int i=1;i<=3;i++)send(a,Kind.WAVE_CLEAR,"wave_"+i,i,UUID.randomUUID());
                    for(int i=0;i<1800;i++)send(a,Kind.ACTIVE_TICK,"",4+i,null);
                }
                case SPACE -> {many(a,Kind.SEAL,4,0);many(a,Kind.SAFE_EVASION,4,4);}
                case SOUL -> {many(a,Kind.GUARDIAN_DEFEAT,3,0);many(a,Kind.SOUL_OUTCOME,3,3);}
                case COLOSSUS -> {
                    UUID boss=UUID.randomUUID();
                    for(int i=1;i<=3;i++)send(a,Kind.BOSS_PHASE,"phase_"+i,i,boss);
                    send(a,Kind.BOSS_DEFEAT,"",4,boss);
                }
            }
            if(!JudgmentTrialStore.checkpointJob(player,a))throw new AssertionError("Could not persist fixture certificate");
        }
    }
}
