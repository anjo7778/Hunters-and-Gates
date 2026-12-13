package com.huntersandgates.test;

import com.huntersandgates.mixin.RangedPlayerSaveAccess;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.IOUtilities;

/** Invoke the real PlayerList save in the dedicated GameTest server.
 * The caller must read and compare the resulting file after this returns. */
final class NativeStageBankWitness {
    private NativeStageBankWitness() {}
    static boolean save(ServerPlayer player) {
        var server=player.server;
        if(server.isSingleplayer() || !server.isSameThread()
                || server.getPlayerList().getPlayer(player.getUUID())!=player)return false;
        ((RangedPlayerSaveAccess)server.getPlayerList()).huntersgates$saveRangedActor(player);
        IOUtilities.waitUntilIOWorkerComplete();
        return true;
    }
}
