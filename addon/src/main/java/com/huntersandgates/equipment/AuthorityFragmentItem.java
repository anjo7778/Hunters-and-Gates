package com.huntersandgates.equipment;

import com.huntersandgates.platform.PowerCatalog;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A physical discovery. Merely carrying or using it does not grant a power, rank or System. */
public final class AuthorityFragmentItem extends Item {
    public AuthorityFragmentItem(Properties properties) { super(properties); }
    @Override public Component getName(ItemStack stack) {
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        String family = custom == null ? "" : custom.copyTag().getCompound(NativeAuthorityDiscovery.TOKEN).getString("family");
        var definition = PowerCatalog.get().families().get(family);
        return definition == null ? Component.translatable("item.huntersgates.authority_fragment")
                : Component.translatable("item.huntersgates.authority_fragment.named", definition.name());
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.huntersgates.authority_fragment.desc").withStyle(ChatFormatting.GRAY));
    }
}
