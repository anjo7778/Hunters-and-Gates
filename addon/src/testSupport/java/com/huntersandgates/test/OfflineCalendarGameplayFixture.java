package com.huntersandgates.test;

import com.huntersandgates.monster.MonsterEvolution;
import com.huntersandgates.monster.MonsterPresences;
import com.huntersandgates.monster.MonsterSocietyState;
import java.util.UUID;

/**
 * Disclosed historical precondition for the dedicated offline integration test.
 * The existing schema-four archive supplies one previously earned champion;
 * the real native lease and growth owner establish its existing identity before
 * the world is saved. No return process calls this fixture or awards its XP.
 */
public final class OfflineCalendarGameplayFixture {
    public record Prepared(MonsterSocietyState state, UUID individual) {}

    public static Prepared create(long seed, MonsterSocietyState.Region home) throws ReflectiveOperationException {
        var state = ExceptionalObjectiveFixture.mature(seed, home);
        var lease = state.reservePresence(home).orElseThrow();
        UUID individual = state.presenceVitals(home).orElseThrow().individualId();
        // The original package-private migration method remains production-owned;
        // the fixture stays in the separate test module without a split package.
        var observe = MonsterEvolution.class.getDeclaredMethod("observe", MonsterSocietyState.class,
                MonsterPresences.Lease.class, UUID.class, boolean.class);
        observe.setAccessible(true);
        if (!(boolean) observe.invoke(state.evolution(), state, lease, individual, true)
                || !state.settlePresence(home, lease.id(), true)
                || state.physicalGuards() != 0
                || state.evolution().individual(individual).orElseThrow().practices() != 0)
            throw new AssertionError("Original native fixture identity did not settle before departure");
        return new Prepared(state, individual);
    }

    private OfflineCalendarGameplayFixture() {}
}
