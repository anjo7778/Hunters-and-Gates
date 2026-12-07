package com.huntersandgates.society;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeShadowArmyTest {
    private static final UUID OWNER = new UUID(1, 1), GENERAL = new UUID(2, 1), SECOND = new UUID(2, 2);
    private static final List<NativeMonarchState.Retainer> OWNED = List.of(retainer(GENERAL), retainer(SECOND));

    @Test void usefulServiceEarnsGeneralCommandAndAnActuallyLargerFiniteLegion() {
        var army = NativeShadowArmy.EMPTY;
        for (int encounter = 0; encounter < 6; encounter++) {
            army = encounter(army, encounter, 4);
            if (encounter == 1) {
                assertNull(army.general()); assertFalse(army.commandLearned()); assertEquals(3, army.activeLimit());
            }
            if (encounter == 2) {
                assertEquals(GENERAL, army.general()); assertTrue(army.commandLearned()); assertFalse(army.legionLearned());
                assertEquals(32, army.rosterCapacity()); assertEquals(4, army.activeLimit());
            }
        }
        assertTrue(army.legionLearned()); assertEquals(128, army.rosterCapacity()); assertEquals(6, army.activeLimit());
        assertEquals(NativeShadowArmy.Doctrine.SCREEN, army.doctrine());
        assertEquals(24, army.battles().size()); assertEquals(6, army.encounters());
        assertSame(army, army.observe(GENERAL, new UUID(3, 200), new UUID(4, 200), 90_000, OWNED));
    }

    @Test void oneTargetCannotAwardEachBodyOrRestartAnEncounterDuringContinuingCombat() {
        var target = new UUID(3, 1); var cast = new UUID(4, 1);
        var army = NativeShadowArmy.EMPTY.observe(GENERAL, target, cast, 100, OWNED);
        army = army.observe(SECOND, target, cast, 100, OWNED);
        army = army.observe(GENERAL, target, cast, 700, OWNED);
        assertEquals(1, army.battles().size()); assertEquals(1, army.encounters()); assertEquals(0, army.service(SECOND));
        var repeated = army.observe(GENERAL, target, new UUID(4, 2), 1301, OWNED);
        assertEquals(2, repeated.battles().size()); assertEquals(2, repeated.encounters());
        assertSame(repeated, repeated.observe(GENERAL, new UUID(3, 2), cast, 1300, OWNED));
        assertFalse(repeated.commandLearned());
    }

    @Test void fullEarlyEncounterDoesNotPermanentlyBlockLaterGenuineDevelopment() {
        var army = encounter(NativeShadowArmy.EMPTY, 0, 24);
        army = army.observe(SECOND, new UUID(3, 1000), new UUID(4, 1), army.lastActivity() + 1, OWNED);
        assertEquals(24, army.battles().size()); assertEquals(24, army.encounterTargets().size());
        assertFalse(army.commandLearned()); assertNull(army.general());
        for (int encounter = 1; encounter <= 6; encounter++) army = encounter(army, encounter, 4);
        assertTrue(army.legionLearned()); assertEquals(24, army.battles().size());
    }

    @Test void recoveryIsRecordSpecificSurvivesExpiryAndCannotWrapOrRefund() {
        var army = encounter(encounter(encounter(NativeShadowArmy.EMPTY, 0, 4), 1, 4), 2, 4);
        var defeated = army.defeated(GENERAL, 10_000).defeated(SECOND, 10_000);
        assertTrue(defeated.recovering(GENERAL, 10_299)); assertFalse(defeated.recovering(GENERAL, 10_300));
        assertTrue(defeated.recovering(SECOND, 10_599)); assertFalse(defeated.recovering(SECOND, 10_600));
        assertEquals(army.battles(), defeated.battles()); assertTrue(defeated.commandLearned());
        var extended = defeated.defeated(GENERAL, 9_999);
        assertTrue(extended.recovering(GENERAL, 10_299));
        var saturated = defeated.defeated(SECOND, Long.MAX_VALUE - 1);
        assertTrue(saturated.recovering(SECOND, Long.MAX_VALUE - 1));
        assertEquals(Long.MAX_VALUE, saturated.recovery().stream().filter(r -> r.retainer().equals(SECOND)).findFirst().orElseThrow().until());
    }

    @Test void armyAndCareerChangesPreserveTheSameOwnedCharacterWithoutGrantingRecords() {
        var state = NativeMonarchState.candidate(OWNER, "shadow", 0, 0, 0).withRetainer(retainer(GENERAL))
                .withRetainer(retainer(SECOND)).observe(12, 6, 5).ascend();
        var army = NativeShadowArmy.EMPTY;
        for (int encounter = 0; encounter < 6; encounter++) army = encounter(army, encounter, 4);
        state = state.withArmy(army).checkpoint(100, 50, 40);
        assertEquals(2, state.retainers().size()); assertEquals(army, state.army());
        for (int i = 3; i <= 128; i++) state = state.withRetainer(retainer(new UUID(2, i)));
        assertEquals(128, state.retainers().size());
        assertSame(state, state.withRetainer(retainer(new UUID(2, 129))));
        assertEquals(OWNER, state.hunterId()); assertEquals(100, state.trainingCheckpoint());
        var foreign = NativeShadowArmy.EMPTY.defeated(new UUID(9, 9), 100);
        var completed = state;
        assertThrows(IllegalArgumentException.class, () -> completed.withArmy(foreign));
        assertThrows(IllegalStateException.class, () -> NativeMonarchState.candidate(OWNER, "shadow", 0, 0, 0).withArmy(armyForTest()));
    }

    @Test void tacticalOrdersRespectNativeTargetAndHealthAndNeverTurnUnlearnedSquadsIntoCommanders() {
        assertEquals(NativeShadowOrders.Order.STANDARD, order(false, NativeShadowArmy.Doctrine.FOCUS, 1, 1, true));
        assertEquals(NativeShadowOrders.Order.FOCUS, order(true, NativeShadowArmy.Doctrine.FOCUS, 100, 100, true));
        assertEquals(NativeShadowOrders.Order.GUARD, order(true, NativeShadowArmy.Doctrine.SCREEN, 70, 100, true));
        assertEquals(NativeShadowOrders.Order.GUARD, order(true, NativeShadowArmy.Doctrine.FOCUS, 50, 100, true));
        assertEquals(NativeShadowOrders.Order.GUARD, order(true, NativeShadowArmy.Doctrine.FOCUS, 100, 100, false));
        assertEquals(NativeShadowOrders.Order.RECALL, order(true, NativeShadowArmy.Doctrine.FOCUS, 25, 100, true));
        assertEquals(NativeShadowOrders.Order.RECALL, order(true, NativeShadowArmy.Doctrine.FOCUS, 100, 25, true));
        assertEquals(NativeShadowOrders.Order.RECALL, order(true, NativeShadowArmy.Doctrine.FOCUS, Double.NaN, 100, true));
    }

    @Test void impossibleOrUnboundedServiceRecordsFailClosed() {
        assertThrows(IllegalArgumentException.class, () -> new NativeShadowArmy.Battle(GENERAL, GENERAL, new UUID(4, 1), 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new NativeShadowArmy(false, true, GENERAL, NativeShadowArmy.Doctrine.FOCUS,
                0, -1, List.of(), List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new NativeShadowArmy(true, false, null, NativeShadowArmy.Doctrine.FOCUS,
                0, -1, List.of(), List.of(), List.of()));
        var battle = new NativeShadowArmy.Battle(GENERAL, new UUID(3, 1), new UUID(4, 1), 100, 100);
        assertThrows(IllegalArgumentException.class, () -> new NativeShadowArmy(false, false, null, NativeShadowArmy.Doctrine.FOCUS,
                100, 100, List.of(battle, battle), List.of(battle.target()), List.of()));
    }

    private static NativeShadowArmy encounter(NativeShadowArmy previous, int id, int targets) {
        long start = previous.lastActivity() < 0 ? 100 : previous.lastActivity() + NativeShadowArmy.ENCOUNTER_BREAK + 1;
        var result = previous;
        for (int target = 0; target < targets; target++)
            result = result.observe(GENERAL, new UUID(3, id * 100L + target + 1), new UUID(4, id + 1), start + target * 20L, OWNED);
        return result;
    }
    private static NativeMonarchState.Retainer retainer(UUID id) {
        return new NativeMonarchState.Retainer(id, "minecraft:husk", "Shadow Guard " + id.getLeastSignificantBits(), NativeMonarchState.RetainerKind.GUARD, 10);
    }
    private static NativeShadowArmy armyForTest() { return encounter(NativeShadowArmy.EMPTY, 0, 4); }
    private static NativeShadowOrders.Order order(boolean learned, NativeShadowArmy.Doctrine doctrine, double owner, double body, boolean target) {
        return NativeShadowOrders.choose(learned, doctrine, owner, 100, body, 100, target);
    }
}
