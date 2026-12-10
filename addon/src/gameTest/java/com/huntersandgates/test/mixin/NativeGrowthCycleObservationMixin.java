package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeGrowthCycleObservation;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe only the deepest original cycle overload; neither argument,
 * invocation count, native clock nor returned result is changed. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.simulation.HunterSocietySimulation", remap = false)
public abstract class NativeGrowthCycleObservationMixin {
    @Inject(method = "runCycle(Lnet/minecraft/server/MinecraftServer;ZZLcom/nexshey/huntersociety/simulation/HunterSocietySimulation$SimulationMetrics;)I",
            at = @At("HEAD"), remap = false, require = 1)
    private static void huntersgates$beforeOriginalCycle(MinecraftServer server, boolean first, boolean second,
            @Coerce Object metrics, CallbackInfoReturnable<Integer> callback) {
        NativeGrowthCycleObservation.before(server, first, second, metrics == null);
    }
    @Inject(method = "runCycle(Lnet/minecraft/server/MinecraftServer;ZZLcom/nexshey/huntersociety/simulation/HunterSocietySimulation$SimulationMetrics;)I",
            at = @At("RETURN"), remap = false, require = 1)
    private static void huntersgates$afterOriginalCycle(MinecraftServer server, boolean first, boolean second,
            @Coerce Object metrics, CallbackInfoReturnable<Integer> callback) {
        NativeGrowthCycleObservation.after(server, first, second, metrics == null, callback.getReturnValueI());
    }
}
