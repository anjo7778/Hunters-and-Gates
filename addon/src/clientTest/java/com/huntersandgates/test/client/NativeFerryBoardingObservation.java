package com.huntersandgates.test.client;

import com.huntersandgates.test.FerryBoardingPolicy.*;
import com.huntersandgates.transport.service.TransportPassengerClient;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.mtr.core.data.TransportMode;
import org.mtr.data.VehicleExtension;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.render.PositionAndRotation;

/** Test-only copies of the original render call, never a second smoothing,
 * boarding or packet operation. Server rejections are copied on their owning
 * thread; the client consumes immutable records. */
public final class NativeFerryBoardingObservation {
    private static final int MAX_ROWS=16, MAX_CARS=8, MAX_DOORS=4;
    private static final AtomicReference<Session> ACTIVE=new AtomicReference<>();
    private NativeFerryBoardingObservation() {}
    public record Reading(long tick,long renderPass,long vehicle,int car,String model,boolean open,List<Box> doors,
            Frame frame,Point localPlayer,Point worldPlayer,TupleCheck tupleCheck,boolean tupleChecked,
            Point rawHead,boolean before,boolean after,
            boolean vanillaPassenger,boolean spectator,boolean mountBlocked) {
        public Reading { doors=List.copyOf(doors); }
    }
    private record Key(long vehicle,int car) {}
    private static final class Session {
        final Object level,server;final UUID player;final long origin,destination,route;
        final RenderPassInventory<Key,Reading> cars=new RenderPassInventory<>(MAX_CARS);
        final ArrayDeque<Map<String,Object>> history=new ArrayDeque<>();
        long calls,rows,rejections,mounts,completedPasses;String fault;
        Session(Object level,Object server,UUID player,long origin,long destination,long route) {
            this.level=level;this.server=server;this.player=player;this.origin=origin;this.destination=destination;this.route=route;
        }
        synchronized void append(Map<String,Object> row) {
            if(history.size()==MAX_ROWS)history.removeFirst();history.addLast(Map.copyOf(row));rows++;
        }
        void fail(RuntimeException error) { fail(error,Map.of()); }
        synchronized void fail(RuntimeException error,Map<String,Object> numericContext) {
            cars.invalidate();
            if(fault!=null)return;
            String detail=error.getClass().getSimpleName();String message=error.getMessage();
            if(message!=null&&!message.isBlank())detail+=": "+message;
            detail=detail.replace('\r',' ').replace('\n',' ');
            fault=detail.substring(0,Math.min(detail.length(),256));
            var row=new LinkedHashMap<>(numericContext);row.put("event","original_observer_fault");row.put("fault",fault);
            append(row);
        }
    }
    public static void watch(Object level,Object server,UUID player,long origin,long destination,long route) {
        Session current=ACTIVE.get();
        if(current==null||current.level!=level||current.server!=server||!current.player.equals(player)
                ||current.origin!=origin||current.destination!=destination||current.route!=route)
            ACTIVE.set(new Session(level,server,player,origin,destination,route));
    }
    public static boolean active() { return ACTIVE.get()!=null; }
    public static void stop() { ACTIVE.set(null); }

    /** The pinned top-level render method synchronously visits every vehicle
     * and car. No extra render, smoothing or native clock operation is called. */
    public static void beginRenderPass() {
        Session session=ACTIVE.get();if(session==null)return;
        try { synchronized(session) { if(session.fault==null)session.cars.begin(); } }
        catch(RuntimeException error) { session.fail(error); }
    }
    /** Both original returns complete the pass, including an empty inventory
     * when no world/player, matching vehicle or loaded model is available. */
    public static void finishRenderPass() {
        Session session=ACTIVE.get();if(session==null)return;
        try { synchronized(session) {
            if(session.fault==null){session.cars.finish(session.cars.epoch());session.completedPasses++;}
        } } catch(RuntimeException error) { session.fail(error); }
    }

    /** Called after exactly one original startRiding invocation. Its arguments
     * and original car pose are already selected by the native renderer. */
    public static void rendered(VehicleExtension vehicle,PositionAndRotation pose,ObjectArrayList<AABB> boxes,
            long id,int car,double x,double y,double z,Vec3 worldBefore,boolean tupleApplicable,
            boolean before,boolean after) {
        Session session=ACTIVE.get();if(session==null)return;
        var numericContext=new LinkedHashMap<String,Object>();
        try {
            var mc=Minecraft.getInstance();
            if(mc.level!=session.level||mc.player==null||!mc.player.getUUID().equals(session.player)
                    ||vehicle.getTransportMode()!=TransportMode.BOAT)return;
            if(id!=vehicle.getId())throw new IllegalStateException("Original rendered vehicle changed");
            var extra=vehicle.vehicleExtraData;
            boolean matching=extra.getThisPlatformId()==session.origin&&extra.getNextPlatformId()==session.destination
                    &&(extra.getThisRouteId()==session.route||extra.getNextRouteId()==session.route);
            if(!matching)return;
            Key key=new Key(id,car);
            synchronized(session) {
                if(session.fault!=null)return;
                long tick=mc.level.getGameTime();
                if(boxes.size()>MAX_DOORS)throw new IllegalStateException("Bounded original boat doors exceeded");
                numericContext.put("vehicle",Long.toString(id));numericContext.put("car",car);numericContext.put("client_tick",tick);
                numericContext.put("native_render_pass_epoch",session.cars.epoch());
                numericContext.put("native_pose_position",numbers(pose.position.x(),pose.position.y(),pose.position.z()));
                numericContext.put("native_pose_yaw_pitch_roll",numbers(pose.yaw,pose.pitch,pose.roll));
                numericContext.put("original_world_player",numbers(worldBefore.x,worldBefore.y,worldBefore.z));
                numericContext.put("original_local_player",numbers(x,y,z));numericContext.put("tuple_check_applicable",tupleApplicable);
                Point origin=new Point(pose.position.x(),pose.position.y(),pose.position.z());
                Frame frame=Frame.capture(origin,p->transform(pose,p,false),p->transform(pose,p,true));
                numericContext.put("forward_affine",affine(frame.forwards()));
                numericContext.put("backward_affine",affine(frame.backwards()));
                Point originalWorld=point(worldBefore),originalLocal=new Point(x,y,z);
                TupleCheck tuple=null;
                if(tupleApplicable) {
                    tuple=frame.checkLocal(originalWorld,originalLocal);
                    numericContext.put("affine_local_player",point(tuple.derived()));
                    numericContext.put("tuple_max_error",tuple.maxError());numericContext.put("tuple_roundoff_allowance",tuple.allowance());
                    if(!tuple.matches())throw new IllegalStateException(
                            "Original unmounted local tuple differs: max_error="+tuple.maxError()+", roundoff_allowance="+tuple.allowance());
                }
                var head=vehicle.getHeadPositionAndTiltAngle().position();
                Reading reading=new Reading(tick,session.cars.epoch(),id,car,extra.immutableVehicleCars.get(car).getVehicleId(),
                        !vehicle.isMoving()&&extra.getDoorMultiplier()>0&&!boxes.isEmpty(),
                        boxes.stream().map(NativeFerryBoardingObservation::box).toList(),frame,originalLocal,originalWorld,tuple,tupleApplicable,
                        new Point(head.x(),head.y(),head.z()),before,after,mc.player.isPassenger(),mc.player.isSpectator(),
                        TransportPassengerClient.mountBlocked(id));
                session.cars.record(reading.renderPass(),key,reading);session.calls++;
                if(!before&&after){session.mounts++;var row=new LinkedHashMap<>(facts(reading));row.put("event","original_native_mount");session.append(row);}
            }
        } catch(RuntimeException error) { session.fail(error,numericContext); }
    }
    public static void rejected(ServerPlayer player,long vehicle,String reason) {
        Session session=ACTIVE.get();if(session==null||session.server!=player.server||!session.player.equals(player.getUUID()))return;
        try {
            String bounded=reason==null?"":reason.substring(0,Math.min(reason.length(),256));
            synchronized(session) {
                session.rejections++;
                session.append(Map.of("event","original_server_rejection","server_tick",player.serverLevel().getGameTime(),
                        "vehicle",Long.toString(vehicle),"player",player.getUUID().toString(),"reason",bounded));
            }
        } catch(RuntimeException error) { session.fail(error); }
    }
    public static RenderPass<Reading> renderPass() {
        Session session=ACTIVE.get();if(session==null)return new RenderPass<>(0,false,List.of());
        synchronized(session) { return session.cars.snapshot(); }
    }
    public static void decision(Map<String,Object> row) { Session session=ACTIVE.get();if(session!=null)session.append(row); }
    public static Map<String,Object> evidence() {
        Session session=ACTIVE.get();if(session==null)return Map.of();
        synchronized(session) {
            var result=new LinkedHashMap<String,Object>();
            result.putAll(Map.of("schema",1,"kind","original_rendered_ferry_boarding_v1","history_limit",MAX_ROWS,
                    "observations_total",session.rows,"original_calls",session.calls,"native_mount_transitions",session.mounts,
                    "server_rejections",session.rejections,"observer_fault",session.fault==null?"":session.fault,
                    "history",List.copyOf(session.history),
                    "scope","Original rendered boarding-call geometry from the latest completed native pass and server rejections; bounded recent observations, not every native call"));
            var pass=session.cars.snapshot();
            result.put("render_pass",Map.of("epoch",pass.epoch(),"complete",pass.complete(),
                    "completed_passes",session.completedPasses,"observed_cars",pass.readings().size()));
            return Map.copyOf(result);
        }
    }
    public static String fault() { Session session=ACTIVE.get();if(session==null)return "";synchronized(session){return session.fault==null?"":session.fault;} }
    public static Map<String,Object> facts(Reading reading) {
        var result=new LinkedHashMap<String,Object>();
        result.put("client_tick",reading.tick);result.put("vehicle",Long.toString(reading.vehicle));result.put("car",reading.car);
        result.put("native_render_pass_epoch",reading.renderPass);
        result.put("model",reading.model);result.put("open_itinerary_door",reading.open);
        result.put("original_allowed_door_boxes",reading.doors.stream().map(NativeFerryBoardingObservation::bounds).toList());
        result.put("derived_native_contains_passed_tuple",reading.doors.stream().map(box->box.containsNative(reading.localPlayer)).toList());
        result.put("rendered_frame",List.of(point(reading.frame.origin()),point(reading.frame.xAxis()),point(reading.frame.yAxis()),point(reading.frame.zAxis())));
        result.put("rendered_backward_affine",affine(reading.frame.backwards()));
        result.put("original_world_player",point(reading.worldPlayer));
        result.put("original_tuple_checked",reading.tupleChecked);
        if(reading.tupleChecked) {
            result.put("affine_local_player",point(reading.tupleCheck.derived()));
            result.put("tuple_max_error",reading.tupleCheck.maxError());result.put("tuple_roundoff_allowance",reading.tupleCheck.allowance());
        }
        result.put("original_local_player",point(reading.localPlayer));result.put("raw_native_head",point(reading.rawHead));
        result.put("native_rider_before",reading.before);result.put("native_rider_after",reading.after);
        result.put("vanilla_passenger",reading.vanillaPassenger);result.put("spectator",reading.spectator);result.put("mount_blocked",reading.mountBlocked);
        return Map.copyOf(result);
    }
    public static Box box(AABB b) { return new Box(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ); }
    public static Point point(Vec3 p) { return new Point(p.x,p.y,p.z); }
    public static List<Double> point(Point p) { return List.of(p.x(),p.y(),p.z()); }
    public static List<Double> bounds(Box b) { return List.of(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()); }
    private static List<List<Double>> affine(Affine map) {
        return List.of(point(map.inputOrigin()),point(map.outputOrigin()),point(map.xAxis()),point(map.yAxis()),point(map.zAxis()));
    }
    private static List<Object> numbers(double... values) {
        List<Object> safe=new ArrayList<>();
        for(double value:values)safe.add(Double.isFinite(value)?value:Double.toString(value));
        return List.copyOf(safe);
    }
    private static Point transform(PositionAndRotation pose,Point value,boolean backwards) {
        Vec3 vector=new Vec3(value.x(),value.y(),value.z());
        return point(backwards?pose.transformBackwards(vector,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add)
                :pose.transformForwards(vector,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add));
    }
}
