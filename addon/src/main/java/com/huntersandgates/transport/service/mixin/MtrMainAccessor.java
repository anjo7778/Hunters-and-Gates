package com.huntersandgates.transport.service.mixin;

import org.mtr.MTR;
import org.mtr.core.Main;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectAVLTreeMap;

@Mixin(value = MTR.class, remap = false)
public interface MtrMainAccessor {
    @Accessor("main") static Main huntersgates$main() { throw new AssertionError("Native MTR accessor was not applied"); }
    /** Read membership only; MTR remains the sole owner of this registry. */
    @Accessor("RIDING_PLAYERS") static Object2ObjectAVLTreeMap<UUID,Runnable> huntersgates$ridingPlayers() {
        throw new AssertionError("Native MTR rider accessor was not applied");
    }
    /** The original native passenger-mode operation, including its teleportation state. */
    @Invoker("updatePlayer") static void huntersgates$updatePlayer(ServerPlayer player,boolean riding) {
        throw new AssertionError("Native MTR passenger operation was not applied");
    }

}
