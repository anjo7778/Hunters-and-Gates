package com.huntersandgates.test;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Passive exact-player snapshots; never advances a tick, moves a body or handles a packet. */
final class NpcNativeMotionObservation implements AutoCloseable {
    private static final int BYTE_LIMIT=16*1024;
    private static final List<String> PROTOCOL_FIELDS=List.of("firstGoodX","firstGoodY","firstGoodZ",
        "lastGoodX","lastGoodY","lastGoodZ","awaitingPositionFromClient","awaitingTeleport",
        "receivedMovePacketCount","knownMovePacketCount","tickCount");
    private final NativeSocietyNpcAegisAcquisitionGameTests.Fixture fixture;
    private final ServerGamePacketListenerImpl connection;
    private final Thread thread=Thread.currentThread();
    private final Map<String,Field> protocolFields=new LinkedHashMap<>();
    private final Map<String,String> unavailableFields=new LinkedHashMap<>();
    private final Consumer<PlayerTickEvent.Pre> pre=this::pre;
    private final Consumer<PlayerTickEvent.Post> post=this::post;
    private Map<String,Object> pendingPre=Map.of(),lastPair=Map.of();
    private Map<String,Object> firstRecovery=Map.of(),lastRecovery=Map.of();
    private Map<String,Object> firstInput=Map.of(),lastInput=Map.of();
    private NativeState pendingNativePre;
    private NativeMotion pendingNativeMotion;
    private long preTicks,postTicks,positionChangingTicks,recoverySamples,errors;
    private long consumedInputs,submittedInputs,admittedInputs,rejectedInputs;
    private boolean closed;

    /** Immutable observations only; the fixture owns any subsequent native input. */
    record NativeState(UUID player,ResourceKey<Level> dimension,long gameTime,int playerTick,
            Vec3 position,Vec3 delta,float yaw,float pitch,boolean onGround,
            Vec3 firstGood,Vec3 lastGood,int connectionTick,int teleportId,
            int receivedMoves,int knownMoves,boolean awaitingTeleport){
        boolean finite(){
            return finite(position)&&finite(delta)&&finite(firstGood)&&finite(lastGood)
                &&Float.isFinite(yaw)&&Float.isFinite(pitch);
        }
        private static boolean finite(Vec3 point){
            return Double.isFinite(point.x)&&Double.isFinite(point.y)&&Double.isFinite(point.z);
        }
    }
    record NativeMotion(NativeState before,NativeState after){}

    /** Bounded passive returns from only the pre-submit checks actually evaluated. */
    static final class InputGuards {
        private static final int LIMIT=32;
        final Map<String,Boolean> returns=new LinkedHashMap<>();
        String phase="",firstFalse="";int errors;
        boolean check(String name,java.util.function.BooleanSupplier original){
            phase=name;
            try{return observe("result",original.getAsBoolean());}finally{phase="";}
        }
        boolean observe(String name,boolean result){
            try{
                String key=phase+"."+name;
                if(!returns.containsKey(key)&&returns.size()>=LIMIT){errors++;return result;}
                returns.merge(key,result,(before,after)->before&&after);
                if(!result&&firstFalse.isEmpty())firstFalse=key;
            }catch(RuntimeException failure){errors++;}
            return result;
        }
    }

    private NpcNativeMotionObservation(NativeSocietyNpcAegisAcquisitionGameTests.Fixture fixture){
        this.fixture=fixture;this.connection=fixture.hunter.player.connection;
        for(String name:PROTOCOL_FIELDS)try{
            var field=ServerGamePacketListenerImpl.class.getDeclaredField(name);
            field.setAccessible(true);protocolFields.put(name,field);
        }catch(ReflectiveOperationException|RuntimeException failure){unavailableFields.put(name,failure.getClass().getSimpleName());}
    }
    static NpcNativeMotionObservation watch(NativeSocietyNpcAegisAcquisitionGameTests.Fixture fixture){
        var value=new NpcNativeMotionObservation(fixture);
        try{
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,PlayerTickEvent.Pre.class,value.pre);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,PlayerTickEvent.Post.class,value.post);
        }catch(RuntimeException failure){value.errors++;value.removeListeners();}
        return value;
    }
    private boolean active(){return !closed&&thread==Thread.currentThread()&&fixture.stage==4
        &&fixture.hunter.player.connection==connection;}
    private void pre(PlayerTickEvent.Pre event){
        if(event.getEntity()!=fixture.hunter.player||!active())return;
        pendingNativeMotion=null;pendingNativePre=null;
        try{preTicks++;pendingPre=snapshot();pendingNativePre=readNativeState();}
        catch(IllegalAccessException|RuntimeException failure){errors++;pendingPre=Map.of();}
    }
    private void post(PlayerTickEvent.Post event){
        if(event.getEntity()!=fixture.hunter.player||!active())return;
        try{
            postTicks++;var after=snapshot();
            boolean changed=!pendingPre.isEmpty()&&!pendingPre.get("position").equals(after.get("position"));
            if(changed)positionChangingTicks++;
            lastPair=Map.of("pre",pendingPre,"post",after,"position_changed_within_native_tick",changed);
            if(pendingNativePre!=null)pendingNativeMotion=new NativeMotion(pendingNativePre,readNativeState());
        }catch(IllegalAccessException|RuntimeException failure){errors++;pendingNativeMotion=null;}
        finally{pendingPre=Map.of();pendingNativePre=null;}
    }
    NativeMotion consumeNativeMotion(){
        if(!active())return null;
        var value=pendingNativeMotion;pendingNativeMotion=null;
        if(value!=null)consumedInputs++;
        return value;
    }
    NativeState currentNativeState(){
        if(!active())return null;
        try{return readNativeState();}catch(IllegalAccessException|RuntimeException failure){errors++;return null;}
    }
    private NativeState readNativeState()throws IllegalAccessException{
        var player=fixture.hunter.player;var connection=player.connection;
        return new NativeState(player.getUUID(),player.level().dimension(),player.level().getGameTime(),player.tickCount,
            player.position(),player.getDeltaMovement(),player.getYRot(),player.getXRot(),player.onGround(),
            new Vec3(protocol("firstGoodX").getDouble(connection),protocol("firstGoodY").getDouble(connection),protocol("firstGoodZ").getDouble(connection)),
            new Vec3(protocol("lastGoodX").getDouble(connection),protocol("lastGoodY").getDouble(connection),protocol("lastGoodZ").getDouble(connection)),
            protocol("tickCount").getInt(connection),protocol("awaitingTeleport").getInt(connection),
            protocol("receivedMovePacketCount").getInt(connection),protocol("knownMovePacketCount").getInt(connection),
            protocol("awaitingPositionFromClient").get(connection)!=null);
    }
    private Field protocol(String name){
        var field=protocolFields.get(name);
        if(field==null)throw new IllegalStateException("Missing native motion observation field: "+name);
        return field;
    }
    void input(long now,NativeMotion motion,NativeState before,NativeState after,boolean submitted,boolean admitted,String reason){
        input(now,motion,before,after,submitted,admitted,reason,null);
    }
    void input(long now,NativeMotion motion,NativeState before,NativeState after,boolean submitted,boolean admitted,String reason,InputGuards guards){
        if(!active())return;
        if(submitted)submittedInputs++;
        if(admitted)admittedInputs++;else rejectedInputs++;
        try{
            var row=new LinkedHashMap<String,Object>();row.put("fixture_game_time",now);
            row.put("submitted",submitted);row.put("admitted",admitted);row.put("reason",reason);
            if(guards!=null){
                row.put("original_pre_submit_guard_returns",Map.copyOf(guards.returns));
                row.put("first_false_pre_submit_guard",guards.firstFalse);
                row.put("pre_submit_guard_observer_errors",guards.errors);errors+=guards.errors;
            }
            row.put("native_pre",vector(motion.before().position()));row.put("native_post",vector(motion.after().position()));
            row.put("native_angles",Map.of("pre",List.of(motion.before().yaw(),motion.before().pitch()),
                "post",List.of(motion.after().yaw(),motion.after().pitch())));
            row.put("native_game_time",motion.after().gameTime());row.put("native_connection_tick",motion.after().connectionTick());
            row.put("native_on_ground",motion.after().onGround());
            if(before!=null)row.put("before_submission",inputState(before));
            if(after!=null)row.put("after_submission",inputState(after));
            lastInput=Map.copyOf(row);if(firstInput.isEmpty())firstInput=lastInput;
        }catch(RuntimeException failure){errors++;}
    }
    private static Map<String,Object> inputState(NativeState state){
        return Map.of("position",vector(state.position()),"last_good",vector(state.lastGood()),
            "connection_tick",state.connectionTick(),"teleport_id",state.teleportId(),
            "awaiting_teleport",state.awaitingTeleport(),"received_moves",state.receivedMoves(),"known_moves",state.knownMoves(),
            "yaw",state.yaw(),"pitch",state.pitch(),"on_ground",state.onGround());
    }
    void recovery(long now,String kind){
        if(!active())return;
        try{
            var row=new LinkedHashMap<String,Object>();
            row.put("sample",++recoverySamples);row.put("fixture_game_time",now);
            row.put("combat_elapsed_ticks",now-fixture.stageTick);row.put("kind",kind);
            row.put("after_original_recovery",snapshot());row.put("latest_completed_native_tick",lastPair);
            var original=fixture.groundRecoveryObservation;
            if(original!=null){
                row.put("original_guard_returns",Map.copyOf(original.guards));
                row.put("original_first_false_guard",original.firstFailure);
                row.put("original_last_false_guard",original.lastFailure);
                row.put("original_pickable_query",original.pickables);
            }
            lastRecovery=Map.copyOf(row);
            if(firstRecovery.isEmpty())firstRecovery=lastRecovery;
        }catch(RuntimeException failure){errors++;}
    }
    private Map<String,Object> snapshot(){
        var player=fixture.hunter.player;var row=new LinkedHashMap<String,Object>();
        row.put("game_time",player.level().getGameTime());row.put("player_tick",player.tickCount);
        row.put("position",vector(player.position()));row.put("bounds",box(player.getBoundingBox()));
        row.put("delta",vector(player.getDeltaMovement()));row.put("on_ground",player.onGround());
        row.put("yaw",player.getYRot());row.put("pitch",player.getXRot());
        row.put("no_physics",player.noPhysics);row.put("no_gravity",player.isNoGravity());
        row.put("pushable",player.isPushable());row.put("controlled_by_local_instance",player.isControlledByLocalInstance());
        row.put("has_impulse",player.hasImpulse);row.put("hurt_marked",player.hurtMarked);
        row.put("horizontal_collision",player.horizontalCollision);row.put("vertical_collision",player.verticalCollision);
        row.put("ground_recovery_required",fixture.groundRecoveryRequired);
        row.put("pending_ground_transition",fixture.altarGroundTransition!=null);
        row.put("pending_supported_fall",fixture.altarFallRecovery!=null);
        row.put("last_fixture_navigation_tick",fixture.lastNavigationTick);
        var boss=fixture.boss;
        if(boss!=null){
            row.put("boss_position",vector(boss.position()));row.put("boss_bounds",box(boss.getBoundingBox()));
            row.put("boss_delta",vector(boss.getDeltaMovement()));
            row.put("boss_overlap",boss.getBoundingBox().intersects(player.getBoundingBox()));
            row.put("boss_pickable",boss.isPickable());row.put("boss_pushable",boss.isPushable());
            if(boss instanceof Mob mob)row.put("boss_no_ai",mob.isNoAi());
        }
        var protocol=new LinkedHashMap<String,Object>();
        for(var entry:protocolFields.entrySet())try{
            Object value=entry.getValue().get(player.connection);
            protocol.put(entry.getKey(),value==null?"none":value instanceof Vec3 point?vector(point):value);
        }catch(IllegalAccessException|RuntimeException failure){protocol.put(entry.getKey(),"unavailable");errors++;}
        row.put("protocol_field_reads",protocol);return Map.copyOf(row);
    }
    private static List<Double> vector(Vec3 value){return List.of(value.x,value.y,value.z);}
    private static List<Double> box(AABB value){return List.of(value.minX,value.minY,value.minZ,value.maxX,value.maxY,value.maxZ);}
    private void removeListeners(){
        // Attempt both removals even if the first registration or removal failed.
        try{NeoForge.EVENT_BUS.unregister(pre);}catch(RuntimeException failure){errors++;}
        try{NeoForge.EVENT_BUS.unregister(post);}catch(RuntimeException failure){errors++;}
    }
    @Override public void close(){
        if(closed)return;closed=true;removeListeners();
        pendingNativeMotion=null;pendingNativePre=null;
        try{
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("diagnostic_only",true);
            row.put("scope","native_player_tick_and_original_npc_altar_recovery");
            row.put("source_commit",System.getenv().getOrDefault("EXACT_SOURCE",System.getenv().getOrDefault("GITHUB_SHA","local")));
            row.put("fresh_world_run",fixture.runId==null?"":fixture.runId.toString());
            row.put("player",fixture.hunter.player.getStringUUID());row.put("boss",fixture.boss==null?"":fixture.boss.getStringUUID());
            row.put("native_combat_tick_limit",10_000);row.put("byte_limit",BYTE_LIMIT);
            row.put("pre_ticks",preTicks);row.put("post_ticks",postTicks);row.put("position_changing_native_ticks",positionChangingTicks);
            row.put("recovery_samples",recoverySamples);row.put("observer_errors",errors);row.put("unavailable_protocol_fields",unavailableFields);
            row.put("first_recovery",firstRecovery);row.put("last_recovery",lastRecovery);
            row.put("consumed_native_inputs",consumedInputs);row.put("submitted_native_inputs",submittedInputs);
            row.put("admitted_native_inputs",admittedInputs);row.put("rejected_native_inputs",rejectedInputs);
            row.put("first_native_input",firstInput);row.put("last_native_input",lastInput);
            row.put("pre_submit_guards","original_short_circuit_order; unevaluated_guards_absent");
            byte[] bytes=(new Gson().toJson(row)+"\n").getBytes(StandardCharsets.UTF_8);
            if(bytes.length>BYTE_LIMIT)throw new IllegalStateException("native motion observation exceeds sixteen KiB");
            Files.write(Path.of("npc-native-motion-observation.json"),bytes);
            LogUtils.getLogger().info("HG_NPC_NATIVE_MOTION_OBSERVATION bytes={} recoveries={} native_ticks={} position_changes={} errors={}",
                bytes.length,recoverySamples,postTicks,positionChangingTicks,errors);
        }catch(Exception failure){LogUtils.getLogger().warn("HG_NPC_NATIVE_MOTION_UNAVAILABLE {}",failure.getClass().getSimpleName());}
    }
}
