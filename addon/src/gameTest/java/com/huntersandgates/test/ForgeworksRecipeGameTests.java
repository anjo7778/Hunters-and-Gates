package com.huntersandgates.test;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ForgeworksRecipeGameTests {
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=60)
    public static void argentiteUsesExactlyOneManufacturingRoute(GameTestHelper helper)throws Exception{
        NativeTwoSlotRecipeChecks.check(helper,"weapon");
        helper.succeed();
    }
}
