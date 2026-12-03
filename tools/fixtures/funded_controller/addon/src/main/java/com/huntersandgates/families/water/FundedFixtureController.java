package com.huntersandgates.families.water;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.progression.AutomationControls;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.solocraft.api.HunterMana;

/** One pure planned node; shared owners decide when it can perform its first real hit. */
public final class FundedFixtureController extends LeasedFamilyController {
    public FamilyExecution root,source;public boolean rootDenied;public int ticks,hits;
    private LivingEntity target;
    public FundedFixtureController(EntityType<? extends FundedFixtureController> type,Level level){super(type,level);}
    protected void defineFamilyData(SynchedEntityData.Builder builder){}
    protected boolean initialize(FamilyExecution execution){source=execution;setPos(execution.actor().position().add(0,.3,1));
        target=execution.hostiles(8,1).stream().findFirst().orElse(null);return target!=null&&execution.loaded(getBoundingBox());}
    protected boolean validateFundedPlan(FamilyExecution execution){
        if(target==null||!NativeHunterAccess.isValidTarget(execution.actor(),target)||execution.actor().distanceToSqr(target)>64
                ||!execution.loaded(getBoundingBox())||!com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(execution.actor(),target))return false;
        if(!execution.step().text("mode","").equals("reserve"))return true;
        if(execution.actor()instanceof ServerPlayer)return HunterMana.current(execution.actor())>=HunterMana.maximum(execution.actor())*.2;
        return fatigue(execution.actor())>=0&&fatigue(execution.actor())<=80;
    }
    private static int fatigue(LivingEntity actor){try{
        var type=Class.forName("com.nexshey.huntersociety.combat.HunterCombatAIManager");
        return actor.getPersistentData().getInt((String)type.getField("TAG_FATIGUE").get(null));
    }catch(ReflectiveOperationException error){return -1;}}
    public static boolean denied(FamilyExecution execution){
        if(execution.valid()||execution.lease().valid(execution.actor()))return false;
        var victim=execution.hostiles(8,1).stream().findFirst().orElse(null);if(victim==null)return false;
        var raw=PowerEngine.lease(execution.actor(),execution.abilityId(),execution.step());
        if(raw==null||raw.valid(execution.actor())||PowerTargets.hit(execution.actor(),victim,1,execution.step(),raw))return false;
        var substitute=new PowerCatalog.Step(PowerCatalog.Operator.AREA_ATTACK,java.util.Map.of("damage",new com.google.gson.JsonPrimitive(1)));
        var forged=PowerEngine.lease(execution.actor(),execution.abilityId(),substitute);
        if(forged!=null&&(forged.valid(execution.actor())||PowerTargets.hit(execution.actor(),victim,1,substitute,forged)))return false;
        if(execution.hit(victim,1)||execution.control(victim,"root",5)||execution.teleport(execution.actor().position().add(1,0,0))
                ||PowerRuntime.applyStatus(execution.actor(),victim,new MobEffectInstance(MobEffects.GLOWING,20),execution.lease())
                ||execution.upkeep(AutomationControls.DEFAULT)||execution.effect(PowerEffectEntity.SIGIL,execution.actor().position(),execution.actor().position(),1,5)!=null)return false;
        var child=new FundedFixtureController(FundedFixtureModule.TYPE.get(),execution.level());
        boolean bypass=execution.spawn(child);if(!child.isRemoved())child.discard();
        return !bypass&&execution.planningValid()&&execution.loaded(new AABB(execution.actor().position(),execution.actor().position().add(.1,.1,.1)));
    }
    public boolean pendingDenied(){return rootDenied&&denied(source)&&ticks==0;}
    protected void serverTick(FamilyExecution execution,int age){ticks++;if(hits==0&&execution.hit(target,1))hits++;}
}
