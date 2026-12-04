package com.huntersandgates.test;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeCrystalArtifactGameTests {
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=60)
    public static void nativeAnvilAssemblesArtifactAndFiniteTrophyCrystal(GameTestHelper helper)throws Exception{
        NativeTwoSlotRecipeChecks.check(helper,"artifact");
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_content",timeoutTicks=100)
    public static void upperManaCrystalsPreserveNativeGradesAndHaveExactPaidRefinement(GameTestHelper helper)throws Exception{
        NativeTwoSlotRecipeChecks.check(helper,"crystal");
        var manager=helper.getLevel().getRecipeManager();
        var ids=new java.util.HashSet<net.minecraft.resources.ResourceLocation>();
        for(String grade:java.util.List.of("e","d","c","b","a","s")){
            var id=net.minecraft.resources.ResourceLocation.parse("sololeveling:mana_crystal_"+grade);
            helper.assertTrue(!NativeTwoSlotRecipeChecks.stack(helper,id.toString()).isEmpty()&&ids.add(id),
                "Existing native crystal remains a separate actual item: "+grade);
        }
        for(var crystal:com.huntersandgates.equipment.RankedCrystalContent.all()){
            var id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(crystal.item().get());
            helper.assertTrue(ids.add(id)&&id.getNamespace().equals("huntersgates")&&id.getPath().equals(crystal.grade().path()),
                "Exactly one new item for each upper grade");
            var stack=new net.minecraft.world.item.ItemStack(crystal.item().get());
            boolean refined=crystal.grade().refinable();
            helper.assertTrue(stack.getMaxStackSize()==(refined?64:16),"Exceptional crystal stack limit");
            boolean vanilla=manager.byKey(id).isPresent();
            boolean nativeRecipe=manager.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                "huntersgates","forgeworks/"+id.getPath())).isPresent();
            helper.assertTrue(refined?vanilla!=nativeRecipe:!vanilla&&!nativeRecipe,
                "Exactly one paid refining route, or no ordinary recipe for a discovery-only crystal");
            if(refined&&vanilla){
                var metal=switch(crystal.grade()){
                    case SS -> "abyssium";
                    case SSS -> "astralite";
                    case EX -> "voidsteel";
                    case X -> "primordium";
                    default -> throw new IllegalStateException("Unexpected ordinary grade");
                };
                var nativeS=NativeTwoSlotRecipeChecks.stack(helper,"sololeveling:mana_crystal_s");
                var ingot=NativeTwoSlotRecipeChecks.stack(helper,"huntersgates:"+metal+"_ingot");
                var recipe=(net.minecraft.world.item.crafting.CraftingRecipe)manager.byKey(id).orElseThrow().value();
                var input=net.minecraft.world.item.crafting.CraftingInput.of(3,1,java.util.List.of(nativeS,ingot,ingot.copy()));
                helper.assertTrue(recipe.matches(input,helper.getLevel())&&net.minecraft.world.item.ItemStack.matches(
                    recipe.assemble(input,helper.getLevel().registryAccess()),stack),"Fallback uses the same native S crystal and two ingots");
                var shortInput=net.minecraft.world.item.crafting.CraftingInput.of(2,1,java.util.List.of(nativeS,ingot));
                helper.assertTrue(!recipe.matches(shortInput,helper.getLevel()),"One missing ingot denies fallback refinement");
            }
        }
        helper.assertTrue(ids.size()==12,"Six original and six new distinct grade crystals");
        helper.succeed();
    }
}
