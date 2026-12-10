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
    private static final Object LIFECYCLE=new Object();
    private static boolean observationClosed;
    private static volatile Scope active;
    private static volatile Arrival pending;

    private NativeBoardingRejectionObservation() {}

    /** Original arrival and paid-alighting facts, before any new movement input. */
    private static final class Arrival {
        final ServerPlayer owner;
        final UUID ownerId, ticket;
        final Trip original;
        final org.mtr.core.data.Vehicle body;
        final long vehicle, platform, tick, started=System.nanoTime();
        final double paidDistance;
        final String dimension;
        final Vec3 exit;
        final Object serverConnection;
        final Map<String,Map<String,Object>> first=new LinkedHashMap<>(), last=new LinkedHashMap<>();
        final Map<String,Long> counts=new LinkedHashMap<>();
        Connection connection;
        String clockSession;
        Map<String,Object> paidClient=Map.of(), paidServer=Map.of(), firstInput=Map.of();
        long armedAt, inputs;
        boolean armed;
        Arrival(ServerPlayer p,Trip trip,org.mtr.core.data.Vehicle body,long vehicle,long platform,
                long tick,double paidDistance,Vec3 exit){
            owner=p;ownerId=p.getUUID();ticket=trip.id();original=trip;this.body=body;this.vehicle=vehicle;
            this.platform=platform;this.tick=tick;this.paidDistance=paidDistance;this.exit=exit;
            dimension=p.serverLevel().dimension().location().toString();serverConnection=p.connection;
            counts.put("server",0L);counts.put("client",0L);
        }
    }

    private static final class Scope {
        final Arrival arrival;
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
        final List<Map<String,Object>> nativeStopDiagnostics=new ArrayList<>();
        final List<Map<String,Object>> nativeDirectRideWrites=new ArrayList<>();
        boolean walking, serverVerified, complete;

        Scope(Arrival arrival, ServerPlayer p, Trip trip, org.mtr.core.data.Vehicle body, long platform, Set<UUID> tickets) {
            this.arrival=arrival;owner=p;ownerId=p.getUUID();this.body=body;ticket=trip.id();original=trip;
            vehicle=body.getId();siding=body.vehicleExtraData.getSidingId();this.platform=platform;
            playerTickets=Set.copyOf(tickets);wallet=PlayerGuildFunds.balance(p);serverTick=p.serverLevel().getGameTime();
            dimension=p.serverLevel().dimension().location().toString();position=p.position();
            noGravity=p.isNoGravity();noPhysics=p.noPhysics;
            for(String kind:KINDS)counts.put(kind,0L);
        }
    }

    /** Called once at the original first ARRIVED transition on its server thread. */
    public static void witnessArrival(ServerPlayer player,UUID ticket,long body,long platform,
            long arrivalTick,double paidDistance,Vec3 exit) {
        require(active==null&&pending==null,"The original arrival witness cannot be replaced");
        var state=TransportService.state(player.server);var original=state.trip(ticket);
        require(original!=null&&original.status()==Status.ARRIVED
                &&original.actor().equals(new Actor(ActorKind.PLAYER,player.getUUID()))
                &&arrivalTick==player.serverLevel().getGameTime()&&Double.isFinite(paidDistance),
                "Pending unpaid control requires the original first completed ticket");
        var simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElseThrow();
        var vehicle=MtrJourneyServer.fleet(simulator,RailInfrastructureServer.planFor(player.serverLevel()).orElseThrow()).get(body);
        var arrival=new Arrival(player,original,vehicle,body,platform,arrivalTick,paidDistance,exit);
        synchronized(LIFECYCLE){
            require(!observationClosed&&active==null&&pending==null,"Closed original arrival observation cannot be republished");
            pending=arrival;
        }
        observeServerAlighting(player);
    }

    public static boolean hasArrival(){return pending!=null;}
    public static UUID originalOwner(){return arrival().ownerId;}
    public static boolean wireComplete(){Scope s=active;return s!=null&&observed(s);}
    public static void requireOriginalBound(){
        Arrival a=arrival();require(System.nanoTime()-a.started<=240_000_000_000L,
                "Actual arrival/alighting/re-entry exceeded the unchanged ordinary-step bound");
    }

    /** Read current client facts on the original client thread; never unmount or create a clock. */
    public static boolean observeClientAlighting(Minecraft mc){
        Arrival a=arrival();require(mc.isSameThread(),"Paid client alighting must be observed on the client thread");
        var clock=NativeTransportClientClock.snapshot();
        var connection=mc.getConnection()==null?null:mc.getConnection().getConnection();
        boolean player=mc.player!=null&&mc.player.getUUID().equals(a.ownerId);
        boolean level=mc.level!=null&&mc.level.dimension().location().toString().equals(a.dimension);
        boolean unmounted=VehicleRidingMovement.isRiding(0),oldBody=VehicleRidingMovement.isRiding(a.vehicle);
        var vehicle=mc.level==null?null:MinecraftClientData.getInstance().vehicles.stream()
                .filter(v->v.getId()==a.vehicle).findFirst().orElse(null);
        synchronized(a){
            if(a.connection==null&&connection!=null)a.connection=connection;
            if(a.clockSession==null&&clock.session()!=null)a.clockSession=clock.session().toString();
            boolean sameConnection=connection!=null&&connection==a.connection;
            boolean sameClock=clock.session()!=null&&Objects.equals(clock.session().toString(),a.clockSession);
            double distance=mc.player==null?-1:mc.player.position().distanceToSqr(a.exit);
            long platform=vehicle==null?0:vehicle.vehicleExtraData.getThisPlatformId();
            int door=vehicle==null?0:vehicle.vehicleExtraData.getDoorMultiplier();
            boolean moving=vehicle!=null&&vehicle.isMoving(),canOpen=vehicle!=null&&vehicle.persistentVehicleData.checkCanOpenDoors();
            boolean ready=player&&level&&sameConnection&&sameClock&&unmounted&&!oldBody&&mc.screen==null
                    &&mc.player.isAlive()&&distance>=0&&distance<9&&vehicle!=null&&platform==a.platform&&door>0&&!moving&&canOpen;
            var row=new LinkedHashMap<String,Object>();
            row.put("client_tick",mc.level==null?-1:mc.level.getGameTime());row.put("player_same",player);row.put("dimension_same",level);
            row.put("connection_present",connection!=null);row.put("connection_same",sameConnection);
            row.put("clock_present",clock.session()!=null);row.put("clock_same",sameClock);
            row.put("clock_session",clock.session()==null?"":clock.session().toString());
            row.put("unmounted",unmounted);row.put("original_body_riding",oldBody);row.put("screen_clear",mc.screen==null);
            row.put("alive",mc.player!=null&&mc.player.isAlive());row.put("position_evaluated",mc.player!=null);
            row.put("position",mc.player==null?List.of():point(mc.player.position()));row.put("exit_distance_squared",distance);
            row.put("body_present",vehicle!=null);row.put("body_fields_evaluated",vehicle!=null);
            row.put("platform",Long.toString(platform));row.put("door_multiplier",door);row.put("moving",moving);row.put("can_open",canOpen);
            row.put("ready",ready);readiness(a,"client",row);return ready;
        }
    }

    /** Actual current server predicates, including the original body's still-open stop. */
    public static boolean observeServerAlighting(ServerPlayer player){
        Arrival a=arrival();require(player.server.isSameThread(),"Paid server alighting must be observed on the server thread");
        var state=TransportService.state(player.server);var original=state.trip(a.ticket);
        var simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElseThrow();
        var vehicle=MtrJourneyServer.fleet(simulator,RailInfrastructureServer.planFor(player.serverLevel()).orElseThrow()).get(a.vehicle);
        long platform=vehicle==null?0:vehicle.vehicleExtraData.getThisPlatformId();
        int door=vehicle==null?0:vehicle.vehicleExtraData.getDoorMultiplier();
        boolean moving=vehicle!=null&&vehicle.isMoving();
        boolean registered=MtrMainAccessor.huntersgates$ridingPlayers().containsKey(a.ownerId);
        boolean riding=simulator.isRiding(a.ownerId,a.vehicle);
        long trips=activeTrips(state,a.ownerId);double distance=player.position().distanceToSqr(a.exit);
        boolean same=player==a.owner&&player.connection==a.serverConnection
                &&player.serverLevel().dimension().location().toString().equals(a.dimension);
        boolean ticket=a.original.equals(original);
        boolean window=vehicle!=null&&vehicle==a.body&&platform==a.platform&&door>0&&!moving;
        boolean ready=same&&ticket&&trips==0&&window&&!registered&&!riding&&distance<9;
        var row=new LinkedHashMap<String,Object>();
        row.put("server_tick",player.serverLevel().getGameTime());row.put("player_same",player==a.owner);
        row.put("connection_same",player.connection==a.serverConnection);row.put("dimension_same",player.serverLevel().dimension().location().toString().equals(a.dimension));
        row.put("ticket_same",ticket);row.put("ticket_arrived",original!=null&&original.status()==Status.ARRIVED);row.put("active_trips",trips);
        row.put("body_present",vehicle!=null);row.put("body_same",vehicle!=null&&vehicle==a.body);row.put("body_fields_evaluated",vehicle!=null);
        row.put("platform",Long.toString(platform));row.put("door_multiplier",door);row.put("moving",moving);
        row.put("public_registered",registered);row.put("native_riding",riding);row.put("position",point(player.position()));
        row.put("exit_distance_squared",distance);row.put("window_open",window);row.put("ready",ready);
        synchronized(a){readiness(a,"server",row);}
        require(same&&ticket&&trips==0,"Original paid player, connection or arrived ticket changed before unpaid input");
        require(window,"The witnessed original native arrival window ended before unpaid arming; see actual readiness fields");
        return ready;
    }

    public static void paidClientWitness(Vec3 position,long tick){
        Arrival a=arrival();synchronized(a){
            require(active==null&&a.paidClient.isEmpty()&&Boolean.TRUE.equals(a.last.get("client").get("ready")),
                    "Original paid client exit must be captured exactly once before unpaid input");
            a.paidClient=Map.of("position",point(position),"client_tick",tick,"elapsed_nanos",elapsed(a),"readiness",a.last.get("client"));
        }
    }

    /** Called after the exact original platform assertion, with its immutable receipt. */
    public static void arm(ServerPlayer player,Map<String,Object> paidAlighting,double paidDistance,long arrivalTick) {
        Arrival a=arrival();require(active==null&&player==a.owner,"Pending unpaid control replaced its original player");
        synchronized(a){
            require(!a.armed&&!a.paidClient.isEmpty()&&Boolean.TRUE.equals(a.last.get("server").get("ready"))
                    &&Objects.equals(a.last.get("server").get("server_tick"),player.serverLevel().getGameTime()),
                    "Unpaid arming requires actual same-tick server alighting and the original paid client exit");
            require(Double.compare(a.paidDistance,paidDistance)==0&&a.tick==arrivalTick,"Unpaid control changed original paid progress");
            require(Objects.equals(paidAlighting.get("server_tick"),player.serverLevel().getGameTime())
                    &&Objects.equals(paidAlighting.get("native_vehicle"),Long.toString(a.vehicle))
                    &&Objects.equals(paidAlighting.get("destination_platform"),Long.toString(a.platform))
                    &&Objects.equals(paidAlighting.get("client_position_after_exit"),a.paidClient.get("position"))
                    &&Objects.equals(paidAlighting.get("client_tick_after_exit"),a.paidClient.get("client_tick")),
                    "Actual paid alighting witness does not belong to this original arrival");
            var proof=new LinkedHashMap<String,Object>(paidAlighting);proof.put("elapsed_nanos",elapsed(a));proof.put("readiness",a.last.get("server"));a.paidServer=Map.copyOf(proof);
            var state=TransportService.state(player.server);
            require(a.original.equals(state.trip(a.ticket))&&activeTrips(state,a.ownerId)==0,"Original arrived ticket changed at arming");
            // Money, ticket set, movement flags and authoritative position are sampled now, not at the earlier arrival.
            synchronized(LIFECYCLE){
                require(!observationClosed&&pending==a&&active==null,"Original unpaid observation closed before arming");
                active=new Scope(a,player,a.original,a.body,a.platform,playerTickets(state,a.ownerId));
                a.armedAt=elapsed(a);a.armed=true;
            }
        }
    }

    public static void beginClient(Minecraft mc) {
        Scope s=required();
        require(mc.getConnection()!=null&&mc.getConnection().getConnection()==s.arrival.connection,
                "Actual paid client connection changed before unpaid input");
        require(mc.player!=null&&mc.level!=null&&mc.getConnection()!=null
                &&mc.player.getUUID().equals(s.ownerId)&&mc.level.dimension().location().toString().equals(s.dimension)
                &&VehicleRidingMovement.isRiding(0),"Unpaid control needs the original unmounted client and dimension");
        var clock=NativeTransportClientClock.snapshot();
        require(clock.session()!=null&&Objects.equals(clock.session().toString(),s.arrival.clockSession),
                "The original native clock session must remain after actual paid alighting");
        synchronized(s){s.connection=mc.getConnection().getConnection();s.clockSession=clock.session().toString();s.walking=true;}
        record("client_ready",Map.of("current_connection",true,"unmounted",true,"clock_session",s.clockSession));
    }

    public static void verifyClientBinding(Minecraft mc){
        Scope s=required();var clock=NativeTransportClientClock.snapshot();
        require(mc.player!=null&&mc.player.getUUID().equals(s.ownerId)&&mc.level!=null
                &&mc.level.dimension().location().toString().equals(s.dimension)
                &&mc.getConnection()!=null&&mc.getConnection().getConnection()==s.connection
                &&clock.session()!=null&&Objects.equals(clock.session().toString(),s.clockSession),
                "Unpaid observation changed its original client, connection, dimension or clock");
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
        synchronized(s.arrival){
            if(s.arrival.inputs++==0)s.arrival.firstInput=Map.of("elapsed_nanos",elapsed(s.arrival),
                    "client_tick",mc.level.getGameTime(),"position",point(mc.player.position()),"vehicle",Long.toString(s.vehicle));
        }
        mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(delta.y>.45&&delta.horizontalDistanceSqr()<2.25);
        return false;
    }

    public static void verifyServer(ServerPlayer player,double paidDistance,long arrivalTick) {
        Scope s=required();require(player==s.owner,"Unpaid control replaced the original server player");
        require(Double.compare(s.arrival.paidDistance,paidDistance)==0&&s.arrival.tick==arrivalTick,
                "Unpaid movement must not earn original paid journey progress");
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
        synchronized(s){
            synchronized(LIFECYCLE){
                require(!observationClosed&&active==s&&pending==s.arrival,"Original unpaid observation closed before completion");
                s.complete=true;observationClosed=true;active=null;pending=null;
            }
        }
        Map<String,Object> proof=snapshotSafely(s);require("pass".equals(proof.get("status")),"Unpaid native receipt could not be retained");
        return proof;
    }

    public static Map<String,Object> abandon() {
        Scope s;Arrival a;
        // Do not hold the lifecycle guard while taking scope/arrival snapshot locks.
        synchronized(LIFECYCLE){observationClosed=true;s=active;a=pending;active=null;pending=null;}
        return s!=null?snapshotSafely(s):a!=null?pendingSnapshot(a):Map.of();
    }

    public static Map<String,Object> snapshot() {
        Scope s=active;if(s!=null)return snapshotSafely(s);
        Arrival a=pending;return a==null?Map.of():pendingSnapshot(a);
    }
    private static Map<String,Object> pendingSnapshot(Arrival a){
        try{
            var proof=Map.<String,Object>of("schema",1,"kind","native_unpaid_reentry_wire_v1","source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"),
                    "status","awaiting_paid_alighting","arming",arrivalSnapshot(a),"byte_limit",MAX_BYTES);
            require(JSON.toJson(proof).getBytes(StandardCharsets.UTF_8).length<=MAX_BYTES,"Pending arrival observation exceeded its bound");
            return proof;
        }catch(RuntimeException unavailable){
            return Map.of("schema",1,"kind","native_unpaid_reentry_wire_v1","status","observation_unavailable","errors",1);
        }
    }
    private static Map<String,Object> snapshotSafely(Scope s){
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
            out.put("movement_flags_unchanged",s.serverVerified);out.put("native_body_unchanged",s.serverVerified);out.put("paid_progress_unchanged",s.serverVerified);
            out.put("arming",arrivalSnapshot(s.arrival));out.put("no_fixture_packets",true);out.put("no_fixture_mounts",true);
            out.put("no_fixture_relocation",true);out.put("ordinary_step_limit_millis",240_000);out.put("byte_limit",MAX_BYTES);
            out.put("retained_limit",MAX_ROWS);out.put("events_total",s.sequence);out.put("events_dropped",s.dropped);out.put("errors",s.errors);
            out.put("counts",Map.copyOf(s.counts));out.put("first",Map.copyOf(s.first));out.put("last",Map.copyOf(s.last));
            out.put("events",List.copyOf(s.rows));
            if(!s.nativeStopDiagnostics.isEmpty())out.put("native_stop_diagnostics",List.copyOf(s.nativeStopDiagnostics));
            if(!s.nativeDirectRideWrites.isEmpty())out.put("native_direct_ride_writes",List.copyOf(s.nativeDirectRideWrites));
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
    /** Diagnostic only: retain the first four actual engine stop calls that began
     * while riding the observed body, including stops outside rejection dispatch.
     * Does not change the required native wire inventory or invoke any movement. */
    public static boolean nativeStopBefore() {
        return safeBoolean(()->{Scope s=active;return s!=null&&s.walking
                &&VehicleRidingMovement.isRiding(s.vehicle);});
    }
    public static void nativeStopAfter(boolean matchedBefore) {
        if(!matchedBefore)return;
        safe(()->{
            Scope s=active;if(s==null)return;
            synchronized(s){
                if(s.nativeStopDiagnostics.size()>=4)return;
                var row=new LinkedHashMap<String,Object>();
                row.put("arrival_elapsed_nanos",elapsed(s.arrival));
                row.put("wire_sequence",s.sequence);
                row.put("rejection_dispatch",DISPATCH.get());
                row.put("original_body_riding_after",VehicleRidingMovement.isRiding(s.vehicle));
                row.put("unmounted_after",VehicleRidingMovement.isRiding(0));
                row.put("thread",Thread.currentThread().getName());
                row.put("native_callers",Arrays.stream(Thread.currentThread().getStackTrace())
                        .skip(2).limit(12).map(frame->frame.getClassName()+"#"+frame.getMethodName()+":"+frame.getLineNumber())
                        .map(frame->frame.substring(0,Math.min(200,frame.length()))).toList());
                s.nativeStopDiagnostics.add(Map.copyOf(row));
            }
        });
    }
    /** The donor may clear its own body in movePlayer before the rejection arrives.
     * Retain that actual transition separately; it is never a synthetic stop call. */
    public static void nativeDirectRideWrite(long value,boolean matchedBefore) {
        if(!matchedBefore)return;
        safe(()->{
            Scope s=active;if(s==null||VehicleRidingMovement.isRiding(s.vehicle))return;
            synchronized(s){
                if(s.nativeDirectRideWrites.size()>=4)return;
                var mc=Minecraft.getInstance();var clock=NativeTransportClientClock.snapshot();
                var row=new LinkedHashMap<String,Object>();
                row.put("elapsed_nanos",Math.max(0,System.nanoTime()-s.started));
                row.put("arrival_elapsed_nanos",elapsed(s.arrival));row.put("wire_sequence",s.sequence);
                row.put("vehicle",Long.toString(s.vehicle));row.put("assigned_vehicle",Long.toString(value));
                row.put("original_body_riding_before",matchedBefore);row.put("original_body_riding_after",false);
                row.put("unmounted_after",VehicleRidingMovement.isRiding(0));row.put("rejection_dispatch",DISPATCH.get());
                row.put("player",mc.player==null?"":mc.player.getUUID().toString());
                row.put("dimension",mc.level==null?"":mc.level.dimension().location().toString());
                row.put("current_connection",mc.getConnection()!=null&&mc.getConnection().getConnection()==s.connection);
                row.put("clock_session",clock.session()==null?"":clock.session().toString());
                row.put("client_thread",mc.isSameThread());row.put("thread",Thread.currentThread().getName());
                s.nativeDirectRideWrites.add(Map.copyOf(row));
            }
        });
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
    public static boolean leaveUnmountedBefore(long id,boolean rejected) {
        return safeBoolean(()->{Scope s=active;return s!=null&&DISPATCH.get()&&rejected&&id==s.vehicle&&VehicleRidingMovement.isRiding(0);});
    }
    public static void leaveAfter(long id,boolean rejected,boolean matchedBefore,boolean unmountedBefore) {
        safe(()->{Scope s=active;if(s!=null&&DISPATCH.get()&&rejected&&id==s.vehicle)
            record("client_leave",Map.of("vehicle",Long.toString(id),"matched_before",matchedBefore,
                    "unmounted_before",unmountedBefore,"unmounted_after",VehicleRidingMovement.isRiding(0)));});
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
            for(String kind:KINDS)if(!kind.equals("exit_called")&&!kind.equals("native_stop")&&s.counts.get(kind)==0)return false;
            if(s.counts.get("native_mount")!=1||s.counts.get("exit_called")!=0)return false;
            var rejected=s.first.get("server_reject");var admission=s.last.get("admission");
            var dispatch=s.last.get("client_dispatch");var leave=s.first.get("client_leave");var clear=s.last.get("replay_clear");
            var correction=s.last.get("position_correction");var position=s.last.get("client_position");
            return Boolean.FALSE.equals(rejected.get("registered"))
                    &&"Buy a valid ticket before entering this service.".equals(rejected.get("reason"))
                    &&Boolean.FALSE.equals(admission.get("allowed"))&&Boolean.FALSE.equals(admission.get("registered_after"))
                    &&Boolean.TRUE.equals(dispatch.get("current_connection"))&&Boolean.TRUE.equals(dispatch.get("client_thread"))
                    &&s.dimension.equals(dispatch.get("dimension"))
                    &&nativeUnmountObserved(s)&&Boolean.TRUE.equals(leave.get("unmounted_after"))
                    &&Boolean.TRUE.equals(clear.get("original_argument_null"))&&Boolean.TRUE.equals(clear.get("unmounted"))
                    &&Boolean.TRUE.equals(correction.get("original_connection"))
                    &&correction.get("operands").equals(correction.get("authoritative_position"))
                    &&Boolean.TRUE.equals(position.get("absolute"))&&position.get("packet_position").equals(correction.get("operands"))
                    &&position.get("applied_position").equals(correction.get("operands"))
                    &&position.get("teleport_id").equals(s.last.get("server_ack").get("teleport_id"));
        }
    }
    /** Exactly one genuine native mount has either its real rejection stop, or
     * its own observed pre-dispatch movePlayer clear. Both retain the full wire
     * denial, replay clearing, ordinary remount denial and vanilla correction. */
    private static boolean nativeUnmountObserved(Scope s) {
        var leave=s.first.get("client_leave");var dispatch=s.first.get("client_dispatch");
        var clear=s.first.get("replay_clear");
        if(Boolean.TRUE.equals(leave.get("matched_before"))){
            if(!Boolean.FALSE.equals(leave.get("unmounted_before"))||s.counts.get("native_stop")==0
                    ||!s.nativeDirectRideWrites.isEmpty())return false;
            var stop=s.first.get("native_stop");
            return Boolean.TRUE.equals(stop.get("unmounted_after"))
                    &&sequence(dispatch)<sequence(stop)&&sequence(stop)<sequence(clear)&&sequence(clear)<sequence(leave);
        }
        if(!Boolean.FALSE.equals(leave.get("matched_before"))||!Boolean.TRUE.equals(leave.get("unmounted_before"))
                ||s.counts.get("native_stop")!=0||s.nativeDirectRideWrites.size()!=1)return false;
        var nativeClear=s.nativeDirectRideWrites.getFirst();
        var mount=s.first.get("native_mount");var update=s.first.get("native_update");
        long wire=((Number)nativeClear.get("wire_sequence")).longValue();
        long nanos=((Number)nativeClear.get("elapsed_nanos")).longValue();
        long arrivalNanos=((Number)nativeClear.get("arrival_elapsed_nanos")).longValue();
        return s.vehicle!=0&&Long.toString(s.vehicle).equals(nativeClear.get("vehicle"))
                &&"0".equals(nativeClear.get("assigned_vehicle"))
                &&Boolean.TRUE.equals(nativeClear.get("original_body_riding_before"))
                &&Boolean.FALSE.equals(nativeClear.get("original_body_riding_after"))
                &&Boolean.TRUE.equals(nativeClear.get("unmounted_after"))
                &&Boolean.FALSE.equals(nativeClear.get("rejection_dispatch"))
                &&s.ownerId.toString().equals(nativeClear.get("player"))&&s.dimension.equals(nativeClear.get("dimension"))
                &&s.clockSession.equals(nativeClear.get("clock_session"))
                &&Boolean.TRUE.equals(nativeClear.get("current_connection"))&&Boolean.TRUE.equals(nativeClear.get("client_thread"))
                &&wire>=sequence(mount)&&wire>=sequence(update)&&wire<sequence(dispatch)
                &&nanos>=((Number)mount.get("elapsed_nanos")).longValue()&&nanos>=((Number)update.get("elapsed_nanos")).longValue()
                &&nanos<=((Number)dispatch.get("elapsed_nanos")).longValue()
                &&arrivalNanos>=((Number)mount.get("arrival_elapsed_nanos")).longValue()
                &&arrivalNanos>=((Number)update.get("arrival_elapsed_nanos")).longValue()
                &&arrivalNanos<=((Number)dispatch.get("arrival_elapsed_nanos")).longValue()
                &&sequence(dispatch)<sequence(clear)&&sequence(clear)<sequence(leave);
    }
    private static long sequence(Map<String,Object> row){return ((Number)row.get("sequence")).longValue();}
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
    private static Arrival arrival(){Arrival a=pending;require(a!=null,"Original arrival has not been witnessed");return a;}
    private static long elapsed(Arrival a){return Math.max(0,System.nanoTime()-a.started);}
    private static void readiness(Arrival a,String kind,Map<String,Object> facts){
        var row=new LinkedHashMap<String,Object>(facts);long count=a.counts.get(kind)+1;
        row.put("observation",count);row.put("elapsed_nanos",elapsed(a));row.put("thread",Thread.currentThread().getName());
        var immutable=Map.copyOf(row);a.counts.put(kind,count);a.first.putIfAbsent(kind,immutable);a.last.put(kind,immutable);
    }
    private static Map<String,Object> arrivalSnapshot(Arrival a){
        synchronized(a){
            var out=new LinkedHashMap<String,Object>();out.put("kind","original_arrival_then_paid_alighting_v1");
            out.put("player",a.ownerId.toString());out.put("ticket",a.ticket.toString());out.put("vehicle",Long.toString(a.vehicle));
            out.put("platform",Long.toString(a.platform));out.put("dimension",a.dimension);out.put("arrival_tick",a.tick);
            out.put("paid_travelled_metres",a.paidDistance);out.put("expected_exit",point(a.exit));
            out.put("readiness_counts",Map.copyOf(a.counts));out.put("first",Map.copyOf(a.first));out.put("last",Map.copyOf(a.last));
            out.put("paid_client",a.paidClient);out.put("paid_server",a.paidServer);out.put("armed",a.armed);
            out.put("armed_elapsed_nanos",a.armedAt);out.put("input_count",a.inputs);out.put("first_input",a.firstInput);
            return Map.copyOf(out);
        }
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
            row.put("elapsed_nanos",Math.max(0,System.nanoTime()-s.started));row.put("arrival_elapsed_nanos",elapsed(s.arrival));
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
