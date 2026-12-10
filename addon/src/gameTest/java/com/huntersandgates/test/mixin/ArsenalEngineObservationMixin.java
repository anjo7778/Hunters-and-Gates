package com.huntersandgates.test.mixin;

import com.huntersandgates.platform.*;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.test.ArsenalCastObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=PowerEngine.class,remap=false)
abstract class ArsenalEngineObservationMixin {
    @Inject(method="execute",at=@At("HEAD"),require=1,allow=1)
    private static void hg$entry(LivingEntity actor,PowerCatalog.Ability ability,CallbackInfoReturnable<Boolean> callback){
        if(ArsenalCastObservation.active(actor))ArsenalCastObservation.event("engine_enter");
    }
    @Inject(method="execute",at=@At("RETURN"),require=1)
    private static void hg$return(LivingEntity actor,PowerCatalog.Ability ability,CallbackInfoReturnable<Boolean> callback){
        ArsenalCastObservation.guard(actor,"engine_return",callback.getReturnValue());
    }
    @WrapOperation(method="execute",at=@At(value="INVOKE",target="Lcom/huntersandgates/power/PowerCombat;canUseAbility(Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/String;)Z"),require=2,allow=2)
    private static boolean hg$ability(LivingEntity actor,String id,Operation<Boolean> original){
        boolean result=original.call(actor,id);ArsenalCastObservation.guard(actor,"engine_can_use_ability",result);return result;
    }
    @WrapOperation(method="execute",at=@At(value="INVOKE",target="Lcom/huntersandgates/citylife/TrainingService;permits(Lnet/minecraft/world/entity/LivingEntity;Lcom/huntersandgates/platform/PowerCatalog$Ability;)Z"),require=1,allow=1)
    private static boolean hg$training(LivingEntity actor,PowerCatalog.Ability ability,Operation<Boolean> original){
        boolean result=original.call(actor,ability);ArsenalCastObservation.guard(actor,"engine_training_permits",result);return result;
    }
    @WrapOperation(method="execute",at=@At(value="INVOKE",target="Lcom/huntersandgates/power/NativeCastCommits;allowsFundedExecution(Lnet/minecraft/world/entity/LivingEntity;Lcom/huntersandgates/platform/PowerCatalog$Ability;)Z"),require=1,allow=1)
    private static boolean hg$funding(LivingEntity actor,PowerCatalog.Ability ability,Operation<Boolean> original){
        boolean result=original.call(actor,ability);ArsenalCastObservation.guard(actor,"engine_funded_execution",result);return result;
    }
    @WrapOperation(method="execute",at=@At(value="INVOKE",target="Lcom/huntersandgates/tournament/TournamentSuppression;limited(Lnet/minecraft/world/entity/Entity;)Z"),require=1,allow=1)
    private static boolean hg$tournament(Entity actor,Operation<Boolean> original){
        boolean result=original.call(actor);ArsenalCastObservation.guard(actor,"engine_tournament_limited",result);return result;
    }
    @WrapOperation(method="execute",at=@At(value="INVOKE",target="Lcom/huntersandgates/power/PowerCombat;eligible(Lnet/minecraft/world/entity/LivingEntity;Lcom/huntersandgates/power/PowerFamily;)Z"),require=2,allow=2)
    private static boolean hg$eligible(LivingEntity actor,PowerFamily family,Operation<Boolean> original){
        boolean result=original.call(actor,family);ArsenalCastObservation.guard(actor,"engine_eligible",result);return result;
    }
    @WrapOperation(method="execute",at=@At(value="INVOKE",target="Lcom/huntersandgates/platform/PowerEvolution;canUse(Lnet/minecraft/world/entity/LivingEntity;Lcom/huntersandgates/platform/PowerCatalog$Ability;)Z"),require=1,allow=1)
    private static boolean hg$evolution(LivingEntity actor,PowerCatalog.Ability ability,Operation<Boolean> original){
        boolean result=original.call(actor,ability);ArsenalCastObservation.guard(actor,"engine_evolution",result);return result;
    }
    @WrapOperation(method="execute",at=@At(value="INVOKE",target="Lcom/huntersandgates/platform/PowerOperations;suppressed(Lnet/minecraft/world/entity/LivingEntity;)Z"),require=1,allow=1)
    private static boolean hg$suppressed(LivingEntity actor,Operation<Boolean> original){
        boolean result=original.call(actor);ArsenalCastObservation.guard(actor,"engine_suppressed",result);return result;
    }
    @WrapOperation(method="execute",at=@At(value="INVOKE",target="Lcom/huntersandgates/platform/PowerEngine;constructBudget(Lnet/minecraft/world/entity/LivingEntity;Lcom/huntersandgates/platform/PowerCatalog$Ability;)Z"),require=1,allow=1)
    private static boolean hg$budget(LivingEntity actor,PowerCatalog.Ability ability,Operation<Boolean> original){
        boolean result=original.call(actor,ability);ArsenalCastObservation.guard(actor,"engine_construct_budget",result);return result;
    }
}
