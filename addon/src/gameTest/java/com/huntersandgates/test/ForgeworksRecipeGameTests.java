package com.huntersandgates.test;

import com.huntersandgates.equipment.EquipmentContent;
import java.util.ArrayList;
import java.util.List;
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
public final class ForgeworksRecipeGameTests {
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=40)
    public static void argentiteUsesExactlyOneManufacturingRoute(GameTestHelper helper)throws Exception{
        boolean forge=ModList.get().isLoaded("slrforge");
        var recipes=helper.getLevel().getRecipeManager();
        for(String id:List.of("argentite_sword","argentite_dagger")){
            var fallback=recipes.byKey(ResourceLocation.fromNamespaceAndPath("huntersgates",id));
            var nativeRecipe=recipes.byKey(ResourceLocation.fromNamespaceAndPath("huntersgates","forgeworks/"+id));
            helper.assertTrue(fallback.isPresent()!=nativeRecipe.isPresent(),"Exactly one recipe route: "+id);
            if(!forge){
                helper.assertTrue(fallback.isPresent(),"Optional Forgeworks absence retains vanilla prototype");
                continue;
            }
            helper.assertTrue(nativeRecipe.isPresent()&&!fallback.isPresent(),"Forgeworks owns assembly");
            var recipe=nativeRecipe.orElseThrow().value();
            helper.assertTrue(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())
                .equals(ResourceLocation.parse("slrforge:assembly")),"Actual native assembly recipe type");
            var type=recipe.getClass();
            int count=id.endsWith("sword")?2:1;
            int mana=id.endsWith("sword")?20:12;
            int time=id.endsWith("sword")?100:70;
            helper.assertTrue(((Number)type.getMethod("tier").invoke(recipe)).intValue()==2
                &&((Number)type.getMethod("mana").invoke(recipe)).intValue()==mana
                &&((Number)type.getMethod("time").invoke(recipe)).intValue()==time,
                "Native tier, mana and time decode");
            var handleId=ResourceLocation.parse("slrforge:handle_d");
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(handleId),"Pinned native D handle exists");
            var handle=BuiltInRegistries.ITEM.get(handleId);
            var ingot=EquipmentContent.ARGENTITE_INGOT.get();
            var inputs=new ArrayList<ItemStack>();
            for(int i=0;i<count;i++)inputs.add(new ItemStack(ingot));
            inputs.add(new ItemStack(handle));
            // Native input API is audited against Forgeworks 1.0.0. Reflection is test-only
            // so the addon has no mandatory Java linkage to this optional dependency.
            var ctor=Class.forName("net.slrforge.recipe.StationRecipeInput").getConstructor(List.class,ItemStack.class);
            var input=(RecipeInput)ctor.newInstance(inputs,ItemStack.EMPTY);
            @SuppressWarnings("unchecked") Recipe<RecipeInput> typed=(Recipe<RecipeInput>)recipe;
            helper.assertTrue(typed.matches(input,helper.getLevel()),"Real native ingredient matcher accepts material and ranked handle");
            var result=typed.assemble(input,helper.getLevel().registryAccess());
            helper.assertTrue(result.getCount()==1&&result.is(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath("huntersgates",id))),"Native assembly yields exact first-party weapon");
            var wrong=new ArrayList<>(inputs);wrong.set(wrong.size()-1,new ItemStack(Items.STICK));
            helper.assertTrue(!typed.matches((RecipeInput)ctor.newInstance(wrong,ItemStack.EMPTY),helper.getLevel()),
                "Ordinary stick cannot bypass ranked native handle");
            var missing=new ArrayList<>(inputs);missing.set(0,ItemStack.EMPTY);
            helper.assertTrue(!typed.matches((RecipeInput)ctor.newInstance(missing,ItemStack.EMPTY),helper.getLevel()),
                "Missing material cannot match");
        }
        helper.succeed();
    }
}
