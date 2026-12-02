package com.huntersandgates.equipment;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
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
        var stack=player.getItemInHand(hand);
        if(!stack.is(this)||stack.getCount()!=1||remaining(stack)==0||!player.isAlive()||player.isSpectator()
            ||player.getHealth()>=player.getMaxHealth()||player.hasEffect(MobEffects.REGENERATION)
            ||player.getCooldowns().isOnCooldown(this))return InteractionResultHolder.fail(stack);
        if(level.isClientSide)return InteractionResultHolder.success(stack);
        if(!(player instanceof ServerPlayer serverPlayer))return InteractionResultHolder.fail(stack);
        var key=ArtifactCooldowns.REGENERATION_RING;
        long remainingTicks=ArtifactCooldowns.remaining(serverPlayer,key);
        if(remainingTicks!=0){
            // Synchronize the native UI after reconnect without resetting the
            // authoritative saved deadline. Corrupt data remains blocked.
            if(remainingTicks>0&&remainingTicks<=COOLDOWN_TICKS)
                player.getCooldowns().addCooldown(this,(int)remainingTicks);
            return InteractionResultHolder.fail(stack);
        }
        long token=ArtifactCooldowns.tryStart(serverPlayer,key,COOLDOWN_TICKS);
        if(token<0)return InteractionResultHolder.fail(stack);
        if(!player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,DURATION_TICKS,AMPLIFIER))){
            ArtifactCooldowns.rollback(serverPlayer,key,token);return InteractionResultHolder.fail(stack);
        }
        if(!player.getAbilities().instabuild){
            int left=remaining(stack)-1;
            if(left==0)stack.shrink(1);
            else CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putInt(SPENT,CHARGES-left));
        }
        player.getCooldowns().addCooldown(this,COOLDOWN_TICKS);
        return InteractionResultHolder.consume(stack);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("item.huntersgates.regeneration_ring.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.huntersgates.regeneration_ring.charges",remaining(stack),CHARGES)
            .withStyle(ChatFormatting.AQUA));
    }
}
