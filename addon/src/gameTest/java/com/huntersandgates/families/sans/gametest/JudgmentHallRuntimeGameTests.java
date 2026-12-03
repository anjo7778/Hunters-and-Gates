package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import static com.huntersandgates.families.sans.JudgmentArenaLayout.*;

/** Native registry/world checks; not a substitute for a paid full trial playthrough. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class JudgmentHallRuntimeGameTests {
    @GameTest(template="empty",batch="judgment_hall_native_world",timeoutTicks=120)
    public static void hallHasItsOwnDimensionPhysicalRoomsAndUnsummonedHostileBoss(GameTestHelper h){
        var level=h.getLevel().getServer().getLevel(JudgmentHall.DIMENSION);
        h.assertTrue(level!=null&&level!=h.getLevel(),"The actual dedicated Judgment dimension must load separately");
        boolean refused=false;
        try{com.huntersandgates.families.sans.gametest.mixin.JudgmentHallTestAccess.build(h.getLevel(),0);}catch(IllegalArgumentException expected){refused=true;}
        h.assertTrue(refused,"Arena building must never mutate the ordinary test/overworld dimension");
        int room=JudgmentTrialRules.Chamber.SPACE.ordinal();
        com.huntersandgates.families.sans.gametest.mixin.JudgmentHallTestAccess.build(level,room);
        int x=center(room);
        h.assertTrue(level.getBlockState(new BlockPos(x+RADIUS,FEET,0)).is(Blocks.BEDROCK)
                &&level.getBlockState(new BlockPos(x,ROOF,0)).is(Blocks.BEDROCK),
                "The dedicated trial has real closed containment walls and roof");
        for(var seal:seals(room))h.assertTrue(level.getBlockState(new BlockPos(seal.x(),seal.y(),seal.z())).is(Blocks.CRYING_OBSIDIAN),
                "Every physical seal exists at its actual planned floor cell");
        h.assertTrue(level.isEmptyBlock(new BlockPos(x,FEET,-9)),"The native entry has clear feet");
        var boss=JudgmentRegistration.BOSS.get().create(level);
        h.assertTrue(boss!=null&&boss instanceof net.minecraft.world.entity.monster.Monster,
                "Registered hostile Colossus is not the player-owned companion body");
        h.assertTrue(!com.huntersandgates.families.sans.gametest.mixin.JudgmentHallTestAccess.liveBoss(boss),"Unadmitted body cannot become a real encounter");
        boss.discard();h.succeed();
    }
}
