package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeCountryWorkObservation;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lazy first-party target; shadow fields are read only, outside the native processing loop. */
@Mixin(targets = "com.huntersandgates.society.NativeSocietyCountryBridge", remap = false)
public abstract class NativeCountryWorkObservationMixin {
    @Shadow private static List<UUID> pending;
    @Shadow private static int cursor;
    @Shadow private static long nextSweep;

    @Inject(method = "tick(Lnet/minecraft/server/MinecraftServer;)V", at = @At("HEAD"), remap = false, require = 1)
    private static void huntersgates$observeCountryBegin(MinecraftServer server, CallbackInfo callback) {
        NativeCountryWorkObservation.before(server, pending, cursor, nextSweep);
    }

    @Inject(method = "tick(Lnet/minecraft/server/MinecraftServer;)V", at = @At("RETURN"), remap = false, require = 1)
    private static void huntersgates$observeCountryEnd(MinecraftServer server, CallbackInfo callback) {
        NativeCountryWorkObservation.after(server, pending, cursor, nextSweep);
    }
}
