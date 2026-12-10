package com.huntersandgates.platform.extensions;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Common ownership/accounting for independently authored family controllers. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class FamilyConstructs {
    private static final Map<LivingEntity,Set<LeasedFamilyController>> OWNED=new WeakHashMap<>();
    private static final Map<LivingEntity,Set<String>> RETIRING=new IdentityHashMap<>();
    private FamilyConstructs(){}
    public static int count(LivingEntity owner){var set=OWNED.get(owner);if(set==null)return 0;set.removeIf(Entity::isRemoved);return set.size();}
    /** Server-thread query of existing reservations across this family's abilities.
     * Includes pending bodies before world join; it creates no reservation or permission. */
    public static int count(LivingEntity owner,String family){
        if(owner==null||family==null)return 0;
        if(!(owner.level() instanceof net.minecraft.server.level.ServerLevel level)||!level.getServer().isSameThread())
            throw new IllegalStateException("Family controller counts require the owning server thread");
        if(!com.huntersandgates.platform.PowerCatalog.get().families().containsKey(family))return 0;
        var owned=OWNED.get(owner);if(owned==null)return 0;
        int count=0;
        for(var controller:owned)if(!controller.isRemoved()){
            // Admission validates this type prefix before reserving the body.
            // Synced FAMILY data need not exist yet at the reservation boundary.
            if(inFamily(controller,family))count++;
        }
        return count;
    }
    static boolean spawn(FamilyExecution execution,LeasedFamilyController controller){
        // Root funded handlers cannot bypass the dormant path using ordinary or child spawn.
        if(FamilyModules.funded(execution.family(),execution.step()))return false;
        return admit(execution,controller,null);
    }
    static boolean spawnFunded(FamilyExecution execution,LeasedFamilyController controller){
        var token=com.huntersandgates.power.NativeCastCommits.stageFunded(execution,controller);
        return token!=null&&admit(execution,controller,token);
    }
    private static boolean admit(FamilyExecution execution,LeasedFamilyController controller,com.huntersandgates.power.NativeCastCommits.Funding token){
        if(controller==null||!controller.unbound()||!(token==null?execution.valid():execution.planningValid())||controller.level()!=execution.level()||execution.limits().controllers()<1)return false;
        if(RETIRING.getOrDefault(execution.actor(),Set.of()).contains(execution.family()))return false;
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(controller.getType());
        if(!id.getNamespace().equals(HuntersGates.ID)||!id.getPath().startsWith("families/"+execution.family()+"/"))return false;
        var owned=OWNED.computeIfAbsent(execution.actor(),key->Collections.newSetFromMap(new WeakHashMap<>()));owned.removeIf(Entity::isRemoved);
        int limit=execution.limits().controllers();
        // One paid controller per cast remains the funded shape; only the reviewed Colossus
        // can accumulate multiple independently paid bodies across casts, within the global caps.
        if(token!=null&&controller instanceof com.huntersandgates.families.sans.ColossusLeaseAnchor
                &&com.huntersandgates.families.sans.ColossusSkillRules.ID.equals(execution.abilityId())
                &&execution.actor() instanceof net.minecraft.server.level.ServerPlayer player)
            limit=com.huntersandgates.families.sans.ColossusSessions.earnedLimit(player);
        if(token!=null&&com.huntersandgates.power.NativeCastCommits.rangedPlan(execution)!=null)limit=64;
        if(owned.stream().filter(c->c.sourceAbility().equals(execution.abilityId())).count()>=limit
                ||!PowerCombat.constructBudget(execution.actor(),1))return false;
        controller.setPos(execution.actor().position());
        // Reserve before any initialization/join callback can reenter admission.
        owned.add(controller);PowerCombat.trackSharedConstruct(controller);
        try{
            if(!controller.bind(execution,token)||!(token==null?controller.leaseValid():controller.fundedPlanValid(token))){controller.discard();return false;}
            if(!execution.level().addFreshEntity(controller)||!(token==null?controller.leaseValid():controller.fundedPlanValid(token))){controller.discard();return false;}
            return true;
        }catch(RuntimeException|Error failure){controller.discard();throw failure;}
    }
    public static void clear(LivingEntity actor){var owned=OWNED.remove(actor);if(owned!=null)List.copyOf(owned).forEach(Entity::discard);}
    private static boolean inFamily(LeasedFamilyController controller,String family){
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(controller.getType());
        return id!=null&&id.getNamespace().equals(HuntersGates.ID)&&id.getPath().startsWith("families/"+family+"/");
    }
    /** Original ownership cleanup, including inert reservations before join.
     * Does not clear another family, grant a replacement source or edit saved
     * progression. Ranged migration must separately recover original escrow
     * and legacy non-family controllers before marking a cutover complete. */
    public static boolean retireFamily(LivingEntity actor,String family){
        if(actor==null||family==null||!(actor.level() instanceof net.minecraft.server.level.ServerLevel level)
                ||!level.getServer().isSameThread())throw new IllegalStateException("Family retirement requires its owning server thread");
        if(!com.huntersandgates.platform.PowerCatalog.get().families().containsKey(family))return false;
        var retiring=RETIRING.computeIfAbsent(actor,key->new HashSet<>());
        if(!retiring.add(family))return false;
        RuntimeException failure=null;
        try{
            var owned=OWNED.get(actor);
            if(owned!=null)for(var controller:List.copyOf(owned))if(inFamily(controller,family)){
                try{controller.discard();}
                catch(RuntimeException invalid){if(failure==null)failure=invalid;else if(failure!=invalid)failure.addSuppressed(invalid);}
            }
            if(failure!=null)throw failure;
            return count(actor,family)==0;
        }finally{
            retiring.remove(family);if(retiring.isEmpty())RETIRING.remove(actor,retiring);
        }
    }
    public static void refresh(LivingEntity actor){var owned=OWNED.get(actor);if(owned==null)return;List.copyOf(owned).stream().filter(c->!c.retainedSourceValid()).forEach(Entity::discard);owned.removeIf(Entity::isRemoved);}
    static void removed(LeasedFamilyController controller){OWNED.values().forEach(set->set.remove(controller));}
    @SubscribeEvent public static void joined(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide&&event.getEntity()instanceof BoundedFamilyConstruct)PowerCombat.trackSharedConstruct(event.getEntity());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){for(var actor:List.copyOf(OWNED.keySet()))clear(actor);OWNED.clear();}
}
