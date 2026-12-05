package com.huntersandgates.test.mixin;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.society.NativeDivineEvolutionRuntime;
import com.huntersandgates.test.NativeDivineEntryObservation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Test-only observation at actual production boundaries; all original calls/results are untouched. */
@Mixin(value = NativeDivineEvolutionRuntime.class, remap = false)
public abstract class NativeDivineEntryRuntimeObservationMixin {
    @Inject(method = "nativeHelpersSpawned", at = @At("HEAD"))
    private static void hg$entryHead(ServerPlayer player, CallbackInfo callback) {
        NativeDivineEntryObservation.entry(player, "entry_head");
    }
    @Inject(method = "nativeHelpersSpawned", at = @At("RETURN"))
    private static void hg$entryReturn(ServerPlayer player, CallbackInfo callback) {
        NativeDivineEntryObservation.entry(player, "entry_return");
    }
    @Inject(method = "retire", at = @At("HEAD"))
    private static void hg$retireHead(@Coerce Object attempt, CallbackInfo callback) {
        NativeDivineEntryObservation.retiring(attempt);
    }
    @Inject(method = "beforeHit", at = @At("HEAD"))
    private static void hg$hitHead(LivingEntity actor, LivingEntity target, PowerCatalog.Step step,
                                   PowerEngine.StepLease lease, CallbackInfoReturnable<NativeDivineEvolutionRuntime.Hit> callback) {
        NativeDivineEntryObservation.hit(actor, target, lease, "hit_head");
    }
    @Inject(method = "beforeHit", at = @At("RETURN"))
    private static void hg$hitReturn(LivingEntity actor, LivingEntity target, PowerCatalog.Step step,
                                     PowerEngine.StepLease lease, CallbackInfoReturnable<NativeDivineEvolutionRuntime.Hit> callback) {
        NativeDivineEntryObservation.hit(actor, target, lease, "hit_return");
    }
}
