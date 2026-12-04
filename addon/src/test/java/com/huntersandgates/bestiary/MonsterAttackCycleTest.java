package com.huntersandgates.bestiary;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.bestiary.MonsterAttackCycle.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

class MonsterAttackCycleTest {
    private static final UUID VICTIM = new UUID(0, 42);

    @Test void everyPilotIssuesOneImpactAndEnforcesRecovery() {
        for (var pilot : MonsterPilotProfiles.ALL.values()) {
            var cycle = new MonsterAttackCycle(pilot.attack());
            assertTrue(cycle.begin(100, VICTIM));
            assertFalse(cycle.begin(100, new UUID(0, 43)));
            int hits = 0;
            for (long t=100; t<100+pilot.attack().duration(); t++) {
                var frame = cycle.tick(t, true);
                assertEquals(VICTIM, frame.target());
                assertEquals(100, frame.startTick());
                if (frame.impact()) {
                    hits++;
                    assertEquals(STRIKE, frame.phase());
                    assertEquals(100 + pilot.attack().windupTicks(), t);
                }
                assertFalse(cycle.tick(t, true).impact(), "Repeated same-tick evaluation cannot repeat damage");
            }
            assertEquals(1, hits);
            long ready = 100 + pilot.attack().duration() + pilot.attack().cooldownTicks();
            assertEquals(COOLDOWN, cycle.tick(ready-1, true).phase());
            assertFalse(cycle.begin(ready-1, VICTIM));
            assertEquals(IDLE, cycle.tick(ready, true).phase());
            assertTrue(cycle.begin(ready, VICTIM));
        }
    }

    @Test void invalidTargetAndInterruptionsCancelWithoutImmediateRetry() {
        var c = new MonsterAttackCycle(new MonsterAttackCycle.Profile(3,4,12));
        assertTrue(c.begin(10, VICTIM));
        assertEquals(WINDUP, c.tick(11,true).phase());
        assertFalse(c.tick(13,false).impact());
        assertEquals(COOLDOWN,c.tick(13,true).phase());
        assertFalse(c.begin(13,VICTIM));
        assertTrue(c.begin(30,VICTIM));
        c.cancel(33);
        assertFalse(c.tick(33,true).impact());
        assertFalse(c.begin(33,VICTIM));
    }

    @Test void skippedImpactAndDuplicateTicksDoNotProduceDelayedDamage() {
        var c=new MonsterAttackCycle(new MonsterAttackCycle.Profile(3,4,12));
        assertTrue(c.begin(10,VICTIM));
        assertFalse(c.tick(12,true).impact());
        assertEquals(RECOVERY,c.tick(14,true).phase());
        assertFalse(c.tick(14,true).impact());
        assertFalse(c.tick(18,true).impact());
        assertThrows(IllegalArgumentException.class,()->c.tick(13,true));
    }

    @Test void boundedProfilesAndTimeAreRequired() {
        assertThrows(IllegalArgumentException.class,()->new MonsterAttackCycle.Profile(0,1,1));
        assertThrows(IllegalArgumentException.class,()->new MonsterAttackCycle.Profile(1,101,1));
        assertThrows(IllegalArgumentException.class,()->new MonsterAttackCycle.Profile(1,1,Integer.MAX_VALUE));
        var c=new MonsterAttackCycle(new MonsterAttackCycle.Profile(1,1,1));
        assertThrows(IllegalArgumentException.class,()->c.begin(-1,VICTIM));
        assertThrows(IllegalArgumentException.class,()->c.begin(Long.MAX_VALUE,VICTIM));
    }
}
