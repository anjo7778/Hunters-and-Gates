package com.huntersandgates.test.ranged;

import com.huntersandgates.families.sans.ranged.RangedNativeArrowFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual original arrow ticks and real native terrain, no flight-state setter. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedArrowFlightGameTests {
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_arrow_embedded_fall")
    public static void nativeEmbeddedHitVectorIsNotAnAirborneThreatAndFallingIsFresh(GameTestHelper h){
        for(int y=1;y<=7;y++)h.setBlock(new BlockPos(4,y,4),Blocks.AIR);
        h.setBlock(new BlockPos(4,2,4),Blocks.STONE);
        var at=h.absolutePos(new BlockPos(4,5,4));
        var arrow=new Arrow(EntityType.ARROW,h.getLevel());arrow.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
        arrow.setDeltaMovement(new Vec3(0,-1,0));
        h.assertTrue(h.getLevel().addFreshEntity(arrow)&&RangedNativeArrowFlight.airborne(arrow),"The actual newly launched native arrow remains a threat candidate");
        h.runAfterDelay(6,()->{
            h.assertTrue(!arrow.isRemoved()&&!RangedNativeArrowFlight.airborne(arrow)&&arrow.getDeltaMovement().lengthSqr()>1e-6,
                    "Actual native collision embeds the arrow while retaining nonzero hit displacement; that vector cannot fabricate a future airborne threat");
            var stopped=arrow.position();h.setBlock(new BlockPos(4,2,4),Blocks.AIR);
            h.runAfterDelay(4,()->{
                try{
                    h.assertTrue(RangedNativeArrowFlight.airborne(arrow)&&arrow.position().y<stopped.y,
                            "After its real supporting block is removed, ordinary native ticks make the same original arrow a fresh airborne candidate; no permanent exclusion");
                    h.succeed();
                }finally{arrow.discard();}
            });
        });
    }
}
