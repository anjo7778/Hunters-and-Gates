package com.huntersandgates.phone;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** A display/inspection item. The native license, identity, wallet and access records are the authority. */
final class CredentialItem extends Item {
    private final PhoneCredentials.Kind kind;
    CredentialItem(Properties props,PhoneCredentials.Kind kind){super(props);this.kind=kind;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(player.isSpectator()||!player.isAlive()||player.getCooldowns().isOnCooldown(this))
            return InteractionResultHolder.fail(stack);
        if(player instanceof ServerPlayer viewer){
            // The issued vehicle key doubles as its own restricted locator/controller.
            if(kind==PhoneCredentials.Kind.VEHICLE_KEY&&viewer.isShiftKeyDown()
                    &&ModList.get().isLoaded("hunter_society")&&PhoneNetwork.connected(viewer)){
                var registration=PhoneCredentialService.verifiedVehicleKey(viewer,stack);
                if(registration!=null){
                    var view=PhoneSafetyService.openKey(viewer,registration);
                    PhoneNetwork.open(viewer,new PhoneNetwork.Open(PhoneFeed.unavailable(),PhoneInbox.unavailable(false)).withSafety(view));
                    viewer.getCooldowns().addCooldown(this,40);
                    return InteractionResultHolder.sidedSuccess(stack,false);
                }
                viewer.displayClientMessage(Component.literal("Vehicle key is no longer authorized."),true);
                return InteractionResultHolder.fail(stack);
            }
            String message=ModList.get().isLoaded("hunter_society")?PhoneCredentialService.inspect(viewer,kind,stack)
                    :"Native credential service unavailable.";
            viewer.displayClientMessage(Component.literal(message),false);
            viewer.getCooldowns().addCooldown(this,20);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
}
