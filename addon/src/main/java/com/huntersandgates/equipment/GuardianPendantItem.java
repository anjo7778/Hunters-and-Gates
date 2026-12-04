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

/** Native emergency ward; hand and necklace activation share charges and a saved cooldown. */
public final class GuardianPendantItem extends Item {
    public static final int CHARGES=8,DURATION_TICKS=200,COOLDOWN_TICKS=900;
    public GuardianPendantItem(Properties properties){super(properties);}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        return ArtifactActivation.useInHand(ArtifactActivation.Kind.GUARDIAN,level,player,hand);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("item.huntersgates.guardian_pendant.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.huntersgates.guardian_pendant.charges",
            Math.max(0,CHARGES-stack.getDamageValue()),CHARGES).withStyle(ChatFormatting.AQUA));
        if(net.neoforged.fml.ModList.get().isLoaded("curios"))
            lines.add(Component.translatable("item.huntersgates.artifact.necklace_hint").withStyle(ChatFormatting.DARK_AQUA));
    }
}
