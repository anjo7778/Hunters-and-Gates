package com.huntersandgates.equipment.mixin;

import com.huntersandgates.society.commerce.WorkshopGuardedInventory;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Exact Forgeworks 1.0.0 audited inventory accessors. Configuration loads
 * only with both optional native owners present. No raw handler escape API. */
@Pseudo
@Mixin(targets={"net.slrforge.block.entity.AbstractStationTileEntity",
    "net.slrforge.block.entity.ManaPylonTileEntity"},remap=false)
public abstract class NativeWorkshopInventoryMixin {
    @Inject(method="getItemHandler(Lnet/minecraft/core/Direction;)Lnet/neoforged/neoforge/items/IItemHandler;",
        at=@At("RETURN"),cancellable=true,remap=false)
    private void huntersgates$protectWorkshopInventory(Direction side,CallbackInfoReturnable<IItemHandler> callback){
        var original=callback.getReturnValue();
        var guarded=WorkshopGuardedInventory.wrap((BlockEntity)(Object)this,original);
        if(guarded!=original)callback.setReturnValue(guarded);
    }
}
