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
            gate.discard();observer.close();fixture.data.allHunterProfiles().remove(profile);guilds.deleteGuild(guild.id);guilds.markDirty();
            for(ChunkPos chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);fixture.close();
        };
        helper.onEachTick(()->{
            if(finished[0])return;
            try{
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
                    var rematerializationObservation=RematerializationObservation.create();
                    boolean rematerializationValid=RematerializationObservation.test(rematerializationObservation,1,rematerialized!=null)
                            &&RematerializationObservation.test(rematerializationObservation,2,rematerialized!=original)
                            &&RematerializationObservation.test(rematerializationObservation,4,rematerialized.getVehicle()==bus)
                            &&RematerializationObservation.test(rematerializationObservation,8,HunterPresenceManager.profileFor(fixture.data,rematerialized)==profile)
                            &&RematerializationObservation.test(rematerializationObservation,16,RematerializationObservation.wallet(rematerializationObservation,profile.marketGold)==980);
                    helper.assertTrue(rematerializationValid,RematerializationObservation.message(rematerializationObservation,rematerializationValid,
                            "Rematerialization reuses the exact saved UUID, profile and native wallet without a duplicate fare or Hunter"));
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
    /** Failure-only scalar witness of the five original lazy assertion operands. No native references or queries. */
    private static final class RematerializationObservation {
        private int evaluatedMask,trueMask;
        private long walletValue;
        private boolean walletObserved,observerError,emitted;

        private static RematerializationObservation create(){
            try{return new RematerializationObservation();}catch(Throwable ignored){return null;}
        }
        private static boolean test(RematerializationObservation observation,int bit,boolean original){
            try{if(observation!=null){observation.evaluatedMask|=bit;if(original)observation.trueMask|=bit;}}
            catch(Throwable ignored){error(observation);}
            return original;
        }
        private static int wallet(RematerializationObservation observation,int original){
            rememberWallet(observation,original);return original;
        }
        private static long wallet(RematerializationObservation observation,long original){
            rememberWallet(observation,original);return original;
        }
        private static void rememberWallet(RematerializationObservation observation,long original){
            try{if(observation!=null){observation.walletValue=original;observation.walletObserved=true;}}
            catch(Throwable ignored){error(observation);}
        }
        private static void error(RematerializationObservation observation){
            try{if(observation!=null)observation.observerError=true;}catch(Throwable ignored){}
        }
        private static String message(RematerializationObservation observation,boolean valid,String original){
            if(valid)return original;
            try{
                if(observation!=null){if(observation.emitted)return original;observation.emitted=true;}
                String state=observation==null?"unavailable":observation.observerError?"partial":"captured";
                String evaluated=observation==null?"null":"\""+Integer.toString(observation.evaluatedMask)+"\"";
                String passed=observation==null?"null":"\""+Integer.toString(observation.trueMask)+"\"";
                boolean walletObserved=observation!=null&&observation.walletObserved;
                String wallet=walletObserved?"\""+Long.toString(observation.walletValue)+"\"":"null";
                String pretty="{\n"
                        +"  \"schema\": \"1\",\n"
                        +"  \"kind\": \"native_hunter_rematerialization_original_operands\",\n"
                        +"  \"state\": \""+state+"\",\n"
                        +"  \"guard_result\": false,\n"
                        +"  \"evaluated_mask\": "+evaluated+",\n"
                        +"  \"true_mask\": "+passed+",\n"
                        +"  \"wallet_observed\": "+walletObserved+",\n"
                        +"  \"wallet_value\": "+wallet+",\n"
                        +"  \"observer_error\": "+(observation!=null&&observation.observerError)+"\n"
                        +"}\n";
                int widest=0;for(String line:pretty.split("\n",-1))widest=Math.max(widest,line.length());
                if(pretty.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>2048||widest>512)
                    pretty="{\n  \"schema\": \"1\",\n  \"kind\": \"native_hunter_rematerialization_original_operands\",\n  \"state\": \"refused\",\n  \"reason\": \"complete_component_bound\"\n}\n";
                try{
                    var cwd=java.nio.file.Path.of("").toAbsolutePath().normalize();
                    String profile=switch(cwd.getFileName().toString()){
                        case "gametest-world" -> "full";
                        case "gametest-without-society" -> "without-society";
                        default -> null;
                    };
                    if(profile!=null){
                        var directory=cwd.getParent().resolve("modern-native-evidence");
                        java.nio.file.Files.createDirectories(directory);
                        java.nio.file.Files.writeString(directory.resolve(profile+"-hunter-rematerialization-observation.json"),pretty,
                                java.nio.charset.StandardCharsets.UTF_8,java.nio.file.StandardOpenOption.CREATE_NEW,java.nio.file.StandardOpenOption.WRITE);
                    }
                }catch(Throwable ignored){}
                try{System.out.println("HG_NATIVE_HUNTER_REMATERIALIZATION "+pretty.replace("\n",""));}catch(Throwable ignored){}
            }catch(Throwable ignored){}
            return original;
        }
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
