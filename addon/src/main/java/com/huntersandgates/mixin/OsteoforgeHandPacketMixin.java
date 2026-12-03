package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.OsteoforgeEquipmentEscrow;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The vanilla hand-swap, drop and selected-slot paths are separate from container clicks. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class OsteoforgeHandPacketMixin {
    @Shadow public ServerPlayer player;
    @Inject(method="handlePlayerAction",at=@At("HEAD"),cancellable=true)
    private void huntersgates$protectNativeHand(ServerboundPlayerActionPacket packet,CallbackInfo ci){
        if(player.getServer()==null||!player.getServer().isSameThread())return;
        var action=packet.getAction();
        if(OsteoforgeEquipmentEscrow.marked(player.getMainHandItem())
                &&(action==ServerboundPlayerActionPacket.Action.DROP_ITEM
                ||action==ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS
                ||action==ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND))ci.cancel();
        else if(action==ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND
                &&OsteoforgeEquipmentEscrow.marked(player.getOffhandItem()))ci.cancel();
    }
    @Inject(method="handleSetCarriedItem",at=@At("HEAD"),cancellable=true)
    private void huntersgates$lockManifestedSlot(ServerboundSetCarriedItemPacket packet,CallbackInfo ci){
        if(player.getServer()==null||!player.getServer().isSameThread())return;
        if(packet.getSlot()!=player.getInventory().selected&&OsteoforgeEquipmentEscrow.marked(player.getMainHandItem())){
            ci.cancel();
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(player.getInventory().selected));
        }
    }
}
