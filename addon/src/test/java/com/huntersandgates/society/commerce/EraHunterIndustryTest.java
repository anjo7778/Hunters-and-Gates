package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.EquipmentPriceRules;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.equipment.EquipmentPriceRules.*;
import static org.junit.jupiter.api.Assertions.*;

class EraHunterIndustryTest {
    @Test void ordinaryUnknownItemsBasicEquipmentAndUnprocessedOreAreOutsideAdvancedServiceGates() {
        assertFalse(EraHunterIndustry.requiresAdvanced(null));
        for (var grade : Grade.values()) {
            assertFalse(EraHunterIndustry.requiresAdvanced(new Profile(grade, Rarity.COMMON, Kind.ORE)));
            assertFalse(EraHunterIndustry.requiresAdvanced(new Profile(grade, Rarity.COMMON, Kind.RAW)));
        }
        for (var grade : new Grade[]{Grade.E, Grade.D, Grade.C})
            for (var kind : Kind.values())
                assertFalse(EraHunterIndustry.requiresAdvanced(new Profile(grade, Rarity.RARE, kind)));
    }

    @Test void reviewedAdvancedHunterProductsUseOneConsistentMarketAndCommissionBoundary() {
        for (var grade : Grade.values()) {
            if (grade.ordinal() < Grade.B.ordinal()) continue;
            for (var kind : new Kind[]{Kind.INGOT, Kind.COMPONENT, Kind.RUNESTONE, Kind.WEAPON, Kind.ARMOR, Kind.ARTIFACT})
                assertTrue(EraHunterIndustry.requiresAdvanced(new EquipmentPriceRules.Profile(grade, Rarity.RARE, kind)));
        }
    }
}
