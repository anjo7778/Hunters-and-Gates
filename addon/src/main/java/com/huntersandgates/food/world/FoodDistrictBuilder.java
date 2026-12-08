package com.huntersandgates.food.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Explicit, bounded placement. Never requests chunks, clears solids, deletes entities or fills stocks. */
public final class FoodDistrictBuilder {
    public static final int MAX_BLOCKS_PER_STEP = 512;
    public record Approval(boolean allowed, String reason, BlockPos obstruction, int totalBlocks) {}
    public record Progress(int nextBlock, int changedBlocks, boolean complete, String pausedReason) {}
    private FoodDistrictBuilder() {}

    /** Read-only whole-footprint check. Call once before authorizing a new saved placement queue. */
    public static Approval preflight(ServerLevel level, FoodDistrictPlan plan) {
        requireThread(level);
        for (var placement : plan.placements()) {
            BlockPos pos = placement.position();
            if (pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight())
                return new Approval(false, "Site is outside the build height", pos, plan.placements().size());
            if (!level.getWorldBorder().isWithinBounds(pos)) return new Approval(false, "Site is outside the world border", pos, plan.placements().size());
            if (!level.hasChunkAt(pos)) return new Approval(false, "Load the complete district area before placing it", pos, plan.placements().size());
            if (!clear(level, pos)) return new Approval(false, "Site overlaps an existing block or fluid", pos, plan.placements().size());
        }
        // Interior space matters even where the plan contains no block. Never build around an existing room or person.
        for (var site : plan.sites()) {
            BlockPos floor = site.floorOrigin();
            for (int x = 0; x < FoodDistrictPlan.SITE_SIZE; x++) for (int z = 0; z < FoodDistrictPlan.SITE_SIZE; z++) for (int y = 0; y <= 5; y++) {
                BlockPos pos = floor.offset(x, y, z);
                if (!level.hasChunkAt(pos) || !clear(level, pos))
                    return new Approval(false, "Site interior is not empty and loaded", pos, plan.placements().size());
            }
            if (!level.getEntitiesOfClass(LivingEntity.class, site.bounds()).isEmpty())
                return new Approval(false, "Move people and animals outside the construction site", floor, plan.placements().size());
        }
        return new Approval(true, "Clear loaded area approved", null, plan.placements().size());
    }

    /**
     * Resume only a plan whose preflight approval and fingerprint were saved by the caller.
     * Matching blocks are skipped, preserving container inventories after a crash between world and queue saves.
     * A newly introduced obstacle pauses the queue; it is never erased to complete the plan.
     */
    public static Progress placeStep(ServerLevel level, FoodDistrictPlan plan, int nextBlock, int budget) {
        requireThread(level);
        if (nextBlock < 0 || nextBlock > plan.placements().size()) throw new IllegalArgumentException("Invalid placement cursor");
        if (budget < 1 || budget > MAX_BLOCKS_PER_STEP) throw new IllegalArgumentException("Placement budget must be 1–512");
        int end = Math.min(plan.placements().size(), nextBlock + budget);
        // Validate the complete batch before writing its first block.
        for (int i = nextBlock; i < end; i++) {
            var placement = plan.placements().get(i); BlockPos pos = placement.position();
            if (!level.hasChunkAt(pos)) return new Progress(nextBlock, 0, false, "Construction area unloaded");
            if (!level.getWorldBorder().isWithinBounds(pos)) return new Progress(nextBlock, 0, false, "Construction area outside world border");
            BlockState existing = level.getBlockState(pos);
            if (!existing.equals(placement.state()) && !clear(level, pos))
                return new Progress(nextBlock, 0, false, "Construction blocked at " + pos.toShortString());
            if (!existing.equals(placement.state()) && !placement.state().getCollisionShape(level, pos).isEmpty()
                    && !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty())
                return new Progress(nextBlock, 0, false, "Person or animal entered construction area");
        }
        int changed = 0;
        for (int i = nextBlock; i < end; i++) {
            var placement = plan.placements().get(i);
            if (!level.getBlockState(placement.position()).equals(placement.state())) {
                if (!level.setBlock(placement.position(), placement.state(), 2)) return new Progress(i, changed, false, "World refused block placement");
                changed++;
            }
        }
        boolean complete = end == plan.placements().size();
        if (complete) labelSigns(level, plan);
        return new Progress(end, changed, complete, "");
    }

    /** A completed placement cursor is not proof that earlier blocks still
     * exist. Check the entire original district before issuing founding stock,
     * employees or producer enrollment. This observer never repairs an edited
     * block, requests a chunk, resets growth or empties a container. */
    public static Approval commissioningReady(ServerLevel level, FoodDistrictPlan plan) {
        requireThread(level);
        for (var placement : plan.placements()) {
            BlockPos pos = placement.position();
            if (!level.hasChunkAt(pos))
                return new Approval(false, "Complete district must remain loaded before commissioning", pos, plan.placements().size());
            if (!level.getWorldBorder().isWithinBounds(pos))
                return new Approval(false, "District is outside the world border", pos, plan.placements().size());
            BlockState expected = placement.state(), actual = level.getBlockState(pos);
            // Native age, moisture, open-door and leaf state may change during
            // bounded construction. These particular block transitions are
            // also normal growth and do not replace the commissioned layout.
            boolean same = actual.is(expected.getBlock())
                    || expected.is(Blocks.DIRT) && actual.is(Blocks.GRASS_BLOCK)
                    || expected.is(Blocks.PUMPKIN_STEM) && actual.is(Blocks.ATTACHED_PUMPKIN_STEM)
                    || expected.is(Blocks.KELP) && actual.is(Blocks.KELP_PLANT);
            if (!same || expected.is(Blocks.WATER) && !level.getFluidState(pos).isSource())
                return new Approval(false, "District changed before commissioning at " + pos.toShortString(), pos, plan.placements().size());
        }
        for (var site : plan.sites()) if (!FoodProductionSites.ready(level, site))
            return new Approval(false, "Production site is not ready: " + site.id(), site.floorOrigin(), plan.placements().size());
        return new Approval(true, "Complete original district is ready", null, plan.placements().size());
    }

    /** Stations are real native containers; their inventory is never populated by district construction. */
    public static boolean ready(ServerLevel level, FoodDistrictPlan.Site site) {
        if (!fullyLoaded(level, site)) return false;
        return walkable(level, site.entrance()) && walkable(level, site.counter()) && walkable(level, site.loadingDock())
                && level.getBlockEntity(site.floorOrigin().offset(3, 1, 15)) instanceof net.minecraft.world.Container;
    }
    /** Includes every intersected chunk, not just two diagonal corners, and performs no chunk request. */
    public static boolean fullyLoaded(ServerLevel level, FoodDistrictPlan.Site site) {
        BlockPos base=site.floorOrigin();
        int minX=Math.floorDiv(base.getX()-3,16),maxX=Math.floorDiv(base.getX()+19,16);
        int minZ=Math.floorDiv(base.getZ()-5,16),maxZ=Math.floorDiv(base.getZ()+16,16);
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
            if(!level.hasChunk(x,z))return false;
        return true;
    }
    public static boolean anyLoaded(ServerLevel level, FoodDistrictPlan.Site site) {
        BlockPos base=site.floorOrigin();
        int minX=Math.floorDiv(base.getX()-3,16),maxX=Math.floorDiv(base.getX()+19,16);
        int minZ=Math.floorDiv(base.getZ()-5,16),maxZ=Math.floorDiv(base.getZ()+16,16);
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)if(level.hasChunk(x,z))return true;
        return false;
    }
    public static boolean walkable(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.hasChunkAt(pos.above()) && level.hasChunkAt(pos.below())
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }
    private static boolean clear(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return (state.isAir() || state.canBeReplaced()) && state.getFluidState().isEmpty() && level.getBlockEntity(pos) == null;
    }
    private static void labelSigns(ServerLevel level, FoodDistrictPlan plan) {
        for (var label : plan.signs()) if (level.getBlockEntity(label.position()) instanceof SignBlockEntity sign) {
            // Do not overwrite a player-edited sign on an idempotent resume.
            if (sign.isWaxed()) continue;
            SignText text = new SignText();
            for (int i = 0; i < Math.min(4, label.lines().size()); i++) text = text.setMessage(i, Component.literal(label.lines().get(i)));
            sign.setText(text, true); sign.setWaxed(true); sign.setChanged();
            level.sendBlockUpdated(label.position(), level.getBlockState(label.position()), level.getBlockState(label.position()), 3);
        }
    }
    private static void requireThread(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Food placement must run on the server thread");
    }
}
