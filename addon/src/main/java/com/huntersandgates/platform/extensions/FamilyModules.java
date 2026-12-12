package com.huntersandgates.platform.extensions;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import net.solocraft.entity.HunterEntity;

/** Lead-owned bootstrap/routing; generated provider indices are derived from family-scoped sources. */
public final class FamilyModules {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,HuntersGates.ID);
    private static boolean bootstrapped;
    private static final Set<String> REPORTED_FEEDBACK_FAILURES=new HashSet<>();
    private static final class Holder {
        static final FamilyModuleRegistry REGISTRY=FamilyModuleRegistry.create(GeneratedFamilyModules.create(),FamilyModules::registerController);
    }
    private FamilyModules(){}
    @SuppressWarnings({"unchecked","rawtypes"}) private static DeferredHolder<EntityType<?>,?> registerController(String family,String local,EntityType.EntityFactory<?> factory,float width,float height){
        String id="families/"+family+"/"+local;
        return TYPES.register(id,()->EntityType.Builder.of((EntityType.EntityFactory)factory,MobCategory.MISC).sized(width,height)
                .clientTrackingRange(10).updateInterval(2).noSave().noSummon().build(HuntersGates.ID+":"+id));
    }
    public static void bootstrap(IEventBus bus){
        if(bootstrapped)throw new IllegalStateException("Family modules already bootstrapped");
        var registry=registry();
        // Pure catalogue parsing is also used by JVM policy/save tests. Bind
        // reviewed Java handlers at real mod bootstrap, before world admission.
        for(var ability:PowerCatalog.get().abilities().values())for(var step:ability.steps())
            if(step.type()==PowerCatalog.Operator.EXTENSION)registry.validate(ability.family(),step);
        for(var ability:PowerCatalog.get().abilities().values())if(requiresFunding(ability)&&!fundedShape(ability))
            throw new IllegalArgumentException("Funded admission requires exactly one reviewed EXTENSION/controller: "+ability.id());
        TYPES.register(bus);for(var module:registry.modules())module.bootstrap(bus);bootstrapped=true;
    }
    public static FamilyModuleRegistry registry(){return Holder.REGISTRY;}
    public static void afterExecution(LivingEntity actor,PowerCatalog.Ability ability){
        if(ability==null||PowerCatalog.get().abilities().get(ability.id())!=ability)return;
        registry().module(ability.family()).ifPresent(module->{try{module.afterExecution(actor,ability);}catch(RuntimeException|LinkageError error){feedbackFailure(module,error);}});
    }
    public static void clearFeedback(LivingEntity actor){
        for(var module:registry().modules())try{module.clearFeedback(actor);}catch(RuntimeException|LinkageError error){feedbackFailure(module,error);}
    }
    /** Migration calls only this original family's feedback owner. A failure
     * propagates so the actor remains pending; another family is never cleared. */
    public static void retireFeedback(LivingEntity actor,String family){
        var canonical=com.huntersandgates.power.PowerFamily.fromId(family).orElseThrow();
        if(actor==null||!(actor.level() instanceof net.minecraft.server.level.ServerLevel level)
                ||!level.getServer().isSameThread()||PowerCombat.familyAdmissionOpen(actor,canonical))
            throw new IllegalStateException("Feedback retirement requires held family cleanup");
        registry().module(family).orElseThrow().clearFeedback(actor);
    }
    private static void feedbackFailure(FamilyModule module,Throwable error){
        if(REPORTED_FEEDBACK_FAILURES.add(module.familyId()))com.mojang.logging.LogUtils.getLogger().warn("Optional family cast feedback failed for {}",module.familyId(),error);
    }
    public static void validate(String family,PowerCatalog.Step step){registry().validate(family,step);}
    public static boolean execute(LivingEntity actor,String id,PowerCatalog.Step step){
        var lease=PowerEngine.lease(actor,id,step);var ability=PowerCombat.operationAbility(lease==null?id:lease.abilityId());
        if(lease==null||!lease.planningValid(actor)||ability==null||PowerOperations.suppressed(actor))return false;
        var entry=registry().find(ability.family(),step).orElse(null);
        return entry!=null&&(!(actor instanceof HunterEntity hunter)||entry.handler().npcUseful(hunter,step))
                &&entry.handler().execute(new FamilyExecution(actor,lease,entry));
    }
    public static int controllers(String family,PowerCatalog.Step step){return registry().find(family,step).map(e->e.handler().limits().controllers()).orElse(0);}
    public static boolean funded(String family,PowerCatalog.Step step){return step!=null&&step.type()==PowerCatalog.Operator.EXTENSION
            &&registry().find(family,step).map(e->e.handler().fundedControllerAdmission()).orElse(false);}
    public static boolean requiresFunding(PowerCatalog.Ability ability){return ability!=null&&ability.steps().stream().anyMatch(s->funded(ability.family(),s));}
    public static boolean fundedShape(PowerCatalog.Ability ability){return ability!=null&&ability.cooldown()>0&&ability.steps().size()==1
            &&funded(ability.family(),ability.steps().getFirst())&&controllers(ability.family(),ability.steps().getFirst())==1;}
    public static double nativeManaPercent(PowerCatalog.Ability ability){
        if(!fundedShape(ability))return 0;
        var step=ability.steps().getFirst();
        return registry().find(ability.family(),step).map(e->e.handler().nativeManaPercent(step)).orElse(0.0);
    }
    public static boolean sustainedController(String family,PowerCatalog.Step step){
        return registry().find(family,step).map(e->e.handler().fundedControllerAdmission()&&e.handler().sustainedController()).orElse(false);
    }
    public static boolean npcUseful(HunterEntity hunter,String family,PowerCatalog.Step step){return registry().find(family,step).map(e->e.handler().npcUseful(hunter,step)).orElse(false);}
    /** Read-only fixture description; npcMayMove and native intent still admit every actual movement. */
    public static boolean nativeMovement(String family,PowerCatalog.Step step){return registry().nativeMovement(family,step);}
    public static boolean supportsUpkeep(PowerCatalog.Ability ability){return ability!=null&&ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.EXTENSION
            &&registry().find(ability.family(),s).map(e->e.handler().nativeUpkeep()).orElse(false));}
    public static boolean permitsControl(PowerEngine.StepLease lease,String mode){
        var ability=lease==null?null:PowerCatalog.get().abilities().get(lease.abilityId());return ability!=null&&lease.step().type()==PowerCatalog.Operator.EXTENSION
                &&registry().find(ability.family(),lease.step()).map(e->e.handler().controls().contains(mode)).orElse(false);
    }
    /** Full admission is shared even when applyStatus is called without a FamilyExecution wrapper. */
    public static boolean permitsStatus(LivingEntity actor,LivingEntity target,net.minecraft.world.effect.MobEffectInstance effect,PowerEngine.StepLease lease){
        if(actor==null||target==null||effect==null||lease==null||!lease.valid(actor)||PowerOperations.suppressed(actor)
                ||!(actor.level() instanceof net.minecraft.server.level.ServerLevel level)||!level.getServer().isSameThread()
                ||!actor.isAlive()||!target.isAlive()||target.isRemoved()||target.level()!=level||lease.step().type()!=PowerCatalog.Operator.EXTENSION)return false;
        var ability=PowerCatalog.get().abilities().get(lease.abilityId());var step=lease.step();
        if(ability==null||ability.steps().stream().noneMatch(candidate->candidate==step))return false;
        var entry=registry().find(ability.family(),step).orElse(null);
        if(entry==null||!step.parameters().keySet().containsAll(Set.of("effect","amplifier","duration_ticks"))
                ||((net.minecraft.nbt.CompoundTag)effect.save()).contains("hidden_effect"))return false;
        var registered=net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value());
        if(registered==null)return false;
        var canonical=net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(registered);
        if(canonical.isEmpty()||canonical.get()!=effect.getEffect())return false;
        String effectId=registered.toString();
        double amplifier=step.number("amplifier",-1),duration=step.number("duration_ticks",-1),range=step.number("range",entry.handler().limits().range());
        if(!effectId.equals(step.text("effect",""))||!Double.isFinite(amplifier)||amplifier!=Math.rint(amplifier)||amplifier<0||amplifier>4
                ||!Double.isFinite(duration)||duration!=Math.rint(duration)||duration<1||duration>entry.handler().limits().durationTicks()
                ||effect.getAmplifier()>amplifier||effect.getDuration()>duration||!Double.isFinite(range)||range<0||range>entry.handler().limits().range()
                ||actor.distanceToSqr(target)>range*range||!level.hasChunkAt(actor.blockPosition())||!level.hasChunkAt(target.blockPosition())
                ||!PowerCombat.hasLoadedLineOfSight(actor,target))return false;
        var relation=actor==target?StatusRule.Target.SELF:PowerTargets.ally(actor,target)?StatusRule.Target.ALLY
                :com.huntersandgates.integration.NativeHunterAccess.isValidTarget(actor,target)?StatusRule.Target.HOSTILE:StatusRule.Target.OTHER;
        return entry.statusRules().stream().anyMatch(rule->rule.permits(effectId,relation,effect.getAmplifier(),effect.getDuration()));
    }
    public static com.huntersandgates.progression.MasteryEvidence.Kind damageKind(String source,PowerCatalog.Step step){
        var ability=PowerCatalog.get().abilities().get(source);return ability==null?com.huntersandgates.progression.MasteryEvidence.Kind.HIT
                :registry().find(ability.family(),step).map(e->e.handler().damageKind()).orElse(com.huntersandgates.progression.MasteryEvidence.Kind.HIT);
    }
}
