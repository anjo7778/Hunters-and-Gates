package com.huntersandgates.evolution.time;

import com.huntersandgates.integration.WorldClockDomains;
import com.huntersandgates.monster.MonsterSocietyState;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LivingTimeEcologyMigrationTest {
    private static final MonsterSocietyState.Region HOME = new MonsterSocietyState.Region(2, -3);

    private static MonsterSocietyState ecology() {
        var ecology = new MonsterSocietyState(42, 2);
        ecology.found(HOME, MonsterSocietyState.Species.GOBLIN, 2);
        return ecology;
    }

    private static long day(LivingTimeState state) {
        return WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(state.lastGameTime()),
                new WorldClockDomains.Solar(state.lastDayTime()), Optional.of(state)).ecology().orElseThrow().day();
    }

    @Test void oldColonyBytesAndDatesAreUnchangedByActivationPolicyEditPauseOrSolarReanchor() {
        var ecology = ecology(); byte[] original = ecology.encode();
        var initial = LivingTimeState.create(42, 59_000, 24_000L * 50_000 + 17_999, UUID.randomUUID());
        var active = initial.configure(0, initial.settings().withEnabled(true), initial.lastGameTime(), initial.lastDayTime(), UUID.randomUUID());
        assertEquals(2, day(active));
        assertEquals(0, ecology.advance(day(active), 16));
        assertArrayEquals(original, ecology.encode());

        var changed = active.configure(1, new LivingTimeSettings(true, 1, 1, 1, 1),
                active.lastGameTime(), active.lastDayTime(), UUID.randomUUID());
        var paused = changed.pause(LivingTimeState.PauseReason.EXTERNAL_TIME_CHANGE);
        var sample = WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(1_000_000),
                new WorldClockDomains.Solar(24_000L * 90_000), Optional.of(paused));
        assertTrue(sample.calendar().isEmpty());
        assertEquals(2, sample.ecology().orElseThrow().day());
        assertEquals(0, ecology.advance(sample.ecology().orElseThrow().day(), 16));
        var off = paused.configure(2, paused.settings().withEnabled(false), 1_000_000, 24_000L * 90_000, UUID.randomUUID());
        var reanchored = off.configure(3, off.settings().withEnabled(true), 1_000_000, 24_000L * 90_000, UUID.randomUUID());
        assertEquals(2, day(reanchored));
        assertEquals(0, ecology.advance(day(reanchored), 16));
        assertArrayEquals(original, ecology.encode());
        assertEquals(2, ecology.colony(HOME).orElseThrow().founded());
        assertEquals(2, ecology.colony(HOME).orElseThrow().lastDay());
    }

    @Test void oneObservedCivilMidnightProducesOnlyTheNextExistingEcologyDayAndSurvivesItsCodec() {
        var ecology = ecology();
        var expected = MonsterSocietyState.decode(ecology.encode());
        var clock = LivingTimeState.create(42, 59_000, 24_000L * 50_000 + 17_999, UUID.randomUUID());
        clock = clock.configure(0, clock.settings().withEnabled(true), clock.lastGameTime(), clock.lastDayTime(), UUID.randomUUID());
        for (int i = 0; i < 5; i++) {
            long increment = (long) (clock.position().nativeFraction() + clock.position().nativeRate(clock.settings()));
            clock = clock.tick(clock.lastGameTime(), clock.lastDayTime(), true,
                    clock.lastGameTime() + 1, clock.lastDayTime() + increment, true, increment).state();
        }
        assertEquals(50_001, clock.position().civilDay());
        assertEquals(3, day(clock));
        assertTrue(ecology.advance(day(clock), 16) > 0);
        assertTrue(expected.advance(3, 16) > 0);
        assertEquals(3, ecology.completedDay());
        assertArrayEquals(expected.encode(), ecology.encode());
        var reopened = MonsterSocietyState.decode(ecology.encode());
        assertEquals(0, reopened.advance(day(clock), 16));
        assertArrayEquals(ecology.encode(), reopened.encode());
        assertEquals(2, reopened.colony(HOME).orElseThrow().founded());
        assertEquals(3, reopened.colony(HOME).orElseThrow().lastDay());
    }
}
