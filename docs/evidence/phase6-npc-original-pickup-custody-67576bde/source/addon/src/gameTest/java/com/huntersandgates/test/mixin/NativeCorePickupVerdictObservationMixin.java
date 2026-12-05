package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeCoreCollectionObservation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Test-only final event result: the original dispatch and native pickup remain unchanged. */
@Mixin(value=EventHooks.class,remap=false)
public abstract class NativeCorePickupVerdictObservationMixin {
    @Inject(method="fireItemPickupPre(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/entity/player/Player;)Lnet/neoforged/neoforge/event/entity/player/ItemEntityPickupEvent$Pre;",
            at=@At("RETURN"),require=1)
    private static void huntersgates$pickupReturned(ItemEntity item,Player player,
            CallbackInfoReturnable<ItemEntityPickupEvent.Pre> result){
        NativeCoreCollectionObservation.pickupPreReturned(item,player,result.getReturnValue());
    }
}
