package com.huntersandgates.society.generation;

import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;

/** Reads the native roster targets without starting bootstrap or changing any native quota. */
public final class NativeFoundingPopulationBudget {
    private NativeFoundingPopulationBudget() {}

    /** A frozen new-era plan uses only its selected guilds; all remaining people are independent. */
    public static FoundingQuotaAllocation.Result propose(SocietyGenerationSettings settings,
                                                          List<NpcGuildDefinition> definitions) {
        if (settings.eraPolicy() == null) return propose(settings.plan(), definitions);
        var bounds = new TreeMap<String, FoundingQuotaAllocation.Bounds>();
        int preferredGuildSlots = 0;
        for (var definition : NativeOriginalGuildDefinitions.activeDefinitions(settings, definitions)) {
            int preferred = 1 + (int) NativeOriginalGuildDefinitions.scale(
                    Math.max(0, Math.min(FoundingGuildMemberIdentity.MAX_ROSTER, definition.rosterSize()) - 1),
                    settings.eraPolicy().guildRosterPercent());
            if (bounds.putIfAbsent(definition.id(), new FoundingQuotaAllocation.Bounds(1, preferred, preferred)) != null)
                throw new IllegalArgumentException("Duplicate original guild definition");
            preferredGuildSlots = Math.addExact(preferredGuildSlots, preferred);
        }
        int requested = settings.plan().population().target();
        int capacity = Math.min(LifeState.MAX_PEOPLE, FoundingIndependentRoster.MAX_SLOTS);
        int preferredIndependent = Math.min(capacity, Math.max(IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS,
                requested - preferredGuildSlots));
        return FoundingQuotaAllocation.allocate(requested, capacity,
                new FoundingQuotaAllocation.Bounds(0, preferredIndependent, capacity), bounds);
    }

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

    /**
     * Read-only reconciliation proposal in native template roster units.
     * Reserve at least one unit per definition and honor native core floors.
     * Do not expand beyond the native initial/maintained template bounds or
     * change the fixed independent target. Whether native rosterSize includes
     * all named leaders still needs a verified original-bootstrap fixture.
     */
    public static FoundingQuotaAllocation.Result propose(SocietyGenerationPlan plan,
                                                          List<NpcGuildDefinition> definitions) {
        var budget = inspect(plan, definitions);
        var bounds = new TreeMap<String, FoundingQuotaAllocation.Bounds>();
        for (var definition : definitions) {
            int coreFloor = NpcGuildRegistry.isCoreDefinition(definition.id())
                    ? NpcGuildRegistry.coreRosterFloor(definition.id()) : 0;
            int minimum = Math.max(1, coreFloor);
            if (minimum > FoundingGuildMemberIdentity.MAX_ROSTER)
                throw new IllegalArgumentException("Native core roster floor exceeds supported guild size");
            int preferred = Math.min(FoundingGuildMemberIdentity.MAX_ROSTER, Math.max(minimum, definition.rosterSize()));
            int maximum = Math.min(FoundingGuildMemberIdentity.MAX_ROSTER, Math.max(preferred, definition.targetRosterSize()));
            bounds.put(definition.id(), new FoundingQuotaAllocation.Bounds(minimum, preferred, maximum));
        }
        return FoundingQuotaAllocation.allocate(budget.requested(), budget.recordCapacity(),
                FoundingQuotaAllocation.Bounds.fixed(budget.nativeIndependentTarget()), bounds);
    }
}
