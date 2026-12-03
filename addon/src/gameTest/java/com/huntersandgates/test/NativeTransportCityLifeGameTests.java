package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.service.TransportState;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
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

}
