package com.huntersandgates.test;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import net.solocraft.api.skill.AbilityExecutor;

/** Test-only observation of calls the original Arsenal playthrough actually makes.
 * No admission, payment, collision or controller authority is invoked here. */
public final class ArsenalCastObservation {
    private static final Gson JSON=new Gson();
    private static final int MAX_CASTS=6,MAX_EVENTS=64,MAX_BYTES=64*1024;
    private static final ThreadLocal<Scope> ACTIVE=new ThreadLocal<>();
    private static final System.Logger LOG=System.getLogger(ArsenalCastObservation.class.getName());
    private final ServerPlayer owner;
    private final Deque<JsonObject> casts=new ArrayDeque<>();
    private int total,completed,dropped,errors;

    public ArsenalCastObservation(ServerPlayer owner){this.owner=owner;}
    public Scope begin(String ability,int outcomes,double manaBefore,LivingEntity witness){
        var scope=new Scope(this,ACTIVE.get());ACTIVE.set(scope);total++;
        try{
            scope.row.addProperty("ordinal",total);scope.row.addProperty("ability",ability);
            scope.row.addProperty("outcomes_before",outcomes);scope.row.addProperty("mana_before",manaBefore);
            scope.row.addProperty("first_or_second_pinning",ability.equals("arsenal_pinning_lances")&&(outcomes==7||outcomes==8));
            scope.row.add("owner_before",body(owner));scope.row.add("original_witness",body(witness));
        }catch(RuntimeException failure){unavailable(failure);}
        return scope;
    }
    public static final class Scope implements AutoCloseable {
        private final ArsenalCastObservation observation;private final Scope previous;
        private final JsonObject row=new JsonObject(),counts=new JsonObject();
        private final Deque<JsonObject> events=new ArrayDeque<>();
        private int seen,dropped;private boolean closed;
        private Scope(ArsenalCastObservation observation,Scope previous){this.observation=observation;this.previous=previous;}
        public void returned(boolean handled){
            try{row.addProperty("registry_call_returned",true);row.addProperty("registry_handled",handled);}
            catch(RuntimeException failure){observation.unavailable(failure);}
        }
        @Override public void close(){
            if(closed)return;closed=true;if(previous==null)ACTIVE.remove();else ACTIVE.set(previous);
            try{
                row.add("owner_after",body(observation.owner));row.addProperty("events_seen",seen);
                row.addProperty("events_dropped",dropped);row.add("actual_call_counts",counts);
                row.add("events",JSON.toJsonTree(events));observation.completed++;
                observation.casts.addLast(row);
                while(observation.casts.size()>MAX_CASTS)observation.dropOldestNonfocus();
                observation.write();
            }catch(RuntimeException failure){observation.unavailable(failure);}
        }
    }
    public static boolean active(Entity actor){var scope=ACTIVE.get();return scope!=null&&!scope.closed&&scope.observation.owner==actor;}
    public static void event(String point,Object... values){
        var scope=ACTIVE.get();if(scope==null||scope.closed)return;
        try{
            int count=scope.counts.has(point)?scope.counts.get(point).getAsInt():0;scope.counts.addProperty(point,count+1);
            scope.seen++;var row=new JsonObject();row.addProperty("point",point);
            row.addProperty("tick",scope.observation.owner.level().getGameTime());
            for(int i=0;i+1<values.length;i+=2){
                Object value=values[i+1];if(value instanceof String text)value=text.substring(0,Math.min(512,text.length()));
                row.add((String)values[i],JSON.toJsonTree(value));
            }
            scope.events.addLast(row);if(scope.events.size()>MAX_EVENTS){scope.events.removeFirst();scope.dropped++;}
        }catch(RuntimeException failure){scope.observation.unavailable(failure);}
    }
    public static void guard(Entity actor,String point,boolean result){if(active(actor))event(point,"result",result);}
    public static void context(AbilityExecutor.AbilityContext context,String point,boolean executorReturned){
        if(!active(context.player()))return;
        try{event(point,"executor_returned",executorReturned,"ability",context.ability().id().toString(),
                "execution_modifier",context.executionModifierUsed(),"stage_reached",context.stageReached(),
                "accepted_target_count",context.acceptedTargetCount());}
        catch(RuntimeException failure){ACTIVE.get().observation.unavailable(failure);}
    }
    public static void message(Entity actor,Component text,boolean overlay){
        if(!active(actor))return;
        try{event("native_message","text",text.getString(),"overlay",overlay);}
        catch(RuntimeException failure){ACTIVE.get().observation.unavailable(failure);}
    }
    public static List<Double> vector(Vec3 p){return List.of(p.x,p.y,p.z);}
    public static List<Double> box(AABB b){return List.of(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ);}
    private static JsonObject body(LivingEntity entity){
        var row=new JsonObject();if(entity==null){row.addProperty("present",false);return row;}
        row.addProperty("present",true);row.addProperty("uuid",entity.getUUID().toString());
        row.addProperty("alive",entity.isAlive());row.addProperty("removed",entity.isRemoved());
        row.addProperty("removal_reason",String.valueOf(entity.getRemovalReason()));
        row.addProperty("health",entity.getHealth());row.addProperty("hurt_time",entity.hurtTime);
        row.addProperty("death_time",entity.deathTime);row.addProperty("iframes",entity.invulnerableTime);
        row.addProperty("tick_count",entity.tickCount);row.addProperty("game_tick",entity.level().getGameTime());
        row.addProperty("spectator",entity.isSpectator());row.add("position",JSON.toJsonTree(vector(entity.position())));
        row.add("velocity",JSON.toJsonTree(vector(entity.getDeltaMovement())));
        row.addProperty("dimension",entity.level().dimension().location().toString());
        return row;
    }
    private void write(){
        try{
            var document=new JsonObject();document.addProperty("schema",1);document.addProperty("kind","native_arsenal_cast_observation");
            document.addProperty("source_commit",System.getenv().getOrDefault("GITHUB_SHA","unattributed-local"));
            String folder=Path.of("").toAbsolutePath().normalize().getFileName().toString();
            String profile=switch(folder){case "gametest-world"->"full";case "gametest-without-society"->"without-society";default->"other";};
            document.addProperty("runtime_directory",folder);document.addProperty("observation_file_profile",profile);
            document.addProperty("test","earnedWeaponRolesLeadToPaidReturningAutonomyWithoutRankOrSystemGrants");
            document.addProperty("scope","Original playthrough registry calls in the recorded runtime directory only; actual guard returns, no replayed admission queries or gameplay changes.");
            document.addProperty("owner",owner.getUUID().toString());document.addProperty("original_timeout_ticks",25000);
            document.addProperty("original_quiet_ticks",590);document.addProperty("cast_limit",MAX_CASTS);document.addProperty("event_limit",MAX_EVENTS);
            document.addProperty("retention","First and second Pinning Lances plus at most four most recent other casts; oldest nonfocus calls removed first.");
            document.addProperty("total_casts",total);document.addProperty("completed_casts",completed);document.addProperty("observer_errors",errors);
            byte[] bytes;
            while(true){
                document.addProperty("dropped_casts",dropped);document.add("casts",JSON.toJsonTree(casts));
                bytes=(JSON.toJson(document)+"\n").getBytes(StandardCharsets.UTF_8);if(bytes.length<=MAX_BYTES)break;
                if(casts.size()>3){dropOldestNonfocus();continue;}
                var last=casts.stream().max(Comparator.comparingInt(c->c.getAsJsonArray("events").size())).orElseThrow();var events=last.getAsJsonArray("events");
                if(events.isEmpty())throw new IllegalStateException("Single bounded Arsenal observation exceeds byte cap");
                events.remove(0);last.addProperty("events_dropped",last.get("events_dropped").getAsInt()+1);
            }
            Path output=Path.of("..","modern-native-evidence",profile+"-arsenal-cast-observation.json");Files.createDirectories(output.getParent());Files.write(output,bytes);
            LOG.log(System.Logger.Level.INFO,"HG_NATIVE_ARSENAL_CAST_OBSERVATION casts="+completed+" retained="+casts.size()+" bytes="+bytes.length);
        }catch(Exception failure){unavailable(failure);}
    }
    private void dropOldestNonfocus(){
        var oldest=casts.stream().filter(c->!c.get("first_or_second_pinning").getAsBoolean()).findFirst().orElse(casts.getFirst());
        casts.remove(oldest);dropped++;
    }
    private void unavailable(Exception failure){
        errors++;if(errors<=4)LOG.log(System.Logger.Level.WARNING,"HG_NATIVE_ARSENAL_CAST_OBSERVATION_UNAVAILABLE "+failure.getClass().getName());
    }
}
