package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored finite inputs: six original templates and their admitted original
 * road, one 393-item native supplier inventory, three funded test customers,
 * and one existing engineer published once. All later custody, movement,
 * placement, payment, registration and sales belong to production owners.
 * This component does not certify upstream generation, resource production,
 * regional expansion or save/restart recovery. Its unique batch owns globals. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentJourneyGameTests {
    private static final int NATIVE_CYCLE_TICKS = 24_000, BUILD_TICKS = 23_999;
    private static final int EXPECTED_STEPS = 393, EXPECTED_CELLS = 396, EXPECTED_PICKUPS = 82;
    private static final long EXPECTED_COMMITMENT = 5_393;
    private NativeSocietyDevelopmentJourneyGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_full_shop_development",
            timeoutTicks = NativeFixtureReadiness.SETUP_TICK_BACKSTOP + NATIVE_CYCLE_TICKS + BUILD_TICKS + 2)
    public static void originalEngineerBuildsAndOpensEntireShopFromRealDemandAndFiniteStock(GameTestHelper helper) throws Exception {
        new Journey(helper).start();
    }

    private static final class Journey implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture society;
        final ServerLevel level;
        final CityLifeState state;
        final Set<Long> chunks = new TreeSet<>(), forced = new TreeSet<>();
        final List<TestHunters> viewers = new ArrayList<>();
        final List<Map<String, Object>> trace = new ArrayList<>();
        final ArrayDeque<Map<String, Object>> movementTail = new ArrayDeque<>();
        final Map<String, Integer> initialMaterials = materials();
        final Map<UUID, Long> observedHunterWallets = new TreeMap<>();
        final long preparationStarted = System.nanoTime();
        InfrastructurePlan plan;
        InfrastructureSavedData infrastructure;
        RoadConstructionPlan road;
        RoadVehicleRoute.Path path;
        InfrastructurePlan.Facility source, civic, target, supermarket, restaurant;
        List<DevelopmentBlueprint.Step> steps;
        CityLifeState.Civilian worker;
        CityLifeState.Business company;
        CityLifeState.DevelopmentProject project;
        BarrelBlockEntity sourceStock;
        TestHunters supermarketCustomer, restaurantCustomer, customer;
        Map<ServerLevel, Object> activeRoads;
        Object previousRoads;
        Villager body;
        Vec3 previousPosition, initialPosition;
        long demandCycle = -1, cycleWaitStarted = -1, started = -1, buildCycle = -1, lastPlacement = -1;
        int observedCursor, pickups, previousCargo;
        String previousCargoItem = "";
        UUID precedingWorker;
        double walked, largestStep;
        long beforeDemandGold, beforeDemandInflow, beforeDemandOutflow, beforeDemandPublic, beforeDemandStockValue, demandSettlement;
        long baselineGold, baselinePublic, baselineInflow, baselineOutflow, baselineSupplierValue, baselineStockValue, baselineWages, baselineSupplierSales;
        long verifiedWorkshopSales, verifiedWorkshopCost;
        final Map<String, Integer> soldWorkshopGoods = new TreeMap<>();
        final Set<UUID> knownLots = new HashSet<>();
        Map<UUID, Long> precedingBuyerAccounts = Map.of();
        Map<CityLifeState.Good, Integer> precedingGoods = Map.of();
        long precedingSourceSales, precedingRestockCycle;
        final List<Map<String, Object>> workshopReceipts = new ArrayList<>();
        MoneyBoundary baselineMoney, observedMoney;
        TransportFlow baselineWorkerFlow;
        boolean closed, passed, roadsInstalled, demandCreated;
        String lastStage = "preparation";

        Journey(GameTestHelper helper) throws Exception {
            this.helper = helper;
            society = new NativeSocietyCityLifeGameTests.Fixture(helper, false);
            level = society.level; state = society.state;
            try {
                state.density(0); createPlans(); buildOriginalGeometry();
                state.bind(plan.fingerprint());
                for (var facility : plan.facilities()) {
                    if (facility.municipalDevelopmentLot()) continue;
                    helper.assertTrue(InfrastructureServer.isReady(level, facility.id()),
                            "Original completed facilities have physical template cells before readiness and registration");
                    helper.assertTrue(state.registerFacility(facility.id(), facility.kind().name(), facility.countryId(), facility.cityId(), facility.address()),
                            "Existing property and business owners register each completed fixture facility once");
                }
                steps = DevelopmentBlueprint.steps(target);
                helper.assertTrue(steps.size() == EXPECTED_STEPS && steps.stream().mapToInt(s -> s.cells().size()).sum() == EXPECTED_CELLS
                        && 5_000L + steps.size() == EXPECTED_COMMITMENT
                        && blueprintMaterials().equals(initialMaterials),
                        "The original east-facing shop has exactly 393 paid item steps, 396 cells and the declared 16-material manifest");
                helper.assertTrue(infrastructure.landReady(target.id()) && !InfrastructureServer.isReady(level, target.id())
                        && state.property(target.id()) == null && state.business(target.id()) == null && state.development() == null
                        && InfrastructureGeneration.developmentClear(level, target, steps, 0),
                        "Only original reserved land is ready; the shop begins with no project, paid prefix, business or saleable superstructure");
                for (var person : state.civilians()) field(person, "routine", CityLifeState.Routine.SHELTERED);
                worker = state.civilians().stream().filter(c -> c.job() != CityLifeState.Job.STUDENT
                        && c.job() != CityLifeState.Job.RETIRED && c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(), source.id()) && worker.gold() == 200,
                        "The existing household supplies one original engineer with its unchanged 200-gold balance");
                field(worker, "location", source.id());
                company = state.business(source.id());
                sourceStock = (BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(sourceStock != null, "The original workshop has its actual native supplier barrel");
                sourceStock.clearContent();
                int slot = 0;
                for (var entry : initialMaterials.entrySet()) {
                    Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.getKey()));
                    for (int remaining = entry.getValue(); remaining > 0; remaining -= 64)
                        sourceStock.setItem(slot++, new ItemStack(item, Math.min(64, remaining)));
                }
                sourceStock.setChanged();
                helper.assertTrue(slot == 19 && sourceMaterials().equals(initialMaterials),
                        "All 393 finite input items occupy exactly 19 original native barrel slots; later code never replenishes them");
                supermarketCustomer = addViewer(supermarket.entrance().offset(-3, 0, 0));
                restaurantCustomer = addViewer(restaurant.entrance().offset(-3, 0, 0));
                customer = addViewer(target.entrance().offset(0, 0, -4));
                for (var viewer : viewers) viewer.state().golds = 100;
                capture("prepared_finite_inputs");
            } catch (Exception | Error failure) { close(); throw failure; }
        }

        private void createPlans() throws ReflectiveOperationException {
            int x = 1_800_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(), 128) * 1_024;
            int z = 1_800_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(), 128) * 1_024;
            var countries = List.of(new Country(0, "Full shop fixture", "Council", "Association",
                    new Bounds(x - 1_024, z - 1_024, x + 1_024, z + 1_024),
                    List.of(new City(0, "Declared component street", x + 8, z + 8, 64, true)), Policy.defaults()));
            var terrain = CityTerrainSurvey.survey(23, countries, (px, pz) -> new CityTerrainSurvey.Heights(72, 72));
            var cities = CitySitePlan.of(23, terrain.countries());
            var graph = RoadNetworkPlan.create(23, terrain.countries(), cities, terrain);
            int grade = InfrastructurePlan.initialCityGrade(terrain.decisions().getFirst());
            var facilities = new ArrayList<InfrastructurePlan.Facility>();
            facilities.add(facility(FacilityKind.WORKSHOP, x + 24, z - 8, grade, Direction.WEST, InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.SHOP, x - 16, z, grade, Direction.EAST, InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.GOVERNMENT, x + 24, z + 64, grade, Direction.NORTH, InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.SUPERMARKET, x - 128, z + 112, grade, Direction.NORTH, InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.RESTAURANT, x + 128, z + 112, grade, Direction.NORTH, InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.APARTMENT, x + 192, z + 112, grade, Direction.NORTH, InfrastructurePlan.TEMPLATE_POLICY));
            facilities.sort(Comparator.comparing(InfrastructurePlan.Facility::id));
            var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class);
            constructor.setAccessible(true);
            plan = (InfrastructurePlan)constructor.newInstance(23L, cities.fingerprint(), graph.fingerprint(), facilities, List.of(), List.of());
            plan = RoadGradeAdmission.fit(plan, graph, cities, terrain, List.of(), terrain.countries());
            var access = RoadAccessPlanner.create(graph, List.of(), plan, terrain.countries(), terrain);
            road = RoadConstructionPlan.create(graph, cities, terrain, access, List.of(), (px, pz) -> new CityTerrainSurvey.Heights(70, 70));
            source = plan.repairSupplier().orElseThrow();
            civic = ofKind(FacilityKind.GOVERNMENT); target = ofKind(FacilityKind.SHOP);
            supermarket = ofKind(FacilityKind.SUPERMARKET); restaurant = ofKind(FacilityKind.RESTAURANT);
            path = new RoadVehicleRoute(road).route(point(source), point(target)).orElseThrow();
            helper.assertTrue(path.distance() == 25 && source.entrance().distSqr(target.entrance()) == 625,
                    "Original planners admit the unchanged 25-block road between original workshop and reserved shop entrances");
        }

        private InfrastructurePlan.Facility ofKind(FacilityKind kind) {
            return plan.facilities().stream().filter(f -> f.kind() == kind).findFirst().orElseThrow();
        }

        @SuppressWarnings("unchecked") private void buildOriginalGeometry() throws ReflectiveOperationException {
            chunks.addAll(RoadConstructionServer.requiredChunks(path.points()));
            for (var facility : plan.facilities()) {
                var box = facility.footprint();
                for (int x = Math.floorDiv(box.minX(), 16); x <= Math.floorDiv(box.maxX(), 16); x++)
                    for (int z = Math.floorDiv(box.minZ(), 16); z <= Math.floorDiv(box.maxZ(), 16); z++) chunks.add(ChunkPos.asLong(x, z));
            }
            // Loaded native pathfinding neighbors are an explicit fixture
            // prerequisite, not a production force-load or extra path surface.
            for (long key : List.copyOf(chunks)) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                chunks.add(ChunkPos.asLong(ChunkPos.getX(key) + dx, ChunkPos.getZ(key) + dz));
            infrastructure = InfrastructureSavedData.create(plan);
            var roads = RoadConstructionSavedData.create(road);
            int top = plan.facilities().stream().mapToInt(InfrastructurePlan.Facility::maximumY).max().orElseThrow();
            for (long key : chunks) {
                var position = new ChunkPos(key);
                if (!level.getForcedChunks().contains(key)) { level.setChunkForced(position.x, position.z, true); forced.add(key); }
                var chunk = RoadFurnitureGameTests.chunk(level, position);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                    for (int y = 64; y < 70; y++) chunk.setBlockState(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), false);
                RoadConstruction.build(chunk, road); InfrastructureGeneration.build(chunk, plan);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++) {
                    final int px = x, pz = z;
                    if (road.surface(x, z).isEmpty() && plan.facilities().stream().noneMatch(f -> f.footprint().contains(px, pz))) continue;
                    for (int y = 64; y <= top; y++) {
                        var at = new BlockPos(x, y, z); level.setBlock(at, chunk.getBlockState(at), 2);
                        var original = chunk.getBlockEntity(at); var live = level.getBlockEntity(at);
                        if (original != null && live != null) live.loadWithComponents(original.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                    }
                }
                if (road.reservesChunk(position.x, position.z)) {
                    roads.markComplete(position.x, position.z, road);
                    level.getChunk(position.x, position.z).setData(RoadConstructionServer.CHUNK_PROOF, road.fingerprint());
                }
                if (plan.reservesChunk(position.x, position.z)) infrastructure.markComplete(position.x, position.z);
            }
            society.active.put(level, infrastructure);
            var field = RoadConstructionServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            activeRoads = (Map<ServerLevel, Object>)field.get(null);
            var constructor = Class.forName(RoadConstructionServer.class.getName() + "$Active").getDeclaredConstructor(
                    RoadConstructionPlan.class, RoadConstructionSavedData.class, RoadConstructionServer.Diagnostics.class, RoadSurfacePalette.class);
            constructor.setAccessible(true);
            previousRoads = activeRoads.put(level, constructor.newInstance(road, roads, new RoadConstructionServer.Diagnostics(true, 0, 0), RoadSurfacePalette.legacy()));
            roadsInstalled = true;
            TransportService.stopped(level.getServer());
            helper.assertTrue(RoadConstructionServer.isReady(level, path.points()), "Original physical road writes and exact chunk proofs satisfy ordinary route readiness");
        }

        private TestHunters addViewer(BlockPos position) throws Exception {
            var viewer = TestHunters.unawakened(helper); viewers.add(viewer);
            viewer.player.setPos(Vec3.atBottomCenterOf(position));
            level.addNewPlayer(viewer.player); society.registerPlayer(viewer.player);
            return viewer;
        }

        void start() {
            NativeFixtureReadiness.run(helper, "full_shop_development",
                    () -> NativeFixtureReadiness.ready(level, chunks, source.groundY() + 1)
                            && com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())
                            && society.data.isWorldAgeInitialized(), NATIVE_CYCLE_TICKS + BUILD_TICKS + 1,
                    () -> { try { step(); } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); } },
                    this::close, this::diagnostics);
        }

        private void createDemand() {
            helper.assertTrue(state.development() == null && state.business(target.id()) == null
                    && company.totalSales() == 0 && !InfrastructureServer.isReady(level, target.id()),
                    "Realized demand is initially absent and no deferred building is commissioned");
            long originalSales = state.business(supermarket.id()).totalSales() + state.business(restaurant.id()).totalSales();
            helper.assertTrue(originalSales == 0, "No fixture sales counter is backdated or prefilled");
            purchase(supermarketCustomer, supermarket, 16);
            purchase(restaurantCustomer, restaurant, 16);
            helper.assertTrue(state.business(supermarket.id()).totalSales() + state.business(restaurant.id()).totalSales() == 128,
                    "Two actual funded 16-bread purchases produce the exact 128-gold realized demand threshold");
            demandCreated = true; demandCycle = CityLifeService.cycle(level.getServer()); cycleWaitStarted = level.getGameTime();
            beforeDemandGold = state.totalGold(); beforeDemandInflow = state.externalInflow(); beforeDemandOutflow = state.externalOutflow();
            beforeDemandPublic = state.publicBalance(0); beforeDemandStockValue = stockValue(); demandSettlement = moneyBoundary().settledCountryZero();
            capture("actual_retail_demand");
        }

        private void publish() throws ReflectiveOperationException {
            project = state.development();
            helper.assertTrue(project != null && project.facility().equals(target.id()) && project.supplier().equals(source.id())
                    && project.anchor().equals(source.id()) && project.observedSales() == 128 && project.steps() == EXPECTED_STEPS
                    && project.cursor() == 0 && project.escrow() == EXPECTED_COMMITMENT && project.worker() == null
                    && cargoCount() == 0 && project.repairIndex() == -1 && !project.commissioned(),
                    "Original demand, utility and funding owners choose the existing workshop as anchor and reserve the exact full commitment with no paid prefix");
            long settled = moneyBoundary().settledCountryZero() - demandSettlement;
            helper.assertTrue(state.totalGold() == beforeDemandGold + settled && state.externalInflow() == beforeDemandInflow + settled
                    && state.externalOutflow() == beforeDemandOutflow
                    && state.publicBalance(0) == beforeDemandPublic + stockValue() - beforeDemandStockValue - EXPECTED_COMMITMENT + settled,
                    "Real public funding moves exactly 5,393 gold into existing project escrow while separately funded stock and actual transport receipts remain accounted");
            helper.assertTrue(worker.gold() == 200 && worker.trip() == null && worker.destination().isEmpty()
                    && worker.location().equals(source.id()) && sourceMaterials().equals(initialMaterials),
                    "Preparation preserves all original engineer funds and every declared physical input");
            buildCycle = CityLifeService.cycle(level.getServer());
            helper.assertTrue(buildCycle > demandCycle && level.getGameTime() - society.data.getLastSimulationTick() <= 1,
                    "The build starts immediately after a genuine new native cycle, without a clock edit or accelerated cycle");
            field(worker, "routine", CityLifeState.Routine.WORKING);
            field(worker, "lastRoutineSlot", level.getGameTime() / 6_000);
            state.density(1);
            body = EntityType.VILLAGER.create(level);
            helper.assertTrue(body != null, "An existing original engineer receives one native villager body");
            body.setUUID(worker.id()); body.setPersistenceRequired();
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
            initialPosition = Vec3.atBottomCenterOf(source.entrance()); body.setPos(initialPosition);
            helper.assertTrue(level.addFreshEntity(body) && level.getEntity(worker.id()) == body,
                    "Only initial publication places the engineer at the original supplier entrance");
            previousPosition = initialPosition; started = level.getGameTime();
            baselineGold = state.totalGold(); baselinePublic = state.publicBalance(0);
            baselineInflow = state.externalInflow(); baselineOutflow = state.externalOutflow();
            baselineSupplierValue = company.cash() + company.totalWages() + stockValue(company);
            baselineStockValue = stockValue(); baselineWages = company.totalWages(); baselineSupplierSales = company.totalSales();
            baselineMoney = moneyBoundary(); observedMoney = baselineMoney;
            baselineWorkerFlow = transportFlow(new Actor(ActorKind.CIVILIAN, worker.id()));
            helper.assertTrue(baselineWorkerFlow.paid() == 0 && baselineWorkerFlow.refunded() == 0, "No trip or refund is prefilled for the initially local engineer");
            SocietyServices.state(level.getServer()).commerce().lots().forEach(lot -> knownLots.add(lot.id));
            precedingBuyerAccounts = buyerAccounts(); precedingGoods = Map.copyOf(company.stock());
            precedingSourceSales = company.totalSales(); precedingRestockCycle = number(company, "lastRestockCycle");
            observeMovement();
            capture("published_at_fresh_native_cycle");
        }

        private void step() throws ReflectiveOperationException {
            if (closed) return;
            long now = level.getGameTime();
            if (!demandCreated) { createDemand(); return; }
            if (body == null) {
                helper.assertTrue(worker.gold() == 200 && state.business(target.id()) == null
                        && (state.development() == null || state.development().cursor() == 0),
                        "No work, wages or partial commissioning occurs before the single native body publication");
                if (CityLifeService.cycle(level.getServer()) <= demandCycle) {
                    helper.assertTrue(now - cycleWaitStarted < NATIVE_CYCLE_TICKS,
                            "Real preparation exceeded its unchanged 24,000-tick native-cycle budget: " + diagnostics());
                    if ((now - cycleWaitStarted) % 1_000 == 0) capture("waiting_for_original_native_cycle");
                    return;
                }
                helper.assertTrue(now - cycleWaitStarted <= NATIVE_CYCLE_TICKS, "Actual next-cycle preparation stays within its 24,000-tick limit");
                publish(); return;
            }
            // Capture the exact predecessor/current pair before any existing
            // gameplay assertion can fail or cleanup can discard this body.
            observeMovement();
            helper.assertTrue(now - started < BUILD_TICKS && CityLifeService.cycle(level.getServer()) == buildCycle,
                    "All physical construction and actual shop use must finish inside the new 23,999-tick single-cycle window: " + diagnostics());
            helper.assertTrue(level.getEntity(worker.id()) == body && body.isAlive() && !body.isRemoved(),
                    "The same original engineer remains alive and physically present through actual construction and shop use");
            if (!project.commissioned()) helper.assertTrue(!body.isPassenger() && !body.isNoAi() && !body.isNoGravity(),
                    "Actual original construction uses ordinary independent native movement and gravity");
            double movement = body.position().distanceTo(previousPosition);
            walked += movement;
            if (!project.commissioned()) {
                largestStep = Math.max(largestStep, movement);
                helper.assertTrue(movement <= 1.5,
                        "Every construction tick rejects repositioning or synthetic arrival of the engineer: " + movement);
            } else if (body.isPassenger()) {
                var ticket = worker.trip() == null ? null : TransportService.trip(level.getServer(), worker.trip());
                helper.assertTrue(ticket != null && ticket.actor().equals(new Actor(ActorKind.CIVILIAN, worker.id())),
                        "After original release, any ordinary boarding still belongs to the original engineer's actual paid ticket");
            }
            if (!project.commissioned()) helper.assertTrue(worker.trip() == null && worker.destination().isEmpty() && worker.location().equals(source.id()),
                    "The original same-source anchor keeps actual construction local without changing wallets, fares or route choice");
            helper.assertTrue(state.development() == project && project.repairIndex() == -1 && !cargoReturn()
                    && (project.commissioned() ? project.worker() == null : project.worker() == null || worker.id().equals(project.worker())),
                    "The same original project owns its one eligible workforce and no fabricated repair or substitute project advances it");
            observeWorkshopTransactions();
            observedMoney = moneyBoundary();
            long settled = observedMoney.settledCountryZero() - baselineMoney.settledCountryZero();
            var workerFlow = transportFlow(new Actor(ActorKind.CIVILIAN, worker.id()));
            long workerPaid = workerFlow.paid() - baselineWorkerFlow.paid(), workerRefund = workerFlow.refunded() - baselineWorkerFlow.refunded();
            if (!project.commissioned()) helper.assertTrue(workerPaid == 0 && workerRefund == 0,
                    "No inter-facility fare or synthetic ticket substitutes for original local physical construction");
            helper.assertTrue(observedMoney.total() == baselineMoney.total()
                    && state.totalGold() == baselineGold + settled + verifiedWorkshopSales - workerPaid + workerRefund
                    && state.externalInflow() == baselineInflow + settled + verifiedWorkshopSales + workerRefund
                    && state.externalOutflow() == baselineOutflow + workerPaid,
                    "Existing city, native wallets and original custodians conserve money; city inflow matches paid route legs and observed workshop shipments");
            int cursor = project.cursor(), carried = cargoCount(); String carriedItem = cargoItem();
            assertMaterials(cursor, carriedItem, carried);
            if (carried > previousCargo) {
                helper.assertTrue(previousCargo == 0 && cursor == observedCursor && worker.id().equals(project.worker())
                        && body.distanceToSqr(Vec3.atCenterOf(MunicipalRepairSupply.locker(source))) <= 36
                        && company.totalSales() == baselineSupplierSales + verifiedWorkshopSales,
                        "An original attended supplier pickup removes one exact native stack into persisted unpaid project custody");
                pickups++; capture("native_supplier_pickup");
            }
            if (cursor != observedCursor) {
                helper.assertTrue(cursor == observedCursor + 1 && previousCargo > 0 && carried == previousCargo - 1
                        && previousCargoItem.equals(itemKey(steps.get(observedCursor).item()))
                        && worker.id().equals(precedingWorker)
                        && (project.commissioned() ? project.worker() == null : worker.id().equals(project.worker())),
                        "One native placement advances one original step and consumes exactly one already-carried item");
                long paidTick = number(project, "lastBuildTick");
                helper.assertTrue(paidTick >= now - 1 && paidTick <= now && (lastPlacement < 0 || paidTick - lastPlacement >= 20),
                        "Every labor payment follows actual native placement and retains at least 20 elapsed ticks between steps");
                var placed = steps.get(observedCursor);
                helper.assertTrue(visibleFrom(previousPosition, placed.position()) || visibleFrom(body.position(), placed.position()),
                        "Every observed placement has the same physical engineer within unchanged six-block reach and native collision sight");
                for (var cell : placed.cells()) helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()), cell.state())
                        && (!cell.state().hasBlockEntity() || level.getBlockEntity(cell.position()) != null && !level.getBlockEntity(cell.position()).isRemoved()),
                        "Every paid original native cell survives actual placement and required block entities exist");
                lastPlacement = paidTick; observedCursor = cursor; capture("native_paid_placement");
            }
            helper.assertTrue(project.escrow() == (project.commissioned() ? 0 : EXPECTED_COMMITMENT - cursor)
                    && company.totalSales() == baselineSupplierSales + verifiedWorkshopSales
                    && company.cash() + company.totalWages() + stockValue(company)
                        == baselineSupplierValue + cursor + verifiedWorkshopSales - verifiedWorkshopCost,
                    "Every original placement pays exactly one existing company gold, while paid stock and separate ordinary workshop sales remain exact");
            long shopCapital = project.commissioned() ? 5_000 : 0;
            helper.assertTrue(state.publicBalance(0) == baselinePublic + stockValue() - baselineStockValue + verifiedWorkshopCost + settled
                    && company.totalWages() - baselineWages == worker.gold() - 200 + workerPaid - workerRefund,
                    "Public receipts and original daily engineer wages conserve existing accounts without minted construction or worker funds");
            if (!project.commissioned()) helper.assertTrue(!InfrastructureServer.isReady(level, target.id())
                    && state.property(target.id()) == null && state.business(target.id()) == null,
                    "Partial native work cannot expose a shop, property, ready receipt or sale");
            previousPosition = body.position(); previousCargo = carried; previousCargoItem = carriedItem; precedingWorker = project.worker();
            if ((now - started) % 100 == 0) capture("building");
            if (!project.commissioned()) return;
            helper.assertTrue(cursor == EXPECTED_STEPS && observedCursor == EXPECTED_STEPS && pickups == EXPECTED_PICKUPS
                    && carried == 0 && sourceMaterials().values().stream().allMatch(v -> v == 0)
                    && worker.gold() + workerPaid - workerRefund == 245 && company.totalWages() == baselineWages + 45
                    && walked > 100 && body.position().distanceToSqr(initialPosition) > 16,
                    "The original engineer completes all 393 steps and 82 actual pickups, uses every declared material, and receives its unchanged 45-gold daily wage");
            helper.assertTrue(InfrastructureGeneration.developmentClear(level, target, steps, steps.size())
                    && InfrastructureServer.isReady(level, target.id()) && state.property(target.id()) != null
                    && state.business(target.id()) != null && project.worker() == null && project.escrow() == 0,
                    "Original full-blueprint, material-custody, utility, property and funding owners commission the completed shop once");
            helper.assertTrue(state.business(target.id()).cash() + stockValue(state.business(target.id())) == shopCapital
                    && state.business(target.id()).totalSales() == 0,
                    "Exactly 5,000 reserved capital funds the new business and its original paid ordinary restock before its first sale");
            if (state.business(target.id()).stock().getOrDefault(CityLifeState.Good.BREAD, 0) < 1) {
                capture("commissioned_waiting_for_original_stock"); return;
            }
            purchase(customer, target, 1);
            helper.assertTrue(moneyBoundary().total() == baselineMoney.total()
                    && state.totalGold() == baselineGold + settled + verifiedWorkshopSales - workerPaid + workerRefund + 4
                    && state.externalInflow() == baselineInflow + settled + verifiedWorkshopSales + workerRefund + 4
                    && state.externalOutflow() == baselineOutflow + workerPaid,
                    "The actual commissioned shop's first native purchase preserves the same whole-account conservation boundary");
            passed = true; capture("commissioned_and_used"); close(); helper.succeed();
        }

        private void purchase(TestHunters buyer, InfrastructurePlan.Facility facility, int quantity) {
            var business = state.business(facility.id());
            long wallet = PlayerGuildFunds.balance(buyer.player), total = state.totalGold(), cash = business.cash(), sales = business.totalSales();
            long inflow = state.externalInflow(), outflow = state.externalOutflow();
            int stock = business.stock().getOrDefault(CityLifeState.Good.BREAD, 0), bread = inventoryCount(buyer, Items.BREAD);
            helper.assertTrue(stock >= quantity && wallet >= 4L * quantity
                    && MunicipalPowerService.reading(level.getServer(), facility.id()).available()
                    && MunicipalWaterService.reading(level.getServer(), facility.id()).available(),
                    "Actual existing utility allocation, funded customer and finite original bread stock admit this purchase");
            helper.assertTrue(CityLifeService.buyGoods(buyer.player, facility.id(), "bread", quantity).ok()
                    && PlayerGuildFunds.balance(buyer.player) == wallet - 4L * quantity
                    && inventoryCount(buyer, Items.BREAD) == bread + quantity
                    && business.stock().getOrDefault(CityLifeState.Good.BREAD, 0) == stock - quantity
                    && business.cash() == cash + 4L * quantity && business.totalSales() == sales + 4L * quantity
                    && state.totalGold() == total + 4L * quantity && state.externalInflow() == inflow + 4L * quantity
                    && state.externalOutflow() == outflow,
                    "The original retail owner exchanges exact native wallet, inventory, finite stock and company gold once");
        }

        private void assertMaterials(int cursor, String carriedItem, int carried) {
            var remaining = sourceMaterials(); var consumed = new TreeMap<String, Integer>();
            helper.assertTrue(remaining.keySet().equals(initialMaterials.keySet()), "No undeclared native stock enters the finite supplier fixture");
            for (int i = 0; i < cursor; i++) consumed.merge(itemKey(steps.get(i).item()), 1, Integer::sum);
            for (var input : initialMaterials.entrySet()) helper.assertTrue(input.getValue()
                    == remaining.get(input.getKey()) + consumed.getOrDefault(input.getKey(), 0)
                        + (input.getKey().equals(carriedItem) ? carried : 0),
                    "Each native tick conserves exact source + sole carried custody + installed item count for " + input.getKey());
            helper.assertTrue(carried >= 0 && carried <= 64 && (carried == 0) == carriedItem.isEmpty(),
                    "Persisted native cargo remains bounded and empty custody has no phantom item");
        }

        private Map<String, Integer> blueprintMaterials() {
            var result = new TreeMap<String, Integer>();
            for (var step : steps) result.merge(itemKey(step.item()), 1, Integer::sum);
            return result;
        }

        private Map<String, Integer> sourceMaterials() {
            var result = new TreeMap<String, Integer>();
            initialMaterials.keySet().forEach(item -> result.put(item, 0));
            if (sourceStock == null) return result;
            for (int i = 0; i < sourceStock.getContainerSize(); i++) {
                ItemStack stack = sourceStock.getItem(i); if (stack.isEmpty()) continue;
                result.merge(itemKey(stack.getItem()), stack.getCount(), Integer::sum);
            }
            return result;
        }

        private boolean visibleFrom(Vec3 feet, BlockPos target) {
            if (feet.distanceToSqr(Vec3.atCenterOf(target)) > 36) return false;
            var hit = level.clip(new ClipContext(feet.add(0, body.getEyeHeight(), 0), Vec3.atCenterOf(target),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
            return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target);
        }

        private int cargoCount() throws ReflectiveOperationException { return project == null ? 0 : (int)number(project, "cargoCount"); }
        private String cargoItem() throws ReflectiveOperationException { return project == null ? "" : (String)value(project, "cargoItem"); }
        private boolean cargoReturn() throws ReflectiveOperationException { return project != null && (boolean)value(project, "cargoReturn"); }

        /** This fixture has exactly one registered workshop. The original
         * shipment has no supplier-id field, so attribution requires a unique
         * native-tick join of its actual input lot, original payer account,
         * finite workshop Goods inventory and sale counters. Ambiguous evidence
         * fails rather than normalizing externalInflow from a counter alone. */
        private void observeWorkshopTransactions() throws ReflectiveOperationException {
            var commerce = SocietyServices.state(level.getServer()).commerce();
            var buyers = buyerAccounts();
            long sale = company.totalSales() - precedingSourceSales;
            helper.assertTrue(sale >= 0 && state.businesses().stream()
                    .filter(b -> state.property(b.facility()).kind().equals("WORKSHOP")).count() == 1,
                    "Observed source sales have one original public workshop owner");
            var supplied = new EnumMap<CityLifeState.Good, Integer>(CityLifeState.Good.class);
            var payerAmounts = new TreeMap<UUID, Long>();
            var receipts = new ArrayList<Map<String, Object>>();
            long observedPrice = 0, observedCost = 0;
            if (sale > 0) for (var lot : commerce.lots()) {
                if (knownLots.contains(lot.id) || lot.owner.kind() != CommerceState.Kind.HUNTER
                        || lot.status != CommerceState.LotStatus.STORED || lot.createdCycle != buildCycle
                        || lot.lastActionCycle != buildCycle || lot.reserve != 0 || lot.bid != 0 || lot.bidder != null || lot.equipped) continue;
                ItemStack stack = ItemStack.parseOptional(level.registryAccess(), lot.stack);
                CityLifeState.Good good = stack.is(Items.IRON_INGOT) ? CityLifeState.Good.IRON_INGOT
                        : stack.is(Items.STICK) ? CityLifeState.Good.STICK : null;
                if (good == null || stack.getCount() < 1 || stack.getCount() > 8 || !stack.getComponentsPatch().isEmpty()) continue;
                var person = SocietyServices.state(level.getServer()).life().person(lot.owner.id());
                helper.assertTrue(person != null && person.career() == com.huntersandgates.society.life.LifeState.Career.BLACKSMITH
                        && person.country() == source.countryId() && lot.stockCountry == source.countryId(),
                        "Each attributed shipment is the actual local original blacksmith's plain material custody");
                long price = good.price() * stack.getCount(), cost = good.supplierPrice() * stack.getCount();
                observedPrice = Math.addExact(observedPrice, price); observedCost = Math.addExact(observedCost, cost);
                supplied.merge(good, stack.getCount(), Integer::sum); payerAmounts.merge(lot.owner.id(), price, Math::addExact);
                receipts.add(Map.of("tick", level.getGameTime(), "lot", lot.id, "payer", lot.owner.id(),
                        "item", good.item(), "count", stack.getCount(), "price", price, "supplier_cost", cost,
                        "plain_stack_nbt", lot.stack.copy().toString()));
            }
            helper.assertTrue(observedPrice == sale,
                    "A source sales increase requires exact newly observed original shipment lots; absent or ambiguous ownership never authorizes a credit");
            for (var entry : payerAmounts.entrySet()) {
                Long before = precedingBuyerAccounts.get(entry.getKey()), after = buyers.get(entry.getKey());
                helper.assertTrue(before != null && after != null && before - after == entry.getValue(),
                        "The exact original blacksmith account funds its uniquely observed shipment after original transport and pending-payment custody are counted");
            }
            long restock = number(company, "lastRestockCycle");
            for (var good : List.of(CityLifeState.Good.IRON_INGOT, CityLifeState.Good.STICK)) {
                int before = precedingGoods.getOrDefault(good, 0), after = company.stock().getOrDefault(good, 0);
                int delivered = after - before + supplied.getOrDefault(good, 0);
                helper.assertTrue(restock == precedingRestockCycle ? delivered == 0 : restock == buildCycle && delivered >= 0 && delivered <= 8,
                        "Original finite workshop stock moves only into witnessed shipments or its once-per-cycle paid original restock");
                if (supplied.containsKey(good)) soldWorkshopGoods.merge(good.item(), supplied.get(good), Integer::sum);
            }
            verifiedWorkshopSales = Math.addExact(verifiedWorkshopSales, observedPrice);
            verifiedWorkshopCost = Math.addExact(verifiedWorkshopCost, observedCost); workshopReceipts.addAll(receipts);
            commerce.lots().forEach(lot -> knownLots.add(lot.id));
            precedingBuyerAccounts = buyers; precedingGoods = Map.copyOf(company.stock());
            precedingSourceSales = company.totalSales(); precedingRestockCycle = restock;
        }

        private record MoneyBoundary(long tick, long cityGold, long hunterGold, long viewerGold,
                                     long guildGold, long transportHeld, long commerceHeld, long settledCountryZero) {
            long total() {
                return Math.addExact(Math.addExact(Math.addExact(cityGold, hunterGold), Math.addExact(viewerGold, guildGold)),
                        Math.addExact(transportHeld, commerceHeld));
            }
        }

        /** Monetary custody, never item appraisals or reserve quote values.
         * The original native cycle must stay fixed during this build. */
        private MoneyBoundary moneyBoundary() {
            long hunters = 0, players = 0, guilds = 0, transportHeld = 0, commerceHeld = 0, earnedCountryZero = 0;
            var identities = new HashSet<UUID>();
            for (var profile : society.data.allHunterProfiles()) if (profile != null && profile.hunterId != null) {
                if (!identities.add(profile.hunterId) || profile.marketGold < 0) throw new IllegalStateException("Invalid or duplicate native Hunter wallet");
                hunters = Math.addExact(hunters, profile.marketGold);
            }
            var playerIds = new HashSet<UUID>();
            for (var viewer : viewers) {
                if (!playerIds.add(viewer.player.getUUID())) throw new IllegalStateException("Duplicate native fixture customer wallet");
                players = Math.addExact(players, PlayerGuildFunds.balance(viewer.player));
            }
            for (var guild : net.solocraft.guild.GuildSavedData.get(level).allGuilds())
                guilds = Math.addExact(guilds, com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild, society.data));
            var transport = TransportService.state(level.getServer());
            if (transport == null) throw new IllegalStateException("Original transport account disappeared");
            for (var ticket : transport.trips()) {
                transportHeld = Math.addExact(transportHeld, ticket.refundable());
                long remainingPaid = ticket.paid();
                int completedLegs = ticket.leg() + (ticket.status() == Status.ARRIVED ? 1 : 0);
                for (int leg = 0; leg < completedLegs; leg++) {
                    var route = transport.route(ticket.routes().get(leg));
                    if (route == null) throw new IllegalStateException("A paid route leg lost its original route");
                    long earned = Math.min(remainingPaid, route.fare()); remainingPaid -= earned;
                    if (route.country() == 0) earnedCountryZero = Math.addExact(earnedCountryZero, earned);
                }
            }
            var encoded = TransportCodec.encode(transport);
            for (String account : List.of("revenue", "refunds"))
                for (var raw : encoded.getList(account, net.minecraft.nbt.Tag.TAG_COMPOUND))
                    transportHeld = Math.addExact(transportHeld, ((net.minecraft.nbt.CompoundTag)raw).getLong("amount"));
            var commerce = SocietyServices.state(level.getServer()).commerce();
            for (var lot : commerce.lots()) {
                if (lot.status == CommerceState.LotStatus.AUCTION && lot.bidder != null) commerceHeld = Math.addExact(commerceHeld, lot.bid);
                else if (lot.bid != 0 || lot.bidder != null) throw new IllegalStateException("Closed original lot retains money custody");
            }
            for (var payment : commerce.payments()) commerceHeld = Math.addExact(commerceHeld, payment.amount);
            for (var order : commerce.orders()) if (order.status == CommerceState.OrderStatus.WORKING) commerceHeld = Math.addExact(commerceHeld, order.fee);
            for (var contract : commerce.contracts()) commerceHeld = Math.addExact(commerceHeld, contract.escrow);
            commerceHeld = Math.addExact(commerceHeld, commerce.insuranceReserve());
            return new MoneyBoundary(level.getGameTime(), state.totalGold(), hunters, players, guilds, transportHeld, commerceHeld,
                    earnedCountryZero - transport.revenue(0));
        }

        /** A payer's real wallet plus its original unpaid receivables and bid
         * custody, adjusted only for exact original trip payments/refunds.
         * Any other same-tick change makes the shipment join fail explicitly. */
        private Map<UUID, Long> buyerAccounts() {
            var result = new TreeMap<UUID, Long>();
            for (var profile : society.data.allHunterProfiles()) if (profile != null && profile.hunterId != null)
                if (result.put(profile.hunterId, profile.marketGold) != null) throw new IllegalStateException("Duplicate original Hunter account");
            var commerce = SocietyServices.state(level.getServer()).commerce();
            for (var payment : commerce.payments()) if (payment.owner.kind() == CommerceState.Kind.HUNTER)
                result.merge(payment.owner.id(), payment.amount, Math::addExact);
            for (var lot : commerce.lots()) if (lot.bidder != null && lot.bidder.kind() == CommerceState.Kind.HUNTER)
                result.merge(lot.bidder.id(), lot.bid, Math::addExact);
            for (var contract : commerce.contracts()) if (contract.customer.kind() == CommerceState.Kind.HUNTER)
                result.merge(contract.customer.id(), contract.escrow, Math::addExact);
            for (var entry : transportFlows().entrySet()) if (entry.getKey().kind() == ActorKind.HUNTER) {
                if (!result.containsKey(entry.getKey().id())) throw new IllegalStateException("Original trip payer lost its native wallet identity");
                result.merge(entry.getKey().id(), entry.getValue().paid() - entry.getValue().refunded(), Math::addExact);
            }
            return Collections.unmodifiableMap(result);
        }

        private record TransportFlow(long paid, long refunded) {}
        /** Original cancelled tickets retain paid fare and completed route
         * index. Only the unused paid portion, less its still-held original
         * refund balance, has actually returned to the actor wallet. */
        private TransportFlow transportFlow(Actor actor) { return transportFlows().getOrDefault(actor, new TransportFlow(0, 0)); }
        private Map<Actor, TransportFlow> transportFlows() {
            var transport = TransportService.state(level.getServer());
            var paid = new HashMap<Actor, Long>(); var refundDue = new HashMap<Actor, Long>();
            for (var ticket : transport.trips()) {
                paid.merge(ticket.actor(), ticket.paid(), Math::addExact);
                if (ticket.status() != Status.CANCELLED) continue;
                long unused = ticket.paid();
                for (int leg = 0; leg < ticket.leg(); leg++) {
                    var route = transport.route(ticket.routes().get(leg));
                    if (route == null) throw new IllegalStateException("Original cancelled journey lost its earned fare receipt");
                    unused -= Math.min(unused, route.fare());
                }
                refundDue.merge(ticket.actor(), unused, Math::addExact);
            }
            var result = new HashMap<Actor, TransportFlow>();
            for (var entry : paid.entrySet()) {
                long refunded = refundDue.getOrDefault(entry.getKey(), 0L) - transport.refund(entry.getKey());
                if (refunded < 0 || refunded > entry.getValue()) throw new IllegalStateException("Original actor refund cannot be joined to its retained paid tickets");
                result.put(entry.getKey(), new TransportFlow(entry.getValue(), refunded));
            }
            return result;
        }

        /** Read-only native observations. These inspect the already active
         * path and existing Brain memories; they never request a new path,
         * choose a stance, change AI or movement, or write terrain. */
        private void observeMovement() {
            if (body == null) return;
            var row = new LinkedHashMap<String, Object>();
            row.put("tick", level.getGameTime()); row.put("entity_tick", body.tickCount);
            row.put("position", vector(body.position())); row.put("preceding_observed_position", previousPosition == null ? List.of() : vector(previousPosition));
            row.put("observed_tick_displacement", previousPosition == null ? 0 : body.position().distanceTo(previousPosition));
            row.put("delta_movement", vector(body.getDeltaMovement())); row.put("on_ground", body.onGround());
            row.put("alive", body.isAlive()); row.put("removed", body.isRemoved()); row.put("passenger", body.isPassenger());
            row.put("yaw", body.getYRot()); row.put("pitch", body.getXRot()); row.put("head_yaw", body.getYHeadRot());
            row.put("body_box", box(body.getBoundingBox())); row.put("native_speed", body.getSpeed());
            row.put("jumping", diagnosticField(body, "jumping")); row.put("jump_control_requested", diagnosticField(body.getJumpControl(), "jump"));
            row.put("forward_input", diagnosticField(body, "zza")); row.put("strafe_input", diagnosticField(body, "xxa"));
            row.put("vertical_input", diagnosticField(body, "yya")); row.put("fall_distance", diagnosticField(body, "fallDistance"));
            row.put("horizontal_collision", diagnosticField(body, "horizontalCollision"));
            row.put("vertical_collision", diagnosticField(body, "verticalCollision"));
            row.put("vertical_collision_below", diagnosticField(body, "verticalCollisionBelow"));
            row.put("native_profession", String.valueOf(BuiltInRegistries.VILLAGER_PROFESSION.getKey(body.getVillagerData().getProfession())));
            row.put("job", worker.job().name()); row.put("routine", worker.routine().name());
            row.put("location", worker.location()); row.put("destination", worker.destination());
            row.put("trip", worker.trip() == null ? "" : worker.trip().toString());
            row.put("cursor", project.cursor()); row.put("project_worker", String.valueOf(project.worker()));
            row.put("commissioned", project.commissioned());
            if (project.cursor() < steps.size()) row.put("work_target", position(steps.get(project.cursor()).position()));
            try { row.put("cargo_item", cargoItem()); row.put("cargo_count", cargoCount()); }
            catch (ReflectiveOperationException failure) { row.put("cargo_read_error", failure.toString()); }
            var navigation = body.getNavigation(); var active = navigation.getPath(); var movement = body.getMoveControl();
            row.put("navigation_done", navigation.isDone()); row.put("native_cache_target", String.valueOf(navigation.getTargetPos()));
            row.put("navigation_path", pathObservation(active));
            row.put("move_control", Map.of("has_wanted", movement.hasWanted(), "operation", diagnosticField(movement, "operation"),
                    "wanted", List.of(movement.getWantedX(), movement.getWantedY(), movement.getWantedZ()), "speed_modifier", movement.getSpeedModifier()));
            var brain = body.getBrain(); var walk = brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
            row.put("brain_walk_target", walk == null ? Map.of("present", false) : Map.of("present", true,
                    "tracker", walk.getTarget().getClass().getName(), "position", vector(walk.getTarget().currentPosition()),
                    "block", position(walk.getTarget().currentBlockPosition()), "speed_modifier", walk.getSpeedModifier(), "close_enough", walk.getCloseEnoughDist()));
            var brainPath = brain.getMemory(MemoryModuleType.PATH).orElse(null);
            row.put("brain_path", pathObservation(brainPath)); row.put("brain_path_is_navigation_path", brainPath != null && brainPath == active);
            var look = brain.getMemory(MemoryModuleType.LOOK_TARGET).orElse(null);
            row.put("brain_look_target", look == null ? Map.of("present", false) : Map.of("present", true,
                    "tracker", look.getClass().getName(), "position", vector(look.currentPosition()), "block", position(look.currentBlockPosition())));
            row.put("brain_cannot_reach_since", brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(-1L));
            var jobSite = brain.getMemory(MemoryModuleType.JOB_SITE).orElse(null);
            row.put("brain_job_site", jobSite == null ? Map.of("present", false) : Map.of("present", true,
                    "dimension", jobSite.dimension().location().toString(), "block", position(jobSite.pos())));
            var feet = body.blockPosition();
            row.put("underfoot", blockObservation(feet.below())); row.put("feet_cell", blockObservation(feet));
            var edge = new ArrayList<Map<String, Object>>();
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                var at = new BlockPos(feet.getX() + dx, target.groundY(), feet.getZ() + dz);
                edge.add(Map.of("ground", blockObservation(at), "feet", blockObservation(at.above()), "head", blockObservation(at.above(2))));
            }
            row.put("loaded_grade_neighborhood", edge);
            var area = body.getBoundingBox().inflate(2.5); boolean loaded = true;
            for (int x = Math.floorDiv((int)Math.floor(area.minX), 16); loaded && x <= Math.floorDiv((int)Math.floor(area.maxX), 16); x++)
                for (int z = Math.floorDiv((int)Math.floor(area.minZ), 16); z <= Math.floorDiv((int)Math.floor(area.maxZ), 16); z++)
                    if (!level.hasChunk(x, z)) { loaded = false; break; }
            row.put("collision_neighborhood_loaded", loaded);
            if (loaded) {
                var entities = level.getEntities(body, area, entity -> entity instanceof net.minecraft.world.entity.LivingEntity || entity.canBeCollidedWith());
                row.put("nearby_collision_entity_count", entities.size());
                row.put("nearby_collision_entities", entities.stream().sorted(Comparator.comparing(net.minecraft.world.entity.Entity::getUUID)).limit(16)
                        .map(e -> Map.of("id", e.getUUID(), "type", String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())),
                                "position", vector(e.position()), "delta", vector(e.getDeltaMovement()), "box", box(e.getBoundingBox()),
                                "alive", e.isAlive(), "collidable", e.canBeCollidedWith(), "passenger", e.isPassenger())).toList());
            }
            movementTail.addLast(row); while (movementTail.size() > 256) movementTail.removeFirst();
        }

        private Map<String, Object> blockObservation(BlockPos at) {
            var row = new LinkedHashMap<String, Object>(); row.put("position", position(at));
            var chunk = level.getChunkSource().getChunkNow(Math.floorDiv(at.getX(), 16), Math.floorDiv(at.getZ(), 16));
            boolean loaded = chunk != null; row.put("loaded", loaded); if (!loaded) return row;
            var block = chunk.getBlockState(at); row.put("state", block.toString());
            row.put("sturdy_up", block.isFaceSturdy(level, at, Direction.UP));
            // Native Level.getBlockEntity can promote pending NBT and create
            // an entity. Inspect only the already instantiated loaded map.
            row.put("state_has_block_entity", block.hasBlockEntity());
            row.put("block_entity", chunk.getBlockEntities().containsKey(at));
            return row;
        }
        private static Map<String, Object> pathObservation(net.minecraft.world.level.pathfinder.Path path) {
            var row = new LinkedHashMap<String, Object>(); row.put("present", path != null); if (path == null) return row;
            row.put("identity", System.identityHashCode(path)); row.put("target", position(path.getTarget()));
            row.put("can_reach", path.canReach()); row.put("done", path.isDone()); row.put("node_count", path.getNodeCount());
            row.put("next_node_index", path.getNextNodeIndex()); row.put("end", path.getEndNode() == null ? List.of() : position(path.getEndNode().asBlockPos()));
            var nodes = new ArrayList<Map<String, Object>>();
            for (int i = 0; i < Math.min(512, path.getNodeCount()); i++) {
                var node = path.getNode(i); nodes.add(Map.of("position", position(node.asBlockPos()), "type", String.valueOf(node.type), "cost_malus", node.costMalus));
            }
            row.put("nodes", nodes); row.put("all_nodes_recorded", path.getNodeCount() <= 512); return row;
        }
        private static Object diagnosticField(Object target, String name) {
            for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
                try {
                    var field = type.getDeclaredField(name); field.setAccessible(true); var value = field.get(target);
                    return value == null ? "null" : value instanceof Enum<?> ? value.toString() : value;
                } catch (NoSuchFieldException next) { /* Inspect the original declaring superclass only. */ }
                catch (ReflectiveOperationException | RuntimeException unreadable) { return "unreadable: " + unreadable; }
            }
            return "unavailable field: " + name;
        }
        private static List<Double> vector(Vec3 point) { return List.of(point.x, point.y, point.z); }
        private static List<Integer> position(BlockPos point) { return List.of(point.getX(), point.getY(), point.getZ()); }
        private static List<Double> box(net.minecraft.world.phys.AABB box) { return List.of(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ); }

        private void capture(String stage) {
            lastStage = stage;
            var row = new LinkedHashMap<String, Object>();
            row.put("stage", stage); row.put("tick", level.getGameTime()); row.put("native_cycle", CityLifeService.cycle(level.getServer()));
            row.put("position", body == null ? List.of() : List.of(body.getX(), body.getY(), body.getZ()));
            row.put("location", worker == null ? "" : worker.location()); row.put("destination", worker == null ? "" : worker.destination());
            row.put("trip", worker == null || worker.trip() == null ? "" : worker.trip().toString());
            row.put("cursor", state.development() == null ? 0 : state.development().cursor());
            row.put("escrow", state.development() == null ? 0 : state.development().escrow());
            row.put("commissioned", state.development() != null && state.development().commissioned());
            row.put("source_native_materials", sourceMaterials()); row.put("actual_pickups", pickups);
            try { row.put("carried_item", cargoItem()); row.put("carried_count", cargoCount()); row.put("cargo_return", cargoReturn()); }
            catch (ReflectiveOperationException failure) { row.put("cargo_read_error", failure.toString()); }
            row.put("treasury", state.publicBalance(0)); row.put("total_city_gold", state.totalGold());
            row.put("city_initial_capital", state.initialCapital()); row.put("city_external_inflow", state.externalInflow());
            row.put("city_external_outflow", state.externalOutflow()); row.put("verified_workshop_sales", verifiedWorkshopSales);
            row.put("verified_workshop_supplier_cost", verifiedWorkshopCost);
            row.put("supplier_cash", company == null ? 0 : company.cash()); row.put("supplier_sales", company == null ? 0 : company.totalSales());
            row.put("supplier_wages", company == null ? 0 : company.totalWages()); row.put("supplier_goods", company == null ? Map.of() : Map.copyOf(company.stock()));
            row.put("walked", walked); row.put("largest_tick_step", largestStep); row.put("last_paid_placement_tick", lastPlacement);
            if (observedMoney != null) row.put("last_money_boundary", observedMoney);
            row.put("native_hunter_wallet_observations", hunterWalletObservations());
            row.put("viewer_wallets", viewers.stream().map(v -> Map.of("id", v.player.getUUID(), "gold", PlayerGuildFunds.balance(v.player))).toList());
            var path = body == null ? null : body.getNavigation().getPath();
            row.put("path_target", path == null ? "" : path.getTarget().toShortString());
            row.put("path_end", path == null || path.getEndNode() == null ? "" : path.getEndNode().asBlockPos().toShortString());
            row.put("path_can_reach", path != null && path.canReach()); row.put("path_done", body == null || body.getNavigation().isDone());
            trace.add(row);
        }

        private Map<String, Object> hunterWalletObservations() {
            var profiles = society.data.allHunterProfiles();
            int limit = CommerceState.MAX_ACTORS;
            var observations = new ArrayList<Map<String, Object>>(); var current = new TreeMap<UUID, Long>();
            for (var profile : profiles.stream().filter(p -> p != null && p.hunterId != null)
                    .sorted(Comparator.comparing(p -> p.hunterId)).limit(limit).toList()) {
                current.put(profile.hunterId, profile.marketGold);
                Long previous = observedHunterWallets.get(profile.hunterId);
                if (previous != null && previous.longValue() == profile.marketGold) continue;
                var value = new LinkedHashMap<String, Object>(); value.put("id", profile.hunterId); value.put("observed_gold", profile.marketGold);
                if (previous != null) value.put("previous_observed_gold", previous); observations.add(value);
            }
            var removed = observedHunterWallets.keySet().stream().filter(id -> !current.containsKey(id)).sorted().toList();
            observedHunterWallets.clear(); observedHunterWallets.putAll(current);
            return Map.of("native_profile_count", profiles.size(), "observed_profile_count", current.size(), "owner_limit", limit,
                    "changed_values", observations, "no_longer_observed", removed);
        }

        private Map<String, Object> transportAccounts() {
            var transport = TransportService.state(level.getServer());
            if (transport == null) return Map.of("available", false);
            var accounts = new LinkedHashMap<String, Object>();
            accounts.put("available", true); accounts.put("changes", transport.changes());
            accounts.put("routes", transport.routes()); accounts.put("trips", transport.trips());
            try {
                var encoded = TransportCodec.encode(transport);
                var revenue = new ArrayList<Map<String, Object>>(); var refunds = new ArrayList<Map<String, Object>>();
                for (var raw : encoded.getList("revenue", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                    var entry = (net.minecraft.nbt.CompoundTag)raw; revenue.add(Map.of("country", entry.getInt("country"), "amount", entry.getLong("amount")));
                }
                for (var raw : encoded.getList("refunds", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                    var entry = (net.minecraft.nbt.CompoundTag)raw; var owner = entry.getCompound("owner");
                    refunds.add(Map.of("kind", owner.getString("kind"), "id", owner.getUUID("id"), "amount", entry.getLong("amount")));
                }
                accounts.put("unsettled_revenue", revenue); accounts.put("refunds", refunds);
            } catch (RuntimeException failure) { accounts.put("codec_read_error", failure.toString()); }
            return accounts;
        }

        private Map<String, Object> allAccounts() {
            var result = new LinkedHashMap<String, Object>(); var publicBalances = new TreeMap<Integer, Long>();
            for (int country = 0; country < 32; country++) publicBalances.put(country, state.publicBalance(country));
            result.put("public_balances", publicBalances);
            result.put("civilian_accounts", state.civilians().stream().map(p -> Map.of("id", p.id(), "gold", p.gold(), "routine", p.routine().name())).toList());
            result.put("business_accounts", state.businesses().stream().map(b -> Map.of("facility", b.facility(), "cash", b.cash(),
                    "sales", b.totalSales(), "wages", b.totalWages(), "stock", Map.copyOf(b.stock()))).toList());
            result.put("transport", transportAccounts());
            var commerce = SocietyServices.state(level.getServer()).commerce();
            result.put("commerce_lots", commerce.lots().stream().map(lot -> {
                var row = new LinkedHashMap<String, Object>(); row.put("id", lot.id); row.put("owner", lot.owner);
                row.put("status", lot.status); row.put("stack_nbt", lot.stack.copy().toString()); row.put("bid", lot.bid);
                row.put("bidder", lot.bidder); row.put("created_cycle", lot.createdCycle); row.put("last_action_cycle", lot.lastActionCycle);
                row.put("stock_country", lot.stockCountry); return row;
            }).toList());
            result.put("commerce_payments", commerce.payments().stream().map(p -> Map.of("id", p.id, "owner", p.owner, "amount", p.amount, "reason", p.reason)).toList());
            result.put("commerce_orders", commerce.orders().stream().map(o -> Map.of("id", o.id, "player", o.player, "specialist", o.specialist,
                    "status", o.status, "fee", o.fee)).toList());
            result.put("commerce_contracts", commerce.contracts().stream().map(c -> Map.of("id", c.id, "customer", c.customer,
                    "status", c.status, "escrow", c.escrow)).toList());
            result.put("commerce_insurance_reserve", commerce.insuranceReserve());
            result.put("native_guild_treasuries", net.solocraft.guild.GuildSavedData.get(level).allGuilds().stream()
                    .map(g -> Map.of("id", g.id, "gold", com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(g, society.data))).toList());
            return result;
        }

        private String diagnostics() {
            var current = state.development(); var navigation = body == null ? null : body.getNavigation().getPath();
            BlockPos next = current == null || steps == null || current.cursor() >= steps.size() ? null : steps.get(current.cursor()).position();
            return NativeFixtureReadiness.describe(level, chunks, source == null ? 72 : source.groundY() + 1, preparationStarted)
                    + "/stage=" + lastStage + "/demand_cycle=" + demandCycle + "/build_cycle=" + buildCycle
                    + "/native_cycle=" + CityLifeService.cycle(level.getServer()) + "/last_simulation_tick=" + society.data.getLastSimulationTick()
                    + "/cursor=" + (current == null ? "none" : current.cursor()) + "/pickups=" + pickups
                    + "/target=" + next + "/body=" + (body == null ? "none" : body.position())
                    + "/lookup=" + (body != null && worker != null && level.getEntity(worker.id()) == body)
                    + "/on_ground=" + (body != null && body.onGround())
                    + "/distance_squared=" + (body == null || next == null ? "none" : body.distanceToSqr(Vec3.atCenterOf(next)))
                    + "/path_target=" + (navigation == null ? "none" : navigation.getTarget())
                    + "/path_end=" + (navigation == null ? "none" : navigation.getEndNode())
                    + "/path_done=" + (body == null ? "none" : body.getNavigation().isDone())
                    + "/build_elapsed=" + (started < 0 ? -1 : level.getGameTime() - started)
                    + "/last_placement=" + lastPlacement + "/walked=" + walked;
        }

        @Override public void close() {
            if (closed) return; closed = true;
            RuntimeException receiptFailure = null; var cleanupFailures = new ArrayList<Throwable>();
            try {
                capture(passed ? "passed_before_cleanup" : "stopped_before_cleanup");
                var evidence = new LinkedHashMap<String, Object>();
                evidence.put("passed", passed);
                evidence.put("scope", "Authored original-template street and finite material/customer inputs; actual native full construction and use. No natural generation, upstream production, regional-expansion or restart claim.");
                evidence.put("infrastructure", plan == null ? "" : plan.fingerprint()); evidence.put("roads", road == null ? "" : road.fingerprint());
                evidence.put("route", path == null ? "" : path.fingerprint()); evidence.put("route_distance", path == null ? 0 : path.distance());
                evidence.put("route_points", path == null ? List.of() : path.points().stream().map(p -> List.of(p.x(), p.z())).toList());
                evidence.put("facility_entrances", plan == null ? List.of() : plan.facilities().stream().map(f -> Map.of("id", f.id(),
                        "position", List.of(f.entrance().getX(), f.entrance().getY(), f.entrance().getZ()), "template", f.templateId())).toList());
                evidence.put("declared_native_materials", initialMaterials); evidence.put("expected_steps", EXPECTED_STEPS);
                evidence.put("expected_cells", EXPECTED_CELLS); evidence.put("expected_pickups", EXPECTED_PICKUPS);
                evidence.put("expected_commitment", EXPECTED_COMMITMENT); evidence.put("native_cycle_wait_limit", NATIVE_CYCLE_TICKS);
                evidence.put("build_tick_limit", BUILD_TICKS); evidence.put("actual_cycle_wait_ticks", started < 0 || cycleWaitStarted < 0 ? -1 : started - cycleWaitStarted);
                evidence.put("actual_build_ticks", started < 0 ? -1 : level.getGameTime() - started);
                evidence.put("initial_native_worker_gold", 200); evidence.put("ordinary_daily_worker_wage", 45);
                evidence.put("baseline_worker_transport", baselineWorkerFlow);
                evidence.put("baseline_money", baselineMoney); evidence.put("last_observed_money", observedMoney);
                evidence.put("actual_workshop_shipments", workshopReceipts); evidence.put("original_accounts_before_cleanup", allAccounts());
                try { evidence.put("city_checkpoint_before_cleanup", com.google.gson.JsonParser.parseString(CityLifeCodec.encode(state))); }
                catch (RuntimeException invalidCheckpoint) {
                    evidence.put("city_checkpoint_error", invalidCheckpoint.toString());
                    if (passed) {
                        evidence.put("passed", false);
                        receiptFailure = new IllegalStateException("Completed shop checkpoint failed original codec validation", invalidCheckpoint);
                    }
                }
                evidence.put("accounting_limits", "Every-tick fixed-cycle whole-owner conservation and exact sole-workshop shipment joins. An unjoinable simultaneous actor transaction is a failure, never an assumed external credit.");
                evidence.put("diagnostic", diagnostics()); evidence.put("trace", trace);
                evidence.put("last_native_movement_ticks", List.copyOf(movementTail));
                evidence.put("movement_diagnostic_limits", Map.of("ticks", 256, "nodes_per_path", 512, "edge_columns", 25, "nearby_entities", 16));
                var folder = Path.of("development-journey-evidence"); Files.createDirectories(folder);
                Files.writeString(folder.resolve("full-shop-development.json"), new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
            } catch (Exception failure) {
                com.mojang.logging.LogUtils.getLogger().error("Could not preserve full shop development evidence", failure);
                if (passed) receiptFailure = new IllegalStateException("Successful full-shop native construction requires its promised receipt", failure);
            } finally {
                cleanup(cleanupFailures, () -> { if (body != null) body.discard(); });
                cleanup(cleanupFailures, () -> { if (roadsInstalled) { if (previousRoads == null) activeRoads.remove(level); else activeRoads.put(level, previousRoads); } });
                cleanup(cleanupFailures, () -> TransportService.stopped(level.getServer()));
                for (long key : forced) cleanup(cleanupFailures, () -> level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false));
                for (var viewer : viewers) cleanup(cleanupFailures, viewer::close);
                cleanup(cleanupFailures, society::close);
            }
            if (!cleanupFailures.isEmpty()) {
                if (receiptFailure == null) receiptFailure = new IllegalStateException("Full-shop fixture cleanup failed");
                for (var failure : cleanupFailures) receiptFailure.addSuppressed(failure);
            }
            if (receiptFailure != null) throw receiptFailure;
        }

        private static void cleanup(List<Throwable> failures, Runnable action) {
            try { action.run(); } catch (RuntimeException | Error failure) { failures.add(failure); }
        }
        private long stockValue() { return state.businesses().stream().mapToLong(Journey::stockValue).sum(); }
        private static long stockValue(CityLifeState.Business business) {
            return business.stock().entrySet().stream().mapToLong(e -> e.getKey().supplierPrice() * e.getValue()).sum();
        }
    }

    private static Map<String, Integer> materials() {
        var result = new TreeMap<String, Integer>();
        result.put("minecraft:white_concrete", 95); result.put("minecraft:light_blue_stained_glass", 72);
        result.put("minecraft:smooth_quartz", 100); result.put("minecraft:gray_concrete", 44);
        result.put("minecraft:smooth_quartz_slab", 44); result.put("minecraft:iron_bars", 13);
        result.put("minecraft:sea_lantern", 9); result.put("minecraft:smooth_stone_slab", 5);
        result.put("minecraft:iron_door", 3); result.put("minecraft:copper_block", 2);
        result.put("minecraft:iron_block", 1); result.put("minecraft:barrel", 1);
        result.put("minecraft:crafting_table", 1); result.put("minecraft:lectern", 1);
        result.put("minecraft:smoker", 1); result.put("minecraft:smooth_quartz_stairs", 1);
        return Collections.unmodifiableMap(result);
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind, int x, int z, int grade, Direction facing, String template) {
        var box = new InfrastructurePlan.Footprint(x, z, x + kind.width() - 1, z + kind.depth() - 1);
        return new InfrastructurePlan.Facility("f/0/0/" + kind.name().toLowerCase(Locale.ROOT) + "/0", new SiteKey(0, 0), kind,
                box, grade, facing, template, InfrastructurePlan.rooms(kind, box, grade));
    }
    private static Point point(InfrastructurePlan.Facility facility) { return new Point(facility.entrance().getX(), facility.entrance().getZ()); }
    private static String itemKey(Item item) { return BuiltInRegistries.ITEM.getKey(item).toString(); }
    private static int inventoryCount(TestHunters player, Item item) {
        int total = 0;
        for (int slot = 0; slot < player.player.getInventory().getContainerSize(); slot++) {
            var stack = player.player.getInventory().getItem(slot); if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }
    private static Object value(Object target, String name) throws ReflectiveOperationException {
        var field = target.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(target);
    }
    private static long number(Object target, String name) throws ReflectiveOperationException { return ((Number)value(target, name)).longValue(); }
    private static void field(Object target, String name, Object value) throws ReflectiveOperationException {
        var field = target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target, value);
    }
}
