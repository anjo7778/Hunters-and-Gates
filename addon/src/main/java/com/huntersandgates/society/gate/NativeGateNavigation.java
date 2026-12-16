package com.huntersandgates.society.gate;

import com.huntersandgates.mixin.NativeEntitySectionsAccessor;
import com.huntersandgates.navigation.GateNavigation;
import com.huntersandgates.navigation.GateNavigation.Status;
import com.huntersandgates.navigation.GateNavigation.Target;
import com.huntersandgates.navigation.GateNavigation.View;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.GateCompletionTokens;

/**
 * Read-only presentation of the native Raid Finder selection and active raid. The weak cache
 * remembers only coordinates, confirmed absence and witnessed completion, never
 * a reservation or permission. All access is on the server thread; no native state is written.
 * Native logout cancels registration, so this cache must not restore it.
 */
public final class NativeGateNavigation {
    private static final String SELECTED = "hs_raid_finder_gate";
    private static final String ACTIVE = "hs_active_gate";
    private static final String ENTERED = "hs_active_gate_entered";
    private static final Map<ServerPlayer, Observation> OBSERVED = new WeakHashMap<>();

    private record Observation(UUID gate, Target target, boolean cleared, boolean confirmedMissing) {}

    private NativeGateNavigation() {}

    /** Called at most once per ordinary navigation update, without native UI polling. */
    public static View snapshot(ServerPlayer player, boolean enabled) {
        if (!available(player)) return View.empty(enabled);
        CompoundTag session = player.getPersistentData();
        UUID active = session.hasUUID(ACTIVE) ? session.getUUID(ACTIVE) : null;
        // Accepted native entry removes the finder selection before establishing
        // the active raid. That active identity owns preparation and entry state.
        UUID tracked = active != null ? active : selected(player);
        Observation previous = OBSERVED.get(player);
        if (tracked == null) {
            // Only a witnessed finish can outlive both native identities, and it
            // remains a result with no guidance, never a restored registration.
            if (previous != null && previous.cleared()) return new View(enabled, Status.CLEARED, previous.target());
            OBSERVED.remove(player);
            return View.empty(enabled);
        }

        if (previous == null || !tracked.equals(previous.gate())) {
            previous = new Observation(tracked, null, false, false);
        }
        if (active == null && previous.cleared()) return new View(enabled, Status.CLEARED, previous.target());

        ServerLevel overworld = player.getServer().getLevel(Level.OVERWORLD);
        Entity gate = overworld == null ? null : GuildGateHelper.findGate(overworld, tracked);
        Target target = gate == null ? previous.target() : target(gate);
        if (target == null) target = activeOrigin(player, tracked);
        // Once absence was witnessed with the entrance entities loaded, an unload
        // cannot make the old coordinates trustworthy again. Seeing the real Gate
        // again is the only way to restore guidance for the same selection.
        boolean confirmedMissing = gate == null && (previous.confirmedMissing()
                || (target != null && overworld != null && missingAtEntrance(overworld, tracked, target)));
        OBSERVED.put(player, new Observation(tracked, target, false, confirmedMissing));

        if (active != null) {
            return new View(enabled, session.getBoolean(ENTERED) ? Status.ENTERED : Status.PREPARING, target);
        }
        if (target == null || overworld == null) return new View(enabled, Status.UNAVAILABLE, target);
        if (gate != null) return new View(enabled, Status.REGISTERED, target);
        return new View(enabled, confirmedMissing ? Status.UNAVAILABLE : Status.LAST_KNOWN, target);
    }

    /** Observe only the UUID actually retained by the original native action. */
    public static void registered(ServerPlayer player) {
        if (available(player)) snapshot(player, true);
    }

    /** Native cancellation owns registration and helper release; this only forgets presentation. */
    public static void cancelled(ServerPlayer player) {
        if (available(player)) OBSERVED.remove(player);
    }

    /**
     * Called at native finishRaid HEAD, while its active identity and the exact
     * native completion token still exist. Returning, dying, unloading or an
     * entry failure without that proof can never publish a successful clear.
     */
    public static void finished(ServerPlayer player) {
        if (!available(player)) return;
        CompoundTag session = player.getPersistentData();
        if (!session.hasUUID(ACTIVE)) return;
        UUID active = session.getUUID(ACTIVE);
        Observation previous = OBSERVED.get(player);
        // A subsequent native attempt supersedes an old result even if it fails
        // before the next periodic snapshot. Repeated cleanup with no active ID
        // leaves the actual completed result intact.
        if (previous != null && previous.cleared()) OBSERVED.remove(player);
        ServerLevel overworld = player.getServer().getLevel(Level.OVERWORLD);
        if (!session.getBoolean(ENTERED) || overworld == null || !GateCompletionTokens.contains(
                SololevelingModVariables.MapVariables.get(overworld).GatesCleared, active.toString())) return;

        Entity gate = GuildGateHelper.findGate(overworld, active);
        Target target = gate == null ? null : target(gate);
        if (target == null && previous != null && active.equals(previous.gate())) target = previous.target();
        if (target == null) target = activeOrigin(player, active);
        OBSERVED.put(player, new Observation(active, target, true, false));
    }

    /** Native onPlayerLoggedOut has already cancelled the session-scoped finder registration. */
    public static void loggedOut(ServerPlayer player) {
        cancelled(player);
    }

    private static UUID selected(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        return data.hasUUID(SELECTED) ? data.getUUID(SELECTED) : null;
    }

    private static Target target(Entity gate) {
        if (gate == null || gate.isRemoved() || !gate.level().dimension().equals(Level.OVERWORLD)) return null;
        BlockPos pos = gate.blockPosition();
        return boundedTarget(gate.getUUID(), pos.getX(), pos.getY(), pos.getZ());
    }

    /** Server-only return anchor. A selected Gate, pending entry or old compass
     * observation never changes where a player respawns. Read before native cleanup.
     */
    public static java.util.Optional<BlockPos> enteredOrigin(ServerPlayer player) {
        if (!available(player) || player.getServer().getPlayerList().getPlayer(player.getUUID()) != player)
            return java.util.Optional.empty();
        var data = player.getPersistentData();
        UUID active = NativeGateCredit.entered(data, data.getInt("hs_active_gate_rank"));
        if (active == null) return java.util.Optional.empty();
        Target origin = activeOrigin(player, active);
        if (origin == null) return java.util.Optional.empty();
        return java.util.Optional.of(new BlockPos(origin.x(),origin.y(),origin.z()));
    }

    /** The native begin-entry owner records the actual Gate position, not player coordinates. */
    private static Target activeOrigin(ServerPlayer player, UUID selected) {
        CompoundTag data = player.getPersistentData();
        if (!data.hasUUID(ACTIVE) || !selected.equals(data.getUUID(ACTIVE))
                || !data.contains("hs_active_gate_origin_x", Tag.TAG_ANY_NUMERIC)
                || !data.contains("hs_active_gate_origin_y", Tag.TAG_ANY_NUMERIC)
                || !data.contains("hs_active_gate_origin_z", Tag.TAG_ANY_NUMERIC)) return null;
        double x = data.getDouble("hs_active_gate_origin_x"), y = data.getDouble("hs_active_gate_origin_y"),
                z = data.getDouble("hs_active_gate_origin_z");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || Math.abs(x) > GateNavigation.MAX_COORDINATE || Math.abs(y) > GateNavigation.MAX_COORDINATE
                || Math.abs(z) > GateNavigation.MAX_COORDINATE) return null;
        BlockPos pos = BlockPos.containing(x, y, z);
        return boundedTarget(selected, pos.getX(), pos.getY(), pos.getZ());
    }

    private static Target boundedTarget(UUID gate, int x, int y, int z) {
        try {
            return new Target(gate, Level.OVERWORLD.location().toString(), x, y, z);
        } catch (IllegalArgumentException invalidCoordinates) {
            return null;
        }
    }

    /** FULL terrain alone does not prove that its entities have finished loading. */
    private static boolean missingAtEntrance(ServerLevel level, UUID selected, Target target) {
        if (!(level instanceof NativeEntitySectionsAccessor access)) return false;
        var entities = access.huntersgates$nativeEntitySections();
        BlockPos pos = new BlockPos(target.x(), target.y(), target.z());
        return !entities.isLoaded(selected) && entities.areEntitiesLoaded(new ChunkPos(pos).toLong())
                && level.isPositionEntityTicking(pos);
    }

    private static boolean available(ServerPlayer player) {
        if (player == null || player.getServer() == null) return false;
        if (!player.getServer().isSameThread()) throw new IllegalStateException("Gate navigation requires the server thread");
        return true;
    }
}
