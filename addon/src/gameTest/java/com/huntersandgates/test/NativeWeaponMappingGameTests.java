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
            var method=EpicFightCapabilities.class.getMethod("getItemStackCapability",ItemStack.class);
            for (String name : List.of("agony","moonless")) {
                var id=ResourceLocation.fromNamespaceAndPath("wom",name);
                helper.assertTrue(BuiltInRegistries.ITEM.containsKey(id),"WoM registry missing "+id);
                var stack=new ItemStack(BuiltInRegistries.ITEM.get(id));
                var capability=method.invoke(null,stack);
                helper.assertTrue(capability!=null,"Missing native capability for "+id);
                var combo=java.util.Arrays.stream(capability.getClass().getMethods())
                        .filter(m->m.getName().equals("getAutoAttackMotion") && m.getParameterCount()==1
                                && m.getParameterTypes()[0].isInstance(patch))
                        .findFirst().orElseThrow(()->new IllegalStateException("Native combo API absent for "+id));
                Object motions=combo.invoke(capability,patch);
                helper.assertTrue(motions instanceof List<?> list && !list.isEmpty(),"Empty native attack mapping for "+id);
            }
        } catch (ReflectiveOperationException ex) { throw new IllegalStateException("Pinned native weapon mapping API changed",ex); }
        helper.succeed();
    }
}
