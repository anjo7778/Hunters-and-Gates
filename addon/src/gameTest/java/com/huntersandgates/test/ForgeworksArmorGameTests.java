package com.huntersandgates.test;

import java.util.*;
import java.lang.reflect.Constructor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ForgeworksArmorGameTests {
    private record Row(String id,String blank,String metal,int count,String crystal,String pattern,String lining,int tier,int cost){}
    private static final List<Row> ROWS=List.of(
        new Row("runefrost_helmet","mithril_helmet_blank","mithril_ingot",5,"frost_crystal","slrforge:helmet_plate_pattern","slrforge:armor_lining_c",3,160),
        new Row("runefrost_chestplate","mithril_chestplate_blank","mithril_ingot",8,"frost_crystal","slrforge:chestplate_plate_pattern","slrforge:armor_lining_c",3,160),
        new Row("runefrost_leggings","mithril_leggings_blank","mithril_ingot",7,"frost_crystal","slrforge:leggings_plate_pattern","slrforge:armor_lining_c",3,160),
        new Row("runefrost_boots","mithril_boots_blank","mithril_ingot",4,"frost_crystal","slrforge:boots_plate_pattern","slrforge:armor_lining_c",3,160),
        new Row("runeblaze_helmet","mithril_helmet_blank","mithril_ingot",5,"flame_crystal","slrforge:helmet_plate_pattern","slrforge:armor_lining_c",3,160),
        new Row("runeblaze_chestplate","mithril_chestplate_blank","mithril_ingot",8,"flame_crystal","slrforge:chestplate_plate_pattern","slrforge:armor_lining_c",3,160),
        new Row("runeblaze_leggings","mithril_leggings_blank","mithril_ingot",7,"flame_crystal","slrforge:leggings_plate_pattern","slrforge:armor_lining_c",3,160),
        new Row("runeblaze_boots","mithril_boots_blank","mithril_ingot",4,"flame_crystal","slrforge:boots_plate_pattern","slrforge:armor_lining_c",3,160),
        new Row("adamantite_guardian_helmet","adamantite_helmet_blank","adamantite_ingot",5,"resonance_crystal","slrforge:helmet_plate_pattern","slrforge:armor_lining_b",4,320),
        new Row("adamantite_guardian_chestplate","adamantite_chestplate_blank","adamantite_ingot",8,"resonance_crystal","slrforge:chestplate_plate_pattern","slrforge:armor_lining_b",4,320),
        new Row("adamantite_guardian_leggings","adamantite_leggings_blank","adamantite_ingot",7,"resonance_crystal","slrforge:leggings_plate_pattern","slrforge:armor_lining_b",4,320),
        new Row("adamantite_guardian_boots","adamantite_boots_blank","adamantite_ingot",4,"resonance_crystal","slrforge:boots_plate_pattern","slrforge:armor_lining_b",4,320),
        new Row("orichalcum_arcanist_helmet","orichalcum_helmet_blank","orichalcum_ingot",5,"resonance_crystal","slrforge:helmet_plate_pattern","slrforge:armor_lining_a",5,640),
        new Row("orichalcum_arcanist_chestplate","orichalcum_chestplate_blank","orichalcum_ingot",8,"resonance_crystal","slrforge:chestplate_plate_pattern","slrforge:armor_lining_a",5,640),
        new Row("orichalcum_arcanist_leggings","orichalcum_leggings_blank","orichalcum_ingot",7,"resonance_crystal","slrforge:leggings_plate_pattern","slrforge:armor_lining_a",5,640),
        new Row("orichalcum_arcanist_boots","orichalcum_boots_blank","orichalcum_ingot",4,"resonance_crystal","slrforge:boots_plate_pattern","slrforge:armor_lining_a",5,640)
    );
    private static ItemStack stack(GameTestHelper helper,String id){
        var key=ResourceLocation.parse(id);
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(key),"Registered ingredient: "+id);
        return new ItemStack(BuiltInRegistries.ITEM.get(key));
    }
    private static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("huntersgates",path);}
    @SuppressWarnings("unchecked")
    private static ItemStack checkRecipe(GameTestHelper helper,String path,String type,Row row,
                    Constructor<?> ctor,List<ItemStack> inputs,ItemStack pattern,ItemStack expected)throws Exception{
        var holder=helper.getLevel().getRecipeManager().byKey(id(path));
        helper.assertTrue(holder.isPresent(),"Native recipe loaded: "+path);
        var recipe=(Recipe<RecipeInput>)holder.orElseThrow().value();
        helper.assertTrue(ResourceLocation.parse("slrforge:"+type).equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())),"Native recipe type: "+path);
        helper.assertTrue(((Number)recipe.getClass().getMethod("tier").invoke(recipe)).intValue()==row.tier()
            &&((Number)recipe.getClass().getMethod("mana").invoke(recipe)).intValue()==row.cost()
            &&((Number)recipe.getClass().getMethod("time").invoke(recipe)).intValue()==row.cost(),
            "Native processing costs: "+path);
        RecipeInput input=(RecipeInput)ctor.newInstance(inputs,pattern);
        helper.assertTrue(recipe.matches(input,helper.getLevel()),"Actual native ingredient matching: "+path);
        var result=recipe.assemble(input,helper.getLevel().registryAccess());
        helper.assertTrue(ItemStack.matches(result,expected),"Exact native output: "+path);
        for(int i=0;i<inputs.size();i++){
            var missing=new ArrayList<>(inputs);missing.set(i,ItemStack.EMPTY);
            helper.assertTrue(!recipe.matches((RecipeInput)ctor.newInstance(missing,pattern),helper.getLevel()),"Missing ingredient rejected: "+path+"/"+i);
        }
        if(!pattern.isEmpty()){
            helper.assertTrue(!recipe.matches((RecipeInput)ctor.newInstance(inputs,ItemStack.EMPTY),helper.getLevel()),"Missing pattern rejected");
            helper.assertTrue(!recipe.matches((RecipeInput)ctor.newInstance(inputs,new ItemStack(Items.STICK)),helper.getLevel()),"Wrong pattern rejected");
        }
        return result;
    }
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=60)
    public static void allArmorSetsUseNativeShapingAndAssemblyOrExclusiveFallback(GameTestHelper helper)throws Exception{
        boolean forge=ModList.get().isLoaded("slrforge");
        var recipes=helper.getLevel().getRecipeManager();
        var blanks=new HashMap<String,ItemStack>();
        Constructor<?> ctor=forge?Class.forName("net.slrforge.recipe.StationRecipeInput").getConstructor(List.class,ItemStack.class):null;
        for(var row:ROWS){
            String assembly="forgeworks/"+row.id(),shaping="forgeworks/shaping/"+row.blank();
            helper.assertTrue(recipes.byKey(id(row.id())).isPresent()!=forge&&recipes.byKey(id(assembly)).isPresent()==forge,"Exclusive armor route: "+row.id());
            helper.assertTrue(recipes.byKey(id(shaping)).isPresent()==forge,"Optional shaping route: "+row.blank());
            if(!forge)continue;
            if(!blanks.containsKey(row.blank())){
                var metal=new ArrayList<ItemStack>();
                for(int i=0;i<row.count();i++)metal.add(stack(helper,"huntersgates:"+row.metal()));
                blanks.put(row.blank(),checkRecipe(helper,shaping,"shaping",row,ctor,metal,stack(helper,row.pattern()),stack(helper,"huntersgates:"+row.blank())));
            }
            checkRecipe(helper,assembly,"assembly",row,ctor,List.of(blanks.get(row.blank()).copy(),stack(helper,"huntersgates:"+row.crystal()),stack(helper,row.lining())),ItemStack.EMPTY,stack(helper,"huntersgates:"+row.id()));
        }
        helper.assertTrue(!forge||blanks.size()==12,"All twelve shared blanks verified");
        helper.succeed();
    }
}
