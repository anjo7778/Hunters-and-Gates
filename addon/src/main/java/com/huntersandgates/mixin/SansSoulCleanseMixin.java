package com.huntersandgates.mixin;
import com.huntersandgates.families.sans.SansSoulRefinements;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native milk/full cleansing also clears the finite soul refinement; it never creates a new effect. */
@Mixin(LivingEntity.class)
public abstract class SansSoulCleanseMixin {
    @Inject(method="removeAllEffects",at=@At("HEAD"))
    private void hg$cleanseSoulRefinement(CallbackInfoReturnable<Boolean> callback){
        var target=(LivingEntity)(Object)this;if(!target.level().isClientSide)SansSoulRefinements.cleanse(target);
    }
}
