package com.huntersandgates.test;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored native loot/tool contract only. No generated witness, worker,
 * excavation, original inventory intake, wage or production acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyNaturalQuarryLootGameTests {
    @GameTest(template="empty",batch="huntersgates_native_quarry_loot",timeoutTicks=100)
    public static void nativeQuarrySoilAndOreRetainActualLootAndFiniteOriginalToolWear(GameTestHelper h)throws Exception{
        var level=h.getLevel();var cell=h.absolutePos(new BlockPos(4,3,4));
        h.assertTrue(level.hasChunkAt(cell),"Declared native loot control never requests a chunk");
        var before=level.getBlockState(cell);
        var actor=EntityType.VILLAGER.create(level);h.assertTrue(actor!=null,"Native loot actor exists only as an unpublished component fixture");
        var tool=new ItemStack(Items.IRON_PICKAXE);
        var drop=Class.forName("com.huntersandgates.citylife.MunicipalNaturalSupply").getDeclaredMethod("ordinaryDrop",Block.class);drop.setAccessible(true);
        var wear=Class.forName("com.huntersandgates.citylife.MunicipalRegionalStoneSupply").getDeclaredMethod("worn",ItemStack.class,int.class);wear.setAccessible(true);
        try{
            for(var block:List.of(Blocks.STONE,Blocks.DEEPSLATE,Blocks.DIRT,Blocks.GRASS_BLOCK,Blocks.ROOTED_DIRT,Blocks.COARSE_DIRT,
                    Blocks.IRON_ORE,Blocks.DEEPSLATE_IRON_ORE,Blocks.COAL_ORE,Blocks.DEEPSLATE_COAL_ORE)){
                level.setBlock(cell,block.defaultBlockState(),18);
                var expected=drop.invoke(null,block);var loot=Block.getDrops(level.getBlockState(cell),level,cell,null,actor,tool);
                h.assertTrue(expected!=null&&loot.size()==1&&loot.getFirst().getItem()==expected&&loot.getFirst().getCount()==1
                                &&loot.getFirst().getComponentsPatch().isEmpty(),
                        "The actual native loot table must produce the exact ordinary single item for "+block);
                var worn=(ItemStack)wear.invoke(null,tool,1);
                h.assertTrue(tool.getDamageValue()==0&&worn.getItem()==tool.getItem()&&worn.getDamageValue()==1&&worn.getCount()==1,
                        "One real block consumes one finite native tool wear without mutating the detached original proof");
            }
            for(var unsupported:List.of(Blocks.COPPER_ORE,Blocks.CLAY,Blocks.GRAVEL,Blocks.SAND))
                h.assertTrue(drop.invoke(null,unsupported)==null,"Unsupported or variable native loot cannot become a fabricated one-item receipt");
            var last=tool.copy();last.setDamageValue(last.getMaxDamage()-1);
            h.assertTrue(((ItemStack)wear.invoke(null,last,1)).isEmpty()&&last.getDamageValue()==last.getMaxDamage()-1,
                    "The last real durability point breaks the consumed tool; no replacement is invented");
        }finally{level.setBlock(cell,before,18);actor.discard();}
        h.succeed();
    }
}
