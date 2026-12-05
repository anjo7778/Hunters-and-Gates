package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructureGeneration;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel.RoadPolicy;
import com.huntersandgates.country.CountryModel.SupplyRegion;
import com.huntersandgates.country.CountryModel.TrafficSide;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionSavedData;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.roads.RoadFurnitureServer;
import com.huntersandgates.transport.service.NativeVehicleAcquisition;
import com.huntersandgates.transport.service.RegionalRoadVehicles;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.Mode;
import com.huntersandgates.transport.service.TransportState.Route;
import com.huntersandgates.transport.service.TransportState.ServiceStatus;
import com.huntersandgates.transport.service.TransportState.VehicleStatus;
import com.huntersandgates.transport.vehicle.MtsRoadBackend;
import com.huntersandgates.transport.vehicle.MtsVehicleItems;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.huntersandgates.transport.vehicle.RoadVehicleBackends;
import com.huntersandgates.transport.vehicle.RoadVehicleCatalog;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import mcinterface1211.BuilderEntityExisting;
import minecrafttransportsimulator.entities.instances.PartSeat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** One finite original on a bounded constructed road. Ordinary player booking,
 * RoadTrafficServer.board and the real TransportEvents level-tick subscriber
 * own dispatch, steering, braking and arrival. The fixture supplies completed
 * construction receipts; it does not claim naturally generated-world proof. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMtsRoadTrafficGameTests {
    private static final MtsRoadBackend BACKEND = MtsRoadBackend.INSTANCE;
    private NativeMtsRoadTrafficGameTests() {}

    @GameTest(template="empty", timeoutTicks=3200, batch="huntersgates_native_mts_road_roundtrip")
    public static void nativePublicBusCompletesPaidRoundTripWithItsOriginalPassengerAndCustody(GameTestHelper helper) throws Exception {
        var fixture = new Fixture(helper);
        var trial = new Trial(helper, fixture);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { trial.finish("passed"); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { trial.finish("failed"); }
            @Override public void testAddedForRerun(GameTestInfo original, GameTestInfo retry, GameTestRunner runner) { trial.finish("rerun"); }
        });
        helper.onEachTick(() -> {
            if (trial.finished) return;
            try { trial.observe(); }
            catch (Exception | AssertionError failure) {
                trial.failure = failure.getClass().getSimpleName() + ": " + failure.getMessage();
                trial.finish("failed");
                helper.fail(trial.failure);
            }
        });
    }

    private static final class Trial {
        final GameTestHelper helper;
        final Fixture fixture;
        final List<Map<String, Object>> observations = new ArrayList<>();
        final List<Map<String, Object>> arrivals = new ArrayList<>();
        UUID registration, entityId, trip, nativeId;
        Set<String> nativeIdentities = Set.of();
        BuilderEntityExisting current;
        Vec3 previous;
        double travelled, maximumLegProgress, startingFuel, previousFuel;
        double startingSurfaceY, legStartY, maximumLegY;
        int legGrade;
        double wallet;
        long publicFunds, publicBalanceStart, revenueStart;
        int ticks, leg, legStarted, samples;
        boolean acquired, finished;
        String failure = "";

        Trial(GameTestHelper helper, Fixture fixture) { this.helper = helper; this.fixture = fixture; }

        void observe() throws Exception {
            ticks++;
            helper.assertTrue(ticks < 3100, "Production native round trip reaches its bounded deadline: " + describe());
            if (!acquired) {
                if (!fixture.ready()) {
                    helper.assertTrue(ticks < 400, "Actual road and stop chunks become entity-ticking before dispatch");
                    return;
                }
                acquire(); bookAndBoard(); return;
            }
            var state = TransportService.state(fixture.level.getServer());
            var ticket = state.trip(trip); var stored = state.vehicle(registration);
            helper.assertTrue(ticket != null && stored != null && state.vehicles().size() == 1,
                    "One original registration and the paid ticket survive the real service loop");
            helper.assertTrue(fixture.rider.player.getUUID().equals(ticket.actor().id()), "The ticket retains the original passenger identity");
            var path = fixture.paths.get(leg);
            if (!ticket.terminal()) {
                helper.assertTrue(current != null && fixture.level.getEntity(entityId) == current
                                && BACKEND.ready(current) && BACKEND.hasOccupant(current, fixture.rider.player),
                        "The same original passenger remains in the actual native bus until production arrival: " + describe());
                helper.assertTrue(BACKEND.controllingOccupant(current) == null,
                        "A public passenger never becomes the native autonomous controller");
                double movement = current.position().distanceTo(previous);
                helper.assertTrue(movement < 2, "Every observed body movement is continuous native physics: " + movement);
                travelled += movement; previous = current.position();
                maximumLegY = Math.max(maximumLegY, MtsRoadBackend.nativeVehicle(current).position.y);
                maximumLegProgress = Math.max(maximumLegProgress, path.project(current.getX(), current.getZ(), maximumLegProgress));
                helper.assertTrue(fixture.rider.state().golds == wallet - (leg + 1) * fixture.routes.getFirst().fare(),
                        "The real traffic loop cannot charge the booked fare a second time");
                if (ticks % 10 == 0) record();
                helper.assertTrue(ticks - legStarted < 1300, "The production bus clears its physical gates and arrives: " + describe());
                return;
            }
            helper.assertTrue(ticket.status() == TransportState.Status.ARRIVED && !ticket.materialized(),
                    "Only actual successful production arrival may finish this booked leg");
            helper.assertTrue(maximumLegProgress > path.distance() - 20 && travelled > path.distance() - 25,
                    "The service cannot complete a bus leg through abstract advancement or remote replacement");
            helper.assertTrue(stored.status() == VehicleStatus.STORED && stored.garage().equals(fixture.stops.get(1 - leg).id())
                            && stored.entityId().equals(entityId) && fixture.level.getEntity(entityId) == null,
                    "Arrival escrows the same original body at the physically reached stop");
            helper.assertTrue(!fixture.rider.player.isPassenger()
                            && fixture.level.getEntity(fixture.rider.player.getUUID()) == fixture.rider.player
                            && fixture.rider.player.distanceToSqr(Vec3.atBottomCenterOf(fixture.stops.get(1 - leg).entrance())) < 4,
                    "The same original passenger leaves the native seat at the actual destination entrance");
            var saved = TagParser.parseTag(stored.nativeData());
            double fuel = saved.getCompound("fuelTank").getDouble("fluidLevel");
            double savedY = saved.getDouble("positiony");
            helper.assertTrue(maximumLegY > legStartY + 3.5
                            && saved.contains("positiony", Tag.TAG_ANY_NUMERIC)
                            && Math.abs(savedY - startingSurfaceY) <= 1,
                    "The native bus physically climbs the raised corner and returns to the terminal surface: start="
                            + legStartY + ", maximum=" + maximumLegY + ", saved=" + savedY + ", surface=" + startingSurfaceY);
            helper.assertTrue(nativeId.toString().equals(saved.getString("uniqueUUID")) && nativeIdentities.equals(identities(saved))
                            && MtsVehicleItems.autonomousReady(stored.model(), saved),
                    "The arrival snapshot retains the original native UUID, parts, tank and qualified loadout: "
                            + MtsVehicleItems.loadoutIssue(stored.model(), saved));
            helper.assertTrue(fuel > 0 && fuel < previousFuel, "Physical service consumes finite original fuel without a parking refill");
            // Ordinary service ticks transfer earned transport revenue into
            // the public treasury. Both accounts own the same finite fare.
            long earned = (leg + 1) * fixture.routes.getFirst().fare();
            helper.assertTrue(fixture.city.state.publicBalance(0) + state.revenue(0) == publicFunds + earned
                            && fixture.rider.state().golds == wallet - earned && ticket.refundable() == 0,
                    "Each completed real leg settles its one original paid fare exactly once: " + accounting());
            helper.assertFalse(RoadTrafficServer.board(fixture.rider.player, state, ticket).ok(),
                    "A completed ticket cannot republish or board its stored original");
            helper.assertTrue(state.vehicles().size() == 1 && state.vehicle(registration).nativeData().equals(stored.nativeData()),
                    "Completed-ticket replay preserves original custody");
            arrivals.add(Map.of("leg", leg, "ticks", ticks - legStarted, "distance", travelled,
                    "progress", maximumLegProgress, "fuel", fuel, "stored_at", stored.garage(), "odometer", stored.odometer(),
                    "accounting", accounting(), "grade", Map.of("basis_points", legGrade, "start_native_y", legStartY,
                            "max_native_y", maximumLegY, "saved_native_y", savedY, "ascent", maximumLegY - legStartY)));
            previousFuel = fuel;
            helper.assertTrue(fixture.level.getEntitiesOfClass(ItemEntity.class, fixture.scene).isEmpty(),
                    "No original, component or cargo item drops during departure or arrival custody");
            if (leg == 0) { leg = 1; current = null; bookAndBoard(); }
            else { finish("passed"); helper.succeed(); }
        }

        void acquire() {
            var level = fixture.level; var state = TransportService.state(level.getServer());
            var original = MtsVehicleItems.copyNativeStack(MtsRoadBackend.resolveModel(RoadVehicleCatalog.BUS.nativeKey()).getNewStack(null));
            fixture.rider.player.setItemInHand(InteractionHand.OFF_HAND, original);
            var quote = NativeVehicleAcquisition.fleetQuote(fixture.rider.player, fixture.stops.getFirst().id());
            helper.assertTrue(quote != null, "One actual original bus has a funded qualified public-terminal quote");
            long publicBefore = fixture.city.state.publicBalance(0);
            double sellerBefore = fixture.rider.state().golds;
            var bought = NativeVehicleAcquisition.supplyFleet(fixture.rider.player, fixture.stops.getFirst().id(), quote);
            helper.assertTrue(bought.ok() && original.isEmpty() && state.vehicles().size() == 1,
                    "Public procurement consumes exactly one supplied original: " + bought.message());
            registration = bought.tripId(); entityId = state.vehicle(registration).entityId();
            helper.assertTrue(fixture.city.state.publicBalance(0) == publicBefore - quote.price()
                            && fixture.rider.state().golds == sellerBefore + quote.price()
                            && fixture.level.getEntity(entityId) == null,
                    "Finite public funds acquire restartable original custody before any world body exists");
            helper.assertFalse(NativeVehicleAcquisition.supplyFleet(fixture.rider.player, fixture.stops.getFirst().id(), quote).ok(),
                    "The consumed original cannot be supplied twice");
            wallet = fixture.rider.state().golds;
            publicBalanceStart = fixture.city.state.publicBalance(0); revenueStart = state.revenue(0);
            publicFunds = publicBalanceStart + revenueStart; acquired = true;
        }

        void bookAndBoard() {
            var state = TransportService.state(fixture.level.getServer()); var route = fixture.routes.get(leg);
            var booking = TransportService.requestRegisteredPassengerTrip(fixture.rider.player, List.of(route), route.fare());
            helper.assertTrue(booking.ok(), "The authenticated passenger buys the exact completed public road leg: " + booking.message());
            trip = booking.tripId();
            helper.assertFalse(TransportService.requestRegisteredPassengerTrip(fixture.rider.player, List.of(route), route.fare()).ok(),
                    "An active ticket cannot charge a second fare for the same traveler");
            var boarding = RoadTrafficServer.board(fixture.rider.player, state, state.trip(trip));
            helper.assertTrue(boarding.ok(), "Real RoadTrafficServer.begin restores and boards the finite original: " + boarding.message());
            var body = fixture.level.getEntity(entityId);
            helper.assertTrue(body instanceof BuilderEntityExisting && BACKEND.ready((BuilderEntityExisting) body),
                    "The selected public original owns an actual ready MTS wrapper");
            current = (BuilderEntityExisting) body;
            var nativeBody = MtsRoadBackend.nativeVehicle(current); var saved = BACKEND.capture(current);
            if (nativeId == null) {
                nativeId = nativeBody.uniqueUUID; nativeIdentities = identities(saved);
                startingFuel = previousFuel = nativeBody.fuelTank.getFluidLevel();
                helper.assertTrue(startingFuel == nativeBody.definition.motorized.defaultFuelQty,
                        "The original item carries only its publisher's finite native factory fuel");
            } else helper.assertTrue(nativeBody.uniqueUUID.equals(nativeId) && identities(saved).equals(nativeIdentities)
                            && nativeBody.fuelTank.getFluidLevel() == previousFuel,
                    "Reverse dispatch restores the same original UUIDs and remaining fuel");
            var path = fixture.paths.get(leg); var a = path.sample(0, 2); var b = path.sample(4, 2);
            legGrade = RegionalRoadVehicles.grade(path);
            helper.assertTrue(legGrade > 0 && legGrade <= 1250,
                    "The actual completed road has a positive grade within the physically qualified native envelope: " + legGrade);
            if (leg == 0) startingSurfaceY = a.y();
            legStartY = maximumLegY = nativeBody.position.y;
            Vec3 expected = new Vec3(b.x() - a.x(), 0, b.z() - a.z()).normalize();
            helper.assertTrue(BACKEND.forward(current).dot(expected) > .999,
                    "Publication applies this leg's actual native heading, including the reverse departure");
            helper.assertTrue(BACKEND.hasOccupant(current, fixture.rider.player)
                            && nativeBody.allParts.stream().filter(PartSeat.class::isInstance).map(PartSeat.class::cast)
                                .filter(s -> s.placementDefinition.isController).allMatch(s -> s.rider == null),
                    "The real paid passenger boards a native passenger seat and leaves the autonomous controller vacant");
            previous = current.position(); travelled = 0; maximumLegProgress = 0; legStarted = ticks;
            record();
        }

        void record() {
            if (++samples > 400) return;
            observations.add(Map.of("tick", ticks, "leg", leg, "travelled", travelled,
                    "native", RoadTrafficServer.diagnostics(fixture.level, registration), "accounting", accounting(),
                    "grade_basis_points", legGrade, "maximum_native_y", maximumLegY));
        }
        Map<String, Object> accounting() {
            var state = TransportService.state(fixture.level.getServer());
            var ticket = trip == null ? null : state.trip(trip);
            var result = new LinkedHashMap<String, Object>();
            result.put("public_balance", fixture.city.state.publicBalance(0));
            result.put("transport_revenue_buffer", state.revenue(0));
            result.put("combined_public_funds", fixture.city.state.publicBalance(0) + state.revenue(0));
            result.put("rider_gold", fixture.rider.state().golds);
            result.put("ticket_refundable", ticket == null ? null : ticket.refundable());
            result.put("ticket_status", ticket == null ? null : ticket.status());
            return result;
        }
        String describe() {
            return "leg=" + leg + ", registration=" + registration + ", progress=" + maximumLegProgress
                    + ", travelled=" + travelled + ", diagnostics="
                    + (registration == null ? Map.of() : RoadTrafficServer.diagnostics(fixture.level, registration));
        }
        void finish(String result) {
            if (finished) return; finished = true;
            try {
                if (registration != null) record();
                var report = new LinkedHashMap<String, Object>();
                report.put("schema", 2); report.put("result", result); report.put("failure", failure);
                report.put("scope", "Actual original-item procurement, paid player booking, RoadTrafficServer.begin/tick/arrival and return; constructed completed graded one-corner road");
                report.put("engine_sha256", RoadVehicleCatalog.ENGINE_SHA); report.put("pack_sha256", RoadVehicleCatalog.PACK_SHA);
                report.put("native_key", RoadVehicleCatalog.BUS.nativeKey()); report.put("registration", registration);
                report.put("body_uuid", entityId); report.put("native_uuid", nativeId); report.put("native_identities", nativeIdentities);
                report.put("fuel_start", startingFuel); report.put("fuel_end", previousFuel); report.put("arrivals", arrivals);
                report.put("route_grade_basis_points", fixture.paths.stream().map(RegionalRoadVehicles::grade).toList());
                report.put("starting_surface_y", startingSurfaceY); report.put("corner_rise_blocks", 4);
                report.put("accounting_start", Map.of("public_balance", publicBalanceStart,
                        "transport_revenue_buffer", revenueStart, "combined_public_funds", publicFunds, "rider_gold", wallet));
                report.put("accounting_end", accounting());
                report.put("observations", observations);
                Files.writeString(fixture.level.getServer().getServerDirectory().resolve("mts-native-road-roundtrip.json"),
                        new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n");
            } catch (Exception diagnosticFailure) {
                com.mojang.logging.LogUtils.getLogger().error("Could not preserve native round-trip diagnostics", diagnosticFailure);
            } finally { fixture.close(); }
        }
    }

    private static Set<String> identities(CompoundTag tag) {
        Set<String> result = new TreeSet<>();
        if (tag.contains("uniqueUUID")) result.add(tag.getString("uniqueUUID"));
        for (var key : tag.getAllKeys()) if ((key.matches("part_[0-9]+")
                || Set.of("fuelTank", "inventory", "tank", "crafter").contains(key))
                && tag.get(key) instanceof CompoundTag child) result.addAll(identities(child));
        return Set.copyOf(result);
    }

    private static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture city;
        final ServerLevel level;
        final TestHunters rider;
        final RoadConstructionPlan roads;
        final List<InfrastructurePlan.Facility> stops;
        final List<RoadVehicleRoute.Path> paths;
        final List<Route> routes;
        final Set<Long> forced = new HashSet<>(), chunks = new TreeSet<>();
        final Map<Long, String> oldRoadProof = new HashMap<>(), oldInfrastructureProof = new HashMap<>();
        final Map<ServerLevel, Object> roadActive, driverActive, furnitureActive;
        final Map<MinecraftServer, CountrySavedData> countryActive;
        final Object previousRoads, previousDrivers, previousFurniture;
        final CountrySavedData previousCountry;
        final AABB scene;
        boolean closed;

        Fixture(GameTestHelper helper) throws Exception {
            city = new NativeSocietyCityLifeGameTests.Fixture(helper, false); level = city.level;
            rider = TestHunters.unawakened(helper); city.registerPlayer(rider.player); rider.state().golds = 1000;
            var country = new CountryState(23, new CountryConfig(1, 65536, 0));
            country.editRoad(0, new RoadPolicy(TrafficSide.RIGHT, SupplyRegion.GLOBAL, true), false);
            countryActive = map(CountryServer.class, "ACTIVE"); previousCountry = countryActive.put(level.getServer(), new CountrySavedData(country));
            int x = 12_000, z = 14_000, y = 160;
            stops = List.of(stop(0, x, z, y, Direction.WEST), stop(1, x - 64, z + 80, y, Direction.NORTH));
            var a = point(stops.getFirst()); var corner = new Point(x - 64, z); var b = point(stops.getLast());
            var snapshot = new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY,
                    "a".repeat(64), "b".repeat(64), "c".repeat(64),
                    new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY, RoadConstructionPlan.MIN_SURVEY_CELL),
                    List.of(), List.of(), List.of(), List.of(),
                    List.of(new RoadConstructionPlan.Vertex(a, 2 * (y + 1)), new RoadConstructionPlan.Vertex(corner, 2 * (y + 5)),
                            new RoadConstructionPlan.Vertex(b, 2 * (y + 1))),
                    List.of(new RoadConstructionPlan.Span(0, 1), new RoadConstructionPlan.Span(1, 2)), "e".repeat(64));
            var roadConstructor = RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class); roadConstructor.setAccessible(true);
            roads = (RoadConstructionPlan) roadConstructor.newInstance(snapshot);
            var router = new RoadVehicleRoute(roads);
            paths = List.of(router.route(a, b).orElseThrow(), router.route(b, a).orElseThrow());
            helper.assertTrue(paths.stream().allMatch(path -> path.points().size() == 3), "Each real trip contains the one surveyed ninety-degree corner");
            var infrastructureConstructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class);
            infrastructureConstructor.setAccessible(true);
            var infrastructure = (InfrastructurePlan) infrastructureConstructor.newInstance(23L, "b".repeat(64), "a".repeat(64), stops, List.of(), List.of());
            var buildingReceipts = InfrastructureSavedData.create(infrastructure);
            var roadReceipts = RoadConstructionSavedData.create(roads);
            chunks.addAll(RoadConstructionServer.requiredChunks(paths.getFirst().points()));
            for (var stop : stops) for (int cx = stop.footprint().minX() >> 4; cx <= stop.footprint().maxX() >> 4; cx++)
                for (int cz = stop.footprint().minZ() >> 4; cz <= stop.footprint().maxZ() >> 4; cz++) chunks.add(ChunkPos.asLong(cx, cz));
            // The production look-ahead needs its four-block chunk margin too.
            Set<Long> padded = new HashSet<>(chunks);
            for (long key : chunks) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                padded.add(ChunkPos.asLong(ChunkPos.getX(key) + dx, ChunkPos.getZ(key) + dz));
            chunks.addAll(padded);
            for (long key : chunks) {
                var position = new ChunkPos(key);
                if (!level.getForcedChunks().contains(key)) { level.setChunkForced(position.x, position.z, true); forced.add(key); }
                var live = level.getChunk(position.x, position.z);
                oldRoadProof.put(key, live.hasData(RoadConstructionServer.CHUNK_PROOF) ? live.getData(RoadConstructionServer.CHUNK_PROOF) : null);
                oldInfrastructureProof.put(key, live.hasData(InfrastructureServer.CHUNK_PROOF) ? live.getData(InfrastructureServer.CHUNK_PROOF) : null);
                var proto = RoadFurnitureGameTests.chunk(level, position);
                for (int xx = position.getMinBlockX(); xx <= position.getMaxBlockX(); xx++)
                    for (int zz = position.getMinBlockZ(); zz <= position.getMaxBlockZ(); zz++)
                        proto.setBlockState(new BlockPos(xx, y - 1, zz), Blocks.STONE.defaultBlockState(), false);
                RoadConstruction.build(proto, roads); InfrastructureGeneration.build(proto, infrastructure);
                for (int xx = position.getMinBlockX(); xx <= position.getMaxBlockX(); xx++)
                    for (int zz = position.getMinBlockZ(); zz <= position.getMaxBlockZ(); zz++) {
                        final int px = xx, pz = zz;
                        if (roads.surface(xx, zz).isEmpty() && stops.stream().noneMatch(stop -> stop.footprint().contains(px, pz))) continue;
                        for (int yy = y - 4; yy <= y + 12; yy++) {
                            var at = new BlockPos(xx, yy, zz); level.setBlock(at, proto.getBlockState(at), 2);
                            var source = proto.getBlockEntity(at); var target = level.getBlockEntity(at);
                            if (source != null && target != null) target.loadWithComponents(source.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                        }
                    }
                if (roads.reservesChunk(position.x, position.z)) {
                    roadReceipts.markComplete(position.x, position.z, roads);
                    live.setData(RoadConstructionServer.CHUNK_PROOF, roads.fingerprint());
                }
                if (infrastructure.reservesChunk(position.x, position.z)) {
                    buildingReceipts.markComplete(position.x, position.z);
                    live.setData(InfrastructureServer.CHUNK_PROOF, infrastructure.fingerprint());
                }
            }
            city.active.put(level, buildingReceipts); city.state.bind(infrastructure.fingerprint());
            for (var stop : stops) city.state.registerFacility(stop.id(), stop.kind().name(), 0, 0, stop.address());
            helper.assertTrue(city.state.creditPublic(0, 10_000), "The disposable public account explicitly funds its one original bus");
            roadActive = map(RoadConstructionServer.class, "ACTIVE");
            var activeType = Class.forName(RoadConstructionServer.class.getName() + "$Active");
            var activeConstructor = activeType.getDeclaredConstructor(RoadConstructionPlan.class, RoadConstructionSavedData.class, RoadConstructionServer.Diagnostics.class);
            activeConstructor.setAccessible(true);
            previousRoads = roadActive.put(level, activeConstructor.newInstance(roads, roadReceipts, new RoadConstructionServer.Diagnostics(true, 0, 0)));
            driverActive = map(RoadTrafficServer.class, "ACTIVE"); previousDrivers = driverActive.put(level, new HashMap<>());
            furnitureActive = map(RoadFurnitureServer.class, "ACTIVE"); previousFurniture = furnitureActive.remove(level);
            var state = TransportService.state(level.getServer());
            state.configure(new TransportState.Options(0, true, false, true, false, false, false));
            List<Route> registered = new ArrayList<>();
            for (int leg = 0; leg < 2; leg++) {
                var path = paths.get(leg);
                var route = new Route("native/roundtrip/" + leg, stops.get(leg).id(), stops.get(1 - leg).id(), Mode.BUS,
                        0, path.distance(), 7, 40, 1, ServiceStatus.READY, path.fingerprint(), path.references());
                state.register(route); registered.add(route);
                helper.assertTrue(RoadConstructionServer.isReady(level, path.points())
                                && TransportService.roadPath(level, route) != null,
                        "The real service restores the exact completed road references and fingerprint");
            }
            routes = List.copyOf(registered);
            scene = new AABB(x - 96, y - 8, z - 32, x + 32, y + 20, z + 112);
            rider.player.setPos(Vec3.atBottomCenterOf(stops.getFirst().entrance()).add(-2, 0, 0));
            rider.player.getAbilities().invulnerable = true;
            level.addNewPlayer(rider.player);
        }

        boolean ready() {
            return chunks.stream().allMatch(key -> level.areEntitiesLoaded(key)
                    && level.isPositionEntityTicking(new ChunkPos(key).getMiddleBlockPosition(161)));
        }

        @Override public void close() {
            if (closed) return; closed = true;
            var state = TransportService.state(level.getServer());
            if (state != null) for (var vehicle : state.vehicles()) {
                var body = level.getEntity(vehicle.entityId());
                if (RoadVehicleBackends.INSTANCE.supports(body)) RoadVehicleBackends.INSTANCE.discard(body);
            }
            restore(driverActive, level, previousDrivers); restore(roadActive, level, previousRoads);
            restore(furnitureActive, level, previousFurniture); restore(countryActive, level.getServer(), previousCountry);
            for (long key : chunks) {
                var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
                if (chunk == null) continue;
                if (oldRoadProof.get(key) == null) chunk.removeData(RoadConstructionServer.CHUNK_PROOF);
                else chunk.setData(RoadConstructionServer.CHUNK_PROOF, oldRoadProof.get(key));
                if (oldInfrastructureProof.get(key) == null) chunk.removeData(InfrastructureServer.CHUNK_PROOF);
                else chunk.setData(InfrastructureServer.CHUNK_PROOF, oldInfrastructureProof.get(key));
            }
            rider.close(); city.close();
            for (long key : forced) level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false);
        }
    }

    private static InfrastructurePlan.Facility stop(int index, int x, int z, int y, Direction facing) {
        int minX = facing == Direction.WEST ? x : x - 7;
        int minZ = facing == Direction.NORTH ? z : z - 7;
        var footprint = new InfrastructurePlan.Footprint(minX, minZ, minX + 15, minZ + 15);
        return new InfrastructurePlan.Facility("f/0/0/bus_stop/" + index, new SiteKey(0, 0), FacilityKind.BUS_STOP,
                footprint, y, facing, InfrastructurePlan.TEMPLATE_POLICY, InfrastructurePlan.rooms(FacilityKind.BUS_STOP, footprint, y));
    }
    private static Point point(InfrastructurePlan.Facility stop) { return new Point(stop.entrance().getX(), stop.entrance().getZ()); }
    @SuppressWarnings("unchecked") private static <K, V> Map<K, V> map(Class<?> owner, String name) throws Exception {
        var field = owner.getDeclaredField(name); field.setAccessible(true); return (Map<K, V>) field.get(null);
    }
    private static <K, V> void restore(Map<K, V> values, K key, V previous) {
        if (previous == null) values.remove(key); else values.put(key, previous);
    }
}
