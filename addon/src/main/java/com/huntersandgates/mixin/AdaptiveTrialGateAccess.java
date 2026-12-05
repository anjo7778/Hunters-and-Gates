package com.huntersandgates.mixin;

import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reads the actual pinned owner queries; it creates no participant, payment, or generation token. */
@Mixin(value = DatapackDungeonGateHandler.class, remap = false)
public interface AdaptiveTrialGateAccess {
    @Invoker("nearbyPartyMembers") static List<ServerPlayer> hg$nearbyPartyMembers(DatapackGateEntity gate, ServerPlayer player) {
        throw new AssertionError("Native gate invoker is unavailable");
    }
    @Invoker("partyOf") static String hg$partyOf(ServerPlayer player) {
        throw new AssertionError("Native gate invoker is unavailable");
    }
    @Invoker("boundInstance") static Optional<DungeonInstanceSavedData.Instance> hg$boundInstance(DatapackGateEntity gate, ServerLevel level) {
        throw new AssertionError("Native gate invoker is unavailable");
    }
    @Invoker("resetFailedEntrant") static void hg$resetFailedEntrant(ServerPlayer player) {
        throw new AssertionError("Native gate invoker is unavailable");
    }
    @Invoker("failEntrants") static void hg$failEntrants(List<ServerPlayer> players, String reason) {
        throw new AssertionError("Native gate invoker is unavailable");
    }
}
