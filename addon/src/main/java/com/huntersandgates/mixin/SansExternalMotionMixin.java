package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.SansBoneMotionRules;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native forced displacement never becomes voluntary Blue/Orange evidence. No motion is intercepted or changed. */
@Mixin(Entity.class)
public abstract class SansExternalMotionMixin {
    @Inject(method="push(DDD)V",at=@At("HEAD"))
    private void huntersgates$impulse(double x,double y,double z,CallbackInfo ci){
        if((Object)this instanceof LivingEntity living&&x*x+y*y+z*z>.0001)SansBoneMotionRules.forced(living,20);
    }
    @Inject(method="teleportTo(DDD)V",at=@At("HEAD"))
    private void huntersgates$teleport(double x,double y,double z,CallbackInfo ci){
        if((Object)this instanceof LivingEntity living)SansBoneMotionRules.forced(living,4);
    }
    @Inject(method="move",at=@At("HEAD"))
    private void huntersgates$external(MoverType type,Vec3 delta,CallbackInfo ci){
        if(type!=MoverType.SELF&&type!=MoverType.PLAYER&&(Object)this instanceof LivingEntity living&&delta.lengthSqr()>.0001)SansBoneMotionRules.forced(living,10);
    }
}
