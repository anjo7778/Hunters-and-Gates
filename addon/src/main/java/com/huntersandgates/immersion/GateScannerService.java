package com.huntersandgates.immersion;

import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import com.huntersandgates.country.CountryState;
import java.util.Comparator;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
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

    /** A physically present worker can measure only a visible local deployable Gate. */
    public record Measurement(Entity gate, int threat) {
        public String reading() { return GateScannerReading.format(threat); }
    }

    static Measurement forInspector(LivingEntity inspector, CountryState countries, int country) {
        return forInspector(inspector,countries,country,measurement -> true);
    }

    /** Apply the caller's existing authority and stock checks before choosing a visible Gate. */
    static Measurement forInspector(LivingEntity inspector, CountryState countries, int country,
                                    Predicate<Measurement> eligible) {
        if (inspector == null || eligible == null || !(inspector.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !level.dimension().equals(Level.OVERWORLD) || !inspector.isAlive() || inspector.isRemoved()
                || countries == null || country < 0
                || countries.countryAt(inspector.getX(), inspector.getZ()) != country) return null;
        return level.getEntitiesOfClass(Entity.class, inspector.getBoundingBox().inflate(RANGE),
                candidate -> candidate != inspector && !candidate.isRemoved()
                        && inspector.distanceToSqr(candidate) <= RANGE * RANGE
                        && GuildGateHelper.isDeployableGate(candidate)
                        && level.getEntity(candidate.getUUID()) == candidate
                        && countries.countryAt(candidate.getX(), candidate.getZ()) == country
                        && inspector.hasLineOfSight(candidate))
                .stream().map(gate -> new Measurement(gate,DungeonExpansionCompatibility.gateRank(gate)))
                .filter(measurement -> measurement.threat() >= 1 && measurement.threat() <= 9)
                .filter(eligible)
                .min(Comparator.comparingDouble((Measurement m) -> inspector.distanceToSqr(m.gate()))
                        .thenComparing(m -> m.gate().getUUID())).orElse(null);
    }

    private static boolean canScan(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread()
                && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && player.level().dimension().equals(Level.OVERWORLD);
    }

    public static String read(ServerPlayer player) {
        return read(player,false);
    }

    public static String read(ServerPlayer player, boolean advanced) {
        if (!canScan(player)) return NO_GATE;
        Entity nearest = GateAccessService.nearestGate(player, gate -> visible(player, gate));
        return readTarget(player, nearest, advanced);
    }

    // Clip against loaded terrain only. Reading the instrument must not
    // generate or load intervening chunks, even on a diagonal at a border.
    private static boolean visible(ServerPlayer player, Entity gate) {
        return !gate.isInvisibleTo(player)
                && PowerCombat.loadedTerrainView(player.serverLevel()).clip(new ClipContext(
                        player.getEyePosition(), gate.getEyePosition(), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    public static String readTarget(ServerPlayer player, Entity gate) {
        return readTarget(player,gate,false);
    }

    public static String readTarget(ServerPlayer player, Entity gate, boolean advanced) {
        if (!canScan(player) || gate == null || gate.isRemoved() || gate.level() != player.level()
                || player.distanceToSqr(gate) > RANGE * RANGE
                || player.serverLevel().getEntity(gate.getUUID()) != gate
                || !GuildGateHelper.isDeployableGate(gate) || !visible(player, gate)) return NO_GATE;
        // This is the same native threat estimate used by the existing raid code.
        // Unknown/overrange values are not converted into a stronger hidden rating.
        return GateScannerReading.format(DungeonExpansionCompatibility.gateRank(gate), advanced);
    }
}
