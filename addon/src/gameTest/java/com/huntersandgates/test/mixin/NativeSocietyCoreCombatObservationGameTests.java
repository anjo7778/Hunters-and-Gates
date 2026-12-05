package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeCoreDamageObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native combat entry/return and original target reads for the held body only. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.combat.HunterCombatAIManager",remap=false)
public abstract class NativeSocietyCoreCombatObservationGameTests {
    @WrapMethod(method="tickEntity(Lnet/solocraft/entity/HunterEntity;)V",require=1)
    private static void huntersgates$observeTick(HunterEntity body,Operation<Void> original){
        var call=NativeCoreDamageObservation.beginCombat(body);boolean normal=false;
        try{original.call(body);normal=true;}
        finally{NativeCoreDamageObservation.endCombat(call,normal);}
    }
    @WrapOperation(method="tickEntity(Lnet/solocraft/entity/HunterEntity;)V",
        at=@At(value="INVOKE",target="Lnet/solocraft/entity/HunterEntity;getTarget()Lnet/minecraft/world/entity/LivingEntity;"),
        require=1,allow=1)
    private static LivingEntity huntersgates$observeOriginalTarget(HunterEntity body,Operation<LivingEntity> original){
        var value=original.call(body);NativeCoreDamageObservation.combatTarget(body,value);return value;
    }
    @Inject(method="execute(Lnet/minecraft/server/level/ServerLevel;Lnet/solocraft/entity/HunterEntity;Lnet/minecraft/world/entity/LivingEntity;Lcom/nexshey/huntersociety/data/SocietyHunterProfile;Lcom/nexshey/huntersociety/combat/HunterCombatAIManager$TeamState;Lcom/nexshey/huntersociety/combat/HunterSkillLibrary$Skill;D)Z",
        at=@At("HEAD"),require=1,allow=1)
    private static void huntersgates$observeExecuteEntry(CallbackInfoReturnable<Boolean> callback){
        NativeCoreDamageObservation.executeEntered();
    }
    @Inject(method="execute(Lnet/minecraft/server/level/ServerLevel;Lnet/solocraft/entity/HunterEntity;Lnet/minecraft/world/entity/LivingEntity;Lcom/nexshey/huntersociety/data/SocietyHunterProfile;Lcom/nexshey/huntersociety/combat/HunterCombatAIManager$TeamState;Lcom/nexshey/huntersociety/combat/HunterSkillLibrary$Skill;D)Z",
        at=@At("RETURN"),require=14,allow=14)
    private static void huntersgates$observeExecuteReturn(CallbackInfoReturnable<Boolean> callback){
        NativeCoreDamageObservation.executeReturned(callback.getReturnValueZ());
    }
}
