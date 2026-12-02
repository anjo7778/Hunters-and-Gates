package com.huntersandgates.immersion;

import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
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

/** Carryable card; neither its existence nor editable item data grants entry or registration. */
public final class HunterLicenseCard extends Item {
    private static final String OWNER = "huntersgates_license_holder";

    public HunterLicenseCard(Properties properties) { super(properties); }

    public static UUID holder(ItemStack stack) {
        if (!stack.is(ImmersionItems.HUNTER_LICENSE.get())) return null;
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return data.hasUUID(OWNER) ? data.getUUID(OWNER) : null;
    }

    static ItemStack issueTo(UUID owner) {
        ItemStack stack = new ItemStack(ImmersionItems.HUNTER_LICENSE.get());
        CompoundTag data = new CompoundTag();
        data.putUUID(OWNER, owner);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            String message = ModList.get().isLoaded("hunter_society")
                    ? HunterLicenseService.inspect(serverPlayer, stack)
                    : "Association records are unavailable.";
            serverPlayer.displayClientMessage(Component.literal(message), true);
            serverPlayer.getCooldowns().addCooldown(this, 10);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
