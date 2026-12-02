package com.huntersandgates.equipment;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Paid native-crafted precursor; only the first successful world attunement creates the relic. */
public final class AegisFrameItem extends Item {
    public AegisFrameItem(Properties properties){super(properties);}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        if(level.isClientSide)return InteractionResultHolder.success(player.getItemInHand(hand));
        if(!(player instanceof ServerPlayer server))return InteractionResultHolder.fail(player.getItemInHand(hand));
        var result=UniqueAegisService.awaken(server,hand);
        boolean ok=result==ArtifactActivation.Result.ACTIVATED;
        player.displayClientMessage(Component.translatable(ok?"message.huntersgates.aegis.awakened":"message.huntersgates.aegis.unavailable"),true);
        return ok?InteractionResultHolder.consume(player.getItemInHand(hand)):InteractionResultHolder.fail(player.getItemInHand(hand));
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("item.huntersgates.aegis_frame.desc").withStyle(ChatFormatting.GRAY));
    }
}
