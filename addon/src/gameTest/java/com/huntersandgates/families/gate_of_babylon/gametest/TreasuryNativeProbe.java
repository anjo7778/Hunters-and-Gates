package com.huntersandgates.families.gate_of_babylon.gametest;

import com.huntersandgates.families.gate_of_babylon.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.solocraft.api.HunterMana;

/** Native matrix owns skill invocation, progression invariants and player/NPC payment. */
public final class TreasuryNativeProbe implements FamilyGameTestProbe {
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    private static final int MAX_FAILURE_BYTES=64*1024;
    private static final class Before {float targetHealth;Wolf ally;TreasuryController treasury;Arrow threat;TreasuryDamageObservation.Session observation;}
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
    }
    private static Wolf coverAlly(Context context,int range){
        var allies=context.helper().getLevel().getEntitiesOfClass(Wolf.class,context.actor().getBoundingBox().inflate(range),w->context.actor().getUUID().equals(w.getOwnerUUID()));
        context.helper().assertTrue(allies.size()==1,"One independent native ally exists before the paid cover cast");return allies.getFirst();
    }
    public Object capture(Context context){
        var before=new Before();before.targetHealth=context.target().getHealth();
        if(mode(context.ability()).equals("cover"))before.ally=coverAlly(context,6);
        before.observation=TreasuryDamageObservation.start(context);
        return before;
    }
    public void afterCast(Context context,Object snapshot){
        var before=(Before)snapshot;var found=context.helper().getLevel().getEntitiesOfClass(TreasuryController.class,context.actor().getBoundingBox().inflate(32),c->c.ownedBy(context.actor())&&c.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(found.size()==1,"A native paid treasury skill creates one canonical controller");before.treasury=found.getFirst();
        before.observation.bind(before.treasury);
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
        boolean completed=false;
        try{
        context.helper().assertTrue(treasury!=null&&treasury.sourceFamily().equals(familyId())&&treasury.nodeCount()<=64,"Every portal/weapon shares a bounded canonical family source");
        if(Set.of("shutter","cover","return","rampart").contains(mode(context.ability())))
            context.helper().assertTrue(treasury.interceptions()>0&&before.threat!=null&&before.threat.isRemoved(),"A real hostile projectile consumes a finite treasury shutter");
        else {
            int hits=treasury.hits();float targetHealth=context.target().getHealth();
            boolean confirmed=hits>0&&targetHealth<before.targetHealth;
            before.observation.predicate(hits,before.targetHealth,targetHealth,confirmed);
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
        completed=true;
        }finally{before.observation.close(completed?"probe_verified":"probe_failed");}
    }
    @Override public void cleanup(Context context){TreasuryDamageObservation.cleanup(context);}
    /** One terminal observation only. No native tick, geometry, damage or budget is changed. */
    private static void damageFailure(Context context,Before before,int hits,float targetHealth){
        try{
            var treasury=before.treasury;var result=new LinkedHashMap<String,Object>();
            result.put("schema",1);result.put("kind","native_treasury_damage_failure");
            result.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));
            result.put("scope","Terminal failure observation only; original 85-tick predicate remains authoritative");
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
            String json=new com.google.gson.Gson().toJson(result);byte[] bytes=(json+"\n").getBytes(StandardCharsets.UTF_8);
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
}
