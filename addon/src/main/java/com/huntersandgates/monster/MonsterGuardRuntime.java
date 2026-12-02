package com.huntersandgates.monster;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Explicit world-owner sandbox. No chunk tickets, natural spawns, loot or automatic crisis dispatch. */
public final class MonsterGuardRuntime {
    private static final int DURATION_TICKS = 6000;
    private record Active(MonsterGuardEntity entity, UUID observer, long started) {}
    private static final Map<MinecraftServer, Map<UUID, Active>> ACTIVE = new WeakHashMap<>();
    private MonsterGuardRuntime() {}
    public static String project(ServerPlayer player, MonsterSocietySavedData saved) {
        MinecraftServer server = player.getServer();
        if (server == null || !server.isSameThread() || !com.huntersandgates.country.CountryServer.canEdit(player)
                || !player.level().dimension().equals(Level.OVERWORLD) || saved == null || !saved.healthy(server.overworld().getSeed()))
            return "Projection requires the integrated world owner and healthy ecology in the overworld.";
        ServerLevel level = player.serverLevel();
        if (level.getDifficulty() == Difficulty.PEACEFUL) return "Physical guard testing is disabled on Peaceful.";
        var state = saved.state(); var origin = player.blockPosition();
        var home = MonsterSocietyState.Region.atBlock(origin.getX(), origin.getZ());
        var lease = state.reservePresence(home).orElse(null);
        if (lease == null) return "No ordinary local guard available, or the projection limit is reached.";
        saved.setDirty();
        MonsterGuardEntity guard = null;
        boolean committed = false;
        try {
            guard = MonsterGuardEntity.create(level, lease);
            for (int[] offset : new int[][] {{6,0},{-6,0},{0,6},{0,-6},{8,0},{0,8},{-8,0},{0,-8}}) {
                for (int dy : new int[] {0,1,-1}) {
                    BlockPos pos = origin.offset(offset[0],dy,offset[1]);
                    if (!MonsterSocietyState.Region.atBlock(pos.getX(),pos.getZ()).equals(home)
                            || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                            || !level.hasChunkAt(pos.offset(-2,0,-2)) || !level.hasChunkAt(pos.offset(2,0,2))
                            || !level.hasChunkAt(pos.offset(-2,0,2)) || !level.hasChunkAt(pos.offset(2,0,-2))
                            || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)
                            || !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty()) continue;
                    guard.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
                    if (!com.huntersandgates.power.PowerCombat.isLoadedAndUnobstructed(level,guard,guard.getBoundingBox())) continue;
                    if (!level.addFreshEntity(guard)) return "Native entity admission failed; the reserved guard was returned.";
                    ACTIVE.computeIfAbsent(server, ignored -> new HashMap<>()).put(lease.id(),new Active(guard,player.getUUID(),level.getGameTime()));
                    committed = true;
                    return "Projected an existing " + lease.species() + " " + lease.role() + " guard for local testing. It is hostile and gives no native prototype loot.";
                }
            }
            return "No safe loaded spawn location in this colony region; the reserved guard was returned.";
        } finally {
            if (!committed) {
                if (guard != null) guard.discard();
                state.settlePresence(home,lease.id(),true); saved.setDirty();
            }
        }
    }
    /** Called with the actual entity; ordinary non-death removal returns its surviving roster slot. */
    public static boolean finish(MonsterSocietyState state, MonsterGuardEntity guard) {
        var lease = guard.lease();
        if (lease == null) return false;
        boolean dead = guard.isDeadOrDying() || guard.getRemovalReason() == Entity.RemovalReason.KILLED;
        return state.settlePresence(lease.home(),lease.id(),!dead);
    }
    static void tick(MinecraftServer server, MonsterSocietySavedData saved) {
        var active = ACTIVE.get(server); if (active == null) return;
        for (var it = active.entrySet().iterator(); it.hasNext();) {
            var record = it.next().getValue(); var guard = record.entity();
            var observer = server.getPlayerList().getPlayer(record.observer()); var lease = guard.lease();
            boolean healthy = saved != null && saved.healthy(server.overworld().getSeed());
            boolean admitted = healthy && saved.state().presence(lease.home()).filter(lease::equals).isPresent();
            boolean outside = guard.level() != server.overworld() || !MonsterSocietyState.Region.atBlock(guard.blockPosition().getX(),guard.blockPosition().getZ()).equals(lease.home());
            if (admitted && !guard.isRemoved() && !guard.isDeadOrDying() && !outside && observer != null
                    && observer.level() == guard.level() && observer.distanceToSqr(guard) <= 32*32
                    && com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(observer,guard)
                    && saved.state().observePresence(lease.home(),lease.id(),guard.blockPosition().getX(),guard.blockPosition().getZ())) saved.setDirty();
            if (!admitted || guard.isRemoved() || guard.isDeadOrDying() || outside
                    || observer == null || observer.level() != guard.level() || observer.distanceToSqr(guard) > 48*48
                    || server.overworld().getGameTime()-record.started() >= DURATION_TICKS) {
                if (admitted && finish(saved.state(),guard)) saved.setDirty();
                guard.discard(); it.remove();
            }
        }
        if (active.isEmpty()) ACTIVE.remove(server);
    }
    static void stopped(MinecraftServer server) { ACTIVE.remove(server); }
}
