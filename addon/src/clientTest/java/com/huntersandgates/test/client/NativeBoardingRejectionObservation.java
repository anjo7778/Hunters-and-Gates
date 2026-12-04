package com.huntersandgates.test.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.service.mixin.MtrMainAccessor;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.mtr.client.CustomResourceLoader;
import org.mtr.client.MinecraftClientData;
import org.mtr.client.VehicleRidingMovement;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.render.PositionAndRotation;
import org.mtr.render.RenderVehicleHelper;

/** One actual unpaid re-entry after the first completed native train journey.
 * Hooks only observe their original call; walking alone requests the native mount. */
public final class NativeBoardingRejectionObservation {
    public static final String RECEIPT = "unpaid_native_reentry";
    private static final int MAX_ROWS = 48, MAX_BYTES = 65_536;
    private static final Gson JSON = new GsonBuilder().serializeNulls().create();
    private static final Set<String> KINDS = Set.of(
            "client_ready", "native_mount", "native_update", "native_packet", "admission",
            "server_reject", "server_payload", "client_dispatch", "client_leave",
            "native_stop", "replay_clear", "position_correction", "client_position",
            "server_ack", "mount_blocked", "can_mount_denied", "exit_called");
    private static final ThreadLocal<Boolean> PACKET = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> GUARD = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> DISPATCH = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Long> CAN_MOUNT = ThreadLocal.withInitial(() -> 0L);
    private static final ThreadLocal<Boolean> BLOCKED_THIS_CALL = ThreadLocal.withInitial(() -> false);
    private static volatile Scope active;

    private NativeBoardingRejectionObservation() {}

    private static final class Scope {
        final ServerPlayer owner;
        final UUID ownerId;
        final org.mtr.core.data.Vehicle body;
        final UUID ticket;
        final Trip original;
        final Set<UUID> playerTickets;
        final long vehicle, siding, platform, wallet, serverTick, started = System.nanoTime();
        final String dimension, source = System.getenv().getOrDefault("GITHUB_SHA", "local");
        final Vec3 position;
        final boolean noGravity, noPhysics;
        final Map<String,Long> counts = new LinkedHashMap<>();
        final Map<String,Map<String,Object>> first = new LinkedHashMap<>(), last = new LinkedHashMap<>();
        final ArrayDeque<Map<String,Object>> rows = new ArrayDeque<>();
        Connection connection;
        String clockSession;
        long sequence, dropped, errors;
        boolean walking, serverVerified, complete;

        Scope(ServerPlayer p, Trip trip, org.mtr.core.data.Vehicle body, long platform, Set<UUID> tickets) {
            owner=p;ownerId=p.getUUID();this.body=body;ticket=trip.id();original=trip;
            vehicle=body.getId();siding=body.vehicleExtraData.getSidingId();this.platform=platform;
            playerTickets=Set.copyOf(tickets);wallet=PlayerGuildFunds.balance(p);serverTick=p.serverLevel().getGameTime();
            dimension=p.serverLevel().dimension().location().toString();position=p.position();
            noGravity=p.isNoGravity();noPhysics=p.noPhysics;
            for(String kind:KINDS)counts.put(kind,0L);
        }
    }

    public static void begin(ServerPlayer player, UUID ticket, long body, long platform) {
        require(active==null,"The native unpaid re-entry control may run only once at a time");
        var state=TransportService.state(player.server);
        var original=state.trip(ticket);
        require(original!=null&&original.status()==Status.ARRIVED
                &&original.actor().equals(new Actor(ActorKind.PLAYER,player.getUUID())),
                "Unpaid re-entry requires the original completed player ticket");
        require(activeTrips(state,player.getUUID())==0,"Unpaid re-entry cannot borrow another active ticket");
        var simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElseThrow();
        var vehicle=MtrJourneyServer.fleet(simulator,RailInfrastructureServer.planFor(player.serverLevel()).orElseThrow()).get(body);
        require(vehicle!=null&&vehicle.vehicleExtraData.getThisPlatformId()==platform
                &&vehicle.vehicleExtraData.getDoorMultiplier()>0&&!vehicle.isMoving(),
                "The original arrival doorway closed before the unpaid re-entry control");
        require(!MtrMainAccessor.huntersgates$ridingPlayers().containsKey(player.getUUID())
                &&!simulator.isRiding(player.getUUID(),body),"Original paid alighting must precede unpaid re-entry");
        active=new Scope(player,original,vehicle,platform,playerTickets(state,player.getUUID()));
    }

    public static void beginClient(Minecraft mc) {
        Scope s=required();
        require(mc.player!=null&&mc.level!=null&&mc.getConnection()!=null
                &&mc.player.getUUID().equals(s.ownerId)&&mc.level.dimension().location().toString().equals(s.dimension)
                &&VehicleRidingMovement.isRiding(0),"Unpaid control needs the original unmounted client and dimension");
        var clock=NativeTransportClientClock.snapshot();
        require(clock.session()!=null,"The original native clock session must already exist after arrival");
        synchronized(s){s.connection=mc.getConnection().getConnection();s.clockSession=clock.session().toString();s.walking=true;}
        record("client_ready",Map.of("current_connection",true,"unmounted",true,"clock_session",s.clockSession));
    }

    /** Ordinary movement toward one original, currently open native doorway. No riding method or packet is called. */
    public static boolean walk(Minecraft mc) {
        Scope s=required();
        require(mc.player!=null&&mc.level!=null&&mc.screen==null&&mc.player.isAlive()
                &&mc.getConnection()!=null&&mc.getConnection().getConnection()==s.connection,
                "Original unpaid client connection disappeared");
        if(count(s,"client_dispatch")>0) {
            stopWalking(mc);
            return observed(s);
        }
        if(count(s,"native_mount")>0||VehicleRidingMovement.isRiding(s.vehicle)) {
            stopWalking(mc);
            return false;
        }
        var body=MinecraftClientData.getInstance().vehicles.stream().filter(v->v.getId()==s.vehicle).findFirst().orElseThrow(
                ()->new IllegalStateException("Original arrival vehicle is no longer visible"));
        require(body.vehicleExtraData.getThisPlatformId()==s.platform&&body.vehicleExtraData.getDoorMultiplier()>0
                &&!body.isMoving()&&body.persistentVehicleData.checkCanOpenDoors(),
                "The original arrival doorway closed before a real unpaid mount");
        var cars=body.getVehicleCarsAndPositions();
        List<Vec3> doors=new ArrayList<>();
        for(int index=0;index<cars.size();index++){
            var pair=cars.get(index);var poses=new ObjectArrayList<PositionAndRotation>();int sign=body.getReversed()?-1:1;
            for(var bogie:pair.right()){var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
                poses.add(new PositionAndRotation(a.position(),b.position(),a.tiltAngle()*sign,b.tiltAngle()*sign,true));}
            var pose=new PositionAndRotation(poses,pair.left(),body.getTransportMode().hasPitchAscending||body.getTransportMode().hasPitchDescending);
            final int car=index;
            CustomResourceLoader.getVehicleById(body.getTransportMode(),pair.left().getVehicleId(),resource->{
                var model=resource.left();if(!model.getId().equals(pair.left().getVehicleId()))return;
                var cache=model.getCachedVehicleResource(car,cars.size());if(cache==null)return;
                for(AABB box:cache.doorways){
                    if(!RenderVehicleHelper.canOpenDoors(box,pose,ignored->{}))continue;
                    Vec3 local=new Vec3((box.minX+box.maxX)/2,box.minY+.05,(box.minZ+box.maxZ)/2);
                    Vec3 target=pose.transformForwards(local,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
                    if(Math.abs(target.y-mc.player.getY())<=2&&mc.player.position().distanceToSqr(target)<=64*64)doors.add(target);
                }
            });
        }
        Vec3 target=doors.stream().min(Comparator.comparingDouble(v->mc.player.position().distanceToSqr(v))).orElseThrow(
                ()->new IllegalStateException("No original native open doorway remains for unpaid re-entry"));
        Vec3 delta=target.subtract(mc.player.position());
        mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);
        mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(delta.y>.45&&delta.horizontalDistanceSqr()<2.25);
        return false;
    }

    public static void verifyServer(ServerPlayer player) {
        Scope s=required();require(player==s.owner,"Unpaid control replaced the original server player");
        var state=TransportService.state(player.server);
        require(s.original.equals(state.trip(s.ticket))&&playerTickets(state,player.getUUID()).equals(s.playerTickets)
                &&activeTrips(state,player.getUUID())==0,"Unpaid native entry changed or created a player ticket");
        require(PlayerGuildFunds.balance(player)==s.wallet,"Unpaid native rejection charged or credited the player");
        require(!MtrMainAccessor.huntersgates$ridingPlayers().containsKey(player.getUUID())
                &&!MtrNativeAdapter.simulator(player.serverLevel()).orElseThrow().isRiding(player.getUUID(),s.vehicle),
                "Rejected unpaid native rider remained registered");
        require(MtrJourneyServer.fleet(MtrNativeAdapter.simulator(player.serverLevel()).orElseThrow(),
                RailInfrastructureServer.planFor(player.serverLevel()).orElseThrow()).get(s.vehicle)==s.body,
                "Unpaid control replaced the original native server vehicle");
        require(player.isNoGravity()==s.noGravity&&player.noPhysics==s.noPhysics,"Unpaid rejection changed original native movement flags");
        synchronized(s){s.serverVerified=true;}
    }

    public static Map<String,Object> finish(Minecraft mc) {
        Scope s=required();stopWalking(mc);
        require(observed(s)&&s.serverVerified&&VehicleRidingMovement.isRiding(0),"Actual unpaid native wire sequence is incomplete");
        var clock=NativeTransportClientClock.snapshot();
        require(mc.getConnection()!=null&&mc.getConnection().getConnection()==s.connection
                &&clock.session()!=null&&Objects.equals(clock.session().toString(),s.clockSession),
                "Unpaid control changed its existing connection or native clock session");
        synchronized(s){s.complete=true;}
        Map<String,Object> proof=snapshot();require("pass".equals(proof.get("status")),"Unpaid native receipt could not be retained");
        active=null;return proof;
    }

    public static Map<String,Object> abandon() {
        Scope s=active;if(s==null)return Map.of();
        Map<String,Object> proof=snapshot();active=null;return proof;
    }

    public static Map<String,Object> snapshot() {
        Scope s=active;if(s==null)return Map.of();
        try{return snapshot(s);}catch(RuntimeException unavailable){
            synchronized(s){s.errors++;return Map.of("schema",1,"kind","native_unpaid_reentry_wire_v1",
                    "source_commit",s.source,"status","observation_unavailable","errors",s.errors);}
        }
    }
    private static Map<String,Object> snapshot(Scope s) {
        synchronized(s){
            var out=new LinkedHashMap<String,Object>();
            out.put("schema",1);out.put("kind","native_unpaid_reentry_wire_v1");out.put("source_commit",s.source);
            out.put("status",s.complete?"pass":"observing");out.put("player",s.ownerId.toString());
            out.put("ticket",s.ticket.toString());out.put("original_status","ARRIVED");
            out.put("vehicle",Long.toString(s.vehicle));out.put("siding",Long.toString(s.siding));out.put("platform",Long.toString(s.platform));
            out.put("dimension",s.dimension);out.put("clock_session",s.clockSession==null?"":s.clockSession);
            out.put("server_tick",s.serverTick);out.put("position_before",point(s.position));out.put("wallet_before",s.wallet);
            out.put("wallet_unchanged",s.serverVerified);out.put("ticket_unchanged",s.serverVerified);
            out.put("zero_active_trips",s.serverVerified);out.put("unregistered_after",s.serverVerified);
            out.put("movement_flags_unchanged",s.serverVerified);out.put("native_body_unchanged",s.serverVerified);out.put("no_fixture_packets",true);out.put("no_fixture_mounts",true);
            out.put("no_fixture_relocation",true);out.put("ordinary_step_limit_millis",240_000);out.put("byte_limit",MAX_BYTES);
            out.put("retained_limit",MAX_ROWS);out.put("events_total",s.sequence);out.put("events_dropped",s.dropped);out.put("errors",s.errors);
            out.put("counts",Map.copyOf(s.counts));out.put("first",Map.copyOf(s.first));out.put("last",Map.copyOf(s.last));
            out.put("events",List.copyOf(s.rows));
            while(JSON.toJson(out).getBytes(StandardCharsets.UTF_8).length>MAX_BYTES&&!s.rows.isEmpty()){
                s.rows.removeFirst();s.dropped++;out.put("events_dropped",s.dropped);out.put("events",List.copyOf(s.rows));
            }
            require(JSON.toJson(out).getBytes(StandardCharsets.UTF_8).length<=MAX_BYTES,"Unpaid native evidence exceeded its fixed bound");
            return Map.copyOf(out);
        }
    }

    public static boolean nativeMountBefore(long vehicle) {
        return safeBoolean(()->{Scope s=active;return s!=null&&s.walking&&vehicle==s.vehicle&&VehicleRidingMovement.isRiding(0);});
    }
    public static void nativeMountAfter(long vehicle, boolean previouslyUnmounted) {
        safe(()->{Scope s=active;if(s!=null&&vehicle==s.vehicle&&previouslyUnmounted&&VehicleRidingMovement.isRiding(vehicle))
            record("native_mount",Map.of("vehicle",Long.toString(vehicle),"original_unmounted",true,"original_mounted",true));});
    }
    public static void nativeUpdate(boolean dismount) {
        safe(()->{Scope s=active;if(s!=null&&s.walking&&!dismount&&VehicleRidingMovement.isRiding(s.vehicle))
            record("native_update",Map.of("vehicle",Long.toString(s.vehicle),"dismount",false));});
    }
    public static void packetBegin(ServerPlayer p,String content,boolean passengerPacket) {
        PACKET.set(false);
        safe(()->{Scope s=active;if(s!=null&&p==s.owner&&passengerPacket&&requestMatches(s,content)){
            PACKET.set(true);record("native_packet",Map.of("vehicle",Long.toString(s.vehicle),"siding",Long.toString(s.siding),"player",p.getUUID().toString()));
        }});
    }
    public static void packetEnd(){PACKET.remove();}
    public static void guardBegin(ServerPlayer p,String content) {
        GUARD.set(false);safe(()->{Scope s=active;if(s!=null&&p==s.owner&&PACKET.get()&&requestMatches(s,content))GUARD.set(true);});
    }
    public static void guardReturn(boolean allowed) {
        safe(()->{Scope s=active;if(s!=null&&GUARD.get())record("admission",Map.of("allowed",allowed,
                "registered_after",MtrMainAccessor.huntersgates$ridingPlayers().containsKey(s.ownerId)));});
    }
    public static void guardEnd(){GUARD.remove();}
    public static void reject(ServerPlayer p,long id,String reason) {
        safe(()->{Scope s=active;if(s!=null&&GUARD.get()&&p==s.owner&&id==s.vehicle)
            record("server_reject",Map.of("vehicle",Long.toString(id),"reason",reason,
                    "registered",MtrMainAccessor.huntersgates$ridingPlayers().containsKey(p.getUUID()),"position",point(p.position())));});
    }
    public static void serverPayload(ServerPlayer p,long id) {
        safe(()->{Scope s=active;if(s!=null&&GUARD.get()&&p==s.owner&&id==s.vehicle)
            record("server_payload",Map.of("vehicle",Long.toString(id),"dimension",s.dimension,"has_connection",p.connection!=null));});
    }
    public static void correction(Object connection,double x,double y,double z,float yaw,float pitch) {
        safe(()->{Scope s=active;if(s!=null&&GUARD.get())record("position_correction",Map.of(
                "operands",List.of(x,y,z),"authoritative_position",point(s.owner.position()),"yaw",yaw,"pitch",pitch,
                "original_connection",connection==s.owner.connection));});
    }
    public static void exitCalled(ServerPlayer p) {
        safe(()->{Scope s=active;if(s!=null&&GUARD.get()&&p==s.owner)record("exit_called",Map.of("position",point(p.position())));});
    }
    public static void dispatchBegin(Object packet,Object connection) {
        DISPATCH.set(false);
        safe(()->{Scope s=active;if(s!=null&&packet instanceof TransportPassengerNetwork.Rejected rejected&&rejected.vehicle()==s.vehicle){
            var mc=Minecraft.getInstance();boolean current=connection==s.connection&&mc.getConnection()!=null&&mc.getConnection().getConnection()==connection;
            DISPATCH.set(true);record("client_dispatch",Map.of("vehicle",Long.toString(rejected.vehicle()),
                    "dimension",rejected.dimension().toString(),"current_connection",current,"client_thread",mc.isSameThread()));
        }});
    }
    public static void dispatchEnd(){DISPATCH.remove();}
    public static boolean leaveBefore(long id,boolean rejected) {
        return safeBoolean(()->{Scope s=active;return s!=null&&DISPATCH.get()&&rejected&&id==s.vehicle&&VehicleRidingMovement.isRiding(id);});
    }
    public static void leaveAfter(long id,boolean rejected,boolean matchedBefore) {
        safe(()->{Scope s=active;if(s!=null&&DISPATCH.get()&&rejected&&id==s.vehicle)
            record("client_leave",Map.of("vehicle",Long.toString(id),"matched_before",matchedBefore,"unmounted_after",VehicleRidingMovement.isRiding(0)));});
    }
    public static void stopped() {
        safe(()->{if(active!=null&&DISPATCH.get())record("native_stop",Map.of("unmounted_after",VehicleRidingMovement.isRiding(0)));});
    }
    public static void replayCleared(boolean nullArgument) {
        safe(()->{if(active!=null&&DISPATCH.get())record("replay_clear",Map.of("original_argument_null",nullArgument,"unmounted",VehicleRidingMovement.isRiding(0)));});
    }
    public static void canMountBegin(long id){CAN_MOUNT.set(id);BLOCKED_THIS_CALL.set(false);}
    public static void mountBlocked(long id,boolean blocked) {
        safe(()->{Scope s=active;if(s!=null&&id==s.vehicle&&CAN_MOUNT.get()==id&&blocked){
            BLOCKED_THIS_CALL.set(true);record("mount_blocked",Map.of("vehicle",Long.toString(id),"original_return",true));}});
    }
    public static void canMountReturn(long id,boolean allowed) {
        safe(()->{Scope s=active;if(s!=null&&id==s.vehicle&&!allowed&&BLOCKED_THIS_CALL.get())
            record("can_mount_denied",Map.of("vehicle",Long.toString(id),"original_return",false,"same_call_blocked",true,"unmounted",VehicleRidingMovement.isRiding(0)));});
    }
    public static void canMountEnd(){CAN_MOUNT.remove();BLOCKED_THIS_CALL.remove();}
    public static void clientPosition(int id,double x,double y,double z,boolean absolute) {
        safe(()->{Scope s=active;var mc=Minecraft.getInstance();if(s!=null&&count(s,"position_correction")>0&&mc.player!=null&&mc.isSameThread())
            record("client_position",Map.of("teleport_id",id,"packet_position",List.of(x,y,z),"applied_position",point(mc.player.position()),"absolute",absolute));});
    }
    public static void serverAck(ServerPlayer p,int id) {
        safe(()->{Scope s=active;if(s!=null&&p==s.owner&&count(s,"position_correction")>0&&p.server.isSameThread())
            record("server_ack",Map.of("teleport_id",id,"position",point(p.position())));});
    }

    private static boolean observed(Scope s) {
        synchronized(s){
            if(s.errors!=0)return false;
            for(String kind:KINDS)if(!kind.equals("exit_called")&&s.counts.get(kind)==0)return false;
            if(s.counts.get("native_mount")!=1||s.counts.get("exit_called")!=0)return false;
            var rejected=s.first.get("server_reject");var admission=s.last.get("admission");
            var dispatch=s.last.get("client_dispatch");var leave=s.first.get("client_leave");var clear=s.last.get("replay_clear");
            var correction=s.last.get("position_correction");var position=s.last.get("client_position");
            return Boolean.FALSE.equals(rejected.get("registered"))
                    &&"Buy a valid ticket before entering this service.".equals(rejected.get("reason"))
                    &&Boolean.FALSE.equals(admission.get("allowed"))&&Boolean.FALSE.equals(admission.get("registered_after"))
                    &&Boolean.TRUE.equals(dispatch.get("current_connection"))&&Boolean.TRUE.equals(dispatch.get("client_thread"))
                    &&s.dimension.equals(dispatch.get("dimension"))
                    &&Boolean.TRUE.equals(leave.get("matched_before"))&&Boolean.TRUE.equals(leave.get("unmounted_after"))
                    &&Boolean.TRUE.equals(clear.get("original_argument_null"))&&Boolean.TRUE.equals(clear.get("unmounted"))
                    &&Boolean.TRUE.equals(correction.get("original_connection"))
                    &&correction.get("operands").equals(correction.get("authoritative_position"))
                    &&Boolean.TRUE.equals(position.get("absolute"))&&position.get("packet_position").equals(correction.get("operands"))
                    &&position.get("applied_position").equals(correction.get("operands"))
                    &&position.get("teleport_id").equals(s.last.get("server_ack").get("teleport_id"));
        }
    }
    private static boolean requestMatches(Scope s,String content) {
        if(content==null||content.length()>16_384)return false;
        var json=org.mtr.core.tool.Utilities.parseJson(content);
        if(json.get("vehicleId").getAsLong()!=s.vehicle||json.get("sidingId").getAsLong()!=s.siding)return false;
        var riders=json.getAsJsonArray("ridingEntities");if(riders==null||riders.size()!=1)return false;
        var rider=new org.mtr.core.data.VehicleRidingEntity(new org.mtr.core.serializer.JsonReader(riders.get(0).getAsJsonObject()));
        return rider.uuid.equals(s.ownerId)&&rider.isOnVehicle();
    }
    private static Set<UUID> playerTickets(TransportState state,UUID owner) {
        var ids=new HashSet<UUID>();for(var t:state.trips())if(t.actor().equals(new Actor(ActorKind.PLAYER,owner)))ids.add(t.id());return Set.copyOf(ids);
    }
    private static long activeTrips(TransportState state,UUID owner) {
        return state.trips().stream().filter(t->!t.terminal()&&t.actor().equals(new Actor(ActorKind.PLAYER,owner))).count();
    }
    private static void stopWalking(Minecraft mc){mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);}
    private static Scope required(){Scope s=active;require(s!=null,"Unpaid native observation is not armed");return s;}
    private static long count(Scope s,String kind){synchronized(s){return s.counts.get(kind);}}
    private static List<Double> point(Vec3 point){return List.of(point.x,point.y,point.z);}
    private static void record(String kind,Map<String,Object> facts) {
        Scope s=active;if(s==null)return;
        synchronized(s){
            if(!KINDS.contains(kind)){s.errors++;return;}
            var row=new LinkedHashMap<String,Object>(facts);row.put("sequence",++s.sequence);row.put("kind",kind);
            row.put("elapsed_nanos",Math.max(0,System.nanoTime()-s.started));
            row.put("thread",Thread.currentThread().getName());
            var safe=Map.copyOf(row);s.counts.put(kind,s.counts.get(kind)+1);s.first.putIfAbsent(kind,safe);s.last.put(kind,safe);
            if(s.rows.size()==MAX_ROWS){s.rows.removeFirst();s.dropped++;}s.rows.addLast(safe);
        }
    }
    private static boolean safeBoolean(java.util.function.BooleanSupplier observation) {
        try{return observation.getAsBoolean();}catch(RuntimeException unavailable){Scope s=active;if(s!=null)synchronized(s){s.errors++;}return false;}
    }
    private static void safe(Runnable observation) {
        try{observation.run();}catch(RuntimeException unavailable){Scope s=active;if(s!=null)synchronized(s){s.errors++;}}
    }
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
