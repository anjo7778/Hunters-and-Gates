package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Ranked crafting catalysts, not a second native mana, wallet or gate reward system. */
public final class RankedCrystalContent {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    public enum Grade {
        SS(Rarity.RARE,"EPIC",true),
        SSS(Rarity.RARE,"EPIC",true),
        EX(Rarity.EPIC,"LEGENDARY",true),
        X(Rarity.EPIC,"MYTHICAL",true),
        OMEGA(Rarity.EPIC,"MYTHICAL",false),
        GOD(Rarity.EPIC,"DIVINE",false);
        final Rarity nativeRarity;
        final String equipmentRarity;
        final boolean refinable;
        Grade(Rarity nativeRarity,String equipmentRarity,boolean refinable){
            this.nativeRarity=nativeRarity;this.equipmentRarity=equipmentRarity;this.refinable=refinable;
        }
        public String path(){return "mana_crystal_"+name().toLowerCase(java.util.Locale.ROOT);}
        public boolean refinable(){return refinable;}
        public String equipmentRarity(){return equipmentRarity;}
    }
    private static final class CrystalItem extends Item {
        private final Grade grade;
        CrystalItem(Grade grade){super(new Properties().rarity(grade.nativeRarity).stacksTo(grade.refinable?64:16));this.grade=grade;}
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
            lines.add(Component.literal("Crystal grade: "+grade.name()+" | "+grade.equipmentRarity()).withStyle(ChatFormatting.AQUA));
            lines.add(Component.literal(grade.refinable?"Refined upper-rank crafting catalyst":"Exceptional discovery catalyst")
                .withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Does not refill mana or grant a Hunter rank.").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
    public record Crystal(Grade grade,DeferredHolder<Item,Item> item){}
    private static Crystal crystal(Grade grade){return new Crystal(grade,ITEMS.register(grade.path(),()->new CrystalItem(grade)));}
    public static final Crystal SS=crystal(Grade.SS),SSS=crystal(Grade.SSS),EX=crystal(Grade.EX),X=crystal(Grade.X),
        OMEGA=crystal(Grade.OMEGA),GOD=crystal(Grade.GOD);
    public static List<Crystal> all(){return List.of(SS,SSS,EX,X,OMEGA,GOD);}
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(RankedCrystalContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))
            for(var crystal:all())if(crystal.grade().refinable())event.accept(crystal.item().get());
    }
    private RankedCrystalContent(){}
}
