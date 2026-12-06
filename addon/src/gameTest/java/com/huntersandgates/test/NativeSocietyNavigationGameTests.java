package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.CityNavigationService;
import com.huntersandgates.city.ui.CityTerminalAccess;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalPortal;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionSavedData;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.roads.RoadSurfacePalette;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.service.TransportService;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual terminal authority and native guidance hooks against a bounded saved
 * road fixture. The test never generates or preloads its remote road detour. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyNavigationGameTests {
    @GameTest(template="empty",batch="society_navigation",timeoutTicks=100)
    public static void nativeTerminalDirectionsPersistRerouteAndStopWithoutMovingOrLoadingTraveler(GameTestHelper helper) throws Exception {
        try (var fixture = new NativeSocietyCityLifeGameTests.Fixture(helper, true, FacilityKind.BANK);
             var actor = TestHunters.unawakened(helper)) {
            var destination = InfrastructureServer.planFor(fixture.level).orElseThrow().facilities().stream()
                    .filter(facility -> facility.kind() == FacilityKind.BANK).findFirst().orElseThrow();
            Point from = point(fixture.home), to = point(destination);
            var plan = rectangle(from, to);
            try (var activation = new Activation(fixture.level, plan)) {
                var transport = TransportService.state(actor.player.server);
                actor.player.setPos(from.x() + .5, fixture.home.entrance().getY(), from.z() + .5);
                Vec3 start = actor.player.position(); double gold = actor.state().golds;
                int chunks = fixture.level.getChunkSource().getLoadedChunksCount();
                String closedMiddle = RoadVehicleRoute.cell((Math.floorDiv(from.x(), 256) + 1) * 256 + 64, from.z());
                String closedDetour = RoadVehicleRoute.cell(from.x(), from.z() - 256);
                helper.assertTrue(!closedMiddle.equals(RoadVehicleRoute.cell(from.x(), from.z()))
                                && !closedMiddle.equals(RoadVehicleRoute.cell(to.x(), to.z())),
                        "The real closure cell lies between two distinct admitted terminal entrances");
                helper.assertTrue(fixture.level.getChunkSource().getChunkNow(from.x() >> 4, (from.z() - 512) >> 4) == null,
                        "The remote alternate road is still an unloaded saved plan");
                try {
                    var opened = request(actor.player, fixture.home, destination, "navigate");
                    helper.assertTrue(opened.message().startsWith("Directions started:") && CityNavigationService.active(actor.player),
                            "A nearby real terminal starts native road directions");
                    var firstPath = path(actor.player);
                    helper.assertTrue(!firstPath.fingerprint().equals(plan.fingerprint()),
                            "The path identity is deliberately distinct from its 64-character construction-plan identity");
                    messages(actor);
                    for (int tick : new int[] {20, 40, 60}) {
                        tick(actor.player, tick);
                        helper.assertTrue(CityNavigationService.active(actor.player) && path(actor.player) == firstPath,
                                "Unchanged native ticks retain the existing guidance and exact route instead of ending or replanning it");
                    }
                    helper.assertTrue(messages(actor).stream().anyMatch(message -> message.contains(destination.address()) && message.contains("blocks")),
                            "The actual native connection receives ordinary hotbar guidance");
                    unchanged(helper, actor, start, chunks, gold);

                    actor.player.setPos(start.add(0, 0, 10)); Vec3 approach = actor.player.position();
                    UUID unrelated = UUID.randomUUID();
                    String elsewhere = RoadVehicleRoute.cell(from.x() + 2048, from.z() + 2048);
                    transport.closeRoad("incident/" + unrelated + "/" + elsewhere, true); tick(actor.player, 80);
                    helper.assertTrue(CityNavigationService.active(actor.player) && path(actor.player) == firstPath,
                            "An unrelated new closure cannot cancel a valid terminal-to-road approach that is not yet on the pavement");
                    transport.clearIncidentClosures(unrelated); tick(actor.player, 100);
                    helper.assertTrue(CityNavigationService.active(actor.player) && path(actor.player) == firstPath,
                            "Removing an unrelated closure keeps the existing route without replanning from off-road");
                    unchanged(helper, actor, approach, chunks, gold); actor.player.setPos(start);

                    UUID incident = UUID.randomUUID();
                    transport.closeRoad("incident/" + incident + "/" + closedMiddle, true);
                    var existing = request(actor.player, fixture.home, destination, "navigate");
                    helper.assertTrue(existing.message().startsWith("Directions started:")
                                    && path(actor.player).distance() > firstPath.distance()
                                    && path(actor.player).cells().stream().noneMatch(transport.closedRoadEdges()::contains),
                            "An existing source-owned closure selects a longer connected road at the real terminal");
                    unchanged(helper, actor, start, chunks, gold);
                    transport.clearIncidentClosures(incident);
                    request(actor.player, fixture.home, destination, "navigate");

                    // Establish a real native player position partway down the
                    // original span before observing a new incident. Navigation
                    // itself must leave this exact position unchanged.
                    Point mid = new Point((Math.floorDiv(from.x(), 256) + 1) * 256 - 16, from.z());
                    helper.assertTrue(mid.x() > from.x(), "The fixture has an open mid-span position before the closed cell");
                    actor.player.setPos(mid.x() + .5, fixture.home.entrance().getY(), mid.z() + .5);
                    Vec3 movingStart = actor.player.position();
                    transport.closeRoad("incident/" + incident + "/" + closedMiddle, true);
                    tick(actor.player, 120);
                    var rerouted = path(actor.player);
                    helper.assertTrue(CityNavigationService.active(actor.player) && rerouted.points().getFirst().equals(mid)
                                    && rerouted.points().get(1).equals(from)
                                    && rerouted.cells().stream().noneMatch(transport.closedRoadEdges()::contains),
                            "A newly observed closure reroutes from the actual road position by backtracking to its junction, never across the blocked section");
                    unchanged(helper, actor, movingStart, chunks, gold);
                    transport.closeRoad(closedDetour, true); var blocked = transport.closedRoadEdges();
                    messages(actor); tick(actor.player, 140);
                    helper.assertTrue(!CityNavigationService.active(actor.player)
                                    && messages(actor).stream().anyMatch(message -> message.startsWith("Road route unavailable")),
                            "Blocking the only alternate road ends guidance with an actual safe unavailable message");
                    helper.assertTrue(transport.closedRoadEdges().equals(blocked), "Directions never clear or rewrite incident/manual road authority");
                    unchanged(helper, actor, movingStart, chunks, gold);

                    actor.player.setPos(start);
                    var unavailable = request(actor.player, fixture.home, destination, "navigate");
                    helper.assertTrue(unavailable.message().startsWith("No open road route") && !CityNavigationService.active(actor.player),
                            "A new terminal request cannot guide through either blocked corridor");
                    unchanged(helper, actor, start, chunks, gold);
                    helper.assertTrue(fixture.level.getChunkSource().getChunkNow(from.x() >> 4, (from.z() - 512) >> 4) == null,
                            "Guidance, detours and rejection never load the distant planned route");
                    transport.clearIncidentClosures(incident); transport.closeRoad(closedDetour, false);
                    request(actor.player, fixture.home, destination, "navigate");
                    Vec3 elevated = new Vec3(to.x() + .5, destination.entrance().getY() + 32, to.z() + .5);
                    actor.player.setPos(elevated); transport.closeRoad("incident/" + unrelated + "/" + elsewhere, true);
                    messages(actor); tick(actor.player, 160);
                    helper.assertTrue(CityNavigationService.active(actor.player)
                                    && messages(actor).stream().noneMatch(message -> message.startsWith("Arrived")),
                            "A horizontal endpoint projection cannot award arrival to a vertically remote native player");
                    unchanged(helper, actor, elevated, chunks, gold);
                    Vec3 arrived = new Vec3(to.x() + .5, destination.entrance().getY(), to.z() + .5);
                    actor.player.setPos(arrived); transport.closeRoad("incident/" + incident + "/" + closedMiddle, true);
                    messages(actor); tick(actor.player, 180);
                    var arrivalMessages = messages(actor);
                    helper.assertTrue(!CityNavigationService.active(actor.player)
                                    && arrivalMessages.stream().anyMatch(message -> message.startsWith("Arrived"))
                                    && arrivalMessages.stream().noneMatch(message -> message.startsWith("Road route unavailable")),
                            "A native player at the actual entrance arrives even when the closure set changes on the same tick");
                    unchanged(helper, actor, arrived, chunks, gold);
                    transport.clearIncidentClosures(incident); transport.clearIncidentClosures(unrelated);
                    actor.player.setPos(start.add(0, 0, 40)); Vec3 remote = actor.player.position();
                    var denied = request(actor.player, fixture.home, destination, "navigate");
                    helper.assertTrue(denied.message().startsWith("Choose another destination at a nearby city terminal")
                                    && !CityNavigationService.active(actor.player), "A retained terminal request cannot start remote directions");
                    unchanged(helper, actor, remote, chunks, gold);
                } finally { CityNavigationService.stop(actor.player); }
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="society_navigation",timeoutTicks=100)
    public static void indoorHospitalDirectionsUseTheSamePhysicalAccessAndRetainRoadAuthority(GameTestHelper helper) throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);
            var actor=TestHunters.unawakened(helper)) {
            int x=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1_000)*512;
            int z=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1_000)*512;
            var hospital=facility(FacilityKind.HOSPITAL,x,z,Direction.SOUTH);
            // Align the two original south entrances despite their different depths.
            var bank=facility(FacilityKind.BANK,x+512,z+16,Direction.SOUTH);
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
            constructor.setAccessible(true);
            var facilities=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(hospital,bank),List.of(),List.of());
            var checkpoint=InfrastructureSavedData.create(facilities);
            fixture.state.bind(facilities.fingerprint());
            for(var facility:facilities.facilities()) {
                for(int cx=facility.footprint().minX()>>4;cx<=facility.footprint().maxX()>>4;cx++)
                    for(int cz=facility.footprint().minZ()>>4;cz<=facility.footprint().maxZ()>>4;cz++) {
                        fixture.level.getChunk(cx,cz);checkpoint.markComplete(cx,cz);
                    }
                fixture.state.registerFacility(facility.id(),facility.kind().name(),0,0,facility.address());
            }
            fixture.active.put(fixture.level,checkpoint);
            var counter=CityTerminalAccess.interiorPosition(hospital).orElseThrow();
            var original=ModernFacilityTemplates.block(hospital,counter.getX(),counter.getY(),counter.getZ());
            fixture.level.setBlock(counter,original,3);
            var approach=counter.offset(1,0,0);
            fixture.level.setBlock(approach.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
            fixture.level.setBlock(approach,Blocks.AIR.defaultBlockState(),3);
            fixture.level.setBlock(approach.above(),Blocks.AIR.defaultBlockState(),3);
            actor.player.setPos(Vec3.atBottomCenterOf(approach));
            var roads=rectangle(point(hospital),point(bank));
            try(var activation=new Activation(fixture.level,roads)) {
                Vec3 position=actor.player.position();double gold=actor.state().golds;
                int chunks=fixture.level.getChunkSource().getLoadedChunksCount();
                helper.assertTrue(actor.player.distanceToSqr(Vec3.atCenterOf(hospital.terminal()))>24*24
                                &&CityTerminalAccess.permittedInterior(actor.player,hospital.id(),counter),
                        "The original south-facing hospital counter is physically admitted beyond its exterior terminal radius");
                var opened=request(actor.player,hospital,bank,"navigate");
                helper.assertTrue(opened.message().startsWith("Directions started:")&&CityNavigationService.active(actor.player),
                        "An admitted indoor service directory starts directions through the original road owner");
                unchanged(helper,actor,position,chunks,gold);
                CityNavigationService.stop(actor.player);

                fixture.level.setBlock(counter,Blocks.AIR.defaultBlockState(),3);
                var missing=request(actor.player,hospital,bank,"navigate");
                helper.assertTrue(missing.message().startsWith("Choose another destination at a nearby city terminal")
                                &&!CityNavigationService.active(actor.player),
                        "A removed counter cannot retain indoor permission for directions");
                fixture.level.setBlock(counter,original,3);
                var transport=TransportService.state(actor.player.server);
                var router=new RoadVehicleRoute(roads);
                String originCell=RoadVehicleRoute.cell(point(hospital).x(),point(hospital).z());
                transport.closeRoad(originCell,true);
                helper.assertTrue(router.route(point(hospital),point(bank),transport.closedRoadEdges()).isEmpty(),
                        "The existing closure owner blocks every route from the hospital's entrance");
                var closed=request(actor.player,hospital,bank,"navigate");
                helper.assertTrue(closed.message().startsWith("No open road route")&&!CityNavigationService.active(actor.player)
                                &&transport.closedRoadEdges().contains(originCell),
                        "Indoor admission cannot bypass or clear the authoritative road closure");
                transport.closeRoad(originCell,false);
                InfrastructureServer.clear(fixture.level);
                helper.assertTrue(CityNavigationService.start(actor.player,hospital.id(),bank.id()).equals("Road navigation is unavailable in this world.")
                                &&!CityNavigationService.active(actor.player),
                        "An indoor lectern cannot create missing infrastructure authority");
                unchanged(helper,actor,position,chunks,gold);
            } finally {CityNavigationService.stop(actor.player);}
        }
        helper.succeed();
    }

    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,Direction facing) {
        var footprint=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,
                footprint,80,facing,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,80));
    }
    private static CityTerminalNetwork.Snapshot request(ServerPlayer player, InfrastructurePlan.Facility from,
            InfrastructurePlan.Facility to, String verb) {
        return CityTerminalPortal.handle(player, new CityTerminalNetwork.Request(1, from.id(), CityTerminalNetwork.Section.DIRECTORY,
                0, verb, to.id(), "", 0));
    }
    private static void tick(ServerPlayer player, int tick) {
        player.tickCount = tick; NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }
    private static void unchanged(GameTestHelper helper, TestHunters actor, Vec3 position, int chunks, double gold) {
        helper.assertTrue(actor.player.position().equals(position) && actor.state().golds == gold,
                "Native directions cannot move the player or change the native wallet");
        helper.assertTrue(actor.player.serverLevel().getChunkSource().getLoadedChunksCount() == chunks,
                "Native terminal routing and tick guidance do not load or publish any world chunk");
    }
    private static List<String> messages(TestHunters actor) throws Exception {
        var field = TestHunters.class.getDeclaredField("channel"); field.setAccessible(true);
        var channel = (EmbeddedChannel) field.get(actor); channel.runPendingTasks();
        List<String> messages = new ArrayList<>(); Object packet;
        while ((packet = channel.readOutbound()) != null) {
            if (packet instanceof ClientboundSystemChatPacket message && message.overlay()) messages.add(message.content().getString());
            ReferenceCountUtil.release(packet);
        }
        return messages;
    }
    private static RoadVehicleRoute.Path path(ServerPlayer player) throws Exception {
        var field = CityNavigationService.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
        Object journey = ((Map<?, ?>) field.get(null)).get(player);
        if (journey == null) throw new AssertionError("Native road directions ended unexpectedly");
        var path = journey.getClass().getDeclaredField("path"); path.setAccessible(true); return (RoadVehicleRoute.Path) path.get(journey);
    }
    private static Point point(InfrastructurePlan.Facility facility) { return new Point(facility.entrance().getX(), facility.entrance().getZ()); }
    private static RoadConstructionPlan rectangle(Point from, Point to) throws Exception {
        var points = List.of(from, to, new Point(from.x(), from.z() - 512), new Point(to.x(), to.z() - 512));
        var snapshot = new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY, "a".repeat(64), "b".repeat(64), "c".repeat(64),
                new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY, RoadConstructionPlan.MIN_SURVEY_CELL),
                List.of(), List.of(), List.of(), List.of(), points.stream().map(point -> new RoadConstructionPlan.Vertex(point, 162)).toList(),
                List.of(new RoadConstructionPlan.Span(0, 1), new RoadConstructionPlan.Span(0, 2), new RoadConstructionPlan.Span(1, 3), new RoadConstructionPlan.Span(2, 3)), "d".repeat(64));
        var constructor = RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class); constructor.setAccessible(true);
        return constructor.newInstance(snapshot);
    }
    @SuppressWarnings("unchecked")
    private static final class Activation implements AutoCloseable {
        final ServerLevel level; final Map<ServerLevel, Boolean> modern; final Map<ServerLevel, Object> roads;
        final Boolean previousModern; final Object previousRoads;
        Activation(ServerLevel level, RoadConstructionPlan plan) throws Exception {
            this.level = level;
            var modernField = ModernWorldServer.class.getDeclaredField("ACTIVE"); modernField.setAccessible(true);
            modern = (Map<ServerLevel, Boolean>) modernField.get(null); previousModern = modern.put(level, true);
            var roadsField = RoadConstructionServer.class.getDeclaredField("ACTIVE"); roadsField.setAccessible(true);
            roads = (Map<ServerLevel, Object>) roadsField.get(null);
            var type = Class.forName(RoadConstructionServer.class.getName() + "$Active");
            var constructor = type.getDeclaredConstructor(RoadConstructionPlan.class, RoadConstructionSavedData.class, RoadConstructionServer.Diagnostics.class, RoadSurfacePalette.class);
            constructor.setAccessible(true);
            previousRoads = roads.put(level, constructor.newInstance(plan, RoadConstructionSavedData.create(plan), new RoadConstructionServer.Diagnostics(false, 0, 0), RoadSurfacePalette.legacy()));
        }
        @Override public void close() {
            modern.remove(level); if (previousModern != null) modern.put(level, previousModern);
            roads.remove(level); if (previousRoads != null) roads.put(level, previousRoads);
        }
    }
}
