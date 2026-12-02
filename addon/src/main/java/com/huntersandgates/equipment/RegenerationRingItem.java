package com.huntersandgates.equipment;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Paid limited-use healing artifact; not a new mana or progression source. */
public final class RegenerationRingItem extends Item {
    public static final int CHARGES=6,DURATION_TICKS=200,AMPLIFIER=1,COOLDOWN_TICKS=1800;
    public static final String SPENT="huntersgates:regeneration_ring_spent";
    public RegenerationRingItem(Properties properties){super(properties);}
    public static int remaining(ItemStack stack){
        if(stack==null||stack.isEmpty())return 0;
        var custom=stack.get(DataComponents.CUSTOM_DATA);
        if(custom==null||!custom.contains(SPENT))return CHARGES;
        var tag=custom.copyTag();
        if(!tag.contains(SPENT,Tag.TAG_INT))return 0;
        int used=tag.getInt(SPENT);
        return used>=0&&used<CHARGES?CHARGES-used:0;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        return ArtifactActivation.useInHand(ArtifactActivation.Kind.REGENERATION,level,player,hand);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("item.huntersgates.regeneration_ring.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.huntersgates.regeneration_ring.charges",remaining(stack),CHARGES)
            .withStyle(ChatFormatting.AQUA));
        if(net.neoforged.fml.ModList.get().isLoaded("curios"))
            lines.add(Component.translatable("item.huntersgates.artifact.ring_hint").withStyle(ChatFormatting.DARK_AQUA));
    }
}
