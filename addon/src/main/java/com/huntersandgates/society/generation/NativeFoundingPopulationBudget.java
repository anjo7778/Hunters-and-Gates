package com.huntersandgates.society.generation;

import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Reads the native roster targets without starting bootstrap or changing any native quota. */
public final class NativeFoundingPopulationBudget {
    private NativeFoundingPopulationBudget() {}

    public static FoundingPopulationBudget inspect(SocietyGenerationPlan plan, List<NpcGuildDefinition> definitions) {
        Objects.requireNonNull(definitions);
        var ids = new HashSet<String>();
        int initial = 0, maintained = 0;
        for (var definition : definitions) {
            if (definition == null || definition.id() == null || !ids.add(definition.id())
                    || definition.rosterSize() < 0 || definition.targetRosterSize() < 0)
                throw new IllegalArgumentException("Invalid native guild definition quota");
            int coreFloor = NpcGuildRegistry.isCoreDefinition(definition.id())
                    ? NpcGuildRegistry.coreRosterFloor(definition.id()) : 0;
            if (coreFloor < 0) throw new IllegalArgumentException("Invalid native core roster floor");
            initial = Math.addExact(initial, definition.rosterSize());
            maintained = Math.addExact(maintained, Math.max(coreFloor,
                    Math.max(definition.rosterSize(), definition.targetRosterSize())));
        }
        return FoundingPopulationBudget.of(plan, initial, maintained,
                IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS,
                Math.min(LifeState.MAX_PEOPLE, FoundingIndependentRoster.MAX_SLOTS));
    }
}
