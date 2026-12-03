package com.huntersandgates.society.mixin;

import com.huntersandgates.society.commerce.CommerceService;
import net.minecraft.world.entity.EquipmentSlot;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep native draw/sheath behavior while retaining the sole owned item's components and wear. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.equipment.HunterEquipmentManager",remap=false)
public abstract class CommerceEquipmentMixin {
    @Inject(method="equipIfDifferent(Lnet/solocraft/entity/HunterEntity;Lnet/minecraft/world/entity/EquipmentSlot;Ljava/lang/String;)V",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$drawOriginal(HunterEntity hunter,EquipmentSlot slot,String itemId,CallbackInfo callback) {
        if(slot==EquipmentSlot.MAINHAND)
            com.huntersandgates.society.commerce.DutyArmamentService.release(hunter);
        if(CommerceService.equipOwned(hunter,slot,itemId))callback.cancel();
    }
    @Inject(method="clearHands(Lnet/solocraft/entity/HunterEntity;)V",at=@At("HEAD"))
    private static void huntersgates$storeBeforeSheathing(HunterEntity hunter,CallbackInfo callback) {
        com.huntersandgates.society.commerce.DutyArmamentService.release(hunter);
        CommerceService.captureOwnedEquipment(hunter,true);
    }
    @Inject(method="sheath(Lnet/solocraft/entity/HunterEntity;)V",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$keepOriginalWorkingAxe(HunterEntity hunter,CallbackInfo callback) {
        if(com.huntersandgates.society.commerce.TimberService.retainAxeDuringWork(hunter))callback.cancel();
    }
}
