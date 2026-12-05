package com.huntersandgates.families.fire;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.NpcFireResearch;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class FireResearchDefinitionTest {
    private static PowerCatalog.Ability fork() {
        var original = PowerCatalog.get().abilities().get(NpcFireResearch.PILLAR);
        var parameters = new LinkedHashMap<>(original.steps().getFirst().parameters());
        parameters.put("node_count", new JsonPrimitive(2)); parameters.put("radius", new JsonPrimitive(1.1));
        return new PowerCatalog.Ability(NpcFireResearch.VARIANT, "fire", "Hunter Forked Flame Pillar", "", "", "GOLD",
                "HIGH", 220, "mastery", List.of(new PowerCatalog.Step(PowerCatalog.Operator.FIELD, parameters)), PowerMastery.ADVANCED);
    }
    private static PowerCatalog.Ability parameters(Map<String, JsonElement> parameters) {
        var base = fork();
        return new PowerCatalog.Ability(base.id(), base.family(), base.name(), base.summary(), base.detail(), base.color(),
                base.cost(), base.cooldown(), base.tier(), List.of(new PowerCatalog.Step(PowerCatalog.Operator.FIELD, parameters)), base.requiredMastery());
    }

    @Test void existingPaidProducersAndTheAuthoredTwoColumnConsumerMatchTheVersionedShape() {
        assertTrue(FireResearchDefinition.matches(PowerCatalog.get().abilities().get(NpcFireResearch.MARK)));
        assertTrue(FireResearchDefinition.matches(PowerCatalog.get().abilities().get(NpcFireResearch.PILLAR)));
        assertTrue(FireResearchDefinition.matches(fork()));
    }

    @Test void anotherAbilityOrFamilyCannotBorrowTheCertificate() {
        var a = fork(); assertFalse(FireResearchDefinition.matches(null));
        assertFalse(FireResearchDefinition.matches(new PowerCatalog.Ability("foreign_fork", a.family(), a.name(), "", "", a.color(),
                a.cost(), a.cooldown(), a.tier(), a.steps(), a.requiredMastery())));
        assertFalse(FireResearchDefinition.matches(new PowerCatalog.Ability(a.id(), "frost", a.name(), "", "", a.color(),
                a.cost(), a.cooldown(), a.tier(), a.steps(), a.requiredMastery())));
    }

    @Test void CheaperFasterOrLegacyAwakeningDefinitionsDoNotMatch() {
        var a = fork();
        assertFalse(FireResearchDefinition.matches(new PowerCatalog.Ability(a.id(), a.family(), a.name(), "", "", a.color(),
                "LOW", a.cooldown(), a.tier(), a.steps(), a.requiredMastery())));
        assertFalse(FireResearchDefinition.matches(new PowerCatalog.Ability(a.id(), a.family(), a.name(), "", "", a.color(),
                a.cost(), 180, a.tier(), a.steps(), a.requiredMastery())));
        assertFalse(FireResearchDefinition.matches(new PowerCatalog.Ability(a.id(), a.family(), a.name(), "", "", a.color(),
                a.cost(), a.cooldown(), "awakening", a.steps(), a.requiredMastery())));
        assertFalse(FireResearchDefinition.matches(new PowerCatalog.Ability(a.id(), a.family(), a.name(), "", "", a.color(),
                a.cost(), a.cooldown(), a.tier(), a.steps(), PowerMastery.BEGINNER)));
    }

    @Test void ExtraGeometryDamageAndSilentLifetimesAreRefused() {
        for (var change : Map.of("node_count", 3, "radius", 1.2, "damage", 7, "duration_ticks", 100).entrySet()) {
            var values = new LinkedHashMap<>(fork().steps().getFirst().parameters());
            values.put(change.getKey(), new JsonPrimitive(change.getValue())); assertFalse(FireResearchDefinition.matches(parameters(values)));
        }
        var extra = new LinkedHashMap<>(fork().steps().getFirst().parameters()); extra.put("lifesteal", new JsonPrimitive(.1));
        assertFalse(FireResearchDefinition.matches(parameters(extra)));
        extra = new LinkedHashMap<>(fork().steps().getFirst().parameters()); extra.remove("fire_ticks");
        assertFalse(FireResearchDefinition.matches(parameters(extra)));
    }

    @Test void StringNumbersBooleansAndNonFiniteParametersCannotMasqueradeAsCanonicalNumbers() {
        for (var bad : List.of(new JsonPrimitive("2"), new JsonPrimitive(true), new JsonPrimitive(Double.NaN), new JsonPrimitive(Double.POSITIVE_INFINITY))) {
            var values = new LinkedHashMap<>(fork().steps().getFirst().parameters()); values.put("node_count", bad);
            assertFalse(FireResearchDefinition.matches(parameters(values)));
        }
    }

    @Test void CosmeticProseDoesNotChangeTheAuthoredMechanicalVersion() {
        var a = fork();
        var copy = new PowerCatalog.Ability(a.id(), a.family(), a.name(), "Reviewed description", "Revised prose only", a.color(),
                a.cost(), a.cooldown(), a.tier(), a.steps(), a.requiredMastery());
        assertTrue(FireResearchDefinition.matches(copy));
        // In-flight observations also bind the complete catalogue fingerprint;
        // this pure definition check does not claim that a live source survives edits.
    }
}
