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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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

/** Declared finite component inputs: seven original templates, their original
 * admitted roads, a paid prior shop, existing household savings and the exact
 * native house inventory. HOUSE/0 starts with no paid prefix. The original
 * engineer and both household UUIDs are published once; all later work,
 * custody, fares, travel, deed settlement and occupancy belong to real owners.
 * No regional production, natural generation or restart claim is made. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyHousingJourneyGameTests {
    private static final int NATIVE_CYCLE_TICKS = 24_000, BUILD_TICKS = 23_999, OCCUPANCY_TICKS = 2_400;
    private NativeSocietyHousingJourneyGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_full_house_development_occupancy",
            timeoutTicks = NativeFixtureReadiness.SETUP_TICK_BACKSTOP + NATIVE_CYCLE_TICKS + BUILD_TICKS + OCCUPANCY_TICKS + 2)
    public static void existingHouseholdFundsEntireHouseAndActuallyMovesIntoIt(GameTestHelper helper) throws Exception {
        new Journey(helper).start();
    }

    private static final class Journey implements AutoCloseable {
        private static final int DAMAGE_EVENT_LIMIT=16, AUTOMOBILE_LIMIT=8, HITBOX_LIMIT=16, PASSENGER_LIMIT=8;
        private static final double AUTOMOBILE_RADIUS=6;
        private static final String AUTOMOBILE_TYPE="automobility:automobile", HITBOX_TYPE="automobility:hitbox";
        private static final List<String> CONSTRUCTION_MOVEMENT_FIELDS=List.of(
                "tick","entity_tick","position","preceding_observed_position","observed_tick_displacement","delta_movement",
                "on_ground","alive","removed","passenger","engineer_body","engineer_registered_body","engineer_native_ride",
                "native_activity","native_last_damage","yaw","pitch","head_yaw","body_box","native_speed","jumping",
                "jump_control_requested","forward_input","strafe_input","vertical_input","fall_distance","horizontal_collision",
                "vertical_collision","vertical_collision_below","native_profession","job","routine","location","destination","trip",
                "cursor","project_worker","commissioned","work_target","cargo_item","cargo_count","cargo_read_error","navigation_done",
                "native_cache_target","navigation_path","move_control","brain_walk_target","brain_path","brain_path_is_navigation_path",
                "brain_look_target","brain_cannot_reach_since","brain_job_site","underfoot","feet_cell","loaded_grade_neighborhood",
                "collision_neighborhood_loaded","nearby_collision_entity_count","nearby_collision_entities");
        private static final List<String> CONSTRUCTION_PROGRESS_FIELDS=List.of(
                "stage","tick","native_cycle","position","engineer_body","engineer_registered_body","engineer_native_ride",
                "location","destination","trip","cursor","escrow","commissioned","construction_finished_tick","actual_pickups",
                "carried_item","carried_count","cargo_return","cargo_read_error","utility_observations","walked","largest_tick_step",
                "last_paid_placement_tick","path_target","path_end","path_can_reach","path_done","native_activity","held_navigation_path",
                "held_on_ground","held_body_box","held_brain_walk_target","held_brain_path");
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture society;
        final ServerLevel level;
        final CityLifeState state;
        final Set<Long> chunks = new TreeSet<>(), forced = new TreeSet<>();
        final List<TestHunters> viewers = new ArrayList<>();
        Map<String, Object> apartmentObserverAdmission = Map.of();
        final List<Map<String, Object>> trace = new ArrayList<>();
        final ArrayDeque<Map<String, Object>> movementTail = new ArrayDeque<>();
        long movementRowsObserved;
        final ArrayDeque<Map<String,Object>> damageEvents=new ArrayDeque<>();
        long observedDamageStamp=Long.MIN_VALUE,damageEventCount;
        float observedDamageHealth=Float.NaN;
        final Map<String, Integer> initialMaterials = new TreeMap<>();
        int EXPECTED_STEPS, EXPECTED_CELLS, EXPECTED_PICKUPS;
        long EXPECTED_COMMITMENT;
        final Map<UUID, Long> observedHunterWallets = new TreeMap<>();
        final long preparationStarted = System.nanoTime();
        InfrastructurePlan plan;
        InfrastructureSavedData infrastructure;
        RoadConstructionPlan road;
        RoadVehicleRoute.Path path, householdPath;
        InfrastructurePlan.Facility source, civic, target, supermarket, restaurant, shop, apartment;
        List<DevelopmentBlueprint.Step> steps;
        CityLifeState.Civilian worker;
        CityLifeState.Business company;
        CityLifeState.DevelopmentProject project;
        BarrelBlockEntity sourceStock, commissioningStock;
        ItemStack commissioningTool;
        BlockPos commissioningStorage;
        CityLifeState.Household household;
        final Map<UUID,Villager> residentBodies = new TreeMap<>();
        final Map<UUID,Vec3> residentPrevious = new TreeMap<>(), residentInitial = new TreeMap<>();
        final Map<UUID,Double> residentTravelled = new TreeMap<>(),residentNativeExitDistance=new TreeMap<>();
        final Map<UUID,Long> residentMovementTick=new TreeMap<>(),residentFootEntryTick=new TreeMap<>();
        final Map<UUID,NativeWalkNavigationObservation.Session> residentNavigationObservations=new TreeMap<>();
        final Map<UUID,Long> residentGold = new TreeMap<>(), residentInsideTick = new TreeMap<>();
        final Map<UUID,TransportFlow> residentBaselineFlow = new TreeMap<>();
        final Map<UUID,Set<UUID>> residentTickets = new TreeMap<>();
        Set<UUID> originalGuests = Set.of();
        long originalGuestVersion, commissionedTick = -1;
        int originalPeople;
        TransportFlow baselineCivilianFlow;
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
                state.density(0); createPlans(); buildOriginalGeometry(); state.bind(plan.fingerprint());
                for (var facility : plan.facilities()) {
                    if (facility.municipalDevelopmentLot()) continue;
                    helper.assertTrue(InfrastructureServer.isReady(level, facility.id())
                            && state.registerFacility(facility.id(), facility.kind().name(), facility.countryId(), facility.cityId(), facility.address()),
                            "Each completed original facility has real native cells before original owner registration");
                }
                steps = DevelopmentBlueprint.steps(target);
                for (var step : steps) initialMaterials.merge(itemKey(step.item()), 1, Integer::sum);
                EXPECTED_STEPS = steps.size(); EXPECTED_CELLS = steps.stream().mapToInt(step -> step.cells().size()).sum(); EXPECTED_COMMITMENT = EXPECTED_STEPS;
                helper.assertTrue(EXPECTED_STEPS > 100 && EXPECTED_STEPS <= 512 && target.footprint().width() == 16 && target.footprint().depth() == 16
                        && steps.stream().filter(step -> step.item() == Items.LIGHT_BLUE_BED).count() == 1
                        && steps.stream().filter(step -> step.item() == Items.LIGHT_BLUE_BED).allMatch(step -> step.cells().size() == 2),
                        "The finite original one-floor house blueprint includes one native two-cell bed item within its reserved 16 by 16 footprint");
                helper.assertTrue(infrastructure.landReady(target.id()) && !InfrastructureServer.isReady(level, target.id())
                        && state.property(target.id()) == null && state.development(target.id()) == null && state.housing() == null
                        && InfrastructureGeneration.developmentClear(level, target, steps, 0),
                        "HOUSE/0 initially has only its original admitted land, with no paid prefix, deed, occupants or project");
                for (var person : state.civilians()) field(person, "routine", CityLifeState.Routine.SHELTERED);
                worker = state.civilians().stream().filter(c -> c.job() != CityLifeState.Job.STUDENT && c.job() != CityLifeState.Job.RETIRED
                        && c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(), source.id()) && worker.gold() == 200,
                        "One existing original engineer keeps its original 200-gold wallet and normal wage contract");
                field(worker, "location", source.id()); company = state.business(source.id());
                household = state.households().stream().filter(family -> family.home().equals(apartment.id()) && family.members().size() == 2
                        && !family.members().contains(worker.id()) && !family.members().contains(state.property(apartment.id()).owner().id()))
                        .min(Comparator.comparing(CityLifeState.Household::id)).orElseThrow();
                originalPeople = state.civilians().size(); originalGuests = Set.copyOf(state.property(apartment.id()).guests());
                originalGuestVersion = state.property(apartment.id()).version();
                sourceStock = (BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(sourceStock != null, "The original commissioned workshop exposes its actual native supplier barrel");
                preserveCommissioningTool();
                supermarketCustomer = addViewer(supermarket.entrance().offset(-3, 0, 0));
                restaurantCustomer = addViewer(restaurant.entrance().offset(-3, 0, 0));
                customer = addViewer(target.entrance().offset(0, 0, -4));
                addViewer(apartment.entrance().relative(apartment.facing().getOpposite(), 3), true);
                for (var viewer : viewers) viewer.state().golds = 100;
                capture("prepared_original_geometry");
            } catch (Exception | Error failure) { close(); throw failure; }
        }

        private void preserveCommissioningTool() {
            var nonempty = new ArrayList<Integer>();
            for (int slot = 0; slot < sourceStock.getContainerSize(); slot++) if (!sourceStock.getItem(slot).isEmpty()) nonempty.add(slot);
            helper.assertTrue(nonempty.size() == 1 && sourceStock.getItem(nonempty.getFirst()).is(Items.IRON_PICKAXE)
                    && sourceStock.getItem(nonempty.getFirst()).getCount() == 1 && sourceStock.getItem(nonempty.getFirst()).getComponentsPatch().isEmpty(),
                    "The original ORE workshop contributes exactly its actual finite commissioned iron pickaxe");
            commissioningStorage = new BlockPos(source.footprint().minX()+4, source.groundY()+1, source.footprint().maxZ()-3);
            commissioningStock = (BarrelBlockEntity)level.getBlockEntity(commissioningStorage);
            helper.assertTrue(commissioningStock != null && commissioningStock != sourceStock && commissioningStock.isEmpty(),
                    "A distinct original furnished barrel provides explicit custody for the existing tool");
            commissioningTool = sourceStock.removeItem(nonempty.getFirst(), 1); sourceStock.setChanged();
            commissioningStock.setItem(0, commissioningTool); commissioningStock.setChanged(); commissioningTool = commissioningTool.copy();
            helper.assertTrue(sourceStock.isEmpty() && ItemStack.isSameItemSameComponents(commissioningStock.getItem(0), commissioningTool),
                    "Native commissioning stock is transferred intact before declared blueprint inputs, never erased or recreated");
        }

        private void createPlans() throws ReflectiveOperationException {
            int x = 1_400_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(), 128) * 1_024;
            int z = 1_400_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(), 128) * 1_024;
            var countries = List.of(new Country(0, "Full house fixture", "Council", "Association",
                    new Bounds(x - 1_024, z - 1_024, x + 1_024, z + 1_024),
                    List.of(new City(0, "Declared household street", x + 8, z + 8, 64, true)), Policy.defaults()));
            var terrain = CityTerrainSurvey.survey(23, countries, (px,pz) -> new CityTerrainSurvey.Heights(72,72));
            var cities = CitySitePlan.of(23, terrain.countries()); var graph = RoadNetworkPlan.create(23, terrain.countries(), cities, terrain);
            int grade = InfrastructurePlan.initialCityGrade(terrain.decisions().getFirst());
            var facilities = new ArrayList<InfrastructurePlan.Facility>(); String housing = InfrastructurePlan.HOUSING_TEMPLATE_POLICY;
            facilities.add(facility(FacilityKind.WORKSHOP, x+24, z-8, grade, Direction.WEST, InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.HOUSE, x-16, z, grade, Direction.EAST, housing));
            facilities.add(facility(FacilityKind.SHOP, x+80, z+64, grade, Direction.NORTH, housing));
            facilities.add(facility(FacilityKind.GOVERNMENT, x+24, z+64, grade, Direction.NORTH, housing));
            facilities.add(facility(FacilityKind.SUPERMARKET, x-128, z+112, grade, Direction.NORTH, housing));
            facilities.add(facility(FacilityKind.RESTAURANT, x+128, z+112, grade, Direction.NORTH, housing));
            facilities.add(facility(FacilityKind.APARTMENT, x+24, z-48, grade, Direction.WEST, InfrastructurePlan.TEMPLATE_POLICY));
            facilities.sort(Comparator.comparing(InfrastructurePlan.Facility::id));
            var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class);
            constructor.setAccessible(true); plan = (InfrastructurePlan)constructor.newInstance(23L, cities.fingerprint(), graph.fingerprint(), facilities, List.of(), List.of());
            plan = RoadGradeAdmission.fit(plan, graph, cities, terrain, List.of(), terrain.countries());
            var access = RoadAccessPlanner.create(graph, List.of(), plan, terrain.countries(), terrain);
            road = RoadConstructionPlan.create(graph, cities, terrain, access, List.of(), (px,pz)->new CityTerrainSurvey.Heights(70,70));
            source = plan.repairSupplier().orElseThrow(); civic = ofKind(FacilityKind.GOVERNMENT); target = ofKind(FacilityKind.HOUSE);
            shop = ofKind(FacilityKind.SHOP); apartment = ofKind(FacilityKind.APARTMENT);
            supermarket = ofKind(FacilityKind.SUPERMARKET); restaurant = ofKind(FacilityKind.RESTAURANT);
            path = new RoadVehicleRoute(road).route(point(source), point(target)).orElseThrow();
            householdPath = new RoadVehicleRoute(road).route(point(apartment), point(target)).orElseThrow();
            helper.assertTrue(path.distance() == 25 && source.entrance().distSqr(target.entrance()) == 625
                    && householdPath.distance() > 16 && householdPath.distance() <= 192,
                    "Original road owners admit the 25-block local construction approach and a bounded genuine household itinerary");
        }

        private InfrastructurePlan.Facility ofKind(FacilityKind kind) {
            return plan.facilities().stream().filter(f -> f.kind() == kind).findFirst().orElseThrow();
        }

        @SuppressWarnings("unchecked") private void buildOriginalGeometry() throws ReflectiveOperationException {
            chunks.addAll(RoadConstructionServer.requiredChunks(path.points()));
            chunks.addAll(RoadConstructionServer.requiredChunks(householdPath.points()));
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
            helper.assertTrue(RoadConstructionServer.isReady(level, path.points()) && RoadConstructionServer.isReady(level, householdPath.points()), "Original physical road writes and exact chunk proofs satisfy both real approach and household route readiness");
        }

        private TestHunters addViewer(BlockPos position) throws Exception {
            return addViewer(position, false);
        }

        private TestHunters addViewer(BlockPos position, boolean apartmentLobby) throws Exception {
            var viewer = TestHunters.unawakened(helper); viewers.add(viewer);
            var feet = Vec3.atBottomCenterOf(position);
            if (apartmentLobby) {
                // The original westbound departure sweep must not contain its
                // stationary observer. Admit only this initial lobby stance.
                var bodyBox = viewer.player.getBoundingBox().move(feet.subtract(viewer.player.position()));
                var lobby = apartment.usableBounds();
                boolean insideLobby = position.equals(apartment.entrance().relative(apartment.facing().getOpposite(), 3))
                        && lobby.contains(bodyBox.minX, bodyBox.minY, bodyBox.minZ)
                        && lobby.contains(bodyBox.maxX, bodyBox.maxY, bodyBox.maxZ);
                boolean loaded = true, supported = true, outsideRoad = true;
                for (int x = Math.floorDiv((int)Math.floor(bodyBox.minX - 1), 16); x <= Math.floorDiv((int)Math.floor(bodyBox.maxX + 1), 16); x++)
                    for (int z = Math.floorDiv((int)Math.floor(bodyBox.minZ - 1), 16); z <= Math.floorDiv((int)Math.floor(bodyBox.maxZ + 1), 16); z++)
                        loaded &= level.hasChunk(x, z);
                for (int x = (int)Math.floor(bodyBox.minX); x < Math.ceil(bodyBox.maxX); x++)
                    for (int z = (int)Math.floor(bodyBox.minZ); z < Math.ceil(bodyBox.maxZ); z++) {
                        outsideRoad &= road.surface(x, z).isEmpty();
                        var support = new BlockPos(x, position.getY() - 1, z);
                        supported &= loaded && level.getBlockState(support).isFaceSturdy(level, support, Direction.UP)
                                && level.getFluidState(support).isEmpty();
                    }
                boolean clear = loaded && level.noCollision(viewer.player, bodyBox) && !level.containsAnyLiquid(bodyBox);
                helper.assertTrue(insideLobby && outsideRoad && loaded && supported && clear,
                        "The apartment observer begins inside its original supported clear lobby, outside the native departure road");
                apartmentObserverAdmission = Map.of("viewer", viewer.player.getUUID(), "feet", position(position), "body", box(bodyBox),
                        "entrance", position(apartment.entrance()), "inside_lobby", insideLobby, "outside_road_surface", outsideRoad,
                        "loaded", loaded, "full_support", supported, "no_collision", clear);
            }
            viewer.player.setPos(feet);
            level.addNewPlayer(viewer.player); society.registerPlayer(viewer.player);
            return viewer;
        }

        void start() {
            NativeFixtureReadiness.run(helper, "full_house_development_occupancy",
                    () -> NativeFixtureReadiness.ready(level, chunks, source.groundY() + 1)
                            && com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())
                            && society.data.isWorldAgeInitialized(), NATIVE_CYCLE_TICKS + BUILD_TICKS + OCCUPANCY_TICKS + 1,
                    () -> { try { step(); } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); } },
                    this::close, this::diagnostics);
        }

        private void createDemand() throws ReflectiveOperationException {
            helper.assertTrue(state.development() == null && state.housing() == null && state.business(shop.id()) == null,
                    "The declared prior shop begins without a fabricated demand counter or property");
            purchase(supermarketCustomer, supermarket, 16); purchase(restaurantCustomer, restaurant, 16);
            CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));
            var prior = state.development(); var priorSteps = DevelopmentBlueprint.steps(shop);
            helper.assertTrue(prior != null && prior.observedSales() == 128 && prior.cursor() == 0 && prior.worker() == null
                    && prior.escrow() == 5_000L + priorSteps.size() && priorSteps.size() == 393,
                    "Actual funded ordinary sales and original public funding admit the explicitly declared prior shop");
            var priorMaterials = new TreeMap<String,Integer>(); for(var step:priorSteps) priorMaterials.merge(itemKey(step.item()),1,Integer::sum);
            fillDeclaredInputs(priorMaterials); long before=state.totalGold();
            for(int i=0;i<priorSteps.size();i++) {
                var step=priorSteps.get(i); ItemStack consumed=ItemStack.EMPTY;
                for(int slot=0;slot<sourceStock.getContainerSize();slot++) if(sourceStock.getItem(slot).is(step.item())) {consumed=sourceStock.removeItem(slot,1);break;}
                helper.assertTrue(consumed.is(step.item()) && consumed.getCount()==1 && InfrastructureGeneration.placeDevelopmentStep(level,shop,step),
                        "The declared prior shop prefix consumes each finite original native item through the existing writer");
                field(prior,"cursor",i+1); field(prior,"escrow",prior.escrow()-1); field(company,"cash",company.cash()+1);
            }
            sourceStock.setChanged(); CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));
            helper.assertTrue(prior.commissioned() && sourceStock.isEmpty() && state.totalGold()==before && state.housing()==null
                    && InfrastructureServer.isReady(level,shop.id()) && state.civilians().size()==originalPeople,
                    "The declared completed prior shop receipt conserves all finite inputs and existing capital without creating a household");
            @SuppressWarnings("unchecked") var funds=(Map<Integer,Long>)value(state,"publicFunds");
            long beforeSavings=state.totalGold();
            for(var id:household.members()) {var member=state.civilian(id);long amount=6_200-member.gold();
                helper.assertTrue(amount>=0 && state.publicBalance(0)>=amount,"Declared household savings come from finite existing municipal accounts");
                funds.put(0,state.publicBalance(0)-amount);field(member,"gold",member.gold()+amount);
            }
            long beforeHold=household.members().stream().map(state::civilian).mapToLong(CityLifeState.Civilian::gold).sum();
            CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));project=state.development(target.id());
            helper.assertTrue(state.totalGold()==beforeSavings && state.housing()!=null && state.housing().household().equals(household.id())
                    && state.housing().members().equals(household.members()) && state.housing().heldGold()==12_000
                    && household.members().stream().map(state::civilian).mapToLong(CityLifeState.Civilian::gold).sum()==beforeHold-12_000
                    && project!=null && project.cursor()==0 && project.escrow()==EXPECTED_COMMITMENT && project.worker()==null
                    && project.anchor().equals(source.id()) && state.property(target.id())==null,
                    "Actual existing household savings fund the complete held deed and existing treasury funds only the zero-prefix house's labor");
            helper.assertTrue(state.households().stream().filter(f->f.id().equals(household.id())).findFirst().orElseThrow().equals(household)
                    && household.members().stream().allMatch(id->state.civilian(id).home().equals(apartment.id()))
                    && state.property(apartment.id()).guests().equals(originalGuests) && state.property(apartment.id()).version()==originalGuestVersion,
                    "The reservation changes no original identities, homes, apartment deed or guest permissions");
            fillDeclaredInputs(initialMaterials);EXPECTED_PICKUPS=expectedPickups();
            helper.assertTrue(sourceMaterials().equals(initialMaterials) && EXPECTED_PICKUPS>1 && InfrastructureGeneration.developmentClear(level,target,steps,0),
                    "The complete finite original house inventory is declared once while every unpaid house cell remains absent");
            demandCreated=true;demandCycle=CityLifeService.cycle(level.getServer());cycleWaitStarted=level.getGameTime();
            capture("declared_prior_shop_and_funded_zero_prefix_house");
        }

        private void fillDeclaredInputs(Map<String,Integer> inputs) {
            helper.assertTrue(sourceStock.isEmpty(),"New declared fixture inputs enter only an empty original supplier barrel");
            int slot=0;for(var entry:inputs.entrySet()) {Item item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.getKey()));
                for(int remaining=entry.getValue();remaining>0;) {int count=Math.min(item.getDefaultMaxStackSize(),remaining);
                    helper.assertTrue(slot<sourceStock.getContainerSize(),"The complete finite blueprint input fits actual original barrel slots");
                    sourceStock.setItem(slot++,new ItemStack(item,count));remaining-=count;}
            }sourceStock.setChanged();
        }
        private int expectedPickups() {
            var counts=new ArrayList<Integer>();var items=new ArrayList<Item>();
            for(int slot=0;slot<sourceStock.getContainerSize();slot++){var stack=sourceStock.getItem(slot);counts.add(stack.getCount());items.add(stack.getItem());}
            int cursor=0,result=0;while(cursor<steps.size()){var item=steps.get(cursor).item();int wanted=0;
                while(cursor+wanted<steps.size()&&wanted<64&&steps.get(cursor+wanted).item()==item)wanted++;
                int slot=0;while(slot<counts.size()&&(items.get(slot)!=item||counts.get(slot)==0))slot++;
                if(slot==counts.size())throw new IllegalStateException("Declared blueprint stock exhausted during bounded manifest accounting");
                int actual=Math.min(wanted,counts.get(slot));counts.set(slot,counts.get(slot)-actual);cursor+=actual;result++;
            }return result;
        }

        private void publish() throws ReflectiveOperationException {
            helper.assertTrue(project==state.development(target.id()) && project.cursor()==0 && project.worker()==null && cargoCount()==0
                    && project.escrow()==EXPECTED_COMMITMENT && worker.gold()==200 && worker.trip()==null && worker.destination().isEmpty()
                    && sourceMaterials().equals(initialMaterials) && state.housing().heldGold()==12_000,
                    "Preparation preserves the empty paid prefix, exact material custody, original worker wallet and funded household hold");
            buildCycle=CityLifeService.cycle(level.getServer());
            helper.assertTrue(buildCycle>demandCycle && level.getGameTime()-society.data.getLastSimulationTick()<=1,
                    "Construction begins just after a genuine original native cycle without clock edits or accelerated preparation");
            field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);state.density(3);
            body=publishBody(worker,source.entrance());initialPosition=body.position();previousPosition=initialPosition;
            int offset=0;for(var id:household.members()) {
                var member=state.civilian(id);var feet=apartment.entrance().offset(0,0,offset++);
                var resident=publishBody(member,feet);residentBodies.put(id,resident);residentPrevious.put(id,resident.position());residentInitial.put(id,resident.position());
                residentTravelled.put(id,0D);residentMovementTick.put(id,level.getGameTime());residentNativeExitDistance.put(id,0D);residentGold.put(id,member.gold());residentBaselineFlow.put(id,transportFlow(new Actor(ActorKind.CIVILIAN,id)));residentTickets.put(id,new HashSet<>());
                residentNavigationObservations.put(id,NativeWalkNavigationObservation.register(resident,
                        ()->originalWalkingTicket(id),()->walkingNavigationContext(id),walkingNavigationDeclaration()));
            }
            started=level.getGameTime();baselineGold=state.totalGold();baselinePublic=state.publicBalance(0);baselineInflow=state.externalInflow();baselineOutflow=state.externalOutflow();
            baselineSupplierValue=company.cash()+company.totalWages()+stockValue(company);baselineStockValue=stockValue();baselineWages=company.totalWages();baselineSupplierSales=company.totalSales();
            baselineMoney=moneyBoundary();observedMoney=baselineMoney;baselineWorkerFlow=transportFlow(new Actor(ActorKind.CIVILIAN,worker.id()));baselineCivilianFlow=civilianFlow();
            SocietyServices.state(level.getServer()).commerce().lots().forEach(lot->knownLots.add(lot.id));precedingBuyerAccounts=buyerAccounts();precedingGoods=Map.copyOf(company.stock());
            precedingSourceSales=company.totalSales();precedingRestockCycle=number(company,"lastRestockCycle");observeMovement();capture("published_once_at_fresh_native_cycle");
        }
        private Villager publishBody(CityLifeState.Civilian person,BlockPos feet) throws ReflectiveOperationException {
            Villager entity=household.members().contains(person.id())?new NativeJourneyVillager(level,state):EntityType.VILLAGER.create(level);helper.assertTrue(entity!=null,"An existing identity receives its one native body");
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
            helper.assertTrue((Boolean)safe.invoke(null,level,feet,entity),"Only a loaded original supported initial stance admits this body");
            entity.setUUID(person.id());entity.setPersistenceRequired();entity.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);entity.setPos(Vec3.atBottomCenterOf(feet));
            helper.assertTrue(level.addFreshEntity(entity)&&level.getEntity(person.id())==entity&&!entity.isNoAi()&&!entity.isNoGravity(),
                    "Initial publication uses the original UUID and ordinary native AI/gravity exactly once");return entity;
        }

        private void step() throws ReflectiveOperationException {
            if(closed)return;long now=level.getGameTime();
            if(!demandCreated){createDemand();return;}
            if(body==null){
                helper.assertTrue(worker.gold()==200 && project.cursor()==0 && project.worker()==null && cargoCount()==0 && !project.commissioned(),
                        "No paid house work, native wage or cargo appears before actual single publication");
                if(CityLifeService.cycle(level.getServer())<=demandCycle){
                    helper.assertTrue(now-cycleWaitStarted<NATIVE_CYCLE_TICKS,"Original next-cycle preparation exceeded its declared24,000 ticks: "+diagnostics());
                    if((now-cycleWaitStarted)%1_000==0)capture("waiting_for_original_native_cycle");return;
                }
                helper.assertTrue(now-cycleWaitStarted<=NATIVE_CYCLE_TICKS,"Actual native preparation retains its fixed24,000-tick bound");publish();return;
            }
            observeMovement();observeResidents();
            helper.assertTrue(level.getEntity(worker.id())==body && body.isAlive()&&!body.isRemoved(),"The same original engineer survives the full native construction and occupancy component");
            boolean construction=commissionedTick<0;
            if(construction){
                helper.assertTrue(now-started<BUILD_TICKS && CityLifeService.cycle(level.getServer())==buildCycle,
                        "All original house steps and deed settlement must fit the new unchanged23,999-tick single-cycle construction window: "+diagnostics());
                helper.assertTrue(!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity(),"Construction retains ordinary independent native movement and gravity");
                double movement=body.position().distanceTo(previousPosition);walked+=movement;largestStep=Math.max(largestStep,movement);
                helper.assertTrue(movement<=1.5,"Construction rejects body repositioning or synthetic arrival on every actual tick: "+movement);
                helper.assertTrue(worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id()),
                        "The original nearest commissioned source anchor keeps house construction local without fare or wallet restrictions");
            }
            helper.assertTrue(state.development(target.id())==project && state.development().commissioned() && project.repairIndex()==-1 && !cargoReturn()
                    &&(project.commissioned()?project.worker()==null:project.worker()==null||worker.id().equals(project.worker())),
                    "The same bounded house receipt follows the retained original shop and sole eligible engineer without a fabricated repair");
            observeWorkshopTransactions();observedMoney=moneyBoundary();assertCityMoney();
            if(construction)helper.assertTrue(observedMoney.total()==baselineMoney.total(),
                    "Every construction tick conserves the original complete native-wallet, city and escrow money boundary");
            int cursor=project.cursor(),carried=cargoCount();String carriedItem=cargoItem();assertMaterials(cursor,carriedItem,carried);
            if(carried>previousCargo){
                helper.assertTrue(previousCargo==0&&cursor==observedCursor&&worker.id().equals(project.worker())
                        &&body.distanceToSqr(Vec3.atCenterOf(MunicipalRepairSupply.locker(source)))<=36,
                        "An actual native source visit removes one finite stack into this existing house project's unpaid custody");
                pickups++;capture("native_house_material_pickup");
            }
            if(cursor!=observedCursor){
                helper.assertTrue(cursor==observedCursor+1&&previousCargo>0&&carried==previousCargo-1&&previousCargoItem.equals(itemKey(steps.get(observedCursor).item()))
                        &&worker.id().equals(precedingWorker)&&(project.commissioned()?project.worker()==null:worker.id().equals(project.worker())),
                        "One actual native house placement consumes one already-carried original item and advances exactly one retained step");
                long paid=number(project,"lastBuildTick");helper.assertTrue(paid>=now-1&&paid<=now&&(lastPlacement<0||paid-lastPlacement>=20),
                        "Every real house labor credit preserves the original20-tick placement cadence");
                var placed=steps.get(observedCursor);helper.assertTrue(visibleFrom(previousPosition,placed.position())||visibleFrom(body.position(),placed.position()),
                        "The same original worker physically attends each placement within unchanged native sight and six-block reach");
                for(var cell:placed.cells())helper.assertTrue(DevelopmentBlueprint.matchesInstalled(level.getBlockState(cell.position()),cell.state())
                        &&(!cell.state().hasBlockEntity()||level.getBlockEntity(cell.position())!=null&&!level.getBlockEntity(cell.position()).isRemoved()),
                        "Each paid original native house cell, including both bed halves, survives with its required block entity");
                lastPlacement=paid;observedCursor=cursor;capture("native_paid_house_placement");
            }
            helper.assertTrue(project.escrow()==(project.commissioned()?0:EXPECTED_COMMITMENT-cursor)
                    &&ItemStack.isSameItemSameComponents(commissioningStock.getItem(0),commissioningTool)&&commissioningStock.getItem(0).getCount()==1,
                    "Original labor escrow and the separately retained finite commissioned tool remain exact throughout");
            if(construction){
                long settled=observedMoney.settledCountryZero()-baselineMoney.settledCountryZero();
                helper.assertTrue(company.cash()+company.totalWages()+stockValue(company)==baselineSupplierValue+cursor+verifiedWorkshopSales-verifiedWorkshopCost
                        &&company.totalSales()==baselineSupplierSales+verifiedWorkshopSales
                        &&state.publicBalance(0)==baselinePublic+stockValue()-baselineStockValue+verifiedWorkshopCost+settled+(state.housing().purchased()?12_000:0)
                        &&company.totalWages()-baselineWages==worker.gold()-200,
                        "Existing labor, wages, paid supply stock and the once-settled12,000 deed conserve their original accounts");
            }
            if(!project.commissioned())helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&state.property(target.id())==null
                    &&state.business(target.id())==null&&state.housing().heldGold()==12_000&&!state.housing().purchased()&&!state.housing().occupied(),
                    "No partial physical house can settle the reserved deed, become ready, expose occupants or create business capital");
            previousPosition=body.position();previousCargo=carried;previousCargoItem=carriedItem;precedingWorker=project.worker();
            if((now-started)%100==0)capture(project.commissioned()?"waiting_for_real_household_arrivals":"building_house");
            if(!project.commissioned())return;
            if(commissionedTick<0){
                commissionedTick=now;helper.assertTrue(cursor==EXPECTED_STEPS&&observedCursor==EXPECTED_STEPS&&pickups==EXPECTED_PICKUPS&&carried==0
                        &&sourceMaterials().values().stream().allMatch(v->v==0)&&worker.gold()==245&&company.totalWages()==baselineWages+45
                        &&walked>100&&state.housing().purchased()&&state.housing().heldGold()==0&&!state.housing().occupied(),
                        "The original engineer builds every house step from finite actual pickups, earns one unchanged45-gold wage, and settles the original funded deed");
                helper.assertTrue(InfrastructureGeneration.developmentClear(level,target,steps,steps.size())&&InfrastructureServer.isReady(level,target.id())
                        &&state.property(target.id())!=null&&state.business(target.id())==null&&state.civilians().size()==originalPeople
                        &&state.housing().members().equals(household.members()),
                        "Original completed-blueprint and property owners commission empty HOUSE/0 with the same existing people and no business money");
                capture("native_house_commissioned_and_deed_settled");
            }
            helper.assertTrue(now-commissionedTick<OCCUPANCY_TICKS,"Both original residents must physically arrive within the independent2,400-tick occupancy window: "+diagnostics()
                    +(now-commissionedTick>=OCCUPANCY_TICKS?"/resident_entries="+residentEntryOperands():""));
            if(!state.housing().occupied()){
                helper.assertTrue(state.households().stream().filter(f->f.id().equals(household.id())).findFirst().orElseThrow().equals(household)
                        &&household.members().stream().allMatch(id->state.civilian(id).home().equals(apartment.id()))
                        &&state.property(apartment.id()).guests().equals(originalGuests)&&state.property(apartment.id()).version()==originalGuestVersion,
                        "Until the all-member native witness, the original home identity and every original apartment permission remain intact");return;
            }
            var moved=state.households().stream().filter(f->f.id().equals(household.id())).findFirst().orElseThrow();
            var remaining=new HashSet<>(originalGuests);remaining.removeAll(household.members());
            helper.assertTrue(moved.id().equals(household.id())&&moved.members().equals(household.members())&&moved.home().equals(target.id())
                    &&state.property(apartment.id()).guests().equals(remaining)&&state.property(apartment.id()).version()==originalGuestVersion+1
                    &&state.property(target.id()).owner().equals(new CityLifeState.Owner(CityLifeState.OwnerKind.CIVILIAN,household.members().getFirst()))
                    &&state.property(target.id()).guests().containsAll(household.members())&&state.civilians().size()==originalPeople,
                    "Only the actual all-member arrival migrates the original household and removes its own old guest access, without replacing any identity");
            for(var id:household.members()){
                var person=state.civilian(id);var resident=residentBodies.get(id);
                helper.assertTrue(person.home().equals(target.id())&&person.location().equals(target.id())
                        &&residentInsideTick.getOrDefault(id,-1L)>=now-1&&residentTravelled.get(id)>16
                        &&residentTickets.get(id).stream().map(t->TransportService.trip(level.getServer(),t)).anyMatch(t->t!=null&&t.status()==Status.ARRIVED),
                        "Each same-UUID original resident completes a real original ticket and physically enters the completed house");
            }
            helper.assertTrue(MunicipalPowerService.reading(level.getServer(),target.id()).available()&&MunicipalWaterService.reading(level.getServer(),target.id()).available()
                    &&CityLifeCodec.decode(CityLifeCodec.encode(state)).housing().occupied(),
                    "Actual occupied housing retains original utility service and a strict owner checkpoint");
            passed=true;capture("complete_original_household_occupancy");close();helper.succeed();
        }

        private TransportFlow civilianFlow(){long paid=0,refunded=0;for(var entry:transportFlows().entrySet())if(entry.getKey().kind()==ActorKind.CIVILIAN){paid=Math.addExact(paid,entry.getValue().paid());refunded=Math.addExact(refunded,entry.getValue().refunded());}return new TransportFlow(paid,refunded);}
        private void assertCityMoney(){
            long settled=observedMoney.settledCountryZero()-baselineMoney.settledCountryZero();var flows=civilianFlow();
            long paid=flows.paid()-baselineCivilianFlow.paid(),refunded=flows.refunded()-baselineCivilianFlow.refunded();
            helper.assertTrue(state.totalGold()==baselineGold+settled+verifiedWorkshopSales-paid+refunded
                    &&state.externalInflow()==baselineInflow+settled+verifiedWorkshopSales+refunded&&state.externalOutflow()==baselineOutflow+paid,
                    "City money changes only through exact paid original route receipts, joined actual workshop shipments and civilian fare/refund custody");
        }
        /** Independent read-only join of original ticket, logical actor,
         * actual body and physical vehicle. Original boarding controls walking
         * AI while seated; that native behavior is not a fixture bypass. */
        private boolean ownedResidentRide(net.minecraft.world.entity.npc.Villager body,CityLifeState.Civilian person){
            if(person==null||person.trip()==null||body==null||!body.isPassenger())return false;
            var transport=TransportService.state(level.getServer());var ticket=transport==null?null:transport.trip(person.trip());
            if(ticket==null||ticket.terminal()||!ticket.materialized()||ticket.vehicle()==null
                    ||!ticket.actor().equals(new Actor(ActorKind.CIVILIAN,person.id()))
                    ||!body.getPersistentData().hasUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG)
                    ||!ticket.id().equals(body.getPersistentData().getUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG)))return false;
            var route=transport.route(ticket.currentRoute());var registration=transport.vehicle(ticket.vehicle());var nativeVehicle=body.getVehicle();
            if(route==null||!Set.of(Mode.TAXI,Mode.BUS,Mode.CAR).contains(route.mode())||registration==null
                    ||registration.status()!=VehicleStatus.TRAVELLING||nativeVehicle==null||nativeVehicle.isRemoved()
                    ||!com.huntersandgates.transport.vehicle.AutomobilityAdapter.supported(nativeVehicle)
                    ||!registration.entityId().equals(nativeVehicle.getUUID())||level.getEntity(registration.entityId())!=nativeVehicle
                    ||!nativeVehicle.getPassengers().contains(body)
                    ||!nativeVehicle.getPersistentData().hasUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.VEHICLE_TAG)
                    ||!registration.id().equals(nativeVehicle.getPersistentData().getUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.VEHICLE_TAG))
                    ||!nativeVehicle.getPersistentData().hasUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG))return false;
            UUID primaryId=nativeVehicle.getPersistentData().getUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG);
            if(!com.huntersandgates.transport.service.TransportState.sharedRoad(registration))
                return ticket.id().equals(registration.trip())&&ticket.id().equals(primaryId);
            // The original shared bus has no registration.trip. Its native
            // marker names the original primary passenger, not every rider.
            var primary=transport.trip(primaryId);
            return registration.trip()==null&&route.mode()==Mode.BUS&&primary!=null&&!primary.terminal()&&primary.materialized()
                    &&registration.id().equals(primary.vehicle())&&primary.currentRoute().equals(ticket.currentRoute())
                    &&primary.departureCycle()==ticket.departureCycle();
        }
        private void observeResidents(){
            var transport=TransportService.state(level.getServer());
            for(var id:household.members()){
                var resident=residentBodies.get(id);var person=state.civilian(id);
                helper.assertTrue(resident!=null&&level.getEntity(id)==resident&&resident.isAlive()&&!resident.isRemoved()&&!resident.isNoGravity()
                                &&(!resident.isNoAi()||ownedResidentRide(resident,person)),
                        "Each original household UUID retains its initial living native body and gravity, with ordinary walking AI or verified original native passenger control");
                helper.assertTrue(resident instanceof NativeJourneyVillager,"The resident keeps its original one-time native observation body");
                var movementFrame=((NativeJourneyVillager)resident).movement(residentPrevious.get(id),residentMovementTick.get(id));
                helper.assertTrue(movementFrame.valid(),"A resident native exit must join its exact prior owned seat, native event and new paid ARRIVED receipt: "+movementFrame);
                double movement=movementFrame.ordinaryDistance();residentTravelled.merge(id,movement,Double::sum);
                residentNativeExitDistance.merge(id,movementFrame.nativeExitDistance(),Double::sum);residentPrevious.put(id,resident.position());residentMovementTick.put(id,level.getGameTime());
                if(person.trip()!=null){var trip=transport.trip(person.trip());helper.assertTrue(trip!=null&&trip.actor().equals(new Actor(ActorKind.CIVILIAN,id))&&state.housing().purchased()
                        &&(state.housing().occupied()||trip.origin().equals(apartment.id())&&trip.destination().equals(target.id())),
                        "The original household itinerary begins only after its deed; after occupancy the same actor may resume ordinary paid travel");
                    if(trip.origin().equals(apartment.id())&&trip.destination().equals(target.id()))residentTickets.get(id).add(trip.id());
                }
                boolean arrivedAtHouse=residentTickets.get(id).stream().map(transport::trip).anyMatch(t->t!=null&&t.status()==Status.ARRIVED);
                for(var ticketId:residentTickets.get(id)){
                    var ticket=transport.trip(ticketId);if(ticket==null||ticket.status()!=Status.ARRIVED)continue;
                    var route=transport.route(ticket.currentRoute());
                    helper.assertTrue(route!=null&&(!Set.of(Mode.TAXI,Mode.BUS,Mode.CAR).contains(route.mode())
                                    ||((NativeJourneyVillager)resident).observedArrival(ticket.id())),
                            "Every paid native road arrival joins this original resident's actual exit and exact terminal receipt; ARRIVED alone cannot create a physical entry witness");
                }
                // Native vehicle exit alone is never a foot entry, including
                // an exit that happens to end inside the completed house.
                if(arrivedAtHouse&&!resident.isPassenger()&&resident.onGround()&&target.usableBounds().contains(resident.position())
                        &&!target.usableBounds().contains(movementFrame.ordinaryStart())&&movement>0)
                    residentFootEntryTick.put(id,level.getGameTime());
                if(resident.onGround()&&target.usableBounds().contains(resident.position())&&arrivedAtHouse
                        &&residentFootEntryTick.containsKey(id))residentInsideTick.put(id,level.getGameTime());
                if(resident.isPassenger())helper.assertTrue(person.trip()!=null&&transport.trip(person.trip()).materialized()&&ownedResidentRide(resident,person),
                        "Any original paid ride retains the exact visible resident, native materialized ticket and its original registered vehicle");
                var flow=transportFlow(new Actor(ActorKind.CIVILIAN,id));var before=residentBaselineFlow.get(id);
                helper.assertTrue(person.gold()==residentGold.get(id)-(flow.paid()-before.paid())+(flow.refunded()-before.refunded()),
                        "Each original household wallet pays its real selected fares and receives only actual original refunds after the held deed");
            }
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
                        || lot.status != CommerceState.LotStatus.STORED || lot.createdCycle != CityLifeService.cycle(level.getServer())
                        || lot.lastActionCycle != CityLifeService.cycle(level.getServer()) || lot.reserve != 0 || lot.bid != 0 || lot.bidder != null || lot.equipped) continue;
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
                helper.assertTrue(restock == precedingRestockCycle ? delivered == 0 : restock == CityLifeService.cycle(level.getServer()) && delivered >= 0 && delivered <= 8,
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
            row.put("residents",residentObservations());
            row.put("position", vector(body.position())); row.put("preceding_observed_position", previousPosition == null ? List.of() : vector(previousPosition));
            row.put("observed_tick_displacement", previousPosition == null ? 0 : body.position().distanceTo(previousPosition));
            row.put("delta_movement", vector(body.getDeltaMovement())); row.put("on_ground", body.onGround());
            row.put("alive", body.isAlive()); row.put("removed", body.isRemoved()); row.put("passenger", body.isPassenger());
            row.put("engineer_body", residentBodyObservation(body));
            row.put("engineer_registered_body", residentBodyObservation(level.getEntity(worker.id())));
            row.put("engineer_native_ride", residentRideObservation(body,worker));
            row.put("native_activity", activityObservation());
            var damage=damageObservation();row.put("native_last_damage",damage);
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
            observeDamageBoundary(row,damage);
            movementRowsObserved++;
            movementTail.addLast(row); while (movementTail.size() > 256) movementTail.removeFirst();
        }

        /** Preserve already-recorded worker operands independently of the much
         * larger household/economy receipt. This performs no new native query,
         * admission, movement observation or capture; retained values are the
         * exact original sample values, with explicit row/byte omissions. */
        private void retainConstructionOperands(){
            try{
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("status","diagnostic_only");
                row.put("scope","Bounded selections from original worker movement and progress samples before cleanup; not a new gameplay observation or acceptance receipt.");
                row.put("source",System.getProperty("huntersgates.roadHandlingSource","local"));row.put("fixture_passed",passed);
                row.put("stage",lastStage);row.put("started_tick",started);row.put("build_tick_limit",BUILD_TICKS);
                row.put("last_paid_placement_tick",lastPlacement);row.put("construction_finished_tick",commissionedTick);
                row.put("expected_steps",EXPECTED_STEPS);row.put("pickups",pickups);row.put("walked",walked);row.put("largest_tick_step",largestStep);
                var finalProject=new LinkedHashMap<String,Object>();finalProject.put("present",project!=null);
                if(project!=null){
                    finalProject.put("cursor",project.cursor());finalProject.put("worker",project.worker());
                    finalProject.put("escrow",project.escrow());finalProject.put("commissioned",project.commissioned());
                    finalProject.put("repair_index",project.repairIndex());
                    try{finalProject.put("cargo_item",cargoItem());finalProject.put("cargo_count",cargoCount());finalProject.put("cargo_return",cargoReturn());}
                    catch(ReflectiveOperationException unreadable){finalProject.put("cargo_read_error",unreadable.toString());}
                }
                row.put("final_project",finalProject);row.put("movement_rows_observed",movementRowsObserved);
                row.put("movement_rows_evicted_before_retained_ring",Math.max(0,movementRowsObserved-movementTail.size()));
                row.put("movement",constructionRows(new ArrayList<>(movementTail),CONSTRUCTION_MOVEMENT_FIELDS,256,3*1024*1024,
                        Math.max(0,movementRowsObserved-movementTail.size()),false));
                row.put("native_progress_milestones",constructionRows(trace,CONSTRUCTION_PROGRESS_FIELDS,64,2*1024*1024,0,true));
                row.put("latest_progress",constructionRows(trace,CONSTRUCTION_PROGRESS_FIELDS,32,2*1024*1024,0,false));
                var folder=Path.of("housing-journey-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve("house-construction-observations.json"),new GsonBuilder().create().toJson(row));
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve bounded house construction operands",failure);}
        }
        private static Map<String,Object> constructionRows(List<Map<String,Object>> samples,List<String> fields,
                                                            int limit,int byteLimit,long firstIndex,boolean milestones){
            var rows=new ArrayList<Map<String,Object>>();var gson=new GsonBuilder().create();
            int eligible=0,selected=0,byteOmissions=0;long bytes=0;
            for(int i=samples.size()-1;i>=0;i--){
                var original=samples.get(i);
                if(milestones&&!String.valueOf(original.get("stage")).startsWith("native_"))continue;
                eligible++;if(selected>=limit)continue;selected++;
                var sample=new LinkedHashMap<String,Object>();sample.put("original_sample_index",firstIndex+i);
                for(var field:fields)if(original.containsKey(field))sample.put(field,original.get(field));
                int size=gson.toJson(sample).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                if(bytes+size>byteLimit){byteOmissions++;continue;}
                bytes+=size;rows.add(sample);
            }
            Collections.reverse(rows);var result=new LinkedHashMap<String,Object>();
            result.put("source_sample_count",samples.size());result.put("eligible_sample_count",eligible);
            result.put("source_rows_outside_selected_scope",samples.size()-eligible);result.put("selected_fields",fields);
            result.put("row_limit",limit);result.put("row_payload_byte_limit",byteLimit);result.put("retained_row_payload_bytes",bytes);
            result.put("rows_omitted_by_row_limit",Math.max(0,eligible-limit));result.put("rows_omitted_by_byte_limit",byteOmissions);
            result.put("rows_retained",rows.size());result.put("rows",rows);return result;
        }

        private void observeDamageBoundary(Map<String,Object> movement,Map<String,Object> damage){
            float health=body.getHealth();var stamp=damage.get("stamp");
            boolean drop=Float.isFinite(observedDamageHealth)&&health<observedDamageHealth;
            boolean newDamage=Boolean.TRUE.equals(damage.get("present"))&&stamp instanceof Number number&&number.longValue()!=observedDamageStamp;
            boolean largeStep=commissionedTick<0&&previousPosition!=null&&body.position().distanceTo(previousPosition)>1.5;
            if(drop||newDamage||largeStep){
                var row=new LinkedHashMap<String,Object>();row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);
                row.put("health_drop",drop);row.put("new_retained_damage",newDamage);row.put("displacement_exceeds_original_guard",largeStep);
                row.put("preceding_health",Float.isFinite(observedDamageHealth)?observedDamageHealth:"unobserved");
                row.put("native_last_damage",damage);row.put("worker",collisionEntityObservation(body));
                row.put("routine",worker.routine().name());row.put("cursor",project.cursor());row.put("stage",lastStage);
                row.put("preceding_observed_position",movement.get("preceding_observed_position"));
                row.put("observed_tick_displacement",movement.get("observed_tick_displacement"));
                if(!movementTail.isEmpty()){
                    var previous=movementTail.peekLast();row.put("preceding_sample_tick",previous.get("tick"));
                    row.put("preceding_delta_movement",previous.get("delta_movement"));row.put("preceding_body_box",previous.get("body_box"));
                }
                row.put("nearby_native_automobiles",automobileObservations());
                damageEventCount++;damageEvents.addLast(row);while(damageEvents.size()>DAMAGE_EVENT_LIMIT)damageEvents.removeFirst();
            }
            observedDamageHealth=health;if(stamp instanceof Number number)observedDamageStamp=number.longValue();
        }

        private void retainDamageOperands(){
            try{
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("status","diagnostic_only");
                row.put("scope","Bounded pre-assert native damage/vehicle observations. No damage-event interception, collision attribution or acceptance claim.");
                row.put("source",System.getProperty("huntersgates.roadHandlingSource","local"));row.put("fixture_passed",passed);
                row.put("tick",level.getGameTime());row.put("stage",lastStage);row.put("events_observed",damageEventCount);
                row.put("events_omitted",Math.max(0,damageEventCount-damageEvents.size()));row.put("events",List.copyOf(damageEvents));
                row.put("limits",Map.of("events",DAMAGE_EVENT_LIMIT,"automobile_radius",AUTOMOBILE_RADIUS,"automobiles",AUTOMOBILE_LIMIT,
                        "hitboxes_per_automobile",HITBOX_LIMIT,"passengers_per_automobile",PASSENGER_LIMIT));
                var folder=Path.of("housing-journey-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve("house-damage-observations.json"),new GsonBuilder().setPrettyPrinting().create().toJson(row));
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve bounded house damage operands",failure);}
        }

        /** The native getLastDamageSource getter expires its retained field.
         * Read the original fields instead, including their age, so this
         * observation cannot clear or extend the native damage record. */
        private Map<String,Object> damageObservation(){
            var row=new LinkedHashMap<String,Object>();
            row.put("scope","Raw native retained damage fields, not a new damage event or an inferred attacker.");
            var raw=diagnosticField(body,"lastDamageSource");var stamp=diagnosticField(body,"lastDamageStamp");
            row.put("stamp",stamp);row.put("last_hurt",diagnosticField(body,"lastHurt"));
            row.put("hurt_time",diagnosticField(body,"hurtTime"));row.put("health",body.getHealth());
            if(stamp instanceof Number number){long age=level.getGameTime()-number.longValue();
                row.put("age_ticks",age);row.put("past_native_40_tick_getter_expiry",age>40);}
            row.put("present",raw instanceof DamageSource);
            if(!(raw instanceof DamageSource damage)){row.put("read_status",String.valueOf(raw));return row;}
            try{
                row.put("type",damage.typeHolder().unwrapKey().map(key->key.location().toString()).orElse("unregistered"));
                row.put("message_id",damage.getMsgId());row.put("is_direct",damage.isDirect());
                row.put("direct_entity",collisionEntityObservation(damage.getDirectEntity()));
                row.put("causing_entity",collisionEntityObservation(damage.getEntity()));
                var point=damage.getSourcePosition();row.put("source_position_now",point==null?List.of():vector(point));
            }catch(RuntimeException failure){row.put("observation_error",failure.toString());}
            return row;
        }

        /** Spatial reads of already-loaded entities only. Optional provider
         * types stay out of this holder's linkage; its public hitbox list and
         * original scalar fields are inspected without ticking any vehicle.
         * Candidate identity comes from the original registered entity types.
         * Derived boxes describe this snapshot, not an intercepted collision. */
        private Map<String,Object> automobileObservations(){
            var result=new LinkedHashMap<String,Object>();
            result.put("scope","Current native automobile/hitbox snapshot; proximity or derived intersection alone does not identify a damage event.");
            result.put("radius",AUTOMOBILE_RADIUS);result.put("vehicle_limit",AUTOMOBILE_LIMIT);result.put("hitbox_limit",HITBOX_LIMIT);
            var area=body.getBoundingBox().inflate(AUTOMOBILE_RADIUS);result.put("query_box",box(area));
            boolean loaded=true;
            for(int x=Math.floorDiv((int)Math.floor(area.minX),16);loaded&&x<=Math.floorDiv((int)Math.floor(area.maxX),16);x++)
                for(int z=Math.floorDiv((int)Math.floor(area.minZ),16);z<=Math.floorDiv((int)Math.floor(area.maxZ),16);z++)
                    if(level.getChunkSource().getChunkNow(x,z)==null){loaded=false;break;}
            result.put("loaded",loaded);if(!loaded)return result;
            try{
                var candidates=level.getEntities(body,area,entity->registeredNativeType(entity,AUTOMOBILE_TYPE)||registeredNativeType(entity,HITBOX_TYPE));
                result.put("matching_entities",candidates.size());var vehicles=new TreeMap<UUID,Entity>();
                var errors=new ArrayList<String>();int missingParents=0;
                for(var entity:candidates){
                    Object parent=registeredNativeType(entity,AUTOMOBILE_TYPE)?entity:diagnosticMethod(entity,"automobile");
                    if(parent instanceof Entity vehicle&&registeredNativeType(vehicle,AUTOMOBILE_TYPE))vehicles.putIfAbsent(vehicle.getUUID(),vehicle);
                    else{missingParents++;if(errors.size()<AUTOMOBILE_LIMIT)errors.add(String.valueOf(parent));}
                }
                result.put("unresolved_hitbox_parents",missingParents);result.put("parent_read_errors",errors);
                result.put("vehicle_count",vehicles.size());result.put("vehicles_omitted",Math.max(0,vehicles.size()-AUTOMOBILE_LIMIT));
                var rows=new ArrayList<Map<String,Object>>();
                for(var vehicle:vehicles.values().stream().limit(AUTOMOBILE_LIMIT).toList()){
                    var row=collisionEntityObservation(vehicle);
                    row.put("horizontal_speed",diagnosticField(vehicle,"hSpeed"));row.put("vertical_speed",diagnosticField(vehicle,"vSpeed"));
                    var velocity=diagnosticField(vehicle,"lastVelocity");row.put("native_last_velocity",velocity instanceof Vec3 point?vector(point):String.valueOf(velocity));
                    var input=diagnosticField(vehicle,"input");var inputRow=new LinkedHashMap<String,Object>();
                    if(input instanceof String)inputRow.put("read_status",input);
                    else for(var field:List.of("accelerating","braking","steering"))inputRow.put(field,diagnosticField(input,field));
                    row.put("native_input",inputRow);
                    var attachment=diagnosticField(vehicle,"frontAttachment");var attachmentRow=new LinkedHashMap<String,Object>();
                    if(attachment instanceof String)attachmentRow.put("read_status",attachment);
                    else{
                        attachmentRow.put("type",attachment.getClass().getName());
                        if(attachment.getClass().getName().equals("com.huntersandgates.transport.vehicle.CityAutopilotAttachment"))
                            for(var field:List.of("stopReason","blockingVehicle","target","commandUntil","stop","commandedTargetSpeed")){
                                var value=diagnosticField(attachment,field);attachmentRow.put(field,value instanceof Vec3 point?vector(point):value);
                            }
                    }
                    row.put("front_attachment",attachmentRow);
                    row.put("driver",collisionEntityObservation(vehicle.getControllingPassenger()));
                    var passengers=vehicle.getPassengers();row.put("passenger_count",passengers.size());
                    row.put("passengers_omitted",Math.max(0,passengers.size()-PASSENGER_LIMIT));
                    row.put("passengers",passengers.stream().limit(PASSENGER_LIMIT).map(this::collisionEntityObservation).toList());
                    var hitboxes=diagnosticField(vehicle,"hitboxes");
                    if(hitboxes instanceof List<?> boxes){
                        row.put("hitbox_count",boxes.size());row.put("hitboxes_omitted",Math.max(0,boxes.size()-HITBOX_LIMIT));
                        var samples=new ArrayList<Map<String,Object>>();
                        for(int i=0;i<Math.min(HITBOX_LIMIT,boxes.size());i++){
                            var sample=new LinkedHashMap<String,Object>();sample.put("index",i);var hitbox=boxes.get(i);
                            if(hitbox instanceof Entity entity){
                                sample.put("native_body",collisionEntityObservation(entity));
                                if(velocity instanceof Vec3 point){
                                    var shifted=entity.getBoundingBox().move(point.scale(.5));
                                    sample.put("query_box_from_current_snapshot",box(shifted));
                                    sample.put("intersects_current_worker",shifted.intersects(body.getBoundingBox()));
                                    if(previousPosition!=null)sample.put("intersects_previous_worker_pose",shifted.intersects(
                                            body.getBoundingBox().move(previousPosition.subtract(body.position()))));
                                }
                            }else sample.put("unreadable",String.valueOf(hitbox));
                            samples.add(sample);
                        }
                        row.put("hitboxes",samples);
                    }else row.put("hitbox_read_error",String.valueOf(hitboxes));
                    rows.add(row);
                }
                result.put("vehicles",rows);
            }catch(RuntimeException|LinkageError failure){result.put("observation_error",failure.toString());}
            return result;
        }
        private Map<String,Object> collisionEntityObservation(Entity entity){
            var row=new LinkedHashMap<String,Object>();row.put("present",entity!=null);if(entity==null)return row;
            row.put("uuid",entity.getUUID());row.put("object_identity",System.identityHashCode(entity));row.put("entity_tick",entity.tickCount);
            row.put("type",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());row.put("position",vector(entity.position()));
            row.put("delta_movement",vector(entity.getDeltaMovement()));row.put("box",box(entity.getBoundingBox()));
            row.put("alive",entity.isAlive());row.put("removed",entity.isRemoved());row.put("registered",level.getEntity(entity.getUUID())==entity);
            row.put("passenger",entity.isPassenger());row.put("on_ground",entity.onGround());
            if(entity instanceof LivingEntity living)row.put("health",living.getHealth());
            return row;
        }
        private static boolean registeredNativeType(Entity entity,String id){
            return id.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        }
        private static Object diagnosticMethod(Object target,String name){
            try{return target.getClass().getMethod(name).invoke(target);}
            catch(ReflectiveOperationException|RuntimeException|LinkageError failure){return "unreadable: "+failure;}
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
        private Map<String, Object> activityObservation() {
            return activityObservation(body);
        }
        private Map<String, Object> activityObservation(Villager original) {
            if (original == null) return Map.of();
            var row = new LinkedHashMap<String, Object>();
            row.put("sleeping", original.isSleeping()); row.put("pose", original.getPose().name());
            row.put("sleeping_position", original.getSleepingPos().map(NativeSocietyHousingJourneyGameTests.Journey::position).orElse(List.of()));
            var brain = original.getBrain(); var home = brain.getMemory(MemoryModuleType.HOME).orElse(null);
            row.put("brain_home", home == null ? Map.of("present", false) : Map.of("present", true,
                    "dimension", home.dimension().location().toString(), "block", position(home.pos())));
            row.put("brain_activities", brain.getActiveActivities().stream().map(Object::toString).sorted().limit(16).toList());
            row.put("brain_walk_target", brain.getMemory(MemoryModuleType.WALK_TARGET)
                    .map(walk -> vector(walk.getTarget().currentPosition())).orElse(List.of()));
            row.put("brain_path", compactPathObservation(brain.getMemory(MemoryModuleType.PATH).orElse(null)));
            row.put("brain_hurt_by", brain.hasMemoryValue(MemoryModuleType.HURT_BY));
            row.put("brain_nearest_hostile", brain.hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE));
            var move = original.getMoveControl();
            row.put("move_control", Map.of("wanted", move.hasWanted(), "target",
                    List.of(move.getWantedX(), move.getWantedY(), move.getWantedZ()), "speed", move.getSpeedModifier()));
            return row;
        }
        private static Map<String, Object> compactPathObservation(net.minecraft.world.level.pathfinder.Path path) {
            var row = new LinkedHashMap<String, Object>(); row.put("present", path != null); if (path == null) return row;
            row.put("identity", System.identityHashCode(path)); row.put("target", position(path.getTarget()));
            row.put("can_reach", path.canReach()); row.put("done", path.isDone()); row.put("node_count", path.getNodeCount());
            row.put("next_node_index", path.getNextNodeIndex());
            row.put("end", path.getEndNode() == null ? List.of() : position(path.getEndNode().asBlockPos()));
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
            row.put("engineer_body", residentBodyObservation(body));
            row.put("engineer_registered_body", residentBodyObservation(worker==null?null:level.getEntity(worker.id())));
            row.put("engineer_native_ride", residentRideObservation(body,worker));
            row.put("location", worker == null ? "" : worker.location()); row.put("destination", worker == null ? "" : worker.destination());
            row.put("trip", worker == null || worker.trip() == null ? "" : worker.trip().toString());
            row.put("cursor", project == null ? 0 : project.cursor());
            row.put("escrow", project == null ? 0 : project.escrow());
            row.put("commissioned", project != null && project.commissioned());
            row.put("housing", state.housing()==null?Map.of():Map.of("household",state.housing().household(),"members",state.housing().members(),
                    "origin",state.housing().origin(),"facility",state.housing().facility(),"held_gold",state.housing().heldGold(),"purchased",state.housing().purchased(),"occupied",state.housing().occupied()));
            row.put("residents", residentObservations());
            row.put("construction_finished_tick", commissionedTick);
            row.put("commissioning_tool_storage", commissioningStorage == null ? List.of() : position(commissioningStorage));
            row.put("source_native_materials", sourceMaterials()); row.put("actual_pickups", pickups);
            try { row.put("carried_item", cargoItem()); row.put("carried_count", cargoCount()); row.put("cargo_return", cargoReturn()); }
            catch (ReflectiveOperationException failure) { row.put("cargo_read_error", failure.toString()); }
            row.put("treasury", state.publicBalance(0)); row.put("total_city_gold", state.totalGold());
            row.put("city_initial_capital", state.initialCapital()); row.put("city_external_inflow", state.externalInflow());
            row.put("city_external_outflow", state.externalOutflow()); row.put("verified_workshop_sales", verifiedWorkshopSales);
            row.put("utility_observations",plan==null?List.of():plan.powerFacilities().stream().map(f->Map.of("facility",f.id(),
                    "power",state.municipalPowerObservation(f.id()),"water",state.municipalWaterObservation(f.id()))).toList());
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
            row.put("native_activity", activityObservation());
            if (body != null && lastPlacement >= 0 && level.getGameTime() - lastPlacement >= 100) {
                row.put("held_navigation_path", pathObservation(path));
                row.put("held_on_ground", body.onGround()); row.put("held_body_box", box(body.getBoundingBox()));
                row.put("held_brain_walk_target", body.getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                        .map(walk -> vector(walk.getTarget().currentPosition())).orElse(List.of()));
                row.put("held_brain_path", pathObservation(body.getBrain().getMemory(MemoryModuleType.PATH).orElse(null)));
            }
            trace.add(row);
        }

        private List<Map<String,Object>> residentObservations(){
            var rows=new ArrayList<Map<String,Object>>();if(household==null)return rows;
            for(var id:household.members()){
                var row=new LinkedHashMap<String,Object>();var resident=residentBodies.get(id);var person=state.civilian(id);
                row.put("id",id);row.put("home",person==null?"":person.home());row.put("location",person==null?"":person.location());row.put("destination",person==null?"":person.destination());
                row.put("trip",person==null||person.trip()==null?"":person.trip());row.put("gold",person==null?-1:person.gold());row.put("walked",residentTravelled.getOrDefault(id,0D));row.put("observed_tickets",List.copyOf(residentTickets.getOrDefault(id,Set.of())));row.put("last_observed_grounded_arrival_inside_house",residentInsideTick.getOrDefault(id,-1L));
                row.put("body_lookup_matches",resident!=null&&level.getEntity(id)==resident);row.put("position",resident==null?List.of():vector(resident.position()));
                row.put("actual_native_exit_distance",residentNativeExitDistance.getOrDefault(id,0D));row.put("actual_foot_entry_tick",residentFootEntryTick.getOrDefault(id,-1L));
                if(resident instanceof NativeJourneyVillager observed)row.put("native_dismount",observed.observation());
                if(resident!=null){row.put("on_ground",resident.onGround());row.put("passenger",resident.isPassenger());row.put("path",pathObservation(resident.getNavigation().getPath()));row.put("inside_house",target.usableBounds().contains(resident.position()));row.put("native_activity",activityObservation(resident));}
                // Read the original and currently registered objects separately;
                // this does not accept a replacement or count a publication gap.
                row.put("original_body",residentBodyObservation(resident));
                row.put("registered_body",residentBodyObservation(level.getEntity(id)));
                row.put("native_ride",residentRideObservation(resident,person));
                rows.add(row);
            }return rows;
        }

        /** Current original resident operands, separately bounded from the full
         * movement receipt. These reads do not call an admission/movement owner,
         * create a path, inspect a block entity or change a Brain memory. */
        private List<Map<String,Object>> residentEntryOperands(){
            try{return readResidentEntryOperands();}
            catch(RuntimeException failure){var message=failure.toString();return List.of(Map.of("observation_error",message.substring(0,Math.min(512,message.length()))));}
        }
        private List<Map<String,Object>> readResidentEntryOperands(){
            var rows=new ArrayList<Map<String,Object>>();if(household==null)return rows;
            var transport=TransportService.state(level.getServer());
            for(var id:household.members().stream().limit(4).toList()){
                var row=new LinkedHashMap<String,Object>();var original=residentBodies.get(id);var person=state.civilian(id);
                row.put("id",id);row.put("person_present",person!=null);
                if(person!=null){
                    row.put("home",person.home());row.put("location",person.location());row.put("destination",person.destination());
                    row.put("routine",person.routine());row.put("job",person.job());row.put("health",person.health());
                    row.put("recovery_until",diagnosticField(person,"recoveryUntil"));
                    row.put("trip",person.trip());row.put("position",person.position());
                    row.put("current_ticket",residentTicketObservation(transport,transport==null||person.trip()==null?null:transport.trip(person.trip())));
                }
                row.put("original_body",residentBodyObservation(original));row.put("registered_body",residentBodyObservation(level.getEntity(id)));
                if(original!=null){
                    row.put("inside_house",target!=null&&target.usableBounds().contains(original.position()));
                    row.put("path",compactPathObservation(original.getNavigation().getPath()));
                    row.put("native_activity",activityObservation(original));
                }
                var tickets=residentTickets.getOrDefault(id,Set.of());row.put("observed_ticket_count",tickets.size());
                row.put("observed_tickets",tickets.stream().sorted().limit(4)
                        .map(t->residentTicketObservation(transport,transport==null?null:transport.trip(t))).toList());
                row.put("actual_foot_entry_tick",residentFootEntryTick.getOrDefault(id,-1L));
                row.put("last_observed_grounded_arrival_inside_house",residentInsideTick.getOrDefault(id,-1L));
                row.put("origin_property",propertyEntryOperands(state.property(household.home()),id));
                row.put("target_property",propertyEntryOperands(target==null?null:state.property(target.id()),id));
                var construction=state.developments().stream().filter(p->id.equals(p.worker())).toList();
                row.put("construction_duty_count",construction.size());row.put("construction_facilities",construction.stream().limit(4).map(CityLifeState.DevelopmentProject::facility).toList());
                var repair=state.repairs().stream().filter(p->id.equals(p.repairWorker())
                        ||p.repairCargo()!=null&&id.equals(p.repairCargo().carrier())
                        ||p.repairPayment()!=null&&id.equals(p.repairPayment().carrier())).toList();
                row.put("repair_duty_count",repair.size());row.put("repair_jobs",repair.stream().limit(4).map(p->Map.of(
                        "id",p.id(),"facility",p.facility(),"worker",String.valueOf(p.repairWorker()),
                        "cargo",String.valueOf(p.repairCargo()),"payment",String.valueOf(p.repairPayment()))).toList());
                rows.add(row);
            }
            return rows;
        }
        private Map<String,Object> propertyEntryOperands(CityLifeState.Property property,UUID person){
            if(property==null)return Map.of("present",false);
            var row=new LinkedHashMap<String,Object>();row.put("present",true);row.put("id",property.id());
            row.put("version",property.version());row.put("owner",property.owner());row.put("renter",property.renter());
            row.put("locked",property.locked());row.put("original_member_is_guest",property.guests().contains(person));
            row.put("may_enter",property.mayEnter(person,CityLifeService.cycle(level.getServer())));return row;
        }
        private void retainResidentEntryOperands(){
            try{
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("status","diagnostic_only");
                row.put("scope","Read-only original household entry operands before fixture cleanup; not an arrival or acceptance receipt.");
                row.put("source",System.getProperty("huntersgates.roadHandlingSource","local"));row.put("passed",passed);
                row.put("tick",level.getGameTime());row.put("stage",lastStage);row.put("original_household",household);
                row.put("current_household",household==null?null:state.households().stream().filter(h->h.id().equals(household.id())).findFirst().orElse(null));
                row.put("bound_city_state_matches",CityLifeService.state(level.getServer())==state);
                var activePlan=InfrastructureServer.planFor(level).orElse(null);
                row.put("bound_plan_matches",activePlan==plan);row.put("state_infrastructure",state.infrastructureFingerprint());
                row.put("declared_infrastructure",plan==null?"":plan.fingerprint());row.put("active_infrastructure",activePlan==null?"":activePlan.fingerprint());
                row.put("cursor",project==null?-1:project.cursor());row.put("pickups",pickups);
                row.put("occupancy_elapsed",commissionedTick<0?-1:level.getGameTime()-commissionedTick);
                row.put("occupancy_tick_limit",OCCUPANCY_TICKS);row.put("reconstruction_commit",diagnosticField(state,"reconstructionCommit"));
                var demand=target==null?null:state.housing(target.id());
                if(demand!=null){row.put("reservation_household",demand.household());row.put("reservation_members",demand.members());
                    row.put("reservation_origin",demand.origin());row.put("reservation_target",demand.facility());
                    row.put("purchased",demand.purchased());row.put("occupied",demand.occupied());
                    row.put("expected_origin_version",diagnosticField(demand,"originVersion"));row.put("expected_deed_version",diagnosticField(demand,"deedVersion"));}
                row.put("residents",residentEntryOperands());row.put("limits",Map.of("residents",4,"tickets_per_resident",4,"duties_per_kind",4,"path_nodes",0,"brain_activities",16));
                var folder=Path.of("housing-journey-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve("household-entry-observations.json"),new GsonBuilder().setPrettyPrinting().create().toJson(row));
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve bounded household entry operands",failure);}
        }

        private Map<String,Object> walkingNavigationDeclaration(){
            var row=new LinkedHashMap<String,Object>();row.put("origin",apartment.id());row.put("origin_entrance",position(apartment.entrance()));
            row.put("origin_footprint",apartment.footprint());row.put("origin_template",apartment.templateId());
            row.put("destination",target.id());row.put("destination_entrance",position(target.entrance()));
            row.put("road_path_fingerprint",householdPath.fingerprint());row.put("road_path_distance",householdPath.distance());
            var points=householdPath.points();row.put("road_path_point_count",points.size());row.put("road_path_point_limit",256);
            row.put("road_path_points",points.stream().limit(256).map(p->List.of(p.x(),p.z())).toList());
            row.put("road_path_points_omitted",Math.max(0,points.size()-256));return row;
        }
        private boolean originalWalkingTicket(UUID id){
            var person=state.civilian(id);var services=society.carrier.hg$getServices();
            var transport=services==null?null:services.transport();
            var ticket=person==null||person.trip()==null||transport==null?null:transport.trip(person.trip());
            var route=ticket==null?null:transport.route(ticket.currentRoute());
            return services!=null&&services.cityLife()==state&&ticket!=null&&!ticket.terminal()&&ticket.actor().equals(new Actor(ActorKind.CIVILIAN,id))
                    &&route!=null&&route.mode()==Mode.WALK;
        }
        private Map<String,Object> walkingNavigationContext(UUID id){
            var row=new LinkedHashMap<String,Object>();var person=state.civilian(id);
            var services=society.carrier.hg$getServices();var transport=services==null?null:services.transport();
            var ticket=person==null||person.trip()==null||transport==null?null:transport.trip(person.trip());
            row.put("same_city_state",services!=null&&services.cityLife()==state);
            row.put("same_plan",InfrastructureServer.planFor(level).orElse(null)==plan);
            row.put("ticket",residentTicketObservation(transport,ticket));
            if(person!=null){row.put("home",person.home());row.put("location",person.location());
                row.put("destination",person.destination());row.put("routine",person.routine());row.put("health",person.health());}
            return row;
        }
        private void retainResidentNavigationOperands(){
            try{
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("status","diagnostic_only");
                row.put("scope","Passive original native navigation calls for exact original household bodies with active WALK tickets. No extra path queries, movement, arrival, native-AI or acceptance changes.");
                row.put("source",System.getProperty("huntersgates.roadHandlingSource","local"));row.put("passed",passed);
                row.put("tick",level.getGameTime());row.put("stage",lastStage);row.put("original_household",household);
                row.put("sessions",residentNavigationObservations.values().stream().map(NativeWalkNavigationObservation.Session::snapshot).toList());
                var folder=Path.of("housing-journey-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve("household-navigation-observations.json"),new GsonBuilder().create().toJson(row));
            }catch(Exception|Error failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve bounded original household navigation calls",failure);}
            finally{residentNavigationObservations.values().forEach(NativeWalkNavigationObservation.Session::close);}
        }

        /** Bounded read-only identity/seat evidence for the existing resident
         * ring. No native path query, entity publication or transport action. */
        private Map<String,Object> residentBodyObservation(net.minecraft.world.entity.Entity entity){
            var row=new LinkedHashMap<String,Object>();if(entity==null){row.put("present",false);return row;}
            row.put("present",true);row.put("object_identity",System.identityHashCode(entity));row.put("uuid",entity.getUUID());
            row.put("type",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());row.put("position",vector(entity.position()));
            row.put("dimension",entity.level().dimension().location().toString());row.put("removed",entity.isRemoved());
            row.put("removal_reason",String.valueOf(entity.getRemovalReason()));row.put("registered",level.getEntity(entity.getUUID())==entity);
            row.put("alive",entity.isAlive());row.put("on_ground",entity.onGround());row.put("passenger",entity.isPassenger());row.put("no_gravity",entity.isNoGravity());
            if(entity instanceof net.minecraft.world.entity.LivingEntity living)row.put("health",living.getHealth());
            row.put("civilian_marker",entity.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG));
            row.put("trip_marker",uuidMarker(entity,com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG));
            if(entity instanceof Villager villager)row.put("no_ai",villager.isNoAi());
            return row;
        }
        private Object uuidMarker(net.minecraft.world.entity.Entity entity,String key){
            return entity.getPersistentData().hasUUID(key)?entity.getPersistentData().getUUID(key):"";
        }
        private Map<String,Object> residentRideObservation(Villager resident,CityLifeState.Civilian person){
            var row=new LinkedHashMap<String,Object>();
            try{
                var transport=TransportService.state(level.getServer());
                var ticket=transport==null||person==null||person.trip()==null?null:transport.trip(person.trip());
                row.put("logical_ticket",residentTicketObservation(transport,ticket));
                // Read the ticket's registered vehicle independently of the
                // actual passenger edge: a retirement and same-tick restore
                // can leave the original body detached from a new generation.
                var booked=transport==null||ticket==null||ticket.vehicle()==null?null:transport.vehicle(ticket.vehicle());
                row.put("ticket_registration",residentVehicleRegistration(booked));
                var registered=booked==null?null:level.getEntity(booked.entityId());
                row.put("registered_vehicle",residentBodyObservation(registered));
                if(registered!=null){
                    row.put("registered_native_counters",nativeVehicleCounters(registered));
                    row.put("registered_driver",com.huntersandgates.transport.vehicle.RoadTrafficServer.diagnostics(level,booked.id()));
                }
                var vehicle=resident==null?null:resident.getVehicle();row.put("vehicle",residentBodyObservation(vehicle));
                if(vehicle==null){
                    if(resident!=null&&ticket!=null&&ticket.status()==Status.WAITING)
                        row.put("nearby_waiting_vehicles",waitingVehicleObservations(resident,transport));
                    return row;
                }
                row.put("vehicle_yaw",vehicle.getYRot());row.put("vehicle_marker",uuidMarker(vehicle,com.huntersandgates.transport.vehicle.AutomobilityAdapter.VEHICLE_TAG));
                row.put("vehicle_trip_marker",uuidMarker(vehicle,com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG));
                var passengers=vehicle.getPassengers();row.put("passenger_count",passengers.size());row.put("passenger_rows_complete",passengers.size()<=16);
                row.put("body_vehicle_edge",resident.getVehicle()==vehicle);row.put("vehicle_body_edge",passengers.contains(resident));
                row.put("passengers",passengers.stream().limit(16).map(e->Map.of("uuid",e.getUUID(),"object_identity",System.identityHashCode(e),
                        "type",BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(),"points_to_vehicle",e.getVehicle()==vehicle)).toList());
                var marker=vehicle.getPersistentData();
                var marked=transport==null||!marker.hasUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.VEHICLE_TAG)?null:
                        transport.vehicle(marker.getUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.VEHICLE_TAG));
                row.put("marked_registration",residentVehicleRegistration(marked));
                var primary=transport==null||!marker.hasUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG)?null:
                        transport.trip(marker.getUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG));
                row.put("primary_ticket",residentTicketObservation(transport,primary));
            }catch(RuntimeException failure){row.put("observation_error",failure.toString());}
            return row;
        }
        private Map<String,Object> nativeVehicleCounters(net.minecraft.world.entity.Entity vehicle){
            var data=vehicle.getPersistentData();
            return Map.of("stuck_ticks",data.getInt("huntersgates_stuck"),"progress",data.getDouble("huntersgates_progress"),
                    "generation",data.getLong("huntersgates_generation"),"boarding_until",data.getLong("huntersgates_board_until"),
                    "native_tick",vehicle.tickCount,"velocity",vector(vehicle.getDeltaMovement()));
        }
        /** A waiting resident may be blocked by another original actor's car.
         * Inspect at most four existing vehicles in this loaded eight-block
         * neighbourhood without allocating a route, body or registration. */
        private Map<String,Object> waitingVehicleObservations(Villager resident,TransportState transport){
            var result=new LinkedHashMap<String,Object>();result.put("radius",8);result.put("limit",4);
            var area=resident.getBoundingBox().inflate(8);boolean loaded=true;
            for(int x=Math.floorDiv((int)Math.floor(area.minX),16);loaded&&x<=Math.floorDiv((int)Math.floor(area.maxX),16);x++)
                for(int z=Math.floorDiv((int)Math.floor(area.minZ),16);z<=Math.floorDiv((int)Math.floor(area.maxZ),16);z++)
                    if(!level.hasChunk(x,z)){loaded=false;break;}
            result.put("loaded",loaded);if(!loaded)return result;
            var vehicles=level.getEntities(resident,area,e->e.isAlive()&&!e.isRemoved()&&e.distanceToSqr(resident)<=64
                    &&com.huntersandgates.transport.vehicle.AutomobilityAdapter.supported(e));
            result.put("count",vehicles.size());var rows=new ArrayList<Map<String,Object>>();
            for(var vehicle:vehicles.stream().sorted(Comparator.comparing(net.minecraft.world.entity.Entity::getUUID)).limit(4).toList()){
                var row=new LinkedHashMap<String,Object>();row.put("native_body",residentBodyObservation(vehicle));
                row.put("vehicle_marker",uuidMarker(vehicle,com.huntersandgates.transport.vehicle.AutomobilityAdapter.VEHICLE_TAG));
                row.put("trip_marker",uuidMarker(vehicle,com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG));
                row.put("native_counters",nativeVehicleCounters(vehicle));var marker=vehicle.getPersistentData();
                var registration=transport==null||!marker.hasUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.VEHICLE_TAG)?null:
                        transport.vehicle(marker.getUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.VEHICLE_TAG));
                row.put("registration",residentVehicleRegistration(registration));
                boolean joined=registration!=null&&registration.entityId().equals(vehicle.getUUID());row.put("registration_joins_native_uuid",joined);
                if(joined)row.put("driver",com.huntersandgates.transport.vehicle.RoadTrafficServer.diagnostics(level,registration.id()));
                rows.add(row);
            }
            result.put("vehicles",rows);return result;
        }
        private Map<String,Object> residentVehicleRegistration(Vehicle vehicle){
            var row=new LinkedHashMap<String,Object>();if(vehicle==null){row.put("present",false);return row;}
            row.put("present",true);row.put("id",vehicle.id());row.put("native_uuid",vehicle.entityId());row.put("model",vehicle.model());
            row.put("owner",vehicle.owner());row.put("status",vehicle.status());row.put("garage",vehicle.garage());
            row.put("trip",vehicle.trip());row.put("renter",vehicle.renter());row.put("shared_road",TransportState.sharedRoad(vehicle));return row;
        }
        private Map<String,Object> residentTicketObservation(TransportState transport,Trip ticket){
            var row=new LinkedHashMap<String,Object>();if(ticket==null){row.put("present",false);return row;}
            row.put("present",true);row.put("id",ticket.id());row.put("actor",ticket.actor());row.put("status",ticket.status());
            row.put("origin",ticket.origin());row.put("destination",ticket.destination());row.put("current_route",ticket.currentRoute());
            row.put("leg",ticket.leg());row.put("departure_cycle",ticket.departureCycle());row.put("elapsed",ticket.elapsed());
            row.put("vehicle",ticket.vehicle());row.put("materialized",ticket.materialized());row.put("paid",ticket.paid());row.put("refundable",ticket.refundable());
            var route=transport==null?null:transport.route(ticket.currentRoute());
            if(route!=null)row.put("route",Map.of("id",route.id(),"mode",route.mode(),"origin",route.origin(),"destination",route.destination(),"fare",route.fare()));
            return row;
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
            var current = project; var navigation = body == null ? null : body.getNavigation().getPath();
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
                    + "/last_placement=" + lastPlacement + "/walked=" + walked + "/occupancy_elapsed=" + (commissionedTick<0?-1:level.getGameTime()-commissionedTick);
        }

        @Override public void close() {
            if (closed) return; closed = true;
            RuntimeException receiptFailure = null; var cleanupFailures = new ArrayList<Throwable>();
            retainResidentNavigationOperands();
            retainResidentEntryOperands();
            retainDamageOperands();
            retainConstructionOperands();
            try {
                capture(passed ? "passed_before_cleanup" : "stopped_before_cleanup");
                var evidence = new LinkedHashMap<String, Object>();
                evidence.put("passed", passed);
                evidence.put("scope", "Authored seven-template street, finite completed prior SHOP receipt, exact finite HOUSE inputs and existing household savings. HOUSE begins at zero paid prefix; all later construction, deed, travel and occupancy are original-owner work. No natural generation, upstream production, regional expansion or restart claim.");
                evidence.put("infrastructure", plan == null ? "" : plan.fingerprint()); evidence.put("roads", road == null ? "" : road.fingerprint());
                evidence.put("route", path == null ? "" : path.fingerprint()); evidence.put("route_distance", path == null ? 0 : path.distance());
                evidence.put("route_points", path == null ? List.of() : path.points().stream().map(p -> List.of(p.x(), p.z())).toList());
                evidence.put("facility_entrances", plan == null ? List.of() : plan.facilities().stream().map(f -> Map.of("id", f.id(),
                        "position", List.of(f.entrance().getX(), f.entrance().getY(), f.entrance().getZ()), "template", f.templateId())).toList());
                evidence.put("apartment_observer_initial_admission", apartmentObserverAdmission);
                evidence.put("declared_native_materials", initialMaterials); evidence.put("expected_steps", EXPECTED_STEPS);
                evidence.put("expected_cells", EXPECTED_CELLS); evidence.put("expected_pickups", EXPECTED_PICKUPS);
                evidence.put("expected_commitment", EXPECTED_COMMITMENT); evidence.put("native_cycle_wait_limit", NATIVE_CYCLE_TICKS);
                evidence.put("build_tick_limit", BUILD_TICKS); evidence.put("actual_cycle_wait_ticks", started < 0 || cycleWaitStarted < 0 ? -1 : started - cycleWaitStarted);
                evidence.put("actual_build_ticks", started < 0 ? -1 : (commissionedTick < 0 ? level.getGameTime() : commissionedTick) - started);
                evidence.put("occupancy_tick_limit", OCCUPANCY_TICKS); evidence.put("actual_occupancy_ticks", commissionedTick<0?-1:level.getGameTime()-commissionedTick);
                evidence.put("household_route", householdPath==null?"":householdPath.fingerprint()); evidence.put("household_route_distance", householdPath==null?0:householdPath.distance());
                evidence.put("original_household",household); evidence.put("native_residents_before_cleanup",residentObservations());
                evidence.put("actual_native_dismount_calls",residentBodies.entrySet().stream().map(e->Map.of("person",e.getKey(),"calls",((NativeJourneyVillager)e.getValue()).history())).toList());
                evidence.put("initial_native_worker_gold", 200); evidence.put("ordinary_daily_worker_wage", 45);
                evidence.put("baseline_worker_transport", baselineWorkerFlow);
                evidence.put("baseline_money", baselineMoney); evidence.put("last_observed_money", observedMoney);
                evidence.put("actual_workshop_shipments", workshopReceipts); evidence.put("original_accounts_before_cleanup", allAccounts());
                try { evidence.put("city_checkpoint_before_cleanup", com.google.gson.JsonParser.parseString(CityLifeCodec.encode(state))); }
                catch (RuntimeException invalidCheckpoint) {
                    evidence.put("city_checkpoint_error", invalidCheckpoint.toString());
                    if (passed) {
                        evidence.put("passed", false);
                        receiptFailure = new IllegalStateException("Completed housing checkpoint failed original codec validation", invalidCheckpoint);
                    }
                }
                evidence.put("accounting_limits", "Every construction tick has fixed-cycle whole-owner conservation. Both phases require exact city inflow/outflow joins and resident fare/refund wallets. The separate occupancy window may observe ordinary next-cycle non-city income, recorded in native wallets; no unknown city transfer is normalized.");
                evidence.put("diagnostic", diagnostics()); evidence.put("trace", trace);
                evidence.put("last_native_movement_ticks", List.copyOf(movementTail));
                evidence.put("movement_diagnostic_limits", Map.of("ticks", 256, "nodes_per_path", 512, "edge_columns", 25, "nearby_entities", 16));
                evidence.put("damage_observation_file","house-damage-observations.json");
                evidence.put("construction_observation_file","house-construction-observations.json");
                var folder = Path.of("housing-journey-evidence"); Files.createDirectories(folder);
                Files.writeString(folder.resolve("full-house-occupancy.json"), new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
            } catch (Exception failure) {
                com.mojang.logging.LogUtils.getLogger().error("Could not preserve full house occupancy evidence", failure);
                if (passed) receiptFailure = new IllegalStateException("Successful full-house construction and occupancy requires its promised receipt", failure);
            } finally {
                cleanup(cleanupFailures, () -> { if (body != null) body.discard(); });
                for(var resident:residentBodies.values())cleanup(cleanupFailures,()->{if(resident instanceof NativeJourneyVillager observed)observed.stopObserving();resident.discard();});
                cleanup(cleanupFailures, () -> { if (roadsInstalled) { if (previousRoads == null) activeRoads.remove(level); else activeRoads.put(level, previousRoads); } });
                cleanup(cleanupFailures, () -> TransportService.stopped(level.getServer()));
                for (long key : forced) cleanup(cleanupFailures, () -> level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false));
                for (var viewer : viewers) cleanup(cleanupFailures, viewer::close);
                cleanup(cleanupFailures, society::close);
            }
            if (!cleanupFailures.isEmpty()) {
                if (receiptFailure == null) receiptFailure = new IllegalStateException("Full-house fixture cleanup failed");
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
