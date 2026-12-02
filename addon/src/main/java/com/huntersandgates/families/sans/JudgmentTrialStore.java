package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.mojang.serialization.Codec;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Private server-side Job Change trial checkpoint owner. No player command or native job grant. */
public final class JudgmentTrialStore {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    private static final Supplier<AttachmentType<String>> STATE=ATTACHMENTS.register("sans_judgment_trial",
            ()->AttachmentType.builder(()->"").serialize(Codec.STRING).copyOnDeath().build());
    private JudgmentTrialStore(){}
    static void register(IEventBus bus){ATTACHMENTS.register(bus);}
    private static boolean serverOwner(ServerPlayer player){
        return player!=null&&player.getServer()!=null&&player.getServer().isSameThread()
                &&player.isAlive()&&!player.isRemoved()&&!player.isSpectator();
    }
    public static Optional<JudgmentTrialProgress> read(ServerPlayer player){
        if(!serverOwner(player))return Optional.empty();
        return player.hasData(STATE)?JudgmentTrialProgress.decode(player.getUUID(),player.getData(STATE))
                :Optional.of(JudgmentTrialProgress.initial(player.getUUID()));
    }
    private static boolean jobReady(ServerPlayer player){
        return JudgmentNativeAccess.view(player).filter(v->!v.nativeFinished()
                &&JudgmentTrialRules.mayRequestNativeJob(v.ownsSans(),v.system(),v.vacant(),v.selectionPending(),
                    v.nativePointsMet(),v.level(),v.jobLevel(),true)).isPresent();
    }
    /** Future native encounter owner must additionally acquire an isolated arena before calling this. */
    static Optional<JudgmentTrialRules.Attempt> beginOrResumeJob(ServerPlayer player){
        if(!jobReady(player))return Optional.empty();
        var saved=read(player);
        if(saved.isEmpty()||saved.get().next().orElse(null)!=JudgmentTrialProgress.Trial.JOB_CHANGE)return Optional.empty();
        var state=saved.get();
        if(state.attempt()==null){
            var begun=state.begin(JudgmentTrialProgress.Trial.JOB_CHANGE,UUID.randomUUID());
            if(begun.isEmpty())return Optional.empty();
            state=begun.get();player.setData(STATE,state.encode());
        }
        return state.resume();
    }
    static boolean checkpointJob(ServerPlayer player,JudgmentTrialRules.Attempt proof){
        if(!jobReady(player))return false;
        var saved=read(player);
        if(saved.isEmpty()||saved.get().next().orElse(null)!=JudgmentTrialProgress.Trial.JOB_CHANGE)return false;
        var next=saved.get().advance(proof);
        if(next.isEmpty())return false;
        player.setData(STATE,next.get().encode());return true;
    }
    static boolean abandonJob(ServerPlayer player,UUID attempt){
        var saved=read(player);
        if(saved.isEmpty()||saved.get().next().orElse(null)!=JudgmentTrialProgress.Trial.JOB_CHANGE)return false;
        var next=saved.get().abandon(attempt);
        if(next.isEmpty())return false;
        player.setData(STATE,next.get().encode());return true;
    }
    /** A certificate alone is never an award. Revalidate native eligibility at selection/claim. */
    public static boolean canRequestNativeJob(ServerPlayer player){
        return jobReady(player)&&read(player).filter(s->s.certified(JudgmentTrialProgress.Trial.JOB_CHANGE)).isPresent();
    }
}
