package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.HunterCityTravel;
import com.huntersandgates.citylife.TransportHunterBridge;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;

/** Actual native presence/boarding/walking proof. The bus route fixture is explicit, not a worldgen claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportHunterCityTravelGameTests {
    private NativeTransportHunterCityTravelGameTests() {}

    @GameTest(template="empty",batch="huntersgates_native_hunter_city_travel",timeoutTicks=500)
    public static void nativeGuildHunterWalksBoardsAndKeepsIdentityAcrossCheckpointAndFinalApproach(GameTestHelper helper)throws Exception{
        run(helper,false);
    }
    @GameTest(template="empty",batch="huntersgates_native_hunter_city_income",timeoutTicks=500)
    public static void nativeGuildHunterIncomeDuringPaidTravelPreservesExactFareAndIdentity(GameTestHelper helper)throws Exception{
        run(helper,true);
    }
    private static void run(GameTestHelper helper,boolean nativeIncomeStimulus)throws Exception{
        List<Runnable> setupCleanup=new ArrayList<>();boolean[] armed={false};
        try{
        var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
        setupCleanup.add(fixture::close);
        var observer=TestHunters.unawakened(helper);var level=fixture.level;var server=level.getServer();
        setupCleanup.add(observer::close);
        var forced=new ArrayList<ChunkPos>();pad(level,fixture.home.entrance(),24,forced);pad(level,fixture.hotel.entrance(),24,forced);
        setupCleanup.add(()->{for(ChunkPos chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);});
        observer.player.setPos(Vec3.atBottomCenterOf(fixture.home.entrance()).add(0,0,-8));level.addNewPlayer(observer.player);fixture.registerPlayer(observer.player);
        var guilds=GuildSavedData.get(level);var guild=guilds.createGuild("HG city travel "+UUID.randomUUID(),UUID.randomUUID(),"HG fixture");
        setupCleanup.add(()->{guilds.deleteGuild(guild.id);guilds.markDirty();});
        var profile=new SocietyHunterProfile(UUID.randomUUID(),guild.id,"HG native traveler","E","Fighter");
        profile.marketGold=1_000;profile.level=1;profile.potential=50;profile.awakeningPower=100;profile.powerCeiling=200;
        com.nexshey.huntersociety.hunter.HunterProgressionRules.recalculatePower(profile);
        fixture.data.putHunterProfile(profile);
        setupCleanup.add(()->{Entity view=profile.presenceEntityId==null?null:level.getEntity(profile.presenceEntityId);if(view!=null)view.discard();fixture.data.allHunterProfiles().remove(profile);});
        var roster=new GuildHunter(profile.hunterId,profile.name,profile.rank,profile.hunterClass);roster.status="hs_gate_raid";guild.hunters.add(roster);
        helper.assertTrue(HunterPresenceManager.anchorProfileAt(server,profile,fixture.home.entrance(),UUID.randomUUID()),"Native presence owner accepts the actual home anchor");
        HunterEntity original=(HunterEntity)level.getEntity(profile.presenceEntityId);
        helper.assertTrue(original!=null,"Native presence owner materializes a real Hunter beside the observer");
        UUID viewId=original.getUUID();Vec3 originalPoint=original.position();
        var gate=SololevelingModEntities.DATAPACK_GATE.get().create(level);
        helper.assertTrue(gate!=null,"The actual SLR gate entity is available");
        setupCleanup.add(gate::discard);
        gate.setPos(Vec3.atBottomCenterOf(fixture.hotel.entrance()).add(12,0,0));gate.setNoGravity(true);
        // Occupancy is the real native gate record; the fixture does not generate or award a dungeon.
        GateEntryManager.occupyForNpcGuild(gate,guild,List.of(roster),level.getGameTime());
        gate.getPersistentData().putBoolean("hs_live_npc_raid",true);
        gate.getPersistentData().putLong("hs_live_npc_raid_started",level.getGameTime());
        gate.getPersistentData().putLong("hs_live_npc_raid_due",level.getGameTime()+2_000);
        var transport=SocietyServices.state(server).transport();
        transport.configure(new TransportState.Options(12,true,false,false,false,false,false));
        transport.register(new TransportState.Route("native/hunter/committed",fixture.home.id(),fixture.hotel.id(),TransportState.Mode.BUS,0,208,20,4,1,
                TransportState.ServiceStatus.READY,"Explicit native boarding fixture",List.of()));
        profile.operationalState=HunterOperationalState.RAIDING;
        HunterCityTravel.guildRaidStarted(level,gate,fixture.data);
        var journey=CityLifeService.state(server).hunterJourney(profile.hunterId);
        helper.assertTrue(journey!=null&&journey.trip()!=null&&journey.operation().equals(gate.getUUID())
                &&profile.marketGold==980&&GateEntryManager.occupiedHunterIds(gate).equals(List.of(profile.hunterId)),
                "A paid real Hunter ticket attaches to the committed native gate occupant without replacing identity or ownership");
        var income=new NativeSocietyPaidHunterIncomeObservation(server,fixture.data,profile,980);
        setupCleanup.add(income::close);
        if(nativeIncomeStimulus){
            // Explicit component stimulus of the actual original owner in the current cycle, after the unchanged original fare debit.
            com.nexshey.huntersociety.market.HunterMarketManager.runDaily(server,fixture.data.getSimulationCycle());
            helper.assertTrue(income.problem()==null&&income.events()==1&&income.credited()>0,"The original native market owner actually credits its exact current-cycle income after the journey is already paid");
        }
        UUID ticket=journey.trip();long cycle=CityLifeService.cycle(server),transportTime=com.huntersandgates.transport.service.TransportService.clock(server);
        helper.assertTrue(HunterCityTravel.deferGuildRaid(level,gate,fixture.data,level.getGameTime()+3_000)
                &&gate.getPersistentData().getLong("hs_live_npc_raid_due")<level.getGameTime()+3_000,
                "Even an expired raid timer cannot resolve combat before its native occupants arrive");
        helper.assertTrue(!TransportHunterBridge.mayAdvanceOffscreen(server,ticket),"A visible native traveler cannot skip boarding through distant simulation");
        UUID registration=UUID.randomUUID(),vehicleId=UUID.randomUUID();
        transport.registerVehicle(new TransportState.Vehicle(registration,new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1)),
                "huntersgates:city_bus",fixture.home.id(),TransportState.VehicleStatus.STORED,vehicleId,null,null,-1,0,true,Set.of(),0,100,""));
        helper.assertTrue(transport.materialize(ticket,registration,transportTime),"The exact ticket obtains a native vehicle reservation");
        var bus=AutomobilityAdapter.create(level,vehicleId,"huntersgates:city_bus",originalPoint.add(11,0,0),0,true);level.addFreshEntity(bus);
        setupCleanup.add(()->{if(!bus.isRemoved())bus.destroyAutomobile(false,Entity.RemovalReason.DISCARDED);});
        helper.assertTrue(!TransportHunterBridge.materializePassenger(level,profile.hunterId,ticket,bus),"A distant live Hunter must walk to boarding instead of being teleported into the bus");
        int[] ticks={0},phase={0};boolean[] finished={false};long[] simulatedCycle={cycle};Vec3[] arrivalStart={null};
        Runnable cleanup=()->{
            var current=CityLifeService.state(server);var currentJourney=current==null?null:current.hunterJourney(profile.hunterId);
            UUID id=currentJourney==null?viewId:currentJourney.view();Entity view=id==null?null:level.getEntity(id);if(view!=null)view.discard();
            if(!bus.isRemoved())bus.destroyAutomobile(false,Entity.RemovalReason.DISCARDED);
            income.close();gate.discard();observer.close();fixture.data.allHunterProfiles().remove(profile);guilds.deleteGuild(guild.id);guilds.markDirty();
            for(ChunkPos chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);fixture.close();
        };
        helper.onEachTick(()->{
            if(finished[0])return;
            try{
                helper.assertTrue(income.problem()==null,"Original paid Hunter market observation: "+income.problem());
                if(++ticks[0]>=480)helper.fail("Native Hunter travel timed out at phase "+phase[0]+" position="+profile.presenceX+","+profile.presenceY+","+profile.presenceZ);
                if(phase[0]==0){
                    if(!TransportHunterBridge.materializePassenger(level,profile.hunterId,ticket,bus))return;
                    helper.assertTrue(level.getEntity(viewId)==original&&original.getVehicle()==bus&&original.position().distanceToSqr(originalPoint)>4,
                            "Real native navigation moved the original Hunter view before boarding the actual native bus");
                    helper.assertTrue(TransportHunterBridge.materializePassenger(level,profile.hunterId,ticket,bus),"Repeated boarding recognizes the same already-seated Hunter");
                    var tag=fixture.data.save(new CompoundTag(),level.registryAccess());
                    var restored=loadNative(tag,level);
                    var saved=((SocietyServicesCarrier)(Object)restored).hg$getServices();
                    helper.assertTrue(saved!=null&&saved.cityLife().hunterJourney(profile.hunterId).view().equals(viewId)
                            &&saved.cityLife().hunterJourney(profile.hunterId).trip().equals(ticket),"The real native checkpoint retains exact traveler, operation, ticket and physical view identity");
                    fixture.carrier.hg$setServices(saved);
                    TransportHunterBridge.retirePassenger(level,original,ticket,false);
                    helper.assertTrue(original.isRemoved()&&profile.presenceEntityId==null,"Native retirement checkpoints the real Hunter before removing only its physical view");
                    helper.assertTrue(TransportHunterBridge.materializePassenger(level,profile.hunterId,ticket,bus),"The native presence factory can rematerialize the same saved traveler into the same trip");
                    HunterEntity rematerialized=(HunterEntity)level.getEntity(viewId);
                    helper.assertTrue(rematerialized!=null&&rematerialized!=original&&rematerialized.getVehicle()==bus
                            &&HunterPresenceManager.profileFor(fixture.data,rematerialized)==profile&&profile.marketGold==income.balance(),
                            "Rematerialization reuses the exact saved UUID, profile and native wallet without a duplicate fare or Hunter: view="+rematerialized
                            +", same_uuid="+(rematerialized!=null&&viewId.equals(rematerialized.getUUID()))+", new_body="+(rematerialized!=null&&rematerialized!=original)
                            +", aboard="+(rematerialized!=null&&rematerialized.getVehicle()==bus)+", canonical_profile="+(rematerialized!=null&&HunterPresenceManager.profileFor(fixture.data,rematerialized)==profile)
                            +", wallet="+profile.marketGold+", original_paid_balance=980, observed_income="+income.credited()+", native_income_events="+income.events()+", observation_failure="+income.problem());
                    TransportHunterBridge.retirePassenger(level,rematerialized,ticket,false);
                    var activeTransport=SocietyServices.state(server).transport();helper.assertTrue(activeTransport.dematerialize(ticket,registration,com.huntersandgates.transport.service.TransportService.clock(server)),"Native vehicle retirement returns this ticket to the distant scheduler");
                    bus.destroyAutomobile(false,Entity.RemovalReason.DISCARDED);
                    observer.player.setPos(Vec3.atBottomCenterOf(fixture.hotel.entrance()).add(0,0,-8));
                    helper.assertTrue(TransportHunterBridge.mayAdvanceOffscreen(server,ticket),"The departure actually becomes distant after the observer leaves");
                    for(int step=1;step<=8;step++)activeTransport.advanceOffscreen(ticket,com.huntersandgates.transport.service.TransportService.clock(server)+step);
                    helper.assertTrue(activeTransport.trip(ticket).status()==TransportState.Status.ARRIVED,"The same real ticket completes its explicit distant leg");
                    simulatedCycle[0]=cycle;
                    HunterCityTravel.advance(server,fixture.data,CityLifeService.state(server),simulatedCycle[0],8);
                    HunterEntity finalView=(HunterEntity)level.getEntity(viewId);helper.assertTrue(finalView!=null,"The native presence factory creates the same view at the arrived entrance for the actual final walk");
                    arrivalStart[0]=finalView.position();phase[0]=1;
                }else{
                    HunterCityTravel.advance(server,fixture.data,CityLifeService.state(server),simulatedCycle[0],8);
                    var current=CityLifeService.state(server).hunterJourney(profile.hunterId);
                    if(current.stage()!=CityLifeState.JourneyStage.ARRIVED)return;
                    HunterEntity finalView=(HunterEntity)level.getEntity(viewId);
                    helper.assertTrue(finalView!=null&&finalView.position().distanceToSqr(arrivalStart[0])>16
                            &&finalView.distanceToSqr(gate)<=9&&profile.presenceGroupId.equals(gate.getUUID()),
                            "The real native Hunter walks from the destination entrance to the assigned gate before arrival is acknowledged");
                    long now=level.getGameTime();helper.assertTrue(HunterCityTravel.deferGuildRaid(level,gate,fixture.data,now)
                            &&gate.getPersistentData().getLong("hs_live_npc_raid_started")==now
                            &&gate.getPersistentData().getLong("hs_live_npc_raid_due")==now+2_000
                            &&profile.operationalState==HunterOperationalState.RAIDING,
                            "Only real arrival releases the native combat timer with its original duration and native roster status");
                    finished[0]=true;cleanup.run();helper.succeed();
                }
            }catch(RuntimeException|Error failure){finished[0]=true;cleanup.run();throw failure;}
        });
        armed[0]=true;
        }finally{if(!armed[0])for(int i=setupCleanup.size()-1;i>=0;i--)setupCleanup.get(i).run();}
    }
    private static void pad(ServerLevel level,BlockPos center,int radius,List<ChunkPos> forced){
        for(int cx=(center.getX()-radius)>>4;cx<=(center.getX()+radius)>>4;cx++)for(int cz=(center.getZ()-radius)>>4;cz<=(center.getZ()+radius)>>4;cz++){
            var chunk=new ChunkPos(cx,cz);if(!forced.contains(chunk)){forced.add(chunk);level.setChunkForced(cx,cz,true);}
        }
        for(int x=center.getX()-radius;x<=center.getX()+radius;x++)for(int z=center.getZ()-radius;z<=center.getZ()+radius;z++){
            level.setBlock(new BlockPos(x,center.getY()-1,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
            for(int y=center.getY();y<=center.getY()+4;y++)level.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),2);
        }
    }
    private static HunterSocietySavedData loadNative(CompoundTag tag,ServerLevel level){
        try{var method=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);method.setAccessible(true);
            return (HunterSocietySavedData)method.invoke(null,tag,level.registryAccess());
        }catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
    }
}
