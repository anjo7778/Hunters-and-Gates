package com.huntersandgates.city.infrastructure;

import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One narrowly supported original pedestrian shape. This actor-free physical
 * read grants no lot, doorway, readiness, navigation or arrival authority. */
public final class NativePedestrianSupport {
    private NativePedestrianSupport() {}

    public static OptionalInt straightStairSurface16(BlockGetter blocks,BlockPos support) {
        // Reader already applies these bounds. Direct native pedestrian
        // callers must retain the same below-floor and two-head-cell range.
        if(support.getY()<blocks.getMinBuildHeight()+1||support.getY()>blocks.getMaxBuildHeight()-3)
            return OptionalInt.empty();
        var state=blocks.getBlockState(support);var block=state.getBlock();
        var key=BuiltInRegistries.BLOCK.getKey(block);
        if(!(block instanceof StairBlock)||key==null||!key.getNamespace().equals("minecraft")
                ||BuiltInRegistries.BLOCK.get(key)!=block||state.hasBlockEntity()||!state.getFluidState().isEmpty()
                ||state.getValue(StairBlock.WATERLOGGED)||state.getValue(StairBlock.HALF)!=Half.BOTTOM
                ||state.getValue(StairBlock.SHAPE)!=StairsShape.STRAIGHT
                ||!blocks.getBlockState(support.above()).isAir()||!blocks.getBlockState(support.above(2)).isAir())
            return OptionalInt.empty();
        // Check the actual native collision geometry, not its bounding box.
        // Unknown partial blocks, upside-down and corner stairs stay closed.
        VoxelShape actual=state.getCollisionShape(blocks,support);
        if(Shapes.joinIsNotEmpty(actual,canonical(state.getValue(StairBlock.FACING)),BooleanOp.NOT_SAME))
            return OptionalInt.empty();
        // This is the same public floor measurement used by native walking
        // nodes. Real body path/collision checks still own every later step.
        double floor=WalkNodeEvaluator.getFloorLevel(blocks,support.above());
        return floor==support.getY()+1.0?OptionalInt.of((support.getY()+1)*16):OptionalInt.empty();
    }

    private static VoxelShape canonical(Direction facing) {
        var upper=switch(facing) {
            case NORTH->Block.box(0,8,0,16,16,8);
            case EAST->Block.box(8,8,0,16,16,16);
            case SOUTH->Block.box(0,8,8,16,16,16);
            case WEST->Block.box(0,8,0,8,16,16);
            default->Shapes.empty();
        };
        return Shapes.or(Block.box(0,0,0,16,8,16),upper);
    }
}
