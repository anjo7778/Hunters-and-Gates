package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.CityGenerationCoordinator;
import com.huntersandgates.worldgen.CityGenerationShutdown;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes bounded drain progress before waiting, and destroys caches only after native drain completion. */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerCityCleanupMixin {
    @Inject(method = "waitUntilNextTick", at = @At("HEAD"), require = 1, allow = 1)
    private void huntersgates$pollDrainingTasks(CallbackInfo callback) {
        // The native shutdown iteration gives all levels only one millisecond.
        // An expired deadline must not suppress queued generation-claim releases.
        CityGenerationCoordinator.pollDrainingTasks((MinecraftServer) (Object) this);
    }

    @Inject(method = "stopServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;waitUntilNextTick()V"), require = 1, allow = 1)
    private void huntersgates$pollObservedNativeShutdownTasks(CallbackInfo callback) {
        // This call site also covers native overrides of waitUntilNextTick.
        CityGenerationCoordinator.pollObservedNativeShutdownTasks((MinecraftServer) (Object) this);
    }

    @Inject(method = "stopServer", at = @At("RETURN"), require = 1, allow = 1)
    private void huntersgates$afterSuccessfulDrain(CallbackInfo callback) {
        CityGenerationShutdown.afterSuccessfulStop((MinecraftServer) (Object) this);
    }
}
