package com.huntersandgates.test.mixin;

import com.huntersandgates.families.gate_of_babylon.TreasuryAllocation;
import com.huntersandgates.families.gate_of_babylon.TreasuryController;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.test.TreasuryRainObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observes only operations already called by the original controller; every call delegates exactly once. */
@Mixin(value=TreasuryController.class,remap=false)
public abstract class TreasuryRainObservationMixin {
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
        at=@At(value="INVOKE",target="Lcom/huntersandgates/platform/extensions/FamilyExecution;hit(Lnet/minecraft/world/entity/LivingEntity;D)Z"),
        require=1,expect=1,allow=1)
    private boolean observeHit(FamilyExecution execution,LivingEntity target,double damage,Operation<Boolean> original){
        var call=TreasuryRainObservation.beginHit((TreasuryController)(Object)this,target,damage);
        boolean returned=false,result=false;
        try{result=original.call(execution,target,damage);returned=true;return result;}
        finally{TreasuryRainObservation.endHit(call,returned,result);}
    }
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
        at=@At(value="INVOKE",target="Lcom/huntersandgates/families/gate_of_babylon/TreasuryAllocation$Channel;retire()Z",ordinal=0),
        require=1,expect=1,allow=1)
    private boolean observeRetire0(TreasuryAllocation.Channel channel,Operation<Boolean> original){
        boolean result=original.call(channel);
        TreasuryRainObservation.retired((TreasuryController)(Object)this,channel,0,result);return result;
    }
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
        at=@At(value="INVOKE",target="Lcom/huntersandgates/families/gate_of_babylon/TreasuryAllocation$Channel;retire()Z",ordinal=1),
        require=1,expect=1,allow=1)
    private boolean observeRetire1(TreasuryAllocation.Channel channel,Operation<Boolean> original){
        boolean result=original.call(channel);
        TreasuryRainObservation.retired((TreasuryController)(Object)this,channel,1,result);return result;
    }
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
        at=@At(value="INVOKE",target="Lcom/huntersandgates/families/gate_of_babylon/TreasuryAllocation$Channel;retire()Z",ordinal=2),
        require=1,expect=1,allow=1)
    private boolean observeRetire2(TreasuryAllocation.Channel channel,Operation<Boolean> original){
        boolean result=original.call(channel);
        TreasuryRainObservation.retired((TreasuryController)(Object)this,channel,2,result);return result;
    }
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
        at=@At(value="INVOKE",target="Lcom/huntersandgates/families/gate_of_babylon/TreasuryAllocation$Channel;retire()Z",ordinal=3),
        require=1,expect=1,allow=1)
    private boolean observeRetire3(TreasuryAllocation.Channel channel,Operation<Boolean> original){
        boolean result=original.call(channel);
        TreasuryRainObservation.retired((TreasuryController)(Object)this,channel,3,result);return result;
    }
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
        at=@At(value="INVOKE",target="Lcom/huntersandgates/families/gate_of_babylon/TreasuryAllocation$Channel;retire()Z",ordinal=4),
        require=1,expect=1,allow=1)
    private boolean observeRetire4(TreasuryAllocation.Channel channel,Operation<Boolean> original){
        boolean result=original.call(channel);
        TreasuryRainObservation.retired((TreasuryController)(Object)this,channel,4,result);return result;
    }
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
        at=@At(value="INVOKE",target="Lcom/huntersandgates/families/gate_of_babylon/TreasuryAllocation$Channel;retire()Z",ordinal=5),
        require=1,expect=1,allow=1)
    private boolean observeRetire5(TreasuryAllocation.Channel channel,Operation<Boolean> original){
        boolean result=original.call(channel);
        TreasuryRainObservation.retired((TreasuryController)(Object)this,channel,5,result);return result;
    }
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
        at=@At(value="INVOKE",target="Lcom/huntersandgates/families/gate_of_babylon/TreasuryAllocation$Channel;retire()Z",ordinal=6),
        require=1,expect=1,allow=1)
    private boolean observeRetire6(TreasuryAllocation.Channel channel,Operation<Boolean> original){
        boolean result=original.call(channel);
        TreasuryRainObservation.retired((TreasuryController)(Object)this,channel,6,result);return result;
    }
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
        at=@At(value="INVOKE",target="Lcom/huntersandgates/families/gate_of_babylon/TreasuryAllocation$Channel;retire()Z",ordinal=7),
        require=1,expect=1,allow=1)
    private boolean observeRetire7(TreasuryAllocation.Channel channel,Operation<Boolean> original){
        boolean result=original.call(channel);
        TreasuryRainObservation.retired((TreasuryController)(Object)this,channel,7,result);return result;
    }
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
        at=@At(value="INVOKE",target="Lcom/huntersandgates/families/gate_of_babylon/TreasuryController;discard()V"),
        require=1,expect=1,allow=1)
    private void observeExhaustedDiscard(TreasuryController controller,Operation<Void> original){
        boolean returned=false;
        try{original.call(controller);returned=true;}
        finally{TreasuryRainObservation.discarded(controller,returned);}
    }
}
