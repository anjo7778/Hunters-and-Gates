package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.OsteoforgeEquipmentEscrow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Deny native slot, cursor, and hotbar-swap operations touching temporary equipment. */
@Mixin(AbstractContainerMenu.class)
public abstract class OsteoforgeMenuCustodyMixin {
    @Inject(method="clicked",at=@At("HEAD"),cancellable=true)
    private void huntersgates$protectManifestedEquipment(int slotId,int button,ClickType type,Player actor,CallbackInfo ci){
        if(!(actor instanceof ServerPlayer))return;
        var menu=(AbstractContainerMenu)(Object)this;
        boolean touches=OsteoforgeEquipmentEscrow.marked(menu.getCarried())
                ||slotId>=0&&slotId<menu.slots.size()&&OsteoforgeEquipmentEscrow.marked(menu.getSlot(slotId).getItem());
        if(type==ClickType.SWAP&&(button>=0&&button<9||button==40))
            touches|=OsteoforgeEquipmentEscrow.marked(actor.getInventory().getItem(button));
        if(touches)ci.cancel();
    }
}
