package com.huntersandgates.monarch;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monarch.MonarchFormationRules.Role.*;

final class MonarchFormationRulesTest {
    private record Unit(String name, MonarchFormationRules.Role role) {}
    @Test void choiceNeverActivatesBothReservesAndPreservesStandardOrder() {
        var base = List.of(new Unit("one", STANDARD), new Unit("two", STANDARD), new Unit("three", STANDARD));
        assertEquals(base, MonarchFormationRules.formation(base, Unit::role, false));
        var assault = new Unit("assault", ASSAULT);
        var guard = new Unit("guard", GUARD);
        var owned = List.of(base.get(0), base.get(1), base.get(2), assault, guard);
        assertEquals(List.of(assault, base.get(0), base.get(1)), MonarchFormationRules.formation(owned, Unit::role, false)
                .stream().limit(MonarchFormationRules.ACTIVE_LIMIT).toList());
        assertEquals(List.of(guard, base.get(0), base.get(1)), MonarchFormationRules.formation(owned, Unit::role, true)
                .stream().limit(MonarchFormationRules.ACTIVE_LIMIT).toList());
    }
    @Test void playersChooseAndNpcHealthDeterminesGuardWithoutPlayerLevelScaling() {
        assertTrue(MonarchFormationRules.defensive(true, true, 100, 100));
        assertFalse(MonarchFormationRules.defensive(true, false, 1, 100));
        assertTrue(MonarchFormationRules.defensive(false, false, 50, 100));
        assertFalse(MonarchFormationRules.defensive(false, true, 51, 100));
        assertFalse(MonarchFormationRules.defensive(false, false, Double.NaN, 100));
    }
    @Test void reservesTradeOffDurabilityDamageAndPursuitWithoutIncreasingWork() {
        assertEquals(32d, MonarchFormationRules.health(STANDARD, 32));
        assertEquals(24d, MonarchFormationRules.health(ASSAULT, 32));
        assertEquals(48d, MonarchFormationRules.health(GUARD, 32));
        assertEquals(64d, MonarchFormationRules.health(GUARD, 64));
        assertEquals(6d, MonarchFormationRules.damage(ASSAULT, 5));
        assertEquals(4d, MonarchFormationRules.damage(GUARD, 5));
        assertTrue(MonarchFormationRules.speed(ASSAULT) > MonarchFormationRules.speed(STANDARD));
        assertTrue(MonarchFormationRules.pursues(GUARD, 16));
        assertFalse(MonarchFormationRules.pursues(GUARD, 16.01));
        assertFalse(MonarchFormationRules.pursues(GUARD, Double.NaN));
        assertTrue(MonarchFormationRules.pursues(ASSAULT, 25));
        assertEquals(3, MonarchFormationRules.ACTIVE_LIMIT);
        assertEquals(5, MonarchFormationRules.ROSTER_LIMIT);
    }
}
