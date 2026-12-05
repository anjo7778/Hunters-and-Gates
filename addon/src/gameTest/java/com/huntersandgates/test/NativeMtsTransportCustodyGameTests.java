package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.MtsRoadBackend;
import com.huntersandgates.transport.vehicle.RoadModelBinding;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.huntersandgates.transport.vehicle.RoadVehicleBackends;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import mcinterface1211.BuilderEntityExisting;
import mcinterface1211.WrapperWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises production registration/garage custody, beyond the native adapter in isolation. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMtsTransportCustodyGameTests {
    @GameTest(template="empty",batch="huntersgates_native_mts_transport",timeoutTicks=1000)
    public static void originalRegistrationCollectsStoresAndRejectsCorruptRestoreWithoutProviderFallback(GameTestHelper helper) throws Exception {
        var fixture=new Fixture(helper);var trial=new Trial(fixture);boolean[] done={false};int[] waiting={0};
        helper.onEachTick(()->{
            if(done[0])return;
            try {
                if(!fixture.ready()){helper.assertTrue(++waiting[0]<300,"Real garage chunks become entity-ticking");return;}
                if(trial.step(helper)){done[0]=true;fixture.close();helper.succeed();}
            } catch(Exception|Error failure){done[0]=true;fixture.close();if(failure instanceof AssertionError)throw new net.minecraft.gametest.framework.GameTestAssertException(failure.toString());if(failure instanceof Error error)throw error;if(failure instanceof RuntimeException runtime)throw runtime;throw new RuntimeException(failure);}
        });
    }

    private static final class Trial {
        final Fixture f;
        final UUID id=UUID.randomUUID(),entityId=UUID.randomUUID(),serial=UUID.randomUUID();
        final String key="[\"mtsofficialpack\",\"quad\",\"_white\"]";
        final String model=RoadModelBinding.mtsModelId(key);
        UUID nativeId;
        int phase,waiting;
        Trial(Fixture fixture){f=fixture;}
        boolean step(GameTestHelper h)throws Exception{
            var level=f.city.level;var state=TransportService.state(level.getServer());
            if(phase==0){
                h.assertTrue(MtsRoadBackend.modelKeys().get(model).equals(key),"Fixture identity comes from the actual pinned native registry");
                var allocated=MtsRoadBackend.INSTANCE.create(level,entityId,key,Vec3.atBottomCenterOf(f.parking.entrance()),0,false);
                String allocatedOriginal=MtsRoadBackend.INSTANCE.capture(allocated).toString();MtsRoadBackend.INSTANCE.discard(allocated);
                var original=new Vehicle(id,new Actor(ActorKind.PLAYER,f.owner.player.getUUID()),model,f.parking.id(),
                        VehicleStatus.STORED,entityId,null,null,-1,1200,true,Set.of(),37,91,allocatedOriginal);
                state.registerVehicle(original);
                h.assertTrue(!RoadTrafficServer.collect(f.stranger.player,id).ok()&&state.vehicle(id).equals(original),
                        "An unrelated player cannot collect a registered native MTS vehicle");
                var first=RoadTrafficServer.collect(f.owner.player,id);
                h.assertTrue(first.ok(),"Production garage publishes the exact native provider: "+first.message());
                var body=level.getEntity(entityId);
                h.assertTrue(body instanceof BuilderEntityExisting&&RoadVehicleBackends.INSTANCE.ready(body)
                        &&RoadVehicleBackends.matchesModel(body,model),"The registered body is native MTS with the same logical identity");
                h.assertTrue(!RoadTrafficServer.collect(f.owner.player,id).ok(),"Repeated collection cannot publish a second native body");
                nativeId=MtsRoadBackend.nativeVehicle((BuilderEntityExisting)body).uniqueUUID;
                body.getPersistentData().putUUID("fixture_native_serial",serial);
                var published=state.vehicle(id);
                h.assertTrue(!RoadTrafficServer.store(f.owner.player,id).ok()&&!body.isRemoved()&&state.vehicle(id).equals(published),
                        "A newly published body cannot be stored before genuine native ground contact");
                phase=1;return false;
            }
            var body=level.getEntity(entityId);
            h.assertTrue(body instanceof BuilderEntityExisting&&!body.isRemoved(),"The same body remains loaded while it physically settles");
            if(!RoadVehicleBackends.INSTANCE.grounded(body)||Math.abs(RoadVehicleBackends.INSTANCE.speed(body))>.02
                    ||body.getDeltaMovement().horizontalDistanceSqr()>.0004){
                h.assertTrue(++waiting<300,"The actual quad wheels settle through normal server ticks before garage storage");
                return false;
            }
            var storedResult=RoadTrafficServer.store(f.owner.player,id);
            h.assertTrue(storedResult.ok()&&body.isRemoved(),"Production store captures the physically grounded native body: "+storedResult.message());
            var stored=state.vehicle(id);
            h.assertTrue(stored.model().equals(model)&&stored.entityId().equals(entityId)&&stored.odometer()==37&&stored.condition()==91,
                    "Native storage preserves authoritative model, UUID, mileage and condition");
            h.assertTrue(WrapperWorld.getWrapperFor(level).getEntity(nativeId)==null,"Stored native physics object leaves the native world registry");
            if(phase==1){
                var restore=RoadTrafficServer.collect(f.owner.player,id);
                h.assertTrue(restore.ok(),"Production garage restores native escrow: "+restore.message());
                body=level.getEntity(entityId);
                h.assertTrue(body instanceof BuilderEntityExisting&&body.getPersistentData().getUUID("fixture_native_serial").equals(serial)
                        &&MtsRoadBackend.nativeVehicle((BuilderEntityExisting)body).uniqueUUID.equals(nativeId),
                        "The same native UUID, registration and serial survive real capture/restore");
                var published=state.vehicle(id);
                h.assertTrue(!RoadTrafficServer.store(f.owner.player,id).ok()&&state.vehicle(id).equals(published),
                        "Restoration also waits for real wheel contact instead of trusting an uninitialized ground flag");
                phase=2;waiting=0;return false;
            }
            var bad=TagParser.parseTag(stored.nativeData());
            var erased=bad.copy();erased.getCompound("NeoForgeData").remove(RoadVehicleBackends.PROVIDER_TAG);
            boolean refused=false;
            try{
                RoadVehicleBackends.INSTANCE.restoreForModel(level,UUID.randomUUID(),"huntersgates:city_car",
                        erased,Vec3.atBottomCenterOf(f.parking.entrance()),false);
            }catch(IllegalArgumentException expected){refused=true;}
            h.assertTrue(refused,"Erasing a provider tag cannot decode native MTS custody as a legacy automobile");
            bad.getCompound("NeoForgeData").putString(RoadVehicleBackends.PROVIDER_TAG,"automobility");
            state.captureVehicle(id,bad.toString(),stored.odometer(),stored.condition(),VehicleStatus.STORED);
            var quarantined=state.vehicle(id);int nativeEntities=WrapperWorld.getWrapperFor(level).allEntities.size();
            h.assertTrue(!RoadTrafficServer.collect(f.owner.player,id).ok()&&state.vehicle(id).equals(quarantined)
                    &&level.getEntity(entityId)==null&&WrapperWorld.getWrapperFor(level).allEntities.size()==nativeEntities,
                    "A changed provider envelope is refused before publication, preserving escrow and avoiding fallback or native leaks");
            return true;
        }
    }

    private static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture city;
        final TestHunters owner,stranger;
        final InfrastructurePlan.Facility parking;
        final List<ChunkPos> forced=new ArrayList<>();
        boolean closed;
        Fixture(GameTestHelper helper) throws Exception {
            city=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.PARKING);city.state.density(0);
            owner=TestHunters.unawakened(helper);stranger=TestHunters.unawakened(helper);
            city.registerPlayer(owner.player);city.registerPlayer(stranger.player);
            parking=InfrastructureServer.planFor(city.level).orElseThrow().facilities().stream()
                    .filter(f->f.kind()==FacilityKind.PARKING).findFirst().orElseThrow();
            BlockPos exit=parking.entrance().relative(parking.facing(),5);
            for(int x=-10;x<=10;x++)for(int z=-10;z<=10;z++){
                var at=exit.offset(x,0,z);city.level.setBlock(at.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int y=0;y<5;y++)city.level.setBlock(at.above(y),Blocks.AIR.defaultBlockState(),3);
            }
            for(int x=Math.floorDiv(exit.getX()-16,16);x<=Math.floorDiv(exit.getX()+16,16);x++)
                for(int z=Math.floorDiv(exit.getZ()-16,16);z<=Math.floorDiv(exit.getZ()+16,16);z++){
                    var chunk=new ChunkPos(x,z);if(!city.level.getForcedChunks().contains(chunk.toLong())){
                        city.level.setChunkForced(x,z,true);forced.add(chunk);
                    }
                }
            owner.player.setPos(Vec3.atBottomCenterOf(parking.entrance()));stranger.player.setPos(owner.player.position());
            city.level.addNewPlayer(owner.player);city.level.addNewPlayer(stranger.player);
        }
        boolean ready(){return forced.stream().allMatch(c->city.level.areEntitiesLoaded(c.toLong())
                &&city.level.isPositionEntityTicking(new BlockPos(c.getMiddleBlockX(),81,c.getMiddleBlockZ())));}
        @Override public void close(){
            if(closed)return;closed=true;
            var state=TransportService.state(city.level.getServer());
            if(state!=null)for(var registration:state.vehicles()){
                var body=city.level.getEntity(registration.entityId());
                if(RoadVehicleBackends.INSTANCE.supports(body))RoadVehicleBackends.INSTANCE.discard(body);
            }
            owner.close();stranger.close();city.close();for(var chunk:forced)city.level.setChunkForced(chunk.x,chunk.z,false);
        }
    }
}
