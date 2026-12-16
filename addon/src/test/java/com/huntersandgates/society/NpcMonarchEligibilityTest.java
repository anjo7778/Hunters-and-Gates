package com.huntersandgates.society;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.NpcMonarchEligibility.*;
import static com.huntersandgates.society.civic.CivicState.LicenseStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class NpcMonarchEligibilityTest {
    private static final UUID NPC = new UUID(73, 1298), OTHER = new UUID(73, 2706);

    @Test void biographyOverridesStaleActiveProjectionAfterRestart() {
        var life = new LifeState();
        var civic = new CivicState();
        civic.observe(NPC, false, "Hunter", 0, "E", ACTIVE, 1);
        civic.conceal(NPC, true);
        life.enroll(NPC, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Serve", false, 26, false, 1, 0, 0);
        assertTrue(permitsCareer(NPC, life, civic));
        assertTrue(life.observe(NPC, 4, 12, 6, false, true, 0, LifeState.Routine.DECEASED));
        var restored = LifeState.fromJson(life.toJson());
        var publicState = CivicState.fromJson(civic.toJson());
        assertFalse(permitsCareer(NPC, restored, publicState));
        assertTrue(permitsCareer(OTHER, restored, publicState));
        assertEquals("E", publicState.registration(NPC).rank());
        assertTrue(publicState.registration(NPC).concealed());
        assertEquals(civic.toJson(), publicState.toJson());
        assertEquals(life.toJson(), restored.toJson());
    }

    @Test void civicDeathAndPlayerRecordsAreIndependentVetoes() {
        var civic = new CivicState();
        civic.observe(NPC, false, "Former", 0, "S", DECEASED, 5);
        civic.observe(OTHER, true, "Player", 0, "E", ACTIVE, 5);
        var saved = CivicState.fromJson(civic.toJson());
        assertNull(saved.memorial(NPC));
        assertFalse(permitsCareer(NPC, new LifeState(), saved));
        assertFalse(permitsCareer(OTHER, new LifeState(), saved));
    }

    @Test void staleRosterAfterDeathCannotReopenAnEarnedTitleOrTransferItToABystander() {
        var life = new LifeState();
        var civic = new CivicState();
        civic.observe(NPC, false, "Holder", 0, "E", ACTIVE, 1);
        civic.conceal(NPC, true);
        civic.observe(OTHER, false, "Bystander", 0, "E", ACTIVE, 1);
        var earned = NativeMonarchState.candidate(NPC, "frost", 0, 0, 0)
                .observe(NativeMonarchState.REQUIRED_TRAINING, NativeMonarchState.REQUIRED_RAIDS,
                        NativeMonarchState.REQUIRED_WINS).ascend();
        var saved = NativeMonarchCodec.write(earned);
        civic.observe(NPC, false, "Holder", 0, "E", SUSPENDED, 2);
        civic = CivicState.fromJson(civic.toJson());
        assertEquals(earned, NativeMonarchCodec.read(saved));
        assertTrue(permitsCareer(NPC, life, civic), "Absence alone is not permanent death");
        civic.observe(NPC, false, "Holder", 0, "E", DECEASED, 3);
        civic = CivicState.fromJson(civic.toJson());
        String before = civic.toJson();
        civic.observe(NPC, false, "Stale", 0, "S", ACTIVE, 4);
        assertEquals(before, civic.toJson());
        civic = CivicState.fromJson(civic.toJson());
        assertFalse(permitsCareer(NPC, life, civic));
        assertTrue(permitsCareer(OTHER, life, civic));
        assertTrue(civic.registration(NPC).concealed());
        assertEquals("E", civic.registration(NPC).rank());
        assertEquals(NPC, NativeMonarchCodec.read(saved).hunterId());
        assertEquals(earned, NativeMonarchCodec.read(saved));
    }

    @Test void restoredCareerCannotBeReplacedByAnotherTrialTitleOrFreshDraw() {
        var legacy = NativeGrowthState.enroll(NPC, NpcGrowthProfile.HumanRank.E, 100, 200, 90, 0, 0, 0, 1);
        var unbound = legacy.adoptBounded(0, 0, 0);
        var trial = NativeMonarchState.candidate(NPC, "frost", 0, 0, 0)
                .observe(NativeMonarchState.REQUIRED_TRAINING, NativeMonarchState.REQUIRED_RAIDS,
                        NativeMonarchState.REQUIRED_WINS);
        var title = NativeMonarchCodec.read(NativeMonarchCodec.write(trial.ascend()));
        var growth = unbound.observeBounded(trial.trainingCheckpoint(), trial.raidCheckpoint(),
                trial.winCheckpoint(), 1, true, false, title.monarchId());
        var saved = NativeGrowthCodec.write(growth);
        var restored = NativeGrowthCodec.read(saved);
        var competing = NativeMonarchState.candidate(NPC, "plague", 0, 0, 0)
                .observe(trial.trainingCheckpoint(), trial.raidCheckpoint(), trial.winCheckpoint());

        assertTrue(conflictsWithGrowth(NPC, restored, null));
        assertTrue(conflictsWithGrowth(NPC, restored, competing));
        assertTrue(conflictsWithGrowth(NPC, restored, competing.ascend()));
        assertTrue(conflictsWithGrowth(OTHER, restored, title));
        assertTrue(conflictsWithGrowth(NPC, restored, NativeMonarchState.candidate(OTHER, "frost", 0, 0, 0)));
        assertFalse(conflictsWithGrowth(NPC, restored, title));
        assertFalse(conflictsWithGrowth(NPC, restored, trial));
        assertFalse(conflictsWithGrowth(NPC, legacy, title));
        assertFalse(conflictsWithGrowth(NPC, unbound, null));
        assertFalse(conflictsWithGrowth(NPC, unbound, competing));
        assertEquals(saved, NativeGrowthCodec.write(restored));
        assertEquals(growth, restored);
    }

    @Test void missingOwnersFailClosedAndJudgmentRemainsExclusive() {
        assertFalse(permitsCareer(null, new LifeState(), new CivicState()));
        assertFalse(permitsCareer(new UUID(0, 0), new LifeState(), new CivicState()));
        assertFalse(permitsCareer(NPC, null, new CivicState()));
        assertFalse(permitsCareer(NPC, new LifeState(), null));
        assertFalse(permitsTitle("judgment"));
        assertTrue(permitsTitle("shadow"));
        assertTrue(permitsTitle("frost"));
    }
}
