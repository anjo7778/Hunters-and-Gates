package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.equipment.NativeStationWorkPlan;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.IndustrialKnowledge;
import com.huntersandgates.society.commerce.WorkshopAccess;
import com.huntersandgates.society.commerce.WorkshopScheduler;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.mixin.CityEntitySectionsAccessor;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.Visibility;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Real scheduler qualification in a controlled, loaded, authoritative city bay. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorkshopSchedulerGameTests {
    private static final String ENABLE = "huntersgates.experimentalNativeWorkshops";
    private static final ResourceLocation RECIPE = ResourceLocation.parse("huntersgates:forgeworks/shaping/argentite_sword_blade");
    private static final long SEED = 606;

    @GameTest(template = "empty", batch = "equipment_workshop_autonomy", timeoutTicks = 2400)
    public static void autonomousCityWorkshopCompletesPaidStockThroughRealNativeTicks(GameTestHelper helper) throws Exception {
        if (!ModList.get().isLoaded("slrforge")) { helper.succeed(); return; }
        var fixture = new Fixture(helper);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { fixture.close(); }
        });
        helper.onEachTick(() -> {
            if (fixture.closed) return;
            try {
                fixture.observe();
            } catch (Exception | Error failure) {
                fixture.close();
                if (failure instanceof RuntimeException runtime) throw runtime;
                if (failure instanceof Error error) throw error;
                throw new IllegalStateException("Autonomous native workshop observation failed", failure);
            }
        });
    }

    // Shared only with the dedicated-server interruption fixture. Normal
    // GameTests still restore their original world through close().
    static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final MinecraftServer server;
        final HunterSocietySavedData data;
        final SocietyServicesCarrier carrier;
        final SocietyServicesState previousServices;
        final Tag previousQuarantine;
        final CountrySavedData previousCountry;
        final Map<MinecraftServer, CountrySavedData> countryCache;
        final Map<ServerLevel, InfrastructureSavedData> infrastructureCache;
        final InfrastructureSavedData previousInfrastructure;
        final Map<MinecraftServer, Object> queues;
        final Object previousQueue;
        final Map<MinecraftServer, Object> presentations;
        final Object previousPresentation;
        final String previousProperty;
        final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();
        final Map<LevelChunk, Optional<String>> originalProof = new LinkedHashMap<>();
        final Set<ChunkPos> forcedChunks = new LinkedHashSet<>();
        final List<CommerceState.Lot> originals = new ArrayList<>();
        final Map<String, ItemStack> originalStacks = new LinkedHashMap<>();
        final NativeStationWorkPlan.Stage stage;
        final IndustrialKnowledge.Key production;
        final long countrySeed;
        CommerceState commerce;
        SocietyHunterProfile smith;
        HunterEntity actor;
        TestHunters seller;
        BlockPos station, pylon;
        ChunkPos workerChunk;
        Visibility originalVisibility;
        BlockEntity observedAnvil, observedPylon;
        AbstractContainerMenu readOnlyMenu;
        long started, completedAt = -1, walletAfterPurchase;
        UUID job;
        int peakMana, peakProgress;
        boolean enabled, sawFuel, sawReservation, sawLoaded, sawCaptured, sawHeld, closed;

        Fixture(GameTestHelper helper) throws Exception { this(helper, SEED); }

        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper, long countrySeed) throws Exception {
            this.helper = helper;
            this.countrySeed = countrySeed;
            level = helper.getLevel(); server = level.getServer();
            NpcGuildBootstrap.ensureNpcGuildsNow(server);
            data = SocietyServices.nativeData(server);
            for (int attempt = 0; attempt < 366 && !data.isWorldAgeInitialized(); attempt++)
                HunterSocietySimulation.tick(server);
            helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                    "The real native population and clock are initialized before ordinary service ticks");
            carrier = (SocietyServicesCarrier) (Object) data;
            previousServices = carrier.hg$getServices(); previousQuarantine = carrier.hg$getQuarantinedServices();
            countryCache = (Map<MinecraftServer, CountrySavedData>) map(CountryServer.class, "ACTIVE");
            previousCountry = CountryServer.data(server);
            infrastructureCache = (Map<ServerLevel, InfrastructureSavedData>) map(InfrastructureServer.class, "ACTIVE");
            previousInfrastructure = infrastructureCache.get(level);
            queues = (Map<MinecraftServer, Object>) map(WorkshopScheduler.class, "QUEUES");
            previousQueue = queues.remove(server);
            presentations = (Map<MinecraftServer, Object>) map(
                    com.huntersandgates.society.commerce.WorkshopPresentation.class, "ACTIVE");
            previousPresentation = presentations.remove(server);
            previousProperty = System.getProperty(ENABLE);
            stage = NativeStationWorkPlan.requirements(RECIPE).orElseThrow();
            production = new IndustrialKnowledge.Key(countrySeed, 0, stage.recipe(), stage.output());
            System.setProperty(ENABLE, "false");
            try {
                prepare();
            } catch (Exception | Error failure) {
                close(); throw failure;
            }
        }

        private void prepare() throws Exception {
            carrier.hg$setServices(new SocietyServicesState()); carrier.hg$setQuarantinedServices(null);
            var services = SocietyServices.state(server); commerce = services.commerce();
            services.life().settings(false, true);
            long cycle = data.getSimulationCycle();
            var countries = new CountryState(countrySeed, new CountryConfig(2, 8192, 1));
            countryCache.put(server, new CountrySavedData(countries));
            smith = new SocietyHunterProfile(UUID.randomUUID(), null, "Autonomous workshop specialist", "E", "Fighter");
            smith.level = 1; smith.potential = 50; smith.awakeningPower = 100; smith.powerCeiling = 500;
            smith.marketGold = 1000; smith.professionalReputation = 100; smith.markIndependent();
            HunterProgressionRules.recalculatePower(smith); data.putHunterProfile(smith);
            services.life().enroll(smith.hunterId, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE,
                    "Learn", false, 25, false, cycle, 0, 0);
            services.life().observe(smith.hunterId, cycle, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
            helper.assertTrue(LifeService.changeCareer(server, smith.hunterId, LifeState.Career.BLACKSMITH),
                    "The real native specialist owns the existing professional career");
            var capital = countries.country(0).cities().getFirst();
            countries.enroll(smith.hunterId, false, "Test", capital.x(), capital.z(), true, null, cycle);

            int x = 700_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(), 1000) * 512;
            int z = 700_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(), 1000) * 512;
            int y = 80;
            var footprint = new InfrastructurePlan.Footprint(x, z, x + 31, z + 31);
            var facility = new InfrastructurePlan.Facility("f/0/0/workshop/0", new SiteKey(0, 0), FacilityKind.WORKSHOP,
                    footprint, y, Direction.NORTH, InfrastructurePlan.TEMPLATE_POLICY,
                    InfrastructurePlan.rooms(FacilityKind.WORKSHOP, footprint, y));
            var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class,
                    List.class, List.class, List.class);
            constructor.setAccessible(true);
            var plan = (InfrastructurePlan) constructor.newInstance(7L, "a".repeat(64), "b".repeat(64),
                    List.of(facility), List.of(), List.of());
            var completion = InfrastructureSavedData.create(plan);
            infrastructureCache.put(level, completion);
            services.cityLife().bind(plan.fingerprint());
            helper.assertTrue(services.cityLife().registerFacility(facility.id(), "WORKSHOP", 0, 0, facility.address()),
                    "The existing city owner registers the original public workshop deed");
            // Explicit fixture chunk tickets keep actual entity and block ticks running;
            // the production scheduler must never create its own chunk tickets.
            for (int cx = x >> 4; cx <= (x + 31) >> 4; cx++) for (int cz = z >> 4; cz <= (z + 31) >> 4; cz++) {
                var pos = new ChunkPos(cx, cz);
                if (!level.getForcedChunks().contains(pos.toLong())) {
                    level.setChunkForced(cx, cz, true); forcedChunks.add(pos);
                }
                var chunk = level.getChunk(cx, cz);
                originalProof.put(chunk, chunk.hasData(InfrastructureServer.CHUNK_PROOF)
                        ? Optional.of(chunk.getData(InfrastructureServer.CHUNK_PROOF)) : Optional.empty());
                chunk.setData(InfrastructureServer.CHUNK_PROOF, plan.fingerprint());
                completion.markComplete(cx, cz);
            }
            station = new BlockPos(x + 20, y + 1, z + 26); pylon = station.east();
            var approach = station.north(2);
            for (int bx = x + 17; bx <= x + 24; bx++) for (int bz = z + 22; bz <= z + 29; bz++)
                for (int by = y; by <= y + 4; by++) {
                    var pos = new BlockPos(bx, by, bz);
                    var expected = ModernFacilityTemplates.block(facility, bx, by, bz);
                    helper.assertTrue(level.getBlockEntity(pos) == null && expected != null && !expected.hasBlockEntity(),
                            "Fixture uses the original clear city template, without replacing another controller");
                    originalBlocks.put(pos, level.getBlockState(pos)); level.setBlock(pos, expected, 3);
                }
            workerChunk = new ChunkPos(approach);
            originalVisibility = Visibility.fromFullChunkStatus(level.getChunk(workerChunk.x, workerChunk.z).getFullStatus());
            ((CityEntitySectionsAccessor) (Object) level).hg$entitySections().updateChunkStatus(workerChunk, Visibility.TICKING);
            actor = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);
            helper.assertTrue(actor != null, "The real native Hunter body exists");
            actor.setPos(approach.getX() + .5, approach.getY(), approach.getZ() + .5);
            actor.setNoGravity(true); actor.setNoAi(false);
            HunterPresenceManager.syncIdentity(smith, actor, level.getGameTime());
            helper.assertTrue(level.addFreshEntity(actor), "The actual native specialist joins the loaded city bay");
            smith.presenceEntityId = actor.getUUID(); smith.presenceAnchored = true; smith.presenceAmbient = false;
            smith.presenceGroupId = UUID.randomUUID(); smith.presenceExpiresTick = 0;
            smith.presenceX = actor.getX(); smith.presenceY = actor.getY(); smith.presenceZ = actor.getZ();
            smith.presenceLastSeenTick = level.getGameTime();
            helper.assertTrue(level.getEntity(smith.presenceEntityId) == actor, "Native UUID lookup resolves the original worker");

            seller = TestHunters.unawakened(helper);
            seller.state().golds = 500;
            seller.player.setNoGravity(true);
            seller.player.setPos(approach.getX() + 2.5, approach.getY(), approach.getZ() + .5);
            level.addNewPlayer(seller.player);
            countries.enroll(seller.player.getUUID(), true, "Paid original supplier", capital.x(), capital.z(), true, null, cycle);
            // Fixture preparation buys real original stock through the same guarded
            // paid-supply escrow boundary as the daily NPC decision. It deliberately
            // does not advance a synthetic Society cycle or claim daily procurement
            // scheduling: all stock is owned at the actual current native cycle.
            var offerType = Class.forName("com.huntersandgates.society.commerce.WorkshopSupplySelection$Offer");
            var offerConstructor = offerType.getDeclaredConstructor(UUID.class, String.class, int.class, long.class, boolean.class);
            offerConstructor.setAccessible(true);
            var purchase = CommerceService.class.getDeclaredMethod("purchaseWorkshopSupplyResult", MinecraftServer.class,
                    HunterSocietySavedData.class, CommerceState.class, SocietyHunterProfile.class, offerType, ItemStack.class, long.class);
            purchase.setAccessible(true);
            for (var item : List.of(NativeForgePowerGameTests.stack(helper, "huntersgates:argentite_ingot").copyWithCount(3),
                    NativeForgePowerGameTests.stack(helper, stage.pattern()),
                    NativeForgePowerGameTests.stack(helper, "sololeveling:mana_crystal_s"))) {
                String itemId = BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
                originalStacks.put(itemId, item.copy());
                seller.player.setItemInHand(InteractionHand.MAIN_HAND, item.copy());
                var listing = CommerceService.openFixedPrice(seller.player, data, commerce, 1, 1);
                helper.assertTrue(listing.ok() && seller.player.getMainHandItem().isEmpty(),
                        "Each original material, reusable pattern and crystal enters real seller escrow: " + listing.message());
                var offer = offerConstructor.newInstance(listing.id(), itemId, item.getCount(), 1L, true);
                var bought = (CommerceService.Result) purchase.invoke(null, server, data, commerce, smith, offer, item, cycle);
                helper.assertTrue(bought.ok(), "The guarded native supply boundary transfers one paid original: " + bought.message());
                originals.add(commerce.lot(listing.id()));
            }
            for (var lot : originals) helper.assertTrue(lot.status == CommerceState.LotStatus.STORED && lot.stockCountry == 0
                            && lot.owner.equals(CommerceState.Owner.hunter(smith.hunterId)) && lot.ownedSinceCycle == cycle,
                    "Paid original stock arrives in this specialist's existing regional warehouse");
            helper.assertTrue(CommerceService.claimProceeds(seller.player, data, commerce).ok() && smith.marketGold == 997
                            && PlayerGuildFunds.balance(seller.player) == 503 && commerce.payments().isEmpty(),
                    "All three exact native purchases conserve the initial 1500 gold");
            walletAfterPurchase = smith.marketGold;
            data.setDirty(); level.getDataStorage().save();
            helper.assertTrue(!data.isDirty() && !WorkshopScheduler.enabled() && level.getBlockState(station).isAir()
                            && level.getBlockState(pylon).isAir() && commerce.productionEvidence(production).isEmpty(),
                    "No machine, energy or output is seeded by fixture setup; the native save exists before scheduling");
            started = level.getGameTime();
        }

        void observe() throws Exception {
            long elapsed = level.getGameTime() - started;
            helper.assertTrue(SocietyServices.state(server).commerce() == commerce && actor.isAlive() && !actor.isRemoved()
                            && level.getEntity(actor.getUUID()) == actor && actor.getUUID().equals(smith.presenceEntityId),
                    "Ordinary native reconciliation retains the same authoritative worker and commerce owner");
            if (!enabled) {
                helper.assertTrue(!WorkshopScheduler.enabled() && level.getBlockState(station).isAir()
                                && level.getBlockState(pylon).isAir() && commerce.productionEvidence(production).isEmpty()
                                && smith.marketGold == walletAfterPurchase && PlayerGuildFunds.balance(seller.player) == 503
                                && smith.xp == 0 && commerce.payments().isEmpty() && commerce.lots().size() == 3,
                        "Sixty real ticks with the explicit opt-out perform no autonomous work, debit or refund");
                for (var lot : originals) {
                    var actual = ItemStack.parseOptional(level.registryAccess(), lot.stack);
                    var expected = originalStacks.get(BuiltInRegistries.ITEM.getKey(actual.getItem()).toString());
                    helper.assertTrue(commerce.lot(lot.id) == lot && lot.status == CommerceState.LotStatus.STORED
                                    && expected != null && ItemStack.matches(actual, expected),
                            "Explicit opt-out preserves every exact paid original input without reservation or consumption");
                }
                if (elapsed >= 60) {
                    System.clearProperty(ENABLE);
                    helper.assertTrue(WorkshopScheduler.enabled(), "Both native owners enable ordinary workshops without a JVM opt-in");
                    enabled = true;
                }
                return;
            }
            helper.assertTrue(System.getProperty(ENABLE) == null && WorkshopScheduler.enabled(),
                    "The active manufacture uses the production default throughout ordinary native ticks");
            // Observation only: production EntityTickEvent and ServerTickEvent subscribers
            // own offer/tick, and the registered native block entity owns all fuel/crafting.
            var snapshot = commerce.toTag();
            var fuels = snapshot.getList("workshop_fuel", Tag.TAG_COMPOUND);
            var jobs = snapshot.getList("workshop_jobs", Tag.TAG_COMPOUND);
            var transfers = snapshot.getList("workshop_transfers", Tag.TAG_COMPOUND);
            sawFuel |= !fuels.isEmpty();
            if (!jobs.isEmpty()) {
                var current = jobs.getCompound(0);
                helper.assertTrue(current.getUUID("hunter").equals(smith.hunterId)
                                && current.getUUID("presence").equals(actor.getUUID())
                                && current.getString("recipe").equals(stage.recipe()),
                        "Only fresh actual city/deed/worker admission creates the expected native reservation");
                if (job == null) job = current.getUUID("id");
                else helper.assertTrue(job.equals(current.getUUID("id")), "The sole original reservation is never replaced");
                sawReservation = true;
            }
            for (var value : transfers) {
                String phase = ((CompoundTag) value).getString("phase");
                sawLoaded |= phase.equals("LOADED"); sawCaptured |= phase.equals("CAPTURED");
                helper.assertTrue(!phase.equals("QUARANTINED"), "The qualified native transaction needs no guessed recovery");
            }
            sawHeld |= !snapshot.getList("workshop_closed", Tag.TAG_COMPOUND).isEmpty();
            var anvil = level.getBlockEntity(station); var power = level.getBlockEntity(pylon);
            if (anvil != null && power != null) {
                if (observedAnvil == null) {
                    observedAnvil = anvil; observedPylon = power;
                    helper.assertTrue(NativeForgePowerGameTests.integer(power, "storedMana") == 0,
                            "Actual scheduler city furnishing supplies no free mana");
                    readOnlyMenu = NativeForgePowerGameTests.menu(helper, seller.player, station, 77);
                }
                helper.assertTrue(anvil == observedAnvil && power == observedPylon,
                        "The same original native controllers survive the entire autonomous operation");
                peakMana = Math.max(peakMana, NativeForgePowerGameTests.integer(power, "storedMana"));
                peakProgress = Math.max(peakProgress, NativeForgePowerGameTests.integer(readOnlyMenu, "progress"));
            }
            boolean complete = job != null && commerce.lot(job) != null
                    && commerce.lot(job).status == CommerceState.LotStatus.STORED
                    && commerce.productionEvidence(production).isPresent()
                    && List.of("workshop_jobs", "workshop_transfers", "workshop_captures", "workshop_closed", "workshop_fuel")
                            .stream().noneMatch(snapshot::contains);
            if (complete) {
                if (completedAt < 0) { verifyCompleted(); completedAt = level.getGameTime(); }
                if (level.getGameTime() - completedAt >= 120) {
                    verifyCompleted(); verifyNativeSave(); close(); helper.succeed(); return;
                }
            }
            helper.assertTrue(elapsed < 2200, "Autonomous native tick deadline: fuel=" + sawFuel + ", reserved="
                    + sawReservation + ", loaded=" + sawLoaded + ", captured=" + sawCaptured + ", held=" + sawHeld
                    + ", mana=" + peakMana + ", progress=" + peakProgress + ", actor=" + actor.blockPosition()
                    + ", station=" + station + ", custody=" + snapshot.getList("workshop_transfers", Tag.TAG_COMPOUND));
        }

        private void verifyCompleted() throws Exception {
            helper.assertTrue(sawFuel && sawReservation && sawLoaded && sawCaptured && sawHeld && peakProgress > 0,
                    "Real production ticks traversed fuel, reservation, native timed work, extraction receipt and settlement hold");
            helper.assertTrue(peakMana >= stage.mana() && NativeForgePowerGameTests.integer(observedPylon, "storedMana")
                            == peakMana - stage.mana(),
                    "One actual paid crystal supplies the native charge and the donor spends exactly the recipe mana");
            var output = commerce.lot(job);
            helper.assertTrue(output.owner.equals(CommerceState.Owner.hunter(smith.hunterId)) && output.stockCountry == 0
                            && output.status == CommerceState.LotStatus.STORED && output.stack.getInt("count") == 1
                            && ItemStack.parseOptional(level.registryAccess(), output.stack)
                                    .is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(stage.output())))
                            && commerce.productionEvidence(production).orElseThrow().completedOrders() == 1,
                    "Only the actual captured native product becomes one tradeable owned lot and one production receipt");
            var material = ItemStack.parseOptional(level.registryAccess(), originals.get(0).stack);
            var pattern = ItemStack.parseOptional(level.registryAccess(), originals.get(1).stack);
            helper.assertTrue(material.getCount() == 1 && ItemStack.isSameItemSameComponents(material,
                            originalStacks.get("huntersgates:argentite_ingot"))
                            && ItemStack.matches(pattern, originalStacks.get(stage.pattern()))
                            && originals.get(0).status == CommerceState.LotStatus.STORED
                            && originals.get(1).status == CommerceState.LotStatus.STORED
                            && commerce.lot(originals.get(0).id) == originals.get(0)
                            && commerce.lot(originals.get(1).id) == originals.get(1)
                            && commerce.lot(originals.get(2).id) == null && commerce.lots().size() == 3,
                    "Two original ingots and one crystal are consumed; exact surplus and reusable pattern survive once");
            helper.assertTrue(smith.marketGold == walletAfterPurchase && PlayerGuildFunds.balance(seller.player) == 503
                            && smith.xp == 0 && commerce.payments().isEmpty(),
                    "Autonomous work creates no currency, salary, fee refund or combat XP");
            for (var controller : List.of(observedAnvil, observedPylon)) {
                var inventory = NativeForgePowerGameTests.stationInventory(controller);
                for (int slot = 0; slot < inventory.getSlots(); slot++) helper.assertTrue(inventory.getStackInSlot(slot).isEmpty(),
                        "The actual native machine is empty before its site becomes available");
            }
            helper.assertTrue(!WorkshopAccess.denies(level, station, false) && !WorkshopAccess.denies(level, pylon, false)
                            && WorkshopScheduler.mayTransferCityWorkshop(server, "f/0/0/workshop/0"),
                    "Verified native reopening clears only matching custody and restores the original idle city site");
        }

        private void verifyNativeSave() throws Exception {
            data.setDirty(); level.getDataStorage().save();
            var storage = (WorkshopDataStorageAccessor) (Object) level.getDataStorage();
            var names = storage.huntersgates$cachedData().entrySet().stream()
                    .filter(entry -> entry.getValue() == data).map(Map.Entry::getKey).toList();
            helper.assertTrue(names.size() == 1 && !data.isDirty(), "One real native Society file owns the completed transaction");
            var disk = NbtIo.readCompressed(storage.huntersgates$dataFile(names.getFirst()).toPath(),
                    NbtAccounter.create(768L * 1024 * 1024));
            helper.assertTrue(disk.getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY)
                            .getCompound("commerce").equals(commerce.toTag()),
                    "The final actual native file contains the exact released original stock and single production receipt");
            var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
            load.setAccessible(true);
            var restored = (HunterSocietySavedData) load.invoke(null, disk.getCompound("data"), level.registryAccess());
            var recovered = ((SocietyServicesCarrier) (Object) restored).hg$getServices().commerce();
            helper.assertTrue(recovered.toTag().equals(commerce.toTag())
                            && restored.getHunterProfile(smith.hunterId).marketGold == walletAfterPurchase,
                    "Native deserialize preserves custody, remaining input, actual product, proof and original wallet together");
        }

        @Override public void close() {
            if (closed) return; closed = true;
            if (previousProperty == null) System.clearProperty(ENABLE); else System.setProperty(ENABLE, previousProperty);
            if (actor != null) actor.discard();
            if (seller != null) {
                if (level.players().contains(seller.player)) level.removePlayerImmediately(seller.player, Entity.RemovalReason.DISCARDED);
                seller.close();
            }
            if (smith != null) data.allHunterProfiles().remove(smith);
            if (workerChunk != null && originalVisibility != null)
                ((CityEntitySectionsAccessor) (Object) level).hg$entitySections().updateChunkStatus(workerChunk, originalVisibility);
            for (var entry : originalBlocks.entrySet()) {
                if (level.getBlockEntity(entry.getKey()) != null) level.removeBlockEntity(entry.getKey());
                level.setBlock(entry.getKey(), entry.getValue(), 3);
            }
            for (var entry : originalProof.entrySet()) {
                if (entry.getValue().isPresent()) entry.getKey().setData(InfrastructureServer.CHUNK_PROOF, entry.getValue().get());
                else entry.getKey().removeData(InfrastructureServer.CHUNK_PROOF);
                entry.getKey().setUnsaved(true);
            }
            for (var chunk : forcedChunks) level.setChunkForced(chunk.x, chunk.z, false);
            if (previousInfrastructure == null) infrastructureCache.remove(level); else infrastructureCache.put(level, previousInfrastructure);
            countryCache.put(server, previousCountry);
            carrier.hg$setServices(previousServices); carrier.hg$setQuarantinedServices(previousQuarantine);
            if (previousQueue == null) queues.remove(server); else queues.put(server, previousQueue);
            if (previousPresentation == null) presentations.remove(server); else presentations.put(server, previousPresentation);
            data.setDirty(); level.getDataStorage().save();
        }
    }

    private static Map<?, ?> map(Class<?> owner, String name) throws Exception {
        var field = owner.getDeclaredField(name); field.setAccessible(true); return (Map<?, ?>) field.get(null);
    }
    private NativeSocietyWorkshopSchedulerGameTests() {}
}
