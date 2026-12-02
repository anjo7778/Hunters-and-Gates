package com.huntersandgates.test.client;

import com.huntersandgates.transport.service.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.mtr.client.MinecraftClientData;
import org.mtr.client.VehicleRidingMovement;

/** Optional fault injection in the disposable coastal fixture only. It never changes a native clock or position. */
final class NativeClockPauseProbe {
    private static final long PAUSE_MILLIS=24_000;
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private final Minecraft mc;
    private final UUID ticket;
    private final long vehicle;
    private final CompletableFuture<ServerReading> after;
    private final List<Map<String,Object>> observations=new ArrayList<>();
    private final Consumer<RenderLevelStageEvent> rendered;
    private volatile ServerReading before;
    private long frames,lastObservation;
    private double maxHeadSeparation,maxPassengerSeparation;
    private Map<String,Object> receipt=Map.of();

    NativeClockPauseProbe(Minecraft mc,UUID ticket,long vehicle){
        this.mc=mc;this.ticket=ticket;this.vehicle=vehicle;
        require(mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null,"Pause probe requires its actual integrated world");
        var identity=mc.player.getUUID();var server=mc.getSingleplayerServer();
        rendered=event->{if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)frames++;};
        NeoForge.EVENT_BUS.addListener(rendered);
        after=server.submit(()->{
            var player=server.getPlayerList().getPlayer(identity);require(player!=null,"Pause probe lost its original passenger");
            before=read(player);
            LOG.info("HG_NATIVE_CLOCK_PAUSE_BEGIN ticket={} vehicle={} native_millis={} server_tick={} requested_wall_millis={}",ticket,vehicle,before.nativeMillis,before.tick,PAUSE_MILLIS);
            try{Thread.sleep(PAUSE_MILLIS);}catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw new IllegalStateException("Native pause probe interrupted",interrupted);}
            var end=read(player);
            require(end.tick==before.tick&&end.nativeMillis==before.nativeMillis&&end.head.equals(before.head),"The blocked server's original native vehicle or clock advanced");
            LOG.info("HG_NATIVE_CLOCK_PAUSE_END ticket={} vehicle={} native_millis={} server_tick={} observed_wall_millis={}",ticket,vehicle,end.nativeMillis,end.tick,(end.wallNanos-before.wallNanos)/1_000_000);
            return end;
        });
    }
    boolean complete(){
        try{
            if(!after.isDone()){
                var start=before;if(start==null)return false;
                require(mc.player!=null&&mc.level!=null&&VehicleRidingMovement.isRiding(vehicle),"The paused passenger lost the original native vehicle");
                var nativeVehicle=MinecraftClientData.getInstance().vehicles.stream().filter(v->v.getId()==vehicle).findFirst().orElseThrow();
                var head=nativeVehicle.getHeadPositionAndTiltAngle().position();var point=new Vec3(head.x(),head.y(),head.z());
                var clock=NativeTransportClientClock.snapshot();
                require(clock.session()!=null,"The actual renderer never received the modern native clock");
                require(clock.nativeMillis()<=start.nativeMillis&&clock.renderedMillis()<=start.nativeMillis+NativeTransportClock.QUANTUM_MILLIS,"Native renderer predicted beyond one completed server quantum during the pause");
                maxHeadSeparation=Math.max(maxHeadSeparation,point.distanceTo(start.head));
                maxPassengerSeparation=Math.max(maxPassengerSeparation,mc.player.position().distanceTo(start.head));
                require(maxHeadSeparation<=start.allowance&&maxPassengerSeparation<=start.allowance,"Native passenger or rendered vessel diverged from the paused actual vessel");
                long now=System.nanoTime();
                if(observations.isEmpty()||now-lastObservation>=1_000_000_000L){
                    lastObservation=now;
                    observations.add(Map.of("wall_elapsed_millis",(now-start.wallNanos)/1_000_000,"world_frames",frames,
                            "client_native_millis",clock.nativeMillis(),"rendered_native_millis",clock.renderedMillis(),
                            "client_native_head",point(point),"client_position",point(mc.player.position()),"native_vehicle",Long.toString(vehicle)));
                }
                return false;
            }
            var end=after.join();var start=before;
            long elapsed=(end.wallNanos-start.wallNanos)/1_000_000;
            require(elapsed>=PAUSE_MILLIS&&frames>=30&&observations.size()>=2,"The optional pause did not observe actual ongoing native rendering");
            Map<String,Object> facts=new LinkedHashMap<>();facts.put("kind","controlled_integrated_server_pause_v1");
            facts.put("requested_wall_millis",PAUSE_MILLIS);facts.put("observed_wall_millis",elapsed);facts.put("world_frames",frames);
            facts.put("ticket",ticket.toString());facts.put("native_vehicle",Long.toString(vehicle));facts.put("server_tick_before",start.tick);facts.put("server_tick_after",end.tick);
            facts.put("native_millis_before",start.nativeMillis);facts.put("native_millis_after",end.nativeMillis);facts.put("native_head_before",point(start.head));facts.put("native_head_after",point(end.head));
            facts.put("server_position_before",point(start.passenger));facts.put("server_position_after",point(end.passenger));facts.put("allowed_distance",start.allowance);
            facts.put("maximum_client_head_separation",maxHeadSeparation);facts.put("maximum_client_passenger_separation",maxPassengerSeparation);facts.put("observations",List.copyOf(observations));
            receipt=Map.copyOf(facts);NeoForge.EVENT_BUS.unregister(rendered);
            LOG.info("HG_NATIVE_CLOCK_PAUSE_PROOF {}",new com.google.gson.Gson().toJson(receipt));return true;
        }catch(Throwable failure){NeoForge.EVENT_BUS.unregister(rendered);throw failure;}
    }
    Map<String,Object> receipt(){return receipt;}
    private ServerReading read(ServerPlayer player){
        var simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElseThrow();
        var trip=TransportService.trip(player.server,ticket);
        require(trip!=null&&!trip.terminal()&&trip.materialized()&&trip.vehicle().equals(PrivateAirService.recordId(player.serverLevel(),vehicle))
                &&simulator.isRiding(player.getUUID(),vehicle),"The paused original passenger's paid native ticket changed");
        var nativeVehicle=MtrJourneyServer.fleet(simulator,RailInfrastructureServer.planFor(player.serverLevel()).orElseThrow()).get(vehicle);
        require(nativeVehicle!=null,"The paused original native fleet disappeared");var head=nativeVehicle.getHeadPositionAndTiltAngle().position();
        return new ServerReading(player.serverLevel().getGameTime(),simulator.getCurrentMillis(),System.nanoTime(),new Vec3(head.x(),head.y(),head.z()),player.position(),Math.max(48,nativeVehicle.vehicleExtraData.getTotalVehicleLength()+32));
    }
    private record ServerReading(long tick,long nativeMillis,long wallNanos,Vec3 head,Vec3 passenger,double allowance){}
    private static List<Double> point(Vec3 p){return List.of(p.x,p.y,p.z);}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
