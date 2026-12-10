package com.huntersandgates.food;

import com.huntersandgates.HuntersGates;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Original Hunter meals use the installed food ingredients; no donor assets are bundled. */
public final class FoodItems {
    public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    public static final Map<String,Supplier<Item>> MEALS=new LinkedHashMap<>();
    public static final Supplier<Item> EDIBLE_MONSTER_CUT=ITEMS.register("edible_monster_cut", ()->new Item(new Item.Properties()));
    static {
        meal("hunter_breakfast",8,.7f); meal("high_protein_meal",10,.8f);
        meal("mana_infused_meal",8,.65f); meal("dungeon_ration",6,1f);
        meal("monster_steak",10,.9f); meal("pre_raid_feast",16,1f);
    }
    private FoodItems() {}
    private static void meal(String id,int nutrition,float saturation) {
        MEALS.put(id,ITEMS.register(id,()->new HunterMeal(id,new Item.Properties().stacksTo(16).food(
                new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).alwaysEdible().build()))));
    }
    private static final class HunterMeal extends Item {
        private final String meal;
        HunterMeal(String meal,Properties props) { super(props); this.meal=meal; }
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
            super.appendHoverText(stack,context,lines,flag);
            lines.add(Component.translatable("item.huntersgates."+meal+".benefit").withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("item.huntersgates.food.refresh").withStyle(ChatFormatting.GRAY));
        }
        @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity consumer) {
            ItemStack result=super.finishUsingItem(stack,level,consumer);
            if (!level.isClientSide && FoodRuntime.enabled(level.getServer())) FoodMeals.eaten(consumer,meal);
            return result;
        }
    }
}
