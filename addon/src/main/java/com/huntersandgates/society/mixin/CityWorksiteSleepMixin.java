package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.CityWorksiteSleep;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.SleepInBed;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve native sleep admission except for the original worker's own
 * uncommissioned Citylife construction bed. */
@Mixin(SleepInBed.class)
public abstract class CityWorksiteSleepMixin {
    @Inject(method = "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("RETURN"), cancellable = true)
    private void hg$unfinishedWorksiteSleep(ServerLevel level, LivingEntity entity, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && !CityWorksiteSleep.mayStart(level, entity)) callback.setReturnValue(false);
    }
}
