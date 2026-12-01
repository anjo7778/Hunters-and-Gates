package com.huntersandgates.test;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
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
    private record Assembly(String id,String metal,int count,String handle,int tier,int mana,int time,List<String> catalysts){}
    private static final List<Assembly> RECIPES=List.of(
            new Assembly("argentite_sword","huntersgates:argentite_ingot",2,"slrforge:handle_d",2,20,100,List.of()),
            new Assembly("argentite_dagger","huntersgates:argentite_ingot",1,"slrforge:handle_d",2,12,70,List.of()),
            new Assembly("mithril_sword","huntersgates:mithril_ingot",2,"slrforge:handle_c",3,160,160,List.of()),
            new Assembly("adamantite_greatsword","huntersgates:adamantite_ingot",4,"slrforge:handle_b",4,320,320,List.of()),
            new Assembly("orichalcum_runeblade","huntersgates:orichalcum_ingot",1,"slrforge:handle_a",5,640,640,List.of("huntersgates:resonance_crystal")),
            new Assembly("aetherium_blade","huntersgates:aetherium_ingot",2,"slrforge:handle_s",6,1280,1280,List.of("huntersgates:resonance_crystal","sololeveling:mana_crystal_s")),
            new Assembly("abyssium_reaver","huntersgates:abyssium_ingot",2,"slrforge:handle_s",6,1280,1280,List.of("huntersgates:corrupted_crystal","sololeveling:mana_crystal_s")),
            new Assembly("astralite_edge","huntersgates:astralite_ingot",2,"slrforge:handle_s",6,1280,1280,List.of("minecraft:echo_shard","sololeveling:mana_crystal_s"))
    );
    private static Item item(GameTestHelper helper,String id){
        var key=ResourceLocation.parse(id);
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(key),"Actual item registered: "+id);
        return BuiltInRegistries.ITEM.get(key);
    }
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=40)
    public static void argentiteUsesExactlyOneManufacturingRoute(GameTestHelper helper)throws Exception{
        boolean forge=ModList.get().isLoaded("slrforge");
        var recipes=helper.getLevel().getRecipeManager();
        for(Assembly row:RECIPES){
            String id=row.id();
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
            helper.assertTrue(((Number)type.getMethod("tier").invoke(recipe)).intValue()==row.tier()
                &&((Number)type.getMethod("mana").invoke(recipe)).intValue()==row.mana()
                &&((Number)type.getMethod("time").invoke(recipe)).intValue()==row.time(),
                "Native tier, mana and time decode: "+id);
            var inputs=new ArrayList<ItemStack>();
            for(int i=0;i<row.count();i++)inputs.add(new ItemStack(item(helper,row.metal())));
            for(String catalyst:row.catalysts())inputs.add(new ItemStack(item(helper,catalyst)));
            inputs.add(new ItemStack(item(helper,row.handle())));
            helper.assertTrue(inputs.size()<=5,"Assembly fits the reviewed native ingredient budget");
            var ctor=Class.forName("net.slrforge.recipe.StationRecipeInput").getConstructor(List.class,ItemStack.class);
            var input=(RecipeInput)ctor.newInstance(inputs,ItemStack.EMPTY);
            @SuppressWarnings("unchecked") Recipe<RecipeInput> typed=(Recipe<RecipeInput>)recipe;
            helper.assertTrue(typed.matches(input,helper.getLevel()),"Actual native ingredient matcher: "+id);
            var result=typed.assemble(input,helper.getLevel().registryAccess());
            helper.assertTrue(result.getCount()==1&&result.is(item(helper,"huntersgates:"+id)),"Exact native assembly output: "+id);
            var wrong=new ArrayList<>(inputs);wrong.set(wrong.size()-1,new ItemStack(Items.STICK));
            helper.assertTrue(!typed.matches((RecipeInput)ctor.newInstance(wrong,ItemStack.EMPTY),helper.getLevel()),"No stick bypass: "+id);
            for(int missingIndex=0;missingIndex<inputs.size();missingIndex++){
                var missing=new ArrayList<>(inputs);missing.set(missingIndex,ItemStack.EMPTY);
                helper.assertTrue(!typed.matches((RecipeInput)ctor.newInstance(missing,ItemStack.EMPTY),helper.getLevel()),
                    "Missing ingredient cannot match: "+id+" slot "+missingIndex);
            }
        }
        helper.succeed();
    }
}
