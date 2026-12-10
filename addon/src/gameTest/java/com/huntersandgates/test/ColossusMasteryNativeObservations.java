package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.power.PowerCombat;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.solocraft.api.HunterMana;

/** Read-only original encounter observations. Never submits hits, upkeep, commands or movement. */
final class ColossusMasteryNativeObservations {
    private static final int SNAPSHOTS=192,DAMAGE_EVENTS=128,BYTES=2*1024*1024;
    private final GameTestHelper h;
    private final ServerPlayer owner;
    private final Supplier<Mob> target;
    private final DoubleSupplier initialMaximum;
    private final List<Map<String,Object>> snapshots=new ArrayList<>(),damageEvents=new ArrayList<>();
    private final Consumer<LivingDamageEvent.Post> damageObserver=this::damage;
    private final long began;
    private long captureNanos,lastSample=Long.MIN_VALUE;
    private int omittedSnapshots,omittedDamage;
    private boolean closed,registered;

    ColossusMasteryNativeObservations(GameTestHelper h,ServerPlayer owner,Supplier<Mob> target,DoubleSupplier initialMaximum){
        this.h=h;this.owner=owner;this.target=target;this.initialMaximum=initialMaximum;began=h.getLevel().getGameTime();
        try{NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,damageObserver);registered=true;}
        catch(RuntimeException failure){snapshots.add(Map.of("observer_registration_error",failure.getClass().getName()));}
        h.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo info){}
            @Override public void testPassed(GameTestInfo info,GameTestRunner runner){finish("framework_passed");}
            @Override public void testFailed(GameTestInfo info,GameTestRunner runner){finish("framework_failed_or_timed_out");}
            @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){finish("framework_rerun_requested");}
        });
    }
    void tick(){
        long now=h.getLevel().getGameTime();
        if(!closed&&(lastSample==Long.MIN_VALUE||now-lastSample>=20)){lastSample=now;capture("native_20_tick_sample");}
    }
    void capture(String stage){
        if(closed)return;long started=System.nanoTime();
        var row=new LinkedHashMap<String,Object>();row.put("stage",stage);
        row.put("game_test_tick",h.getTick());row.put("native_game_tick",h.getLevel().getGameTime());
        row.put("native_server_tick",h.getLevel().getServer().getTickCount());row.put("elapsed_native_ticks",h.getLevel().getGameTime()-began);
        row.put("owner",read(()->entity(owner)));row.put("current_target",read(()->entity(target.get())));
        row.put("mana",read(()->{double maximum=initialMaximum.getAsDouble();return Map.of("current",HunterMana.current(owner),"original_initial_maximum",maximum,"free",HunterMana.isFree(owner),
                "summon_cost_at_original_maximum",ColossusSkillRules.summonCost(maximum),"upkeep_cost_at_original_maximum",ColossusCombatController.cost(maximum,1));}));
        row.put("effective_earned_limit","unobserved: native eligibility may populate progression caches; stored roster and challenge are retained below");
        row.put("saved_roster",read(()->owner.hasData(ColossusRecoveryStore.STATE)?bounded(owner.getData(ColossusRecoveryStore.STATE)):null));
        row.put("effective_settings",read(()->bounded(invoke(ColossusRecoveryStore.class,"settings",new Class<?>[]{ServerPlayer.class},owner))));
        row.put("session",read(this::session));
        row.put("nearby_entities",read(()->{
            var nearby=h.getLevel().getEntitiesOfClass(LivingEntity.class,owner.getBoundingBox().inflate(28),e->e!=owner&&e.isAlive())
                    .stream().sorted(Comparator.comparingDouble(owner::distanceToSqr)).toList();
            return Map.of("entities",nearby.stream().limit(16).map(this::entity).toList(),"omitted",Math.max(0,nearby.size()-16));
        }));
        row.put("candidate_scope","Raw nearby native entities only; hostile selection is not repeated because its predicates initialize persistent data");
        long elapsed=System.nanoTime()-started;captureNanos+=elapsed;row.put("capture_nanos",elapsed);
        if(snapshots.size()==SNAPSHOTS){snapshots.remove(1);omittedSnapshots++;}
        snapshots.add(row);
    }
    private Object session() throws ReflectiveOperationException{
        var sessions=(Map<?,?>)field(ColossusSessions.class,"ACTIVE");Object session=sessions.get(owner);if(session==null)return null;
        var row=new LinkedHashMap<String,Object>();var generation=(UUID)field(session,"generation");
        row.put("generation",generation.toString());Object combatState=((Map<?,?>)field(PowerCombat.class,"STATES")).get(owner);
        row.put("existing_power_state",combatState==null?null:stored(combatState,"session","retiring"));
        row.put("same_level",field(session,"level")==owner.level());row.put("selected_slot",field(session,"selected"));
        var proof=(ColossusMastery)field(session,"challenge");
        if(proof==null)row.put("challenge",null);else{
            var state=new LinkedHashMap<String,Object>();long now=h.getLevel().getGameTime();
            long[] hit=((long[])field(proof,"lastHit")).clone(),paid=((long[])field(proof,"lastPaid")).clone();
            state.put("stage",proof.stage());state.put("required_seconds",proof.requiredSeconds());state.put("required_hits",proof.requiredHits());state.put("required_targets",proof.requiredTargets());
            state.put("paid_seconds",((int[])field(proof,"paid")).clone());state.put("qualifying_hits",((int[])field(proof,"hits")).clone());
            state.put("last_qualifying_hit_ticks",hit);state.put("last_credited_upkeep_ticks",paid);state.put("recent_combat_ticks",ColossusMastery.RECENT_COMBAT_TICKS);
            state.put("recent_hit_gate",List.of(hit[0]>=0&&now>=hit[0]&&now-hit[0]<=ColossusMastery.RECENT_COMBAT_TICKS,hit[1]>=0&&now>=hit[1]&&now-hit[1]<=ColossusMastery.RECENT_COMBAT_TICKS));
            state.put("targets",((Set<?>)field(proof,"targets")).stream().limit(5).map(Object::toString).toList());state.put("complete",proof.complete());row.put("challenge",state);
        }
        var anchors=(ColossusLeaseAnchor[])field(session,"anchors");var sources=new ArrayList<Object>();
        for(int slot=0;slot<Math.min(3,anchors.length);slot++){
            var anchor=anchors[slot];if(anchor==null){sources.add(null);continue;}
            var source=new LinkedHashMap<String,Object>();source.put("slot",slot);source.put("entity",entity(anchor));
            source.put("ability",anchor.sourceAbility());source.put("family",anchor.sourceFamily());source.put("body_committed",field(anchor,"bodyCommitted"));
            source.put("effective_authorization","unobserved: fundedActive/leaseValid/combatReady can reevaluate and cache progression; existing operands only");
            Object funding=field(anchor,"funding");source.put("funding",funding==null?null:funding(funding));
            Object execution=field(anchor,"execution");Object lease=execution==null?null:field(execution,"lease");
            source.put("execution_present",execution!=null);source.put("lease_operands",lease==null?null:stored(lease,"owner","session","nativeCastIdentity","abilityId","family"));
            source.put("closing",field(anchor,"closing"));source.put("awaiting_rebuild",field(anchor,"awaitingRebuild"));
            var body=(ColossusBody)field(anchor,"body");source.put("body",body(body));sources.add(source);
        }
        row.put("sources",sources);row.put("sources_omitted",Math.max(0,anchors.length-3));
        Object runtime=field(session,"runtime");if(runtime==null)row.put("runtime",null);else{
            var state=new LinkedHashMap<String,Object>();state.put("closed",field(runtime,"closed"));state.put("advancing",field(runtime,"advancing"));
            var combat=(ColossusCombatController)field(runtime,"combat");state.put("last_advance_tick",field(combat,"lastTick"));
            state.put("pending_paid_upkeep_receipts",((List<?>)field(combat,"paidUpkeep")).stream().limit(3).map(Object::toString).toList());
            state.put("receipt_scope","Unconsumed original controller receipt list at observation; empty after takePaidUpkeep is not evidence of nonpayment");
            var slots=(Object[])field(combat,"slots");var values=new ArrayList<Object>();
            for(int slot=0;slot<Math.min(3,slots.length);slot++){
                var current=slots[slot];var item=new LinkedHashMap<String,Object>();item.put("slot",slot);item.put("body",text(field(current,"body")));
                item.put("upkeep_at",field(current,"upkeepAt"));item.put("ready_at",field(current,"readyAt"));item.put("command",text(field(current,"command")));
                item.put("cooldowns",((long[])field(current,"cooldowns")).clone());item.put("pending",ticket((ColossusCombatController.Ticket)field(current,"pending")));values.add(item);
            }
            state.put("slots",values);state.put("slots_omitted",Math.max(0,slots.length-3));row.put("runtime",state);
        }
        return row;
    }
    private Object body(ColossusBody body) throws ReflectiveOperationException{
        if(body==null)return null;var row=new LinkedHashMap<String,Object>();row.put("entity",entity(body));
        var frame=body.visualFrame();row.put("native_phase",frame.getString("phase"));row.put("phase_until",frame.getLong("until"));
        row.put("facing",List.of(frame.getDouble("look_x"),frame.getDouble("look_y"),frame.getDouble("look_z")));
        for(String name:List.of("lastDrive","showUntil","assemblyUntil","command","attackTarget","markedTarget")){
            Object value=field(body,name);row.put(name,value instanceof Number?value:text(value));
        }
        row.put("guard_position",point((Vec3)field(body,"guardPosition")));row.put("pending_attack",ticket((ColossusCombatController.Ticket)field(body,"attack")));
        var mob=target.get();if(mob!=null){
            var contact=new LinkedHashMap<String,Object>();contact.put("distance_squared",body.distanceToSqr(mob));contact.put("owner_target_distance_squared",owner.distanceToSqr(mob));
            contact.put("target_policy","unobserved: native target/ally/mastery/reach predicates initialize persistent data; target identity/tags and geometry are retained separately");
            contact.put("line_of_sight_and_standability","unobserved: collision queries may promote a native block entity; existing positions, bounds, facing and chunk residency only");
            contact.put("shared_exposure",read(()->{
                Object values=((Map<?,?>)field(com.huntersandgates.formation.FormationCombatBudget.class,"HITS")).get(owner);
                if(!(values instanceof Map<?,?> hits))return Map.of("owner_entry_present",false);
                var exposure=new LinkedHashMap<String,Object>();exposure.put("owner_entry_present",true);exposure.put("stored_victim_count",hits.size());
                exposure.put("target_last_hit_tick",hits.get(mob.getUUID()));exposure.put("minimum_native_separation_ticks",10);exposure.put("native_expiry_ticks",100);
                exposure.put("scope","Existing map read only; mayHit is deliberately not invoked because it creates/prunes entries");return exposure;
            }));
            row.put("current_target_contact",contact);
        }
        return row;
    }
    private Object entity(Entity entity){
        if(entity==null)return null;var row=new LinkedHashMap<String,Object>();row.put("uuid",entity.getUUID().toString());row.put("entity_id",entity.getId());
        row.put("type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());row.put("position",point(entity.position()));row.put("velocity",point(entity.getDeltaMovement()));
        row.put("alive",entity.isAlive());row.put("removed",entity.isRemoved());row.put("no_gravity",entity.isNoGravity());row.put("native_tick_count",entity.tickCount);
        var box=entity.getBoundingBox();row.put("bounds",List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ));
        row.put("full_chunk_now",h.getLevel().getChunkSource().getChunkNow(entity.chunkPosition().x,entity.chunkPosition().z)!=null);
        if(entity instanceof LivingEntity living){row.put("health",living.getHealth());row.put("maximum_health",living.getMaxHealth());row.put("absorption",living.getAbsorptionAmount());row.put("invulnerable_time",living.invulnerableTime);}
        if(entity instanceof Mob mob){row.put("target",mob.getTarget()==null?null:mob.getTarget().getUUID().toString());row.put("target_is_owner",mob.getTarget()==owner);row.put("no_ai",mob.isNoAi());}
        row.put("existing_persistent_tags",read(()->{
            Field field=Entity.class.getDeclaredField("persistentData");field.setAccessible(true);
            var tag=(net.minecraft.nbt.CompoundTag)field.get(entity);
            return tag==null?Map.of("present",false):Map.of("present",true,"summoner",bounded(tag.getString("huntersgates_summoner")),"farm_tag",tag.getBoolean("huntersgates_mastery_farm"));
        }));return row;
    }
    private void damage(LivingDamageEvent.Post event){
        if(closed||event.getSource().getEntity()!=owner||!(event.getSource().getDirectEntity() instanceof ColossusBody body))return;
        var row=new LinkedHashMap<String,Object>();row.put("native_game_tick",h.getLevel().getGameTime());row.put("game_test_tick",h.getTick());
        row.put("scope","Original LivingDamageEvent.Post inside native hurt; Colossus confirmedHit executes only after hurt returns");
        row.put("body",body.getUUID().toString());row.put("target",event.getEntity().getUUID().toString());row.put("current_scripted_target",event.getEntity()==target.get());
        row.put("native_new_damage",event.getNewDamage());row.put("health_at_event",event.getEntity().getHealth());
        row.put("target_entity_at_event",read(()->entity(event.getEntity())));
        if(damageEvents.size()==DAMAGE_EVENTS){damageEvents.remove(1);omittedDamage++;}damageEvents.add(row);
    }
    void finish(String stage){
        if(closed)return;capture(stage);closed=true;if(registered){
            try{NeoForge.EVENT_BUS.unregister(damageObserver);}catch(RuntimeException failure){System.out.println("HG_COLOSSUS_MASTERY_OBSERVER_CLEANUP_UNAVAILABLE "+failure.getClass().getName());}registered=false;
        }
        try{
            var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("status","diagnostic_only");report.put("case","firstCertificateRequiresRealPaidCombatAndPersistsAfterDismissal");
            report.put("source_commit",bounded(System.getenv("GITHUB_SHA")));report.put("terminal_stage",stage);report.put("snapshot_reads_are_not_atomic",true);
            report.put("scope","Original native entities, damage events and private challenge/scheduler fields read without writes; no hit, payment, clock, movement, command, threshold or assertion changed");
            report.put("original_timeout_ticks",1600);report.put("original_assertion_tick",1530);report.put("sample_interval_ticks",20);
            report.put("limits",Map.of("snapshots",SNAPSHOTS,"damage_events",DAMAGE_EVENTS,"bytes",BYTES,"source_slots",3,"nearby_entities",16));
            report.put("capture_nanos",captureNanos);report.put("damage_events",damageEvents);report.put("damage_events_omitted",omittedDamage);
            report.put("snapshots",snapshots);report.put("snapshots_omitted",omittedSnapshots);report.put("runtime_class_sha256",classHashes());
            var gson=new GsonBuilder().setPrettyPrinting().serializeNulls().create();byte[] bytes=gson.toJson(report).getBytes(StandardCharsets.UTF_8);
            while(bytes.length>BYTES&&snapshots.size()>2){snapshots.remove(1);report.put("snapshots_omitted",++omittedSnapshots);bytes=gson.toJson(report).getBytes(StandardCharsets.UTF_8);}
            if(bytes.length>BYTES){System.out.println("HG_COLOSSUS_MASTERY_OBSERVATIONS_OMITTED byte_limit="+BYTES+" actual="+bytes.length);return;}
            var file=h.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("colossus-mastery-evidence/first-certificate.json");Files.createDirectories(file.getParent());Files.write(file,bytes);
            System.out.println("HG_COLOSSUS_MASTERY_OBSERVATIONS snapshots="+snapshots.size()+" omitted="+omittedSnapshots+" damage="+damageEvents.size()+" damage_omitted="+omittedDamage);
        }catch(Exception failure){System.out.println("HG_COLOSSUS_MASTERY_OBSERVATIONS_UNAVAILABLE "+failure.getClass().getName());}
    }
    private static Map<String,Object> classHashes(){
        var result=new LinkedHashMap<String,Object>();for(var type:List.of(ColossusMasteryNativeGameTests.class,ColossusMasteryNativeObservations.class,ColossusMastery.class,ColossusSessions.class,ColossusBody.class,ColossusLeaseAnchor.class,ColossusCombatController.class))
            result.put(type.getName(),read(()->{try(var stream=type.getResourceAsStream("/"+type.getName().replace('.','/')+".class")){
                if(stream==null)return "unavailable";byte[] bytes=stream.readNBytes(1024*1024+1);if(bytes.length>1024*1024)return "byte_limit";
                return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}}));return result;
    }
    private static Object ticket(ColossusCombatController.Ticket ticket){return ticket==null?null:Map.of("source",ticket.body.toString(),"attack",ticket.attack.name(),"strike_tick",ticket.strikeTick,"manual",ticket.manual);}
    private static Object funding(Object funding)throws ReflectiveOperationException{
        var row=new LinkedHashMap<String,Object>();row.put("state",text(field(funding,"state")));row.put("committed",field(funding,"committed"));
        Object frame=field(funding,"frame");row.put("original_frame",stored(frame,"session","eventId","payment","paid","fixedPlayerMana","open","executing","executed","spent","cooldown","managedCommitted"));return row;
    }
    private static Map<String,Object> stored(Object target,String...names)throws ReflectiveOperationException{
        var row=new LinkedHashMap<String,Object>();for(String name:names){Object value=field(target,name);row.put(name,value instanceof Number||value instanceof Boolean?value:text(value));}return row;
    }
    private static Object point(Vec3 value){return value==null?null:List.of(value.x,value.y,value.z);}
    private static String text(Object value){return value==null?null:bounded(value);}
    private static String bounded(Object value){if(value==null)return null;String text=value.toString();return text.length()<=256?text:text.substring(0,256)+"[omitted]";}
    @FunctionalInterface private interface Read{Object get()throws Exception;}
    private static Object read(Read read){try{return read.get();}catch(Exception failure){return Map.of("read_error",failure.getClass().getName());}}
    private static Object field(Object target,String name)throws ReflectiveOperationException{
        Class<?> type=target instanceof Class<?> value?value:target.getClass();
        for(Class<?> current=type;current!=null;current=current.getSuperclass())try{
            Field field=current.getDeclaredField(name);field.setAccessible(true);return field.get(target instanceof Class<?>?null:target);
        }catch(NoSuchFieldException absent){/* Only existing declared fields are inspected. */}
        throw new NoSuchFieldException(type.getName()+"."+name);
    }
    private static Object invoke(Object target,String name,Class<?>[] types,Object...args)throws ReflectiveOperationException{
        Class<?> type=target instanceof Class<?> value?value:target.getClass();Method method=type.getDeclaredMethod(name,types);method.setAccessible(true);return method.invoke(target instanceof Class<?>?null:target,args);
    }
}
