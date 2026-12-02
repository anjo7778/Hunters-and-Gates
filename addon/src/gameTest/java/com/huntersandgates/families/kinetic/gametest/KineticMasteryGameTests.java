package com.huntersandgates.families.kinetic.gametest;

import com.huntersandgates.families.ki.gametest.NativeMasteryJourney;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class KineticMasteryGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=20000,batch="physical_kinetic_journey")
    public static void allSixKineticStagesUseActualNativeOutcomes(GameTestHelper helper) {
        new NativeMasteryJourney(helper,"kinetic").start();
    }
}
