package com.huntersandgates.test;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.NpcAegisEscrow;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.pathfinder.Path;
import net.solocraft.entity.HunterEntity;

/**
 * Test-only snapshots around the actual production tick and transfer. The sole
 * extra collector invocation is a refusal check after the original is removed;
 * the unchanged local delay/geometry reads may repeat on that removed object,
 * but its owner guard rejects it before consulting live party authority.
 */
public final class NpcCorePickupCheck {
    public static final class Body {
        private final LivingEntity target;
        private final PathNavigation navigation;
        private final Path path;
        private final boolean targetAlive;
        private final Map<String,Object> facts=new LinkedHashMap<>();
        Body(HunterEntity hunter){
            target=hunter.getTarget();navigation=hunter.getNavigation();path=navigation.getPath();
            targetAlive=target!=null&&target.isAlive();
            facts.put("body",hunter.getStringUUID());facts.put("position",position(hunter));
            var motion=hunter.getDeltaMovement();facts.put("motion",List.of(motion.x,motion.y,motion.z));
            facts.put("pose",hunter.getPose().name());facts.put("yaw",hunter.getYRot());facts.put("pitch",hunter.getXRot());
            facts.put("no_ai",hunter.isNoAi());facts.put("alive",hunter.isAlive());facts.put("removed",hunter.isRemoved());
            facts.put("health",hunter.getHealth());facts.put("maximum_health",hunter.getMaxHealth());
            facts.put("absorption",hunter.getAbsorptionAmount());
            var nativeTarget=new LinkedHashMap<String,Object>();nativeTarget.put("present",target!=null);
            if(target!=null){
                nativeTarget.put("id",target.getStringUUID());nativeTarget.put("type",target.getType().toString());
                nativeTarget.put("alive",target.isAlive());nativeTarget.put("removed",target.isRemoved());
                nativeTarget.put("health",target.getHealth());nativeTarget.put("maximum_health",target.getMaxHealth());
                nativeTarget.put("position",position(target));
            }
            facts.put("target",nativeTarget);
            var route=new LinkedHashMap<String,Object>();route.put("done",navigation.isDone());
            route.put("stuck",navigation.isStuck());route.put("has_path",path!=null);
            if(path!=null){
                route.put("nodes",path.getNodeCount());route.put("next_node",path.getNextNodeIndex());
                route.put("can_reach",path.canReach());route.put("distance_to_target",path.getDistToTarget());
                var goal=path.getTarget();route.put("target",List.of(goal.getX(),goal.getY(),goal.getZ()));
            }
            facts.put("navigation",route);
        }
        public boolean liveTarget(){return targetAlive;}
        private boolean same(Body after){
            return target==after.target&&navigation==after.navigation&&path==after.path&&facts.equals(after.facts);
        }
        private Map<String,Object> comparison(Body after){
            var result=new LinkedHashMap<String,Object>();result.put("before",facts);result.put("after",after.facts);
            result.put("same_target_object",target==after.target);result.put("same_navigation_object",navigation==after.navigation);
            result.put("same_path_object",path==after.path);result.put("unchanged",same(after));return result;
        }
    }
    public static Body body(HunterEntity hunter){return new Body(hunter);}
    public static Map<String,Object> combatWait(HunterEntity hunter,Body before,double distance,int navigationCalls){
        var row=new LinkedHashMap<String,Object>();row.put("game_time",hunter.level().getGameTime());
        row.put("distance_squared",distance);row.put("navigation_move_calls",navigationCalls);
        var after=new Body(hunter);row.put("body",before.comparison(after));
        row.put("preserved",navigationCalls==0&&before.same(after));return row;
    }

    private final HunterEntity hunter;
    private final ItemEntity drop;
    private final UUID finder;
    private final Body before;
    private final ItemStack original;
    private final CommerceState state;
    private final int lotsBefore;
    private final Map<String,Object> dropBefore;
    private final Map<String,Object> guards=new LinkedHashMap<>();
    private final List<Object> owners=new ArrayList<>();
    public NpcCorePickupCheck(HunterEntity hunter,ItemEntity drop,UUID finder){
        this.hunter=hunter;this.drop=drop;this.finder=finder;before=new Body(hunter);original=drop.getItem().copy();
        state=SocietyServices.state(hunter.getServer()).commerce();lotsBefore=state.lots().size();dropBefore=dropFacts(drop);
        dropBefore.put("exact_loaded_entity",drop.level().getEntity(drop.getId())==drop);
        dropBefore.put("original_lot_present",state.lot(drop.getUUID())!=null);
    }
    /** Actual wrapped production return values, separate from the snapshots. */
    public void guard(String name,Object result){
        switch(name){
            case "hasPickUpDelay" -> guards.put("pickup_delay",result);
            case "distance_squared" -> guards.put("distance_squared",result);
            case "hasLineOfSight" -> guards.put("line_of_sight",result);
            case "identity" -> guards.put("identity",result);
            case "npcCoreOwner" -> owners.add(result);
            default -> { }
        }
    }
    public Map<String,Object> transferred(){
        var result=new LinkedHashMap<String,Object>();result.put("schema",1);
        result.put("scope","actual_production_original_core_transfer");result.put("game_time",hunter.level().getGameTime());
        result.put("body",hunter.getStringUUID());result.put("finder",finder.toString());
        result.put("original_drop",drop.getStringUUID());result.put("combat_target_alive",before.liveTarget());
        result.put("collector_returned",true);result.put("snapshot_reads_do_not_replay_authority",true);
        guards.put("owner_returns",List.copyOf(owners));result.put("production_guards",guards);
        result.put("body_state",before.comparison(new Body(hunter)));
        result.put("drop_before",dropBefore);result.put("drop_after",dropFacts(drop));
        result.put("lots_before",lotsBefore);result.put("lots_after",state.lots().size());
        var lot=state.lot(drop.getUUID());var stored=new LinkedHashMap<String,Object>();stored.put("present",lot!=null);
        if(lot!=null){
            stored.put("id",lot.id.toString());stored.put("owner_kind",lot.owner.kind().name());
            stored.put("owner",lot.owner.id().toString());stored.put("status",lot.status.name());
            var stack=ItemStack.parseOptional(hunter.getServer().registryAccess(),lot.stack);
            stored.put("count",stack.getCount());stored.put("exact_original_stack",ItemStack.matches(original,stack));
            stored.put("exact_original_encoding",lot.stack.equals(original.save(hunter.getServer().registryAccess())));
        }
        result.put("lot",stored);return result;
    }
    /** Runs only after successful removal, where npcCoreOwner rejects before reading party authority. */
    public Map<String,Object> replay(){
        if(!drop.isRemoved()||!drop.getItem().isEmpty())
            throw new IllegalStateException("Replay check requires the already removed empty original");
        var body=body(hunter);var lot=state.lot(drop.getUUID());var encoded=lot==null?null:lot.stack.copy();
        int count=state.lots().size();long changes=state.changes();var entity=dropFacts(drop);
        var tags=drop.getPersistentData().copy();
        boolean accepted=NpcAegisEscrow.collectCore(hunter,drop);
        var result=new LinkedHashMap<String,Object>();result.put("scope","removed_original_refusal_check");
        result.put("accepted",accepted);result.put("body_unchanged",body.same(body(hunter)));
        result.put("drop_unchanged",entity.equals(dropFacts(drop))&&tags.equals(drop.getPersistentData()));
        result.put("lots_before",count);result.put("lots_after",state.lots().size());
        result.put("commerce_changes_before",changes);result.put("commerce_changes_after",state.changes());
        result.put("same_original_lot",lot!=null&&state.lot(drop.getUUID())==lot&&encoded.equals(lot.stack));return result;
    }
    private static Map<String,Object> dropFacts(ItemEntity drop){
        var result=new LinkedHashMap<String,Object>();result.put("id",drop.getStringUUID());
        result.put("position",position(drop));result.put("removed",drop.isRemoved());result.put("alive",drop.isAlive());
        result.put("count",drop.getItem().getCount());
        result.put("item",BuiltInRegistries.ITEM.getKey(drop.getItem().getItem()).toString());return result;
    }
    private static List<Double> position(Entity entity){return List.of(entity.getX(),entity.getY(),entity.getZ());}
}
