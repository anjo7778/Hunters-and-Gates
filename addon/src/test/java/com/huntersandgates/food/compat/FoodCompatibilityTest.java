package com.huntersandgates.food.compat;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FoodCompatibilityTest {
    private static Map<String,String> installed() {
        var result = new HashMap<String,String>();
        FoodCompatibility.requirements().forEach(requirement -> result.put(requirement.id(), requirement.version()));
        return result;
    }
    @Test void missingOptionalModsRetainVanillaAndExposeNoInventedCuisine() {
        var report = FoodCompatibility.inspect(Map.of());
        assertTrue(report.namespaceAvailable("minecraft"));
        assertFalse(report.namespaceAvailable("korean_food"));
        assertFalse(report.hasIncompatibleInstalledMods());
        assertTrue(report.mods().values().stream().allMatch(value -> value.status() == FoodCompatibility.Status.ABSENT));
    }
    @Test void exactFixtureEnablesAllNineNamespaces() {
        var report = FoodCompatibility.inspect(installed());
        assertTrue(report.mods().values().stream().allMatch(value -> value.status() == FoodCompatibility.Status.READY));
    }
    @Test void missingFoundationDisablesFarmAndBakeryTransitively() {
        var mods = installed(); mods.remove("foundation");
        var report = FoodCompatibility.inspect(mods);
        assertFalse(report.ready("bakery")); assertFalse(report.ready("farm_and_charm"));
        assertTrue(report.ready("farmersdelight"));
    }
    @Test void wrongFarmersDelightVersionDoesNotSilentlyEnableDependentMenus() {
        var mods = installed(); mods.put("farmersdelight", "1.2.9");
        var report = FoodCompatibility.inspect(mods);
        assertEquals(FoodCompatibility.Status.WRONG_VERSION, report.mods().get("farmersdelight").status());
        for (String id : new String[]{"korean_food", "culturaldelights", "youkaisfeasts", "roll_delight"})
            assertEquals(FoodCompatibility.Status.MISSING_DEPENDENCY, report.mods().get(id).status());
        assertTrue(report.ready("bakery"));
    }
    @Test void declaredConflictingContentDisablesOnlyAffectedCuisine() {
        var mods = installed(); mods.put("cookscollection", "1"); mods.put("youkaishomecoming", "1");
        var report = FoodCompatibility.inspect(mods);
        assertEquals(FoodCompatibility.Status.CONFLICT, report.mods().get("culturaldelights").status());
        assertEquals(FoodCompatibility.Status.CONFLICT, report.mods().get("youkaisfeasts").status());
        assertTrue(report.ready("korean_food"));
    }
    @Test void returnedReportCannotBeMutated() {
        var report = FoodCompatibility.inspect(installed());
        assertThrows(UnsupportedOperationException.class, () -> report.mods().clear());
    }
}
