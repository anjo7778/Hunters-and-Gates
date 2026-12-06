package com.huntersandgates.phone;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** First actual use binds a blank device. The UUID is a device restriction, never a credential. */
public final class SmartphoneItem extends Item {
    private static final String OWNER = "hg_phone_owner";
    public SmartphoneItem(Properties properties) { super(properties); }

    public static boolean ownedBy(ItemStack stack, ServerPlayer player) {
        if (!stack.is(PhoneItems.SMARTPHONE.get())) return false;
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.hasUUID(OWNER) && player.getUUID().equals(tag.getUUID(OWNER));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSpectator() || !player.isAlive() || player.getCooldowns().isOnCooldown(this))
            return InteractionResultHolder.fail(stack);
        if (level.isClientSide) return InteractionResultHolder.sidedSuccess(stack, true);
        if (!(player instanceof ServerPlayer owner) || !PhoneNetwork.connected(owner))
            return InteractionResultHolder.fail(stack);
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (data.contains(OWNER) && (!data.hasUUID(OWNER) || !owner.getUUID().equals(data.getUUID(OWNER)))) {
            owner.displayClientMessage(Component.literal("This smartphone is bound to another owner or has invalid ownership data."), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!data.contains(OWNER)) CustomData.update(DataComponents.CUSTOM_DATA, stack,
                tag -> tag.putUUID(OWNER, owner.getUUID()));
        // No client-provided identity, account ID, target or private-System request is accepted.
        owner.getCooldowns().addCooldown(this, 40);
        PhoneBankSessions.invalidate(owner);
        if (ModList.get().isLoaded("hunter_society")) { PhoneMarketService.invalidate(owner); PhoneEstateService.invalidate(owner); PhoneCredentialService.invalidate(owner); PhoneSafetyService.invalidate(owner); PhoneTravelService.invalidate(owner); PhoneFinanceService.invalidate(owner); PhoneChatService.invalidate(owner); }
        if (owner.isShiftKeyDown()) PhoneProfiles.toggle(owner);
        PhoneNetwork.Open view = ModList.get().isLoaded("hunter_society")
                ? PhoneSociety.open(owner) : new PhoneNetwork.Open(PhoneFeed.unavailable(),
                PhoneInbox.unavailable(PhoneProfiles.read(owner).map(PhoneInbox.State::alerts).orElse(false))).withBank(PhoneCredits.snapshot(owner));
        if(ModList.get().isLoaded("hunter_society")){
            PhoneCrisisAlerts.poll(owner,false);
            view=view.withEstate(PhoneEstateService.open(owner)).withCredentials(PhoneCredentialService.open(owner)).withSafety(PhoneSafetyService.open(owner))
                    .withTravel(PhoneTravelService.open(owner)).withFinance(PhoneFinanceService.open(owner)).withChat(PhoneChatService.open(owner));
        }
        PhoneNetwork.open(owner, view.withMap(PhoneMapService.snapshot(owner)).withPreferences(PhonePreferencesService.open(owner)));
        return InteractionResultHolder.sidedSuccess(stack, false);
    }
}
