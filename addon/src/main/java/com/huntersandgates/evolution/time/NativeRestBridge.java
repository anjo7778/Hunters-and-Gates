package com.huntersandgates.evolution.time;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Narrow integration with original successful bed entry and the solar owner's native level tick. */
public final class NativeRestBridge {
    private NativeRestBridge() {}
    public static boolean ownsSleepProgression(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return false;
        var clock = LivingTimeServer.status(level.getServer());
        return clock.healthy() && clock.enabled() && !clock.paused();
    }
    public static void enteredOriginalBed(ServerPlayer owner) {
        if (!owner.isSleeping() || !ownsSleepProgression(owner.serverLevel())) return;
        var result = ManualWaitServer.sleepInBed(owner);
        owner.sendSystemMessage(Component.literal(result.accepted() ? result.message()
                : "Native sleep continues at the ordinary tick rate. " + result.message()));
    }
}
