package com.huntersandgates.equipment;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A saved world-unique renewable ward, not a craftable or creative-tab item. */
public final class EternalAegisItem extends Item {
    public EternalAegisItem(Properties properties){super(properties);}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        return ArtifactActivation.useInHand(ArtifactActivation.Kind.AEGIS,level,player,hand);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("item.huntersgates.eternal_aegis.desc").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(UniqueAegisService.hasToken(stack)?"item.huntersgates.eternal_aegis.token":"item.huntersgates.eternal_aegis.inert")
            .withStyle(UniqueAegisService.hasToken(stack)?ChatFormatting.GRAY:ChatFormatting.RED));
        if(net.neoforged.fml.ModList.get().isLoaded("curios"))
            lines.add(Component.translatable("item.huntersgates.eternal_aegis.hint").withStyle(ChatFormatting.DARK_AQUA));
    }
}
