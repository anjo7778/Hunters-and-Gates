package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Ranked blunt weapons: native main-hand attack and bounded knockback; no vanilla mace smash. */
public final class BluntWeaponContent {
    public record Definition(String id,String metal,String grade,String rarity,int damage,float speed,
        int durability,int enchantability,float tierBonus,double knockback,String form){
        public String repair(){return HuntersGates.ID+":"+metal+"_ingot";}
        public String focus(){return id+"_impact_core";}
        public String haft(){return id+"_balanced_haft";}
    }
    public static final ResourceLocation IMPACT_ID=ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"blunt_impact");
    private static final List<Definition> DEFINITIONS=List.of(
        new Definition("argentite_mace","argentite","D","COMMON",7,1.05F,360,16,2F,0.3D,"mace"),
        new Definition("mithril_warhammer","mithril","C","UNCOMMON",10,0.75F,780,18,3F,0.6D,"warhammer"),
        new Definition("adamantite_maul","adamantite","B","RARE",13,0.7F,1080,18,4F,0.65D,"warhammer"),
        new Definition("orichalcum_sun_mace","orichalcum","A","RARE",12,1.1F,1220,20,4F,0.4D,"mace"),
        new Definition("aetherium_thunderhammer","aetherium","S","EPIC",16,0.75F,1450,20,5F,0.7D,"warhammer"),
        new Definition("abyssium_gravity_maul","abyssium","SS","EPIC",18,0.7F,1650,22,5F,0.75D,"warhammer"),
        new Definition("astralite_comet_mace","astralite","SSS","EPIC",18,1F,1850,24,6F,0.5D,"mace"),
        new Definition("voidsteel_dreadhammer","voidsteel","EX","LEGENDARY",22,0.7F,2100,24,6F,0.85D,"warhammer"),
        new Definition("primordium_earthshaker","primordium","X","MYTHICAL",25,0.65F,2600,26,7F,0.9D,"warhammer")
    );
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    private static final Map<String,DeferredHolder<Item,BluntItem>> BLUNT=new LinkedHashMap<>();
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
            BLUNT.put(d.id(),ITEMS.register(d.id(),()->new BluntItem(tier,new Item.Properties()
                .rarity(nativeRarity(d.rarity())).attributes(attributes(d,tier)))));
            for(String part:List.of(d.focus(),d.haft()))
                PARTS.put(part,ITEMS.register(part,()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON))));
        }
    }
    private static ItemAttributeModifiers attributes(Definition d,Tier tier){
        if(!Double.isFinite(d.knockback())||d.knockback()<0||d.knockback()>.9)throw new IllegalArgumentException("Invalid blunt impact");
        var base=SwordItem.createAttributes(tier,(int)(d.damage()-1F-d.tierBonus()),d.speed()-4F);
        var builder=ItemAttributeModifiers.builder();
        for(var e:base.modifiers())builder.add(e.attribute(),e.modifier(),e.slot());
        return builder.add(Attributes.ATTACK_KNOCKBACK,new AttributeModifier(IMPACT_ID,d.knockback(),
            AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND).build();
    }
    private static Rarity nativeRarity(String rarity){
        return switch(rarity){case "COMMON"->Rarity.COMMON;case "UNCOMMON"->Rarity.UNCOMMON;case "RARE"->Rarity.RARE;default->Rarity.EPIC;};
    }
    private static final class BluntItem extends SwordItem{
        BluntItem(Tier tier,Item.Properties properties){super(tier,properties);}
    }
    public static List<Definition> all(){return DEFINITIONS;}
    public static boolean isBluntWeapon(ItemStack stack){
        if(stack==null||stack.isEmpty()||!(stack.getItem() instanceof BluntItem))return false;
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals(HuntersGates.ID)&&BLUNT.containsKey(id.getPath());
    }
    public static boolean ownsRecipeOutput(String path){return BLUNT.containsKey(path)||PARTS.containsKey(path);}
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(BluntWeaponContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.COMBAT))BLUNT.values().forEach(h->event.accept(h.get()));
        if(ModList.get().isLoaded("slrforge")&&event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))
            PARTS.values().forEach(h->event.accept(h.get()));
    }
    private BluntWeaponContent(){}
}
