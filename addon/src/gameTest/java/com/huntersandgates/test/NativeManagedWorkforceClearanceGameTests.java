package com.huntersandgates.test;

import com.huntersandgates.integration.ManagedWorkforceBrain;
import com.huntersandgates.integration.ManagedWorkforceClearance;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored real native classification/collision only. No generated civic
 * exit, autonomous household, paid worker or actual walking acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeManagedWorkforceClearanceGameTests {
    @GameTest(template="empty",batch="huntersgates_managed_carpet_clearance",timeoutTicks=100)
    public static void managedWorkersRejectActualLowCeilingCarpetCollisionAndRetainSnowAndUnmanagedPaths(GameTestHelper h){
        var level=h.getLevel();var at=h.absolutePos(new BlockPos(4,4,4));
        var before=new LinkedHashMap<BlockPos,BlockState>();
        for(int y=-1;y<=3;y++){
            var cell=at.above(y);h.assertTrue(level.hasChunkAt(cell),"Original already loaded native control column");before.put(cell,level.getBlockState(cell));
        }
        var actor=EntityType.VILLAGER.create(level);h.assertTrue(actor!=null,"Unpublished original native collision control body");
        actor.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
        try{
            for(var cell:before.keySet())level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            level.setBlock(at.below(),Blocks.STONE.defaultBlockState(),18);level.setBlock(at,Blocks.BROWN_CARPET.defaultBlockState(),18);
            level.setBlock(at.above(2),Blocks.WHITE_WOOL.defaultBlockState(),18);
            var box=new AABB(at.getX()+.5-actor.getBbWidth()/2.0,at.getY()+1.0/16,at.getZ()+.5-actor.getBbWidth()/2.0,
                    at.getX()+.5+actor.getBbWidth()/2.0,at.getY()+1.0/16+actor.getBbHeight(),at.getZ()+.5+actor.getBbWidth()/2.0);
            h.assertTrue(!level.noCollision(actor,box)&&type(actor,at)==PathType.WALKABLE,
                    "Actual ordinary adult villager and carpet under a two-block ceiling collide although the unmodified integer path node is walkable");
            actor.getPersistentData().putBoolean("huntersgates:civilian",true);
            h.assertTrue(!ManagedWorkforceBrain.managed(actor)&&type(actor,at)==PathType.WALKABLE,
                    "A tag alone cannot acquire an original managed brain or change native path classification");
            ManagedWorkforceBrain.configure(level,actor);
            h.assertTrue(ManagedWorkforceClearance.blockedCarpet(level,actor,at)&&type(actor,at)==PathType.BLOCKED,
                    "The exact configured original brain rejects this real colliding carpet node; no cell is moved or removed");
            level.setBlock(at.above(2),Blocks.AIR.defaultBlockState(),18);level.setBlock(at.above(3),Blocks.WHITE_WOOL.defaultBlockState(),18);
            h.assertTrue(level.noCollision(actor,box)&&!ManagedWorkforceClearance.blockedCarpet(level,actor,at)&&type(actor,at)==PathType.WALKABLE,
                    "A genuinely clear native carpet column retains its original walkable classification");
            level.setBlock(at.above(3),Blocks.AIR.defaultBlockState(),18);level.setBlock(at.above(2),Blocks.WHITE_WOOL.defaultBlockState(),18);
            level.setBlock(at,Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,1),18);
            h.assertTrue(level.getBlockState(at).getCollisionShape(level,at).isEmpty()
                            &&!ManagedWorkforceClearance.blockedCarpet(level,actor,at)&&type(actor,at)==PathType.WALKABLE,
                    "An actual collision-free single snow layer retains the previously qualified native floor policy");
            level.setBlock(at,Blocks.BROWN_CARPET.defaultBlockState(),18);actor.getPersistentData().remove("huntersgates:civilian");
            h.assertTrue(!ManagedWorkforceBrain.managed(actor)&&type(actor,at)==PathType.WALKABLE,
                    "Releasing the original ledger tag cannot keep the special managed-worker node policy");
        }finally{before.forEach((pos,state)->level.setBlock(pos,state,18));actor.discard();}
        h.succeed();
    }
    private static PathType type(Villager actor,BlockPos at){
        var level=actor.level();
        // The one-column context never needs neighboring chunks. This invokes
        // Minecraft's prepared original evaluator, including the real mixin.
        var region=new PathNavigationRegion(level,at.below(),at.above(3));var evaluator=new WalkNodeEvaluator();
        evaluator.prepare(region,actor);
        try{return evaluator.getPathTypeOfMob(new PathfindingContext(region,actor),at.getX(),at.getY(),at.getZ(),actor);}
        finally{evaluator.done();}
    }
}
