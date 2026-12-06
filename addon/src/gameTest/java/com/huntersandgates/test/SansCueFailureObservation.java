package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.families.sans.SansRemoteCues;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Inspects existing warning records only after the original single canAffect call fails. */
final class SansCueFailureObservation {
    private static final int MAX_BYTES=64*1024, MAX_SEEN=64, MAX_HISTORY=16, MAX_DELIVERED=16;
    private SansCueFailureObservation() {}

    static void failed(GameTestHelper h,PowerConstructEntity source,ServerPlayer target,int slot) {
        try {
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("kind","sans_remote_cue_guard_failure_v1");
            row.put("source_commit",text(System.getenv("GITHUB_SHA")));row.put("frozen_can_affect",false);
            row.put("scope","Passive state and clock reads after the original single canAffect call; no authority query, tracking refresh, publish, packet, world work or time advancement");
            row.put("state_scope","Not an executed-branch trace; snapshot reads are not atomic and any derived geometry is post-guard observation only");
            row.put("original_callback_delay_ticks",7);row.put("original_test_timeout_ticks",90);
            row.put("game_test_tick",h.getTick());row.put("game_time",h.getLevel().getGameTime());
            row.put("server_tick",h.getLevel().getServer().getTickCount());row.put("requested_slot",slot);
            row.put("refresh_ticks",SansRemoteCues.REFRESH);row.put("expiry_ticks",SansRemoteCues.EXPIRES);
            row.put("source",entity(source));row.put("target",entity(target));
            row.put("same_level",source.level()==target.level());
            row.put("source_visual_age",source.visualAge());row.put("source_charge_ticks",source.chargeTicks());
            row.put("source_render_admitted_flag",source.renderAdmitted());
            row.put("source_internal_age",read(()->field(PowerConstructEntity.class,"age").get(source)));
            row.put("source_internal_slot",read(()->field(PowerConstructEntity.class,"slot").get(source)));
            row.put("source_eye_distance_squared",number(source.position().distanceToSqr(target.getEyePosition())));
            row.put("target_eye",point(target.getEyePosition()));
            row.put("connection_present",target.connection!=null);
            row.put("channel_admission_reevaluated",false);
            row.put("channel_scope","Original hasChannel may create native fallback channel sets; this diagnostic does not invoke it");
            row.put("tracking_contains_target_post_guard",read(()->{
                Object tracked=((Map<?,?>)field(SansRemoteCues.class,"TRACKING").get(null)).get(source);
                return tracked instanceof Set<?> viewers&&viewers.contains(target.getUUID());
            }));
            AABB targetBounds=target.getBoundingBox();
            row.put("geometry_target_bounds",box(targetBounds));
            row.put("existing_warning_state",read(()->state(source,target,slot,targetBounds)));
            emit(row);
        } catch(Exception failure) {
            System.out.println("HG_SANS_REMOTE_CUE_FAILURE_UNAVAILABLE "+text(failure));
        }
    }

    private static Object state(PowerConstructEntity source,ServerPlayer target,int slot,AABB targetBounds)throws ReflectiveOperationException {
        Object state=((Map<?,?>)field(SansRemoteCues.class,"SOURCES").get(null)).get(source);
        if(state==null)return null;
        var row=new LinkedHashMap<String,Object>();
        row.put("published_game_time",value(state,"published"));
        Object frame=value(state,"frame");
        row.put("current_frame",frame instanceof SansRemoteCues.Snapshot current?frame(current,slot,targetBounds):null);
        var audience=(Map<?,?>)value(state,"audience");
        Object currentSeen=audience.get(target.getUUID());
        row.put("target_seen_present",currentSeen!=null);
        if(currentSeen instanceof Map<?,?> seen) {
            var rows=new ArrayList<Object>();int scanned=0;
            for(var entry:seen.entrySet()) {
                if(scanned>=MAX_SEEN)break;scanned++;
                var item=new LinkedHashMap<String,Object>();
                item.put("slot",value(entry.getKey(),"index"));item.put("began_game_time",value(entry.getKey(),"began"));
                item.put("first_game_time",value(entry.getValue(),"first"));item.put("last_game_time",value(entry.getValue(),"last"));
                rows.add(item);
            }
            row.put("seen_entries",rows);row.put("seen_size",seen.size());row.put("seen_scan_limit",MAX_SEEN);row.put("seen_truncated",seen.size()>scanned);
        }
        var deliveries=(Map<?,?>)value(state,"deliveries");
        Object targetDeliveries=deliveries.get(target.getUUID());
        row.put("target_deliveries_present",targetDeliveries!=null);
        var retainedTicks=new ArrayList<Long>();
        boolean deliveredComplete=false;
        if(targetDeliveries instanceof Collection<?> delivered) {
            int scanned=0;
            for(Object tick:delivered) {
                if(scanned>=MAX_DELIVERED)break;scanned++;
                retainedTicks.add((Long)tick);
            }
            deliveredComplete=scanned==delivered.size();
            row.put("delivered_ticks",retainedTicks);row.put("delivered_size",delivered.size());
            row.put("delivered_scan_limit",MAX_DELIVERED);row.put("delivered_truncated",!deliveredComplete);
        }
        var history=(Collection<?>)value(state,"history");
        var frames=new ArrayList<Object>();int scanned=0;
        for(Object old:history) {
            if(scanned>=MAX_HISTORY)break;scanned++;
            if(old instanceof SansRemoteCues.Snapshot previous) {
                var item=frame(previous,slot,targetBounds);
                item.put("tick_in_retained_deliveries",retainedTicks.contains(previous.tick()));
                item.put("delivery_membership_complete",deliveredComplete);
                frames.add(item);
            }
        }
        row.put("history",frames);row.put("history_size",history.size());row.put("history_scan_limit",MAX_HISTORY);row.put("history_truncated",history.size()>scanned);
        return row;
    }

    private static Map<String,Object> frame(SansRemoteCues.Snapshot snapshot,int slot,AABB targetBounds) {
        var row=new LinkedHashMap<String,Object>();
        row.put("source",snapshot.source().toString());row.put("entity_id",snapshot.entityId());
        row.put("owner",snapshot.owner().toString());row.put("world",snapshot.world().toString());
        row.put("tick",snapshot.tick());row.put("ability",snapshot.ability());row.put("node_count",snapshot.nodes().size());
        var nodes=new ArrayList<Object>();
        // Snapshot construction enforces at most64 nodes and unique slots; only the requested slot is retained.
        for(var node:snapshot.nodes())if(node.slot()==slot) {
            var item=new LinkedHashMap<String,Object>();
            item.put("slot",node.slot());item.put("age",node.age());item.put("began_game_time",snapshot.tick()-node.age());
            item.put("charge",node.charge());item.put("kind",node.kind());item.put("width",number(node.width()));
            item.put("origin",point(node.origin()));item.put("direction",point(node.direction()));
            item.put("length",number(node.length()));item.put("preview_length",number(node.previewLength()));
            item.put("preview_end",point(node.previewEnd()));
            AABB volume=targetBounds.inflate(.7*node.width());
            item.put("inflated_target_bounds",box(volume));
            item.put("post_guard_contains_origin",volume.contains(node.origin()));
            item.put("post_guard_preview_clip",volume.clip(node.origin(),node.previewEnd()).isPresent());
            item.put("post_guard_bone_box_intersects",node.kind()==PowerConstructEntity.BONE
                    &&volume.intersects(new AABB(node.origin().add(-.75,0,-.75),node.origin().add(.75,2.5,.75))));
            var rays=new ArrayList<Object>();
            // Original node validation bounds continuations to two.
            for(var ray:node.continuations()) {
                var leg=new LinkedHashMap<String,Object>();leg.put("start",point(ray.start()));leg.put("end",point(ray.end()));
                leg.put("post_guard_contains_start",volume.contains(ray.start()));leg.put("post_guard_clip",volume.clip(ray.start(),ray.end()).isPresent());rays.add(leg);
            }
            item.put("continuations",rays);nodes.add(item);
        }
        row.put("requested_slot_nodes",nodes);
        return row;
    }

    private static Map<String,Object> entity(Entity entity) {
        var row=new LinkedHashMap<String,Object>();row.put("uuid",entity.getUUID().toString());row.put("id",entity.getId());
        row.put("dimension",entity.level().dimension().location().toString());row.put("tick_count",entity.tickCount);
        row.put("alive",entity.isAlive());row.put("removed",entity.isRemoved());row.put("added_to_level",entity.isAddedToLevel());
        row.put("position",point(entity.position()));row.put("bounds",box(entity.getBoundingBox()));
        if(entity.level() instanceof ServerLevel level)row.put("same_native_uuid_body",level.getEntity(entity.getUUID())==entity);
        return row;
    }
    private static List<Object> point(Vec3 p){return List.of(number(p.x),number(p.y),number(p.z));}
    private static List<Object> box(AABB b){return List.of(number(b.minX),number(b.minY),number(b.minZ),number(b.maxX),number(b.maxY),number(b.maxZ));}
    private static Object number(double n){return Double.isFinite(n)?n:Double.toString(n);}
    private static String text(Object value){String s=String.valueOf(value);return s.length()<=256?s:s.substring(0,256);}
    private static Field field(Class<?> type,String name)throws ReflectiveOperationException{Field f=type.getDeclaredField(name);f.setAccessible(true);return f;}
    private static Object value(Object object,String name)throws ReflectiveOperationException{return field(object.getClass(),name).get(object);}
    @FunctionalInterface private interface Read {Object get()throws Exception;}
    private static Object read(Read reader){try{return reader.get();}catch(Exception failure){return Map.of("read_error",text(failure));}}

    private static void emit(Map<String,Object> row)throws Exception {
        String json=new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(row)+"\n";
        byte[] bytes=json.getBytes(StandardCharsets.UTF_8);
        if(bytes.length>MAX_BYTES){System.out.println("HG_SANS_REMOTE_CUE_FAILURE_UNAVAILABLE byte_limit="+MAX_BYTES+" actual_bytes="+bytes.length);return;}
        try {
            Path cwd=Path.of("").toAbsolutePath().normalize();
            String profile=switch(cwd.getFileName().toString()) {case "gametest-world"->"full";case "gametest-without-society"->"without-society";default->null;};
            if(profile!=null) {
                Path output=cwd.getParent().resolve("modern-native-evidence");Files.createDirectories(output);
                Files.write(output.resolve(profile+"-sans-cue-failure-observation.json"),bytes);
            } else System.out.println("HG_SANS_REMOTE_CUE_FAILURE_FILE_UNAVAILABLE unexpected_working_directory");
        } catch(Exception failure){System.out.println("HG_SANS_REMOTE_CUE_FAILURE_FILE_UNAVAILABLE "+text(failure));}
        System.out.println("HG_SANS_REMOTE_CUE_FAILURE_BEGIN");System.out.print(json);System.out.println("HG_SANS_REMOTE_CUE_FAILURE_END");
    }
}
