package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchAuthorityTrials;
import com.huntersandgates.monarch.MonarchSoloTrials;
import com.huntersandgates.society.NativePowerStorage;
import java.lang.ref.WeakReference;
import java.util.IdentityHashMap;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.solocraft.entity.HunterEntity;

/** Passive diagnostic only: never supplies a resource, intent, outcome or decision. */
public final class CreationFatigueObservation {
    private static final IdentityHashMap<CompoundTag,Watch> WATCHED=new IdentityHashMap<>();
    private static final java.util.Map<UUID,Integer> WRITES=new java.util.HashMap<>();
    private static final java.util.Map<UUID,Integer> GATES=new java.util.HashMap<>();
    private static final class Watch {
        final UUID body;final WeakReference<HunterEntity> actor;
        Watch(HunterEntity actor){body=actor.getUUID();this.actor=new WeakReference<>(actor);}
    }
    private CreationFatigueObservation(){}
    public static void watch(HunterEntity actor){WATCHED.computeIfAbsent(actor.getPersistentData(),tag->new Watch(actor));}
    public static void close(UUID body){WATCHED.values().removeIf(w->w.body.equals(body));WRITES.remove(body);GATES.remove(body);}
    public static void artifactGate(HunterEntity actor,com.nexshey.huntersociety.data.SocietyHunterProfile profile,int result){
        var watch=WATCHED.get(actor.getPersistentData());
        if(watch==null||!MonarchSoloTrials.active(actor)||GATES.getOrDefault(watch.body,0)>=200)return;
        int physical=actor.getPersistentData().getInt("hs_ai_fatigue");if(physical<60)return;
        int gates=GATES.merge(watch.body,1,Integer::sum);
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_CREATION_ARTIFACT_RESOURCE_GATE body={} sample={} tick={} returned={} physical={} profile={} presenceMatches={} status={} noAi={} target={}",
                watch.body,gates,actor.level().getGameTime(),result,physical,profile.combatFatigue,
                actor.getUUID().equals(profile.presenceEntityId),profile.status,actor.isNoAi(),actor.getTarget());
    }
    public static void completed(CompoundTag tag,int before,int after){
        var watch=WATCHED.get(tag);if(watch==null||before==after)return;
        var actor=watch.actor.get();
        if(actor==null||actor.getServer()==null||!actor.getServer().isSameThread()
                ||actor.getPersistentData()!=tag||!MonarchSoloTrials.active(actor)||WRITES.getOrDefault(watch.body,0)>=4000)return;
        int writes=WRITES.merge(watch.body,1,Integer::sum);
        var frames=StackWalker.getInstance().walk(stream->stream
                .filter(f->!f.getClassName().startsWith("com.huntersandgates.test.CreationFatigueObservation"))
                .skip(1).limit(8).map(StackWalker.StackFrame::toString).toList());
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_CREATION_FATIGUE_WRITE body={} write={} tick={} before={} after={} health={} intent={} last_skill={} plan={} power={} stack={}",
                watch.body,writes,actor.level().getGameTime(),before,after,actor.getHealth()/actor.getMaxHealth(),
                tag.getString("hs_move_intent"),tag.getString("hs_ai_last_skill"),
                MonarchAuthorityTrials.npcCastPlan(actor),NativePowerStorage.state(actor).map(p->p.globalReadyAt()+":"+p.readyAt()),frames);
    }
}
