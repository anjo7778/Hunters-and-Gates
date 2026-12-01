package com.huntersandgates.society;

import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;
import static org.junit.jupiter.api.Assertions.*;

final class NpcGrowthProfileTest {
    @Test void trainingAdvancesRankWithoutChangingRegistration() {
        var p = NpcGrowthProfile.awaken(E, C, S);
        var partial = p.train(9, r -> 10);
        assertEquals(E, partial.currentRank());
        assertEquals(9L, partial.trainingProgress());
        var advanced = partial.train(1, r -> 10);
        assertEquals(D, advanced.currentRank());
        assertEquals(0L, advanced.trainingProgress());
        assertEquals(E, advanced.publicStatus().registeredRank());
        assertEquals(D, advanced.reassess().publicStatus().registeredRank());
        assertEquals(S, advanced.reassess().potentialCeiling());
    }

    @Test void trainingCanAdvanceMultipleRanksButCannotBankAtLockedCeiling() {
        var p = NpcGrowthProfile.awaken(E, C, S).train(Long.MAX_VALUE, r -> 10);
        assertEquals(C, p.currentRank());
        assertEquals(0L, p.trainingProgress());
        var unlocked = p.unlockCapacity();
        assertEquals(B, unlocked.unlockedCeiling());
        assertEquals(C, unlocked.currentRank());
        assertEquals(0L, unlocked.trainingProgress());
        assertEquals(C, unlocked.train(9, r -> 10).currentRank());
        assertEquals(B, unlocked.train(10, r -> 10).currentRank());
    }

    @Test void reawakeningPreservesOriginalPotentialAndExistingTraining() {
        var p = NpcGrowthProfile.awaken(D, C, B).train(3, r -> 10);
        var unlocked = p.unlockCapacity();
        assertEquals(D, unlocked.currentRank());
        assertEquals(3L, unlocked.trainingProgress());
        assertEquals(B, unlocked.unlockedCeiling());
        assertEquals(B, unlocked.potentialCeiling());
        assertSame(unlocked, unlocked.unlockCapacity());
        assertEquals(B, unlocked.train(Long.MAX_VALUE, r -> 10).currentRank());
    }

    @Test void noHumanNpcCanExceedX() {
        var p = NpcGrowthProfile.awaken(E, E, X);
        for (int i = 0; i < 20; i++) {
            p = p.unlockCapacity().train(Long.MAX_VALUE, r -> 1).reassess();
        }
        assertEquals(X, p.currentRank());
        assertEquals(X, p.publicStatus().registeredRank());
        assertEquals(X, p.potentialCeiling());
        assertEquals(0L, p.trainingProgress());
        assertSame(p, p.unlockCapacity());
    }

    @Test void rejectsInconsistentAndInvalidState() {
        assertThrows(IllegalArgumentException.class, () -> NpcGrowthProfile.awaken(A, C, X));
        assertThrows(IllegalArgumentException.class, () -> NpcGrowthProfile.awaken(E, A, C));
        assertThrows(IllegalArgumentException.class, () -> new NpcGrowthProfile(E, D, C, X, A, 0));
        assertThrows(IllegalArgumentException.class, () -> new NpcGrowthProfile(E, D, D, X, E, 1));
        assertThrows(IllegalArgumentException.class, () -> new NpcGrowthProfile(E, D, C, X, E, -1));
        var p = NpcGrowthProfile.awaken(E, D, C);
        assertThrows(IllegalArgumentException.class, () -> p.train(-1, r -> 10));
        assertThrows(IllegalArgumentException.class, () -> p.train(1, r -> 0));
        assertThrows(IllegalArgumentException.class, () -> p.train(1, r -> -1));
        assertThrows(IllegalArgumentException.class, () -> p.train(9, r -> 10).train(1, r -> 9));
    }

    @Test void largeTrainingAmountsDoNotOverflow() {
        var p = NpcGrowthProfile.awaken(E, C, X).train(Long.MAX_VALUE - 1, r -> Long.MAX_VALUE);
        assertEquals(Long.MAX_VALUE - 1, p.trainingProgress());
        var next = p.train(Long.MAX_VALUE, r -> Long.MAX_VALUE);
        assertEquals(D, next.currentRank());
        assertEquals(Long.MAX_VALUE - 1, next.trainingProgress());
        assertEquals(C, next.train(1, r -> Long.MAX_VALUE).currentRank());
    }

    @Test void publicViewDoesNotExposePrivateGrowthState() {
        var p = NpcGrowthProfile.awaken(C, A, X);
        var other = NpcGrowthProfile.awaken(C, C, C);
        assertEquals(p.publicStatus(), other.publicStatus());
        assertEquals(1, NpcGrowthProfile.PublicStatus.class.getRecordComponents().length);
    }
}
