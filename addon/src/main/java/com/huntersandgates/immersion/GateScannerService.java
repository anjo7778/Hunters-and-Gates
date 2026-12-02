package com.huntersandgates.immersion;

import com.huntersandgates.society.gate.GateAccessService;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.solocraft.guild.GuildGateHelper;

/** Only called with the optional native Society present. No writes, grants, mining or raid actions. */
public final class GateScannerService {
    public static final double RANGE = 16;
    private static final String NO_GATE = "Gate scanner: no available Gate within 16 blocks.";
    private GateScannerService() {}

    private static boolean canScan(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread()
                && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && player.level().dimension().equals(Level.OVERWORLD);
    }

    public static String read(ServerPlayer player) {
        if (!canScan(player)) return NO_GATE;
        return readTarget(player, GateAccessService.nearestGate(player));
    }

    public static String readTarget(ServerPlayer player, Entity gate) {
        if (!canScan(player) || gate == null || gate.isRemoved() || gate.level() != player.level()
                || player.distanceToSqr(gate) > RANGE * RANGE
                || player.serverLevel().getEntity(gate.getUUID()) != gate
                || !GuildGateHelper.isDeployableGate(gate)) return NO_GATE;
        // This is the same native threat estimate used by the existing raid code.
        // Unknown/overrange values are not converted into a stronger hidden rating.
        return GateScannerReading.format(DungeonExpansionCompatibility.gateRank(gate));
    }
}
