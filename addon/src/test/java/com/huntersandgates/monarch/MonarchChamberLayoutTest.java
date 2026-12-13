package com.huntersandgates.monarch;

import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import java.util.*;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonarchChamberLayoutTest {
    private static final List<BlockPos> ORIGINAL = List.of(
            new BlockPos(8,81,17), new BlockPos(16,81,17), new BlockPos(24,81,17),
            new BlockPos(8,81,25), new BlockPos(16,81,25), new BlockPos(24,81,25));

    @Test void everyOriginalSlotAndTheHistoricalReadinessPointAreRequired() {
        for (int i=0;i<6;i++) assertEquals(ORIGINAL.get(i),MonarchChamberLayout.guardian(i));
        Map.of(Kind.PARTIAL,3,Kind.COMPLETE,5,Kind.DIVINE,6).forEach((stage,count)->{
            var expected = new HashSet<>(ORIGINAL.subList(0,count));
            expected.add(ORIGINAL.get(4));
            var seen = new HashSet<BlockPos>();
            assertTrue(MonarchChamberLayout.firstInactive(stage,seen::add).isEmpty());
            assertEquals(expected,seen);
            for (var inactive : expected)
                assertEquals(Optional.of(inactive),MonarchChamberLayout.firstInactive(stage,p->!inactive.equals(p)));
        });
    }

    @Test void neitherHalfOfTheRoomCanStandInForTheOther() {
        // The original readiness position is east. The first guardian is west.
        for (Kind stage : List.of(Kind.PARTIAL,Kind.COMPLETE,Kind.DIVINE)) {
            assertEquals(Optional.of(ORIGINAL.get(0)),MonarchChamberLayout.firstInactive(stage,p->p.getX()>=16));
            assertEquals(Optional.of(ORIGINAL.get(4)),MonarchChamberLayout.firstInactive(stage,p->p.getX()<16));
            assertTrue(MonarchChamberLayout.firstInactive(stage,p->true).isEmpty());
            assertTrue(MonarchChamberLayout.firstInactive(stage,p->false).isPresent());
        }
    }

    @Test void handoffIsTemporaryAndOnlyForReturnedIntermediateVictories() {
        long lifetime=MonarchChamberLayout.BETWEEN_STAGES.timeout();
        assertTrue(lifetime>373 && lifetime<=400,"Cover observed cooldowns within twenty seconds at 20 TPS");
        for (var stage:Kind.values()) {
            assertFalse(MonarchChamberLayout.keepLoaded(stage,false));
            assertEquals(stage==Kind.PARTIAL||stage==Kind.COMPLETE,MonarchChamberLayout.keepLoaded(stage,true));
        }
    }

    @Test void noncombatAndOffGridRequestsDoNotPass() {
        assertThrows(IllegalArgumentException.class,()->MonarchChamberLayout.firstInactive(Kind.ATTUNEMENT,p->true));
        assertThrows(IllegalArgumentException.class,()->MonarchChamberLayout.firstInactive(Kind.DISCOVERY,p->true));
        assertThrows(IllegalArgumentException.class,()->MonarchChamberLayout.guardian(-1));
        assertThrows(IllegalArgumentException.class,()->MonarchChamberLayout.guardian(6));
    }
}
