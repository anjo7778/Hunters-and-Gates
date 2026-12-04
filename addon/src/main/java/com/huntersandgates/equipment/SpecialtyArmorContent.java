package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Native role-specific armor; no duplicate SLR mana or stat owner. */
public final class SpecialtyArmorContent {
    private static final DeferredRegister<ArmorMaterial> MATERIALS=DeferredRegister.create(Registries.ARMOR_MATERIAL,HuntersGates.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    public static final DeferredHolder<ArmorMaterial,ArmorMaterial> GUARDIAN=MATERIALS.register("adamantite_guardian",
        ()->material("adamantite_guardian",new int[]{3,8,6,3},14,2.5F,.1F,
            ()->Ingredient.of(AdvancedMetalContent.ADAMANTITE.ingot().get()),true));
    public static final DeferredHolder<ArmorMaterial,ArmorMaterial> ARCANIST=MATERIALS.register("orichalcum_arcanist",
        ()->material("orichalcum_arcanist",new int[]{2,5,4,2},30,.5F,0F,
            ()->Ingredient.of(AdvancedMetalContent.ORICHALCUM.ingot().get()),false));
    private static ArmorMaterial material(String id,int[] points,int enchant,float toughness,float resistance,
                                          Supplier<Ingredient> repair,boolean plated){
        Map<ArmorItem.Type,Integer> defense=new EnumMap<>(ArmorItem.Type.class);
        defense.put(ArmorItem.Type.HELMET,points[0]);
        defense.put(ArmorItem.Type.CHESTPLATE,points[1]);
        defense.put(ArmorItem.Type.LEGGINGS,points[2]);
        defense.put(ArmorItem.Type.BOOTS,points[3]);
        defense.put(ArmorItem.Type.BODY,0);
        var overlay=new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,id));
        var layers=plated?List.of(new ArmorMaterial.Layer(ResourceLocation.withDefaultNamespace("netherite")),overlay):List.of(overlay);
        return new ArmorMaterial(defense,enchant,SoundEvents.ARMOR_EQUIP_IRON,repair,layers,toughness,resistance);
    }
    private static DeferredHolder<Item,ArmorItem> piece(String id,Holder<ArmorMaterial> mat,ArmorItem.Type type,int multiplier){
        return ITEMS.register(id,()->new ArmorItem(mat,type,
            new Item.Properties().durability(type.getDurability(multiplier)).rarity(Rarity.RARE)));
    }
    public static final DeferredHolder<Item,ArmorItem> GUARDIAN_HELMET=piece("adamantite_guardian_helmet",GUARDIAN,ArmorItem.Type.HELMET,38);
    public static final DeferredHolder<Item,ArmorItem> GUARDIAN_CHEST=piece("adamantite_guardian_chestplate",GUARDIAN,ArmorItem.Type.CHESTPLATE,38);
    public static final DeferredHolder<Item,ArmorItem> GUARDIAN_LEGS=piece("adamantite_guardian_leggings",GUARDIAN,ArmorItem.Type.LEGGINGS,38);
    public static final DeferredHolder<Item,ArmorItem> GUARDIAN_BOOTS=piece("adamantite_guardian_boots",GUARDIAN,ArmorItem.Type.BOOTS,38);
    public static final DeferredHolder<Item,ArmorItem> ARCANIST_HELMET=piece("orichalcum_arcanist_helmet",ARCANIST,ArmorItem.Type.HELMET,30);
    public static final DeferredHolder<Item,ArmorItem> ARCANIST_CHEST=piece("orichalcum_arcanist_chestplate",ARCANIST,ArmorItem.Type.CHESTPLATE,30);
    public static final DeferredHolder<Item,ArmorItem> ARCANIST_LEGS=piece("orichalcum_arcanist_leggings",ARCANIST,ArmorItem.Type.LEGGINGS,30);
    public static final DeferredHolder<Item,ArmorItem> ARCANIST_BOOTS=piece("orichalcum_arcanist_boots",ARCANIST,ArmorItem.Type.BOOTS,30);
    public static List<ArmorItem> guardianSet(){return List.of(GUARDIAN_HELMET.get(),GUARDIAN_CHEST.get(),GUARDIAN_LEGS.get(),GUARDIAN_BOOTS.get());}
    public static List<ArmorItem> arcanistSet(){return List.of(ARCANIST_HELMET.get(),ARCANIST_CHEST.get(),ARCANIST_LEGS.get(),ARCANIST_BOOTS.get());}
    public static void register(IEventBus bus){MATERIALS.register(bus);ITEMS.register(bus);bus.addListener(SpecialtyArmorContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.COMBAT)){
            guardianSet().forEach(event::accept);arcanistSet().forEach(event::accept);
        }
    }
    private SpecialtyArmorContent(){}
}
