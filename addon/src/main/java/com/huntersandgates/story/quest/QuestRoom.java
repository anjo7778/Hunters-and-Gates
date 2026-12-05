package com.huntersandgates.story.quest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Every write is bounded to one allocated room in the dedicated empty dimension. */
final class QuestRoom {
    static final int FLOOR = 64, HALF = 22, ROOF = 76;
    private static final int[][] SITES = {{-16, 12}, {16, 12}, {16, -10}, {-16, -5}};
    private QuestRoom() {}
    static BlockPos center(int slot) {
        if (slot < 0 || slot >= QuestProgress.MAX_SLOTS) throw new IllegalArgumentException("Unowned story room");
        return new BlockPos(64 + slot % 64 * 128, FLOOR, 64 + slot / 64 * 128);
    }
    static AABB bounds(int slot) { var p = center(slot); return new AABB(p.getX() - HALF, FLOOR, p.getZ() - HALF, p.getX() + HALF + 1, ROOF + 1, p.getZ() + HALF + 1); }
    static boolean inside(Entity entity, int slot) { return entity.level().dimension().equals(CampaignQuestService.DIMENSION) && bounds(slot).contains(entity.position()); }
    static Vec3 extraction(int slot) { return Vec3.atBottomCenterOf(center(slot).offset(-16, 1, -16)); }
    static BlockPos site(int slot, int index) { return center(slot).offset(SITES[index][0], 1, SITES[index][1]); }
    static Vec3 actorStart(int slot, int index) { return Vec3.atBottomCenterOf(center(slot).offset(10 + index * 2, 1, 9 - index * 3)); }
    static Vec3 camp(int slot, int index) { return Vec3.atBottomCenterOf(center(slot).offset(-18 + index * 2, 1, -19)); }
    static Vec3 enemyStart(int slot, int index) {
        int[][] positions = {{-8, 9}, {5, 14}, {15, 0}, {-15, 0}, {0, 4}, {9, -8}, {-7, -8}, {14, -14}, {-14, 15}, {0, 15}, {14, 15}, {0, -5}};
        return Vec3.atBottomCenterOf(center(slot).offset(positions[index][0], 1, positions[index][1]));
    }
    static void load(ServerLevel level, int slot) {
        var center = center(slot); int minX = (center.getX() - HALF) >> 4, maxX = (center.getX() + HALF) >> 4;
        int minZ = (center.getZ() - HALF) >> 4, maxZ = (center.getZ() + HALF) >> 4;
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) level.getChunk(x, z);
    }
    static ChunkPos ticket(int slot) { return new ChunkPos(center(slot)); }
    static void build(ServerLevel level, QuestProgress progress) {
        if (!level.dimension().equals(CampaignQuestService.DIMENSION)) throw new IllegalArgumentException("Story build outside owned realm");
        load(level, progress.slot()); var center = center(progress.slot());
        BlockState floor = switch (progress.chapter()) {
            case 0 -> Blocks.STONE_BRICKS.defaultBlockState(); case 1 -> Blocks.CHISELED_DEEPSLATE.defaultBlockState();
            case 2 -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState(); case 3 -> Blocks.END_STONE_BRICKS.defaultBlockState();
            case 4 -> Blocks.POLISHED_ANDESITE.defaultBlockState(); case 5 -> Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            default -> Blocks.QUARTZ_BRICKS.defaultBlockState();
        };
        var cursor = new BlockPos.MutableBlockPos();
        for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
            for (int y = FLOOR - 1; y <= ROOF; y++) {
                cursor.set(center.getX() + dx, y, center.getZ() + dz);
                BlockState target = y == FLOOR - 1 ? Blocks.BEDROCK.defaultBlockState() : y == FLOOR ? floor
                        : y == ROOF || Math.abs(dx) == HALF || Math.abs(dz) == HALF ? Blocks.BARRIER.defaultBlockState() : Blocks.AIR.defaultBlockState();
                if (y == FLOOR && (Math.abs(dx) == 20 || Math.abs(dz) == 20)) target = Blocks.SEA_LANTERN.defaultBlockState();
                put(level, cursor, target);
            }
        }
        decorate(level, progress, center);
        for (int dx = -18; dx <= -14; dx++) for (int dz = -18; dz <= -14; dz++)
            put(level, center.offset(dx, 0, dz), Blocks.LIME_CONCRETE.defaultBlockState());
        for (int i = 0; i < progress.requiredSites(); i++) {
            var pos = site(progress.slot(), i); put(level, pos.below(), Blocks.YELLOW_CONCRETE.defaultBlockState());
            put(level, pos, Blocks.LODESTONE.defaultBlockState()); put(level, pos.above(3), Blocks.END_ROD.defaultBlockState());
        }
        crossing(level, progress, false);
    }
    static void inspected(ServerLevel level, int slot, int index) { put(level, site(slot, index).below(), Blocks.LIME_CONCRETE.defaultBlockState()); }
    static void aftermath(ServerLevel level, QuestProgress progress) {
        if (progress.phase() != QuestProgress.Phase.ENDED) return;
        crossing(level, progress, true);
        var center = center(progress.slot());
        put(level, center.offset(0, 1, -5), switch (progress.ending()) {
            case GUARDIAN -> Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
            case SEEKER -> Blocks.CHISELED_BOOKSHELF.defaultBlockState();
            case VANGUARD -> Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
            default -> Blocks.STONE_BRICKS.defaultBlockState();
        });
    }
    private static void crossing(ServerLevel level, QuestProgress progress, boolean ended) {
        var center = center(progress.slot());
        for (int dx = -3; dx <= 3; dx++) for (int y = 1; y <= 6; y++) {
            BlockState block;
            if (ended && progress.ending() == QuestProgress.Ending.VANGUARD) block = y == 1 && Math.abs(dx) >= 2
                    ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.AIR.defaultBlockState();
            else if (Math.abs(dx) == 3 || y == 1 || y == 6) block = Blocks.OBSIDIAN.defaultBlockState();
            else if (ended && progress.ending() == QuestProgress.Ending.GUARDIAN) block = Blocks.REINFORCED_DEEPSLATE.defaultBlockState();
            else if (ended && progress.ending() == QuestProgress.Ending.SEEKER) block = Blocks.CYAN_STAINED_GLASS.defaultBlockState();
            else block = Blocks.AMETHYST_BLOCK.defaultBlockState();
            put(level, center.offset(dx, y, 18), block);
        }
    }
    private static void decorate(ServerLevel level, QuestProgress progress, BlockPos center) {
        switch (progress.chapter()) {
            case 0 -> { // Open landing yard: short sightlines around unloaded expedition crates.
                for (int x : new int[]{-8, 5}) for (int z : new int[]{-5, 6})
                    box(level, center, x, 1, z, x + 2, 2, z + 1, Blocks.OAK_PLANKS.defaultBlockState());
                for (int z = -12; z <= 10; z++) put(level, center.offset(-2, 0, z), Blocks.YELLOW_CONCRETE.defaultBlockState());
            }
            case 1 -> { // Archive aisles and cross passages, with relays in the outer record galleries.
                for (int x : new int[]{-9, 9}) for (int z = -12; z <= 14; z++) if (Math.abs(z) > 2 && Math.abs(z - 10) > 2)
                    box(level, center, x, 1, z, x, 3, z, Blocks.BOOKSHELF.defaultBlockState());
                for (int x = -5; x <= 5; x++) if (Math.abs(x) > 1) box(level, center, x, 1, 6, x, 2, 6, Blocks.DEEPSLATE_TILES.defaultBlockState());
            }
            case 2 -> { // Overgrown split landing: a short watercourse has two obvious dry crossings.
                for (int z = -11; z <= 13; z++) for (int x = -1; x <= 1; x++)
                    put(level, center.offset(x, 0, z), Math.abs(z + 6) < 2 || Math.abs(z - 5) < 2
                            ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.WATER.defaultBlockState());
                for (int x : new int[]{-11, 11}) for (int z : new int[]{-5, 3}) {
                    box(level, center, x, 1, z, x, 4, z, Blocks.MANGROVE_LOG.defaultBlockState());
                    box(level, center, x - 2, 5, z - 2, x + 2, 5, z + 2, Blocks.MANGROVE_LEAVES.defaultBlockState());
                }
            }
            case 3 -> { // Three open archaeological pavilions, separated by broken stone colonnades.
                for (int[] pavilion : new int[][]{{-15, 11}, {15, 11}, {15, -11}}) {
                    for (int dx : new int[]{-3, 3}) for (int dz : new int[]{-3, 3})
                        box(level, center, pavilion[0] + dx, 1, pavilion[1] + dz, pavilion[0] + dx, 4, pavilion[1] + dz, Blocks.QUARTZ_PILLAR.defaultBlockState());
                    box(level, center, pavilion[0] - 3, 5, pavilion[1] - 3, pavilion[0] + 3, 5, pavilion[1] + 3, Blocks.CUT_SANDSTONE.defaultBlockState());
                }
                for (int x : new int[]{-6, 1, 7}) box(level, center, x, 1, 2, x + 1, 2, 3, Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
            }
            case 4 -> { // Evacuation lane, field shelter and two relay flanks. Hostiles arrive in three waves.
                for (int x = -19; x <= 17; x++) for (int z = -17; z <= -14; z++)
                    put(level, center.offset(x, 0, z), z == -15 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.GRAY_CONCRETE.defaultBlockState());
                for (int x : new int[]{-8, 4}) box(level, center, x, 1, -5, x + 4, 2, -5, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                for (int x : new int[]{8, 16}) for (int z : new int[]{2, 12}) box(level, center, x, 1, z, x, 4, z, Blocks.SMOOTH_STONE.defaultBlockState());
                box(level, center, 8, 5, 2, 16, 5, 12, Blocks.RED_CONCRETE.defaultBlockState());
            }
            case 5 -> {
                if (progress.faction() == QuestProgress.Faction.WARDENS) {
                    for (int x = -17; x <= 17; x++) if (Math.abs(x) > 2)
                        box(level, center, x, 1, -10, x, 3, -10, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                    for (int x : new int[]{-10, 10}) box(level, center, x, 1, 4, x + 2, 3, 6, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                } else {
                    for (int x : new int[]{-9, 9}) for (int z : new int[]{-8, 8})
                        box(level, center, x, 1, z, x, 5, z, Blocks.AMETHYST_BLOCK.defaultBlockState());
                    for (int z = -14; z <= 13; z++) put(level, center.offset(0, 0, z), Blocks.CYAN_CONCRETE.defaultBlockState());
                }
            }
            case 6 -> { // Open final court, with a circular floor and four remaining boundary spires.
                for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                    int radius = x * x + z * z;
                    if (radius >= 90 && radius <= 140) put(level, center.offset(x, 0, z), Blocks.CRYING_OBSIDIAN.defaultBlockState());
                }
                for (int x : new int[]{-10, 10}) for (int z : new int[]{-10, 10})
                    box(level, center, x, 1, z, x, 6, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            }
            default -> throw new IllegalArgumentException("Unknown physical chapter");
        }
    }
    private static void box(ServerLevel level, BlockPos center, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, BlockState state) {
        for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++) for (int z = minZ; z <= maxZ; z++)
            put(level, center.offset(x, y, z), state);
    }
    private static void put(ServerLevel level, BlockPos pos, BlockState state) {
        if (!level.getBlockState(pos).equals(state)) level.setBlock(pos, state, 2);
    }
}
