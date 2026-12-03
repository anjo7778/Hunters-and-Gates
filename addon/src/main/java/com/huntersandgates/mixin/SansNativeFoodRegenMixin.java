package com.huntersandgates.mixin;
import com.huntersandgates.families.sans.SansNativePassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FoodData.class)
public abstract class SansNativeFoodRegenMixin {
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;heal(F)V"))
    private void hg$sansNativeRegeneration(Player player,float amount,Operation<Void> original){
        original.call(player,SansNativePassives.healthRegen(player,amount));
    }
}
