package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.CityGenerationShutdown;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Defers the complete pinned native listener, preserving cleanup/reset order. */
@Pseudo
@Mixin(targets = "mcjty.lostcities.setup.ForgeEventHandlers", remap = false)
public abstract class LostCitiesServerStoppingMixin {
    @WrapMethod(method = "onServerStopping(Lnet/neoforged/neoforge/event/server/ServerStoppingEvent;)V")
    private void huntersgates$deferNativeCleanup(ServerStoppingEvent event, Operation<Void> original) {
        if (!CityGenerationShutdown.deferNativeCleanup(event.getServer(), () -> original.call(event)))
            original.call(event);
    }
}
