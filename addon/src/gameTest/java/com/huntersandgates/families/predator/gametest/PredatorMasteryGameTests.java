package com.huntersandgates.families.predator.gametest;

import com.huntersandgates.families.ki.gametest.NativeMasteryJourney;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class PredatorMasteryGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=20000,batch="physical_predator_journey")
    public static void allSixPredatorStagesUseActualNativeOutcomes(GameTestHelper helper) {
        new NativeMasteryJourney(helper,"predator").start();
    }
}
