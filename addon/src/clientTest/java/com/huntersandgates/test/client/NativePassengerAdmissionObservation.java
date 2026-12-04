package com.huntersandgates.test.client;

import com.huntersandgates.transport.service.MtrNativeAdapter;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.core.data.VehicleRidingEntity;
import org.mtr.core.serializer.JsonReader;
import org.mtr.core.simulation.Simulator;
import org.mtr.core.tool.Utilities;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;

/** Bounded, read-only evidence at the real native send, guard and simulator boundaries. */
public final class NativePassengerAdmissionObservation {
    private static final int MAX_EVENTS=64,MAX_CONTENT=16384,MAX_RIDERS=64;
    private static final String KIND="native_passenger_admission_observation_v1";
    private static volatile Binding active;

    private static final class Binding {
        final MinecraftServer server;
        final ClientLevel level;
        final ClientPacketListener connection;
        final LocalPlayer player;
        final UUID passenger;
        final long vehicle,startedNanos=System.nanoTime();
        final ArrayDeque<Map<String,Object>> events=new ArrayDeque<>();
        final Map<String,Long> counts=new LinkedHashMap<>();
        volatile ServerLevel serverLevel;
        volatile Simulator simulator;
        long total,unavailable;
        Binding(Minecraft mc,long vehicle){
            server=mc.getSingleplayerServer();level=mc.level;connection=mc.getConnection();
            player=mc.player;passenger=player.getUUID();this.vehicle=vehicle;
        }
        boolean clientMatches(Minecraft mc){
            return server==mc.getSingleplayerServer()&&level==mc.level
                    &&connection==mc.getConnection()&&player==mc.player;
        }
        boolean serverMatches(ServerPlayer actual){
            return actual!=null&&actual.server==server&&passenger.equals(actual.getUUID())
                    &&server.getPlayerList().getPlayer(passenger)==actual
                    &&actual.serverLevel()==server.getLevel(level.dimension())
                    &&(serverLevel==null||serverLevel==actual.serverLevel());
        }
    }

    private NativePassengerAdmissionObservation() {}

    /** Call on the client thread after selecting the actual native vehicle for this leg. */
    public static synchronized void begin(long vehicleId){
        var mc=Minecraft.getInstance();
        if(vehicleId==0||mc.level==null||mc.player==null||mc.getConnection()==null||mc.getSingleplayerServer()==null){
            active=null;return;
        }
        if(active!=null&&active.vehicle==vehicleId&&active.clientMatches(mc))return;
        active=new Binding(mc,vehicleId);
    }

    public static synchronized void end(){active=null;}

    /** A detached immutable receipt; it contains no player identity or raw packet content. */
    public static synchronized Map<String,Object> snapshot(){
        var binding=active;
        if(binding==null||!binding.clientMatches(Minecraft.getInstance())){
            active=null;return Map.of("kind",KIND,"active",false,"events",List.of());
        }
        var result=new LinkedHashMap<String,Object>();
        result.put("kind",KIND);result.put("active",true);
        result.put("vehicle_id",Long.toString(binding.vehicle));result.put("event_limit",MAX_EVENTS);
        result.put("events_total",binding.total);result.put("events_dropped",Math.max(0,binding.total-MAX_EVENTS));
        result.put("unavailable_samples",binding.unavailable);
        result.put("counts",Collections.unmodifiableMap(new LinkedHashMap<>(binding.counts)));
        result.put("events",List.copyOf(binding.events));
        return Collections.unmodifiableMap(result);
    }

    public static void clientSend(String stage,long siding,long vehicle,int car,double x,double y,double z,
            long updateDueMillis,boolean dismount){
        var binding=active;if(binding==null)return;
        try{
            var mc=Minecraft.getInstance();if(!binding.clientMatches(mc))return;
            var event=packet(siding,vehicle,car,x,y,z,!dismount);
            event.put("client_level_tick",binding.level.getGameTime());event.put("client_player_tick",binding.player.tickCount);
            event.put("native_update_due_millis",updateDueMillis);event.put("dismount",dismount);
            append(binding,stage,event);
        }catch(RuntimeException|LinkageError unavailable){unavailable(binding);}
    }

    public static void guardReceived(ServerPlayer player,String content){
        var binding=active;if(binding==null)return;
        try{
            if(!binding.serverMatches(player))return;
            binding.serverLevel=player.serverLevel();
            binding.simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElse(null);
            var event=payload(binding,content);serverEvidence(binding,event);
            append(binding,"guard_received",event);
        }catch(RuntimeException|LinkageError unavailable){unavailable(binding);}
    }

    public static void guardReturned(ServerPlayer player,String content,boolean allowed){
        var binding=active;if(binding==null)return;
        try{
            if(!binding.serverMatches(player))return;
            var event=payload(binding,content);event.put("allowed",allowed);serverEvidence(binding,event);
            append(binding,"guard_return",event);
        }catch(RuntimeException|LinkageError unavailable){unavailable(binding);}
    }

    /** Called before the production rejection cleanup; the guard still owns its complete decision. */
    public static void guardRejected(ServerPlayer player,long vehicle,String reason){
        var binding=active;if(binding==null)return;
        try{
            if(!binding.serverMatches(player))return;
            var event=new LinkedHashMap<String,Object>();event.put("vehicle_id",Long.toString(vehicle));
            event.put("reason",reason==null?"":reason.substring(0,Math.min(240,reason.length())));
            serverEvidence(binding,event);append(binding,"guard_reject",event);
        }catch(RuntimeException|LinkageError unavailable){unavailable(binding);}
    }

    public static void nativeApply(String stage,Simulator simulator,long siding,long vehicle,
            ObjectArrayList<VehicleRidingEntity> riders,boolean returnedUpdate){
        var binding=active;if(binding==null||binding.simulator!=simulator)return;
        try{
            if(riders==null||riders.size()>MAX_RIDERS)return;
            for(var rider:riders)if(binding.passenger.equals(rider.uuid)){
                var event=packet(siding,vehicle,rider.getRidingCar(),rider.getX(),rider.getY(),rider.getZ(),rider.isOnVehicle());
                event.put("rider_count",riders.size());
                if("native_apply_return".equals(stage))event.put("returned_update",returnedUpdate);
                var actualSiding=simulator.sidingIdMap.get(siding);boolean[] found={false};
                if(actualSiding!=null)actualSiding.iterateVehicles(actual->{if(actual.getId()==vehicle)found[0]=true;});
                event.put("siding_present",actualSiding!=null);event.put("vehicle_present",found[0]);
                event.put("packet_vehicle_riding",simulator.isRiding(binding.passenger,vehicle));
                serverEvidence(binding,event);append(binding,stage,event);return;
            }
        }catch(RuntimeException|LinkageError unavailable){unavailable(binding);}
    }

    private static Map<String,Object> payload(Binding binding,String content){
        var event=new LinkedHashMap<String,Object>();
        if(content==null||content.length()>MAX_CONTENT){event.put("payload_readable",false);return event;}
        try{
            var json=Utilities.parseJson(content);
            event.put("siding_id",Long.toString(json.get("sidingId").getAsLong()));
            event.put("vehicle_id",Long.toString(json.get("vehicleId").getAsLong()));
            var riders=json.getAsJsonArray("ridingEntities");
            event.put("rider_count",riders==null?0:riders.size());event.put("payload_readable",true);
            if(riders!=null&&riders.size()==1){
                var rider=new VehicleRidingEntity(new JsonReader(riders.get(0).getAsJsonObject()));
                event.put("matching_passenger",binding.passenger.equals(rider.uuid));
                event.put("on_vehicle",rider.isOnVehicle());event.put("riding_car",rider.getRidingCar());
            }
        }catch(RuntimeException malformed){event.put("payload_readable",false);}
        return event;
    }

    private static Map<String,Object> packet(long siding,long vehicle,long car,double x,double y,double z,boolean onVehicle){
        var event=new LinkedHashMap<String,Object>();
        event.put("siding_id",Long.toString(siding));event.put("vehicle_id",Long.toString(vehicle));
        event.put("riding_car",car);event.put("on_vehicle",onVehicle);
        if(Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z))event.put("local_position",List.of(x,y,z));
        else event.put("finite_position",false);
        return event;
    }

    private static void serverEvidence(Binding binding,Map<String,Object> event){
        if(binding.serverLevel!=null)event.put("server_level_tick",binding.serverLevel.getGameTime());
        if(binding.simulator!=null)event.put("leg_vehicle_riding",binding.simulator.isRiding(binding.passenger,binding.vehicle));
    }

    private static synchronized void append(Binding binding,String stage,Map<String,Object> event){
        if(active!=binding)return;
        event.put("stage",stage);event.put("sequence",++binding.total);
        event.put("elapsed_millis",(System.nanoTime()-binding.startedNanos)/1_000_000);
        if(event.containsKey("vehicle_id"))event.put("matches_leg_vehicle",Long.toString(binding.vehicle).equals(event.get("vehicle_id")));
        binding.counts.merge(stage,1L,Long::sum);
        if(binding.events.size()==MAX_EVENTS)binding.events.removeFirst();
        binding.events.addLast(Collections.unmodifiableMap(new LinkedHashMap<>(event)));
    }

    private static synchronized void unavailable(Binding binding){if(active==binding)binding.unavailable++;}
}
