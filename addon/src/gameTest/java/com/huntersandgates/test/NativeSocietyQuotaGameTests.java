package com.huntersandgates.test;

import com.huntersandgates.society.generation.FoundingQuotaAllocation;
import com.huntersandgates.society.generation.NativeFoundingPopulationBudget;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyQuotaGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeTemplateQuotaProposalsRespectCoreFloorsAndFixedIndependentTarget(GameTestHelper helper) {
        long seed = helper.getLevel().getSeed();
        var definitions = List.copyOf(NpcGuildRegistry.definitionsFor(seed));
        for (var population : SocietyGenerationPlan.Population.values()) {
            var plan = SocietyGenerationPlan.original(seed, null, SocietyGenerationPlan.Era.DEVELOPING, population);
            var result = NativeFoundingPopulationBudget.propose(plan, definitions);
            var shuffled = new ArrayList<>(definitions);
            Collections.shuffle(shuffled, new Random(316));
            helper.assertTrue(result.equals(NativeFoundingPopulationBudget.propose(plan, shuffled)),
                    "Native definition order does not affect the proposed allocation");
            if (result.feasible()) {
                helper.assertTrue(result.allocated() == population.target()
                                && result.independentSlots() == IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS
                                && result.guildSlots().size() == definitions.size(),
                        "Proposal balances every native guild and the fixed independent target");
                for (var definition : definitions) {
                    int floor = NpcGuildRegistry.isCoreDefinition(definition.id())
                            ? NpcGuildRegistry.coreRosterFloor(definition.id()) : 0;
                    int units = result.guildSlots().get(definition.id());
                    helper.assertTrue(units >= Math.max(1, floor)
                                    && units <= Math.min(50, Math.max(Math.max(1, floor),
                                        Math.max(definition.rosterSize(), definition.targetRosterSize()))),
                            "Proposed template units preserve core floor and maximum native target");
                }
            } else helper.assertTrue(result.guildSlots().isEmpty() && result.allocated() == 0,
                    "Infeasible proposals return no partial roster");
            if (population == SocietyGenerationPlan.Population.MASSIVE)
                helper.assertTrue(result.decision() == FoundingQuotaAllocation.Decision.CAPACITY_EXCEEDED,
                        "Current native life-state capacity rejects the massive preset");
        }
        helper.assertTrue(definitions.equals(List.copyOf(NpcGuildRegistry.definitionsFor(seed))),
                "The proposal has not changed native definitions");
        helper.succeed();
    }
}
