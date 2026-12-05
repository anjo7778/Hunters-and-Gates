package com.huntersandgates.test.client.mixin;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.test.client.NativeClashFeedbackProbe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Read-only dynamic scope distinguishes the actual paid residual from unrelated NPC attacks. */
@Mixin(value = PowerConstructEntity.class, remap = false)
public abstract class ProjectileFlightObservationMixin {
    @Inject(method = "tickProjectile", at = @At("HEAD"))
    private void beforeFlight(ServerLevel level, LivingEntity actor, CallbackInfo ci) {
        NativeClashFeedbackProbe.flightBefore((PowerConstructEntity) (Object) this, level, actor);
    }
    @Inject(method = "tickProjectile", at = @At("RETURN"))
    private void afterFlight(ServerLevel level, LivingEntity actor, CallbackInfo ci) {
        NativeClashFeedbackProbe.flightAfter((PowerConstructEntity) (Object) this);
    }
}
