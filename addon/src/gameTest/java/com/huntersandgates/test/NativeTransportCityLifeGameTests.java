package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.huntersandgates.test.NativeSocietyCityLifeGameTests.load;
import static com.huntersandgates.test.NativeSocietyCityLifeGameTests.whenResidenceReady;

/** Actual native vehicle boarding is loaded only with its optional transport runtime. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportCityLifeGameTests {
    private NativeTransportCityLifeGameTests() {}

    @GameTest(template="empty",batch="huntersgates_citylife_ready_passengers",timeoutTicks=260)
    public static void actualCivilianTripBoardsItsExistingViewAndSurvivesTheRoutineAndNativeReload(GameTestHelper helper)throws Exception{
        whenResidenceReady(helper,(fixture,observer)->{
            fixture.state.density(24);
            var server=fixture.level.getServer();var person=fixture.state.civilians().iterator().next();
            BlockPos origin=fixture.apartment.entrance();
            for(int dx=-5;dx<=5;dx++)for(int dz=-5;dz<=5;dz++){
                var at=origin.offset(dx,0,dz);fixture.level.setBlock(at.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int dy=0;dy<4;dy++)fixture.level.setBlock(at.above(dy),Blocks.AIR.defaultBlockState(),3);
            }
            observer.player.setPos(Vec3.atBottomCenterOf(origin).add(-4,0,0));
            var original=EntityType.VILLAGER.create(fixture.level);original.setUUID(person.id());original.setPos(Vec3.atBottomCenterOf(origin));
            original.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);original.setNoAi(true);fixture.level.addFreshEntity(original);
            var transport=SocietyServices.state(server).transport();
            transport.register(new TransportState.Route("civilian/actual_boarding",fixture.apartment.id(),fixture.hotel.id(),TransportState.Mode.BUS,0,160,9,2,1,
                    TransportState.ServiceStatus.READY,"Explicit native passenger fixture",List.of()));
            var travel=CityLifeService.class.getDeclaredMethod("travel",net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,String.class);travel.setAccessible(true);
            travel.invoke(null,server,fixture.state,person,fixture.hotel.id());UUID tripId=person.trip();
            helper.assertTrue(tripId!=null&&!original.isRemoved()&&fixture.level.getEntity(person.id())==original,
                    "Committing the actual paid civilian commute retains the existing visible person");
            var routine=CityLifeService.class.getDeclaredMethod("materialize",net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,InfrastructurePlan.class);routine.setAccessible(true);
            routine.invoke(null,server,fixture.state,person,InfrastructureServer.planFor(fixture.level).orElseThrow());
            helper.assertTrue(!original.isRemoved(),"The ordinary civilian routine retains its waiting traveler instead of discarding the boarding approach");
            UUID vehicleId=UUID.randomUUID(),entityId=UUID.randomUUID();
            transport.registerVehicle(new TransportState.Vehicle(vehicleId,new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_bus",fixture.apartment.id(),
                    TransportState.VehicleStatus.STORED,entityId,null,null,-1,0,true,java.util.Set.of(),0,100,""));
            helper.assertTrue(transport.materialize(tripId,vehicleId,com.huntersandgates.transport.service.TransportService.clock(server)),"The real transport owner reserves the exact civilian ticket");
            var bus=com.huntersandgates.transport.vehicle.AutomobilityAdapter.create(fixture.level,entityId,"huntersgates:city_bus",Vec3.atBottomCenterOf(origin).add(2,0,0),0,true);fixture.level.addFreshEntity(bus);
            try{
                var board=com.huntersandgates.transport.vehicle.RoadTrafficServer.class.getDeclaredMethod("materializeCivilian",ServerLevel.class,TransportState.Trip.class,io.github.foundationgames.automobility.entity.AutomobileEntity.class);board.setAccessible(true);
                helper.assertTrue((boolean)board.invoke(null,fixture.level,transport.trip(tripId),bus)&&original.getVehicle()==bus,
                        "The production RoadTraffic materializer boards the same actual villager into the native bus");
                routine.invoke(null,server,fixture.state,person,InfrastructureServer.planFor(fixture.level).orElseThrow());
                helper.assertTrue(!original.isRemoved()&&fixture.level.getEntity(person.id())==original&&fixture.data.getHunterProfile(person.id())==null,
                        "A boarded civilian survives the next ordinary routine without duplication or a fake Hunter biography");
                var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());fixture.carrier.hg$setServices(restored.hg$getServices());
                var current=CityLifeService.state(server);routine.invoke(null,server,current,current.civilian(person.id()),InfrastructureServer.planFor(fixture.level).orElseThrow());
                helper.assertTrue(!original.isRemoved()&&current.civilian(person.id()).trip().equals(tripId)&&original.getVehicle()==bus,
                        "The authoritative native checkpoint reload reconnects the same physical civilian and its unchanged ticket");
                helper.assertTrue(!CityLifeService.mayAdvanceOffscreen(server,tripId),"Visible passengers cannot complete a waiting journey through abstract movement");
                SocietyServices.state(server).transport().configure(new TransportState.Options(0,true,false,false,false,false,false));
                helper.assertTrue(CityLifeService.mayAdvanceOffscreen(server,tripId),"Explicitly disabled traffic preserves the user's choice without freezing the civilian economy");
            }finally{original.stopRiding();original.discard();bus.destroyAutomobile(false,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}
        });
    }

    @GameTest(template="empty",batch="huntersgates_citylife_rejected_passenger",timeoutTicks=260)
    public static void rejectedNativeCivilianBoardingPreservesItsOriginalAiAndPaidTicket(GameTestHelper helper)throws Exception{
        whenResidenceReady(helper,(fixture,observer)->{
            fixture.state.density(24);
            var server=fixture.level.getServer();var person=fixture.state.civilians().iterator().next();
            BlockPos origin=fixture.apartment.entrance();
            for(int dx=-5;dx<=5;dx++)for(int dz=-5;dz<=5;dz++){
                var at=origin.offset(dx,0,dz);fixture.level.setBlock(at.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int dy=0;dy<4;dy++)fixture.level.setBlock(at.above(dy),Blocks.AIR.defaultBlockState(),3);
            }
            observer.player.setPos(Vec3.atBottomCenterOf(origin).add(-4,0,0));
            helper.assertTrue(fixture.level.getEntity(person.id())==null,
                    "The real civilian starts without an existing visible body");
            var transport=SocietyServices.state(server).transport();
            transport.register(new TransportState.Route("civilian/rejected_boarding",fixture.apartment.id(),fixture.hotel.id(),TransportState.Mode.BUS,0,160,9,2,1,
                    TransportState.ServiceStatus.READY,"Explicit rejected native passenger fixture",List.of()));
            var travel=CityLifeService.class.getDeclaredMethod("travel",net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,String.class);travel.setAccessible(true);
            travel.invoke(null,server,fixture.state,person,fixture.hotel.id());UUID tripId=person.trip();
            helper.assertTrue(tripId!=null,"The production civilian owner funds the actual commute before boarding");
            UUID vehicleId=UUID.randomUUID(),entityId=UUID.randomUUID();
            transport.registerVehicle(new TransportState.Vehicle(vehicleId,new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_bus",fixture.apartment.id(),
                    TransportState.VehicleStatus.STORED,entityId,null,null,-1,0,true,java.util.Set.of(),0,100,""));
            helper.assertTrue(transport.materialize(tripId,vehicleId,com.huntersandgates.transport.service.TransportService.clock(server)),
                    "The actual transport owner reserves the paid civilian ticket on this bus");
            var bus=com.huntersandgates.transport.vehicle.AutomobilityAdapter.create(fixture.level,entityId,"huntersgates:city_bus",Vec3.atBottomCenterOf(origin).add(2,0,0),0,true);
            helper.assertTrue(fixture.level.addFreshEntity(bus),"The native bus is physically present before the mount attempts");
            var board=com.huntersandgates.transport.vehicle.RoadTrafficServer.class.getDeclaredMethod("materializeCivilian",ServerLevel.class,TransportState.Trip.class,io.github.foundationgames.automobility.entity.AutomobileEntity.class);board.setAccessible(true);
            var originalTicket=transport.trip(tripId);var ledger=TransportCodec.encode(transport);long gold=person.gold();
            Villager[] original={null};int[] attempts={0};boolean[] throwOnMount={false};
            var expectedFailure=new IllegalStateException("Controlled native mount callback failure");
            java.util.function.Consumer<EntityMountEvent> reject=event->{
                if(!event.isMounting()||event.getEntityBeingMounted()!=bus||!event.getEntityMounting().getUUID().equals(person.id()))return;
                original[0]=(Villager)event.getEntityMounting();attempts[0]++;
                if(throwOnMount[0])throw expectedFailure;
                event.setCanceled(true);
            };
            try{
                NeoForge.EVENT_BUS.addListener(EntityMountEvent.class,reject);
                try{
                    helper.assertTrue(!(boolean)board.invoke(null,fixture.level,originalTicket,bus)&&attempts[0]==1,
                            "The real NeoForge mount veto rejects the newly published civilian's native boarding");
                    var body=original[0];
                    helper.assertTrue(body!=null&&fixture.level.getEntity(person.id())==body&&body.isAlive()&&!body.isPassenger()&&!body.isNoAi(),
                            "A rejected new passenger remains the same living native civilian with its ordinary AI enabled");
                    Vec3 position=body.position();float health=body.getHealth();
                    for(boolean previousNoAi:new boolean[]{false,true})for(boolean failingCallback:new boolean[]{false,true}){
                        body.setNoAi(previousNoAi);throwOnMount[0]=failingCallback;int before=attempts[0];
                        if(failingCallback){
                            try{
                                board.invoke(null,fixture.level,originalTicket,bus);
                                helper.assertTrue(false,"A native mount callback exception must propagate to its caller");
                            }catch(java.lang.reflect.InvocationTargetException failure){
                                Throwable cause=failure.getCause();int depth=0;
                                while(cause!=null&&cause!=expectedFailure&&depth++<8)cause=cause.getCause();
                                helper.assertTrue(cause==expectedFailure,"The original native mount failure is preserved");
                            }
                        }else helper.assertTrue(!(boolean)board.invoke(null,fixture.level,originalTicket,bus),
                                "The real native mount veto rejects the existing civilian without boarding it");
                        helper.assertTrue(attempts[0]==before+1&&original[0]==body&&fixture.level.getEntity(person.id())==body
                                        &&body.isAlive()&&!body.isPassenger()&&body.isNoAi()==previousNoAi&&body.getHealth()==health
                                        &&body.position().equals(position)&&bus.getPassengers().isEmpty()
                                        &&body.getPersistentData().getUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG).equals(tripId)
                                        &&person.trip().equals(tripId)&&person.gold()==gold&&transport.trip(tripId).equals(originalTicket)
                                        &&TransportCodec.encode(transport).equals(ledger),
                                "Rejected or exceptional native boarding preserves the original AI state, body, position, paid ticket and entire transport ledger"
                                        +" previousNoAi="+previousNoAi+" failingCallback="+failingCallback);
                    }
                }finally{NeoForge.EVENT_BUS.unregister(reject);}
                var body=original[0];
                helper.assertTrue((boolean)board.invoke(null,fixture.level,originalTicket,bus)&&body.getVehicle()==bus&&body.isNoAi()
                                &&fixture.level.getEntity(person.id())==body&&bus.getPassengers().size()==1
                                &&person.gold()==gold&&TransportCodec.encode(transport).equals(ledger),
                        "Removing the native veto lets the same original civilian board once without another fare, replacement body or manufactured arrival");
            }finally{
                NeoForge.EVENT_BUS.unregister(reject);
                if(original[0]!=null){original[0].stopRiding();original[0].discard();}
                bus.destroyAutomobile(false,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            }
        });
    }

}
