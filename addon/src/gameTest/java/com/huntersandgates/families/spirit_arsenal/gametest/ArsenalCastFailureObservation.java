package com.huntersandgates.families.spirit_arsenal.gametest;

import com.google.gson.GsonBuilder;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.power.PowerCombat;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Passive failure context; never repeats the native cast or an admission query. */
final class ArsenalCastFailureObservation {
    private static final int MAX_BYTES=32*1024, MAX_SHARED=512, MAX_EXAMPLES=16;
    private ArsenalCastFailureObservation() {}

    static void failed(GameTestHelper h, ServerPlayer actor, LivingEntity witness, String ability,
            int outcomes, double before, boolean nativeCastReturned, boolean cooldown,
            double checkedMana, double checkedCost, String originalMessage) {
        try {
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("kind","arsenal_native_cast_failure_v1");
            row.put("source_commit",text(System.getenv("GITHUB_SHA")));
            row.put("frozen_guard_pass",false);row.put("original_assertion",originalMessage);
            row.put("scope","Actual original cast return and short-circuit guard operands; remaining fields are passive post-guard state after original message evaluation, not replayed admission or a refusal trace");
            row.put("original_test_timeout_ticks",25000);
            row.put("original_outcome_delay_ticks",110);row.put("original_quiet_delay_ticks",590);
            row.put("game_test_tick",h.getTick());row.put("game_time",h.getLevel().getGameTime());
            row.put("server_tick",h.getLevel().getServer().getTickCount());
            row.put("ability",ability);row.put("completed_outcome_callbacks",outcomes);
            row.put("precast_learning_and_expired_cooldown_guard_passed",true);
            row.put("native_cast_returned",nativeCastReturned);row.put("original_postcast_cooldown",cooldown);
            row.put("original_payment_operands_evaluated",cooldown);
            row.put("mana_before_cast",number(before));
            row.put("original_checked_mana",cooldown?number(checkedMana):null);
            row.put("original_checked_cost",cooldown?number(checkedCost):null);
            row.put("actor",entity(actor));row.put("witness",entity(witness));
            row.put("existing_combat_state",read(()->combatState(actor)));
            row.put("shared_constructs",read(()->shared(actor)));
            row.put("inventory_scope","Existing tracked sets only; no native world query, no validity/lease/capacity reevaluation; counts may include removed entries except where the original assertion message already pruned them");
            emit(row);
        } catch (Exception failure) {
            System.out.println("HG_ARSENAL_CAST_FAILURE_UNAVAILABLE "+text(failure));
        }
    }

    private static Object combatState(ServerPlayer actor) throws ReflectiveOperationException {
        Object state=((Map<?,?>)field(PowerCombat.class,"STATES").get(null)).get(actor);
        if(state==null)return null;
        var row=new LinkedHashMap<String,Object>();
        row.put("session",text(value(state,"session")));row.put("retiring",value(state,"retiring"));
        var counts=new LinkedHashMap<String,Object>();
        for(String name:List.of("constructs","effects","formations","fields","armaments","decoys"))
            counts.put(name,((Set<?>)value(state,name)).size());
        row.put("tracked_counts_after_original_message",counts);
        var armaments=(Set<?>)value(state,"armaments");
        var examples=new ArrayList<Object>();int scanned=0;
        for(Object candidate:armaments) {
            if(scanned>=MAX_EXAMPLES)break;scanned++;
            if(candidate instanceof PowerArmamentEntity armament)examples.add(armament(armament));
        }
        row.put("armament_examples",examples);row.put("armament_entries_scanned",scanned);
        row.put("armament_scan_limit",MAX_EXAMPLES);row.put("armament_scan_truncated",armaments.size()>scanned);
        return row;
    }

    private static Object shared(ServerPlayer actor) throws ReflectiveOperationException {
        var all=(Set<?>)field(PowerCombat.class,"SHARED_CONSTRUCTS").get(null);
        AABB region=actor.getBoundingBox().inflate(128);
        int scanned=0,inRegion=0,armamentNodes=0;
        var examples=new ArrayList<Object>();
        for(Object candidate:all) {
            if(scanned>=MAX_SHARED)break;scanned++;
            if(!(candidate instanceof Entity entity)||entity.level()!=actor.level()||entity.isRemoved()
                    ||!region.intersects(entity.getBoundingBox()))continue;
            inRegion++;
            if(entity instanceof PowerArmamentEntity armament) {
                armamentNodes+=armament.nodeCount();
                if(examples.size()<MAX_EXAMPLES)examples.add(armament(armament));
            }
        }
        var row=new LinkedHashMap<String,Object>();
        row.put("set_size",all.size());row.put("scan_limit",MAX_SHARED);row.put("scanned",scanned);
        row.put("scan_truncated",all.size()>scanned);row.put("live_same_level_intersecting_region",inRegion);
        row.put("observed_armament_nodes",armamentNodes);row.put("region",box(region));
        row.put("armament_examples",examples);row.put("example_limit",MAX_EXAMPLES);
        return row;
    }

    private static Map<String,Object> armament(PowerArmamentEntity armament) {
        var row=entity(armament);
        row.put("ability",armament.sourceAbility());row.put("mode",armament.mode());
        row.put("visual_owner",armament.visualOwner().map(Object::toString).orElse(null));
        row.put("nodes",armament.nodeCount());row.put("visual_age",armament.visualAge());
        return row;
    }

    private static Map<String,Object> entity(Entity entity) {
        if(entity==null)return null;
        var row=new LinkedHashMap<String,Object>();
        row.put("uuid",entity.getUUID().toString());row.put("id",entity.getId());
        row.put("class",entity.getClass().getName());row.put("dimension",entity.level().dimension().location().toString());
        row.put("tick_count",entity.tickCount);row.put("removed",entity.isRemoved());
        row.put("alive",entity.isAlive());row.put("added_to_level",entity.isAddedToLevel());
        row.put("position",point(entity.position()));row.put("bounds",box(entity.getBoundingBox()));
        row.put("velocity",point(entity.getDeltaMovement()));row.put("on_ground",entity.onGround());
        if(entity instanceof LivingEntity living) {
            row.put("health",number(living.getHealth()));row.put("eye",point(living.getEyePosition()));
        }
        if(entity instanceof ServerPlayer player) {
            row.put("spectator",player.isSpectator());row.put("connection_present",player.connection!=null);
        }
        if(entity.level() instanceof ServerLevel level) {
            row.put("same_native_uuid_body",level.getEntity(entity.getUUID())==entity);
        }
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
        if(bytes.length>MAX_BYTES){System.out.println("HG_ARSENAL_CAST_FAILURE_UNAVAILABLE byte_limit="+MAX_BYTES+" actual_bytes="+bytes.length);return;}
        try {
            Path cwd=Path.of("").toAbsolutePath().normalize();
            String profile=switch(cwd.getFileName().toString()) {case "gametest-world"->"full";case "gametest-without-society"->"without-society";default->null;};
            if(profile!=null) {
                Path output=cwd.getParent().resolve("modern-native-evidence");Files.createDirectories(output);
                Files.write(output.resolve(profile+"-arsenal-cast-failure-observation.json"),bytes);
            } else System.out.println("HG_ARSENAL_CAST_FAILURE_FILE_UNAVAILABLE unexpected_working_directory");
        } catch(Exception failure){System.out.println("HG_ARSENAL_CAST_FAILURE_FILE_UNAVAILABLE "+text(failure));}
        System.out.println("HG_ARSENAL_CAST_FAILURE_BEGIN");System.out.print(json);System.out.println("HG_ARSENAL_CAST_FAILURE_END");
    }
}
