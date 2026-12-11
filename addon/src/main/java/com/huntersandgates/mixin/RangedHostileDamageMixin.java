package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.ranged.RangedHostileDamageObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Observation only: exactly one unchanged native hurt call and return value. */
@Mixin(LivingEntity.class)
public abstract class RangedHostileDamageMixin {
    @WrapMethod(method="hurt")
    private boolean huntersgates$observeHostileDamage(DamageSource source,float amount,Operation<Boolean> original){
        RangedHostileDamageObservation.Scope scope=null;
        try{scope=RangedHostileDamageObservation.begin((LivingEntity)(Object)this,source);}
        catch(RuntimeException failure){System.getLogger("SansHostileKarma").log(System.Logger.Level.ERROR,"Hostile action observation unavailable; native damage proceeds unchanged",failure);}
        try{
            boolean result=original.call(source,amount);
            if(scope!=null)try{RangedHostileDamageObservation.complete(scope,result);}
            catch(RuntimeException failure){System.getLogger("SansHostileKarma").log(System.Logger.Level.ERROR,"Hostile action evidence refused after native damage",failure);}
            return result;
        }finally{if(scope!=null)scope.close();}
    }
}
