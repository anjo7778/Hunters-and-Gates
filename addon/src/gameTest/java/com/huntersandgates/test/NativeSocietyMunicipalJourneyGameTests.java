package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.country.CountryModel.*;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored component inputs are six original facility templates, an admitted
 * original road plan, one finite water bucket and one initial engineer spawn.
 * The native owners must perform every later movement, booking, custody change,
 * delivery and refill. This does not certify natural district generation or
 * upstream water-bucket production. The unique batch owns global fixture state. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalJourneyGameTests {
    static final int NATIVE_CYCLE_TICKS = 24_000, JOURNEY_TICKS = 2_400;
    private NativeSocietyMunicipalJourneyGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_municipal_water_journey",
            timeoutTicks = NativeFixtureReadiness.SETUP_TICK_BACKSTOP + NATIVE_CYCLE_TICKS + JOURNEY_TICKS + 2)
    public static void originalEngineerWalksRealBucketThroughDeliveryRefillAndRetailReopening(GameTestHelper helper) throws Exception {
        new Journey(helper).start();
    }

    static final class Journey implements AutoCloseable {
        final boolean repairRestart,roadMaintenance,ordinaryTravelScene,longWorkRoute,resourceYard;
        final com.huntersandgates.transport.RoadNetworkPlan.Point declaredSceneOrigin;
        com.huntersandgates.city.infrastructure.MunicipalConduitNetworkLayout roadConduits;
        RoadNetworkPlan workGraph;CitySitePlan workCities;CityTerrainSurvey.Result workTerrain;java.util.List<Country> workCountries;
        final boolean bucketReturnJourney;
        final String receiptFilename;
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture society;
        final ServerLevel level;
        final CityLifeState state;
        final Set<Long> chunks = new TreeSet<>(), forced = new TreeSet<>();
        final List<TestHunters> viewers = new ArrayList<>();
        final List<Map<String, Object>> trace = new ArrayList<>();
        final Map<UUID, Long> observedHunterWallets = new HashMap<>();
        final long preparationStarted = System.nanoTime();
        InfrastructurePlan plan;
        RoadConstructionPlan road;
        RoadVehicleRoute.Path path;
        final List<RoadVehicleRoute.Path> declaredTravelPaths=new ArrayList<>();
        InfrastructurePlan.Facility source, civic, shop;
        CityLifeState.Civilian worker;
        CityLifeState.RepairJob job;
        CityLifeState.Business company;
        BarrelBlockEntity sourceStock, destinationStock;
        BlockPos tank;
        Map<ServerLevel, Object> activeRoads;
        Object previousRoads;
        TestHunters customer;
        Villager body;
        Vec3 previousPosition, initialPosition;
        UUID tripId;
        long cycleWaitStarted = -1, started = -1, pickedUp = -1, booked = -1, arrived = -1, delivered = -1;
        long originalGold, treasury, supplierValue, allStockValue, sales, customerWallet, travelBudgetTransfer;
        long originalAccountGold, originalExternalInflow, originalExternalOutflow, originalTransportSettlement;
        MoneyBoundary observedMoney;
        double walked, largestStep;
        int roadSamples;
        boolean closed, passed, roadsInstalled, outboundPassed;
        String lastStage = "preparation";

        Journey(GameTestHelper helper) throws Exception { this(helper, false); }

        /** Fresh-only finite repair inputs; the original water scenario keeps its unchanged constructor.
         * A restart never calls either constructor or rebuilds these native owners. */
        Journey(GameTestHelper helper, boolean repairRestart) throws Exception {
            this(helper,repairRestart,false);
        }

        /** The return observer keeps this exact native fixture alive only
         * after every original outbound/retail assertion has passed. */
        Journey(GameTestHelper helper, boolean repairRestart, boolean bucketReturnJourney) throws Exception {
            this(helper,repairRestart,bucketReturnJourney,bucketReturnJourney?"water-return-journey.json":"water-refill-journey.json");
        }

        /** Each component owns its diagnostics; native setup and cleanup remain shared. */
        Journey(GameTestHelper helper, boolean repairRestart, boolean bucketReturnJourney, String receiptFilename) throws Exception {
            this(helper,repairRestart,bucketReturnJourney,receiptFilename,false);
        }
        Journey(GameTestHelper helper,boolean repairRestart,boolean bucketReturnJourney,String receiptFilename,boolean roadMaintenance)throws Exception{
            this(helper,repairRestart,bucketReturnJourney,receiptFilename,roadMaintenance,false);
        }
        Journey(GameTestHelper helper,boolean repairRestart,boolean bucketReturnJourney,String receiptFilename,boolean roadMaintenance,boolean ordinaryTravelScene)throws Exception{
            this(helper,repairRestart,bucketReturnJourney,receiptFilename,roadMaintenance,ordinaryTravelScene,false);
        }
        Journey(GameTestHelper helper,boolean repairRestart,boolean bucketReturnJourney,String receiptFilename,boolean roadMaintenance,boolean ordinaryTravelScene,boolean longWorkRoute)throws Exception{
            this(helper,repairRestart,bucketReturnJourney,receiptFilename,roadMaintenance,ordinaryTravelScene,longWorkRoute,null);
        }
        Journey(GameTestHelper helper,boolean repairRestart,boolean bucketReturnJourney,String receiptFilename,boolean roadMaintenance,boolean ordinaryTravelScene,boolean longWorkRoute,com.huntersandgates.transport.RoadNetworkPlan.Point declaredSceneOrigin)throws Exception{
            this(helper,repairRestart,bucketReturnJourney,receiptFilename,roadMaintenance,ordinaryTravelScene,longWorkRoute,declaredSceneOrigin,false);
        }
        Journey(GameTestHelper helper,boolean repairRestart,boolean bucketReturnJourney,String receiptFilename,boolean roadMaintenance,boolean ordinaryTravelScene,boolean longWorkRoute,com.huntersandgates.transport.RoadNetworkPlan.Point declaredSceneOrigin,boolean resourceYard)throws Exception{
            this.resourceYard=resourceYard;
            if(resourceYard&&!roadMaintenance)throw new IllegalArgumentException("Explicit original public country supplier fixture required");
            if(declaredSceneOrigin!=null&&!longWorkRoute)throw new IllegalArgumentException("Explicit replay geometry belongs only to the separate fresh long-road scene");
            this.declaredSceneOrigin=declaredSceneOrigin;
            if(longWorkRoute&&(!roadMaintenance||!ordinaryTravelScene))throw new IllegalArgumentException("Separate long physically observed road scene required");
            this.longWorkRoute=longWorkRoute;
            if(ordinaryTravelScene&&!roadMaintenance)throw new IllegalArgumentException("Ordinary travel qualification belongs to the separate road scene");
            this.ordinaryTravelScene=ordinaryTravelScene;
            if(roadMaintenance&&(repairRestart||bucketReturnJourney))throw new IllegalArgumentException("Separate native work contracts");
            this.roadMaintenance=roadMaintenance;
            if(repairRestart&&bucketReturnJourney)throw new IllegalArgumentException("Separate native observers cannot share one fixture run");
            if(receiptFilename==null||!receiptFilename.matches("[a-z0-9][a-z0-9_-]*\\.json"))throw new IllegalArgumentException("A simple diagnostic receipt filename is required");
            this.repairRestart = repairRestart;
            this.bucketReturnJourney = bucketReturnJourney;
            this.receiptFilename = receiptFilename;
            this.helper = helper;
            society = new NativeSocietyCityLifeGameTests.Fixture(helper, false);
            level = society.level; state = society.state;
            try {
                state.density(0);
                createPlans();
                buildOriginalGeometry();
                state.bind(plan.fingerprint());
                for (var facility : plan.facilities()) {
                    if(!roadMaintenance||!facility.municipalDevelopmentLot())
                        helper.assertTrue(InfrastructureServer.isReady(level, facility.id()), "Original native facility writes precede their ordinary readiness receipts: "+facility.id()+" / "+facility.templateId());
                    state.registerFacility(facility.id(), facility.kind().name(), facility.countryId(), facility.cityId(), facility.address());
                }
                for (var person : state.civilians()) field(person, "routine", CityLifeState.Routine.SHELTERED);
                worker = state.civilians().stream().filter(c -> c.job() != CityLifeState.Job.STUDENT
                        && c.job() != CityLifeState.Job.RETIRED && c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(), source.id()), "The original household supplies one existing engineer to the existing public workshop");
                // Initial location only: after publication the native trip owner
                // alone may change location, destination or ticket identity.
                field(worker, "location", source.id());
                long totalBefore = state.totalGold(), publicBefore = state.publicBalance(0);
                travelBudgetTransfer = roadMaintenance?0:worker.gold();
                if(!roadMaintenance)helper.assertTrue(CityLifeService.spendCivilian(level.getServer(), worker.id(), travelBudgetTransfer)
                        && CityLifeService.creditPublic(level.getServer(), 0, travelBudgetTransfer)
                        && worker.gold() == 0 && state.publicBalance(0) == publicBefore + travelBudgetTransfer
                        && state.totalGold() == totalBefore,
                        "Declared initial travel budget is transferred into the original treasury without creating or deleting money");
                company = state.business(source.id());
                sourceStock = (BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                destinationStock = (BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(civic));
                helper.assertTrue(sourceStock != null && destinationStock != null, "Both original native barrels exist");
                if(!roadMaintenance){
                sourceStock.clearContent(); destinationStock.clearContent();
                if (repairRestart) {
                    sourceStock.setItem(0, new ItemStack(Items.SMOOTH_QUARTZ));
                    destinationStock.setItem(0, new ItemStack(Items.IRON_DOOR));
                } else sourceStock.setItem(0, new ItemStack(Items.WATER_BUCKET));
                sourceStock.setItem(4, new ItemStack(Items.GOLD_INGOT, 5));
                }else{
                    var initialize=CityLifeState.class.getDeclaredMethod("initializeDistricts",InfrastructurePlan.class);initialize.setAccessible(true);
                    helper.assertTrue(Boolean.TRUE.equals(initialize.invoke(state,plan)),"The explicit country capability binds its original saved owner");
                    com.huntersandgates.citylife.MunicipalDistributionServer.initialize(level,plan,road,workGraph,workCities);
                    for(long key:chunks){var chunk=level.getChunkSource().getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));if(chunk!=null)com.huntersandgates.citylife.MunicipalDistributionServer.observeLoadedChunk(level,chunk);}
                    helper.assertTrue(source.municipalOreSupplier()&&count(sourceStock,Items.IRON_PICKAXE)==1,
                            "The road fixture retains the native supplier's one finite commissioned pickaxe and original ore yard");
                }
                tank = MunicipalWaterFixtures.cells(civic).stream().filter(c -> c.block() == Blocks.WATER_CAULDRON).findFirst().orElseThrow().position();
                if(!roadMaintenance)helper.assertTrue(MunicipalRepairSupply.locker(civic).distSqr(tank) > 144,
                        "Original locker and cistern attendance spheres are disjoint, so real delivery and later refill are independently observable");
                addViewer(roadMaintenance?roof(source):source.entrance().offset(-8, 0, 0));
                addViewer(roadMaintenance?roof(civic):civic.entrance().offset(-8, 0, 0));
                customer = addViewer(shop.entrance().offset(-2, 0, 0));
                customer.state().golds = 100;
                customerWallet = PlayerGuildFunds.balance(customer.player);
                if(ordinaryTravelScene)for(var facility:plan.facilities())
                    if(!facility.id().equals(source.id())&&!facility.id().equals(civic.id())&&!facility.municipalDevelopmentLot()&&facility.kind()!=FacilityKind.BUS_STOP)
                        addViewer(roof(facility));
                if(ordinaryTravelScene)coverOrdinaryTravel();
                capture("prepared");
            } catch (Exception | Error failure) { close(); throw failure; }
        }

        private void createPlans() throws ReflectiveOperationException {
            int x = 1_100_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(), 128) * 1_024;
            int z = 600_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(), 128) * 1_024;
            if(declaredSceneOrigin!=null){x=declaredSceneOrigin.x();z=declaredSceneOrigin.z();}
            var countries = List.of(new Country(0, "Municipal journey fixture", "Council", "Association",
                    new Bounds(x - 1_024, z - 1_024, x + 1_024, z + 1_024),
                    List.of(new City(0, "Declared component street", x + 8, z + 8, 64, true)), Policy.defaults()));
            var terrain = CityTerrainSurvey.survey(23, countries, (px, pz) -> new CityTerrainSurvey.Heights(72, 72));
            var cities = CitySitePlan.of(23, terrain.countries());
            var graph = RoadNetworkPlan.create(23, terrain.countries(), cities, terrain);
            int front = (cities.sites().getFirst().maxChunkZ() + 1) * 16 + 48;
            int grade = InfrastructurePlan.initialCityGrade(terrain.decisions().getFirst());
            var facilities = new ArrayList<InfrastructurePlan.Facility>();
            // These two original templates face the same existing east-west
            // arm. The unchanged access planner admits a 108-block route;
            // nearby buildings on separate outer spurs need not be walkable.
            facilities.add(facility(FacilityKind.GOVERNMENT, x + (longWorkRoute?200:24), z + 24, grade));
            facilities.add(facility(FacilityKind.WORKSHOP, x - 48, z + 24, grade));
            facilities.add(facility(FacilityKind.SHOP, x - 64, front, grade));
            facilities.add(facility(FacilityKind.SUPERMARKET, x - 128, front, grade));
            facilities.add(facility(FacilityKind.RESTAURANT, x + 128, front, grade));
            facilities.add(facility(FacilityKind.APARTMENT, x + 192, front, grade));
            if(longWorkRoute)facilities.add(facility(FacilityKind.BUS_STOP,x+80,z+24,grade));
            if(roadMaintenance)facilities.add(facility(FacilityKind.HOUSE,x+256,front+64,grade));
            facilities.sort(Comparator.comparing(InfrastructurePlan.Facility::id));
            var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class);
            constructor.setAccessible(true);
            plan = (InfrastructurePlan)constructor.newInstance(23L, cities.fingerprint(), graph.fingerprint(), facilities, List.of(), List.of());
            if(resourceYard)plan=plan.withMunicipalResourceYards();
            else if(roadMaintenance)plan=plan.withCountryMunicipalDistribution();
            plan = RoadGradeAdmission.fit(plan, graph, cities, terrain, List.of(), terrain.countries());
            var access = RoadAccessPlanner.create(graph, List.of(), plan, terrain.countries(), terrain);
            road = RoadConstructionPlan.create(graph, cities, terrain, access, List.of(), (px, pz) -> new CityTerrainSurvey.Heights(70, 70));
            if(roadMaintenance){
                workGraph=graph;workCities=cities;workTerrain=terrain;workCountries=countries;
                roadConduits=new com.huntersandgates.city.infrastructure.MunicipalConduitCountryNetwork(plan,road,graph,cities).country(0).layout();
            }
            source = plan.repairSupplier().orElseThrow();
            civic = plan.facilities().stream().filter(f -> f.kind() == FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            shop = plan.facilities().stream().filter(f -> f.kind() == FacilityKind.SHOP).findFirst().orElseThrow();
            path = new RoadVehicleRoute(road).route(point(source), point(civic)).orElseThrow();
            helper.assertTrue(longWorkRoute?path.distance()>192&&path.distance()<=512:path.distance() > 32 && path.distance() <= 192,
                    "The declared original route preserves its separate short-WALK or long-paid-service admission: distance="
                            + path.distance() + "/points=" + path.points());
        }

        @SuppressWarnings("unchecked") private void buildOriginalGeometry() throws ReflectiveOperationException {
            chunks.addAll(RoadConstructionServer.requiredChunks(path.points()));
            // A second fault waits through normal work/home slots. Construct
            // every admitted ordinary route before native publication; the
            // short single-worksite scene alone cannot qualify that journey.
            if(ordinaryTravelScene)for(var from:plan.facilities())for(var to:plan.facilities()){
                if(from.id().equals(to.id())||from.municipalDevelopmentLot()||to.municipalDevelopmentLot())continue;
                new RoadVehicleRoute(road).route(point(from),point(to)).ifPresent(this::declareTravelPath);
            }
            if(longWorkRoute){
                // Build only actual alternate graph paths around individual
                // spans near this declared worksite, before native publication.
                // No later repair callback is allowed to create a detour road.
                var router=new RoadVehicleRoute(road);var center=civic.entrance();
                for(var span:road.spans()){
                    var a=road.vertices().get(span.from()).point();var b=road.vertices().get(span.to()).point();
                    if(Math.max(a.x(),b.x())<center.getX()-48||Math.min(a.x(),b.x())>center.getX()+48
                            ||Math.max(a.z(),b.z())<center.getZ()-48||Math.min(a.z(),b.z())>center.getZ()+48)continue;
                    router.route(point(source),point(civic),Set.of(),(first,last)->
                            !(first.equals(a)&&last.equals(b)||first.equals(b)&&last.equals(a))).ifPresent(this::declareTravelPath);
                    router.route(point(civic),point(source),Set.of(),(first,last)->
                            !(first.equals(a)&&last.equals(b)||first.equals(b)&&last.equals(a))).ifPresent(this::declareTravelPath);
                }
            }
            for (var facility : plan.facilities()) {
                var box = facility.footprint();
                for (int x = Math.floorDiv(box.minX(), 16); x <= Math.floorDiv(box.maxX(), 16); x++)
                    for (int z = Math.floorDiv(box.minZ(), 16); z <= Math.floorDiv(box.maxZ(), 16); z++) chunks.add(ChunkPos.asLong(x, z));
            }
            // Loaded native pathfinding neighbors are an explicit fixture
            // prerequisite, not a production force-load or extra path surface.
            for (long key : List.copyOf(chunks)) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                chunks.add(ChunkPos.asLong(ChunkPos.getX(key) + dx, ChunkPos.getZ(key) + dz));
            var infrastructure = InfrastructureSavedData.create(plan);
            var roads = RoadConstructionSavedData.create(road);
            int top = plan.facilities().stream().mapToInt(InfrastructurePlan.Facility::maximumY).max().orElseThrow();
            for (long key : chunks) {
                var position = new ChunkPos(key);
                if (!level.getForcedChunks().contains(key)) { level.setChunkForced(position.x, position.z, true); forced.add(key); }
                var chunk = RoadFurnitureGameTests.chunk(level, position);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                    for (int y = 64; y < 70; y++) chunk.setBlockState(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), false);
                RoadConstruction.build(chunk, road);
                if(roadMaintenance){chunk.setData(RoadConstructionServer.CHUNK_PROOF,road.fingerprint());com.huntersandgates.city.infrastructure.MunicipalConduitConstruction.build(chunk,roadConduits.geometry());}
                InfrastructureGeneration.build(chunk, plan);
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

        private void declareTravelPath(RoadVehicleRoute.Path route){
            if(declaredTravelPaths.stream().noneMatch(p->p.fingerprint().equals(route.fingerprint())))declaredTravelPaths.add(route);
            chunks.addAll(RoadConstructionServer.requiredChunks(route.points()));
        }
        /** Stationary observers occupy existing supported sidewalk cells.
         * All declared original alternate routes are observed as well. */
        private void coverOrdinaryTravel()throws Exception{
            for(var route:declaredTravelPaths)for(double distance=0;distance<=route.distance();distance+=32){
                var sample=route.sample(distance,0);var center=new Vec3(sample.x(),sample.y(),sample.z());
                if(viewers.stream().anyMatch(v->v.player.position().distanceToSqr(center)<80*80))continue;
                BlockPos support=null;
                for(double side:new double[]{7,6,5.5,-7,-6,-5.5}){
                    var lateral=route.sample(distance,side);var feet=BlockPos.containing(lateral.x(),lateral.y(),lateral.z());
                    var box=new net.minecraft.world.phys.AABB(feet.getX()+.2,feet.getY(),feet.getZ()+.2,feet.getX()+.8,feet.getY()+1.9,feet.getZ()+.8);
                    if(level.hasChunkAt(feet)&&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)
                            &&level.noCollision(box)&&!level.containsAnyLiquid(box)){support=feet;break;}
                }
                helper.assertTrue(support!=null,"An ordinary travel observer requires existing supported original sidewalk");
                addViewer(support);
            }
        }
        private BlockPos roof(InfrastructurePlan.Facility facility){
            var point=facility.entrance().relative(facility.facing().getOpposite(),3).atY(facility.groundY()+facility.kind().floors()*5+1);
            helper.assertTrue(level.getBlockState(point.below()).isFaceSturdy(level,point.below(),Direction.UP)
                    &&level.noCollision(new net.minecraft.world.phys.AABB(point)),"A road-work observer starts on an existing supported roof above native traffic");
            return point;
        }
        private TestHunters addViewer(BlockPos position) throws Exception {
            var viewer = TestHunters.unawakened(helper); viewers.add(viewer);
            viewer.player.setPos(Vec3.atBottomCenterOf(position));
            level.addNewPlayer(viewer.player); society.registerPlayer(viewer.player);
            return viewer;
        }

        void start() {
            if (repairRestart) throw new IllegalStateException("Repair restart owns its separate checkpoint observer");
            if (bucketReturnJourney) throw new IllegalStateException("Bucket return owns its separate continuation observer");
            NativeFixtureReadiness.run(helper, "municipal_water_walking_journey",
                    () -> NativeFixtureReadiness.ready(level, chunks, source.groundY() + 1)
                            && com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())
                            && society.data.isWorldAgeInitialized(), NATIVE_CYCLE_TICKS + JOURNEY_TICKS + 1,
                    () -> { try { step(); } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); } },
                    this::close, this::diagnostics);
        }

        void publish() throws ReflectiveOperationException {
            helper.assertTrue(worker.gold() == 0 && worker.trip() == null && worker.destination().isEmpty()
                    && worker.location().equals(source.id()), "Initial engineer and conserved zero-fare budget survive real native preparation");
            var quote = TransportService.quote(level.getServer(), source.id(), civic.id(), worker.gold(), Set.of(Mode.WALK));
            helper.assertTrue(quote.available() && quote.fare() == 0 && quote.legs().size() == 1
                    && quote.legs().getFirst().mode() == Mode.WALK && quote.legs().getFirst().status() == ServiceStatus.READY
                    && quote.legs().getFirst().verification().equals(path.fingerprint()),
                    "The original itinerary service quotes the actual built corridor and its ordinary zero WALK fare");
            field(worker, "routine", CityLifeState.Routine.WORKING);
            field(worker, "lastRoutineSlot", level.getGameTime() / 6_000);
            CityReconstruction.advance(level, state, CityLifeService.cycle(level.getServer()), 8);
            helper.assertTrue(worker.id().equals(job.repairWorker()), "Actual elapsed native cycle permits the original work owner to reserve the existing engineer");
            state.density(1);
            body = bucketReturnJourney ? new NativeJourneyVillager(level,state) : EntityType.VILLAGER.create(level);
            helper.assertTrue(body != null, "Original engineer has a native villager body");
            body.setUUID(worker.id()); body.setPersistenceRequired();
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
            initialPosition = Vec3.atBottomCenterOf(source.entrance()); body.setPos(initialPosition);
            helper.assertTrue(level.addFreshEntity(body) && level.getEntity(worker.id()) == body,
                    "Only initial publication places the actual engineer at the original supplier entrance");
            previousPosition = initialPosition; started = level.getGameTime();
            originalGold = state.totalGold(); treasury = state.publicBalance(0);
            observedMoney = moneyBoundary(); originalAccountGold = observedMoney.total();
            originalExternalInflow = state.externalInflow(); originalExternalOutflow = state.externalOutflow();
            originalTransportSettlement = observedMoney.settledCountryZero();
            supplierValue = company.cash() + company.totalWages() + stockValue(company);
            allStockValue = stockValue(); sales = company.totalSales();
            capture("published");
        }

        private void step() throws ReflectiveOperationException {
            if (closed) return;
            if (outboundPassed) return;
            long now = level.getGameTime();
            if (job == null) {
                helper.assertTrue(MunicipalWaterFixtures.cells(civic).stream().filter(c -> c.block() == Blocks.WATER_CAULDRON)
                        .allMatch(c -> MunicipalWaterFixtures.waterLevel(level.getBlockState(c.position())) == 3)
                        && state.repairs().stream().noneMatch(j -> j.work() == CityLifeState.RepairWork.WATER_REFILL),
                        "Both original cisterns stay full until ordinary native initialization and fixture readiness are complete");
                helper.assertTrue(level.setBlock(tank, Blocks.CAULDRON.defaultBlockState(), 3), "Initialized fixture creates one actual dry original cistern");
                observeWater(); observeWater();
                var work = state.repairs().stream().filter(j -> j.work() == CityLifeState.RepairWork.WATER_REFILL).toList();
                helper.assertTrue(work.size() == 1 && work.getFirst().blocks().size() == 1
                        && work.getFirst().observedCycle() == CityLifeService.cycle(level.getServer()),
                        "The original observer records exactly one real-water demand in the current initialized native cycle");
                job = work.getFirst();
                helper.assertTrue(!MunicipalWaterService.reading(level.getServer(), shop.id()).available()
                        && !CityLifeService.buyGoods(customer.player, shop.id(), "bread", 1).ok()
                        && PlayerGuildFunds.balance(customer.player) == customerWallet,
                        "The actual shortage blocks the original retail owner without charging the waiting customer");
                capture("observed_initialized_demand");
            }
            if (body == null) {
                if (cycleWaitStarted < 0) { cycleWaitStarted = now; capture("waiting_for_original_native_cycle"); }
                if (CityLifeService.cycle(level.getServer()) <= job.observedCycle()) {
                    if ((now - cycleWaitStarted) % 1_000 == 0) capture("waiting_for_original_native_cycle");
                    helper.assertTrue(now - cycleWaitStarted < NATIVE_CYCLE_TICKS,
                            "Real demand must mature through the unchanged native 24,000-tick simulation owner: " + diagnostics());
                    return;
                }
                publish(); return;
            }
            helper.assertTrue(now - started < JOURNEY_TICKS, "Actual journey exceeded its separate 2,400-tick movement budget: " + diagnostics());
            helper.assertTrue(level.getEntity(worker.id()) == body && body.isAlive() && !body.isRemoved()
                    && !body.isPassenger() && !body.isNoAi() && !body.isNoGravity(),
                    "The same published engineer remains present with normal native movement and gravity");
            double movement = body.position().distanceTo(previousPosition);
            largestStep = Math.max(largestStep, movement); walked += movement;
            helper.assertTrue(movement <= 1.5, "Cumulative every-tick observation rejects a relocated or synthetic-arrival body: " + movement);
            observedMoney = moneyBoundary();
            long settledFares = observedMoney.settledCountryZero() - originalTransportSettlement;
            helper.assertTrue(observedMoney.total() == originalAccountGold && state.totalGold() == originalGold + settledFares
                    && state.externalInflow() == originalExternalInflow + settledFares && state.externalOutflow() == originalExternalOutflow,
                    "Original city, native wallets and transport custody conserve money; only actual settled fares enter the city during work");
            helper.assertTrue(sourceStock.getItem(4).is(Items.GOLD_INGOT) && sourceStock.getItem(4).getCount() == 5,
                    "Unrelated original native supplier stock remains intact");
            helper.assertTrue(count(sourceStock, Items.WATER_BUCKET) + count(destinationStock, Items.WATER_BUCKET)
                    + (job.repairCargo() == null ? 0 : 1) == 1 - job.restored()
                    && count(sourceStock, Items.BUCKET) + count(destinationStock, Items.BUCKET) == job.restored(),
                    "Every native tick conserves the single declared bucket across original inventory, persisted custody and refill output");

            if (job.repairCargo() != null) {
                helper.assertTrue(job.repairCargo().carrier().equals(worker.id()) && job.repairCargo().supplier().equals(source.id())
                        && job.repairCargo().item().equals("minecraft:water_bucket") && count(sourceStock, Items.WATER_BUCKET) == 0,
                        "Original persisted courier custody contains precisely the actual removed supplier bucket");
                if (pickedUp < 0) {
                    pickedUp = now;
                    helper.assertTrue(company.totalSales() == sales && count(destinationStock, Items.WATER_BUCKET) == 0,
                            "Actual pickup remains unpaid and does not create destination inventory");
                }
            }
            if (worker.trip() != null && tripId == null) {
                tripId = worker.trip(); booked = now;
                helper.assertTrue(pickedUp >= 0, "The original scheduler books travel only after actual material pickup");
            }
            Trip ticket = tripId == null ? null : TransportService.trip(level.getServer(), tripId);
            if (tripId != null) {
                helper.assertTrue(ticket != null && ticket.actor().kind() == ActorKind.CIVILIAN && ticket.actor().id().equals(worker.id())
                        && ticket.origin().equals(source.id()) && ticket.destination().equals(civic.id()) && ticket.routes().size() == 1
                        && ticket.paid() == 0 && ticket.refundable() == 0,
                        "The original ticket retains its real actor, endpoints and exact quoted payment");
                var route = TransportService.state(level.getServer()).route(ticket.currentRoute());
                helper.assertTrue(route.mode() == Mode.WALK && route.status() == ServiceStatus.READY
                        && route.verification().equals(path.fingerprint()) && TransportService.roadPath(level, route) != null,
                        "The booked trip uses the admitted original WALK service and verified physical geometry");
                if (!ticket.terminal()) {
                    helper.assertTrue(tripId.equals(worker.trip()) && worker.location().equals(source.id())
                            && worker.destination().equals(civic.id()) && job.repairCargo() != null
                            && !CityLifeService.mayAdvanceOffscreen(level.getServer(), tripId),
                            "Actual native observers prevent offscreen completion; logical arrival and cargo delivery remain pending");
                    if (road.surface(body.getBlockX(), body.getBlockZ()).isPresent()) roadSamples++;
                } else if (arrived < 0) {
                    arrived = now;
                    helper.assertTrue(ticket.status() == Status.ARRIVED && now > booked
                            && Math.min(body.position().distanceToSqr(Vec3.atBottomCenterOf(civic.entrance())),
                                previousPosition.distanceToSqr(Vec3.atBottomCenterOf(civic.entrance()))) <= 16
                            && walked > 32 && roadSamples > 10,
                            "Original trip completion follows actual observed walking into the native destination entrance");
                }
            }
            if (pickedUp >= 0 && job.repairCargo() == null && delivered < 0) {
                delivered = now;
                helper.assertTrue(arrived >= 0 && worker.trip() == null && worker.destination().isEmpty()
                        && worker.location().equals(civic.id()) && count(destinationStock, Items.WATER_BUCKET) == 1
                        && company.totalSales() == sales + 26 && !job.complete(),
                        "Original attended locker delivery follows real arrival, credits exactly 26 gold and leaves cistern work pending");
            }
            long deliveryPayment = delivered < 0 ? 0 : 26;
            helper.assertTrue(state.publicBalance(0) == treasury + stockValue() - allStockValue - deliveryPayment - job.restored() + settledFares
                    && company.cash() + company.totalWages() + stockValue(company) == supplierValue + deliveryPayment + job.restored(),
                    "Actual delivery and labor conserve exact treasury/company credit while accounting for the original separately funded stock owner");
            String stage = job.complete() ? "refilled" : delivered >= 0 ? "delivered" : arrived >= 0 ? "arrived"
                    : tripId != null ? "walking" : pickedUp >= 0 ? "picked_up" : "approaching_supplier";
            if (!stage.equals(lastStage) || (now - started) % 20 == 0) capture(stage);
            previousPosition = body.position();
            if (!job.complete()) return;
            helper.assertTrue(delivered >= 0 && now > delivered && job.restored() == 1 && job.repairWorker() == null
                    && MunicipalWaterFixtures.waterLevel(level.getBlockState(tank)) == 3
                    && count(sourceStock, Items.WATER_BUCKET) == 0 && count(destinationStock, Items.WATER_BUCKET) == 0
                    && count(destinationStock, Items.BUCKET) == 1 && company.totalSales() == sales + 26
                    && body.distanceToSqr(Vec3.atCenterOf(tank)) <= 36,
                    "Actual attended work consumes the sole real water bucket, preserves its empty container and pays exactly one additional labor gold");
            helper.assertTrue(MunicipalWaterService.reading(level.getServer(), shop.id()).available(), "Observed real refill restores ordinary utility allocation");
            helper.assertTrue(CityLifeService.buyGoods(customer.player, shop.id(), "bread", 1).ok()
                    && PlayerGuildFunds.balance(customer.player) == customerWallet - 4
                    && state.totalGold() == originalGold + settledFares + 4
                    && state.externalInflow() == originalExternalInflow + settledFares + 4
                    && state.externalOutflow() == originalExternalOutflow && moneyBoundary().total() == originalAccountGold,
                    "Original retail reopening transfers four native customer gold into existing city accounts");
            observedMoney = moneyBoundary();
            if(bucketReturnJourney){outboundPassed=true;capture("retail_reopened");return;}
            passed = true; capture("retail_reopened"); close(); helper.succeed();
        }

        private record MoneyBoundary(long tick, long cityGold, long hunterGold, long viewerGold,
                                     long transportHeld, long settledCountryZero) {
            long total() { return Math.addExact(Math.addExact(cityGold, hunterGold), Math.addExact(viewerGold, transportHeld)); }
        }

        /** The city is an open account: original native Hunters can buy trips
         * while this engineer works. Count their real wallets and the original
         * transport escrow/refund/revenue owner, then independently derive the
         * public receipt from actually completed paid route legs. No external
         * counter alone authorizes an unexplained credit. */
        private MoneyBoundary moneyBoundary() {
            long hunters = 0, players = 0, held = 0, earnedCountryZero = 0;
            for (var profile : society.data.allHunterProfiles()) {
                if (profile != null && profile.hunterId != null) hunters = Math.addExact(hunters, profile.marketGold);
            }
            for (var viewer : viewers) players = Math.addExact(players, PlayerGuildFunds.balance(viewer.player));
            var transport = TransportService.state(level.getServer());
            if (transport == null) throw new IllegalStateException("Original transport account disappeared during the journey");
            for (var ticket : transport.trips()) {
                held = Math.addExact(held, ticket.refundable());
                long remainingPaid = ticket.paid();
                int completedLegs = ticket.leg() + (ticket.status() == Status.ARRIVED ? 1 : 0);
                for (int leg = 0; leg < completedLegs; leg++) {
                    var route = transport.route(ticket.routes().get(leg));
                    if (route == null) throw new IllegalStateException("A paid completed leg lost its original route");
                    long earned = Math.min(remainingPaid, route.fare());
                    remainingPaid -= earned;
                    if (route.country() == 0) earnedCountryZero = Math.addExact(earnedCountryZero, earned);
                }
            }
            // Strict codec validation is part of this assertion boundary. The
            // separate diagnostic reader still preserves evidence if it fails.
            var encoded = TransportCodec.encode(transport);
            for (String account : List.of("revenue", "refunds"))
                for (var raw : encoded.getList(account, net.minecraft.nbt.Tag.TAG_COMPOUND))
                    held = Math.addExact(held, ((net.minecraft.nbt.CompoundTag)raw).getLong("amount"));
            return new MoneyBoundary(level.getGameTime(), state.totalGold(), hunters, players, held,
                    earnedCountryZero - transport.revenue(0));
        }

        private void observeWater() throws ReflectiveOperationException {
            var method = MunicipalWaterMaintenance.class.getDeclaredMethod("observe", ServerLevel.class, CityLifeState.class, InfrastructurePlan.class, long.class);
            method.setAccessible(true); method.invoke(null, level, state, plan, CityLifeService.cycle(level.getServer()));
        }

        private void capture(String stage) {
            lastStage = stage;
            var row = new LinkedHashMap<String, Object>();
            row.put("stage", stage); row.put("tick", level.getGameTime()); row.put("native_cycle", CityLifeService.cycle(level.getServer()));
            row.put("position", body == null ? List.of() : List.of(body.getX(), body.getY(), body.getZ()));
            row.put("location", worker == null ? "" : worker.location()); row.put("destination", worker == null ? "" : worker.destination());
            row.put("trip", tripId == null ? "" : tripId.toString());
            var ticket = tripId == null ? null : TransportService.trip(level.getServer(), tripId);
            row.put("trip_status", ticket == null ? "" : ticket.status().name()); row.put("trip_elapsed", ticket == null ? 0 : ticket.elapsed());
            row.put("cargo", job == null || job.repairCargo() == null ? "" : job.repairCargo().item());
            row.put("source_water_buckets", count(sourceStock, Items.WATER_BUCKET)); row.put("destination_water_buckets", count(destinationStock, Items.WATER_BUCKET));
            row.put("empty_buckets", count(destinationStock, Items.BUCKET)); row.put("restored", job == null ? 0 : job.restored());
            row.put("cistern_level", tank == null ? -1 : MunicipalWaterFixtures.waterLevel(level.getBlockState(tank)));
            row.put("treasury", state.publicBalance(0)); row.put("company_cash", company == null ? 0 : company.cash());
            row.put("company_sales", company == null ? 0 : company.totalSales()); row.put("company_wages", company == null ? 0 : company.totalWages());
            row.put("total_city_gold", state.totalGold()); row.put("walked", walked); row.put("largest_tick_step", largestStep);
            if (observedMoney != null) row.put("last_money_boundary", observedMoney);
            row.put("city_initial_capital", state.initialCapital()); row.put("city_external_inflow", state.externalInflow());
            row.put("city_external_outflow", state.externalOutflow());
            var publicBalances = new LinkedHashMap<Integer, Long>();
            for (int country = 0; country < 32; country++) publicBalances.put(country, state.publicBalance(country));
            row.put("public_balance_by_country", publicBalances);
            row.put("civilian_accounts", state.civilians().stream().map(c -> Map.of("id", c.id(), "gold", c.gold())).toList());
            row.put("business_accounts", state.businesses().stream().map(b -> Map.of("facility", b.facility(), "cash", b.cash(),
                    "sales", b.totalSales(), "wages", b.totalWages(), "stock", b.stock())).toList());
            row.put("native_viewer_accounts", viewers.stream().map(v -> Map.of("id", v.player.getUUID(),
                    "gold", PlayerGuildFunds.balance(v.player))).toList());
            row.put("transport_accounts", transportAccounts());
            row.put("native_hunter_wallet_observations", hunterWalletObservations());
            trace.add(row);
        }

        /** Read the existing bounded owner records. Revenue is the owner's
         * current unsettled balance, not an inferred cumulative receipt. */
        private Map<String, Object> transportAccounts() {
            var transport = TransportService.state(level.getServer());
            if (transport == null) return Map.of("available", false);
            var accounts = new LinkedHashMap<String, Object>();
            accounts.put("available", true); accounts.put("changes", transport.changes());
            accounts.put("routes", transport.routes()); accounts.put("trips", transport.trips());
            try {
                var encoded = TransportCodec.encode(transport);
                var revenue = new ArrayList<Map<String, Object>>();
                for (var raw : encoded.getList("revenue", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                    var entry = (net.minecraft.nbt.CompoundTag)raw;
                    revenue.add(Map.of("country", entry.getInt("country"), "amount", entry.getLong("amount")));
                }
                accounts.put("unsettled_revenue", revenue);
                var refunds = new ArrayList<Map<String, Object>>();
                for (var raw : encoded.getList("refunds", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                    var entry = (net.minecraft.nbt.CompoundTag)raw; var owner = entry.getCompound("owner");
                    refunds.add(Map.of("kind", owner.getString("kind"), "id", owner.getUUID("id"), "amount", entry.getLong("amount")));
                }
                accounts.put("refunds", refunds);
            } catch (RuntimeException unreadable) {
                // Diagnostic validation must preserve the raw ticket evidence
                // and the original gameplay assertion that triggered cleanup.
                accounts.put("codec_read_error", unreadable.getClass().getName() + ": " + unreadable.getMessage());
            }
            return accounts;
        }

        /** Values are observed native balances at these trace ticks. A value
         * change is not labelled a payment without its original ticket. */
        private Map<String, Object> hunterWalletObservations() {
            var profiles = society.data.allHunterProfiles();
            int limit = com.huntersandgates.society.commerce.CommerceState.MAX_ACTORS;
            var observations = new ArrayList<Map<String, Object>>();
            var current = new HashMap<UUID, Long>();
            for (var profile : profiles.stream().filter(p -> p != null && p.hunterId != null)
                    .sorted(Comparator.comparing(p -> p.hunterId)).limit(limit).toList()) {
                long gold = profile.marketGold;
                current.put(profile.hunterId, gold);
                Long previous = observedHunterWallets.get(profile.hunterId);
                if (previous != null && previous.longValue() == gold) continue;
                var value = new LinkedHashMap<String, Object>();
                value.put("id", profile.hunterId); value.put("observed_gold", gold);
                if (previous != null) value.put("previous_observed_gold", previous);
                observations.add(value);
            }
            var noLongerObserved = observedHunterWallets.keySet().stream().filter(id -> !current.containsKey(id)).sorted().toList();
            observedHunterWallets.clear(); observedHunterWallets.putAll(current);
            return Map.of("native_profile_count", profiles.size(), "observed_profile_count", current.size(), "owner_limit", limit,
                    "changed_values", observations, "no_longer_observed", noLongerObserved);
        }

        private String diagnostics() {
            var navigation = body == null ? null : body.getNavigation().getPath();
            return NativeFixtureReadiness.describe(level, chunks, source == null ? 72 : source.groundY() + 1, preparationStarted)
                    + "/stage=" + lastStage + "/observed_cycle=" + (job == null ? "none" : job.observedCycle())
                    + "/native_cycle=" + CityLifeService.cycle(level.getServer()) + "/body=" + (body == null ? "none" : body.position())
                    + "/native_bootstrap=" + com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())
                    + "/native_world_age=" + society.data.isWorldAgeInitialized() + "/last_simulation_tick=" + society.data.getLastSimulationTick()
                    + "/lookup=" + (body != null && worker != null && level.getEntity(worker.id()) == body)
                    + "/path_target=" + (navigation == null ? "none" : navigation.getTarget())
                    + "/path_done=" + (body == null ? "none" : body.getNavigation().isDone())
                    + "/recent=" + trace.subList(Math.max(0, trace.size() - 3), trace.size()).stream().map(row -> {
                        var brief = new LinkedHashMap<>(row);
                        brief.keySet().removeAll(Set.of("public_balance_by_country", "civilian_accounts", "business_accounts",
                                "transport_accounts", "native_hunter_wallet_observations"));
                        return brief;
                    }).toList();
        }

        @Override public void close() {
            if (closed) return; closed = true;
            if(roadMaintenance)com.huntersandgates.citylife.MunicipalDistributionServer.clear(level);
            RuntimeException receiptFailure = null;
            var cleanupFailures = new ArrayList<Throwable>();
            try {
                capture(passed ? "passed_before_cleanup" : "stopped_before_cleanup");
                var evidence = new LinkedHashMap<String, Object>();
                evidence.put("passed", passed); evidence.put("scope", roadMaintenance?"Shared original-template road work scene only; its complete native work receipt is separate":repairRestart ? "Fresh-only original-template repair street; a failed constructor is not restart evidence" : "Authored original-template street; actual native walking, custody and payments; no natural generation or upstream bucket production claim");
                if(bucketReturnJourney){evidence.put("bucket_return_journey",true);evidence.put("original_outbound_assertions_passed",outboundPassed);}
                if(body instanceof NativeJourneyVillager observed){
                    evidence.put("actual_native_dismount_calls",observed.history());
                    evidence.put("actual_native_movement_before_cleanup",observed.observation());
                }
                evidence.put("infrastructure", plan == null ? "" : plan.fingerprint()); evidence.put("roads", road == null ? "" : road.fingerprint());
                evidence.put("route", path == null ? "" : path.fingerprint()); evidence.put("route_distance", path == null ? 0 : path.distance());
                evidence.put("route_points", path == null ? List.of() : path.points().stream().map(p -> List.of(p.x(), p.z())).toList());
                evidence.put("facility_entrances", plan == null ? List.of() : plan.facilities().stream()
                        .map(f -> Map.of("id", f.id(), "position", List.of(f.entrance().getX(), f.entrance().getY(), f.entrance().getZ()))).toList());
                evidence.put("initial_budget_transfer", travelBudgetTransfer);
                evidence.put("native_cycle_wait_limit", NATIVE_CYCLE_TICKS); evidence.put("journey_tick_limit", JOURNEY_TICKS);
                evidence.put("actual_cycle_wait_ticks", started < 0 || cycleWaitStarted < 0 ? -1 : started - cycleWaitStarted);
                evidence.put("actual_journey_ticks", started < 0 ? -1 : level.getGameTime() - started);
                evidence.put("original_whole_account_gold", originalAccountGold);
                evidence.put("original_city_external_inflow", originalExternalInflow);
                evidence.put("original_city_external_outflow", originalExternalOutflow);
                evidence.put("original_transport_settlement", originalTransportSettlement);
                evidence.put("ordinary_travel_scene",ordinaryTravelScene);
                evidence.put("declared_constructed_chunks",chunks.size());
                evidence.put("declared_original_travel_paths",declaredTravelPaths.stream().map(p->Map.of("fingerprint",p.fingerprint(),"distance",p.distance(),"points",p.points())).toList());
                evidence.put("city_checkpoint_before_cleanup", com.google.gson.JsonParser.parseString(CityLifeCodec.encode(state)));
                evidence.put("accounting_observation_scope", "Actual owner counters and accounts at each existing trace tick; native wallet changes are observations, not attributed transfers; transport revenue is unsettled balance");
                evidence.put("diagnostic", diagnostics()); evidence.put("trace", trace);
                var folder = Path.of("municipal-journey-evidence"); Files.createDirectories(folder);
                Files.writeString(folder.resolve(receiptFilename), new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
            } catch (Exception failure) {
                com.mojang.logging.LogUtils.getLogger().error("Could not preserve municipal journey evidence", failure);
                if (passed) receiptFailure = new IllegalStateException("Successful municipal journey requires its promised native receipt", failure);
            } finally {
                cleanup(cleanupFailures, () -> { if(body instanceof NativeJourneyVillager observed)observed.stopObserving(); if (body != null) body.discard(); });
                cleanup(cleanupFailures, () -> {
                    if (roadsInstalled) { if (previousRoads == null) activeRoads.remove(level); else activeRoads.put(level, previousRoads); }
                });
                cleanup(cleanupFailures, () -> TransportService.stopped(level.getServer()));
                for (long key : forced) cleanup(cleanupFailures, () -> level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false));
                for (var viewer : viewers) cleanup(cleanupFailures, viewer::close);
                cleanup(cleanupFailures, society::close);
            }
            if (!cleanupFailures.isEmpty()) {
                if (receiptFailure == null) receiptFailure = new IllegalStateException("Municipal journey fixture cleanup failed");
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

    private static Point point(InfrastructurePlan.Facility facility) { return new Point(facility.entrance().getX(), facility.entrance().getZ()); }
    private static InfrastructurePlan.Facility facility(FacilityKind kind, int x, int z, int grade) {
        var box = new InfrastructurePlan.Footprint(x, z, x + kind.width() - 1, z + kind.depth() - 1);
        String template = MunicipalPowerFixtures.supported(kind) ? InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY
                : kind == FacilityKind.WORKSHOP ? InfrastructurePlan.REPAIR_SUPPLIER_TEMPLATE_POLICY : InfrastructurePlan.TEMPLATE_POLICY;
        return new InfrastructurePlan.Facility("f/0/0/" + kind.name().toLowerCase(Locale.ROOT) + "/0", new SiteKey(0, 0), kind,
                box, grade, Direction.NORTH, template, InfrastructurePlan.rooms(kind, box, grade));
    }
    private static int count(BarrelBlockEntity barrel, Item item) {
        if (barrel == null) return 0;
        int count = 0; for (int i = 0; i < barrel.getContainerSize(); i++) if (barrel.getItem(i).is(item)) count += barrel.getItem(i).getCount();
        return count;
    }
    private static void field(Object target, String name, Object value) throws ReflectiveOperationException {
        var field = target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target, value);
    }
}
