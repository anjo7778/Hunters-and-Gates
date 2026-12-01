package com.huntersandgates.test;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeCrystalArtifactGameTests {
    private record Row(String id,List<String> ingredients){}
    private static final List<Row> ROWS=List.of(
        new Row("guardian_pendant",List.of("huntersgates:orichalcum_ingot","huntersgates:orichalcum_ingot","huntersgates:resonance_crystal","huntersgates:orichalcum_ingot","sololeveling:mana_crystal_a")),
        new Row("corrupted_crystal",List.of("huntersgates:young_dragon_scale","huntersgates:orichalcum_ingot","huntersgates:resonance_crystal","sololeveling:mana_crystal_a"))
    );
    private static ItemStack item(GameTestHelper helper,String id){
        var key=ResourceLocation.parse(id);
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(key),"Registered exact ingredient "+id);
        return new ItemStack(BuiltInRegistries.ITEM.get(key));
    }
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=40)
    public static void nativeAnvilAssemblesArtifactAndFiniteTrophyCrystal(GameTestHelper helper)throws Exception{
        boolean forge=ModList.get().isLoaded("slrforge");
        var manager=helper.getLevel().getRecipeManager();
        for(var row:ROWS){
            var fallback=manager.byKey(ResourceLocation.parse("huntersgates:"+row.id()));
            var nativeRecipe=manager.byKey(ResourceLocation.parse("huntersgates:forgeworks/"+row.id()));
            helper.assertTrue(fallback.isPresent()==!forge&&nativeRecipe.isPresent()==forge,
                "Exactly one specialist or absent-mod fallback recipe: "+row.id());
            if(!forge)continue;
            var recipe=nativeRecipe.orElseThrow().value();
            helper.assertTrue(ResourceLocation.parse("slrforge:assembly").equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())),
                "Actual native Mana Anvil assembly serializer");
            var type=recipe.getClass();
            helper.assertTrue(((Number)type.getMethod("tier").invoke(recipe)).intValue()==5
                &&((Number)type.getMethod("mana").invoke(recipe)).intValue()==640
                &&((Number)type.getMethod("time").invoke(recipe)).intValue()==640,
                "Native processing contract decodes A-tier mana and timing");
            var inputs=new ArrayList<ItemStack>();
            for(String id:row.ingredients())inputs.add(item(helper,id));
            var ctor=Class.forName("net.slrforge.recipe.StationRecipeInput").getConstructor(List.class,ItemStack.class);
            @SuppressWarnings("unchecked") Recipe<RecipeInput> typed=(Recipe<RecipeInput>)recipe;
            var input=(RecipeInput)ctor.newInstance(inputs,ItemStack.EMPTY);
            helper.assertTrue(typed.matches(input,helper.getLevel()),"Actual native ingredient matching: "+row.id());
            helper.assertTrue(ItemStack.matches(typed.assemble(input,helper.getLevel().registryAccess()),item(helper,"huntersgates:"+row.id())),
                "Exactly one first-party output: "+row.id());
            for(int i=0;i<inputs.size();i++){
                var missing=new ArrayList<>(inputs);missing.set(i,ItemStack.EMPTY);
                helper.assertTrue(!typed.matches((RecipeInput)ctor.newInstance(missing,ItemStack.EMPTY),helper.getLevel()),
                    "Every material and native mana crystal is required");
            }
            var lower=new ArrayList<>(inputs);
            for(int i=0;i<lower.size();i++)if(row.ingredients().get(i).equals("sololeveling:mana_crystal_a"))
                lower.set(i,item(helper,"sololeveling:mana_crystal_c"));
            helper.assertTrue(!typed.matches((RecipeInput)ctor.newInstance(lower,ItemStack.EMPTY),helper.getLevel()),
                "Lower-rank native crystal cannot replace A-rank input");
        }
        helper.succeed();
    }
}
