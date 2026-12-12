package com.huntersandgates.families.sans.clienttest.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test JAR only. Observe the original serializer; never call, cancel, redirect
 * or modify it, its arguments, capability, return or native scheduling. */
@Mixin(value=net.solocraft.util.JobSkillManager.class,remap=false)
public abstract class NativeSansSkillSerializationObservationMixin {
    @Inject(method="syncJobSkills(Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),remap=false,require=1)
    private static void huntersgatesTest$before(Entity entity,CallbackInfo callback){
        if(Boolean.getBoolean("huntersgates.sansRangedClient")&&entity instanceof ServerPlayer player){
            com.huntersandgates.test.client.SansRangedClientProof.observeOriginalSkillSerializer(player,true);
            com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalSkillSerializer(player,true);
        }
    }
    @Inject(method="syncJobSkills(Lnet/minecraft/world/entity/Entity;)V",at=@At("RETURN"),remap=false,require=1)
    private static void huntersgatesTest$after(Entity entity,CallbackInfo callback){
        if(Boolean.getBoolean("huntersgates.sansRangedClient")&&entity instanceof ServerPlayer player){
            com.huntersandgates.test.client.SansRangedClientProof.observeOriginalSkillSerializer(player,false);
            com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalSkillSerializer(player,false);
        }
    }
}
