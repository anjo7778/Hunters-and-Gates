package com.huntersandgates.equipment;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * An ordinary paid native anvil operation. The result preview is a copy;
 * vanilla takes the inputs and experience only when the result is collected.
 * No item repair, stat rewrite, family power or new currency is granted.
 */
public final class EquipmentReinforcement {
    public static final String LEVEL_KEY="huntersgates:reinforcement";
    private static boolean eligible(ItemStack stack){
        return stack.getCount()==1&&stack.isDamageableItem()
            &&GearProfiles.find(stack).filter(GearProfiles.Profile::reinforceable).isPresent();
    }
    /** Absent is level zero; malformed or future state is invalid, not reset. */
    public static int level(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(data==null||!data.contains(LEVEL_KEY))return 0;
        var tag=data.copyTag();
        if(!tag.contains(LEVEL_KEY,Tag.TAG_INT))return -1;
        int level=tag.getInt(LEVEL_KEY);
        return level>=1&&ReinforcementRules.valid(level)?level:-1;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void anvil(AnvilUpdateEvent event){
        var left=event.getLeft();var right=event.getRight();
        if(!right.is(EquipmentContent.RESONANCE_CRYSTAL.get())||!eligible(left))return;
        // Preserve another mod's explicit recipe result if one exists.
        if(event.isCanceled()||!event.getOutput().isEmpty())return;
        var next=ReinforcementRules.next(level(left),right.getCount(),event.getCost());
        String name=event.getName();
        // Renaming remains vanilla's separate operation. Do not silently drop
        // custom names while performing a paid enhancement.
        boolean rename=name!=null&&!name.equals(left.getHoverName().getString())
            &&(!name.isBlank()||left.has(DataComponents.CUSTOM_NAME));
        if(next.isEmpty()||rename){
            event.setCanceled(true);return;
        }
        var upgrade=next.orElseThrow();var output=left.copy();
        CustomData.update(DataComponents.CUSTOM_DATA,output,tag->tag.putInt(LEVEL_KEY,upgrade.nextLevel()));
        event.setOutput(output);
        event.setCost(upgrade.experienceLevels());
        event.setMaterialCost(upgrade.crystals());
    }

    public static ResourceLocation modifierId(GearProfiles.Profile profile){
        return ResourceLocation.fromNamespaceAndPath("huntersgates","reinforcement/"+ResourceLocation.parse(profile.id()).getPath());
    }
    /** Recompute on native attribute query, never accumulate persistent modifiers. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void attributes(ItemAttributeModifierEvent event){
        var stack=event.getItemStack();var profile=GearProfiles.find(stack).orElse(null);
        if(profile==null||!eligible(stack))return;
        int level=level(stack);
        if(level<1)return;
        var id=modifierId(profile);
        if(profile.weapon()){
            event.replaceModifier(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(id,ReinforcementRules.weaponBonus(level),AttributeModifier.Operation.ADD_VALUE),
                EquipmentSlotGroup.MAINHAND);
        }else if(profile.armor()&&stack.getItem() instanceof ArmorItem armor){
            event.replaceModifier(Attributes.ARMOR_TOUGHNESS,
                new AttributeModifier(id,ReinforcementRules.armorToughness(level),AttributeModifier.Operation.ADD_VALUE),
                EquipmentSlotGroup.bySlot(armor.getEquipmentSlot()));
        }
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event){
        var stack=event.getItemStack();var profile=GearProfiles.find(stack).orElse(null);
        if(profile==null)return;
        var lines=event.getToolTip();
        lines.add(Component.literal("Equipment grade: "+profile.grade()+"  |  "+profile.rarity()).withStyle(ChatFormatting.AQUA));
        if(!profile.reinforceable())return;
        int level=level(stack);
        if(level<0){lines.add(Component.literal("Invalid reinforcement data").withStyle(ChatFormatting.RED));return;}
        lines.add(Component.literal("Resonance reinforcement +"+level+" / +"+ReinforcementRules.MAX_LEVEL).withStyle(ChatFormatting.GRAY));
        if(level>0)lines.add(Component.literal(profile.weapon()?("+"+ReinforcementRules.weaponBonus(level)+" attack damage")
            :("+"+ReinforcementRules.armorToughness(level)+" armor toughness")).withStyle(ChatFormatting.GREEN));
        ReinforcementRules.next(level,ReinforcementRules.MAX_LEVEL,0).ifPresent(next->
            lines.add(Component.literal("Anvil: "+next.crystals()+" Resonance Crystal(s), "+next.experienceLevels()+"+ levels")
                .withStyle(ChatFormatting.DARK_GRAY)));
    }
    private EquipmentReinforcement(){}
}
