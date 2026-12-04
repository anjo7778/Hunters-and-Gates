package com.huntersandgates.immersion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Portable, read-only Gate instrument. Uses existing native threat information, not hidden stats. */
public final class GateScannerItem extends Item {
    private final boolean advanced;

    public GateScannerItem(Properties properties) { this(properties,false); }
    public GateScannerItem(Properties properties, boolean advanced) {
        super(properties);
        this.advanced = advanced;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            if (serverPlayer.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            String reading = ModList.get().isLoaded("hunter_society")
                    ? GateScannerService.read(serverPlayer,advanced)
                    : "Gate scanner: compatible Gate assessment service unavailable.";
            serverPlayer.displayClientMessage(Component.literal(reading), true);
            serverPlayer.getCooldowns().addCooldown(this, 20);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
