package com.huntersandgates.test;

import com.huntersandgates.integration.waystones.Alpha1Waystones;
import com.huntersandgates.release.Alpha1Profile;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.blay09.mods.waystones.api.WaystoneVisibility;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native placement component fixtures; ready generated settlement qualification is separate. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class Alpha1WaystoneHubGameTests {
    @GameTest(template = "formation_arena", batch = "alpha1_waystone_hub", timeoutTicks = 100)
    public static void originalNativeBlockEntityReloadRetainsOneUsableHubIdentity(GameTestHelper h) {
        var level = h.getLevel(); BlockPos pos = h.absolutePos(new BlockPos(8, 1, 8));
        UUID owner = UUID.randomUUID(); Map<BlockPos, BlockState> previous = site(h, pos);
        UUID id = null;
        try {
            id = placeOrReadHub(level, pos, owner, null, "Native reload fixture").orElseThrow();
            var lowerTag = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
            var upperTag = level.getBlockEntity(pos.above()).saveWithFullMetadata(level.registryAccess());
            long count = WaystonesAPI.getAllWaystones(level.getServer()).count();
            var lowerState = level.getBlockState(pos); var upperState = level.getBlockState(pos.above());
            level.removeBlockEntity(pos); level.removeBlockEntity(pos.above());
            var lower = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, lowerState, lowerTag, level.registryAccess());
            var upper = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos.above(), upperState, upperTag, level.registryAccess());
            h.assertTrue(lower instanceof net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase
                            && upper instanceof net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase,
                    "Native registered codecs restore the original two block entity types");
            level.setBlockEntity(lower); level.setBlockEntity(upper);
            ((net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase) lower).onLoad();
            ((net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase) upper).onLoad();
            var nativeAnchor = WaystonesAPI.getWaystone(level.getServer(), id).orElseThrow().getPos().immutable();
            h.assertTrue(placeOrReadHub(level, pos, owner, id, "No rename").filter(id::equals).isPresent()
                            && WaystonesAPI.getAllWaystones(level.getServer()).count() == count
                            && WaystonesAPI.getWaystone(level.getServer(), id).orElseThrow().getPos().equals(nativeAnchor),
                    "Original native lower/upper load callbacks retain one usable hub without rewriting the provider's own coordinate");
        } finally {
            if (id != null) WaystonesAPI.getWaystone(level.getServer(), id)
                    .ifPresent(stone -> WaystonesAPI.removeWaystoneFromDatabase(level.getServer(), stone));
            previous.forEach((at, state) -> level.setBlock(at, state, 3));
        }
        h.succeed();
    }

    @GameTest(template = "formation_arena", batch = "alpha1_waystone_hub", timeoutTicks = 100)
    public static void nativeHubIdentityReconcilesWithoutDuplicatesAndSurvivesNativeSerialization(GameTestHelper h) {
        h.assertTrue(Alpha1Profile.enabled(), "Alpha 1 profile is required");
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(8, 1, 8));
        UUID owner = UUID.randomUUID();
        Map<BlockPos, BlockState> previous = site(h, pos);
        UUID id = null;
        try {
            h.assertTrue(Alpha1Waystones.ensureHub(level, "f/0/0/association/0", pos, owner, null, "Unadmitted").isEmpty(),
                    "A generic fixture position and forged owner do not commission a settlement hub");
            id = placeOrReadHub(level, pos, owner, null, "Native hub fixture").orElseThrow();
            var original = WaystonesAPI.getWaystone(level.getServer(), id).orElseThrow();
            long count = WaystonesAPI.getAllWaystones(level.getServer()).count();
            h.assertTrue(original.getOwnerUid().equals(owner) && original.getVisibility() == WaystoneVisibility.ACTIVATION
                            && original.getName().getString().equals("Native hub fixture"),
                    "Native hub has its reserved facility owner and manual-discovery visibility");
            h.assertTrue(placeOrReadHub(level, pos, owner, id, "Ignored rename").orElseThrow().equals(id)
                            && placeOrReadHub(level, pos, owner, null, "Ignored rename").orElseThrow().equals(id)
                            && WaystonesAPI.getAllWaystones(level.getServer()).count() == count,
                    "Repeated commissioning and a missing caller receipt recover the same native identity");
            h.assertTrue(original.getName().getString().equals("Native hub fixture"),
                    "Reading or reconciling a hub does not rewrite native metadata");
            var nativeStore = net.blay09.mods.waystones.core.WaystoneManagerImpl.get(level.getServer());
            CompoundTag saved = nativeStore.save(new CompoundTag(), level.registryAccess());
            var decoded = net.blay09.mods.waystones.core.WaystoneManagerImpl.read(saved, level.registryAccess());
            var restored = decoded.getWaystoneById(id).orElseThrow();
            h.assertTrue(restored.getOwnerUid().equals(owner) && restored.getPos().equals(pos)
                            && restored.getVisibility() == WaystoneVisibility.ACTIVATION,
                    "Actual Waystones serializer preserves identity, ownership, position and discovery policy");
            h.assertTrue(placeOrReadHub(level, pos, UUID.randomUUID(), null, "Foreign").isEmpty()
                            && placeOrReadHub(level, pos, owner, UUID.randomUUID(), "Foreign").isEmpty()
                            && WaystonesAPI.getAllWaystones(level.getServer()).count() == count,
                    "Foreign ownership and mismatched saved native identity never replace the stone");
        } finally {
            if (id != null) WaystonesAPI.getWaystone(level.getServer(), id)
                    .ifPresent(stone -> WaystonesAPI.removeWaystoneFromDatabase(level.getServer(), stone));
            previous.forEach((at, state) -> level.setBlock(at, state, 3));
        }
        h.succeed();
    }

    @GameTest(template = "formation_arena", batch = "alpha1_waystone_hub", timeoutTicks = 100)
    public static void occupiedUnsupportedAndMissingRecordedHubSitesAreNeverReplaced(GameTestHelper h) {
        var level = h.getLevel(); BlockPos pos = h.absolutePos(new BlockPos(8, 1, 8));
        UUID owner = UUID.randomUUID(); Map<BlockPos, BlockState> previous = site(h, pos);
        long count = WaystonesAPI.getAllWaystones(level.getServer()).count();
        try {
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
            var chest = level.getBlockEntity(pos);
            h.assertTrue(placeOrReadHub(level, pos, owner, null, "Occupied").isEmpty()
                            && level.getBlockEntity(pos) == chest,
                    "An existing block entity remains exactly owned by its original block");
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 3);
            h.assertTrue(placeOrReadHub(level, pos, owner, null, "Unsupported").isEmpty(),
                    "A hub requires loaded physical ground");
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
            h.assertTrue(placeOrReadHub(level, pos, owner, UUID.randomUUID(), "Missing record").isEmpty(),
                    "A persisted UUID with missing native blocks is a repair blocker, never a duplicate hub");
            for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                level.setBlock(pos.relative(direction), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(pos.relative(direction).above(), Blocks.STONE.defaultBlockState(), 3);
            }
            h.assertTrue(placeOrReadHub(level, pos, owner, null, "Blocked").isEmpty()
                            && WaystonesAPI.getAllWaystones(level.getServer()).count() == count,
                    "Blocked arrival space cannot create an unusable destination or native database entry");
        } finally { previous.forEach((at, state) -> level.setBlock(at, state, 3)); }
        h.succeed();
    }

    /** Component-only access avoids exposing unqualified placement as a production API.
     * Separate test and production packages are required by the original named modules. */
    @SuppressWarnings("unchecked")
    private static Optional<UUID> placeOrReadHub(ServerLevel level, BlockPos pos, UUID owner,
                                                 UUID expectedId, String label) {
        try {
            var method = Alpha1Waystones.class.getDeclaredMethod("placeOrReadHub", ServerLevel.class,
                    BlockPos.class, UUID.class, UUID.class, String.class);
            method.setAccessible(true);
            return (Optional<UUID>) method.invoke(null, level, pos, owner, expectedId, label);
        } catch (java.lang.reflect.InvocationTargetException failure) {
            throw new AssertionError("Original native hub component fixture failed", failure.getCause());
        } catch (ReflectiveOperationException unavailable) {
            throw new AssertionError("Cannot inspect the original hub component without weakening its public admission", unavailable);
        }
    }

    private static Map<BlockPos, BlockState> site(GameTestHelper h, BlockPos base) {
        var level = h.getLevel(); var previous = new LinkedHashMap<BlockPos, BlockState>();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = -1; y <= 2; y++) {
            BlockPos at = base.offset(x, y, z);
            h.assertTrue(level.hasChunkAt(at) && level.getBlockEntity(at) == null, "Controlled site is loaded and free of foreign block entities");
            previous.put(at, level.getBlockState(at));
            level.setBlock(at, y < 0 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
        return previous;
    }
}
