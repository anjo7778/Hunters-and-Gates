package com.huntersandgates.families.gate_of_babylon.gametest;

import com.huntersandgates.families.gate_of_babylon.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.solocraft.api.HunterMana;

/** Native matrix owns skill invocation, progression invariants and player/NPC payment. */
public final class TreasuryNativeProbe implements FamilyGameTestProbe {
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    private static final int MAX_FAILURE_BYTES=64*1024;
    private static final int MAX_TIMELINE_SAMPLES=20, SAMPLE_SPACING=5, MAX_DAMAGE_EVENTS=16;
    // Context is a value record: cleanupScope constructs an equivalent Context
    // before capture, rather than retaining this exact record instance.
    private final Map<Context,Trace> traces=new HashMap<>();
    private static final class Before {float targetHealth;Wolf ally;TreasuryController treasury;Arrow threat;Trace trace;}
    @Override public void cleanup(Context context){var trace=traces.remove(context);if(trace!=null)trace.close();var damage=damageTraces.remove(context.actor());if(damage!=null)damage.close();var rain=rainTraces.remove(context.actor());if(rain!=null)rain.close();}
    /** Disposable evidence listeners only; all gameplay remains in the original cast/85-tick harness. */
    private static final class Trace {
        final Context context;final Before before;final long started;
        final List<Map<String,Object>> timeline=new ArrayList<>(),damage=new ArrayList<>();
        final Consumer<ServerTickEvent.Post> ticks;
        final Consumer<LivingDamageEvent.Post> damages;
        long lastSample;int damageEventsSeen;boolean sampled,closed,ticksRegistered,damageRegistered;
        String observationError="none";
        Trace(Context context,Before before){
            this.context=context;this.before=before;started=context.helper().getLevel().getGameTime();
            ticks=event->{if(!closed&&event.getServer()==context.helper().getLevel().getServer())sample();};
            damages=this::damage;
        }
        void start(){
            try{
                ticksRegistered=true;NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ServerTickEvent.Post.class,ticks);
                damageRegistered=true;NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,damages);
                sample();
            }catch(RuntimeException|LinkageError failure){failed(failure);}
        }
        boolean inWindow(){long now=context.helper().getLevel().getGameTime();return now>=started&&now-started<=85;}
        void sample(){
            if(closed||!inWindow()||timeline.size()>=MAX_TIMELINE_SAMPLES)return;
            try{
                long now=context.helper().getLevel().getGameTime();
                if(sampled&&(now<lastSample||now-lastSample<SAMPLE_SPACING))return;
                var row=new LinkedHashMap<String,Object>();row.put("native_game_time",now);row.put("elapsed_native_ticks",now-started);
                row.put("actor",motion(context,context.actor()));row.put("target",motion(context,context.target()));
                row.put("loaded_line_of_sight",PowerCombat.hasLoadedLineOfSight(context.actor(),context.target()));
                row.put("controller",controller(before.treasury));timeline.add(Collections.unmodifiableMap(row));
                lastSample=now;sampled=true;
            }catch(RuntimeException|LinkageError failure){failed(failure);}
        }
        void damage(LivingDamageEvent.Post event){
            if(closed||!inWindow()||(event.getEntity()!=context.actor()&&event.getEntity()!=context.target())
                    ||event.getEntity().level()!=context.helper().getLevel()||!context.helper().getLevel().getServer().isSameThread())return;
            damageEventsSeen++;if(damage.size()>=MAX_DAMAGE_EVENTS)return;
            try{
                // Post exposes immutable native damage-container getters. No event
                // cancellation, damage setter, hurt call or invulnerability write is used.
                var row=new LinkedHashMap<String,Object>();long now=context.helper().getLevel().getGameTime();
                row.put("native_game_time",now);row.put("elapsed_native_ticks",now-started);
                row.put("victim_uuid",event.getEntity().getUUID().toString());row.put("victim_type",entityType(event.getEntity()));
                row.put("source",identity(event.getSource().getEntity()));row.put("direct_source",identity(event.getSource().getDirectEntity()));
                row.put("damage_type",event.getSource().getMsgId());row.put("original_damage",event.getOriginalDamage());
                row.put("final_damage",event.getNewDamage());row.put("health_observed_in_post",event.getEntity().getHealth());
                row.put("invulnerable_ticks_observed",event.getEntity().invulnerableTime);
                row.put("post_attack_invulnerability_ticks",event.getPostAttackInvulnerabilityTicks());
                row.put("controller",controller(before.treasury));damage.add(Collections.unmodifiableMap(row));
            }catch(RuntimeException|LinkageError failure){failed(failure);}
        }
        void failed(Throwable failure){
            if(observationError.equals("none"))observationError=failure.getClass().getSimpleName();
            LOGGER.warn("HG_NATIVE_TREASURY_TRACE_UNAVAILABLE reason={}",observationError);close();
        }
        void close(){
            if(closed)return;closed=true;
            try{if(ticksRegistered)NeoForge.EVENT_BUS.unregister(ticks);}
            catch(RuntimeException|LinkageError failure){cleanupError(failure);}
            try{if(damageRegistered)NeoForge.EVENT_BUS.unregister(damages);}
            catch(RuntimeException|LinkageError failure){cleanupError(failure);}
        }
        void cleanupError(Throwable failure){
            if(observationError.equals("none"))observationError=failure.getClass().getSimpleName();
            LOGGER.warn("HG_NATIVE_TREASURY_TRACE_CLEANUP_UNAVAILABLE reason={}",failure.getClass().getSimpleName());
        }
        Map<String,Object> report(){
            var result=new LinkedHashMap<String,Object>();result.put("scope","Original actor/target only; passive server Post samples and immutable native damage Post observations");
            result.put("started_native_game_time",started);result.put("maximum_native_ticks",85);
            result.put("maximum_timeline_samples",MAX_TIMELINE_SAMPLES);result.put("minimum_sample_spacing",SAMPLE_SPACING);
            result.put("maximum_damage_events",MAX_DAMAGE_EVENTS);result.put("damage_events_seen",damageEventsSeen);
            result.put("damage_event_cap_reached",damageEventsSeen>MAX_DAMAGE_EVENTS);result.put("observation_error",observationError);
            result.put("timeline_observed",timeline.size());result.put("damage_events_observed",damage.size());
            result.put("timeline",new ArrayList<>(timeline));result.put("damage_events",new ArrayList<>(damage));return result;
        }
    }
    private static String entityType(Entity entity){return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();}
    private static Map<String,Object> identity(Entity entity){return entity==null?Map.of("present",false):Map.of("present",true,"uuid",entity.getUUID().toString(),"type",entityType(entity));}
    private static Map<String,Object> motion(Context context,LivingEntity entity){
        var result=new LinkedHashMap<String,Object>();var level=context.helper().getLevel();
        result.put("uuid",entity.getUUID().toString());result.put("position",coordinates(entity.position()));result.put("velocity",coordinates(entity.getDeltaMovement()));
        result.put("health",entity.getHealth());result.put("invulnerable_ticks",entity.invulnerableTime);result.put("alive",entity.isAlive());result.put("removed",entity.isRemoved());
        result.put("same_fixture_level",entity.level()==level);result.put("loaded_exact_body",level.getEntity(entity.getUUID())==entity);
        result.put("native_entities_loaded",level.areEntitiesLoaded(entity.chunkPosition().toLong()));result.put("native_position_entity_ticking",level.isPositionEntityTicking(entity.blockPosition()));
        if(entity instanceof Mob mob){result.put("no_ai",mob.isNoAi());result.put("current_target",mob.getTarget()==null?"none":mob.getTarget().getUUID().toString());}
        return Collections.unmodifiableMap(result);
    }
    private static Map<String,Object> controller(TreasuryController treasury){
        if(treasury==null)return Map.of("present",false);
        var result=new LinkedHashMap<String,Object>();result.put("present",true);result.put("uuid",treasury.getUUID().toString());
        result.put("position",coordinates(treasury.position()));result.put("age",treasury.controllerAge());result.put("hits",treasury.hits());result.put("volleys",treasury.volleys());
        result.put("removed",treasury.isRemoved());result.put("lease_valid",treasury.leaseValid());result.put("funded_active",treasury.fundedActive());
        if(treasury.level() instanceof net.minecraft.server.level.ServerLevel level){
            result.put("loaded_exact_body",level.getEntity(treasury.getUUID())==treasury);
            result.put("native_entities_loaded",level.areEntitiesLoaded(treasury.chunkPosition().toLong()));
            result.put("native_position_entity_ticking",level.isPositionEntityTicking(treasury.blockPosition()));
        }
        return Collections.unmodifiableMap(result);
    }
    private final Map<LivingEntity,DamageTrace> damageTraces=new IdentityHashMap<>();
    private final Map<LivingEntity,com.huntersandgates.test.TreasuryRainObservation> rainTraces=new IdentityHashMap<>();
    public String familyId(){return "gate_of_babylon";}
    public boolean supports(PowerCatalog.Ability ability){return ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.EXTENSION);}
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 85;}
    private static String mode(PowerCatalog.Ability ability){return ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.EXTENSION).findFirst().orElseThrow().text("mode","");}
    public void beforePreparation(Context context){
        if(mode(context.ability()).equals("cover")){
            var wolf=EntityType.WOLF.create(context.helper().getLevel());wolf.setOwnerUUID(context.actor().getUUID());wolf.setTame(true,true);wolf.setNoAi(true);wolf.setNoGravity(true);
            wolf.setPos(context.actor().position().add(1,0,0));wolf.setHealth(wolf.getMaxHealth()*.5f);context.helper().getLevel().addFreshEntity(wolf);
        }
    }
    public void beforeCast(Context context){
        if(mode(context.ability()).equals("cover"))coverAlly(context,64).setPos(context.actor().position().add(1,0,0));
        if(context.npc()&&Set.of("gate_of_babylon_authority","gate_of_babylon_treasury_rain").contains(context.ability().id())){
            var actor=context.actor();var target=context.target();var helper=context.helper();var level=helper.getLevel();
            // Keep this already suspended controlled body above ordinary native
            // melee while the same live NPC demonstrates real projected damage.
            Vec3 destination=target.position().add(0,6,0);var body=target.getBoundingBox().move(destination.subtract(target.position()));
            var room=helper.getBounds();var pos=BlockPos.containing(destination);
            double meleeReach=actor.getBbWidth()*.5+target.getBbWidth()*.5+1.25;
            double range=context.ability().steps().stream().filter(s->s.type()==PowerCatalog.Operator.EXTENSION).findFirst().orElseThrow().number("range",24);
            helper.assertTrue(target.isNoGravity()&&body.minY>actor.getBoundingBox().maxY+meleeReach
                    &&room.contains(body.minX,body.minY,body.minZ)&&room.contains(body.maxX,body.maxY,body.maxZ)
                    &&actor.position().distanceToSqr(destination)<=range*range&&PowerCombat.isLoadedAndUnobstructed(level,target,body)
                    &&level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(pos).toLong())&&level.isPositionEntityTicking(pos),
                    "The original suspended target fits a clear loaded/ticking arena volume beyond native melee and inside the authored projectile range");
            target.setPos(destination);
            helper.assertTrue(level.getEntity(target.getUUID())==target&&target.position().distanceToSqr(destination)<1.0E-8
                    &&com.huntersandgates.integration.NativeHunterAccess.isValidTarget(actor,target)&&PowerCombat.hasLoadedLineOfSight(actor,target),
                    "The same original target remains natively eligible with actual clear projectile LOS after fixture placement");
        }
    }
    private static Wolf coverAlly(Context context,int range){
        var allies=context.helper().getLevel().getEntitiesOfClass(Wolf.class,context.actor().getBoundingBox().inflate(range),w->context.actor().getUUID().equals(w.getOwnerUUID()));
        context.helper().assertTrue(allies.size()==1,"One independent native ally exists before the paid cover cast");return allies.getFirst();
    }
    public Object capture(Context context){
        var before=new Before();before.targetHealth=context.target().getHealth();
        if(mode(context.ability()).equals("cover"))before.ally=coverAlly(context,6);
        cleanup(context);before.trace=new Trace(context,before);traces.put(context,before.trace);before.trace.start();
        if(context.npc()&&context.ability().id().equals("gate_of_babylon_authority")){
            var previous=damageTraces.remove(context.actor());if(previous!=null)previous.close();
            var trace=new DamageTrace(context,before);damageTraces.put(context.actor(),trace);trace.start();
        }
        if(context.npc()&&context.ability().id().equals("gate_of_babylon_treasury_rain")){
            var previous=rainTraces.remove(context.actor());if(previous!=null)previous.close();
            rainTraces.put(context.actor(),com.huntersandgates.test.TreasuryRainObservation.start(context));
        }
        return before;
    }
    public void cleanup(Context context){
        var trace=damageTraces.remove(context.actor());if(trace!=null)trace.close();
        var rain=rainTraces.remove(context.actor());if(rain!=null)rain.close();
    }
    public void afterCast(Context context,Object snapshot){
        var before=(Before)snapshot;var found=context.helper().getLevel().getEntitiesOfClass(TreasuryController.class,context.actor().getBoundingBox().inflate(32),c->c.ownedBy(context.actor())&&c.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(found.size()==1,"A native paid treasury skill creates one canonical controller");before.treasury=found.getFirst();
        var rain=rainTraces.get(context.actor());if(rain!=null)rain.controller(before.treasury);
        if(mode(context.ability()).equals("dominion"))blockedOpening(context,before.treasury);
        if(Set.of("shutter","cover","return","rampart").contains(mode(context.ability()))){
            int delay=context.ability().steps().stream().filter(s->s.type()==PowerCatalog.Operator.EXTENSION).findFirst().orElseThrow().integer("charge_ticks",16)+3;
            context.helper().runAfterDelay(delay,()->{
                var victim=before.ally==null?context.actor():before.ally;
                var arrow=new Arrow(EntityType.ARROW,context.helper().getLevel());arrow.setOwner(context.target());arrow.setNoGravity(true);
                Vec3 aim=context.target().getEyePosition().subtract(victim.getEyePosition()).normalize();arrow.setPos(victim.getEyePosition().add(aim.scale(3)));arrow.setDeltaMovement(aim.scale(-.6));
                context.helper().getLevel().addFreshEntity(arrow);before.threat=arrow;
            });
        }
    }
    private static double nativeBudget(Context context){
        if(!context.npc())return HunterMana.current(context.actor());
        try{
            var owner=Class.forName("com.nexshey.huntersociety.combat.HunterCombatAIManager");
            return context.actor().getPersistentData().getInt((String)owner.getField("TAG_FATIGUE").get(null));
        }catch(ReflectiveOperationException error){throw new AssertionError("Native NPC upkeep proof requires the existing fatigue owner",error);}
    }
    private static void blockedOpening(Context context,TreasuryController treasury){
        var helper=context.helper();var level=helper.getLevel();var original=new HashMap<BlockPos,BlockState>();
        Vec3 targetPosition=context.target().position();
        try{
            // Place the existing hostile along the clear reserved lane. No new resource,
            // cooldown or progression owner is introduced by this terrain fixture.
            context.target().setPos(context.actor().position().add(12,0,0));
            int charge=context.ability().steps().getFirst().integer("charge_ticks",20);
            while(treasury.controllerAge()<charge-1)treasury.tick();
            int blocked=0;
            for(var node:treasury.nodes())if(node.role()==TreasuryAllocation.Role.READY){
                var pos=BlockPos.containing(node.aperture());original.putIfAbsent(pos,level.getBlockState(pos));level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());blocked++;
            }
            helper.assertTrue(blocked>0&&PowerCombat.hasLoadedLineOfSight(context.actor(),context.target())
                    &&treasury.nodes().stream().anyMatch(n->n.role()==TreasuryAllocation.Role.SHUTTER&&level.noCollision(new AABB(n.aperture().subtract(.16,.16,.16),n.aperture().add(.16,.16,.16)))),
                    "The native upkeep fixture blocks every ready offensive aperture while retaining a clear guard and hostile LOS");
            double budget=nativeBudget(context);treasury.tick();
            helper.assertTrue(treasury.volleys()==0&&nativeBudget(context)==budget,
                    "A blocked opening pays no native "+(context.npc()?"NPC fatigue":"player mana")+" upkeep");
        }finally{original.forEach((pos,state)->level.setBlockAndUpdate(pos,state));context.target().setPos(targetPosition);}
    }
    public void verify(Context context,Object snapshot){
        var before=(Before)snapshot;var treasury=before.treasury;
        context.helper().assertTrue(treasury!=null&&treasury.sourceFamily().equals(familyId())&&treasury.nodeCount()<=64,"Every portal/weapon shares a bounded canonical family source");
        if(Set.of("shutter","cover","return","rampart").contains(mode(context.ability())))
            context.helper().assertTrue(treasury.interceptions()>0&&before.threat!=null&&before.threat.isRemoved(),"A real hostile projectile consumes a finite treasury shutter");
        else {
            int hits=treasury.hits();float targetHealth=context.target().getHealth();
            boolean confirmed=hits>0&&targetHealth<before.targetHealth;
            String message="The real projected trajectories cause confirmed native target damage";
            if(!confirmed){
                // Freeze the original result before observation; diagnostics can never
                // turn this failed native damage predicate into an accepted outcome.
                message+="; ability="+context.ability().id()+"; mode="+mode(context.ability())+"; hits="+hits
                        +"; target_health_before="+before.targetHealth+"; target_health_after="+targetHealth
                        +"; controller_age="+treasury.controllerAge()+"; controller_removed="+treasury.isRemoved();
                damageFailure(context,before,hits,targetHealth);
            }
            context.helper().assertTrue(confirmed,message);
        }
        if(mode(context.ability()).equals("return"))context.helper().assertTrue(treasury.hits()>0,"A returned armament damages a hostile only after its real interception");
        if(before.ally!=null)before.ally.discard();
    }
    /** One bounded failure record. No native tick, geometry, damage or budget is changed. */
    private static void damageFailure(Context context,Before before,int hits,float targetHealth){
        try{
            var treasury=before.treasury;var result=new LinkedHashMap<String,Object>();
            result.put("schema",1);result.put("kind","native_treasury_damage_failure");
            result.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));
            result.put("scope","Passive bounded cast timeline and terminal observation; original 85-tick predicate remains authoritative");
            result.put("ability",context.ability().id());result.put("mode",mode(context.ability()));result.put("npc",context.npc());
            result.put("native_game_time",context.helper().getLevel().getGameTime());result.put("observation_ticks",85);
            result.put("frozen_hits",hits);result.put("frozen_target_health_before",before.targetHealth);
            result.put("frozen_target_health_after",targetHealth);result.put("frozen_confirmed_damage",false);
            result.put("actor",body(context,context.actor()));result.put("target",body(context,context.target()));
            var controller=body(context,treasury);controller.put("source_family",treasury.sourceFamily());
            controller.put("source_ability",treasury.sourceAbility());controller.put("owned_by_exact_actor",treasury.ownedBy(context.actor()));
            controller.put("age",treasury.controllerAge());controller.put("hits",treasury.hits());
            controller.put("interceptions",treasury.interceptions());controller.put("volleys",treasury.volleys());controller.put("commands",treasury.commands());
            controller.put("lease_valid_at_observation",treasury.leaseValid());controller.put("pending_funding",treasury.pendingFunding());
            controller.put("funded_active",treasury.fundedActive());controller.put("node_count",treasury.nodeCount());
            result.put("controller",controller);
            // This public view is decoded from the last synchronized presentation
            // frame. It can be stale after removal and does not identify hit targets.
            var published=treasury.nodes();var nodes=new ArrayList<Map<String,Object>>();
            for(int i=0;i<Math.min(64,published.size());i++){
                var node=published.get(i);var view=new LinkedHashMap<String,Object>();
                view.put("index",i);view.put("role",node.role().name());view.put("pattern",node.pattern());
                view.put("aperture",coordinates(node.aperture()));view.put("weapon",coordinates(node.weapon()));
                view.put("direction",coordinates(node.direction()));nodes.add(view);
            }
            result.put("published_node_scope","Presentation-only last synchronized frame; not live channel state or hit-target attribution");
            result.put("published_node_count",published.size());result.put("published_nodes_retained",nodes.size());
            result.put("published_nodes_truncated",published.size()>64);result.put("published_nodes",nodes);
            if(before.trace!=null)before.trace.sample();
            var trace=before.trace==null?new LinkedHashMap<String,Object>():before.trace.report();
            result.put("trace",trace);trace.put("truncated_for_byte_limit",false);
            var gson=new com.google.gson.Gson();String json=gson.toJson(result);byte[] bytes=(json+"\n").getBytes(StandardCharsets.UTF_8);
            // Truncate only optional observation detail, preserving the frozen
            // failure predicate and the original 64 KiB output limit.
            @SuppressWarnings("unchecked") var timeline=(List<Map<String,Object>>)trace.getOrDefault("timeline",new ArrayList<Map<String,Object>>());
            @SuppressWarnings("unchecked") var damage=(List<Map<String,Object>>)trace.getOrDefault("damage_events",new ArrayList<Map<String,Object>>());
            while(bytes.length>MAX_FAILURE_BYTES&&(!timeline.isEmpty()||!damage.isEmpty())){
                trace.put("truncated_for_byte_limit",true);
                if(timeline.size()>2)timeline.remove(1);else if(!damage.isEmpty())damage.removeLast();else timeline.removeLast();
                json=gson.toJson(result);bytes=(json+"\n").getBytes(StandardCharsets.UTF_8);
            }
            if(bytes.length>MAX_FAILURE_BYTES){LOGGER.warn("HG_NATIVE_TREASURY_DAMAGE_FAILURE_UNAVAILABLE reason=byte_limit");return;}
            LOGGER.warn("HG_NATIVE_TREASURY_DAMAGE_FAILURE {}",json);
            // Native-modern already uploads this sibling directory in its always
            // step. Fixed names cap output at one record per profile/actor kind.
            String folder=Path.of("").toAbsolutePath().normalize().getFileName().toString();
            String profile=switch(folder){case "gametest-world"->"full";case "gametest-without-society"->"without-society";default->"other";};
            Path destination=Path.of("..","modern-native-evidence",profile+"-treasury-"+(context.npc()?"npc":"player")+"-failure.json");
            Files.createDirectories(destination.getParent());Files.write(destination,bytes);
        }catch(java.io.IOException|RuntimeException|LinkageError failure){
            LOGGER.warn("HG_NATIVE_TREASURY_DAMAGE_FAILURE_UNAVAILABLE reason={}",failure.getClass().getSimpleName());
        }
    }
    private static Map<String,Object> body(Context context,Entity entity){
        var result=new LinkedHashMap<String,Object>();var box=entity.getBoundingBox();
        result.put("uuid",entity.getUUID().toString());result.put("entity_id",entity.getId());
        result.put("type",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        result.put("dimension",entity.level().dimension().location().toString());
        result.put("same_fixture_level",entity.level()==context.helper().getLevel());
        result.put("loaded_exact_body",context.helper().getLevel().getEntity(entity.getUUID())==entity);
        if(entity.level() instanceof net.minecraft.server.level.ServerLevel nativeLevel){
            result.put("native_level_loaded_exact_body",nativeLevel.getEntity(entity.getUUID())==entity);
            result.put("chunk",List.of(entity.chunkPosition().x,entity.chunkPosition().z));
            result.put("native_entities_loaded",nativeLevel.areEntitiesLoaded(entity.chunkPosition().toLong()));
            result.put("native_position_entity_ticking",nativeLevel.isPositionEntityTicking(entity.blockPosition()));
        }
        result.put("added_to_level",entity.isAddedToLevel());result.put("removed",entity.isRemoved());
        result.put("removal_reason",entity.getRemovalReason()==null?"none":entity.getRemovalReason().name());
        result.put("alive",entity.isAlive());result.put("pose",entity.getPose().name());
        result.put("position",coordinates(entity.position()));result.put("eye",coordinates(entity.getEyePosition()));
        result.put("delta_movement",coordinates(entity.getDeltaMovement()));
        result.put("bounds",List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ));
        result.put("no_gravity",entity.isNoGravity());result.put("invulnerable",entity.isInvulnerable());
        if(entity instanceof LivingEntity living){
            result.put("health",living.getHealth());result.put("maximum_health",living.getMaxHealth());
            result.put("absorption",living.getAbsorptionAmount());result.put("invulnerable_ticks",living.invulnerableTime);
        }
        if(entity instanceof Mob mob){result.put("no_ai",mob.isNoAi());result.put("current_target",mob.getTarget()==null?"none":mob.getTarget().getUUID().toString());}
        return result;
    }
    private static List<Double> coordinates(Vec3 position){return List.of(position.x,position.y,position.z);}
    /** Exact-pair observation only: no native damage, motion, eligibility or timing is changed. */
    private static final class DamageTrace {
        private static final int MAX_EVENTS=64;
        private final Context context;private final Before before;private final long started;
        private final List<Map<String,Object>> events=new ArrayList<>();
        private final Consumer<LivingIncomingDamageEvent> incoming=this::incoming;
        private final Consumer<LivingDamageEvent.Post> post=this::post;
        private boolean incomingRegistered,postRegistered,closed;
        private int matchingIncoming,matchingPost,otherSourceIncoming,otherSourcePost,dropped,errors;
        DamageTrace(Context context,Before before){this.context=context;this.before=before;started=context.helper().getLevel().getGameTime();}
        void start(){
            try{
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,incoming);incomingRegistered=true;
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,post);postRegistered=true;
            }catch(RuntimeException|LinkageError failure){errors++;close();}
        }
        private void incoming(LivingIncomingDamageEvent event){
            if(closed||event.getEntity()!=context.target())return;
            if(event.getSource().getEntity()!=context.actor()){otherSourceIncoming++;return;}
            matchingIncoming++;
            try{
                var row=observe("incoming_lowest_before_native_iframe_guard",event.getSource());if(row==null)return;
                row.put("original_amount",event.getOriginalAmount());row.put("amount",event.getAmount());row.put("cancelled",event.isCanceled());
                row.put("configured_post_attack_iframes",event.getContainer().getPostAttackInvulnerabilityTicks());events.add(row);
            }catch(RuntimeException|LinkageError failure){errors++;}
        }
        private void post(LivingDamageEvent.Post event){
            if(closed||event.getEntity()!=context.target())return;
            if(event.getSource().getEntity()!=context.actor()){otherSourcePost++;return;}
            matchingPost++;
            try{
                var row=observe("post_native_damage",event.getSource());if(row==null)return;
                row.put("original_amount",event.getOriginalDamage());row.put("new_damage",event.getNewDamage());
                row.put("invulnerability_reduction",event.getReduction(DamageContainer.Reduction.INVULNERABILITY));
                row.put("configured_post_attack_iframes",event.getPostAttackInvulnerabilityTicks());events.add(row);
            }catch(RuntimeException|LinkageError failure){errors++;}
        }
        private Map<String,Object> observe(String phase,DamageSource source){
            if(events.size()>=MAX_EVENTS){dropped++;return null;}
            var row=new LinkedHashMap<String,Object>();var target=context.target();
            row.put("sequence",matchingIncoming+matchingPost);row.put("phase",phase);
            row.put("native_game_time",context.helper().getLevel().getGameTime());
            row.put("elapsed_ticks",context.helper().getLevel().getGameTime()-started);
            row.put("damage_type",source.typeHolder().unwrapKey().map(key->key.location().toString()).orElse("unregistered"));
            row.put("bypasses_cooldown",source.is(DamageTypeTags.BYPASSES_COOLDOWN));
            row.put("direct_source",source.getDirectEntity()==null?"none":source.getDirectEntity().getUUID().toString());
            row.put("direct_source_is_actor",source.getDirectEntity()==context.actor());
            row.put("target_health",target.getHealth());row.put("target_absorption",target.getAbsorptionAmount());
            row.put("target_iframes",target.invulnerableTime);
            row.put("last_hurt_amount","unavailable: no existing public native accessor");
            row.put("actor_position",coordinates(context.actor().position()));row.put("target_position",coordinates(target.position()));
            var treasury=before.treasury;
            if(treasury==null){
                var found=context.helper().getLevel().getEntitiesOfClass(TreasuryController.class,context.actor().getBoundingBox().inflate(32),
                        candidate->candidate.ownedBy(context.actor())&&candidate.sourceAbility().equals(context.ability().id()));
                row.put("matching_controller_count",found.size());if(found.size()==1)treasury=found.getFirst();
            }
            row.put("controller_present",treasury!=null);
            if(treasury!=null){row.put("controller_age",treasury.controllerAge());row.put("controller_hits",treasury.hits());row.put("controller_removed",treasury.isRemoved());}
            return row;
        }
        void close(){
            if(closed)return;closed=true;
            try{if(incomingRegistered)NeoForge.EVENT_BUS.unregister(incoming);}catch(RuntimeException|LinkageError failure){errors++;}
            finally{try{if(postRegistered)NeoForge.EVENT_BUS.unregister(post);}catch(RuntimeException|LinkageError failure){errors++;}}
            try{
                var result=new LinkedHashMap<String,Object>();result.put("schema",1);result.put("kind","native_treasury_damage_trace");
                result.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));result.put("ability",context.ability().id());
                result.put("scope","Read-only exact actor-to-target incoming/post events; no replay or inferred damage acceptance. Post events precede the treasury caller's hit-counter increment.");
                result.put("actor",context.actor().getUUID().toString());result.put("target",context.target().getUUID().toString());
                result.put("start_native_game_time",started);result.put("end_native_game_time",context.helper().getLevel().getGameTime());
                result.put("observation_limit",85);result.put("event_limit",MAX_EVENTS);
                result.put("matching_incoming",matchingIncoming);result.put("matching_post",matchingPost);
                result.put("other_source_incoming",otherSourceIncoming);result.put("other_source_post",otherSourcePost);
                result.put("retained_events",events.size());result.put("dropped_events",dropped);result.put("observer_errors",errors);
                result.put("initial_target_health",before.targetHealth);result.put("final_target_health",context.target().getHealth());
                result.put("final_controller_hits",before.treasury==null?null:before.treasury.hits());result.put("events",events);
                String json=new com.google.gson.Gson().toJson(result);byte[] bytes=(json+"\n").getBytes(StandardCharsets.UTF_8);
                if(bytes.length>MAX_FAILURE_BYTES){LOGGER.warn("HG_NATIVE_TREASURY_DAMAGE_TRACE_UNAVAILABLE reason=byte_limit");return;}
                LOGGER.warn("HG_NATIVE_TREASURY_DAMAGE_TRACE {}",json);
                String folder=Path.of("").toAbsolutePath().normalize().getFileName().toString();
                String profile=switch(folder){case "gametest-world"->"full";case "gametest-without-society"->"without-society";default->"other";};
                Path destination=Path.of("..","modern-native-evidence",profile+"-treasury-npc-damage-trace.json");
                Files.createDirectories(destination.getParent());Files.write(destination,bytes);
            }catch(java.io.IOException|RuntimeException|LinkageError failure){LOGGER.warn("HG_NATIVE_TREASURY_DAMAGE_TRACE_UNAVAILABLE reason={}",failure.getClass().getSimpleName());}
        }
    }
}
