package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeCoreDamageObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Exact pinned native hurt/refusal/base-hurt calls, never a second damage or authority query. */
@Pseudo
@Mixin(targets="fr.saruki.slrdungeons.entity.mob.DungeonMobEntity",remap=false)
public abstract class NativeSocietyCoreDamageObservationGameTests {
    @WrapMethod(method="hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",require=1)
    private boolean huntersgates$observeHurt(DamageSource source,float amount,Operation<Boolean> original){
        var call=NativeCoreDamageObservation.beginHurt((LivingEntity)(Object)this,source,amount);
        boolean normal=false,value=false;
        try{value=original.call(source,amount);normal=true;return value;}
        finally{NativeCoreDamageObservation.endHurt(call,normal,value);}
    }
    @WrapOperation(method="hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
        at=@At(value="INVOKE",target="Lfr/saruki/slrdungeons/progress/GodDominion;refuses(Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/world/damagesource/DamageSource;)Z"),
        require=1,allow=1)
    private boolean huntersgates$observeRefusal(DungeonMobEntity receiver,DamageSource source,Operation<Boolean> original){
        boolean normal=false,value=false;
        try{value=original.call(receiver,source);normal=true;return value;}
        finally{NativeCoreDamageObservation.refusalReturned(receiver,source,normal,value);}
    }
    @WrapOperation(method="hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/monster/Monster;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
        require=1,allow=1)
    private boolean huntersgates$observeBaseHurt(DungeonMobEntity receiver,DamageSource source,float amount,Operation<Boolean> original){
        boolean normal=false,value=false;
        try{value=original.call(receiver,source,amount);normal=true;return value;}
        finally{NativeCoreDamageObservation.baseHurtReturned(receiver,source,normal,value);}
    }
}
