package com.huntersandgates.families.cursed_energy.gametest;

import com.huntersandgates.test.FamilyKitGameTests;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Bounded repetition of the unchanged shared native caller, not another fixture owner. */
@GameTestHolder("huntersgates")
public final class CursedNpcRepetitionGameTests {
    private CursedNpcRepetitionGameTests() {}
    @GameTestGenerator public static Collection<TestFunction> repeatedNativeCursedEncounters() {
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))return List.of();
        var original=FamilyKitGameTests.kits().stream()
                .filter(test->test.testName().equals("huntersgates:family_npc_cursed_energy")).findFirst().orElseThrow();
        var tests=new ArrayList<TestFunction>();
        for(int encounter=0;encounter<4;encounter++)tests.add(new TestFunction("soul_cursed_native_repetition",
                "huntersgates:cursed_native_encounter_"+encounter,original.structureName(),original.rotation(),
                original.maxTicks(),original.setupTicks(),true,original::run));
        return tests;
    }
}
