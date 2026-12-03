package com.huntersandgates.society.mixin;

import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.DutyArmamentService;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep native draw/sheath behavior while retaining the sole owned item's components and wear. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.equipment.HunterEquipmentManager",remap=false)
public abstract class CommerceEquipmentMixin {
    @Inject(method="equipIfDifferent(Lnet/solocraft/entity/HunterEntity;Lnet/minecraft/world/entity/EquipmentSlot;Ljava/lang/String;)V",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$drawOriginal(HunterEntity hunter,EquipmentSlot slot,String itemId,CallbackInfo callback) {
        if(DutyArmamentService.retainNativeHand(hunter,slot)){callback.cancel();return;}
        if(CommerceService.equipOwned(hunter,slot,itemId))callback.cancel();
    }
    @Redirect(method="clearHands(Lnet/solocraft/entity/HunterEntity;)V",at=@At(value="INVOKE",
            target="Lnet/solocraft/entity/HunterEntity;setItemSlot(Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/item/ItemStack;)V"),require=2)
    private static void huntersgates$storeBeforeSheathing(HunterEntity hunter,EquipmentSlot slot,ItemStack replacement) {
        boolean retained=DutyArmamentService.retainNativeHand(hunter,slot);
        if(slot==EquipmentSlot.MAINHAND)CommerceService.captureOwnedEquipment(hunter,true);
        if(!retained)hunter.setItemSlot(slot,replacement);
    }
}
