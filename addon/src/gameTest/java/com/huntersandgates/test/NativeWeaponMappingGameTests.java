package com.huntersandgates.test;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

import java.util.List;

/**
 * Development-fixture test of registered WoM items and native attack mappings.
 * Mapping inspection is not proof of performed combos, guard, innate execution,
 * stamina, or animation feel. Those need separate live client input coverage.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeWeaponMappingGameTests {
    private NativeWeaponMappingGameTests() {}

    @GameTest(template="empty", timeoutTicks=80)
    public static void weaponMappingsRemainNative(GameTestHelper helper) {
        if (!ModList.get().isLoaded("wom")) {
            helper.succeed(); // optional-dependency fixture
            return;
        }
        try (var fixture = TestHunters.awakened(helper)) {
            var patch=EpicFightCapabilities.getServerPlayerPatch(fixture.player);
            helper.assertTrue(patch!=null,"Native player patch required");
            for (String name : List.of("agony","moonless")) {
                var id=ResourceLocation.fromNamespaceAndPath("wom",name);
                helper.assertTrue(BuiltInRegistries.ITEM.containsKey(id),"WoM registry missing "+id);
                var stack=new ItemStack(BuiltInRegistries.ITEM.get(id));
                var capability=EpicFightCapabilities.getItemStackCapability(stack);
                helper.assertTrue(capability!=null,"Missing native capability for "+id);
                // Direct server-compatible API: reflective method enumeration resolves client-only types.
                var motions=capability.getAutoAttackMotion(patch);
                helper.assertTrue(motions!=null && !motions.isEmpty(),"Empty native attack mapping for "+id);
            }
        }
        helper.succeed();
    }
}
