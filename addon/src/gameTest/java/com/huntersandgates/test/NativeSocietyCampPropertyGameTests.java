package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import fr.saruki.slrdungeons.news.NewsData;
import fr.saruki.slrdungeons.world.event.CampLayout;
import fr.saruki.slrdungeons.world.event.EscapeeCamps;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native writers on disposable loaded pads; formation and combat are not simulated by this fixture. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCampPropertyGameTests {
    @GameTest(template = "empty", batch = "huntersgates_native_camp_property", timeoutTicks = 200)
    public static void nativeCampWritersKeepDeedsLeasesAndCampfireFood(GameTestHelper helper) throws Exception {
        try (var city = new NativeSocietyCityLifeGameTests.Fixture(helper, true);
             var owner = TestHunters.unawakened(helper);
             var fixture = new CampFixture(helper, city)) {
            owner.state().golds = 100_000;
            BlockPos publicCentre = fixture.pad(city.workshop);
            BlockPos deedCentre = fixture.pad(city.home);
            BlockPos leaseCentre = fixture.pad(city.hotel);

            List<CampLayout.Placed> publicCamp = fixture.build(publicCentre);
            CampfireBlockEntity campfire = (CampfireBlockEntity) city.level.getBlockEntity(publicCentre);
            helper.assertTrue(campfire != null, "The real native planner places its actual campfire block entity");
            ItemStack food = new ItemStack(Items.BEEF, 2);
            helper.assertTrue(campfire.placeFood(owner.player, food, 600) && food.getCount() == 1,
                    "Actual campfire food insertion transfers exactly one real item into native storage");
            CompoundTag contents = campfire.saveWithFullMetadata(city.level.registryAccess());
            helper.assertTrue(CampLayout.undo(city.level, publicCamp) == publicCamp.size() - 1
                            && city.level.getBlockEntity(publicCentre) == campfire
                            && campfire.saveWithFullMetadata(city.level.registryAccess()).equals(contents),
                    "Actual reverse native cleanup removes empty pieces but preserves the same occupied campfire and all its saved contents");
            // Removing the fixture's own food makes ordinary native cleanup safe.
            campfire.getItems().set(0, ItemStack.EMPTY); campfire.setChanged();
            helper.assertTrue(CampLayout.undo(city.level, publicCamp) == 1
                            && city.level.getBlockState(publicCentre).isAir(),
                    "An emptied native campfire is still restored by the original native undo owner");

            // The native saved-record format and undo also support cauldrons,
            // although the current eighteen-piece layout does not place one.
            BlockPos cauldron = publicCentre.offset(3, 0, 0);
            var emptyCauldron = Blocks.CAULDRON.defaultBlockState();
            var legacy = CampLayout.load(CampLayout.save(List.of(new CampLayout.Placed(
                    cauldron, Blocks.AIR.defaultBlockState(), emptyCauldron))),
                    city.level.registryAccess().lookupOrThrow(Registries.BLOCK));
            var water = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2);
            city.level.setBlock(cauldron, water, 3);
            helper.assertTrue(CampLayout.undo(city.level, legacy) == 0 && city.level.getBlockState(cauldron).equals(water),
                    "Actual native undo preserves fluid added after a native saved cauldron record");
            city.level.setBlock(cauldron, emptyCauldron, 3);
            helper.assertTrue(CampLayout.undo(city.level, legacy) == 1 && city.level.getBlockState(cauldron).isAir(),
                    "The exact original empty cauldron still follows the native restore path");

            Field fingerprint = CityLifeState.class.getDeclaredField("infrastructureFingerprint"); fingerprint.setAccessible(true);
            String bound = city.state.infrastructureFingerprint();
            fingerprint.set(city.state, "c".repeat(64));
            try {
                helper.assertTrue(CampLayout.build(city.level, publicCentre).isEmpty()
                                && city.state.infrastructureFingerprint().equals("c".repeat(64)),
                        "A mismatched retained public record cannot authorize a write or be rebound by the camp guard");
            } finally {
                fingerprint.set(city.state, bound);
            }

            List<CampLayout.Placed> deedCamp = fixture.build(deedCentre);
            List<CampLayout.Placed> leaseCamp = fixture.build(leaseCentre);
            helper.assertTrue(CityLifeService.purchase(owner.player, city.home.id(), city.state.property(city.home.id()).version()).ok()
                            && CityLifeService.rent(owner.player, city.hotel.id(), 2, city.state.property(city.hotel.id()).version()).ok(),
                    "Real native-gold transactions create the deed and active lease after native camp placement");
            helper.assertTrue(city.state.property(city.home.id()).owner().id().equals(owner.player.getUUID())
                            && city.state.property(city.hotel.id()).renter().equals(owner.player.getUUID()),
                    "The existing registered property authority owns both protected volumes");
            helper.assertTrue(CampLayout.undo(city.level, deedCamp) == 0 && CampLayout.undo(city.level, leaseCamp) == 0,
                    "Native undo rechecks current ownership and skips every newly deeded or leased camp cell");
            fixture.assertPlacedUnchanged(deedCamp); fixture.assertPlacedUnchanged(leaseCamp);
            fixture.clearTestCamp(deedCamp); fixture.clearTestCamp(leaseCamp);
            helper.assertTrue(CampLayout.build(city.level, deedCentre).isEmpty()
                            && CampLayout.build(city.level, leaseCentre).isEmpty(),
                    "The unchanged native planner refuses valid air cells inside both protected property volumes");
            fixture.assertNoCamp(deedCentre); fixture.assertNoCamp(leaseCentre);

            // These controlled completed records exercise the real reward call,
            // including its private native chest selector and fallback. They do
            // not claim to reproduce camp formation or an actual combat clear.
            int deedDrops = fixture.completeNativeCamp(deedCentre, owner.player.getUUID(), false);
            int leaseDrops = fixture.completeNativeCamp(leaseCentre, owner.player.getUUID(), false);
            helper.assertTrue(deedDrops > 0 && leaseDrops > 0,
                    "When all original candidate cells are protected, native reward items use the original drop fallback");
            fixture.completeNativeCamp(publicCentre, owner.player.getUUID(), true);
            helper.assertTrue(city.level.getBlockEntity(publicCentre) instanceof ChestBlockEntity chest && !chest.isEmpty(),
                    "An ordinary unprotected camp still receives its actual native reward chest and loot");
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_NATIVE_CAMP_PROPERTY nativePieces={} foodRetained=true changedFluidRetained=true emptyUndo=true deedProtected=true leaseProtected=true rewardFallbackDrops={}/{} publicRewardChest=true",
                    publicCamp.size(), deedDrops, leaseDrops);
        }
        helper.succeed();
    }

    private static final class CampFixture implements AutoCloseable {
        private final GameTestHelper helper;
        private final NativeSocietyCityLifeGameTests.Fixture city;
        private final Map<BlockPos, BlockState> original = new LinkedHashMap<>();
        private final List<ItemEntity> rewardItems = new ArrayList<>();
        private final Map<String, SavedData> saved;
        private final boolean hadNews;
        private final SavedData previousNews;

        @SuppressWarnings("unchecked")
        CampFixture(GameTestHelper helper, NativeSocietyCityLifeGameTests.Fixture city) throws Exception {
            this.helper = helper; this.city = city;
            Field cache = DimensionDataStorage.class.getDeclaredField("cache"); cache.setAccessible(true);
            saved = (Map<String, SavedData>) cache.get(city.level.getServer().overworld().getDataStorage());
            hadNews = saved.containsKey("slrdungeons_news"); previousNews = saved.get("slrdungeons_news");
            saved.put("slrdungeons_news", new NewsData());
        }

        BlockPos pad(InfrastructurePlan.Facility facility) {
            var footprint = facility.footprint();
            BlockPos centre = new BlockPos((footprint.minX() + footprint.maxX()) / 2,
                    facility.privateFloorY(), (footprint.minZ() + footprint.maxZ()) / 2);
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) for (int dy = -1; dy <= 3; dy++) {
                BlockPos position = centre.offset(dx, dy, dz);
                helper.assertTrue(city.level.hasChunkAt(position) && city.level.getBlockEntity(position) == null,
                        "The bounded disposable camp pad is already loaded and contains no previous inventory");
                original.putIfAbsent(position, city.level.getBlockState(position));
                city.level.setBlock(position, dy == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            return centre;
        }

        List<CampLayout.Placed> build(BlockPos centre) {
            List<CampLayout.Placed> blocks = CampLayout.build(city.level, centre);
            helper.assertTrue(blocks.size() == 18 && blocks.stream().allMatch(block -> block.before().isAir()
                            && original.containsKey(block.pos()) && city.level.getBlockState(block.pos()).getBlock() == block.placed().getBlock()),
                    "The actual native layout successfully records all eighteen original pieces on valid unprotected ground");
            return blocks;
        }

        void assertPlacedUnchanged(List<CampLayout.Placed> blocks) {
            helper.assertTrue(blocks.stream().allMatch(block -> city.level.getBlockState(block.pos()).getBlock() == block.placed().getBlock()),
                    "A protected native camp retains every original recorded piece");
        }

        void clearTestCamp(List<CampLayout.Placed> blocks) {
            for (CampLayout.Placed block : blocks) {
                // Only known empty pieces created by this disposable fixture.
                helper.assertTrue(!(city.level.getBlockEntity(block.pos()) instanceof CampfireBlockEntity campfire)
                                || campfire.getItems().stream().allMatch(ItemStack::isEmpty),
                        "Test cleanup never discards the food-preservation specimen");
                city.level.setBlock(block.pos(), block.before(), 3);
            }
        }

        void assertNoCamp(BlockPos centre) {
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) for (int dy = 0; dy <= 3; dy++)
                helper.assertTrue(city.level.getBlockState(centre.offset(dx, dy, dz)).isAir(),
                        "No rejected native camp piece was written into the protected property");
        }

        @SuppressWarnings("unchecked")
        int completeNativeCamp(BlockPos centre, UUID fighter, boolean chestExpected) throws Exception {
            Class<?> campType = Class.forName("fr.saruki.slrdungeons.world.event.EscapeeCamps$Camp");
            Class<?> dataType = Class.forName("fr.saruki.slrdungeons.world.event.EscapeeCamps$CampData");
            var campConstructor = campType.getDeclaredConstructor(int.class, String.class, String.class, BlockPos.class, int.class, long.class);
            campConstructor.setAccessible(true);
            Object camp = campConstructor.newInstance(1, "blood_catacombs", "D", centre, 1, city.level.getGameTime());
            Field chiefDown = campType.getDeclaredField("chiefDown"); chiefDown.setAccessible(true); chiefDown.setBoolean(camp, true);
            ((Set<UUID>) field(camp, "fighters")).add(fighter);
            var dataConstructor = dataType.getDeclaredConstructor(); dataConstructor.setAccessible(true);
            Object data = dataConstructor.newInstance();
            List<Object> camps = (List<Object>) field(data, "camps"); camps.add(camp);
            var cleared = EscapeeCamps.class.getDeclaredMethod("cleared", net.minecraft.server.level.ServerLevel.class, dataType, campType);
            cleared.setAccessible(true);
            List<ItemEntity> observed = new ArrayList<>();
            Consumer<EntityJoinLevelEvent> listener = event -> {
                if (event.getLevel() == city.level && event.getEntity() instanceof ItemEntity item
                        && new AABB(centre).inflate(8).contains(item.position())) {
                    observed.add(item); rewardItems.add(item);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, listener);
            try {
                cleared.invoke(null, city.level, data, camp);
            } finally {
                NeoForge.EVENT_BUS.unregister(listener);
            }
            helper.assertTrue(camps.isEmpty(), "The original native completion owner retires its controlled completed camp");
            int chests = 0;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -3; dy <= 3; dy++)
                if (city.level.getBlockState(centre.offset(dx, dy, dz)).is(Blocks.CHEST)) chests++;
            helper.assertTrue(chests == (chestExpected ? 1 : 0),
                    "The actual native completion places a chest only when its original candidate loop has an unprotected cell");
            helper.assertTrue(observed.stream().allMatch(item -> !item.isRemoved() && !item.getItem().isEmpty()),
                    "Observed native fallback rewards are real nonempty item entities admitted through the native join path");
            return observed.size();
        }

        private static Object field(Object owner, String name) throws Exception {
            Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner);
        }

        @Override public void close() {
            try {
                rewardItems.forEach(ItemEntity::discard);
                var positions = new ArrayList<>(original.keySet());
                for (int i = positions.size() - 1; i >= 0; i--) {
                    BlockPos position = positions.get(i);
                    Clearable.tryClear(city.level.getBlockEntity(position));
                    city.level.setBlock(position, original.get(position), 2);
                }
            } finally {
                if (hadNews) saved.put("slrdungeons_news", previousNews); else saved.remove("slrdungeons_news");
            }
        }
    }
}
