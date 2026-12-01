package com.huntersandgates.equipment;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Manual emergency ward using vanilla absorption. Never overwrites another active absorption source. */
public final class GuardianPendantItem extends Item {
    public static final int CHARGES=8,DURATION_TICKS=200,COOLDOWN_TICKS=900;
    public GuardianPendantItem(Properties properties){super(properties);}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(stack.isEmpty()||!stack.is(this)||stack.getDamageValue()>=CHARGES||player.isSpectator()
            ||player.getCooldowns().isOnCooldown(this)||player.hasEffect(MobEffects.ABSORPTION)
            ||player.getAbsorptionAmount()>0F)return InteractionResultHolder.fail(stack);
        if(level.isClientSide)return InteractionResultHolder.success(stack);
        if(!player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,DURATION_TICKS,0)))
            return InteractionResultHolder.fail(stack);
        // Exact finite charge cost; does not borrow an awakening, mana pool or XP.
        if(!player.getAbilities().instabuild){
            int next=stack.getDamageValue()+1;
            if(next>=CHARGES)stack.shrink(1);
            else stack.setDamageValue(next);
        }
        player.getCooldowns().addCooldown(this,COOLDOWN_TICKS);
        return InteractionResultHolder.consume(stack);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("item.huntersgates.guardian_pendant.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.huntersgates.guardian_pendant.charges",
            Math.max(0,CHARGES-stack.getDamageValue()),CHARGES).withStyle(ChatFormatting.AQUA));
    }
}
