package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.integration.mca.McaPopulationBridge;
import com.huntersandgates.integration.mca.McaPopulationPins;
import com.huntersandgates.society.SocietyServicesCarrier;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real automatic queue admission and native saved-data codec; not a process restart claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMcaPopulationGameTests {
    private static final String BATCH = "huntersgates_mca_population";

    private NativeSocietyMcaPopulationGameTests() {}

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void populationExemptionRequiresExactArchiveAndInstalledInjection(GameTestHelper helper) throws Exception {
        helper.assertTrue(!McaPopulationPins.reviewed("unknown", null), "Unknown or absent MCA bytes cannot enable the exemption");
        if (!ModList.get().isLoaded("mca")) {
            helper.assertTrue(!McaPopulationBridge.isReady(), "The baseline reports the optional population integration as absent");
            helper.succeed();
            return;
        }
        String version = ModList.get().getModContainerById("mca").orElseThrow().getModInfo().getVersion().toString();
        var original = ModList.get().getModFileById("mca").getFile().getFilePath();
        helper.assertTrue(McaPopulationPins.reviewed(version, original) && McaPopulationBridge.isReady(),
                "The exact loaded MCA archive and its required queue injection must both be present");
        helper.assertTrue(!McaPopulationPins.reviewed("unreviewed", original), "Correct bytes alone cannot admit an unknown version");
        var directory = Files.createTempDirectory("hg-mca-population-pin-");
        var changed = directory.resolve(McaPopulationPins.FILENAME);
        try {
            Files.copy(original, changed);
            try (var bytes = Files.newByteChannel(changed, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
                var last = ByteBuffer.allocate(1);
                bytes.position(bytes.size() - 1);
                helper.assertTrue(bytes.read(last) == 1, "The immutable donor copy supplies the byte-change control");
                last.flip();
                last.put(0, (byte) (last.get(0) ^ 1));
                bytes.position(bytes.size() - 1);
                bytes.write(last);
            }
            helper.assertTrue(Files.size(changed) == Files.size(original) && !McaPopulationPins.reviewed(version, changed),
                    "Same filename, version and size with different bytes cannot install the required mixin");
        } finally {
            Files.deleteIfExists(changed);
            Files.deleteIfExists(directory);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 340)
    public static void canonicalCityAndFoodOwnersSurviveWhileOrdinaryVillagerConverts(GameTestHelper helper) throws Exception {
        var fixture = new PopulationFixture(helper);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo test) {}
            @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { fixture.close(); }
            @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { fixture.close(); }
            @Override public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) { fixture.close(); }
        });
        try {
            fixture.prepare();
            helper.onEachTick(() -> {
                if (fixture.closed) return;
                try {
                    fixture.tick();
                } catch (Exception | Error error) {
                    fixture.close();
                    if (error instanceof Error fatal) throw fatal;
                    throw new RuntimeException(error);
                }
            });
        } catch (Exception | Error error) {
            fixture.close();
            throw error;
        }
    }

    private static final class PopulationFixture implements AutoCloseable {
        private static final String HOME = "mca/population/apartment";
        private static final String WORK = "mca/population/workshop";
        private static final String FOOD = "mca_population_food:convenience_store";
        private final GameTestHelper helper;
        private final NativeSocietyCityLifeGameTests.Fixture city;
        private final boolean mca = ModList.get().isLoaded("mca");
        private final List<ChunkPos> required = new ArrayList<>();
        private final List<ChunkPos> forced = new ArrayList<>();
        private final List<Villager> bodies = new ArrayList<>();
        private final List<CityLifeState.Civilian> people = new ArrayList<>();
        private final List<Villager> foodBodies = new ArrayList<>();
        private final List<Villager> foodForgeries = new ArrayList<>();
        private final UUID foodEmployee = UUID.randomUUID();
        private final UUID foodCustomer = UUID.randomUUID();
        private Map<MinecraftServer, FoodSavedData> foodActive;
        private FoodSavedData previousFood;
        private boolean hadPreviousFood;
        private FoodSavedData food = new FoodSavedData();
        private final List<ItemStack> possessions = List.of(new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.EMERALD, 3));
        private BlockPos origin;
        private Villager ordinary;
        private Villager markerOnly;
        private String controlTag;
        private int polls;
        private int observedTicks;
        private boolean published;
        private boolean closed;

        PopulationFixture(GameTestHelper helper) throws Exception {
            this.helper = helper;
            this.city = new NativeSocietyCityLifeGameTests.Fixture(helper, false);
        }

        void prepare() throws Exception {
            helper.assertTrue(!mca || McaPopulationBridge.isReady(), "A present MCA provider requires the actual exact-pin queue exemption");
            city.state.bind("e".repeat(64));
            city.state.registerFacility(HOME, "APARTMENT", 0, 0, "MCA population fixture home");
            city.state.registerFacility(WORK, "WORKSHOP", 0, 0, "MCA population fixture workshop");
            people.addAll(city.state.civilians().stream()
                    .filter(person -> person.job() != CityLifeState.Job.STUDENT && person.job() != CityLifeState.Job.RETIRED)
                    .limit(2).toList());
            helper.assertTrue(people.size() == 2 && city.state.employ(people.get(1).id(), WORK),
                    "Existing funded biographies supply a civilian and a canonical business employee");
            // Native GameTest origins may exceed the saved civilian coordinate
            // domain. Reuse the bounded remote-pad convention of the city fixture.
            BlockPos testOrigin = helper.absolutePos(BlockPos.ZERO);
            origin = new BlockPos(100_000 + Math.floorMod(testOrigin.getX(), 1_000) * 512, 81,
                    100_000 + Math.floorMod(testOrigin.getZ(), 1_000) * 512);
            prepareFoodOwners();
            var center = new ChunkPos(origin);
            for (int x = center.x - 1; x <= center.x + 1; x++) {
                for (int z = center.z - 1; z <= center.z + 1; z++) {
                    var chunk = new ChunkPos(x, z);
                    required.add(chunk);
                    if (!city.level.getForcedChunks().contains(chunk.toLong())) {
                        city.level.setChunkForced(x, z, true);
                        forced.add(chunk);
                    }
                }
            }
            for (int index = 0; index < 5; index++) {
                BlockPos position = origin.offset(index * 2, 0, 0);
                city.level.setBlock(position.below(), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                city.level.setBlock(position, Blocks.AIR.defaultBlockState(), 3);
                city.level.setBlock(position.above(), Blocks.AIR.defaultBlockState(), 3);
            }
        }

        private boolean sectionsReady() {
            return required.stream().allMatch(chunk -> city.level.areEntitiesLoaded(chunk.toLong())
                    && city.level.isPositionEntityTicking(new BlockPos(chunk.getMiddleBlockX(), origin.getY(), chunk.getMiddleBlockZ())));
        }

        void tick() throws Exception {
            if (!published) {
                if (!sectionsReady()) {
                    helper.assertTrue(++polls < 240, "The bounded fixture must reach actual native entity-ticking readiness");
                    // Native GameTest ticks are unpaced. Give asynchronous entity IO
                    // at most one ordinary tick, then let the native manager consume it.
                    long sliceEnd = System.nanoTime() + 50_000_000L;
                    city.level.getServer().managedBlock(() -> sectionsReady() || System.nanoTime() >= sliceEnd);
                    return;
                }
                publishThroughOriginalServices();
                published = true;
                return;
            }
            assertOwnedBodies();
            helper.assertTrue(++observedTicks < 80, "The ordinary villager must complete MCA's real server-tick conversion");
            var candidates = controlBodies();
            if (mca && candidates.isEmpty()) return;
            if (observedTicks < 4) return;
            helper.assertTrue(candidates.size() == 1, "Exactly one physical ordinary-control body is admitted");
            Villager actual = candidates.getFirst();
            if (mca) {
                helper.assertTrue(Class.forName("net.conczin.mca.entity.VillagerEntityMCA").isInstance(actual)
                                && ordinary.isRemoved() && !actual.getUUID().equals(ordinary.getUUID())
                                && city.level.getEntity(ordinary.getUUID()) == null,
                        "Ordinary conversion uses MCA's real replacement type, native removal and new native UUID");
                helper.assertTrue(!McaPopulationBridge.preserves(actual)
                                && !actual.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                                && city.state.civilian(actual.getUUID()) == null,
                        "The replacement remains MCA-owned and receives no HG biography or exemption");
            } else {
                helper.assertTrue(actual == ordinary && !ordinary.isRemoved() && !McaPopulationBridge.isReady(),
                        "Without the optional provider, ordinary vanilla admission and the absent integration remain truthful");
            }
            assertNativeOwnerCheckpoint();
            close();
            helper.succeed();
        }

        private void publishThroughOriginalServices() throws Exception {
            if (mca) {
                Class<?> configType = Class.forName("net.conczin.mca.Config");
                Object config = configType.getMethod("getInstance").invoke(null);
                helper.assertTrue(configType.getField("overwriteOriginalVillagers").getBoolean(config),
                        "Population qualification requires ordinary native conversion enabled, never the old global opt-out");
            }
            var factory = CityLifeService.class.getDeclaredMethod("createView", net.minecraft.server.level.ServerLevel.class,
                    CityLifeState.Civilian.class, BlockPos.class, UUID.class);
            factory.setAccessible(true);
            for (int index = 0; index < people.size(); index++) {
                // The production service assigns its existing owner UUID, marker,
                // profession and health, and performs the real native admission.
                var body = (Villager) factory.invoke(null, city.level, people.get(index), origin.offset(index * 2, 0, 0), null);
                helper.assertTrue(body != null, "The original HG civilian factory must publish its canonical body");
                bodies.add(body);
                body.setNoAi(true);
                body.setNoGravity(true);
                body.getInventory().setItem(0, possessions.get(index).copy());
            }
            publishFoodOwners();
            ordinary = EntityType.VILLAGER.create(city.level);
            markerOnly = EntityType.VILLAGER.create(city.level);
            helper.assertTrue(ordinary != null && markerOnly != null, "Native vanilla factories supply the independent controls");
            markerOnly.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
            controlTag = "hg_mca_control_" + ordinary.getUUID();
            ordinary.addTag(controlTag);
            ordinary.setCustomName(Component.literal("MCA control"));
            ordinary.setNoAi(true);
            ordinary.setNoGravity(true);
            ordinary.setPersistenceRequired();
            BlockPos at = origin.offset(4, 0, 0);
            ordinary.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
            assertReadOnlyPredicates();
            if (mca) {
                Class<?> queue = Class.forName(McaPopulationPins.TARGET);
                helper.assertTrue(Boolean.TRUE.equals(queue.getMethod("shouldGetConverted", Entity.class).invoke(null, ordinary)),
                        "The actual provider's unchanged conversion policy admits the ordinary control");
            }
            boolean admitted = city.level.addFreshEntity(ordinary);
            helper.assertTrue(admitted != mca, "MCA alone queues the ordinary villager; baseline vanilla admission still succeeds");
            assertOwnedBodies();
        }

        private void assertReadOnlyPredicates() {
            String beforeCity = CityLifeCodec.encode(city.state);
            boolean dirty = city.data.isDirty();
            CompoundTag beforeFood = food.save(new CompoundTag(), city.level.registryAccess());
            boolean foodDirty = food.isDirty();
            var beforeBodies = bodies.stream().map(body -> body.getPersistentData().copy()).toList();
            var beforeFoodBodies = foodBodies.stream().map(body -> body.getPersistentData().copy()).toList();
            var beforeMarker = markerOnly.getPersistentData().copy();
            for (int repeat = 0; repeat < 8; repeat++) {
                for (var body : bodies) helper.assertTrue(McaPopulationBridge.preserves(body) == mca,
                        "Only the actual installed provider exempts an existing HG civilian owner");
                for (var body : foodBodies) helper.assertTrue(McaPopulationBridge.preserves(body) == mca,
                        "The exact provider preserves the canonical food employee and customer even while the ledger is disabled");
                for (var body : foodForgeries) helper.assertTrue(!McaPopulationBridge.preserves(body),
                        "Forged UUID, stale owner, mismatched role and mismatched business tags cannot acquire food ownership");
                helper.assertTrue(!McaPopulationBridge.preserves(markerOnly) && !McaPopulationBridge.preserves(ordinary)
                                && !McaPopulationBridge.preserves(null),
                        "A marker without a saved owner, ordinary vanilla body and null never obtain exemptions");
            }
            helper.assertTrue(CityLifeCodec.encode(city.state).equals(beforeCity) && city.data.isDirty() == dirty
                            && markerOnly.getPersistentData().equals(beforeMarker)
                            && city.state.civilian(markerOnly.getUUID()) == null,
                    "Repeated queries create no biography and alter no city account, checkpoint dirty flag or orphan marker");
            for (int index = 0; index < bodies.size(); index++) helper.assertTrue(
                    bodies.get(index).getPersistentData().equals(beforeBodies.get(index)), "Queries preserve actual owner marker data");
            helper.assertTrue(food.save(new CompoundTag(), city.level.registryAccess()).equals(beforeFood) && food.isDirty() == foodDirty,
                    "Food ownership reads preserve the entire existing native ledger and its dirty flag");
            for (int index = 0; index < foodBodies.size(); index++) helper.assertTrue(
                    foodBodies.get(index).getPersistentData().equals(beforeFoodBodies.get(index)), "Queries preserve food owner body data");
            assertOwnedBodies();
        }

        private void assertOwnedBodies() {
            for (int index = 0; index < bodies.size(); index++) {
                var person = people.get(index);
                var body = bodies.get(index);
                helper.assertTrue(body.getClass() == Villager.class && !body.isRemoved() && body.isAlive()
                                && body.getUUID().equals(person.id()) && city.level.getEntity(person.id()) == body
                                && body.getHealth() == person.health() && body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                                && ItemStack.matches(body.getInventory().getItem(0), possessions.get(index))
                                && city.data.getHunterProfile(person.id()) == null,
                        "Each existing civilian retains its exact native body, UUID, health and possession without a Hunter profile");
            }
            helper.assertTrue(city.state.civilian(people.get(1).id()).workplace().equals(WORK)
                            && city.state.business(WORK).employees().contains(people.get(1).id()),
                    "The employee remains the same saved civilian linked to the original business");
            for (var body : foodBodies) helper.assertTrue(body.getClass() == Villager.class && !body.isRemoved()
                            && body.isAlive() && body.getHealth() == 20 && city.level.getEntity(body.getUUID()) == body
                            && FoodWorldActors.isFoodActor(body) && FoodWorldActors.businessId(body).equals(FOOD)
                            && food.economy().citizen(body.getUUID()) != null
                            && ItemStack.matches(body.getInventory().getItem(0), new ItemStack(Items.BREAD, 2)),
                    "Food actors keep their exact native bodies, health, possessions and independent ledger identities");
        }

        private void assertNativeOwnerCheckpoint() throws Exception {
            String before = CityLifeCodec.encode(city.state);
            var loaded = (SocietyServicesCarrier) (Object) NativeSocietyCityLifeGameTests.load(
                    city.data.save(new CompoundTag(), city.level.registryAccess()), city.level.registryAccess());
            helper.assertTrue(loaded.hg$getServices() != null && loaded.hg$getQuarantinedServices() == null
                            && CityLifeCodec.encode(loaded.hg$getServices().cityLife()).equals(before),
                    "The actual native saved-data codec preserves biographies, wallets and employee ownership exactly");
            city.carrier.hg$setServices(loaded.hg$getServices());
            for (int index = 0; index < bodies.size(); index++) {
                var person = loaded.hg$getServices().cityLife().civilian(people.get(index).id());
                helper.assertTrue(person != null && person.gold() == people.get(index).gold()
                                && McaPopulationBridge.preserves(bodies.get(index)) == mca
                                && city.level.getEntity(person.id()) == bodies.get(index),
                        "The bridge reads the restored native owner rather than relying on a stale in-memory civilian object");
            }
            CompoundTag foodCheckpoint = food.save(new CompoundTag(), city.level.registryAccess());
            FoodSavedData restoredFood = FoodSavedData.load(foodCheckpoint, city.level.registryAccess());
            helper.assertTrue(restoredFood.healthy(), "The actual food checkpoint loads without quarantine");
            CompoundTag restoredCheckpoint = restoredFood.save(new CompoundTag(), city.level.registryAccess());
            helper.assertTrue(foodCheckpoint.contains("economy", Tag.TAG_BYTE_ARRAY)
                            && restoredCheckpoint.contains("economy", Tag.TAG_BYTE_ARRAY),
                    "Both native checkpoints retain the complete bounded food ledger encoding");
            // Recipe quantity maps do not promise JSON member order. Compare every
            // decoded ledger value and preserve exact equality for the NBT envelope.
            var beforeEconomy = JsonParser.parseString(new String(foodCheckpoint.getByteArray("economy"), StandardCharsets.UTF_8)).getAsJsonObject();
            var afterEconomy = JsonParser.parseString(new String(restoredCheckpoint.getByteArray("economy"), StandardCharsets.UTF_8)).getAsJsonObject();
            CompoundTag beforeEnvelope = foodCheckpoint.copy(), afterEnvelope = restoredCheckpoint.copy();
            beforeEnvelope.remove("economy");
            afterEnvelope.remove("economy");
            helper.assertTrue(beforeEconomy.equals(afterEconomy) && beforeEnvelope.equals(afterEnvelope)
                            && food.economy().totalMoney() == restoredFood.economy().totalMoney()
                            && food.economy().citizen(foodEmployee).equals(restoredFood.economy().citizen(foodEmployee))
                            && food.economy().citizen(foodCustomer).equals(restoredFood.economy().citizen(foodCustomer))
                            && food.economy().business(FOOD).equals(restoredFood.economy().business(FOOD)),
                    "The actual food codec preserves owner UUIDs, balances and business role membership");
            foodActive.put(city.level.getServer(), restoredFood);
            food = restoredFood;
            for (var body : foodBodies) helper.assertTrue(McaPopulationBridge.preserves(body) == mca,
                    "Restored food-ledger ownership supplies the same exemption without replacing or recreating the owner");
            assertFoodLookupLifecycle();
        }

        @SuppressWarnings("unchecked")
        private void prepareFoodOwners() throws Exception {
            var active = FoodRuntime.class.getDeclaredField("ACTIVE");
            active.setAccessible(true);
            foodActive = (Map<MinecraftServer, FoodSavedData>) active.get(null);
            var server = city.level.getServer();
            hadPreviousFood = foodActive.containsKey(server);
            previousFood = foodActive.get(server);
            var storage = server.overworld().getDataStorage();
            var factory = new SavedData.Factory<>(FoodSavedData::new, FoodSavedData::load);
            FoodSavedData cached = storage.get(factory, FoodSavedData.NAME);
            foodActive.remove(server);
            try {
                // A shared native GameTest world may already have saved its ordinary
                // food ledger. Removing the cache cannot prove that disk is empty.
                // Exercise the genuine absence and recovery-only cases in independent
                // native storage, never by moving/deleting this world's checkpoints.
                verifyIndependentFoodCheckpoints(server, factory);
                var directory = server.getWorldPath(LevelResource.ROOT).resolve("data");
                var existing = FoodRuntime.existingData(server);
                if (cached != null) {
                    helper.assertTrue(existing == cached, "Pre-controller lookup reads the original native cached ledger");
                } else if (SaveCheckpointGuard.mayHaveCheckpoint(directory, FoodSavedData.NAME)) {
                    helper.assertTrue(existing != null && !existing.healthy(),
                            "A missing decoded world ledger with an existing checkpoint must be quarantined");
                } else {
                    helper.assertTrue(existing == null, "A genuinely absent world ledger stays absent");
                }
                helper.assertTrue(!foodActive.containsKey(server),
                        "Pre-controller native ownership lookup never registers a food controller");
            } finally {
                storage.set(FoodSavedData.NAME, cached);
                if (hadPreviousFood) foodActive.put(server, previousFood);
            }
            helper.assertTrue(!food.settings().enabled(), "The new native ledger begins disabled; ownership does not enable it");
            var position = FoodRuntime.position(city.level, origin.offset(6, 0, 0));
            helper.assertTrue(food.economy().addBusiness(FOOD, FoodEconomy.BusinessKind.CONVENIENCE_STORE,
                            "Population test food business", position, 1000, 128, 0)
                            && food.economy().addCitizen(foodEmployee, "Population test clerk", FoodEconomy.CitizenKind.CIVILIAN, position, 37)
                            && food.economy().assignWorker(foodEmployee, FOOD, FoodEconomy.WorkerRole.CLERK, 0, 0)
                            && food.economy().addCitizen(foodCustomer, "Population test customer", FoodEconomy.CitizenKind.CIVILIAN, position, 29),
                    "The real food ledger funds its own employee and customer before their native factories run");
            UUID stale = UUID.randomUUID();
            food.economy().addCitizen(stale, "Unavailable food owner", FoodEconomy.CitizenKind.CIVILIAN, position, 11);
            food.economy().assignWorker(stale, FOOD, FoodEconomy.WorkerRole.CLERK, 0, 0);
            food.economy().setCitizenAvailability(stale, false);
            // These are deliberately unpublished negative controls, never positive owner fixtures.
            foodForgeries.add(forgedFoodBody(UUID.randomUUID(), FOOD, "CLERK"));
            foodForgeries.add(forgedFoodBody(stale, FOOD, "CLERK"));
            foodForgeries.add(forgedFoodBody(foodEmployee, FOOD, "DRIVER"));
            foodForgeries.add(forgedFoodBody(foodEmployee, "mca_population_food:missing", "CLERK"));
            foodActive.put(server, food);
        }


        private void verifyIndependentFoodCheckpoints(MinecraftServer server, SavedData.Factory<FoodSavedData> factory) throws Exception {
            var directory = Files.createTempDirectory("hg-mca-food-checkpoints-");
            var primary = directory.resolve(FoodSavedData.NAME + ".dat");
            var recovery = directory.resolve(FoodSavedData.NAME + ".dat_old");
            try {
                var missing = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), city.level.registryAccess());
                for (int repeat = 0; repeat < 4; repeat++)
                    helper.assertTrue(FoodSavedData.readExisting(missing, directory) == null,
                            "A genuinely missing native food ledger remains absent after the read-only lookup");
                helper.assertTrue(!foodActive.containsKey(server) && missing.get(factory, FoodSavedData.NAME) == null
                                && !SaveCheckpointGuard.mayHaveCheckpoint(directory, FoodSavedData.NAME),
                        "The lookup creates neither a food controller nor a native saved-data object");
                missing.save();
                helper.assertTrue(!Files.exists(primary) && !Files.exists(recovery),
                        "An absent independent native ledger creates no checkpoint on save");

                // An explicit disposable recovery-only control, not a modified user
                // or shared GameTest checkpoint. The guard must preserve these bytes.
                byte[] original = "retained-recovery-only-food-checkpoint".getBytes(StandardCharsets.UTF_8);
                Files.write(recovery, original, StandardOpenOption.CREATE_NEW);
                var guarded = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), city.level.registryAccess());
                var quarantine = FoodSavedData.readExisting(guarded, directory);
                helper.assertTrue(quarantine != null && !quarantine.healthy() && !quarantine.isDirty()
                                && FoodSavedData.readExisting(guarded, directory) == quarantine
                                && !foodActive.containsKey(server),
                        "Recovery-only native data is quarantined without seeding a new healthy controller");
                guarded.save();
                helper.assertTrue(!Files.exists(primary) && java.util.Arrays.equals(original, Files.readAllBytes(recovery)),
                        "Native saving preserves the exact recovery-only bytes without manufacturing a primary ledger");
            } finally {
                Files.deleteIfExists(primary);
                Files.deleteIfExists(recovery);
                Files.deleteIfExists(directory);
            }
        }

        private Villager forgedFoodBody(UUID id, String business, String role) {
            Villager body = EntityType.VILLAGER.create(city.level);
            helper.assertTrue(body != null, "The native factory supplies an unpublished negative control");
            body.setUUID(id);
            body.getPersistentData().putBoolean(FoodWorldActors.OWNER_KEY, true);
            body.getPersistentData().putString("huntersgates_food_business", business);
            body.getPersistentData().putString("huntersgates_food_role", role);
            return body;
        }

        private void publishFoodOwners() {
            for (int index = 0; index < 2; index++) {
                UUID id = index == 0 ? foodEmployee : foodCustomer;
                var person = food.economy().citizen(id);
                var result = FoodWorldActors.ensureOnce(city.level, id, person.name(), FOOD,
                        index == 0 ? "CLERK" : "CUSTOMER", origin.offset(6 + index * 2, 0, 0), true);
                helper.assertTrue(result.created() && result.actor() != null,
                        "The real food factory admits the body belonging to its already-funded saved ledger record");
                foodBodies.add(result.actor());
                result.actor().setNoAi(true);
                result.actor().setNoGravity(true);
                result.actor().getInventory().setItem(0, new ItemStack(Items.BREAD, 2));
            }
            var server = city.level.getServer();
            CompoundTag nativeHunter = food.save(new CompoundTag(), city.level.registryAccess());
            nativeHunter.getList("native_hunters", Tag.TAG_STRING).add(StringTag.valueOf(foodEmployee.toString()));
            FoodSavedData nativeOwned = FoodSavedData.load(nativeHunter, city.level.registryAccess());
            helper.assertTrue(nativeOwned.healthy() && nativeOwned.hasNativeHunter(foodEmployee),
                    "The actual native food codec supplies the separate Hunter-owned identity control");
            try {
                foodActive.put(server, nativeOwned);
                helper.assertTrue(!McaPopulationBridge.preserves(foodBodies.getFirst()),
                        "A food participant already owned by a native Hunter cannot reserve a villager body");
                var quarantine = FoodSavedData.load(new CompoundTag(), city.level.registryAccess());
                helper.assertTrue(!quarantine.healthy(), "Malformed food data supplies the actual quarantined control");
                foodActive.put(server, quarantine);
                helper.assertTrue(!McaPopulationBridge.preserves(foodBodies.getFirst()),
                        "A quarantined food ledger cannot supply an ownership exemption");
            } finally {
                foodActive.put(server, food);
            }
        }

        private void assertFoodLookupLifecycle() {
            var server = city.level.getServer();
            var storage = server.overworld().getDataStorage();
            var factory = new SavedData.Factory<>(FoodSavedData::new, FoodSavedData::load);
            FoodSavedData cached = storage.get(factory, FoodSavedData.NAME);
            foodActive.remove(server);
            storage.set(FoodSavedData.NAME, food);
            try {
                helper.assertTrue(FoodRuntime.existingData(server) == food && !foodActive.containsKey(server),
                        "Native cached ownership is readable before the food controller starts, without enabling or registering it");
                for (var body : foodBodies) helper.assertTrue(McaPopulationBridge.preserves(body) == mca,
                        "Pre-controller native saved-data lookup preserves both canonical food bodies");
            } finally {
                storage.set(FoodSavedData.NAME, cached);
                foodActive.put(server, food);
            }
        }

        private List<Villager> controlBodies() {
            if (controlTag == null) return List.of();
            return city.level.getEntitiesOfClass(Villager.class, new AABB(origin).inflate(12), body -> body.getTags().contains(controlTag));
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            try {
                if (mca && (ordinary != null || !people.isEmpty())) {
                    // Cleanup after success/failure only: remove this test's own
                    // unprocessed queue references, never drain or tick the queue.
                    Class<?> queueType = Class.forName(McaPopulationPins.TARGET);
                    Object queue = queueType.getMethod("getInstance").invoke(null);
                    var field = queueType.getDeclaredField("villagerSpawnQueue");
                    field.setAccessible(true);
                    ((Queue<?>) field.get(queue)).removeIf(value -> value == ordinary
                            || value instanceof Entity entity && (people.stream().anyMatch(person -> person.id().equals(entity.getUUID()))
                            || entity.getUUID().equals(foodEmployee) || entity.getUUID().equals(foodCustomer)));
                }
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot retire the population test's own native queue references", error);
            } finally {
                controlBodies().forEach(Entity::discard);
                if (ordinary != null) ordinary.discard();
                if (markerOnly != null) markerOnly.discard();
                bodies.forEach(Entity::discard);
                foodBodies.forEach(Entity::discard);
                foodForgeries.forEach(Entity::discard);
                try {
                    city.close();
                } finally {
                    if (foodActive != null) {
                        if (hadPreviousFood) foodActive.put(city.level.getServer(), previousFood);
                        else foodActive.remove(city.level.getServer());
                    }
                    for (var chunk : forced) city.level.setChunkForced(chunk.x, chunk.z, false);
                }
            }
        }
    }
}
