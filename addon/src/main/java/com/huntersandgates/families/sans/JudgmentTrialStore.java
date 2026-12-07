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

/** Private server trial checkpoint owner. Admission revalidates actual native requirements; no native job grant. */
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
    static boolean jobReady(ServerPlayer player){
        return JudgmentNativeAccess.view(player).filter(v->!v.nativeFinished()
                &&JudgmentTrialRules.mayRequestNativeJob(v.ownsSans(),v.system(),v.vacant(),v.selectionPending(),
                    v.nativePointsMet(),v.level(),v.jobLevel(),true)).isPresent();
    }
    static boolean ready(ServerPlayer player,JudgmentTrialProgress.Trial trial){
        return serverOwner(player)&&trial!=null&&SansQualification.lockReason(player,trial).isEmpty();
    }
    /** The encounter owner must reserve its isolated arena before mutating this durable checkpoint. */
    static Optional<JudgmentTrialRules.Attempt> beginOrResume(ServerPlayer player,JudgmentTrialProgress.Trial trial){
        if(!ready(player,trial))return Optional.empty();
        var saved=read(player);
        if(saved.isEmpty()||saved.get().certified(trial))return Optional.empty();
        var state=saved.get();
        if(state.activeTrial()!=null&&state.activeTrial()!=trial)return Optional.empty();
        if(state.attempt()==null){
            var begun=state.begin(trial,UUID.randomUUID());if(begun.isEmpty())return Optional.empty();
            state=begun.get();player.setData(STATE,state.encode());
        }
        return state.resume();
    }
    static Optional<JudgmentTrialRules.Attempt> beginOrResumeJob(ServerPlayer player){
        return beginOrResume(player,JudgmentTrialProgress.Trial.JOB_CHANGE);
    }
    static boolean checkpoint(ServerPlayer player,JudgmentTrialRules.Attempt proof){
        if(proof==null||!ready(player,proof.trial()))return false;
        var saved=read(player);if(saved.isEmpty()||saved.get().activeTrial()!=proof.trial())return false;
        var next=saved.get().advance(proof);if(next.isEmpty())return false;
        player.setData(STATE,next.get().encode());return true;
    }
    static boolean checkpointJob(ServerPlayer player,JudgmentTrialRules.Attempt proof){
        return proof!=null&&proof.trial()==JudgmentTrialProgress.Trial.JOB_CHANGE&&checkpoint(player,proof);
    }
    /** A recoverable projection of the exact durable full Hall attempt, never a standalone certificate grant. */
    static boolean projectCompletedAuthority(ServerPlayer player){
        if(!serverOwner(player)||!JudgmentAuthorityProgress.completeQualified(player))return false;
        var saved=read(player);if(saved.isEmpty())return false;
        var state=saved.get();
        if(state.activeTrial()!=null&&state.activeTrial()!=JudgmentTrialProgress.Trial.AUTHORITY)return false;
        if(state.certified(JudgmentTrialProgress.Trial.AUTHORITY)&&state.activeTrial()==null)return true;
        var next=new JudgmentTrialProgress(player.getUUID(),state.certificateMask()|JudgmentTrialProgress.Trial.AUTHORITY.bit(),null,null,0);
        player.setData(STATE,next.encode());
        return read(player).filter(next::equals).isPresent();
    }
    static boolean abandon(ServerPlayer player,UUID attempt){
        var saved=read(player);if(saved.isEmpty())return false;
        var next=saved.get().abandon(attempt);if(next.isEmpty())return false;
        player.setData(STATE,next.get().encode());return true;
    }
    static boolean abandonJob(ServerPlayer player,UUID attempt){return abandon(player,attempt);}
    static void interrupted(ServerPlayer player){
        // Dead owners still retain the copied attachment; interruption never grants or rewrites native state.
        if(player==null||player.getServer()==null||!player.getServer().isSameThread()||!player.hasData(STATE))return;
        JudgmentTrialProgress.decode(player.getUUID(),player.getData(STATE)).ifPresent(saved->{
            var interrupted=saved.afterInterruption();if(!saved.equals(interrupted))player.setData(STATE,interrupted.encode());
        });
    }
    /** A certificate alone is never an award. Revalidate native eligibility at selection/claim. */
    public static boolean canRequestNativeJob(ServerPlayer player){
        return jobReady(player)&&read(player).filter(s->s.certified(JudgmentTrialProgress.Trial.JOB_CHANGE)).isPresent();
    }
}
