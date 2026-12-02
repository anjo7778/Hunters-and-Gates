package com.huntersandgates.equipment;

import java.util.Arrays;
import java.util.Optional;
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

/** One permanent, paid socket on reviewed first-party weapons and armor. */
public final class EquipmentRunestones {
    public static final String SOCKET_KEY="huntersgates:equipment_runestone";
    public static final int BASE_XP=8;
    public enum Rune {
        PRECISION("precision",1.0), PROTECTION("protection",0.5), SWIFTNESS("swiftness",0.025);
        private final String id;
        private final double bonus;
        Rune(String id,double bonus){this.id=id;this.bonus=bonus;}
        public String id(){return id;}
        public double bonus(){return bonus;}
        public boolean supports(GearProfiles.Profile profile){
            return profile!=null&&(this==PRECISION?profile.weapon():profile.armor());
        }
        public boolean isItem(ItemStack stack){
            return stack.is(switch(this){
                case PRECISION -> EquipmentContent.PRECISION_RUNESTONE.get();
                case PROTECTION -> EquipmentContent.PROTECTION_RUNESTONE.get();
                case SWIFTNESS -> EquipmentContent.SWIFTNESS_RUNESTONE.get();
            });
        }
    }
    public static Optional<Rune> reagent(ItemStack stack){
        return Arrays.stream(Rune.values()).filter(r->r.isItem(stack)).findFirst();
    }
    public record Socket(boolean valid, Rune rune){}
    public static Socket socket(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(data==null||!data.contains(SOCKET_KEY))return new Socket(true,null);
        var tag=data.copyTag();
        if(!tag.contains(SOCKET_KEY,Tag.TAG_STRING))return new Socket(false,null);
        var profile=GearProfiles.find(stack).orElse(null);
        for(var rune:Rune.values())if(rune.id().equals(tag.getString(SOCKET_KEY))&&rune.supports(profile))
            return new Socket(true,rune);
        return new Socket(false,null);
    }
    public static boolean eligible(ItemStack stack){
        return stack.getCount()==1&&stack.isDamageableItem()
            &&GearProfiles.find(stack).filter(GearProfiles.Profile::reinforceable).isPresent();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void anvil(AnvilUpdateEvent event){
        var rune=reagent(event.getRight()).orElse(null);
        if(rune==null||!eligible(event.getLeft())||event.isCanceled()||!event.getOutput().isEmpty())return;
        var left=event.getLeft();
        var profile=GearProfiles.find(left).orElseThrow();
        var socket=socket(left);
        String name=event.getName();
        boolean rename=name!=null&&!name.equals(left.getHoverName().getString())
            &&(!name.isBlank()||left.has(DataComponents.CUSTOM_NAME));
        long prior=event.getCost();
        if(!socket.valid()||socket.rune()!=null||!rune.supports(profile)||rename
            ||EquipmentReinforcement.level(left)<0||EquipmentReinforcement.evolution(left)<0
            ||prior<0||prior>ReinforcementRules.MAX_ANVIL_COST-BASE_XP){
            event.setCanceled(true);return;
        }
        var output=left.copy();
        CustomData.update(DataComponents.CUSTOM_DATA,output,tag->tag.putString(SOCKET_KEY,rune.id()));
        event.setOutput(output);
        event.setCost((int)prior+BASE_XP);
        event.setMaterialCost(1);
    }
    public static ResourceLocation modifierId(GearProfiles.Profile profile){
        return ResourceLocation.fromNamespaceAndPath("huntersgates","runestone/"+ResourceLocation.parse(profile.id()).getPath());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void attributes(ItemAttributeModifierEvent event){
        var stack=event.getItemStack();
        if(!eligible(stack)||EquipmentReinforcement.level(stack)<0||EquipmentReinforcement.evolution(stack)<0)return;
        var socket=socket(stack);
        if(!socket.valid()||socket.rune()==null)return;
        var rune=socket.rune();
        var profile=GearProfiles.find(stack).orElseThrow();
        var slot=profile.weapon()?EquipmentSlotGroup.MAINHAND:
            EquipmentSlotGroup.bySlot(((ArmorItem)stack.getItem()).getEquipmentSlot());
        var attribute=switch(rune){
            case PRECISION -> Attributes.ATTACK_DAMAGE;
            case PROTECTION -> Attributes.ARMOR_TOUGHNESS;
            case SWIFTNESS -> Attributes.MOVEMENT_SPEED;
        };
        var operation=rune==Rune.SWIFTNESS?AttributeModifier.Operation.ADD_MULTIPLIED_BASE:AttributeModifier.Operation.ADD_VALUE;
        event.replaceModifier(attribute,new AttributeModifier(modifierId(profile),rune.bonus(),operation),slot);
    }
    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event){
        var stack=event.getItemStack();
        var rune=reagent(stack).orElse(null);
        if(rune!=null){
            EquipmentMarketValue.profile(stack).ifPresent(p->event.getToolTip().add(
                Component.literal("Equipment grade: "+p.grade()+" | "+p.rarity()).withStyle(ChatFormatting.AQUA)));
            event.getToolTip().add(Component.literal("Anvil: one empty compatible socket, 8+ XP levels").withStyle(ChatFormatting.GRAY));
            event.getToolTip().add(Component.literal(description(rune)).withStyle(ChatFormatting.AQUA));
            return;
        }
        if(!eligible(stack))return;
        var socket=socket(stack);
        if(!socket.valid())event.getToolTip().add(Component.literal("Invalid runestone data").withStyle(ChatFormatting.RED));
        else if(socket.rune()==null)event.getToolTip().add(Component.literal("Rune socket: empty (1)").withStyle(ChatFormatting.GRAY));
        else event.getToolTip().add(Component.literal("Rune socket: "+description(socket.rune())).withStyle(ChatFormatting.AQUA));
    }
    private static String description(Rune rune){
        return switch(rune){
            case PRECISION -> "Precision: +1 attack damage (weapon)";
            case PROTECTION -> "Protection: +0.5 armor toughness (armor)";
            case SWIFTNESS -> "Swiftness: +2.5% base movement speed (armor)";
        };
    }
    private EquipmentRunestones(){}
}
