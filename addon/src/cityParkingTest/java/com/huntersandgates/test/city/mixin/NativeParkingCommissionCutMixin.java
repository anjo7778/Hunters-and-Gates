package com.huntersandgates.test.city.mixin;

import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.test.city.NativeParkingCommissionCutProbe;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test-runtime observers only. Original owner methods always execute. */
@Mixin(targets = "com.huntersandgates.city.infrastructure.NativeParkingCommissioning", remap = false)
public abstract class NativeParkingCommissionCutMixin {
    @Inject(method = "resume", at = @At("HEAD"))
    private static void hg$beforeResume(ServerLevel level, InfrastructureSavedData saved, CallbackInfo callback) {
        NativeParkingCommissionCutProbe.beforeResume(level, saved);
    }

    @Inject(method = "durableInfrastructure", at = @At("RETURN"))
    private static void hg$infrastructureDurable(ServerLevel level, InfrastructureSavedData saved, CallbackInfo callback) {
        NativeParkingCommissionCutProbe.infrastructureDurable(level, saved);
    }

    @Inject(method = "durableSociety", at = @At("RETURN"))
    private static void hg$societyDurable(ServerLevel level, CityLifeState state, CallbackInfo callback) {
        NativeParkingCommissionCutProbe.societyDurable(level, state);
    }
}
