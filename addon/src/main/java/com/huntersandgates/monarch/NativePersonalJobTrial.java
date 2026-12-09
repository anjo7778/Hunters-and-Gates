package com.huntersandgates.monarch;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerRuntime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.ShadowMonarchManager;

/** Preserve native job-change progression while excluding damage supplied by another living participant. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class NativePersonalJobTrial {
    private NativePersonalJobTrial(){}
    private static boolean owned(ServerPlayer owner,Entity participant){
        return participant==owner||PowerRuntime.liveOwnedSummons(owner).contains(participant)
                ||ShadowMonarchManager.isOwnedShadow(participant,owner)
                    &&ShadowMonarchManager.summonedShadowTypes(owner).containsKey(participant.getUUID());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void target(LivingChangeTargetEvent event){
        var defender=event.getEntity();var next=event.getNewAboutToBeSetTarget();
        if(next==null||!(defender.level() instanceof ServerLevel level)||!JobChangeQuestManager.isAttemptEntity(defender))return;
        var id=JobChangeQuestManager.attemptOwner(defender);
        var owner=id!=null&&level.getEntity(id) instanceof ServerPlayer p
                &&JobChangeQuestManager.matchesActiveAttempt(p,defender)?p:null;
        if(owner==null||!owned(owner,next))event.setNewAboutToBeSetTarget(owner);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void incoming(LivingIncomingDamageEvent event){
        var defender=event.getEntity();
        if(!(defender.level() instanceof ServerLevel level)||!JobChangeQuestManager.isAttemptEntity(defender))return;
        var id=JobChangeQuestManager.attemptOwner(defender);
        if(id==null||!(level.getEntity(id) instanceof ServerPlayer owner)
                ||!JobChangeQuestManager.matchesActiveAttempt(owner,defender)){event.setCanceled(true);return;}
        Entity attacker=event.getSource().getEntity();
        if(attacker==null)return; // Native environmental damage keeps its original rules.
        if(!owned(owner,attacker))event.setCanceled(true);
    }
}
