package com.huntersandgates.equipment;

import java.util.List;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Matching native rune pieces reduce only their designated elemental health damage. */
public final class RuneArmorProtection {
    public static final float PER_PIECE=0.075F;
    public static final int MAX_PIECES=4;
    public static int wornPieces(LivingEntity actor,List<ArmorItem> set){
        int count=0;
        for(var item:set){
            var stack=actor.getItemBySlot(item.getEquipmentSlot());
            if(stack.is(item)&&stack.getCount()==1
                &&(!stack.isDamageableItem()||stack.getDamageValue()<stack.getMaxDamage()))count++;
        }
        return Math.min(MAX_PIECES,count);
    }
    @SubscribeEvent(priority=EventPriority.LOW)
    public static void protect(LivingDamageEvent.Pre event){
        var actor=event.getEntity();
        if(actor.level().isClientSide)return;
        float amount=event.getNewDamage();
        if(!Float.isFinite(amount)||amount<=0)return;
        var source=event.getSource();
        // Exact native freezing damage, or the game's fire damage tag. No guessed
        // magic element, generic physical protection or periodic potion refresh.
        boolean frost=source.is(DamageTypes.FREEZE);
        boolean blaze=source.is(DamageTypeTags.IS_FIRE);
        if(frost==blaze)return; // neither or an ambiguous dual-element source
        if(TournamentSuppression.limited(actor)||TournamentService.protectedEntity(actor))return;
        int pieces=wornPieces(actor,frost?ArmorContent.frostSet():ArmorContent.blazeSet());
        if(pieces>0)event.setNewDamage(amount*(1F-PER_PIECE*pieces));
    }
    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event){
        var item=event.getItemStack().getItem();
        if(!(item instanceof ArmorItem armor))return;
        String key=ArmorContent.frostSet().contains(armor)?"frost":
            ArmorContent.blazeSet().contains(armor)?"blaze":null;
        if(key!=null)event.getToolTip().add(Component.translatable("item.huntersgates.rune_protection."+key)
            .withStyle(ChatFormatting.AQUA));
    }
    private RuneArmorProtection(){}
}
