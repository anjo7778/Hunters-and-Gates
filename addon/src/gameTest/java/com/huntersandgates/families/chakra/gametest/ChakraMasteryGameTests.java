package com.huntersandgates.families.chakra.gametest;

import com.huntersandgates.families.ki.gametest.NativeMasteryJourney;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ChakraMasteryGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=20000,batch="physical_chakra_journey")
    public static void allSixChakraStagesUseActualNativeOutcomes(GameTestHelper helper) {
        new NativeMasteryJourney(helper,"chakra").start();
    }
}
