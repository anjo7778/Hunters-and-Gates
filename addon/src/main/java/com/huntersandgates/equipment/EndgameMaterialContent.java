package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Exceptional metals and two non-unique endgame weapon prototypes. Divine Alloy remains unreleased. */
public final class EndgameMaterialContent {
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,HuntersGates.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    public record Deposit(DeferredHolder<Block,Block> ore,DeferredHolder<Item,BlockItem> oreItem,
                          DeferredHolder<Item,Item> raw,DeferredHolder<Item,Item> ingot){}
    public static final Deposit VOIDSTEEL=deposit("voidsteel");
    public static final Deposit PRIMORDIUM=deposit("primordium");
    public static final DeferredHolder<Item,Item> DIVINE_ALLOY=ITEMS.register("divine_alloy",()->new Item(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredHolder<Item,SwordItem> VOIDSTEEL_SABER=weapon("voidsteel_saber",VOIDSTEEL,1800,10.0F,6.0F,18,6,-2.2F);
    public static final DeferredHolder<Item,SwordItem> PRIMORDIUM_GREATBLADE=weapon("primordium_greatblade",PRIMORDIUM,2200,9.0F,7.0F,22,8,-3.0F);
    private static DeferredHolder<Item,SwordItem> weapon(String id,Deposit material,int durability,float mining,
            float damage,int enchantability,int hit,float attackSpeed){
        Tier tier=new Tier(){
            @Override public TagKey<Block> getIncorrectBlocksForDrops(){return BlockTags.INCORRECT_FOR_DIAMOND_TOOL;}
            @Override public int getUses(){return durability;}
            @Override public float getSpeed(){return mining;}
            @Override public float getAttackDamageBonus(){return damage;}
            @Override public int getEnchantmentValue(){return enchantability;}
            @Override public Ingredient getRepairIngredient(){return Ingredient.of(material.ingot().get());}
        };
        return ITEMS.register(id,()->new SwordItem(tier,new Item.Properties().rarity(Rarity.EPIC)
            .attributes(SwordItem.createAttributes(tier,hit,attackSpeed))));
    }
    private static Deposit deposit(String id){
        var ore=BLOCKS.register(id+"_ore",()->new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)));
        var item=ITEMS.register(id+"_ore",()->new BlockItem(ore.get(),new Item.Properties().rarity(Rarity.EPIC)));
        var raw=ITEMS.register("raw_"+id,()->new Item(new Item.Properties().rarity(Rarity.EPIC)));
        var ingot=ITEMS.register(id+"_ingot",()->new Item(new Item.Properties().rarity(Rarity.EPIC)));
        return new Deposit(ore,item,raw,ingot);
    }
    public static List<Deposit> deposits(){return List.of(VOIDSTEEL,PRIMORDIUM);}
    public static void register(IEventBus bus){BLOCKS.register(bus);ITEMS.register(bus);bus.addListener(EndgameMaterialContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        for(var deposit:deposits()){
            if(event.getTabKey().equals(CreativeModeTabs.NATURAL_BLOCKS))event.accept(deposit.oreItem().get());
            if(event.getTabKey().equals(CreativeModeTabs.INGREDIENTS)){event.accept(deposit.raw().get());event.accept(deposit.ingot().get());}
        }
        if(event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))event.accept(DIVINE_ALLOY.get());
        if(event.getTabKey().equals(CreativeModeTabs.COMBAT)){
            event.accept(VOIDSTEEL_SABER.get());event.accept(PRIMORDIUM_GREATBLADE.get());
        }
    }
    private EndgameMaterialContent(){}
}
