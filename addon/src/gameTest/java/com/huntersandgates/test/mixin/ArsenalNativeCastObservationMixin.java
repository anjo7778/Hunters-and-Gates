package com.huntersandgates.test.mixin;

import com.huntersandgates.test.ArsenalCastObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.skill.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=HunterAbilityRegistry.class,remap=false)
abstract class ArsenalNativeCastObservationMixin {
    @Inject(method="cast",at=@At("HEAD"),require=1,allow=1)
    private static void hg$entry(Entity actor,String name,CallbackInfoReturnable<Boolean> callback){
        if(ArsenalCastObservation.active(actor))ArsenalCastObservation.event("registry_enter","name",name);
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lnet/solocraft/api/skill/HunterSkills;hasLearned(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;)Z"),require=1,allow=1)
    private static boolean hg$learned(Entity actor,String name,Operation<Boolean> original){
        boolean result=original.call(actor,name);ArsenalCastObservation.guard(actor,"native_learned",result);return result;
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lnet/solocraft/api/AbilityCooldowns;isOnCooldown(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;Ljava/lang/String;)Z"),require=1,allow=1)
    private static boolean hg$cooldown(Entity actor,String namespace,String path,Operation<Boolean> original){
        boolean result=original.call(actor,namespace,path);ArsenalCastObservation.guard(actor,"native_on_cooldown",result);return result;
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lnet/solocraft/api/HunterMana;canAfford(Lnet/minecraft/world/entity/Entity;I)Z"),require=1,allow=1)
    private static boolean hg$afford(Entity actor,int amount,Operation<Boolean> original){
        boolean result=original.call(actor,amount);
        if(ArsenalCastObservation.active(actor))ArsenalCastObservation.event("native_affordable","amount",amount,"result",result);
        return result;
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lnet/solocraft/api/skill/AbilityExecutor;execute(Lnet/solocraft/api/skill/AbilityExecutor$AbilityContext;)V"),require=1,allow=1)
    private static void hg$executor(AbilityExecutor executor,AbilityExecutor.AbilityContext context,Operation<Void> original){
        ArsenalCastObservation.context(context,"executor_enter",false);boolean returned=false;
        try{original.call(executor,context);returned=true;}
        finally{ArsenalCastObservation.context(context,"executor_exit",returned);}
    }
}
