package com.huntersandgates.test.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test JAR only; observe original native HEAD/RETURN, never call/cancel/
 * redirect/modify the serializer, capability, arguments, return or schedule. */
@Mixin(value=net.solocraft.util.JobSkillManager.class,remap=false)
public abstract class NativeSansSkillSerializationObservationMixin {
    @Inject(method="syncJobSkills(Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),remap=false,require=1)
    private static void huntersgatesTest$originalBefore(Entity entity,CallbackInfo callback){
        if((Boolean.getBoolean("huntersgates.sansLevitationJourney")||Boolean.getBoolean("huntersgates.sansMeleeJourney")||Boolean.getBoolean("huntersgates.sansAwakenedEyeJourney"))&&entity instanceof ServerPlayer player)
            com.huntersandgates.test.NativeSansRangedJourneyServer.observeOriginalNativeSkillSerializer(player,true);
    }
    @Inject(method="syncJobSkills(Lnet/minecraft/world/entity/Entity;)V",at=@At("RETURN"),remap=false,require=1)
    private static void huntersgatesTest$originalAfter(Entity entity,CallbackInfo callback){
        if((Boolean.getBoolean("huntersgates.sansLevitationJourney")||Boolean.getBoolean("huntersgates.sansMeleeJourney")||Boolean.getBoolean("huntersgates.sansAwakenedEyeJourney"))&&entity instanceof ServerPlayer player)
            com.huntersandgates.test.NativeSansRangedJourneyServer.observeOriginalNativeSkillSerializer(player,false);
    }
}
