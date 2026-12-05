package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.Event;
import net.solocraft.procedures.XPGainTShadowProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = XPGainTShadowProcedure.class, remap = false)
public abstract class AdaptiveTrialLegacyShadowXpMixin {
    @Inject(method = "execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$excludeOnlyPracticeVictimFromLegacyXp(Event event, LevelAccessor level, Entity victim,
                                                                Entity source, CallbackInfo callback) {
        if (AdaptiveTrialRewards.practiceTarget(victim)) callback.cancel();
    }
}
