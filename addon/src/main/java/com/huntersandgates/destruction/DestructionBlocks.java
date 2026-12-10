package com.huntersandgates.destruction;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Static rubble has no inventory, falling-entity swarm or building-material drops. */
public final class DestructionBlocks {
    public static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,HuntersGates.ID);
    public static final DeferredHolder<Block,Block> RUBBLE=BLOCKS.register("disaster_rubble",()->new Rubble());
    public static final DeferredHolder<Block,Block> SCORCHED=BLOCKS.register("scorched_masonry",()->new Block(
            BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.STONE)));
    private DestructionBlocks(){}
    private static final class Rubble extends Block {
        private static final VoxelShape SHAPE=Block.box(0,0,0,16,6,16);
        Rubble(){super(BlockBehaviour.Properties.of().strength(.6F).noOcclusion().sound(SoundType.GRAVEL));}
        @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){return SHAPE;}
    }
}
