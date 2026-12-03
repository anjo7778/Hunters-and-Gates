package com.huntersandgates.families.sans.gametest;

import net.minecraft.server.level.ServerPlayer;
import com.huntersandgates.families.sans.JudgmentTrialProgress;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentStoreTestAccess;

/** Synthetic saved certificate fixture, loaded only by the separate GameTest mod.
 * This exercises native selection, not trial gameplay; production exposes no grant entry point. */
public final class JudgmentSelectionFixture {
    private JudgmentSelectionFixture() {}
    public static void certify(ServerPlayer player) {
        player.setData(JudgmentStoreTestAccess.state().get(),
                new JudgmentTrialProgress(player.getUUID(), 1, null, 0).encode());
    }
}
