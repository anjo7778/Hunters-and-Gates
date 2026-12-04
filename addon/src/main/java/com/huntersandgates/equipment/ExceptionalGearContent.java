package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Nonunique exceptional items. No ordinary manufacturing or creative-tab acquisition. */
public final class ExceptionalGearContent {
    private static final DeferredRegister<ArmorMaterial> MATERIALS=DeferredRegister.create(Registries.ARMOR_MATERIAL,HuntersGates.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    private static final Map<String,DeferredHolder<Item,? extends Item>> GEAR=new LinkedHashMap<>();
    static{
        weapon("sovereign_blade",3000,9F,10,-2.7F,28,"mana_crystal_omega");
        weapon("origin_edge",4200,13F,12,-2.5F,35,"mana_crystal_god");
        armor("celestial_guard",new int[]{4,9,8,5},72,5.5F,0.2F,32,"mana_crystal_omega","netherite","orichalcum_arcanist");
        armor("origin_regalia",new int[]{5,10,8,5},90,6F,0.225F,40,"mana_crystal_god","diamond","adamantite_guardian");
    }
    private static Ingredient repair(String item){
        return Ingredient.of(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,item)));
    }
    private static void weapon(String id,int durability,float bonus,int damage,float speed,int enchant,String material){
        Tier tier=new Tier(){
            @Override public TagKey<Block> getIncorrectBlocksForDrops(){return BlockTags.INCORRECT_FOR_DIAMOND_TOOL;}
            @Override public int getUses(){return durability;}
            @Override public float getSpeed(){return 9F;}
            @Override public float getAttackDamageBonus(){return bonus;}
            @Override public int getEnchantmentValue(){return enchant;}
            @Override public Ingredient getRepairIngredient(){return repair(material);}
        };
        GEAR.put(id,ITEMS.register(id,()->new SwordItem(tier,new Item.Properties().rarity(Rarity.EPIC)
            .attributes(SwordItem.createAttributes(tier,damage,speed)))));
    }
    private static void armor(String family,int[] points,int durability,float toughness,float resistance,int enchant,
                              String repair,String layer,String overlay){
        var material=MATERIALS.register(family,()->{
            var defense=new EnumMap<ArmorItem.Type,Integer>(ArmorItem.Type.class);
            defense.put(ArmorItem.Type.HELMET,points[0]);defense.put(ArmorItem.Type.CHESTPLATE,points[1]);
            defense.put(ArmorItem.Type.LEGGINGS,points[2]);defense.put(ArmorItem.Type.BOOTS,points[3]);defense.put(ArmorItem.Type.BODY,0);
            return new ArmorMaterial(defense,enchant,SoundEvents.ARMOR_EQUIP_IRON,()->repair(repair),
                List.of(new ArmorMaterial.Layer(ResourceLocation.withDefaultNamespace(layer)),
                    new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,overlay))),toughness,resistance);
        });
        for(var type:List.of(ArmorItem.Type.HELMET,ArmorItem.Type.CHESTPLATE,ArmorItem.Type.LEGGINGS,ArmorItem.Type.BOOTS)){
            String id=family+"_"+type.name().toLowerCase(Locale.ROOT);
            GEAR.put(id,ITEMS.register(id,()->new ArmorItem(material,type,
                new Item.Properties().rarity(Rarity.EPIC).durability(type.getDurability(durability)))));
        }
    }
    public static List<String> ids(){return GEAR.keySet().stream().map(id->HuntersGates.ID+":"+id).toList();}
    public static boolean isExceptional(ItemStack stack){
        if(stack==null||stack.isEmpty())return false;
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals(HuntersGates.ID)&&GEAR.containsKey(id.getPath());
    }
    public static void register(IEventBus bus){MATERIALS.register(bus);ITEMS.register(bus);}
    private ExceptionalGearContent(){}
}
