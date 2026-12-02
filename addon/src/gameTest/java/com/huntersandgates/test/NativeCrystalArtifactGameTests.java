package com.huntersandgates.test;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeCrystalArtifactGameTests {
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=60)
    public static void nativeAnvilAssemblesArtifactAndFiniteTrophyCrystal(GameTestHelper helper)throws Exception{
        NativeTwoSlotRecipeChecks.check(helper,"artifact");
        helper.succeed();
    }
}
