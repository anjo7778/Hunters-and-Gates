package com.huntersandgates.families.poison.gametest;

import com.huntersandgates.families.ki.gametest.NativeMasteryJourney;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class PoisonMasteryGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=20000,batch="physical_poison_journey")
    public static void allSixPoisonStagesUseActualNativeOutcomes(GameTestHelper helper) {
        new NativeMasteryJourney(helper,"poison").start();
    }
}
