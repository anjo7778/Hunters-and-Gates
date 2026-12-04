package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructureGeneration;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.transport.service.MtrJourneyServer;
import com.huntersandgates.transport.service.MtrNativeAdapter;
import com.huntersandgates.transport.service.PrivateAirService;
import com.huntersandgates.transport.service.RailInfrastructureGeneration;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.Mode;
import com.huntersandgates.transport.service.TransportState.Options;
import com.huntersandgates.transport.service.TransportState.Route;
import com.huntersandgates.transport.service.TransportState.ServiceStatus;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.mtr.core.data.Platform;
import org.mtr.core.tool.Utilities;

/** Real generated native catalog and completed airport admission. This bounded
 * offer test does not substitute for paid rendered boarding, flight or reopen. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportCharterCatalogGameTests {
    private static final String CATALOG_DENIAL="A charter requires a direct operating public flight to this airport.";
    private static final String NATIVE_DENIAL="Private departures open at completed airports with operating flights.";
    private static final String STOCK_WAIT="Wait for an empty aircraft at this airport with open doors for the selected destination.";

    private NativeTransportCharterCatalogGameTests() {}

    @GameTest(template="empty",batch="huntersgates_native_charter_catalog",timeoutTicks=2000)
    public static void generatedProvisionedNativeFlightsReachCharterStockInBothDirections(GameTestHelper helper)throws Exception {
        var fixture=new Fixture(helper);
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info,GameTestRunner runner){fixture.close();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){fixture.close();}
            public void testAddedForRerun(GameTestInfo oldInfo,GameTestInfo newInfo,GameTestRunner runner){fixture.close();}
        });
        // Production tick/configure/generate/registerServices owns completion.
        // No synthetic READY route, departure, body, clock or open door is installed.
        helper.startSequence().thenWaitUntil(()->helper.assertTrue(
                RailInfrastructureServer.nativeReady(fixture.society.level),
                "Original generated native aircraft registration finishes inside the existing 2000-tick registration bound"))
                .thenExecute(()->fixture.verify(helper))
                .thenExecute(fixture::close)
                .thenWaitUntil(()->fixture.assertRetired(helper))
                .thenIdle(2).thenExecute(()->fixture.assertRetired(helper)).thenSucceed();
    }

    private record Snapshot(CompoundTag transport,long wallet,long nativeMillis,long worldTick,
                            Map<Long,String> aircraft,Map<Long,String> extraData,
                            Map<Long,String> nativeRoutes,Map<Long,String> nativeDepots) {}

    private static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture society;
        NativeTransportAirDispatchGameTests.Fixture air;
        TestHunters customer;
        InfrastructurePlan infrastructure;
        InfrastructureSavedData completed;
        final Map<BlockPos,BlockState> originalBlocks=new LinkedHashMap<>();
        final Set<Long> newForcedChunks=new LinkedHashSet<>();
        boolean closed;

        Fixture(GameTestHelper helper)throws Exception {
            society=new NativeSocietyCityLifeGameTests.Fixture(helper,false);
            try {
                // Original offscreen AIR cases retain their no-loaded-chunk checks.
                // This case uses a separate base region and per-invocation native identities.
                air=new NativeTransportAirDispatchGameTests.Fixture(helper,1_228_000,1_228_000,
                        "mtr/native_charter_catalog_regression");
                customer=TestHunters.unawakened(helper);society.registerPlayer(customer.player);
                customer.state().golds=1_000;
                var facilities=List.of(air.origin.facility(),air.destination.facility());
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
                constructor.setAccessible(true);
                infrastructure=(InfrastructurePlan)constructor.newInstance(73L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
                completed=InfrastructureSavedData.create(infrastructure);
                for(var facility:facilities)build(helper,facility);
                society.active.put(society.level,completed);society.state.bind(infrastructure.fingerprint());
                society.state.density(0);
                for(var facility:facilities)society.state.registerFacility(facility.id(),facility.kind().name(),
                        facility.countryId(),facility.cityId(),facility.address());
                customer.player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(air.origin.facility().entrance()));
            } catch(Exception|Error failure) {close();throw failure;}
        }

        private void build(GameTestHelper helper,InfrastructurePlan.Facility facility) {
            var level=society.level;var box=facility.footprint();
            for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++) {
                long key=ChunkPos.asLong(cx,cz);
                if(!level.getForcedChunks().contains(key)){level.setChunkForced(cx,cz,true);newForcedChunks.add(key);}
                var proto=RoadFurnitureGameTests.chunk(level,new ChunkPos(cx,cz));
                for(int x=cx*16;x<cx*16+16;x++)for(int z=cz*16;z<cz*16+16;z++)for(int y=64;y<70;y++)
                    proto.setBlockState(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState(),false);
                InfrastructureGeneration.build(proto,infrastructure);
                RailInfrastructureGeneration.build(proto,air.plan);
                helper.assertTrue(proto.hasData(InfrastructureServer.CHUNK_PROOF)
                                &&infrastructure.fingerprint().equals(proto.getData(InfrastructureServer.CHUNK_PROOF)),
                        "Each completed airport chunk has the real production transaction proof");
                for(int x=Math.max(cx*16,box.minX());x<=Math.min(cx*16+15,box.maxX());x++)
                    for(int z=Math.max(cz*16,box.minZ());z<=Math.min(cz*16+15,box.maxZ());z++)
                        for(int y=64;y<=facility.maximumY();y++) {
                            var at=new BlockPos(x,y,z);var next=proto.getBlockState(at);var old=level.getBlockState(at);
                            if(old.equals(next))continue;
                            helper.assertTrue(level.getBlockEntity(at)==null,"The isolated airport never overwrites an existing block entity");
                            originalBlocks.putIfAbsent(at,old);level.setBlock(at,next,2);
                            var source=proto.getBlockEntity(at);var live=level.getBlockEntity(at);
                            if(source!=null){helper.assertTrue(live!=null,"Production airport block entity exists in the real level");
                                live.loadWithComponents(source.saveWithFullMetadata(level.registryAccess()),level.registryAccess());}
                            helper.assertTrue(level.getBlockState(at).equals(next),"Production endpoint transaction is physically present before completion is recorded");
                        }
                completed.markComplete(cx,cz);
            }
        }

        private void verify(GameTestHelper helper) {
            var state=TransportService.state(society.level.getServer());
            var simulator=MtrNativeAdapter.simulator(society.level).orElseThrow();
            var forward=state.route(air.linkId+"/0");var reverse=state.route(air.linkId+"/1");
            helper.assertTrue(forward!=null&&reverse!=null&&state.routes().size()==2,
                    "Production registration creates exactly the two directed public catalog routes");
            helper.assertTrue(forward.origin().equals(air.origin.id())&&forward.destination().equals(air.destination.id())
                            &&reverse.origin().equals(air.destination.id())&&reverse.destination().equals(air.origin.id()),
                    "Generated catalog endpoints cover both directions of the original native service");
            for(var route:List.of(forward,reverse)) {
                helper.assertTrue(route.mode()==Mode.FLIGHT&&route.status()==ServiceStatus.PROVISIONED&&state.available(route)
                                &&route.verification().equals(air.plan.fingerprint())&&route.roadEdges().equals(List.of(air.linkId)),
                        "The actual native owner publishes an available PROVISIONED flight with its exact link proof");
                helper.assertTrue(TransportState.publicPassengerRoute(route),
                        "The exact generated PROVISIONED native flight remains in the accepted public passenger catalog");
            }
            Platform origin=platform(air.origin),destination=platform(air.destination);
            var nativeRoute=simulator.routeIdMap.get(air.publicRoute);
            helper.assertTrue(nativeRoute!=null&&nativeRoute.getRoutePlatforms().size()==3
                            &&nativeRoute.getRoutePlatforms().get(0).getPlatform().getId()==origin.getId()
                            &&nativeRoute.getRoutePlatforms().get(1).getPlatform().getId()==destination.getId()
                            &&nativeRoute.getRoutePlatforms().get(2).getPlatform().getId()==origin.getId(),
                    "Both directed catalog routes refer to the actual generated native A-B-A timetable");
            for(var stop:List.of(air.origin,air.destination))helper.assertTrue(
                    InfrastructureServer.isReady(society.level,stop.id())
                            &&society.level.getBlockState(stop.facility().terminal()).is(Blocks.LECTERN)
                            &&society.level.getBlockState(stop.boarding().below()).is(org.mtr.registry.Blocks.PLATFORM.get()),
                    "The complete production airport, real terminal and native boarding floor exist at each endpoint");
            helper.assertTrue(!MtrJourneyServer.fleet(simulator,air.plan).isEmpty(),
                    "Actual native generation provides aircraft before catalog admission is tested");

            negativeControls(helper,state,forward,reverse);
            var offers=new ArrayList<PrivateAirService.Offer>();
            for(var route:List.of(forward,reverse)) {
                var offer=read(helper,route.origin(),route.destination(),"generated_"+route.id());offers.add(offer);
                if(offer.available()) {
                    var aircraft=MtrJourneyServer.fleet(simulator,air.plan).get(offer.aircraft());
                    var from=route==forward?origin:destination;var to=route==forward?destination:origin;
                    helper.assertTrue(aircraft!=null&&offer.route().equals(route.id())&&offer.fare()==Math.max(500,route.fare()*8)
                                    &&aircraft.vehicleExtraData.getThisPlatformId()==from.getId()
                                    &&aircraft.vehicleExtraData.getNextPlatformId()==to.getId()
                                    &&aircraft.vehicleExtraData.getDoorMultiplier()>0
                                    &&(aircraft.vehicleExtraData.getThisRouteId()==air.publicRoute||aircraft.vehicleExtraData.getNextRouteId()==air.publicRoute),
                            "Any immediately available charter names the real directed open-door aircraft and exact fare");
                    int[] riders={0};aircraft.vehicleExtraData.iterateRidingEntities(r->{if(r.isOnVehicle())riders[0]++;});
                    helper.assertTrue(riders[0]==0&&state.passengers(PrivateAirService.recordId(society.level,aircraft.getId())).isEmpty()
                                    &&PrivateAirService.reservation(state,aircraft.getId())==null,
                            "Any immediately available charter has no native riders, canonical passengers or reservation");
                }
            }
            // Collect both outcomes and purity witnesses before this deliberately
            // failing-before assertion. No flight rotation is needed to expose
            // the public catalog/PROVISIONED mismatch.
            helper.assertTrue(offers.stream().allMatch(offer->offer.available()||offer.message().equals(STOCK_WAIT)),
                    "Both generated PROVISIONED flights must reach actual charter stock inspection: "+offers);
        }

        private void negativeControls(GameTestHelper helper,TransportState state,Route forward,Route reverse) {
            var level=society.level;
            var originOnly=InfrastructureSavedData.create(infrastructure);var box=air.origin.facility().footprint();
            for(int x=box.minX()>>4;x<=box.maxX()>>4;x++)for(int z=box.minZ()>>4;z<=box.maxZ()>>4;z++)originOnly.markComplete(x,z);
            society.active.put(level,originOnly);
            try {
                denied(helper,forward,CATALOG_DENIAL,"destination_completion_absent");
                denied(helper,reverse,NATIVE_DENIAL,"origin_completion_absent");
            } finally {society.active.put(level,completed);}
            air.active.remove(level);
            try {denied(helper,forward,NATIVE_DENIAL,"native_registration_absent");}
            finally {air.active.put(level,air.installed);}
            Options old=state.options();
            state.configure(new Options(old.trafficDensity(),false,old.skipTravel(),old.fuel(),old.maintenance(),old.licenses(),old.theft()));
            try {denied(helper,forward,CATALOG_DENIAL,"international_policy_closed");}
            finally {state.configure(old);}
            state.closeRoad(air.linkId,true);
            try {denied(helper,forward,CATALOG_DENIAL,"exact_link_closed");}
            finally {state.closeRoad(air.linkId,false);}
            for(var status:List.of(ServiceStatus.PLANNED,ServiceStatus.INCOMPLETE,ServiceStatus.CLOSED,ServiceStatus.FAILED)) {
                state.register(forward.withStatus(status,forward.verification()));
                try {denied(helper,forward,CATALOG_DENIAL,"unavailable_"+status);}
                finally {state.register(forward);}
            }
            // Deliberately unavailable catalog stock stays private even if its
            // saved endpoints and native link match the otherwise usable flight.
            for(String id:List.of("rescue/catalog","charter/87654321/00000000-0000-0000-0000-000000000001",
                    "owned/catalog","ownedwalk/catalog","road/unbuilt")) {
                boolean road=id.startsWith("road/");
                var alias=new Route(id,forward.origin(),forward.destination(),road?Mode.TAXI:Mode.FLIGHT,forward.country(),
                        forward.distance(),forward.fare(),forward.duration(),forward.interval(),
                        road?ServiceStatus.PROVISIONED:ServiceStatus.READY,forward.verification(),forward.roadEdges());
                air.routes.remove(forward.id());state.register(alias);
                try {
                    helper.assertTrue(!TransportState.publicPassengerRoute(alias),"Private identities and unfinished road stock remain outside the public passenger catalog");
                    denied(helper,forward,CATALOG_DENIAL,"excluded_"+id);
                } finally {air.routes.remove(alias.id());state.register(forward);}
            }
            helper.assertTrue(state.route(forward.id()).equals(forward)&&state.route(reverse.id()).equals(reverse)
                            &&state.routes().size()==2&&state.available(forward)&&state.available(reverse),
                    "Negative controls restore the exact two production-generated PROVISIONED flights");
        }

        private void denied(GameTestHelper helper,Route route,String reason,String control) {
            var offer=read(helper,route.origin(),route.destination(),control);
            helper.assertTrue(!offer.available()&&offer.aircraft()==0&&offer.fare()==0&&offer.route().isEmpty()&&offer.message().equals(reason),
                    "The unchanged charter guard rejects "+control+": "+offer);
        }

        private PrivateAirService.Offer read(GameTestHelper helper,String from,String to,String label) {
            Snapshot before=snapshot();var offer=PrivateAirService.offer(customer.player,from,to);Snapshot after=snapshot();
            helper.assertTrue(before.equals(after),
                    "A charter offer is read-only for wallet, full catalog/ticket/reservation ledger, aircraft/path/doors, timetable and native/world clocks: "+label);
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_CHARTER_CATALOG control={} origin={} destination={} offer={} native_millis={} world_tick={} unchanged=true",
                    label,from,to,offer,before.nativeMillis(),before.worldTick());
            return offer;
        }

        private Snapshot snapshot() {
            var simulator=MtrNativeAdapter.simulator(society.level).orElseThrow();
            Map<Long,String> aircraft=new TreeMap<>(),extras=new TreeMap<>(),routes=new TreeMap<>(),depots=new TreeMap<>();
            MtrJourneyServer.fleet(simulator,air.plan).forEach((id,body)->{
                aircraft.put(id,Utilities.getJsonObjectFromData(body).toString());
                extras.put(id,Utilities.getJsonObjectFromData(body.vehicleExtraData).toString());
            });
            var route=simulator.routeIdMap.get(air.publicRoute);if(route!=null)routes.put(route.getId(),Utilities.getJsonObjectFromData(route).toString());
            for(var stop:air.plan.stops())if(stop.depot()) {
                var depot=simulator.depotIdMap.get(MtrNativeAdapter.stableId("depot/"+stop.id()));
                if(depot!=null)depots.put(depot.getId(),Utilities.getJsonObjectFromData(depot).toString());
            }
            return new Snapshot(TransportCodec.encode(TransportService.state(society.level.getServer())),PlayerGuildFunds.balance(customer.player),
                    simulator.getCurrentMillis(),society.level.getGameTime(),Map.copyOf(aircraft),Map.copyOf(extras),Map.copyOf(routes),Map.copyOf(depots));
        }

        private Platform platform(com.huntersandgates.transport.service.RailInfrastructurePlan.Stop stop) {
            return MtrNativeAdapter.simulator(society.level).orElseThrow().platforms.stream()
                    .filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).findFirst().orElseThrow();
        }

        public void close() {
            if(closed)return;closed=true;
            try {
                if(air!=null)air.close();
            } finally {
                try {
                    if(customer!=null)customer.close();
                } finally {
                    try {
                        originalBlocks.forEach((at,state)->society.level.setBlock(at,state,2));
                    } finally {
                        try {
                            for(long chunk:newForcedChunks)society.level.setChunkForced(ChunkPos.getX(chunk),ChunkPos.getZ(chunk),false);
                        } finally {society.close();}
                    }
                }
            }
        }

        private void assertRetired(GameTestHelper helper) {
            air.assertRetired(helper);
            helper.assertTrue(society.carrier.hg$getServices()==society.previous
                            &&society.active.get(society.level)==society.oldInfrastructure,
                    "Cleanup restores the exact prior transport/service and infrastructure owners");
            helper.assertTrue(newForcedChunks.stream().noneMatch(society.level.getForcedChunks()::contains)
                            &&originalBlocks.entrySet().stream().allMatch(e->society.level.getBlockState(e.getKey()).equals(e.getValue())),
                    "Cleanup restores modified endpoint blocks and releases only this fixture's chunk tickets");
        }
    }
}
