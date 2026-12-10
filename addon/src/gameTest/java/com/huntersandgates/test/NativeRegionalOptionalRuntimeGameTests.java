package com.huntersandgates.test;

import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.NativeRegionalFoodFreight;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real runtime linkage control. The no-transport profile supplies no
 * Automobility classes; this is not freight or generated-city acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRegionalOptionalRuntimeGameTests {
    @GameTest(template="empty",batch="huntersgates_regional_optional_runtime",timeoutTicks=100)
    public static void regionalReservationInspectionDoesNotLinkAbsentRoadEngine(GameTestHelper helper){
        var level=helper.getLevel();var server=level.getServer();
        var original=FoodRuntime.existingData(server);
        var unknown=UUID.fromString("4e95107d-31ed-4a79-bf1c-c8b2ba49d13a");
        helper.assertTrue(NativeRegionalFoodFreight.class.getDeclaredMethods().length>0,
                "The original regional controller links all public and private method signatures");
        helper.assertTrue(!NativeRegionalFoodFreight.receiverReserved(server,unknown)
                &&!NativeRegionalFoodFreight.receiverReserved(server,unknown,"unregistered-control"),
                "Read-only original reservation inspection needs no optional road engine");
        helper.assertTrue(!NativeRegionalFoodFreight.interruptRoadFreight(level,unknown,unknown,1,"{}"),
                "An absent original incident and vehicle cannot enter native recovery");
        helper.assertTrue(FoodRuntime.existingData(server)==original,
                "Optional runtime inspection must not create or replace the Food primary owner");
        helper.succeed();
    }
}
