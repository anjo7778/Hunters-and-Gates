package com.huntersandgates.test.client;

import com.huntersandgates.transport.service.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.core.data.VehicleRidingEntity;
import org.mtr.core.serializer.JsonReader;
import org.mtr.core.tool.Utilities;

/** Observation and finite diagnostic policy only. No native riding field,
 * scheduler, packet, clock, door or fleet mutation is provided here. */
public final class NativeBoardingComponentDiagnostic {
    public static final boolean ENABLED=Boolean.getBoolean("huntersgates.nativeBoardingComponent");
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static final int MAX_EVENTS=192;
    private static final AtomicLong SEQUENCE=new AtomicLong();
    private static final AtomicLong ARMED_AFTER=new AtomicLong(),SENT_AFTER=new AtomicLong(),ALLOWED_AFTER=new AtomicLong();
    private static final AtomicLong MOVE_CALLS=new AtomicLong();
    private static final ArrayDeque<Map<String,Object>> EVENTS=new ArrayDeque<>();
    private static final LinkedHashMap<Long,NativeIdentity> IDENTITIES=new LinkedHashMap<>();
    private static boolean identityHistoryTruncated;
    private static final ThreadLocal<Map<String,Object>> MOVE=new ThreadLocal<>();
    private static final ThreadLocal<Long> MOUNT=new ThreadLocal<>();
    private static volatile Binding binding;
    private static volatile NativeIdentity selectedIdentity;
    private static volatile Map<String,Object> setup=Map.of(),before=Map.of(),after=Map.of(),cleanup=Map.of();
    private static volatile Map<String,Object> setupProgress=Map.of();
    private static volatile Map<String,Object> armWitness=Map.of(),packetWitness=Map.of(),guardWitness=Map.of();
    private static volatile String outcome="pending";
    private static long holdStarted,holdSequence;
    private static CompletableFuture<Map<String,Object>> beforeServer;
    private NativeBoardingComponentDiagnostic() {}
    private record Binding(UUID player,UUID ticket,long vehicle,long paid,long wallet,String origin,String destination) {}
    private static final class NativeIdentity {Map<String,Object> mount=Map.of(),firstPacket=Map.of();long packets;}
    private static synchronized NativeIdentity identity(long vehicle){
        if(!IDENTITIES.containsKey(vehicle)){
            if(IDENTITIES.size()==32){IDENTITIES.remove(IDENTITIES.keySet().iterator().next());identityHistoryTruncated=true;}
            IDENTITIES.put(vehicle,new NativeIdentity());
        }
        return IDENTITIES.get(vehicle);
    }
    public static void setup(Map<String,Object> value){setup=Map.copyOf(value);record("setup",value);}
    public static void setupProgress(Map<String,Object> value){if(ENABLED)setupProgress=Map.copyOf(value);}
    public static void cleanup(Map<String,Object> value){cleanup=Map.copyOf(value);record("cleanup",value);}
    static void bind(ServerPlayer player,UUID ticket,long vehicle,long paid,long wallet,String origin,String destination){
        if(!ENABLED)return;
        if(binding!=null)throw new IllegalStateException("Component diagnostic cannot replace its paid binding");
        synchronized(NativeBoardingComponentDiagnostic.class){selectedIdentity=identity(vehicle);binding=new Binding(player.getUUID(),ticket,vehicle,paid,wallet,origin,destination);}
        record("paid_binding",Map.of("player",player.getUUID().toString(),"ticket",ticket.toString(),"vehicle",Long.toString(vehicle),
                "paid",paid,"wallet_after",wallet,"origin",origin,"destination",destination));
    }
    public static void mountBefore(){if(ENABLED)MOUNT.set(NativeClientBoardingProbe.read().vehicle());}
    public static void mountAfter(){
        if(!ENABLED)return;var old=MOUNT.get();MOUNT.remove();var rider=NativeClientBoardingProbe.read();
        if(old!=null&&old==0&&rider.vehicle()!=0){var fields=new LinkedHashMap<>(NativeClientBoardingProbe.facts(rider));fields.put("previous_vehicle","0");
            var event=record("original_mount",fields);var identity=identity(rider.vehicle());if(identity.mount.isEmpty())identity.mount=event;}
    }
    public static void moveBefore(long elapsed,long vehicle,int car){
        MOVE.remove();if(!ENABLED||binding==null||vehicle!=binding.vehicle)return;
        var rider=NativeClientBoardingProbe.read();if(rider.vehicle()!=vehicle||rider.car()!=car)return;
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        var fields=new LinkedHashMap<String,Object>();fields.put("vehicle",Long.toString(vehicle));fields.put("car",car);
        fields.put("elapsed_millis",elapsed);fields.put("requested_strafe",mc.player.xxa);fields.put("requested_forward",mc.player.zza);
        fields.put("scheduled_before",rider.scheduledAtMillis());fields.put("local_before",List.of(rider.local().x(),rider.local().y(),rider.local().z()));MOVE.set(fields);
    }
    public static void moveAfter(){
        var fields=MOVE.get();MOVE.remove();if(fields==null)return;var rider=NativeClientBoardingProbe.read();
        fields.put("vehicle_after",Long.toString(rider.vehicle()));fields.put("car_after",rider.car());fields.put("scheduled_after",rider.scheduledAtMillis());
        fields.put("local_after",List.of(rider.local().x(),rider.local().y(),rider.local().z()));long call=MOVE_CALLS.incrementAndGet();fields.put("native_move_call",call);
        boolean armed=!before.isEmpty()&&((Number)fields.get("scheduled_before")).longValue()==0&&rider.scheduledAtMillis()>0
                &&fields.get("vehicle").equals(Long.toString(rider.vehicle()))&&((Number)fields.get("car")).intValue()==rider.car()
                &&(Math.abs(((Number)fields.get("requested_strafe")).doubleValue())>.5||Math.abs(((Number)fields.get("requested_forward")).doubleValue())>.5);
        // Keep every finite before-control frame and each timer transition;
        // stable later frames are sampled without changing native movement.
        boolean retain=call<=64||before.isEmpty()&&holdStarted!=0||armed||call%60==0
                ||((Number)fields.get("scheduled_before")).longValue()!=rider.scheduledAtMillis()
                ||!fields.get("vehicle").equals(fields.get("vehicle_after"));
        var event=retain?record("original_move",fields):Map.<String,Object>of();
        if(armed){
            if(ARMED_AFTER.incrementAndGet()==1)armWitness=event;
        }
    }
    /** Called only after the original RegistryClient.sendPacketToServer call returned. */
    public static void packetSent(boolean dismount){
        if(!ENABLED)return;var rider=NativeClientBoardingProbe.read();if(rider.vehicle()==0)return;
        var fields=new LinkedHashMap<>(NativeClientBoardingProbe.facts(rider));fields.put("dismount",dismount);var event=record("original_packet_sent",fields);
        if(!dismount){var identity=identity(rider.vehicle());identity.packets++;if(identity.firstPacket.isEmpty())identity.firstPacket=event;}
        if(binding!=null&&rider.vehicle()==binding.vehicle&&!before.isEmpty()&&!dismount&&SENT_AFTER.incrementAndGet()==1)packetWitness=event;
    }
    /** RETURN observation never changes the original guard result. */
    public static void guardResult(ServerPlayer player,String content,boolean allowed){
        var b=binding;if(!ENABLED||b==null||!player.getUUID().equals(b.player))return;
        try{
            var json=Utilities.parseJson(content);if(json.get("vehicleId").getAsLong()!=b.vehicle)return;
            var entries=json.getAsJsonArray("ridingEntities");if(entries==null||entries.size()!=1)return;
            var rider=new VehicleRidingEntity(new JsonReader(entries.get(0).getAsJsonObject()));if(!rider.isOnVehicle())return;
            var trip=TransportService.trip(player.server,b.ticket);
            var event=record("original_guard_return",Map.of("player",player.getUUID().toString(),"submitted_player",rider.uuid.toString(),
                    "vehicle",Long.toString(b.vehicle),"allowed",allowed,"ticket_present",trip!=null,
                    "materialized",trip!=null&&trip.materialized(),"ticket_vehicle",trip==null||trip.vehicle()==null?"":trip.vehicle().toString(),
                    "ticket",b.ticket.toString(),"ticket_route",trip==null?"":trip.currentRoute(),"paid",trip==null?0:trip.paid()));
            if(!before.isEmpty()&&allowed&&trip!=null&&trip.materialized()&&rider.uuid.equals(b.player)&&ALLOWED_AFTER.incrementAndGet()==1)guardWitness=event;
        }catch(RuntimeException error){record("observer_error",Map.of("where","guard_return","type",error.getClass().getName()));}
    }

    /** Hold only the original fixture's movement keys. If a genuine unarmed
     * native mount is absent, fail explicitly as not reproduced; never clear
     * a native timer or rider to manufacture the baseline. */
    static boolean holdOriginalStopPolicy(){
        if(!ENABLED)return false;if(!before.isEmpty())return false;
        var b=binding;if(b==null)throw new IllegalStateException("Component diagnostic has no paid binding");
        var mc=Minecraft.getInstance();var rider=NativeClientBoardingProbe.read();long now=System.nanoTime();
        if(holdStarted==0){holdStarted=now;holdSequence=SEQUENCE.get();}
        if(rider.vehicle()!=b.vehicle||rider.scheduledAtMillis()!=0)return notReproduced("The original client mount is absent or already has a native movement update scheduled");
        List<Map<String,Object>> events=events();
        var identity=selectedIdentity;
        if(identity==null||identityHistoryTruncated)return notReproduced("The bounded native identity history is incomplete");
        long mount=identity.mount.isEmpty()?-1:((Number)identity.mount.get("sequence")).longValue();
        if(mount<0)return notReproduced("No actual zero-to-selected original mount was observed");
        if(identity.packets!=0)return notReproduced("Original native code already sent a boarding update before the zero-input control");
        long zeroMoves=events.stream().filter(e->((Number)e.get("sequence")).longValue()>holdSequence&&e.get("kind").equals("original_move")
                &&((Number)e.get("elapsed_millis")).longValue()>0&&Math.abs(((Number)e.get("requested_strafe")).doubleValue())<=.5
                &&Math.abs(((Number)e.get("requested_forward")).doubleValue())<=.5
                &&((Number)e.get("scheduled_before")).longValue()==0&&((Number)e.get("scheduled_after")).longValue()==0
                &&e.get("vehicle").equals(e.get("vehicle_after"))).count();
        if(zeroMoves>=2&&beforeServer==null){
            var server=mc.getSingleplayerServer();if(server==null)return notReproduced("Integrated server unavailable");
            beforeServer=server.submit(()->{
                var p=server.getPlayerList().getPlayer(b.player);if(p==null)throw new IllegalStateException("Bound passenger went offline");
                var trip=TransportService.trip(server,b.ticket);var simulator=MtrNativeAdapter.simulator(p.serverLevel()).orElseThrow();
                return Map.<String,Object>of("native_riding",simulator.isRiding(b.player,b.vehicle),"materialized",trip!=null&&trip.materialized(),
                        "ticket_present",trip!=null,"ticket_status",trip==null?"missing":trip.status().name(),"world_tick",p.serverLevel().getGameTime(),"native_millis",simulator.getCurrentMillis());
            });
        }
        if(beforeServer!=null&&beforeServer.isDone()){
            var server=beforeServer.join();if(!Boolean.TRUE.equals(server.get("ticket_present"))||Boolean.TRUE.equals(server.get("native_riding"))||Boolean.TRUE.equals(server.get("materialized")))
                return notReproduced("The original authoritative boarding predicate was already satisfied or its paid ticket disappeared");
            before=Map.of("original_authoritative_boarding",false,"real_zero_input_move_calls",zeroMoves,"native_timer",0,
                    "original_boarding_packets",identity.packets,"actual_mount_sequence",mount,"actual_mount_event",identity.mount,"hold_start_sequence",holdSequence,"server",server,
                    "scope","Actual original renderer mount and zero-input native movement calls; no manufactured rider/timer/packet state");
            outcome="before_mechanism_observed";record("before_control",before);return false;
        }
        if(now-holdStarted>2_000_000_000L)return notReproduced("Two actual unarmed zero-input movement frames were not observed inside the diagnostic control window");
        return true;
    }
    private static boolean notReproduced(String reason){outcome="not_reproduced";record("not_reproduced",Map.of("reason",reason));throw new IllegalStateException("NATIVE_BOARDING_COMPONENT_NOT_REPRODUCED: "+reason);}

    static void verifyAfter(ServerPlayer player){
        var b=binding;if(b==null||before.isEmpty())throw new IllegalStateException("No authenticated before-control witness");
        var trip=TransportService.trip(player.server,b.ticket);var simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElseThrow();
        boolean riding=simulator.isRiding(player.getUUID(),b.vehicle);
        long armed=ARMED_AFTER.get(),sent=SENT_AFTER.get(),admitted=ALLOWED_AFTER.get();
        if(armed<1||sent<1||admitted<1||trip==null||!trip.materialized()||!riding||!PrivateAirService.recordId(player.serverLevel(),b.vehicle).equals(trip.vehicle())
                ||trip.paid()!=b.paid||!trip.origin().equals(b.origin)||!trip.destination().equals(b.destination)||PlayerGuildFunds.balance(player)!=b.wallet)
            throw new IllegalStateException("Ordinary input did not prove native scheduling, original packet/admission and exact paid authoritative boarding");
        var verified=new LinkedHashMap<String,Object>();verified.put("original_native_input_arms",armed);verified.put("original_boarding_packets",sent);
        verified.put("original_allowed_materialized_guard_returns",admitted);verified.put("native_riding",riding);verified.put("materialized",trip.materialized());
        verified.put("ticket",b.ticket.toString());verified.put("vehicle",Long.toString(b.vehicle));verified.put("paid",trip.paid());verified.put("wallet_after",PlayerGuildFunds.balance(player));
        verified.put("native_arm_event",armWitness);verified.put("native_packet_event",packetWitness);verified.put("native_guard_event",guardWitness);after=Map.copyOf(verified);
        outcome="mechanism_reproduced_and_boarding_confirmed";record("after_control",after);
    }
    public static synchronized List<Map<String,Object>> events(){return List.copyOf(EVENTS);}
    public static synchronized Map<String,Object> snapshot(){
        var value=new LinkedHashMap<String,Object>();value.put("schema",1);value.put("diagnostic_only",true);value.put("outcome",outcome);
        value.put("setup",setup);value.put("before",before);value.put("after",after);value.put("cleanup",cleanup);value.put("events",List.copyOf(EVENTS));
        value.put("setup_progress",setupProgress);
        value.put("event_limit",MAX_EVENTS);value.put("event_total",SEQUENCE.get());
        value.put("native_move_calls",MOVE_CALLS.get());value.put("identity_history_truncated",identityHistoryTruncated);
        value.put("scope","One native charter boarding component; no flight, arrival, generation-order, owned-aircraft or reopen acceptance");return Map.copyOf(value);
    }
    private static synchronized Map<String,Object> record(String kind,Map<String,Object> fields){
        if(!ENABLED)return Map.of();var event=new LinkedHashMap<>(fields);event.put("kind",kind);event.put("sequence",SEQUENCE.incrementAndGet());
        event.put("recorded_at",java.time.Instant.now().toString());if(EVENTS.size()==MAX_EVENTS)EVENTS.removeFirst();EVENTS.addLast(Map.copyOf(event));
        LOG.info("HG_NATIVE_BOARDING_COMPONENT {}",new com.google.gson.Gson().toJson(event));return Map.copyOf(event);
    }
}
