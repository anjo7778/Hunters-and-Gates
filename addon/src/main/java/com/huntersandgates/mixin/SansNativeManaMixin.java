package com.huntersandgates.mixin;
import com.huntersandgates.families.sans.SansNativePassives;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import net.solocraft.util.ManaRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ManaRules.class,remap=false)
public abstract class SansNativeManaMixin {
    @ModifyReturnValue(method="maximumMana",at=@At("RETURN"))
    private static double hg$sansStageMaximum(double original,Entity actor){return SansNativePassives.maximumMana(actor,original);}
}
