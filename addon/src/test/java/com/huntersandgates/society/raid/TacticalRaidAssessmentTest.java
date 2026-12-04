package com.huntersandgates.society.raid;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;

class TacticalRaidAssessmentTest {
    private static final UUID ID = new UUID(1, 2);
    @Test void exhaustivePlanningBandsAreConservativeAndFatigueCannotImproveRisk() {
        for (Role role : Role.values()) for (Context context : Context.values())
            for (int power = 0; power <= 20; power++) for (int fatigue = 0; fatigue <= 100; fatigue++) {
                var result = assess(List.of(new Member(ID, role, 500L * power, fatigue, true)), 5000, context);
                assertEquals(power == 0 ? 0 : 1, result.ready());
                if (fatigue > 0) {
                    var lessTired = assess(List.of(new Member(ID, role, 500L * power, fatigue - 1, true)), 5000, context);
                    assertTrue(result.risk().ordinal() >= lessTired.risk().ordinal());
                }
                if (result.unscouted()) assertNotEquals(Risk.LOW, result.risk());
            }
    }
    @Test void equalPowerDifferentMatchupsAndCapableSoloDoNotRequireMandatoryRoles() {
        var tank = assess(List.of(new Member(ID, Role.TANKER, 10000, 0, true)), 10000, Context.CLOSE_PRESSURE);
        var assassin = assess(List.of(new Member(ID, Role.ASSASSIN, 10000, 0, true)), 10000, Context.CLOSE_PRESSURE);
        assertTrue(tank.risk().ordinal() < assassin.risk().ordinal());
        assertEquals(Risk.LOW, assess(List.of(new Member(ID, Role.FIGHTER, 50000, 0, true)), 10000, Context.CLOSE_PRESSURE).risk());
        assertEquals(Risk.UNAVAILABLE, assess(List.of(new Member(ID, Role.FIGHTER, Long.MAX_VALUE, 0, false)), 10000, Context.UNKNOWN).risk());
        assertThrows(IllegalArgumentException.class, () -> assess(List.of(
                new Member(ID, Role.FIGHTER, 100, 0, true), new Member(ID, Role.FIGHTER, 100, 0, true)), 1000, Context.UNKNOWN));
    }
}
