package com.huntersandgates.families.water;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** Disposable source fixture; the shared runtime remains the only status owner. */
public final class ReadyWaterStatus extends LeasedFamilyController {
    private FamilyExecution source;private LivingEntity patient;
    public ReadyWaterStatus(EntityType<? extends ReadyWaterStatus> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean initialize(FamilyExecution execution){
        source=execution;setPos(execution.actor().position().add(0,.5,0));
        patient=switch(execution.step().text("recipient","")){
            case "self"->execution.actor();
            case "ally"->execution.allies(8).stream().filter(e->e!=execution.actor()).min(java.util.Comparator.comparingDouble(e->e.distanceToSqr(execution.actor()))).orElse(null);
            case "hostile"->execution.hostiles(8,1).stream().findFirst().orElse(null);
            default->null;
        };
        var effect=BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(execution.step().text("effect",""))).orElseThrow();
        return patient!=null&&execution.status(patient,new MobEffectInstance(effect,execution.step().integer("duration_ticks",0),execution.step().integer("amplifier",-1)));
    }
    @Override protected void serverTick(FamilyExecution execution,int age){}
    @Override protected void cleanup(FamilyExecution execution){execution.releaseStatuses();}
    public LivingEntity patient(){return patient;}
    public PowerEngine.StepLease sourceLease(){return source.lease();}
    public PowerRuntime.StatusRelease releaseProof(){return source.releaseStatuses();}
    public boolean requestProof(LivingEntity target,MobEffectInstance effect){return source.status(target,effect);}
}
