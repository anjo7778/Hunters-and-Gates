package com.huntersandgates.test;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled route guidance, with native block collision. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class MonarchTrialPositioningGameTests {
    @GameTest(template="formation_arena",timeoutTicks=200)
    public static void trialRouteCrossesSupportedLowStepsButRefusesWallsAndGaps(GameTestHelper helper){
        var level=helper.getLevel();var saved=new LinkedHashMap<BlockPos,BlockState>();
        net.minecraft.world.entity.monster.Zombie actor=null,other=null;
        try{
            for(int x=1;x<=12;x++)for(int z=1;z<=3;z++)for(int y=2;y<=7;y++){
                var at=helper.absolutePos(new BlockPos(x,y,z));saved.put(at,level.getBlockState(at));
                level.setBlock(at,y==2?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            }
            for(int z=1;z<=3;z++)level.setBlock(helper.absolutePos(new BlockPos(6,3,z)),Blocks.GOLD_BLOCK.defaultBlockState(),3);
            actor=helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE,new BlockPos(1,3,2));actor.setNoAi(true);
            other=helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE,new BlockPos(1,3,1));other.setNoAi(true);
            var low=helper.absolutePos(new BlockPos(1,3,1));var high=helper.absolutePos(new BlockPos(12,7,3));
            java.util.function.Predicate<BlockPos> bounds=p->p.getX()>=low.getX()&&p.getX()<=high.getX()
                    &&p.getZ()>=low.getZ()&&p.getZ()<=high.getZ()&&p.getY()>=low.getY()&&p.getY()<=high.getY();
            var goal=Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(11,3,2)));
            var raw=BoardingApproachPath.find(level,p->level.hasChunkAt(p)&&bounds.test(new BlockPos(p.getX(),low.getY(),p.getZ())),actor.position(),goal,
                    actor.getBbWidth(),actor.getBbHeight(),s->true).orElseThrow();
            var diagnostic=actor.position();
            for(var point:raw){
                helper.assertTrue(MonarchTrialPositioning.safeStep(level,actor,diagnostic,point,bounds),"Actor step refused "+diagnostic+" -> "+point);
                helper.assertTrue(MonarchTrialPositioning.safeStep(level,other,diagnostic,point,bounds),"Other step refused "+diagnostic+" -> "+point);
                diagnostic=point;
            }
            var path=MonarchTrialPositioning.route(level,actor,other,goal,bounds,p->bounds.test(new BlockPos(p.getX(),low.getY(),p.getZ()))).orElseThrow();
            helper.assertTrue(path.stream().anyMatch(p->p.y==low.getY()+1),"The accepted route must cross the actual raised floor");
            var previous=actor.position();
            for(var point:path){helper.assertTrue(MonarchTrialPositioning.safeStep(level,actor,previous,point,bounds),"Every low step is revalidated");previous=point;}
            level.setBlock(helper.absolutePos(new BlockPos(3,3,2)),Blocks.CANDLE.defaultBlockState(),3);
            var corner=helper.absolutePos(new BlockPos(3,3,2));actor.setPos(corner.getX()+.05,corner.getY(),corner.getZ()+.05);
            helper.assertTrue(BoardingApproachPath.supported(level,level::hasChunkAt,actor.position(),actor.getBbWidth(),actor.getBbHeight()),
                    "The actual off-center starting pose is clear and supported beside the candle");
            helper.assertTrue(MonarchTrialPositioning.route(level,actor,other,goal,bounds,p->bounds.test(new BlockPos(p.getX(),low.getY(),p.getZ()))).isPresent(),
                    "A blocked cell center must not hide the safe initial alignment around it");
            level.setBlock(helper.absolutePos(new BlockPos(3,3,2)),Blocks.AIR.defaultBlockState(),3);
            for(int z=1;z<=3;z++)level.setBlock(helper.absolutePos(new BlockPos(6,4,z)),Blocks.GOLD_BLOCK.defaultBlockState(),3);
            helper.assertTrue(MonarchTrialPositioning.route(level,actor,other,goal,bounds,p->bounds.test(new BlockPos(p.getX(),low.getY(),p.getZ()))).isEmpty(),
                    "The same route cannot climb a two-block wall or escape its original footprint");
            for(int z=1;z<=3;z++){
                level.setBlock(helper.absolutePos(new BlockPos(6,4,z)),Blocks.AIR.defaultBlockState(),3);
                level.setBlock(helper.absolutePos(new BlockPos(8,2,z)),Blocks.AIR.defaultBlockState(),3);
            }
            helper.assertTrue(MonarchTrialPositioning.route(level,actor,other,goal,bounds,p->bounds.test(new BlockPos(p.getX(),low.getY(),p.getZ()))).isEmpty(),
                    "Supported guidance cannot cross a missing floor");
        }finally{if(actor!=null)actor.discard();if(other!=null)other.discard();saved.forEach((p,s)->level.setBlock(p,s,3));}
        helper.succeed();
    }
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
