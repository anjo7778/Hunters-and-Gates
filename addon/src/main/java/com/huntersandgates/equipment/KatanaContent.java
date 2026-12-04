package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Ranked katana items; Epic Fight owns the native Uchigatana moveset. */
public final class KatanaContent {
    public record Definition(String id,String metal,String grade,String rarity,int damage,float speed,
        int durability,int enchantability,float tierBonus){
        public String repair(){return HuntersGates.ID+":"+metal+"_ingot";}
        public String focus(){return id+"_wrap_focus";}
        public String grip(){return id+"_wrapped_grip";}
    }
    private static final List<Definition> DEFINITIONS=List.of(
        new Definition("argentite_katana","argentite","D","COMMON",6,1.7F,300,16,2F),
        new Definition("mithril_moonblade","mithril","C","UNCOMMON",7,1.75F,700,18,3F),
        new Definition("adamantite_crimson_edge","adamantite","B","RARE",9,1.65F,980,18,4F),
        new Definition("orichalcum_sunblade","orichalcum","A","RARE",11,1.7F,1120,20,4F),
        new Definition("aetherium_storm_katana","aetherium","S","EPIC",13,1.8F,1300,20,5F),
        new Definition("abyssium_nightfang","abyssium","SS","EPIC",15,1.65F,1500,22,5F),
        new Definition("astralite_starcleaver","astralite","SSS","EPIC",16,1.7F,1700,24,6F),
        new Definition("voidsteel_eclipse","voidsteel","EX","LEGENDARY",18,1.65F,1900,24,6F),
        new Definition("primordium_heavens_edge","primordium","X","MYTHICAL",20,1.6F,2350,26,7F)
    );
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    private static final Map<String,DeferredHolder<Item,KatanaItem>> KATANAS=new LinkedHashMap<>();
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
            KATANAS.put(d.id(),ITEMS.register(d.id(),()->new KatanaItem(tier,new Item.Properties()
                .rarity(nativeRarity(d.rarity())).attributes(SwordItem.createAttributes(tier,
                    (int)(d.damage()-1F-d.tierBonus()),d.speed()-4F)))));
            for(String part:List.of(d.focus(),d.grip()))
                PARTS.put(part,ITEMS.register(part,()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON))));
        }
    }
    private static Rarity nativeRarity(String rarity){
        return switch(rarity){case "COMMON"->Rarity.COMMON;case "UNCOMMON"->Rarity.UNCOMMON;case "RARE"->Rarity.RARE;default->Rarity.EPIC;};
    }
    private static final class KatanaItem extends SwordItem{
        KatanaItem(Tier tier,Item.Properties properties){super(tier,properties);}
    }
    public static List<Definition> all(){return DEFINITIONS;}
    public static boolean isKatana(ItemStack stack){
        if(stack==null||stack.isEmpty()||!(stack.getItem() instanceof KatanaItem))return false;
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals(HuntersGates.ID)&&KATANAS.containsKey(id.getPath());
    }
    public static boolean ownsRecipeOutput(String path){return KATANAS.containsKey(path)||PARTS.containsKey(path);}
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(KatanaContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.COMBAT))KATANAS.values().forEach(h->event.accept(h.get()));
        if(ModList.get().isLoaded("slrforge")&&event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))
            PARTS.values().forEach(h->event.accept(h.get()));
    }
    private KatanaContent(){}
}
