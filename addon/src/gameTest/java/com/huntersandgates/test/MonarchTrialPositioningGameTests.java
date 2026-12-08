package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.service.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled route guidance, with native block collision. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class MonarchTrialPositioningGameTests {
    @GameTest(template="empty",timeoutTicks=200)
    public static void flatTrialGuidanceDetoursAroundRaisedDecorations(GameTestHelper helper){
        var world=new World();var terrain=chunk(helper,new ChunkPos(0,0),60);
        world.chunks.put(terrain.getPos().toLong(),terrain);
        for(int z=4;z<=11;z++)terrain.setBlockState(new BlockPos(7,61,z),Blocks.STONE_SLAB.defaultBlockState(),false);
        var start=new Vec3(3.5,61,8.5);var goal=new Vec3(12.5,61,8.5);
        java.util.function.Predicate<BlockPos> loaded=p->p.getX()>=0&&p.getX()<16&&p.getZ()>=0&&p.getZ()<16;
        var ordinary=BoardingApproachPath.find(world,loaded,start,goal,.6,1.8,state->true).orElseThrow();
        helper.assertTrue(ordinary.stream().anyMatch(p->p.y>61),"The ordinary shortest path exercises a real raised surface");
        var flat=BoardingApproachPath.findFlat(world,loaded,start,goal,.6,1.8,state->true).orElseThrow();
        helper.assertTrue(flat.stream().allMatch(p->p.y==61&&BoardingApproachPath.supported(world,loaded,p,.6,1.8)),
                "The flat caller receives an executable supported detour");
        for(int z=0;z<16;z++)terrain.setBlockState(new BlockPos(7,61,z),Blocks.STONE_SLAB.defaultBlockState(),false);
        helper.assertTrue(BoardingApproachPath.findFlat(world,loaded,start,goal,.6,1.8,state->true).isEmpty(),
                "Flat guidance cannot cross a raised barrier or leave loaded terrain");
        helper.succeed();
    }
    private static ProtoChunk chunk(GameTestHelper helper,ChunkPos position,int top){
        var level=helper.getLevel();var chunk=new ProtoChunk(position,UpgradeData.EMPTY,level,level.registryAccess().registryOrThrow(Registries.BIOME),null);chunk.setPersistedStatus(ChunkStatus.CARVERS);var pos=new BlockPos.MutableBlockPos();
        for(int y=-64;y<=top;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){pos.set(position.getMinBlockX()+x,y,position.getMinBlockZ()+z);chunk.setBlockState(pos,Blocks.STONE.defaultBlockState(),false);}return chunk;
    }
    private static final class World implements BlockGetter{
        final Map<Long,ProtoChunk> chunks=new HashMap<>();public BlockState getBlockState(BlockPos pos){var chunk=chunks.get(ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4));return chunk==null?Blocks.AIR.defaultBlockState():chunk.getBlockState(pos);}
        public FluidState getFluidState(BlockPos pos){return getBlockState(pos).getFluidState();}public BlockEntity getBlockEntity(BlockPos pos){var chunk=chunks.get(ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4));return chunk==null?null:chunk.getBlockEntity(pos);}
        public int getHeight(){return 384;}public int getMinBuildHeight(){return -64;}
    }
}
