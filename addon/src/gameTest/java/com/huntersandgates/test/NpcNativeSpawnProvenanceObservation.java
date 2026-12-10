package com.huntersandgates.test;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/**
 * Test-only provenance from the original native Summon/Rally insertion calls.
 * This does not grant dungeon membership or change a native body, tag or action.
 */
public final class NpcNativeSpawnProvenanceObservation {
    public static final int BYTE_LIMIT=64*1024, FIRST_ROWS=8, LAST_ROWS=24;
    public static final int MAX_SUCCESSFUL_CHILDREN=256, MAX_IDENTITIES=512, MAX_CHAIN=16, MAX_ATTEMPTS=2048;
    private static final ThreadLocal<Scope> ACTIVE=new ThreadLocal<>();
    private NpcNativeSpawnProvenanceObservation(){}

    public record NativeOrigin(boolean runtimeSpawn,String instance,String encounter,String marker,boolean abilityAdd) {
        private boolean complete(){return runtimeSpawn&&!instance.isBlank()&&!encounter.isBlank()&&!marker.isBlank();}
        private boolean absent(){return !runtimeSpawn&&instance.isBlank()&&encounter.isBlank()&&marker.isBlank();}
        private Map<String,Object> facts(){return Map.of("runtime_spawn",runtimeSpawn,"instance",instance,
                "encounter",encounter,"marker",marker,"ability_add",abilityAdd);}
    }
    public record Witness(boolean observed,String reason,NativeOrigin rootOrigin,Map<String,Object> facts) {}
    private record Body(UUID uuid,int entityId,String type,NativeOrigin origin,boolean exactLoaded,boolean removed) {
        private Map<String,Object> facts(){return Map.of("uuid",uuid.toString(),"entity_id",entityId,
                "type",type,"native_origin",origin.facts(),"exact_loaded",exactLoaded,"removed",removed);}
    }
    private record Anchor(Entity body,UUID uuid,NativeOrigin origin) {}
    private record Node(long sequence,String abilityClass,long tick,Entity caster,Entity child,Body casterBefore,
                        Body childBefore,Anchor anchor,Node parent,int depth) {}

    /** Opaque token of one already scheduled native invocation; never invokes that operation. */
    public static final class Attempt {
        private final Scope scope;
        private final long sequence,tick;
        private final String abilityClass;
        private final Entity caster,child;
        private final Body casterBefore,childBefore;
        private final Anchor anchor;
        private final Node parent;
        private final int depth;
        private final String originReason;
        private boolean completed;
        private Attempt(Scope scope,long sequence,long tick,String abilityClass,Entity caster,Entity child,
                        Body casterBefore,Body childBefore,Anchor anchor,Node parent,int depth,String originReason){
            this.scope=scope;this.sequence=sequence;this.tick=tick;this.abilityClass=abilityClass;
            this.caster=caster;this.child=child;this.casterBefore=casterBefore;this.childBefore=childBefore;
            this.anchor=anchor;this.parent=parent;this.depth=depth;this.originReason=originReason;
        }
    }

    /** Open before the original confirmation/generation, on the original dungeon server thread. */
    public static Scope open(ServerLevel dungeon,UUID freshRun){
        var value=new Scope(Objects.requireNonNull(dungeon),Objects.requireNonNull(freshRun));
        var previous=ACTIVE.get();
        if(previous!=null&&!previous.closed){
            previous.error("overlapping_fixture_scope");value.error("overlapping_fixture_scope");
        }else if(!value.server.isSameThread()){
            value.error("scope_opened_off_server_thread");
        }else ACTIVE.set(value);
        return value;
    }

    /** Hooks are observational and must never replace the original call, return or exception. */
    public static Attempt begin(String abilityClass,ServerLevel level,Entity caster,Entity child){
        Scope scope=null;
        try{
            scope=ACTIVE.get();
            if(scope==null||scope.closed||level!=scope.level)return null;
            return scope.before(abilityClass,caster,child);
        }catch(Throwable failure){
            if(scope!=null){scope.unobservedCalls++;poison(scope,"before_observation_failed");}
            return null;
        }
    }
    public static void returned(Attempt attempt,boolean inserted){
        if(attempt==null)return;
        try{attempt.scope.finished(attempt,inserted,null);}
        catch(Throwable failure){poison(attempt.scope,"return_observation_failed");}
    }
    public static void threw(Attempt attempt,Throwable originalFailure){
        if(attempt==null)return;
        try{attempt.scope.finished(attempt,false,originalFailure);}
        catch(Throwable failure){poison(attempt.scope,"throw_observation_failed");}
    }
    private static void poison(Scope scope,String reason){
        // Set the primitive fail-closed flag before any diagnostic allocation.
        scope.invalid=true;
        try{scope.error(reason);}catch(Throwable ignored){}
    }

    public static final class Scope implements AutoCloseable {
        private final ServerLevel level;
        private final MinecraftServer server;
        private final Thread thread=Thread.currentThread();
        private final UUID freshRun;
        private final IdentityHashMap<Entity,UUID> identities=new IdentityHashMap<>();
        private final Map<UUID,Entity> uuidOwners=new HashMap<>();
        private final IdentityHashMap<Entity,Node> children=new IdentityHashMap<>();
        private final List<Map<String,Object>> first=new ArrayList<>();
        private final Deque<Map<String,Object>> last=new ArrayDeque<>();
        private UUID instance;
        private volatile boolean closed,invalid;
        private boolean overflowed;
        private long calls,attempts,events,returnedTrue,returnedFalse,thrown,unobservedCalls,lookups,witnessedLookups;
        private int errors,inFlight,maximumDepth;
        private String firstFailure="",lastLookupReason="not_queried";
        private Scope(ServerLevel level,UUID freshRun){this.level=level;this.server=level.getServer();this.freshRun=freshRun;}
        private boolean owner(){return Thread.currentThread()==thread&&server.isSameThread()&&level.getServer()==server;}
        private void error(String reason){invalid=true;errors++;if(firstFailure.isEmpty())firstFailure=reason;}
        private void overflow(String reason){overflowed=true;invalid=true;if(firstFailure.isEmpty())firstFailure=reason;}

        /** Idempotent for the one original instance; rebinding never transfers authority. */
        public void bind(UUID originalInstance){
            if(closed||!owner()){error("instance_binding_outside_original_scope");return;}
            if(originalInstance==null){error("missing_original_instance");return;}
            if(instance==null)instance=originalInstance;
            else if(!instance.equals(originalInstance))error("original_instance_rebound");
        }
        public boolean healthy(){return !closed&&!invalid&&!overflowed&&errors==0&&instance!=null&&owner();}
        private void remember(Entity entity,UUID uuid){
            var prior=identities.get(entity);var owner=uuidOwners.get(uuid);
            if((prior!=null&&!prior.equals(uuid))||(owner!=null&&owner!=entity)){
                error("original_body_or_uuid_replaced");return;
            }
            if(prior==null){
                if(identities.size()>=MAX_IDENTITIES){overflow("identity_map_limit");return;}
                identities.put(entity,uuid);uuidOwners.put(uuid,entity);
            }
        }
        private Body body(Entity entity){
            var origin=origin(entity);var uuid=entity.getUUID();
            return new Body(uuid,entity.getId(),text(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(),256),
                    origin,entity.level()==level&&level.getEntity(uuid)==entity,entity.isRemoved());
        }
        private Attempt before(String abilityClass,Entity caster,Entity child){
            calls++;
            if(!owner()){error("insertion_outside_original_server_thread");unobservedCalls++;return null;}
            if(invalid){unobservedCalls++;return null;}
            if(attempts>=MAX_ATTEMPTS){overflow("attempt_limit");unobservedCalls++;return null;}
            if(caster==null||child==null||caster.level()!=level||child.level()!=level){
                error("insertion_operands_outside_original_level");unobservedCalls++;return null;
            }
            var casterBefore=body(caster);var childBefore=body(child);
            remember(caster,casterBefore.uuid());remember(child,childBefore.uuid());
            long sequence=++attempts;Anchor anchor=null;Node parent=null;int depth=1;
            String originReason="no_observed_native_origin_anchor";
            if(!casterBefore.exactLoaded()||casterBefore.removed())originReason="caster_not_exact_loaded_at_original_call";
            else if(casterBefore.origin().complete()){
                anchor=new Anchor(caster,casterBefore.uuid(),casterBefore.origin());originReason="captured_native_origin";
            }else if(casterBefore.origin().absent()){
                var observed=children.get(caster);
                if(observed!=null&&observed.child()==caster&&observed.childBefore().uuid().equals(casterBefore.uuid())
                        &&observed.anchor()!=null){
                    parent=observed;anchor=observed.anchor();depth=observed.depth()+1;originReason="observed_successful_parent_chain";
                }
            }else originReason="partial_or_conflicting_caster_origin";
            maximumDepth=Math.max(maximumDepth,depth);
            if(depth>MAX_CHAIN)overflow("observed_parent_chain_limit");
            var attempt=new Attempt(this,sequence,level.getGameTime(),text(abilityClass,256),caster,child,
                    casterBefore,childBefore,anchor,parent,depth,originReason);
            inFlight++;return attempt;
        }
        private void finished(Attempt a,boolean inserted,Throwable failure){
            if(a.scope!=this||a.completed){error("duplicate_or_foreign_insertion_completion");return;}
            a.completed=true;inFlight--;
            if(closed){error("insertion_completed_after_scope_close");return;}
            if(!owner()){error("insertion_completion_off_original_thread");return;}
            if(failure!=null){thrown++;invalid=true;if(firstFailure.isEmpty())firstFailure="original_insertion_threw";}
            else if(inserted)returnedTrue++;else returnedFalse++;
            boolean exactAfter=failure==null&&inserted&&a.child.level()==level
                    &&a.child.getUUID().equals(a.childBefore.uuid())&&level.getEntity(a.childBefore.uuid())==a.child
                    &&!a.child.isRemoved();
            boolean retained=false;
            if(failure==null&&inserted&&exactAfter&&!a.childBefore.exactLoaded()
                    &&a.childBefore.origin().abilityAdd()&&!invalid){
                if(children.containsKey(a.child))error("same_original_child_inserted_twice");
                else if(children.size()>=MAX_SUCCESSFUL_CHILDREN)overflow("successful_child_map_limit");
                else{
                    children.put(a.child,new Node(a.sequence,a.abilityClass,a.tick,a.caster,a.child,
                            a.casterBefore,a.childBefore,a.anchor,a.parent,a.depth));
                    retained=true;
                }
            }
            var row=new LinkedHashMap<String,Object>();
            row.put("attempt",a.sequence);row.put("native_game_time",a.tick);row.put("ability_runtime_class",a.abilityClass);
            row.put("caster_before",a.casterBefore.facts());row.put("child_before",a.childBefore.facts());
            row.put("original_outcome",failure==null?(inserted?"returned_true":"returned_false"):"threw");
            if(failure==null)row.put("original_return",inserted);
            else row.put("original_exception_class",text(failure.getClass().getName(),256));
            row.put("exact_original_child_loaded_after_return",exactAfter);
            row.put("successful_original_child_retained",retained);row.put("origin_reason",a.originReason);
            row.put("parent_attempt",a.parent==null?0:a.parent.sequence());row.put("chain_depth",a.depth);
            row.put("captured_root",anchorFacts(a.anchor));row.put("scope_invalid",invalid);
            retain(row);
        }

        /** A captured chain is evidence only; the fixture still validates its actual native origin records. */
        public Witness lookup(Entity candidate){
            lookups++;Node node=candidate==null?null:children.get(candidate);String reason;
            try{
                if(closed)reason="scope_closed";
                else if(!owner()){error("lookup_off_original_server_thread");reason="wrong_scope_thread";}
                else if(invalid||overflowed||errors!=0)reason="observer_failed_closed";
                else if(instance==null)reason="original_instance_not_bound";
                else if(candidate==null)reason="no_candidate";
                else if(node==null)reason="no_successful_insertion_observed_for_exact_child";
                else if(candidate!=node.child()||!candidate.getUUID().equals(node.childBefore().uuid()))
                    reason="original_child_identity_changed";
                else if(candidate.level()!=level||level.getEntity(node.childBefore().uuid())!=candidate||candidate.isRemoved())
                    reason="original_child_not_exact_loaded";
                else if(node.anchor()==null)reason="no_captured_native_origin_anchor";
                else if(!node.anchor().origin().complete())reason="incomplete_captured_native_origin";
                else if(!instance.toString().equals(node.anchor().origin().instance()))reason="different_original_instance";
                else if(!unchangedChain(node))reason="captured_parent_identity_changed";
                else reason="observed_original_insertion";
                boolean observed=reason.equals("observed_original_insertion");
                if(observed)witnessedLookups++;
                lastLookupReason=reason;
                return witness(candidate,node,observed,reason);
            }catch(Throwable failure){
                poison(this,"lookup_observation_failed");
                return witness(candidate,node,false,"observer_failed_closed");
            }
        }
        private boolean unchangedChain(Node value){
            int count=0;
            for(var node=value;node!=null;node=node.parent()){
                if(++count>MAX_CHAIN||!node.child().getUUID().equals(node.childBefore().uuid())
                        ||!node.caster().getUUID().equals(node.casterBefore().uuid())
                        ||node.parent()!=null&&node.parent().child()!=node.caster())return false;
            }
            return value.anchor().body().getUUID().equals(value.anchor().uuid())&&count==value.depth();
        }
        private Witness witness(Entity candidate,Node node,boolean observed,String reason){
            var facts=new LinkedHashMap<String,Object>();
            facts.put("observed",observed);facts.put("reason",reason);facts.put("scope_healthy",healthy());
            facts.put("overflowed",overflowed);facts.put("observer_errors",errors);facts.put("first_scope_failure",firstFailure);
            facts.put("original_instance_bound",instance==null?"":instance.toString());
            facts.put("candidate",candidate==null?"":candidate.getStringUUID());
            facts.put("successful_original_insertion_observed",node!=null);
            facts.put("original_insertion_outcome",node==null?"unobserved_for_exact_child":"returned_true");
            facts.put("exact_child_reference",node!=null&&candidate==node.child());
            facts.put("attempt",node==null?0:node.sequence());facts.put("chain_depth",node==null?0:node.depth());
            facts.put("captured_root",node==null?Map.of("present",false):anchorFacts(node.anchor()));
            var chain=new ArrayList<Map<String,Object>>();
            for(var n=node;n!=null&&chain.size()<MAX_CHAIN;n=n.parent()){
                chain.add(Map.of("attempt",n.sequence(),"ability_runtime_class",n.abilityClass(),"native_game_time",n.tick(),
                        "caster",n.casterBefore().uuid().toString(),"child",n.childBefore().uuid().toString(),
                        "caster_origin",n.casterBefore().origin().facts(),"child_origin",n.childBefore().origin().facts(),
                        "original_return",true));
            }
            facts.put("observed_parent_chain",List.copyOf(chain));
            return new Witness(observed,reason,node==null||node.anchor()==null?null:node.anchor().origin(),
                    Collections.unmodifiableMap(facts));
        }
        private void retain(Map<String,Object> row){
            events++;var copy=Collections.unmodifiableMap(new LinkedHashMap<>(row));
            if(first.size()<FIRST_ROWS)first.add(copy);
            else{if(last.size()==LAST_ROWS)last.removeFirst();last.addLast(copy);}
        }
        @Override public void close(){
            if(closed)return;
            if(!owner())error("scope_closed_off_original_thread");
            if(inFlight!=0)error("scope_closed_with_unfinished_original_calls");
            closed=true;if(ACTIVE.get()==this)ACTIVE.remove();
            try{
                var result=new LinkedHashMap<String,Object>();
                result.put("schema",1);result.put("scope","original_native_summon_rally_spawn_provenance");
                result.put("source_commit",System.getenv().getOrDefault("EXACT_SOURCE",System.getenv().getOrDefault("GITHUB_SHA","local")));result.put("full_acceptance",false);
                result.put("fresh_world_run",freshRun.toString());result.put("dimension",level.dimension().location().toString());
                result.put("original_instance",instance==null?"":instance.toString());result.put("owner_thread",text(thread.getName(),128));
                result.put("scope_healthy",!invalid&&!overflowed&&errors==0&&instance!=null);result.put("observer_errors",errors);
                result.put("overflowed",overflowed);result.put("first_scope_failure",firstFailure);
                result.put("calls_seen",calls);result.put("captured_attempts",attempts);result.put("unobserved_calls",unobservedCalls);
                result.put("original_true_returns",returnedTrue);result.put("original_false_returns",returnedFalse);result.put("original_throws",thrown);
                result.put("unfinished_calls",inFlight);result.put("successful_child_records",children.size());
                result.put("exact_identity_records",identities.size());result.put("maximum_chain_depth",maximumDepth);
                result.put("lookups",lookups);result.put("witnessed_lookups",witnessedLookups);result.put("last_lookup_reason",lastLookupReason);
                result.put("byte_limit",BYTE_LIMIT);result.put("first_row_limit",FIRST_ROWS);result.put("last_row_limit",LAST_ROWS);
                result.put("successful_child_limit",MAX_SUCCESSFUL_CHILDREN);result.put("identity_limit",MAX_IDENTITIES);
                result.put("chain_limit",MAX_CHAIN);result.put("attempt_limit",MAX_ATTEMPTS);result.put("events_seen",events);
                var rows=new ArrayList<>(first);rows.addAll(last);int removed=0;byte[] bytes;
                while(true){
                    result.put("events",rows);result.put("retained_events",rows.size());result.put("omitted_events",events-rows.size());
                    result.put("rows_removed_for_byte_limit",removed);
                    bytes=(new Gson().toJson(result)+"\n").getBytes(StandardCharsets.UTF_8);
                    if(bytes.length<=BYTE_LIMIT)break;
                    // Preserve first and last actual outcomes; excess middle rows carry no authority.
                    if(rows.size()<=2)throw new IllegalStateException("Bounded provenance metadata exceeds limit");
                    rows.remove(Math.min(FIRST_ROWS,rows.size()-2));removed++;
                }
                Files.write(Path.of("npc-native-spawn-provenance-observation.json"),bytes);
                LogUtils.getLogger().info("HG_NPC_NATIVE_SPAWN_PROVENANCE attempts={} inserted={} false={} throws={} healthy={}",
                        attempts,returnedTrue,returnedFalse,thrown,!invalid&&!overflowed&&errors==0&&instance!=null);
            }catch(Throwable failure){
                invalid=true;
                try{LogUtils.getLogger().warn("HG_NPC_NATIVE_SPAWN_PROVENANCE_UNAVAILABLE cause={}",failure.getClass().getSimpleName());}
                catch(Throwable ignored){}
            }finally{children.clear();identities.clear();uuidOwners.clear();first.clear();last.clear();}
        }
    }
    private static NativeOrigin origin(Entity entity){
        var data=entity.getPersistentData();
        return new NativeOrigin(data.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG),
                text(data.getString(DungeonMobLevelAdapter.INSTANCE_TAG),128),
                text(data.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG),128),
                text(data.getString(DungeonMobLevelAdapter.MARKER_TAG),128),
                data.getBoolean("slrdungeons_ability_add"));
    }
    private static Map<String,Object> anchorFacts(Anchor anchor){
        return anchor==null?Map.of("present",false):Map.of("present",true,"original_body",anchor.uuid().toString(),
                "native_origin_at_original_call",anchor.origin().facts());
    }
    private static String text(String value,int limit){
        if(value==null||value.length()>limit)throw new IllegalStateException("Unbounded native provenance metadata");
        return value;
    }
}
