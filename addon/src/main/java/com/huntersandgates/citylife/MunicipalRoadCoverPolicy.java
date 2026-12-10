package com.huntersandgates.citylife;

import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Exact native excavation output required for one temporary public-road
 * cover. Actual loot must come from the native recipe/loot owner at work;
 * this policy neither rolls loot nor creates items or support blocks. */
public final class MunicipalRoadCoverPolicy {
    private static final Set<String> ORDINARY=Set.of("minecraft:stone_bricks","minecraft:smooth_stone",
            "minecraft:gray_concrete","minecraft:yellow_concrete","minecraft:polished_blackstone_slab",
            "minecraft:stone","minecraft:cobblestone","minecraft:deepslate","minecraft:cobbled_deepslate",
            "minecraft:andesite","minecraft:diorite","minecraft:granite","minecraft:dirt","minecraft:grass_block",
            "minecraft:copper_block","minecraft:exposed_copper","minecraft:weathered_copper","minecraft:oxidized_copper",
            "minecraft:waxed_copper_block","minecraft:waxed_exposed_copper","minecraft:waxed_weathered_copper","minecraft:waxed_oxidized_copper",
            "minecraft:iron_block","roads:asphalt","roads:asphalt_worn","roads:asphalt_damaged");
    public record Cover(BlockState replacement,int items){}
    private MunicipalRoadCoverPolicy(){}
    static boolean admitted(String block){return ORDINARY.contains(block);}
    static String replacement(String block){return switch(block){case "minecraft:stone"->"minecraft:cobblestone";case "minecraft:deepslate"->"minecraft:cobbled_deepslate";case "minecraft:grass_block"->"minecraft:dirt";default->block;};}
    public static boolean admitted(BlockState state){
        return state!=null&&!state.hasBlockEntity()&&state.getFluidState().isEmpty()
                &&ORDINARY.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
    }
    /** Ordinary native stone/grass excavation uses its real compacted output
     * for below-pavement backfill. Pavement, layers and conduits retain their
     * exact state and full material quantity. No silk-touch output is invented. */
    public static Cover expected(BlockState before){
        if(!admitted(before))return null;
        var after=before.is(Blocks.STONE)?Blocks.COBBLESTONE.defaultBlockState():before.is(Blocks.DEEPSLATE)
                ?Blocks.COBBLED_DEEPSLATE.defaultBlockState():before.is(Blocks.GRASS_BLOCK)?Blocks.DIRT.defaultBlockState():before;
        int count=before.getBlock() instanceof SlabBlock&&before.getValue(SlabBlock.TYPE)==SlabType.DOUBLE?2:1;
        if(BuiltInRegistries.BLOCK.getKey(before.getBlock()).toString().startsWith("roads:asphalt")){
            var property=before.getBlock().getStateDefinition().getProperty("layers");
            if(!(property instanceof IntegerProperty layers))return null;
            // The pinned native block defaults to sixteen layers and drops
            // one block item. Partial native shape custody needs its own
            // placement-state contract; this access policy only opens full
            // original columns, never manufactures missing layer material.
            if(before.getValue(layers)!=16)return null;count=1;
        }
        return new Cover(after,count);
    }
    public static Cover actualOutput(BlockState before,ItemStack nativeDrop){
        var cover=expected(before);
        if(cover==null||nativeDrop==null||nativeDrop.isEmpty()||!(nativeDrop.getItem() instanceof BlockItem item)
                ||!ItemStack.isSameItemSameComponents(nativeDrop,new ItemStack(nativeDrop.getItem()))
                ||item.getBlock()!=cover.replacement().getBlock()||nativeDrop.getCount()!=cover.items())return null;
        return cover;
    }
}
