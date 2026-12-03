package com.huntersandgates.society.mixin;

import com.huntersandgates.society.commerce.DutyArmamentService;
import net.minecraft.world.entity.ai.behavior.ShowTradesToPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native trade previews may not replace or erase a currently owned duty gun.
 * Keep the villager's brain, interaction memories and trading behavior active. */
@Mixin(ShowTradesToPlayer.class)
public abstract class CityCivilianDutyDisplayMixin {
    @Inject(method="clearHeldItem(Lnet/minecraft/world/entity/npc/Villager;)V",at=@At("HEAD"),cancellable=true)
    private static void hg$retainDutyAfterTradePreview(Villager civilian,CallbackInfo callback){
        if(DutyArmamentService.retainNativeCivilianHand(civilian))callback.cancel();
    }

    @Inject(method="displayAsHeldItem(Lnet/minecraft/world/entity/npc/Villager;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),cancellable=true)
    private static void hg$retainDutyDuringTradePreview(Villager civilian,ItemStack display,CallbackInfo callback){
        if(DutyArmamentService.retainNativeCivilianHand(civilian))callback.cancel();
    }
}
