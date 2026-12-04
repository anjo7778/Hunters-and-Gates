package com.huntersandgates.test;

import com.huntersandgates.immersion.ProfessionUniforms;
import java.util.HashSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ImmersionUniformGameTests {
    @GameTest(template = "empty", batch = "huntersgates_manhwa_immersion", timeoutTicks = 40)
    public static void uniformPrototypesUseDistinctNativeWearableComponents(GameTestHelper helper) {
        var colors = new HashSet<Integer>();
        for (var outfit : ProfessionUniforms.Outfit.values()) {
            var pieces = ProfessionUniforms.preview(outfit);
            helper.assertTrue(pieces.size() >= 3 && pieces.size() <= 4, "Bounded wearable kit");
            for (var piece : pieces)
                helper.assertTrue(piece.getItem() instanceof ArmorItem && piece.has(DataComponents.DYED_COLOR)
                        && piece.has(DataComponents.CUSTOM_NAME) && piece.getCount() == 1,
                        "Native wearable stack carries its own dye and preview label");
            var jacket = pieces.stream().filter(stack -> stack.is(Items.LEATHER_CHESTPLATE)).findFirst().orElseThrow();
            helper.assertTrue(colors.add(jacket.get(DataComponents.DYED_COLOR).rgb()), "Each profession has a distinct jacket palette");
            jacket.setCount(0);
            helper.assertTrue(ProfessionUniforms.preview(outfit).stream().allMatch(stack -> stack.getCount() == 1),
                    "Preview generation never shares mutable item stacks");
        }
        helper.succeed();
    }
}
