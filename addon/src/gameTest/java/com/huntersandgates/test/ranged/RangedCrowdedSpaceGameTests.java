package com.huntersandgates.test.ranged;

import com.huntersandgates.families.sans.ranged.*;

import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.hunter.HunterClassRegistry;

/** Prepared native completeness/work-boundary cases. They have not executed
 * and are not progression, paid combat, rendering or performance acceptance. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedCrowdedSpaceGameTests {
    private static FamilyTestFixture owner(GameTestHelper h){
        var f=FamilyTestFixture.unawakened(h);
        h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Native awakening fixture");
        f.qualifyNativeJobIdentity(h,"judgment");
        var pos=h.absolutePos(new BlockPos(5,2,5));f.player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        f.player.setNoGravity(true);h.getLevel().addNewPlayer(f.player);return f;
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_acrowdcannotturnanincompletespatialreadintoclearspace")
    public static void aCrowdCannotTurnAnIncompleteSpatialReadIntoClearSpace(GameTestHelper h){
        var bodies=new ArrayList<Entity>();
        try(var f=owner(h)){
            var at=h.absolutePos(new BlockPos(12,6,12));
            var box=new AABB(at.getX(),at.getY(),at.getZ(),at.getX()+1,at.getY()+2,at.getZ()+1);
            try{
                for(int i=0;i<130;i++){
                    var stand=EntityType.ARMOR_STAND.create(h.getLevel());
                    h.assertTrue(stand!=null,"Actual native crowd body");stand.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
                    stand.setNoGravity(true);bodies.add(stand);
                    h.assertTrue(h.getLevel().addFreshEntity(stand),"Native spatial owner admitted every crowd body");
                }
                double mana=f.state().MP;
                var queried=RangedNativeProbe.query(f.player,box,128);
                h.assertTrue(queried.denial().equals("NONE")&&!queried.complete()
                                &&queried.rootInspected()==128&&queried.entities().size()<=128,
                        "Actual native indexed read aborts at its bound before accepting a complete collision set");
                h.assertTrue(RangedNativeProbe.space(f.player,box).equals("CROWDED"),
                        "An incomplete actual native crowd read cannot admit a clear muzzle or escape destination");
                h.assertTrue(f.state().MP==mana,"No native mana payment or refill is performed by collision observation");
            }finally{for(var body:bodies)body.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_asmallloadednativequerycanproveitsactualcompleteness")
    public static void aSmallLoadedNativeQueryCanProveItsActualCompleteness(GameTestHelper h){
        try(var f=owner(h)){
            var at=h.absolutePos(new BlockPos(12,6,12));
            var stand=EntityType.ARMOR_STAND.create(h.getLevel());h.assertTrue(stand!=null,"Actual native body");
            stand.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);stand.setNoGravity(true);
            try{
                h.assertTrue(h.getLevel().addFreshEntity(stand),"Actual native spatial admission");
                var box=new AABB(at.getX(),at.getY(),at.getZ(),at.getX()+1,at.getY()+2,at.getZ()+1);
                var queried=RangedNativeProbe.query(f.player,box,128);
                h.assertTrue(queried.denial().equals("NONE")&&queried.complete()
                                &&queried.entities().contains(stand)&&queried.rootInspected()<128,
                        "A bounded complete read includes the real registered body without needing a chunk request");
            }finally{stand.discard();}
        }
        h.succeed();
    }
}
