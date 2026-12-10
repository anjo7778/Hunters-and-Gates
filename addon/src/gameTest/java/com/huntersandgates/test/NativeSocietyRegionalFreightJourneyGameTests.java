package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.CityAutopilotAttachment;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Declared component inputs: four admitted original facility records in two
 * cities, their relevant native asset cells, finite initial stock, one built
 * road and three fixed observers. This does not certify generated cities,
 * complete building commissioning, downstream production or restart durability.
 * Booking, custody, vehicle publication, driving, arrival and settlement use
 * the original owners. The unique batch isolates the temporary service state. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRegionalFreightJourneyGameTests {
    private static final int GAMEPLAY_TICKS = 2_400, GROUND = 80, DISTANCE = 288;
    private static int lanes;
    private NativeSocietyRegionalFreightJourneyGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_regional_leather_physical_freight",
            timeoutTicks = NativeFixtureReadiness.SETUP_TICK_BACKSTOP + GAMEPLAY_TICKS + 2)
    public static void originalPublicLeatherTravelsBetweenCitiesInTheSameNativeVan(GameTestHelper helper) throws Exception {
        new Journey(helper).start();
    }

    private static final class Journey implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture society;
        final ServerLevel level;
        final CityLifeState city;
        final TransportState transport;
        final UUID fixtureId = UUID.randomUUID();
        final long preparationStarted = System.nanoTime();
        final Actor publicActor = new Actor(ActorKind.PUBLIC, new UUID(0, 1));
        final Set<Long> chunks = new TreeSet<>(), forced = new TreeSet<>();
        final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();
        final Map<Long, String> originalProofs = new LinkedHashMap<>();
        final List<TestHunters> observers = new ArrayList<>();
        final List<Vec3> observerPositions = new ArrayList<>();
        final Consumer<LevelTickEvent.Post> beforeRoad = this::beforeRoad;
        final Consumer<LevelTickEvent.Post> afterRoad = this::afterRoad;
        InfrastructurePlan plan;
        InfrastructurePlan.Facility source, receiver, workshop;
        RoadConstructionPlan road;
        RoadVehicleRoute.Path path;
        Map<ServerLevel, Object> activeRoads, geometries;
        Object previousRoads, previousGeometry;
        boolean roadsInstalled, geometryIsolated, listening, ready, closed, arrived, cancellationDenied;
        BarrelBlockEntity sourceStock, receivingStock, workshopStock;
        List<ItemStack> initialSource, dispatchedSource, initialReceiver, deliveredReceiver;
        CompoundTag sourceMetadata, receiverMetadata, initialWorkshop;
        CityLifeState.RepairJob demand;
        CityLifeState.Parcel cancelled, parcel;
        UUID cancelledTrip, tripId, vehicleId, entityId;
        Route route;
        String cargo;
        AutomobileEntity body;
        CityAutopilotAttachment driver;
        Object frame;
        Vec3 initialPosition, previousPosition;
        long started = -1, materialized = -1, arrivalTick = -1, beforeTick = -1;
        long treasury, cityGold, businessCash, inflow, outflow, fare, initialSales, initialWages;
        double travelled, progress, largestStep;
        boolean nativeArrivalWindow;
        int nativeFrames, postArrivalTicks;

        Journey(GameTestHelper helper) throws Exception {
            this.helper = helper;
            society = new NativeSocietyCityLifeGameTests.Fixture(helper, false);
            level = society.level; city = society.state;
            transport = SocietyServices.state(level.getServer()).transport();
            try {
                city.density(0);
                createPlans();
                buildScene();
                initializeStock();
                helper.assertTrue(city.civilians().isEmpty(), "This freight component creates no worker or substitute driver");
            } catch (Exception | Error failure) { close(); throw failure; }
        }

        private void createPlans() throws Exception {
            int x = -1_500_000 - Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(), 128) * 1_024 - (++lanes) * 1_024;
            int z = -1_200_000 - Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(), 128) * 1_024;
            var local = facility(FacilityKind.GOVERNMENT, 0, x + DISTANCE, z, InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY);
            var remote = facility(FacilityKind.GOVERNMENT, 1, x, z, InfrastructurePlan.TEMPLATE_POLICY);
            var shop = facility(FacilityKind.SHOP, 0, x + 96, z + 64, InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY);
            workshop = facility(FacilityKind.WORKSHOP, 0, x + 160, z + 64, InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);
            // A public street continues past both entrances; the booked segment
            // between its original endpoint vertices is exactly 288 blocks.
            var points = List.of(new Point(remote.entrance().getX() - 16, z), point(remote),
                    point(local), new Point(local.entrance().getX() + 16, z));
            String graph = digest("declared-regional-freight-graph:" + points);
            String geometry = digest("declared-regional-freight-facilities:" + List.of(local, remote, shop, workshop));
            String terrain = digest("declared-regional-freight-level:" + GROUND);
            var vertices = points.stream().map(p -> new RoadConstructionPlan.Vertex(p, (GROUND + 1) * 2)).toList();
            var spans = List.of(new RoadConstructionPlan.Span(0, 1), new RoadConstructionPlan.Span(1, 2), new RoadConstructionPlan.Span(2, 3));
            var survey = new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY, RoadConstructionPlan.MIN_SURVEY_CELL);
            var draft = new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY, graph, geometry, terrain, survey,
                    List.of(), List.of(), List.of(), List.of(), vertices, spans, "0".repeat(64));
            var snapshot = new RoadConstructionPlan.Snapshot(draft.policy(), graph, geometry, terrain, survey,
                    List.of(), List.of(), List.of(), List.of(), vertices, spans, RoadConstructionPlan.fingerprint(draft));
            var roadConstructor = RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);
            roadConstructor.setAccessible(true); road = (RoadConstructionPlan)roadConstructor.newInstance(snapshot);
            var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class);
            constructor.setAccessible(true);
            plan = ((InfrastructurePlan)constructor.newInstance(29L, geometry, graph,
                    List.of(local, shop, workshop, remote), List.of(), List.of())).withRegionalRecoveryManufacturing();
            source = plan.facility(local.id()).orElseThrow();
            receiver = plan.facility(remote.id()).orElseThrow();
            workshop = plan.repairSupplier().orElseThrow();
            path = new RoadVehicleRoute(road).route(point(source), point(receiver)).orElseThrow();
            helper.assertTrue(source.countryId() == receiver.countryId() && source.cityId() != receiver.cityId()
                            && plan.municipalFreightOrigin(source) && plan.municipalFreightOrigin(receiver)
                            && receiver.regionalManufacturing() && path.distance() == DISTANCE
                            && road.fingerprint().equals(RoadConstructionPlan.fingerprint(road.snapshot())),
                    "Two distinct admitted city facilities retain their original regional policy and exact frozen road geometry");
        }

        private InfrastructurePlan.Facility facility(FacilityKind kind, int city, int x, int z, String policy) {
            var box = new InfrastructurePlan.Footprint(x, z, x + kind.width() - 1, z + kind.depth() - 1);
            return new InfrastructurePlan.Facility("f/0/" + city + "/" + kind.name().toLowerCase(Locale.ROOT) + "/0",
                    new SiteKey(0, city), kind, box, GROUND, Direction.NORTH, policy, InfrastructurePlan.rooms(kind, box, GROUND));
        }

        @SuppressWarnings("unchecked")
        private void buildScene() throws Exception {
            chunks.addAll(RoadConstructionServer.requiredChunks(List.of(road.vertices().getFirst().point(), road.vertices().getLast().point())));
            for (var facility : plan.facilities()) {
                var box = facility.footprint();
                for (int x = (box.minX() - 2) >> 4; x <= (box.maxX() + 2) >> 4; x++)
                    for (int z = (box.minZ() - 2) >> 4; z <= (box.maxZ() + 2) >> 4; z++) chunks.add(ChunkPos.asLong(x, z));
            }
            for (int distance : new int[]{0, DISTANCE / 2, DISTANCE}) {
                var sample = path.sample(distance, 0);
                var position = new BlockPos((int)Math.floor(sample.x()), GROUND + 1, (int)Math.floor(sample.z()) - 12);
                observerPositions.add(Vec3.atBottomCenterOf(position));
                for (int x = (position.getX() - 2) >> 4; x <= (position.getX() + 2) >> 4; x++)
                    for (int z = (position.getZ() - 2) >> 4; z <= (position.getZ() + 2) >> 4; z++) chunks.add(ChunkPos.asLong(x, z));
            }
            var checkpoint = InfrastructureSavedData.create(plan);
            var roadData = RoadConstructionSavedData.create(road);
            for (long key : chunks) {
                var position = new ChunkPos(key);
                if (!level.getForcedChunks().contains(key)) { level.setChunkForced(position.x, position.z, true); forced.add(key); }
                var live = level.getChunk(position.x, position.z);
                if (road.reservesChunk(position.x, position.z)) {
                    var proto = RoadFurnitureGameTests.chunk(level, position);
                    for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++)
                        for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                            proto.setBlockState(new BlockPos(x, GROUND - 1, z), Blocks.STONE.defaultBlockState(), false);
                    RoadConstruction.build(proto, road);
                    for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++)
                        for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++) {
                            var column = road.surface(x, z); if (column.isEmpty()) continue;
                            for (int y = GROUND - 1; y <= GROUND + RoadConstructionPlan.CLEARANCE + 2; y++) {
                                var at = new BlockPos(x, y, z); set(at, proto.getBlockState(at));
                            }
                            helper.assertTrue(RoadConstruction.traversableColumn(live, x, z, column.get()),
                                    "Every declared road column is physically built with native support and headroom");
                        }
                    originalProofs.put(key, live.hasData(RoadConstructionServer.CHUNK_PROOF) ? live.getData(RoadConstructionServer.CHUNK_PROOF) : null);
                    roadData.markComplete(position.x, position.z, road);
                    live.setData(RoadConstructionServer.CHUNK_PROOF, road.fingerprint());
                }
                // Facility admission is explicit component setup. Only the
                // relevant original cells below are authored, not full buildings.
                if (plan.reservesChunk(position.x, position.z)) checkpoint.markComplete(position.x, position.z);
            }
            for (var facility : plan.facilities()) {
                author(facility, MunicipalRepairSupply.locker(facility));
                if (facility.equals(workshop)) {
                    author(facility, new BlockPos(facility.footprint().minX() + 9, GROUND + 1, facility.footprint().maxZ() - 4));
                    author(facility, MunicipalOreYard.furnace(facility));
                    var terminal = facility.terminal();
                    for (var at : List.of(terminal.below(), terminal, terminal.relative(Direction.SOUTH).below(),
                            terminal.relative(Direction.SOUTH), terminal.relative(Direction.SOUTH).above(),
                            terminal.relative(Direction.SOUTH, 2), terminal.relative(Direction.SOUTH, 2).above())) author(facility, at);
                }
            }
            author(receiver, new BlockPos(receiver.footprint().minX() + 8, GROUND + 1, receiver.footprint().maxZ() - 4));
            society.active.put(level, checkpoint);
            helper.assertTrue(city.bind(plan.fingerprint()), "The original city ledger binds to this one declared plan");
            for (var facility : plan.facilities()) {
                city.registerFacility(facility.id(), facility.kind().name(), facility.countryId(), facility.cityId(), facility.address());
                helper.assertTrue(InfrastructureServer.isReady(level, facility.id())
                                && city.property(facility.id()).owner().equals(CityLifeState.Owner.publicOwner(0)),
                        "The frozen facility is admitted under its unchanged original public owner");
            }
            var active = RoadConstructionServer.class.getDeclaredField("ACTIVE"); active.setAccessible(true);
            activeRoads = (Map<ServerLevel, Object>)active.get(null);
            var constructor = Class.forName(RoadConstructionServer.class.getName() + "$Active").getDeclaredConstructor(
                    RoadConstructionPlan.class, RoadConstructionSavedData.class, RoadConstructionServer.Diagnostics.class, RoadSurfacePalette.class);
            constructor.setAccessible(true);
            previousRoads = activeRoads.put(level, constructor.newInstance(road, roadData,
                    new RoadConstructionServer.Diagnostics(true, 0, 0), RoadSurfacePalette.legacy())); roadsInstalled = true;
            var geometry = TransportService.class.getDeclaredField("GEOMETRY"); geometry.setAccessible(true);
            geometries = (Map<ServerLevel, Object>)geometry.get(null); previousGeometry = geometries.remove(level); geometryIsolated = true;
            helper.assertTrue(RoadConstructionServer.isReady(level, path.points()), "Original road completion admits the exact route");
            for (Vec3 position : observerPositions) {
                var block = BlockPos.containing(position);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    set(block.offset(dx, -1, dz), Blocks.SMOOTH_STONE.defaultBlockState());
                    for (int dy = 0; dy < 3; dy++) set(block.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                }
                var viewer = TestHunters.unawakened(helper); observers.add(viewer);
                viewer.player.getAbilities().invulnerable = true;
                viewer.player.setPos(position); level.addNewPlayer(viewer.player); society.registerPlayer(viewer.player);
            }
        }

        private void initializeStock() {
            sourceStock = barrel(source); receivingStock = barrel(receiver); workshopStock = barrel(workshop);
            helper.assertTrue(sourceStock.isEmpty() && receivingStock.isEmpty() && workshopStock.isEmpty(),
                    "All relevant native inventories are freshly declared empty before finite fixture inputs");
            sourceStock.setItem(0, new ItemStack(Items.LEATHER, 5));
            sourceStock.setItem(7, sentinel("Unrelated original source sticks"));
            receivingStock.setItem(0, new ItemStack(Items.OAK_PLANKS, 9));
            receivingStock.setItem(1, new ItemStack(Items.SUGAR_CANE, 9));
            receivingStock.setItem(9, sentinel("Unrelated original receiving sticks"));
            sourceStock.getPersistentData().putUUID("regional_freight_fixture_owner", fixtureId);
            receivingStock.getPersistentData().putUUID("regional_freight_fixture_owner", fixtureId);
            initialSource = inventory(sourceStock); dispatchedSource = copy(initialSource);
            dispatchedSource.set(0, new ItemStack(Items.LEATHER, 2));
            initialReceiver = inventory(receivingStock); deliveredReceiver = copy(initialReceiver);
            deliveredReceiver.set(2, new ItemStack(Items.LEATHER, 3));
            sourceMetadata = metadata(sourceStock); receiverMetadata = metadata(receivingStock);
            initialWorkshop = workshopStock.saveWithFullMetadata(level.registryAccess()).copy();
        }

        void start() {
            try {
                NativeFixtureReadiness.run(helper, "regional_leather_physical_freight",
                        () -> NativeFixtureReadiness.ready(level, chunks, GROUND + 1)
                                && com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())
                                && society.data.isWorldAgeInitialized(),
                        GAMEPLAY_TICKS, () -> ready = true, this::close, this::diagnostics);
                listening = true;
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LevelTickEvent.Post.class, beforeRoad);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LevelTickEvent.Post.class, afterRoad);
            } catch (RuntimeException | Error failure) { close(); throw failure; }
        }

        private void beforeRoad(LevelTickEvent.Post event) {
            if (event.getLevel() != level || closed || helper.testInfo.isDone() || !ready) return;
            try {
                assertObservers();
                if (started < 0) { if (level.getGameTime() % 20 == 0) book(); return; }
                if (arrived) return;
                helper.assertTrue(body != null && !body.isRemoved() && level.getEntity(entityId) == body,
                        "The original native body cannot disappear before the native arrival event");
                assertCustody();
                var ticket = transport.trip(tripId);
                helper.assertTrue(ticket.materialized() && ticket.status() == Status.TRAVELLING && ticket.elapsed() == 0,
                        "Every pre-arrival frame remains physically owned without abstract elapsed travel");
                observeMotion();
                double parking = AutomobilityAdapter.parkingApproach(body);
                var end = path.sample(path.distance(), 0);
                nativeArrivalWindow = path.distance() - progress <= parking
                        && body.position().distanceToSqr(new Vec3(end.x(), end.y(), end.z())) < Math.pow(parking + 2, 2)
                        && Math.abs(body.getHSpeed()) < .08;
                beforeTick = level.getGameTime();
            } catch (Exception | Error failure) { fail(failure); }
        }

        private void book() throws Exception {
            helper.assertTrue(transport.trips().isEmpty() && transport.vehicles().isEmpty() && city.parcels().isEmpty(),
                    "This isolated component starts without a substituted trip, carrier or parcel");
            treasury = city.publicBalance(0); cityGold = city.totalGold(); businessCash = businessCash();
            inflow = city.externalInflow(); outflow = city.externalOutflow();
            initialSales = sales(); initialWages = wages();
            var terminal = workshop.terminal();
            helper.assertTrue(level.getBlockState(terminal).is(Blocks.LECTERN), "Original demanded hardware exists before observed damage");
            CityReconstruction.observe(level, List.of(terminal)); set(terminal, Blocks.AIR.defaultBlockState());
            demand = city.repairs().stream().filter(j -> j.facility().equals(workshop.id()) && !j.complete()
                    && j.blocks().stream().anyMatch(b -> b.position().equals(new CityLifeState.Position(terminal.getX(), terminal.getY(), terminal.getZ()))))
                    .findFirst().orElseThrow();
            freight();
            cancelled = activeParcel(); cancelledTrip = cancelled.trip();
            var first = transport.trip(cancelledTrip); route = transport.route(first.currentRoute()); fare = route.fare();
            assertRoute(first);
            helper.assertTrue(first.status() == Status.WAITING && !first.materialized() && first.elapsed() == 0
                            && first.paid() == fare && city.publicBalance(0) == treasury - fare,
                    "Original CityFreight books and debits one exact ready public road ticket");
            assertInventory(sourceStock, dispatchedSource, sourceMetadata); assertInventory(receivingStock, initialReceiver, receiverMetadata);
            field(city.property(receiver.id()), "locked", true);
            helper.assertTrue(TransportService.cancelTrip(level.getServer(), publicActor.id(), first.id()).ok(),
                    "Only the original unused public ticket cancellation returns its fare");
            freight(); freight();
            helper.assertTrue(cancelled.status() == CityLifeState.ParcelStatus.CLAIMED && transport.trip(cancelledTrip) == null
                            && city.parcels().size() == 1 && city.publicBalance(0) == treasury
                            && transport.refund(publicActor) == 0 && transport.revenue(0) == 0
                            && city.externalInflow() == inflow + fare && city.externalOutflow() == outflow + fare,
                    "Cancelled stock and one original public refund settle once without rebooking through the locked receiver");
            assertInventory(sourceStock, initialSource, sourceMetadata); assertInventory(receivingStock, initialReceiver, receiverMetadata);
            helper.assertTrue(!TransportService.cancelTrip(level.getServer(), publicActor.id(), cancelledTrip).ok(),
                    "A retired cancellation cannot refund again");
            field(city.property(receiver.id()), "locked", false);
            freight(); parcel = activeParcel(); tripId = parcel.trip(); cargo = parcelItem(parcel);
            var ticket = transport.trip(tripId); assertRoute(ticket);
            helper.assertTrue(!parcel.id().equals(cancelled.id()) && !tripId.equals(cancelledTrip)
                            && ticket.status() == Status.WAITING && !ticket.materialized() && ticket.elapsed() == 0
                            && ticket.createdCycle() == TransportService.clock(level.getServer())
                            && ticket.departureCycle() == ticket.createdCycle()
                            && city.publicBalance(0) == treasury - fare
                            && city.externalOutflow() == outflow + 2 * fare && city.externalInflow() == inflow + fare,
                    "A distinct original paid parcel is admitted at the current native clock before this event's native materialization");
            helper.assertTrue(ItemStack.matches(ItemStack.parseOptional(level.registryAccess(), TagParser.parseTag(cargo)),
                    new ItemStack(Items.LEATHER, 3)), "Original native escrow is exactly three ordinary leather with exact item components");
            started = level.getGameTime();
            System.out.println("HG_REGIONAL_FREIGHT_BOOKED parcel=" + parcel.id() + " trip=" + tripId + " cancelled=" + cancelled.id()
                    + " from=" + source.id() + " to=" + receiver.id() + " route=" + route.id()
                    + " route_distance=" + route.distance() + " fare=" + fare + " tick=" + started);
        }

        private void afterRoad(LevelTickEvent.Post event) {
            if (event.getLevel() != level || closed || helper.testInfo.isDone() || started < 0) return;
            try {
                if (arrived) { verifySettled(); return; }
                var ticket = transport.trip(tripId);
                helper.assertTrue(ticket != null, "Only observed native arrival may retire the original active freight ticket");
                if (body == null) {
                    helper.assertTrue(level.getGameTime() == started && ticket.materialized() && ticket.elapsed() == 0,
                            "The production road event materializes the original ticket in its booking event without offscreen progress");
                    vehicleId = ticket.vehicle();
                    var vehicle = transport.vehicle(vehicleId); entityId = vehicle.entityId();
                    helper.assertTrue(level.getEntity(entityId) instanceof AutomobileEntity, "Original road owner publishes the native delivery van");
                    body = (AutomobileEntity)level.getEntity(entityId);
                    helper.assertTrue(body.getFrontAttachment() instanceof CityAutopilotAttachment, "The original native driver is its autopilot attachment");
                    driver = (CityAutopilotAttachment)body.getFrontAttachment(); frame = body.getFrame();
                    var sample = path.sample(0, 2); initialPosition = new Vec3(sample.x(), sample.y(), sample.z()); previousPosition = initialPosition;
                    helper.assertTrue(body.position().distanceToSqr(initialPosition) < 1e-12 && body.tickCount == 0
                                    && body.getPersistentData().getLong("huntersgates_generation") == 1,
                            "First observation precedes native physics at the exact original route start and generation");
                    materialized = level.getGameTime(); assertCustody();
                    helper.assertTrue(!TransportService.cancelTrip(level.getServer(), observers.getFirst().player.getUUID(), tripId).ok()
                                    && !TransportService.cancelTrip(level.getServer(), publicActor.id(), tripId).ok(),
                            "Neither a stranger nor the public account may cancel the already materialized cargo");
                    cancellationDenied = true; assertCustody();
                    System.out.println("HG_REGIONAL_FREIGHT_MATERIALIZED vehicle=" + vehicleId + " entity=" + entityId
                            + " driver=" + driver.getClass().getName() + " generation=1 elapsed=0 tick=" + materialized);
                    return;
                }
                if (ticket.status() == Status.ARRIVED) {
                    helper.assertTrue(beforeTick == level.getGameTime() && nativeArrivalWindow && travelled >= 256 && nativeFrames > 256
                                    && !ticket.materialized() && ticket.elapsed() == route.duration() && ticket.refundable() == 0
                                    && ticket.completedCycle() == TransportService.clock(level.getServer())
                                    && level.getEntity(entityId) == null && body.isRemoved() && transport.vehicle(vehicleId) == null
                                    && transport.revenue(0) == fare && transport.refund(publicActor) == 0,
                            "The same native event joins actual low-speed terminal attendance to one original arrival and one earned fare");
                    helper.assertTrue(body.getFrontAttachment() == driver && body.getFrame() == frame
                                    && parcel.status() == CityLifeState.ParcelStatus.IN_TRANSIT && parcelItem(parcel).equals(cargo),
                            "No driver, frame or parcel was substituted before native settlement");
                    assertInventory(sourceStock, dispatchedSource, sourceMetadata); assertInventory(receivingStock, initialReceiver, receiverMetadata);
                    arrivalTick = level.getGameTime(); arrived = true;
                    System.out.println("HG_REGIONAL_FREIGHT_NATIVE_ARRIVAL parcel=" + parcel.id() + " trip=" + tripId
                            + " vehicle=" + vehicleId + " entity=" + entityId + " travelled=" + travelled
                            + " progress=" + progress + " largest_step=" + largestStep + " native_frames=" + nativeFrames
                            + " speed=" + body.getHSpeed() + " position=" + body.position()
                            + " pending_revenue=" + transport.revenue(0) + " tick=" + arrivalTick);
                    // The existing custody owner unloads only after the independently
                    // observed native arrival above. No persisted receipt is invented.
                    freight(); freight();
                    assertDelivered();
                } else {
                    helper.assertTrue(ticket.materialized() && ticket.status() == Status.TRAVELLING && ticket.elapsed() == 0
                                    && !body.isRemoved() && level.getEntity(entityId) == body,
                            "No intermediate disappearance or abstract fallback can masquerade as physical arrival");
                    assertCustody();
                }
            } catch (Exception | Error failure) { fail(failure); }
        }

        private void observeMotion() {
            helper.assertTrue(body.tickCount == nativeFrames + 1, "Every observed motion frame is exactly one original native entity tick");
            double step = body.position().distanceTo(previousPosition);
            // Match the existing flat-road native vehicle suspension envelope;
            // exact pavement and the first origin sample are checked separately.
            helper.assertTrue(step < 2 && Math.abs(body.getY() - (GROUND + 1)) < .75,
                    "Native vehicle movement remains continuous on the original level road");
            travelled += step; largestStep = Math.max(largestStep, step); previousPosition = body.position(); nativeFrames++;
            progress = path.project(body.getX(), body.getZ(), progress);
            var column = road.surface(body.blockPosition().getX(), body.blockPosition().getZ()).orElseThrow();
            helper.assertTrue(RoadConstruction.traversableColumn(level.getChunkAt(body.blockPosition()),
                            body.blockPosition().getX(), body.blockPosition().getZ(), column)
                            && observers.stream().anyMatch(o -> o.player.distanceToSqr(body) < 96 * 96),
                    "The same actual native body remains on original traversable pavement and continuously observed");
        }

        private void assertCustody() throws Exception {
            var ticket = transport.trip(tripId); assertRoute(ticket);
            var vehicle = transport.vehicle(vehicleId);
            helper.assertTrue(ticket.materialized() && vehicleId.equals(ticket.vehicle())
                            && vehicle != null && vehicle.id().equals(vehicleId) && vehicle.entityId().equals(entityId)
                            && vehicle.owner().equals(publicActor) && vehicle.trip().equals(tripId)
                            && vehicle.model().equals("huntersgates:delivery_van") && vehicle.status() == VehicleStatus.TRAVELLING
                            && body.getFrontAttachment() == driver && body.getFrame() == frame && body.getPassengers().isEmpty()
                            && body.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG).equals(vehicleId)
                            && body.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG).equals(tripId)
                            && body.getPersistentData().getLong("huntersgates_generation") == 1
                            && CityFreightService.carriesParcel(level.getServer(), ticket)
                            && parcelItem(parcel).equals(cargo) && parcel.recovery() == null,
                    "Exact original parcel, public ticket, registration, native body and driver retain uninterrupted custody"
                            +"; materialized="+ticket.materialized()+" ticket_vehicle="+ticket.vehicle()+" expected_vehicle="+vehicleId
                            +" vehicle_entity="+(vehicle==null?null:vehicle.entityId())+" vehicle_owner="+(vehicle==null?null:vehicle.owner())
                            +" vehicle_trip="+(vehicle==null?null:vehicle.trip())+" vehicle_status="+(vehicle==null?null:vehicle.status())
                            +" vehicle_model="+(vehicle==null?null:vehicle.model())+" expected_entity="+entityId+" public_actor="+publicActor+" expected_trip="+tripId
                            +" same_driver="+(body.getFrontAttachment()==driver)+" same_frame="+(body.getFrame()==frame)
                            +" passengers="+body.getPassengers().size()+" vehicle_tag="+body.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG)
                            +" trip_tag="+body.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG)
                            +" generation="+body.getPersistentData().getLong("huntersgates_generation")
                            +" carries_parcel="+CityFreightService.carriesParcel(level.getServer(),ticket)
                            +" same_cargo="+parcelItem(parcel).equals(cargo)+" recovery="+parcel.recovery());
            assertInventory(sourceStock, dispatchedSource, sourceMetadata); assertInventory(receivingStock, initialReceiver, receiverMetadata);
            helper.assertTrue(city.externalOutflow() == outflow + 2 * fare && city.externalInflow() == inflow + fare,
                    "Transit neither debits a second fare nor credits an early public receipt");
            assertMoney(fare);
        }

        private void assertRoute(Trip ticket) {
            helper.assertTrue(ticket != null && ticket.actor().equals(publicActor) && ticket.purpose() == Purpose.FREIGHT
                            && ticket.origin().equals(source.id()) && ticket.destination().equals(receiver.id())
                            && ticket.routes().equals(List.of(route.id())) && ticket.paid() == fare
                            && route.equals(transport.route(ticket.currentRoute())) && route.mode() == Mode.FREIGHT_ROAD
                            && route.status() == ServiceStatus.READY && route.country() == 0 && route.distance() == DISTANCE
                            && route.verification().equals(path.fingerprint()) && route.roadEdges().equals(path.references())
                            && TransportService.roadPath(level, route).points().equals(path.points())
                            && ticket.cargo().equals((parcel == null ? cancelled : parcel).id().toString()),
                    "One original quote owns the unchanged ready native route, fare and public cargo identity");
        }

        private void assertDelivered() throws Exception {
            helper.assertTrue(parcel.status() == CityLifeState.ParcelStatus.CLAIMED && parcelItem(parcel).isEmpty()
                            && transport.trip(tripId) == null && cancelled.status() == CityLifeState.ParcelStatus.CLAIMED
                            && transport.trip(cancelledTrip) == null && city.parcels().size() == 2,
                    "Original native arrival unloads precisely its one parcel and retires only its own ticket");
            assertInventory(sourceStock, dispatchedSource, sourceMetadata); assertInventory(receivingStock, deliveredReceiver, receiverMetadata);
            helper.assertTrue(workshopStock.saveWithFullMetadata(level.registryAccess()).equals(initialWorkshop)
                            && demand.cursor() == 0 && demand.restored() == 0 && !demand.complete() && demand.repairCargo() == null,
                    "Delivery does not synthesize downstream work, replacement hardware or repair cargo");
        }

        private void verifySettled() throws Exception {
            assertObservers(); freight(); freight(); assertDelivered();
            helper.assertTrue(transport.refund(publicActor) == 0 && transport.revenue(0) == 0
                            && city.externalOutflow() == outflow + 2 * fare && city.externalInflow() == inflow + 2 * fare,
                    "Ordinary server advancement credits the one earned fare to the same treasury exactly once");
            assertMoney(0);
            helper.assertTrue(!TransportService.cancelTrip(level.getServer(), publicActor.id(), tripId).ok(),
                    "The delivered and retired original ticket cannot be refunded");
            if (++postArrivalTicks < 40) return;
            helper.assertTrue(cancellationDenied && materialized == started && arrivalTick > materialized
                            && body.position().distanceTo(initialPosition) >= 256 && travelled >= 256,
                    "At least 256 blocks of actual same-body travel precede native arrival and stable non-replaying settlement");
            System.out.println("HG_REGIONAL_FREIGHT_PASSED scope=declared_two_city_physical_component parcel=" + parcel.id()
                    + " trip=" + tripId + " vehicle=" + vehicleId + " entity=" + entityId
                    + " route_distance=" + DISTANCE + " actual_displacement=" + body.position().distanceTo(initialPosition)
                    + " travelled=" + travelled + " native_frames=" + nativeFrames + " fare=" + fare
                    + " treasury_before=" + treasury + " treasury_after=" + city.publicBalance(0)
                    + " business_cash_delta=" + (businessCash() - businessCash)
                    + " inflow_delta=" + (city.externalInflow() - inflow) + " outflow_delta=" + (city.externalOutflow() - outflow)
                    + " source_leather=2 destination_leather=3 cancellation_refunds=1 earned_fares=1 replay_ticks=" + postArrivalTicks
                    + " game_ticks=" + (level.getGameTime() - started));
            close();
            // Native pass/fail listeners run only when GameTestInfo's own tick
            // transitions to done. This level event precedes that normal tick.
            helper.runAfterDelay(1, helper::succeed);
        }

        private void assertMoney(long held) {
            helper.assertTrue(transport.refund(publicActor) == 0 && transport.revenue(0) == 0
                            && city.totalGold() + held == cityGold
                            && city.publicBalance(0) + businessCash() + held == treasury + businessCash
                            && sales() == initialSales && wages() == initialWages,
                    "Original public money plus exact fare escrow is conserved; any ordinary retail restock remains an internal business transfer");
        }

        private void assertObservers() {
            for (int i = 0; i < observers.size(); i++) {
                var player = observers.get(i).player;
                helper.assertTrue(player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.isPassenger()
                                && level.players().contains(player) && player.position().distanceToSqr(observerPositions.get(i)) < 1e-12,
                        "The same three original observers stay continuously present at their fixed off-road positions");
            }
        }

        private CityLifeState.Parcel activeParcel() {
            var active = city.parcels().stream().filter(p -> p.status() != CityLifeState.ParcelStatus.CLAIMED).toList();
            helper.assertTrue(active.size() == 1 && active.getFirst().municipalPublicSupply() && active.getFirst().municipalRegionalLeather()
                            && active.getFirst().sender().equals(publicActor.id()) && active.getFirst().recipient().equals(publicActor.id())
                            && active.getFirst().origin().equals(source.id()) && active.getFirst().destination().equals(receiver.id()),
                    "Exactly one original public regional leather parcel owns the admitted intercity request");
            return active.getFirst();
        }
        private void freight() { CityFreightService.advance(level.getServer(), city, CityLifeService.cycle(level.getServer()), 8); }
        private long businessCash() { return city.businesses().stream().mapToLong(CityLifeState.Business::cash).sum(); }
        private long sales() { return city.businesses().stream().mapToLong(CityLifeState.Business::totalSales).sum(); }
        private long wages() { return city.businesses().stream().mapToLong(CityLifeState.Business::totalWages).sum(); }
        private BarrelBlockEntity barrel(InfrastructurePlan.Facility facility) { return (BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(facility)); }
        private static Point point(InfrastructurePlan.Facility facility) { return new Point(facility.entrance().getX(), facility.entrance().getZ()); }
        private static ItemStack sentinel(String name) {
            var stack = new ItemStack(Items.STICK, 7); stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)); return stack;
        }
        private static List<ItemStack> inventory(BarrelBlockEntity barrel) {
            var result = new ArrayList<ItemStack>(); for (int i = 0; i < barrel.getContainerSize(); i++) result.add(barrel.getItem(i).copy()); return result;
        }
        private static List<ItemStack> copy(List<ItemStack> stacks) { return new ArrayList<>(stacks.stream().map(ItemStack::copy).toList()); }
        private CompoundTag metadata(BarrelBlockEntity barrel) {
            var tag = barrel.saveWithFullMetadata(level.registryAccess()); tag.remove("Items"); return tag;
        }
        private void assertInventory(BarrelBlockEntity barrel, List<ItemStack> expected, CompoundTag metadata) {
            helper.assertTrue(!barrel.isRemoved() && level.getBlockEntity(barrel.getBlockPos()) == barrel && metadata(barrel).equals(metadata),
                    "The original native barrel and all unrelated metadata remain unchanged");
            for (int slot = 0; slot < expected.size(); slot++)
                helper.assertTrue(ItemStack.matches(barrel.getItem(slot), expected.get(slot)), "Exact native inventory, slot and item components remain conserved: " + slot);
        }
        private static String parcelItem(CityLifeState.Parcel parcel) throws ReflectiveOperationException {
            var field = parcel.getClass().getDeclaredField("item"); field.setAccessible(true); return (String)field.get(parcel);
        }
        private static void field(Object target, String name, Object value) throws ReflectiveOperationException {
            var field = target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target, value);
        }
        private static String digest(String value) throws Exception {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        }
        private void author(InfrastructurePlan.Facility facility, BlockPos position) {
            var expected = ModernFacilityTemplates.block(facility, position.getX(), position.getY(), position.getZ());
            helper.assertTrue(expected != null, "Relevant declared native cell belongs to its original facility template"); set(position, expected);
        }
        private void set(BlockPos position, BlockState state) {
            if (!originalBlocks.containsKey(position)) {
                helper.assertTrue(level.getBlockEntity(position) == null, "The disposable fixture never overwrites a pre-existing native block entity");
                originalBlocks.put(position.immutable(), level.getBlockState(position));
            }
            level.setBlock(position, state, 2);
        }
        private String diagnostics() {
            return "ready=" + ready + "/tick=" + level.getGameTime() + "/started=" + started + "/trip=" + tripId
                    + "/body=" + (body == null ? null : body.position()) + "/travelled=" + travelled + "/progress=" + progress
                    + "/" + NativeFixtureReadiness.describe(level, chunks, GROUND + 1, preparationStarted);
        }
        private void fail(Throwable failure) {
            try { close(); } catch (RuntimeException | Error cleanupFailure) { failure.addSuppressed(cleanupFailure); }
            helper.runAfterDelay(1, () -> helper.testInfo.fail(failure));
        }

        /** First-frame assertions can fail after native publication but before
         * body capture. Recover cleanup authority only through this exact
         * fixture parcel, ticket, registration and native tags. */
        private AutomobileEntity cleanupBody() {
            if (body != null) return body;
            var ticket = tripId == null ? null : transport.trip(tripId);
            if (ticket == null || parcel == null || !ticket.actor().equals(publicActor) || ticket.purpose() != Purpose.FREIGHT
                    || !ticket.cargo().equals(parcel.id().toString()) || ticket.vehicle() == null) return null;
            var vehicle = transport.vehicle(ticket.vehicle());
            if (vehicle == null || !tripId.equals(vehicle.trip()) || !vehicle.owner().equals(publicActor)
                    || !(level.getEntity(vehicle.entityId()) instanceof AutomobileEntity auto)) return null;
            var tags = auto.getPersistentData();
            return tags.hasUUID(AutomobilityAdapter.VEHICLE_TAG) && tags.hasUUID(AutomobilityAdapter.TRIP_TAG)
                    && vehicle.id().equals(tags.getUUID(AutomobilityAdapter.VEHICLE_TAG))
                    && tripId.equals(tags.getUUID(AutomobilityAdapter.TRIP_TAG)) ? auto : null;
        }

        @Override public void close() {
            if (closed) return; closed = true;
            Throwable[] failure = {null};
            if (listening) {
                cleanup(() -> NeoForge.EVENT_BUS.unregister(beforeRoad), failure);
                cleanup(() -> NeoForge.EVENT_BUS.unregister(afterRoad), failure); listening = false;
            }
            // Leave callbacks still see this fixture's exact service state.
            // No global road-traffic stop or other native vehicle is touched.
            AutomobileEntity[] owned = {null}; cleanup(() -> owned[0] = cleanupBody(), failure);
            if (owned[0] != null) {
                for (var hitbox : List.copyOf(owned[0].hitboxes)) cleanup(hitbox::discard, failure);
                if (!owned[0].isRemoved()) cleanup(owned[0]::discard, failure);
            }
            for (var observer : observers) cleanup(observer::close, failure);
            for (var position : originalBlocks.keySet()) cleanup(() -> {
                if (level.getBlockEntity(position) instanceof Container container) container.clearContent();
            }, failure);
            originalBlocks.forEach((position, state) -> cleanup(() -> level.setBlock(position, state, 2), failure));
            originalProofs.forEach((key, proof) -> cleanup(() -> {
                var chunk = level.getChunk(ChunkPos.getX(key), ChunkPos.getZ(key));
                if (proof == null) chunk.removeData(RoadConstructionServer.CHUNK_PROOF); else chunk.setData(RoadConstructionServer.CHUNK_PROOF, proof);
            }, failure));
            if (geometryIsolated) cleanup(() -> { geometries.remove(level); if (previousGeometry != null) geometries.put(level, previousGeometry); }, failure);
            if (roadsInstalled) cleanup(() -> { activeRoads.remove(level); if (previousRoads != null) activeRoads.put(level, previousRoads); }, failure);
            for (long key : forced) cleanup(() -> level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false), failure);
            cleanup(society::close, failure);
            if (failure[0] instanceof RuntimeException runtime) throw runtime;
            if (failure[0] instanceof Error error) throw error;
        }
        private static void cleanup(Runnable action, Throwable[] failure) {
            try { action.run(); }
            catch (RuntimeException | Error error) {
                if (failure[0] == null) failure[0] = error; else failure[0].addSuppressed(error);
            }
        }
    }
}
