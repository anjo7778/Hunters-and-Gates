package com.huntersandgates.mixin;

import com.huntersandgates.evolution.time.ManualWaitServer;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Original connection ticks execute Player.tick after level ticks and before MinecraftServer's autosave. */
@Mixin(MinecraftServer.class)
public abstract class NativeWaitCheckpointMixin {
    @Inject(method = "tickChildren", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerConnectionListener;tick()V", shift = At.Shift.AFTER), require = 1)
    private void huntersgates$completedPlayerSimulation(BooleanSupplier hasTimeLeft, CallbackInfo callback) {
        var server = (MinecraftServer) (Object) this;
        if (server.overworld() != null) ManualWaitServer.afterTick(server);
    }
}
