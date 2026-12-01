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
                if(!nativeReady(context,context.ability())||!tacticalReady.test(context.ability())){
                    context.helper().assertTrue(retries<20,"Dependent native action window did not become ready within 120 ticks: "+diagnostic(context.ability()));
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
    private String diagnostic(PowerCatalog.Ability ability){
        var actor=context.actor();
        return ability.id()+" actor_alive="+actor.isAlive()+" removed="+actor.isRemoved()+" same_level="+(actor.level()==context.helper().getLevel())
                +(actor instanceof HunterEntity hunter?" managed="+SocietyPowerAccess.isManaged(hunter)+" native_state="+NativePowerStorage.state(hunter):"");
    }
}
