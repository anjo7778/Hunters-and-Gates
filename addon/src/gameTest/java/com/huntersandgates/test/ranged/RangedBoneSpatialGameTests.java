package com.huntersandgates.test.ranged;

import com.huntersandgates.power.*;
import com.huntersandgates.test.TestHunters;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.hunter.HunterClassRegistry;

/** Actual native spatial storage/work only. A candidate list is not a cast,
 * complete clear space, hostility permission, damage or earned progression. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedBoneSpatialGameTests {
    private static TestHunters owner(GameTestHelper h){
        var f=TestHunters.unawakened(h);h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Original native class fixture");
        PowerProfiles.assignForTest(f.player,PowerFamily.SANS);var at=h.absolutePos(new BlockPos(8,2,7));
        f.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);f.player.setNoGravity(true);h.getLevel().addNewPlayer(f.player);return f;
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void overlappingNativeEmitterReadsUseOneStorageQueryWithoutGrantingHostility(GameTestHelper h){
        try(var f=owner(h)){
            var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,12));var neutral=h.spawnWithNoFreeWill(EntityType.COW,new BlockPos(9,2,12));
            try{
                var box=new AABB(target.position(),neutral.position().add(.6,2,.6)).inflate(.13);
                var footprints=Collections.nCopies(8,box);double mana=f.state().MP;int before=RangedNativeProbe.workUse(f.player);
                var grouped=RangedNativeProbe.boneBatch(f.player,footprints,List.of(target));int groupedWork=RangedNativeProbe.workUse(f.player)-before;
                h.assertTrue(grouped.denial().equals("NONE")&&grouped.complete()&&grouped.entities().contains(target)&&grouped.entities().contains(neutral),
                        "One actual complete native read retains the original hostile and actual neutral body as candidates only");
                before=RangedNativeProbe.workUse(f.player);
                for(int i=0;i<8;i++)h.assertTrue(RangedNativeProbe.query(f.player,box,128).denial().equals("NONE"),"Original independent native storage query succeeds");
                int separateWork=RangedNativeProbe.workUse(f.player)-before;
                h.assertTrue(groupedWork>0&&groupedWork<separateWork&&RangedNativeProbe.workUse(f.player)<=4096,"Actual original work counter shows the shared storage savings under the unchanged owner limit");
                h.assertTrue(!RangedNativeProbe.allowed(f.player,neutral,false)&&f.state().MP==mana,
                        "A spatial candidate never becomes a native neutral-target permission, effect or MP debit/refill");
            }finally{target.discard();neutral.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void emitterReadBoundsAndFreshNativeBodiesCannotBeReplacedByCachedCandidates(GameTestHelper h){
        try(var f=owner(h)){
            var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,12));
            try{
                var box=target.getBoundingBox().inflate(.2);double mana=f.state().MP;
                h.assertTrue(RangedNativeProbe.boneBatch(f.player,List.of(box),List.of(target)).entities().contains(target),"Original current body is actually present");
                target.setPos(target.position().add(10,0,0));
                h.assertTrue(!RangedNativeProbe.boneBatch(f.player,List.of(box),List.of(target)).entities().contains(target),"A later read cannot borrow an earlier group's original body location");
                h.assertTrue(RangedNativeProbe.boneBatch(f.player,Collections.nCopies(9,box),List.of()).denial().equals("BAD_CONTEXT")
                        &&RangedNativeProbe.boneBatch(f.player,List.of(box.inflate(20)),List.of()).denial().equals("BAD_CONTEXT")
                        &&RangedNativeProbe.boneBatch(f.player,List.of(),List.of(target)).denial().equals("BAD_CONTEXT")&&f.state().MP==mana,
                        "Malformed emitter groups cannot expand native reads or create gameplay/resource rights");
            }finally{target.discard();}
        }
        h.succeed();
    }
}
