package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Specialty metal factory. No gate generation or new progression owner. */
public final class AdvancedMetalContent {
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,HuntersGates.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    public record Family(DeferredHolder<Block,Block> ore, DeferredHolder<Item,BlockItem> oreItem,
                         DeferredHolder<Item,Item> raw, DeferredHolder<Item,Item> ingot,
                         DeferredHolder<Item,SwordItem> weapon) {}
    public static final Family ADAMANTITE=metal("adamantite","adamantite_greatsword",1100,7F,4F,14,5,-3.0F);
    public static final Family ORICHALCUM=metal("orichalcum","orichalcum_runeblade",950,8F,4F,22,3,-2.3F);
    public static final Family AETHERIUM=metal("aetherium","aetherium_blade",1250,9F,5F,26,3,-2.1F,Rarity.RARE);
    public static final Family ABYSSIUM=metal("abyssium","abyssium_reaver",1450,8F,5F,16,6,-3.0F,Rarity.RARE);
    public static final Family ASTRALITE=metal("astralite","astralite_edge",1500,10F,6F,24,4,-2.4F,Rarity.RARE);
    private static Family metal(String id,String weaponId,int uses,float speed,float damage,int enchantability,int weaponDamage,float attackSpeed) {
        return metal(id,weaponId,uses,speed,damage,enchantability,weaponDamage,attackSpeed,Rarity.UNCOMMON);
    }
    private static Family metal(String id,String weaponId,int uses,float speed,float damage,int enchantability,int weaponDamage,float attackSpeed,Rarity rarity) {
        var ore=BLOCKS.register(id+"_ore",()->new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)));
        var oreItem=ITEMS.register(id+"_ore",()->new BlockItem(ore.get(),new Item.Properties()));
        var raw=ITEMS.register("raw_"+id,()->new Item(new Item.Properties()));
        var ingot=ITEMS.register(id+"_ingot",()->new Item(new Item.Properties()));
        Tier tier=new Tier(){
            @Override public TagKey<Block> getIncorrectBlocksForDrops(){return BlockTags.INCORRECT_FOR_DIAMOND_TOOL;}
            @Override public int getUses(){return uses;}
            @Override public float getSpeed(){return speed;}
            @Override public float getAttackDamageBonus(){return damage;}
            @Override public int getEnchantmentValue(){return enchantability;}
            @Override public Ingredient getRepairIngredient(){return Ingredient.of(ingot.get());}
        };
        var weapon=ITEMS.register(weaponId,()->new SwordItem(tier,new Item.Properties().rarity(rarity)
            .attributes(SwordItem.createAttributes(tier,weaponDamage,attackSpeed))));
        return new Family(ore,oreItem,raw,ingot,weapon);
    }
    public static void register(IEventBus bus){BLOCKS.register(bus);ITEMS.register(bus);bus.addListener(AdvancedMetalContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        for(Family family:java.util.List.of(ADAMANTITE,ORICHALCUM,AETHERIUM,ABYSSIUM,ASTRALITE)){
            if(event.getTabKey().equals(CreativeModeTabs.NATURAL_BLOCKS))event.accept(family.oreItem().get());
            if(event.getTabKey().equals(CreativeModeTabs.INGREDIENTS)){event.accept(family.raw().get());event.accept(family.ingot().get());}
            if(event.getTabKey().equals(CreativeModeTabs.COMBAT))event.accept(family.weapon().get());
        }
    }
    private AdvancedMetalContent(){}
}
