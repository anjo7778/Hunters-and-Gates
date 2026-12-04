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

/** First-party battleaxes use the real native axe item rather than a renamed sword. */
public final class BattleAxeContent {
    public record Definition(String id,String metal,String grade,String rarity,int damage,float speed,
        int durability,int enchantability,float tierBonus){
        public String repair(){return HuntersGates.ID+":"+metal+"_ingot";}
        public String haft(){return id+"_haft";}
    }
    private static final List<Definition> DEFINITIONS=List.of(
        new Definition("argentite_battleaxe","argentite","D","COMMON",8,0.9F,320,16,2F),
        new Definition("mithril_waraxe","mithril","C","UNCOMMON",9,0.95F,720,18,3F),
        new Definition("adamantite_cleaver","adamantite","B","RARE",11,0.85F,1000,18,4F),
        new Definition("orichalcum_executioner","orichalcum","A","RARE",12,0.9F,1150,20,4F),
        new Definition("aetherium_battleaxe","aetherium","S","EPIC",14,0.95F,1350,20,5F),
        new Definition("abyssium_waraxe","abyssium","SS","EPIC",16,0.85F,1550,22,5F),
        new Definition("astralite_cleaver","astralite","SSS","EPIC",17,0.9F,1750,24,6F),
        new Definition("voidsteel_executioner","voidsteel","EX","LEGENDARY",19,0.85F,1950,24,6F),
        new Definition("primordium_worldsplitter","primordium","X","MYTHICAL",22,0.8F,2400,26,7F)
    );
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    private static final Map<String,DeferredHolder<Item,AxeItem>> AXES=new LinkedHashMap<>();
    private static final Map<String,DeferredHolder<Item,Item>> HAFTS=new LinkedHashMap<>();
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
            AXES.put(d.id(),ITEMS.register(d.id(),()->new NativeBattleAxe(tier,
                new Item.Properties().rarity(nativeRarity(d.rarity())).attributes(
                    AxeItem.createAttributes(tier,d.damage()-1F-d.tierBonus(),d.speed()-4F)))));
            HAFTS.put(d.haft(),ITEMS.register(d.haft(),()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON))));
        }
    }
    private static Rarity nativeRarity(String rarity){
        return switch(rarity){case "COMMON"->Rarity.COMMON;case "UNCOMMON"->Rarity.UNCOMMON;case "RARE"->Rarity.RARE;default->Rarity.EPIC;};
    }
    private static final class NativeBattleAxe extends AxeItem{
        NativeBattleAxe(Tier tier,Item.Properties properties){super(tier,properties);}
    }
    public static List<Definition> all(){return DEFINITIONS;}
    public static boolean isBattleAxe(ItemStack stack){
        if(stack==null||stack.isEmpty()||!(stack.getItem() instanceof NativeBattleAxe))return false;
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals(HuntersGates.ID)&&AXES.containsKey(id.getPath());
    }
    public static boolean ownsRecipeOutput(String path){return AXES.containsKey(path)||HAFTS.containsKey(path);}
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(BattleAxeContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.COMBAT))AXES.values().forEach(h->event.accept(h.get()));
        if(ModList.get().isLoaded("slrforge")&&event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))
            HAFTS.values().forEach(h->event.accept(h.get()));
    }
    private BattleAxeContent(){}
}
