package com.huntersandgates.citylife;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;

/** Destination selection for an installed Archipelago only. The caller owns the native death event. */
public final class ArchipelagoRecovery {
    private ArchipelagoRecovery() {}
    public enum Kind { HOSPITAL, HOME, PUBLIC }
    public record Site(String id, Kind kind, BlockPos feet) {
        public Site {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("Missing arrival identity");
            Objects.requireNonNull(kind);
            feet = feet.immutable();
        }
    }

    /**
     * Provide the installed site's current, server-bound identity and live safety checks.
     * Include operating/repair state, current home rights or public protection respectively.
     * Never infer access from a prior visit or a bed. No payment or item mutation.
     */
    @FunctionalInterface
    public interface Access {
        boolean available(ServerPlayer original, ServerLevel world, Site site);
    }

    public static Optional<Site> apply(PlayerRespawnPositionEvent event, List<Site> surveyed,
                                       Optional<BlockPos> enteredGateOrigin, Access access) {
        if (event.isFromEndFight() || !(event.getEntity() instanceof ServerPlayer player)
                || !player.isDeadOrDying() || !player.server.isSameThread()) return Optional.empty();
        var world = player.server.overworld();
        // Only pass the origin of a confirmed entered dungeon. Never compare coordinates
        // in a foreign dimension against Overworld facilities or use an unentered selection.
        var origin = enteredGateOrigin.orElseGet(() -> player.serverLevel() == world ? player.blockPosition() : null);
        var ids = new HashSet<String>();
        var cells = new HashSet<BlockPos>();
        var sites = List.copyOf(surveyed);
        for (var site : sites) {
            if (!ids.add(site.id()) || !cells.add(site.feet())) return Optional.empty();
        }
        var ordered = Comparator.comparing(Site::kind)
                .thenComparingDouble((Site s) -> origin == null ? 0 : origin.distSqr(s.feet()))
                .thenComparing(Site::id);
        for (var site : sites.stream().sorted(ordered).toList()) {
            if (site.kind() == Kind.HOSPITAL && origin == null) continue;
            var pos = site.feet();
            if (!access.available(player, world, site) || !clear(world, pos)) continue;
            var prior = event.getDimensionTransition();
            event.setDimensionTransition(new DimensionTransition(world, Vec3.atBottomCenterOf(pos),
                    Vec3.ZERO, prior.yRot(), prior.xRot(), prior.missingRespawnBlock(), prior.postDimensionTransition()));
            return Optional.of(site);
        }
        // A missing protected fallback is an installation failure. Never force an unsafe landing.
        return Optional.empty();
    }

    private static boolean clear(ServerLevel level, BlockPos feet) {
        if (level.isOutsideBuildHeight(feet.below()) || level.isOutsideBuildHeight(feet.above())
                || level.getChunkSource().getChunkNow(feet.getX() >> 4, feet.getZ() >> 4) == null) return false;
        var support = feet.below();
        var block = level.getBlockState(support);
        if (!block.isFaceSturdy(level, support, Direction.UP) || !block.getFluidState().isEmpty()
                || block.is(Blocks.MAGMA_BLOCK) || block.is(Blocks.CAMPFIRE) || block.is(Blocks.SOUL_CAMPFIRE)
                || block.is(Blocks.CACTUS) || block.is(Blocks.POWDER_SNOW)
                || !level.getBlockState(feet).isAir() || !level.getBlockState(feet.above()).isAir()) return false;
        var body = AABB.ofSize(Vec3.atBottomCenterOf(feet).add(0, .9, 0), .6, 1.8, .6);
        return level.getWorldBorder().isWithinBounds(body) && level.noCollision(body)
                && level.getEntities((net.minecraft.world.entity.Entity)null, body, e -> !e.isRemoved()).isEmpty();
    }
}
