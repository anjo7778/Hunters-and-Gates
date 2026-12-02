package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Native melee polearms with one bounded vanilla main-hand reach modifier and a native Epic Fight spear preset. */
public final class PolearmContent {
    public static final double REACH_BONUS=1.0;
    public static final ResourceLocation REACH_ID=ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"polearm_reach");
    public record Definition(String id,String metal,String grade,String rarity,int damage,float speed,
        int durability,int enchantability,float tierBonus){
        public String repair(){return HuntersGates.ID+":"+metal+"_ingot";}
        public String focus(){return id+"_tip_focus";}
        public String shaft(){return id+"_shaft";}
    }
    private static final List<Definition> DEFINITIONS=List.of(
        new Definition("argentite_spear","argentite","D","COMMON",6,1.3F,340,16,2F),
        new Definition("mithril_lance","mithril","C","UNCOMMON",7,1.35F,740,18,3F),
        new Definition("adamantite_halberd","adamantite","B","RARE",9,1.15F,1020,18,4F),
        new Definition("orichalcum_glaive","orichalcum","A","RARE",10,1.25F,1180,20,4F),
        new Definition("aetherium_spear","aetherium","S","EPIC",12,1.3F,1400,20,5F),
        new Definition("abyssium_lance","abyssium","SS","EPIC",14,1.2F,1600,22,5F),
        new Definition("astralite_halberd","astralite","SSS","EPIC",15,1.25F,1800,24,6F),
        new Definition("voidsteel_glaive","voidsteel","EX","LEGENDARY",17,1.2F,2000,24,6F),
        new Definition("primordium_skyspike","primordium","X","MYTHICAL",19,1.15F,2500,26,7F)
    );
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    private static final Map<String,DeferredHolder<Item,PolearmItem>> POLEARMS=new LinkedHashMap<>();
    private static final Map<String,DeferredHolder<Item,Item>> PARTS=new LinkedHashMap<>();
    static{
        for(var d:DEFINITIONS){
            Tier tier=new Tier(){
                @Override public TagKey<Block> getIncorrectBlocksForDrops(){
                    return d.grade().equals("D")?BlockTags.INCORRECT_FOR_IRON_TOOL:BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
                }
                @Override public int getUses(){return d.durability();}
                @Override public float getSpeed(){return 6F;}
                @Override public float getAttackDamageBonus(){return d.tierBonus();}
                @Override public int getEnchantmentValue(){return d.enchantability();}
                @Override public Ingredient getRepairIngredient(){
                    return Ingredient.of(BuiltInRegistries.ITEM.get(ResourceLocation.parse(d.repair())));
                }
            };
            POLEARMS.put(d.id(),ITEMS.register(d.id(),()->new PolearmItem(tier,new Item.Properties()
                .rarity(nativeRarity(d.rarity())).attributes(attributes(d,tier)))));
            for(String part:List.of(d.focus(),d.shaft()))
                PARTS.put(part,ITEMS.register(part,()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON))));
        }
    }
    private static ItemAttributeModifiers attributes(Definition d,Tier tier){
        var base=SwordItem.createAttributes(tier,(int)(d.damage()-1F-d.tierBonus()),d.speed()-4F);
        var builder=ItemAttributeModifiers.builder();
        for(var e:base.modifiers())builder.add(e.attribute(),e.modifier(),e.slot());
        return builder.add(Attributes.ENTITY_INTERACTION_RANGE,
            new AttributeModifier(REACH_ID,REACH_BONUS,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND).build();
    }
    private static Rarity nativeRarity(String rarity){
        return switch(rarity){case "COMMON"->Rarity.COMMON;case "UNCOMMON"->Rarity.UNCOMMON;case "RARE"->Rarity.RARE;default->Rarity.EPIC;};
    }
    private static final class PolearmItem extends SwordItem{
        PolearmItem(Tier tier,Item.Properties properties){super(tier,properties);}
    }
    public static List<Definition> all(){return DEFINITIONS;}
    public static boolean isPolearm(ItemStack stack){
        if(stack==null||stack.isEmpty()||!(stack.getItem() instanceof PolearmItem))return false;
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals(HuntersGates.ID)&&POLEARMS.containsKey(id.getPath());
    }
    public static boolean ownsRecipeOutput(String path){return POLEARMS.containsKey(path)||PARTS.containsKey(path);}
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(PolearmContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.COMBAT))POLEARMS.values().forEach(h->event.accept(h.get()));
        if(ModList.get().isLoaded("slrforge")&&event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))
            PARTS.values().forEach(h->event.accept(h.get()));
    }
    private PolearmContent(){}
}
