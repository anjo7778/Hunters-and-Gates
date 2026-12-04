package com.huntersandgates.test;

import com.huntersandgates.equipment.GateDepositPlan;
import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * All nine specialty metals, real placed vanilla furnace and blast furnace.
 * Ordinary block-entity ticks own fuel consumption, cook time and output;
 * no direct recipe.assemble, manually completed progress, or inserted ingot.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMetalRefiningGameTests {
    private record Work(String metal,AbstractFurnaceBlockEntity machine,ItemStack output,int duration){}
    private static List<Work> prepare(GameTestHelper helper,boolean blast){
        var work=new ArrayList<Work>();
        int index=0;
        for(var metal:GateDepositPlan.Metal.values()){
            String name=metal.name().toLowerCase(Locale.ROOT);
            var recipeId=ResourceLocation.parse("huntersgates:"+name+"_ingot"+(blast?"_blasting":""));
            var value=helper.getLevel().getRecipeManager().byKey(recipeId).orElseThrow().value();
            helper.assertTrue(value instanceof AbstractCookingRecipe,"Real native cooking recipe: "+recipeId);
            var recipe=(AbstractCookingRecipe)value;
            helper.assertTrue(recipe.getType()==(blast?RecipeType.BLASTING:RecipeType.SMELTING),"Correct refining machine: "+name);
            var raw=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(metal.rawId())));
            var expected=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("huntersgates:"+name+"_ingot")));
            helper.assertTrue(!raw.isEmpty()&&!expected.isEmpty()
                &&recipe.matches(new SingleRecipeInput(raw),helper.getLevel())
                &&ItemStack.matches(recipe.getResultItem(helper.getLevel().registryAccess()),expected)
                &&recipe.getCookingTime()>0&&recipe.getCookingTime()<=600,"Exact native raw-metal conversion: "+name);
            var local=new BlockPos(1+index%3*2,2,1+index/3*2);index++;
            helper.setBlock(local.below(),Blocks.STONE);
            helper.setBlock(local,blast?Blocks.BLAST_FURNACE:Blocks.FURNACE);
            var entity=helper.getLevel().getBlockEntity(helper.absolutePos(local));
            helper.assertTrue(entity instanceof AbstractFurnaceBlockEntity,"Placed native furnace controller");
            var machine=(AbstractFurnaceBlockEntity)entity;
            helper.assertTrue(machine.getItem(0).isEmpty()&&machine.getItem(1).isEmpty()&&machine.getItem(2).isEmpty(),"Empty native workstation");
            // Seed only the actual raw metal; no fuel initially.
            machine.setItem(0,raw);
            work.add(new Work(name,machine,expected,recipe.getCookingTime()));
        }
        helper.assertTrue(work.size()==9,"Exactly nine real registered metal families");
        return List.copyOf(work);
    }
    private static void run(GameTestHelper helper,boolean blast){
        var jobs=prepare(helper,blast);
        var level=helper.getLevel();
        long[] started={0L};
        var completed=new HashSet<String>();
        helper.startSequence().thenIdle(10).thenExecute(()->{
            for(var job:jobs){
                helper.assertTrue(job.machine().getItem(0).getCount()==1&&job.machine().getItem(2).isEmpty(),
                    "Without fuel no raw consumption or output: "+job.metal());
            }
            started[0]=level.getGameTime();
            for(var job:jobs)job.machine().setItem(1,new ItemStack(Items.COAL));
        }).thenWaitUntil(()->{
            for(var job:jobs){
                if(completed.contains(job.metal()))continue;
                var result=job.machine().getItem(2);
                if(result.isEmpty())continue;
                long elapsed=level.getGameTime()-started[0];
                helper.assertTrue(ItemStack.matches(result,job.output())&&job.machine().getItem(0).isEmpty()
                    &&job.machine().getItem(1).isEmpty(),"Exact physical input/fuel debit and ingot: "+job.metal());
                helper.assertTrue(elapsed>=job.duration()-1&&elapsed<=job.duration()+5,
                    "Real recipe processing ticks: "+job.metal()+" expected "+job.duration()+" actual "+elapsed);
                helper.assertTrue(ItemStack.matches(job.machine().removeItem(2,1),job.output()),"Extract native refined ingot: "+job.metal());
                completed.add(job.metal());
                LogUtils.getLogger().info("HG_PHASE6_METAL_REFINED metal={} blast={} ticks={}",job.metal(),blast,elapsed);
            }
            helper.assertTrue(completed.size()==jobs.size(),"Wait for each physical refining job: "+completed);
        }).thenIdle(10).thenExecute(()->{
            for(var job:jobs)helper.assertTrue(job.machine().getItem(0).isEmpty()
                &&job.machine().getItem(1).isEmpty()&&job.machine().getItem(2).isEmpty(),
                "No duplicated ore, fuel or ingot after collecting: "+job.metal());
        }).thenSucceed();
    }
    @GameTest(template="empty",batch="equipment_refining",timeoutTicks=700)
    public static void allNineMetalsRefineInRealFurnaces(GameTestHelper helper){run(helper,false);}
    @GameTest(template="empty",batch="equipment_refining",timeoutTicks=700)
    public static void allNineMetalsRefineInRealBlastFurnaces(GameTestHelper helper){run(helper,true);}
}
