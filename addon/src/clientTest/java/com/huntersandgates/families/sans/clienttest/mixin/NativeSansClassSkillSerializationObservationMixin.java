package com.huntersandgates.families.sans.clienttest.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test JAR only. Observe the pinned original class reconciliation calls;
 * never invoke, cancel, redirect, reschedule or change native data. */
@Mixin(value=net.solocraft.procedures.ClassProgressionHelper.class,remap=false)
public abstract class NativeSansClassSkillSerializationObservationMixin {
    private static void observe(Entity e,boolean before,String method){
        if(Boolean.getBoolean("huntersgates.sansRangedClient")&&e instanceof ServerPlayer p){
            com.huntersandgates.test.client.SansRangedClientProof.observeOriginalClassSerializer(p,before,method);
            com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalClassSerializer(p,before,method);
        }
    }
    @Inject(method="reconcileAliases(Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),remap=false,require=1)
    private static void huntersgatesTest$aliasesBefore(Entity e,CallbackInfo ci){observe(e,true,"reconcileAliases");}
    @Inject(method="reconcileAliases(Lnet/minecraft/world/entity/Entity;)V",at=@At("RETURN"),remap=false,require=1)
    private static void huntersgatesTest$aliasesAfter(Entity e,CallbackInfo ci){observe(e,false,"reconcileAliases");}
    @Inject(method="reconcileRankEntitlements(Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),remap=false,require=1)
    private static void huntersgatesTest$rankBefore(Entity e,CallbackInfo ci){observe(e,true,"reconcileRankEntitlements");}
    @Inject(method="reconcileRankEntitlements(Lnet/minecraft/world/entity/Entity;)V",at=@At("RETURN"),remap=false,require=1)
    private static void huntersgatesTest$rankAfter(Entity e,CallbackInfo ci){observe(e,false,"reconcileRankEntitlements");}
}
