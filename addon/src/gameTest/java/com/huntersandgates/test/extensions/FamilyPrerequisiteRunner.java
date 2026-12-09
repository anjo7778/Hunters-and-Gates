package com.huntersandgates.test.extensions;

import com.huntersandgates.integration.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.society.*;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.entity.HunterEntity;

/** Test-only native preparation. Never refills resources or resets a deadline
 * between preparation casts and the action they prepare. */
public final class FamilyPrerequisiteRunner {
    private final FamilyGameTestProbe.Context context;
    private final List<FamilyGameTestProbe.Prerequisite> plan;
    private final Predicate<PowerCatalog.Ability> tacticalReady;
    private final Runnable complete,cleanup;
    private FamilyPrerequisiteRunner(FamilyGameTestProbe.Context context,List<FamilyGameTestProbe.Prerequisite> plan,
            Predicate<PowerCatalog.Ability> tacticalReady,Runnable complete,Runnable cleanup){
        this.context=context;this.plan=FamilyGameTestProbes.validatePrerequisites(context.ability(),plan);
        this.tacticalReady=Objects.requireNonNull(tacticalReady);this.complete=Objects.requireNonNull(complete);this.cleanup=Objects.requireNonNull(cleanup);
    }
    public static void run(FamilyGameTestProbe.Context context,List<FamilyGameTestProbe.Prerequisite> plan,
            Predicate<PowerCatalog.Ability> tacticalReady,Runnable complete,Runnable cleanup){
        run(context,plan,tacticalReady,complete,cleanup,()->FamilyGameTestProbes.beforePreparation(context));
    }
    /** Package-local lifecycle seam for native regressions; never changes global probe discovery. */
    static void run(FamilyGameTestProbe.Context context,List<FamilyGameTestProbe.Prerequisite> plan,
            Predicate<PowerCatalog.Ability> tacticalReady,Runnable complete,Runnable cleanup,Runnable beforePreparation){
        var runner=new FamilyPrerequisiteRunner(context,plan,tacticalReady,complete,cleanup);
        try{Objects.requireNonNull(beforePreparation).run();}
        catch(RuntimeException|Error error){cleanup.run();throw error;}
        runner.step(0,0);
    }
    public static boolean nativeReady(FamilyGameTestProbe.Context context,PowerCatalog.Ability ability){
        var actor=context.actor();
        if(actor==null||!actor.isAlive()||actor.isRemoved()||actor.level()!=context.helper().getLevel()
                ||!context.helper().getLevel().getServer().isSameThread())return false;
        if(context.npc())return actor instanceof HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter)
                &&NativePowerStorage.state(hunter).map(s->s.ready(ability.id(),hunter.getServer().overworld().getGameTime())).orElse(false);
        return actor instanceof ServerPlayer player&&!AbilityCooldowns.isOnCooldown(player,"huntersgates",ability.id())
                &&!EpicFightGuardBridge.isActionLocked(player);
    }
    public static void castPaid(FamilyGameTestProbe.Context context,PowerCatalog.Ability ability){
        var h=context.helper();var actor=context.actor();
        h.assertTrue(nativeReady(context,ability),"A prerequisite uses its actual native cooldown/action window: "+ability.id());
        if(context.npc()){
            var hunter=(HunterEntity)actor;int before=fatigue(hunter);
            h.assertTrue(PowerEngine.castNpc(hunter,ability),"Native NPC prerequisite was not performed: "+ability.id());
            h.assertTrue(fatigue(hunter)>before&&NativePowerStorage.state(hunter).map(s->!s.ready(ability.id(),hunter.getServer().overworld().getGameTime())).orElse(false),
                    "A real native NPC prerequisite pays fatigue and commits its cooldown once: "+ability.id());
        }else{
            var player=(ServerPlayer)actor;double before=HunterMana.current(player);
            h.assertTrue(NativeHunterAccess.hasLearned(player,PowerAbilities.byId(ability.id()).name()),"Native prerequisite must already be learned: "+ability.id());
            HunterAbilityRegistry.cast(player,PowerAbilities.byId(ability.id()).name());
            h.assertTrue(HunterMana.current(player)<before&&AbilityCooldowns.isOnCooldown(player,"huntersgates",ability.id()),
                    "A real native player prerequisite pays mana and commits its cooldown once: "+ability.id());
        }
    }
    private static int fatigue(HunterEntity hunter){
        try{
            var type=Class.forName("com.nexshey.huntersociety.combat.HunterCombatAIManager");
            String key=(String)type.getField("TAG_FATIGUE").get(null);
            return hunter.getPersistentData().getInt(key);
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Native prerequisite requires the real registered fatigue owner",error);}
    }
    private void step(int index,int retries){
        try{
            context.helper().assertTrue(context.actor().isAlive()&&!context.actor().isRemoved(),"Prerequisite owner remains present");
            if(index==plan.size()){
                boolean nativeWindow=nativeReady(context,context.ability());
                boolean tacticalWindow=nativeWindow&&tacticalReady.test(context.ability());
                if(!nativeWindow||!tacticalWindow){
                    context.helper().assertTrue(retries<20,"Dependent native action window did not become ready within 120 ticks: "+diagnostic(context.ability())
                            +(retries>=20?exhaustedObservation(retries,nativeWindow,tacticalWindow):""));
                    context.helper().runAfterDelay(6,()->step(index,retries+1));return;
                }
                complete.run();return;
            }
            var prerequisite=plan.get(index);var ability=PowerCatalog.get().abilities().get(prerequisite.abilityId());
            if(!nativeReady(context,ability)||!tacticalReady.test(ability)){
                context.helper().assertTrue(retries<20,"Native prerequisite window did not become available within 120 ticks: "+diagnostic(ability));
                context.helper().runAfterDelay(6,()->step(index,retries+1));return;
            }
            castPaid(context,ability);
            context.helper().runAfterDelay(Math.max(1,prerequisite.waitTicks()),()->step(index+1,0));
        }catch(Throwable error){
            cleanup.run();
            if(error instanceof RuntimeException failure)throw failure;
            if(error instanceof Error failure)throw failure;
            throw new IllegalStateException(error);
        }
    }
    /** One bounded failure-only observation; never repeat an admission or tactical callback. */
    private String exhaustedObservation(int retries,boolean nativeWindow,boolean tacticalWindow){
        try{
            var actor=context.actor();var originalTarget=context.target();
            var currentTarget=actor instanceof net.minecraft.world.entity.Mob mob?mob.getTarget():null;
            long overworldClock=context.helper().getLevel().getServer().overworld().getGameTime();
            long actorClock=actor.level().getGameTime();
            String detail=" readiness_observation={scope=OBSERVATION_ONLY_NO_ACCEPTANCE retries="+retries
                    +" native_ready="+nativeWindow+" tactical_invoked="+nativeWindow
                    +" tactical_ready="+(nativeWindow?Boolean.toString(tacticalWindow):"not_invoked")
                    +" sample_phase=after_predicates overworld_clock="+overworldClock+" actor_level_clock="+actorClock
                    +" same_server_thread="+context.helper().getLevel().getServer().isSameThread()
                    +" actor="+observedEntity(actor)+" original_target="+observedEntity(originalTarget)
                    +" current_target="+observedEntity(currentTarget)
                    +" current_is_original="+(originalTarget!=null&&currentTarget==originalTarget)+"}";
            return detail.length()<=2048?detail:" readiness_observation_error=bounded_capture_overflow";
        }catch(RuntimeException failure){
            String name=failure.getClass().getName();
            return " readiness_observation_error="+name.substring(0,Math.min(160,name.length()));
        }
    }
    private String observedEntity(net.minecraft.world.entity.LivingEntity entity){
        if(entity==null)return "none";
        return "{uuid="+entity.getUUID()+" ticks="+entity.tickCount+" alive="+entity.isAlive()
                +" removed="+entity.isRemoved()+" health="+entity.getHealth()
                +" same_level="+(entity.level()==context.helper().getLevel())
                +" no_ai="+(entity instanceof net.minecraft.world.entity.Mob mob?Boolean.toString(mob.isNoAi()):"not_mob")
                +" position="+entity.position()+"}";
    }
    private String diagnostic(PowerCatalog.Ability ability){
        var actor=context.actor();
        return ability.id()+" actor_alive="+actor.isAlive()+" removed="+actor.isRemoved()+" same_level="+(actor.level()==context.helper().getLevel())
                +(actor instanceof HunterEntity hunter?" managed="+SocietyPowerAccess.isManaged(hunter)+" native_state="+NativePowerStorage.state(hunter):"");
    }
}
