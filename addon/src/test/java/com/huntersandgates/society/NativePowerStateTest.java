package com.huntersandgates.society;

import com.huntersandgates.classes.HunterRole;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerMasteryCatalog;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import com.huntersandgates.policy.PowerMastery;

import static org.junit.jupiter.api.Assertions.*;

final class NativePowerStateTest {
    private static final UUID ID = UUID.fromString("ae3def6b-5139-47e7-baf8-4cf415351212");

    @Test void ordinaryTechniqueNeedsPersonalClassEvidenceAndCannotResetPaidDeadlines() {
        var growth = NativeGrowthState.enroll(new UUID(44,147), NpcGrowthProfile.HumanRank.E,
                100, 1000, 64, 0, 0, 0, 10).adoptBounded(0, 0, 0);
        for (int i=0; i<2; i++) growth = growth.observeBounded(0,65,65,2,true,true,null);
        growth = NativeGrowthCodec.read(NativeGrowthCodec.write(
                growth.observeBounded(20,65,65,2,true,true,null)));
        assertEquals(NpcGrowthProfile.HumanRank.D, growth.growth().currentRank());
        assertEquals(NpcGrowthProfile.HumanRank.E, growth.growth().registeredRank());
        var policy = PowerPolicy.defaults();
        var mage = HunterRole.fromSocietyClass("Mage").orElseThrow();
        String technique = "fire_firebreak";
        assertFalse(mage.permits(technique)); // Evidence does not extend the native kit.
        var key = new NativePowerState(growth.hunterId(),"fire",0,Map.of()).observeMastery(100);
        assertFalse(key.hasClassMilestones(growth,mage,21,policy,technique));

        // Controlled personal evidence. Ordinary class acquisition stays with the native owner.
        var state = NativePowerState.fresh(growth.hunterId(),"fire");
        var milestones = PowerMasteryCatalog.challenges("fire");
        var challenge = milestones.stream().filter(c -> c.id().equals("fire_intermediate")).findFirst().orElseThrow();
        var progress = state.portfolio().families().get("fire");
        var legacy = progress.preserveLegacy(PowerMastery.ADVANCED, java.util.List.of(technique));
        assertFalse(state.withPortfolio(state.portfolio().progress("fire",legacy))
                .hasClassMilestones(growth,mage,21,policy,technique));
        for (int i=1; i<=challenge.outcomes(); i++) {
            var hit = new MasteryEvidence(new UUID(1,i),new UUID(2,i),new UUID(3,i),"fire_1",
                    MasteryEvidence.Kind.HIT, (long)i*200,challenge.minimumMagnitude(),true,false,false);
            var temporary = new MasteryEvidence(hit.eventId(),hit.encounterId(),hit.targetId(),hit.abilityId(),
                    hit.kind(),hit.tick(),hit.magnitude(),true,true,false);
            assertSame(progress,progress.observe(milestones,temporary));
            progress = progress.observe(milestones,hit);
            state = NativePowerCodec.read(NativePowerCodec.write(
                    state.withPortfolio(state.portfolio().progress("fire",progress))));
            progress = state.portfolio().families().get("fire");
            assertSame(progress,progress.observe(milestones,hit));
            assertEquals(i==challenge.outcomes(),state.hasClassMilestones(growth,mage,21,policy,technique));
        }
        assertFalse(state.hasClassMilestones(growth,mage,20,policy,technique));
        assertFalse(state.hasClassMilestones(growth,HunterRole.HEALER,21,policy,technique));
        assertFalse(state.hasClassMilestones(growth,mage,21,policy,"fire_flame_pillar"));
        assertFalse(state.hasClassMilestones(growth,mage,21,policy,"fire_authority"));
        assertFalse(state.hasClassMilestones(growth,mage,21,policy,"unknown"));
        var other = NativeGrowthState.enroll(ID,NpcGrowthProfile.HumanRank.E,100,1000,64,0,0,0,10)
                .adoptBounded(0,0,0);
        assertFalse(state.hasClassMilestones(other,mage,21,policy,technique));
        var lowAptitude = NativeGrowthState.enroll(growth.hunterId(),NpcGrowthProfile.HumanRank.E,
                100,1000,20,0,0,0,10);
        assertFalse(state.hasClassMilestones(lowAptitude,mage,100,policy,technique));
        assertFalse(state.hasClassMilestones(lowAptitude.adoptBounded(0,0,0),mage,100,policy,technique));
        var bound = growth.observeBounded(20,65,65,2,true,true,"shadow");
        assertTrue(bound.boundedProgress().monarch().bound());
        assertFalse(state.hasClassMilestones(bound,mage,21,policy,technique));
        var restricted = new PowerPolicy(policy.families(),policy.playerPools(),policy.npcPools(),
                new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.BEGINNER),
                policy.playerStart(),policy.monarchs());
        assertFalse(state.hasClassMilestones(growth,mage,21,restricted,technique));

        var caster = PowerCatalog.get().abilities().get("fire_1");
        // Existing E profile at native level 21 has a 108-tick global delay.
        var paid = NativePowerCodec.read(NativePowerCodec.write(state.afterCast(caster.id(),600,caster.cooldown(),108)));
        assertTrue(paid.hasClassMilestones(growth,mage,21,policy,technique));
        assertFalse(paid.ready(technique,707));
        assertTrue(paid.ready(technique,708));
        assertThrows(IllegalArgumentException.class,()->paid.afterCast(caster.id(),600,caster.cooldown(),108));
        assertEquals(state.portfolio(),paid.portfolio());
        assertEquals(NpcGrowthProfile.HumanRank.E,growth.growth().registeredRank());
    }

    @Test void nativeObservationKeepsEarnedMasteryWithoutChangingResourcesOrFamily() {
        var original = new NativePowerState(ID, "sans", 100, Map.of("gaster_blaster", 200L));
        assertEquals(PowerMastery.BEGINNER, original.earnedMastery());
        var advanced = original.observeMastery(41);
        assertEquals(PowerMastery.ADVANCED, advanced.earnedMastery());
        assertSame(advanced, advanced.observeMastery(1));
        assertEquals(original.readyAt(), advanced.readyAt());
        assertEquals(original.globalReadyAt(), advanced.globalReadyAt());
        assertEquals(original.familyId(), advanced.familyId());
        assertEquals(PowerMastery.TRANSCENDENT, advanced.observeMastery(100).earnedMastery());
    }

    @Test void successfulCastingNeverErasesTheNativeMasteryCheckpoint() {
        var mastered = new NativePowerState(ID, "sans", 0, Map.of()).observeMastery(81);
        assertEquals(PowerMastery.MASTER, mastered.afterCast("gaster_blaster", 100, 160, 20).earnedMastery());
        assertThrows(NullPointerException.class, () -> new NativePowerState(ID, "sans", 0, Map.of(), null));
    }

    @Test void castCommitsIndependentAbilityAndSharedDeadlines() {
        var initial = new NativePowerState(ID, "sans", 0, Map.of());
        var cast = initial.afterCast("gaster_blaster", 100, 160, 20);
        assertEquals(0, initial.readyAt().size());
        assertEquals(120, cast.globalReadyAt());
        assertFalse(cast.ready("bone_barrage", 119));
        assertTrue(cast.ready("bone_barrage", 120));
        assertFalse(cast.ready("gaster_blaster", 259));
        assertTrue(cast.ready("gaster_blaster", 260));
        assertThrows(IllegalArgumentException.class, () -> cast.afterCast("gaster_blaster", 200, 160, 20));
    }

    @Test void restoredIdentityRetainsCooldownAndRejectsTimeRollback() {
        var original = new NativePowerState(ID, "lightning", 80, Map.of("arc_lightning", 200L));
        var restored = new NativePowerState(original.hunterId(), original.familyId(),
                original.globalReadyAt(), original.readyAt());
        assertEquals(original, restored);
        assertFalse(restored.ready("arc_lightning", -1));
        assertFalse(restored.ready("arc_lightning", 100));
        assertEquals(ID, restored.afterCast("arc_lightning", 200, 100, 20).hunterId());
    }

    @Test void mutationOfInputOrReturnedDeadlineMapCannotResetCooldowns() {
        var supplied = new HashMap<String, Long>();
        supplied.put("gaster_blaster", 300L);
        var state = new NativePowerState(ID, "sans", 100, supplied);
        supplied.clear();
        assertFalse(state.ready("gaster_blaster", 200));
        assertThrows(UnsupportedOperationException.class, () -> state.readyAt().clear());
    }

    @Test void expiredEntriesArePrunedAndOutstandingEntryBudgetFailsClosed() {
        var full = new HashMap<String, Long>();
        for (int i = 0; i < NativePowerState.MAX_COOLDOWNS; i++) full.put("ability_" + i, 1000L);
        var state = new NativePowerState(ID, "sans", 0, full);
        assertFalse(state.ready("new_ability", 100));
        assertThrows(IllegalArgumentException.class, () -> state.afterCast("new_ability", 100, 20, 20));
        var pruned = state.afterCast("new_ability", 1000, 20, 20);
        assertEquals(Map.of("new_ability", 1020L), pruned.readyAt());
    }

    @Test void malformedIdentifiersAndNegativeDeadlinesCannotBecomeSavedState() {
        for (String family : new String[]{"", "../sans", "Sans", "a".repeat(81)}) {
            assertThrows(IllegalArgumentException.class, () -> new NativePowerState(ID, family, 0, Map.of()));
        }
        assertThrows(IllegalArgumentException.class, () -> new NativePowerState(ID, "sans", -1, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new NativePowerState(ID, "sans", 0, Map.of("bone_barrage", -1L)));
        assertThrows(IllegalArgumentException.class, () -> new NativePowerState(ID, "sans", 0, Map.of("invalid/id", 1L)));
        // A disabled catalog family keeps its original identifier instead of rerolling.
        assertEquals("future_family", new NativePowerState(ID, "future_family", 0, Map.of()).familyId());
        assertEquals("a".repeat(80), new NativePowerState(ID, "a".repeat(80), 0, Map.of()).familyId());
    }

    @Test void deadlinesSaturateWithoutWrappingIntoAnImmediatelyReadyCast() {
        var state = new NativePowerState(ID, "sans", 0, Map.of());
        var exhausted = state.afterCast("gaster_blaster", Long.MAX_VALUE - 1, 160, 20);
        assertEquals(Long.MAX_VALUE, exhausted.globalReadyAt());
        assertEquals(Long.MAX_VALUE, exhausted.readyAt().get("gaster_blaster"));
        assertFalse(exhausted.ready("gaster_blaster", Long.MAX_VALUE - 1));
        assertFalse(exhausted.ready("gaster_blaster", Long.MAX_VALUE));
    }
}
