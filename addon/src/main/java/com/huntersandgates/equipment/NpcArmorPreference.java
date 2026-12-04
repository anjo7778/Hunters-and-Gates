package com.huntersandgates.equipment;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Read-only native armor preference. Does not equip items or change combat attributes. */
public final class NpcArmorPreference {
    public static boolean supportedSlot(EquipmentSlot slot){
        return slot==EquipmentSlot.HEAD||slot==EquipmentSlot.CHEST
            ||slot==EquipmentSlot.LEGS||slot==EquipmentSlot.FEET;
    }
    private static boolean comparable(ItemStack stack,EquipmentSlot slot){
        if(stack==null||stack.isEmpty()||!supportedSlot(slot)||stack.getCount()!=1
                ||!(stack.getItem() instanceof ArmorItem armor)||armor.getEquipmentSlot()!=slot
                ||!stack.isDamageableItem()||stack.getMaxDamage()<=0||stack.getDamageValue()<0
                ||stack.getDamageValue()>=stack.getMaxDamage())return false;
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        if(id.getNamespace().equals("minecraft"))return true;
        return GearProfiles.find(stack).filter(GearProfiles.Profile::armor).isPresent()
            &&EquipmentReinforcement.level(stack)>=0&&EquipmentReinforcement.evolution(stack)>=0
            &&EquipmentRunestones.socket(stack).valid();
    }
    public static boolean reviewedCandidate(ItemStack stack,EquipmentSlot slot){
        return comparable(stack,slot)&&GearProfiles.find(stack).filter(GearProfiles.Profile::armor).isPresent();
    }
    private static double additive(ItemStack stack,EquipmentSlot slot,Holder<Attribute> attribute){
        double value=0;
        for(var entry:stack.getAttributeModifiers().modifiers()){
            if(!entry.attribute().equals(attribute)||!entry.slot().test(slot))continue;
            double amount=entry.modifier().amount();
            if(!Double.isFinite(amount)
                    ||entry.modifier().operation()!=net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE)
                return Double.NaN;
            value+=amount;
        }
        return Double.isFinite(value)&&value>=0&&value<=1024?value:Double.NaN;
    }
    /** Provisional preference only, not the native damage formula. */
    public static double score(ItemStack stack,EquipmentSlot slot){
        if(!comparable(stack,slot))return 0;
        double defense=additive(stack,slot,Attributes.ARMOR);
        double toughness=additive(stack,slot,Attributes.ARMOR_TOUGHNESS);
        double resistance=additive(stack,slot,Attributes.KNOCKBACK_RESISTANCE);
        if(!Double.isFinite(defense)||!Double.isFinite(toughness)||!Double.isFinite(resistance))return 0;
        double condition=(double)(stack.getMaxDamage()-stack.getDamageValue())/stack.getMaxDamage();
        return (defense+.5*toughness+2*resistance)*(.5+.5*condition);
    }
    private static int element(ItemStack stack){
        if(!(stack.getItem() instanceof ArmorItem armor))return 0;
        if(ArmorContent.frostSet().contains(armor))return 1;
        if(ArmorContent.blazeSet().contains(armor))return 2;
        return 0;
    }
    public static boolean prefers(ItemStack candidate,ItemStack current,EquipmentSlot slot){
        if(!reviewedCandidate(candidate,slot)||current==null)return false;
        double offered=score(candidate,slot);
        if(offered<=0)return false;
        if(current.isEmpty())return true;
        if(!comparable(current,slot))return false;
        double existing=score(current,slot);
        if(existing<=0)return false;
        // Do not sacrifice known contextual enchantment, elemental or rune utility
        // in exchange for an approximate increase in generic physical protection.
        if(current.isEnchanted()&&!EnchantmentHelper.getEnchantmentsForCrafting(current)
                .equals(EnchantmentHelper.getEnchantmentsForCrafting(candidate)))return false;
        if(element(current)!=0&&element(current)!=element(candidate))return false;
        var oldSockets=EquipmentRunestones.socket(current);
        var newSockets=EquipmentRunestones.socket(candidate);
        if(!oldSockets.valid()||!newSockets.valid())return false;
        for(var old:oldSockets.runes())
            if(newSockets.runes().stream().noneMatch(r->r.family()==old.family()&&r.bonus()>=old.bonus()))return false;
        return offered>existing*1.05;
    }
    private NpcArmorPreference(){}
}
