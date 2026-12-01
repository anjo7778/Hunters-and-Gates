package com.huntersandgates.families.ultra_instinct.gametest;

import com.huntersandgates.families.ki.gametest.NativeMasteryJourney;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class UltraInstinctMasteryGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=20000,batch="physical_ultra_instinct_journey")
    public static void allSixUltraInstinctStagesUseActualNativeOutcomes(GameTestHelper helper) {
        new NativeMasteryJourney(helper,"ultra_instinct").start();
    }
}
