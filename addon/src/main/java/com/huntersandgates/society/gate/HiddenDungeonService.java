package com.huntersandgates.society.gate;

import com.huntersandgates.city.infrastructure.ModernWorldServer;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;

/** Original ordinary combat variation, owned and rewarded by SLR's native runtime. */
public final class HiddenDungeonService {
    public static final ResourceLocation DUNGEON = ResourceLocation.fromNamespaceAndPath("huntersgates", "buried_annex");
    public static final String FIRST_BOSS = "r0:outer:warden";
    public static final String SECOND_BOSS = "r0:inner:keeper";
    private HiddenDungeonService() {}

    /** The existing native seeder has already admitted the location, cap, rank and interval. */
    public static ResourceLocation select(ServerLevel level, BlockPos spot, ResourceLocation original, String rank) {
        if (level == null || spot == null || original == null || !"D".equals(rank)
                || !level.dimension().equals(Level.OVERWORLD) || !ModernWorldServer.enabled(level)
                || !"slrdungeons".equals(original.getNamespace())
                || DungeonDataManager.snapshot().dungeon(DUNGEON).filter(d -> d.supportsRank(ProceduralDungeonRank.D)).isEmpty()) return original;
        long hash = spot.asLong() ^ level.getSeed();
        hash = (hash ^ (hash >>> 30)) * 0xbf58476d1ce4e5b9L;
        hash = (hash ^ (hash >>> 27)) * 0x94d049bb133111ebL;
        // One in twenty-four admitted D-rank locations. Repeated attempts at a
        // location cannot reroll it; manual sigils and other ranks are untouched.
        return Long.remainderUnsigned(hash ^ (hash >>> 31), 24) == 0 ? DUNGEON : original;
    }

    /** Called after the native death observer has committed encounter progress. */
    public static void afterNativeDeath(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)
                || !FIRST_BOSS.equals(entity.getPersistentData().getString("slr_dungeon_encounter"))) return;
        String encoded = entity.getPersistentData().getString("slr_dungeon_instance");
        if (encoded.isBlank()) return;
        try { reveal(level, UUID.fromString(encoded)); }
        catch (IllegalArgumentException malformed) { /* An unrelated/malformed native tag has no authority. */ }
    }

    public static boolean reveal(ServerLevel level, UUID id) {
        var instance = DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
        if (instance == null || !DUNGEON.equals(instance.dungeonId()) || !level.dimension().equals(instance.dimension())
                || instance.encounter(FIRST_BOSS).filter(DungeonInstanceSavedData.EncounterState::completed).isEmpty()
                || instance.rooms().size() != 1) return false;
        var room = instance.rooms().getFirst();
        if (!DUNGEON.equals(room.structureId()) || room.rotation() != Rotation.NONE
                || room.bounds().sizeX() != 29 || room.bounds().sizeY() != 9 || room.bounds().sizeZ() != 47) return false;
        BlockPos origin = room.bounds().min();
        for (int x = 13; x <= 15; x++) if (!level.hasChunkAt(origin.offset(x, 1, 19))) return false;
        boolean opened = false;
        for (int x = 13; x <= 15; x++) for (int y = 1; y <= 4; y++) {
            BlockPos seal = origin.offset(x, y, 19);
            // No blast, drops, world reconstruction, or arbitrary/player block removal.
            if (level.getBlockState(seal).is(Blocks.POLISHED_DEEPSLATE)) {
                opened |= level.setBlock(seal, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        if (opened) {
            BlockPos center = origin.offset(14, 2, 19);
            level.playSound(null, center, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.4f, .5f);
            level.sendParticles(ParticleTypes.CLOUD, center.getX() + .5, center.getY() + .5, center.getZ() + .5, 30, 1.1, .7, .2, .03);
            for (var player : level.players()) if (instance.participants().contains(player.getUUID())) {
                player.sendSystemMessage(Component.literal("The fallen warden's seal crumbles. A second chamber lies beyond; the gate is not yet cleared."));
            }
        }
        return opened;
    }
}
