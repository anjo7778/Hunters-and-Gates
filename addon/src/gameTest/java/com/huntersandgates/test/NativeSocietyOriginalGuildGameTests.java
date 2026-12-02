package com.huntersandgates.test;

import com.huntersandgates.society.generation.NativeOriginalGuildDefinitions;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOriginalGuildGameTests {
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void originalGuildDefinitionProjectionRetainsNativeRolesAndResources(GameTestHelper helper) {
        long seed = 316L;
        var original = List.copyOf(NpcGuildRegistry.definitionsFor(seed));
        var plan = SocietyGenerationPlan.original(seed, null, SocietyGenerationPlan.Era.DEVELOPING,
                SocietyGenerationPlan.Population.NORMAL);
        var projected = NativeOriginalGuildDefinitions.project(plan, original, List.of());
        helper.assertTrue(!original.isEmpty() && original.size() == projected.size(),
                "Original identity projection does not add or remove native definitions");
        var oldNames = new HashSet<String>();
        var newNames = new HashSet<String>();
        for (var definition : original) if (definition.name() != null)
            oldNames.add(definition.name().strip().toLowerCase(Locale.ROOT));
        for (int i = 0; i < original.size(); i++) {
            NpcGuildDefinition a = original.get(i), b = projected.get(i);
            helper.assertTrue(!oldNames.contains(b.name().strip().toLowerCase(Locale.ROOT)) && newNames.add(b.name()),
                    "Original guild names exclude native template names and each other");
            var expected = new NpcGuildDefinition(a.id(), b.name(), a.country(), b.guildMaster(), a.masterRank(),
                    a.masterClass(), a.initialLevel(), a.initialXp(), a.initialClears(), a.rosterSize(),
                    a.targetRosterSize(), a.initialTreasury(), a.initialReputation(), a.strategy(), a.official(),
                    a.generationSlot());
            helper.assertTrue(expected.equals(b), "All non-name definition fields remain exactly native");
            if (a.guildMaster() != null && !a.guildMaster().isBlank())
                helper.assertTrue(!Objects.equals(a.guildMaster(), b.guildMaster()), "Named native leadership slot receives an original name");
            else helper.assertTrue(Objects.equals(a.guildMaster(), b.guildMaster()), "No role is manufactured for an empty leadership slot");
        }
        helper.assertTrue(projected.equals(NativeOriginalGuildDefinitions.project(plan, original, List.of())),
                "The exact pinned native definition set has deterministic founding names");
        helper.assertTrue(original.equals(NativeOriginalGuildDefinitions.project(SocietyGenerationPlan.legacy(seed),
                        original, List.of())), "Legacy definitions are unchanged");
        helper.succeed();
    }
}
