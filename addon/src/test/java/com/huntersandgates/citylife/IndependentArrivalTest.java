package com.huntersandgates.citylife;

import java.util.UUID;
import static com.huntersandgates.citylife.CityLifeState.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class IndependentArrivalTest {
    private final UUID hunter = new UUID(1,2), group = new UUID(3,4), other = new UUID(5,6);
    private HunterJourney journey(JourneyKind kind, JourneyStage stage) {
        var j = new HunterJourney(hunter,group,kind,"a","b",new Position(1,80,2),10);
        j.stage=stage;
        return j;
    }

    @Test void onlyTheMatchingCompletedLastMileConfirmsCityArrival() {
        for (var kind : JourneyKind.values()) for (var stage : JourneyStage.values()) {
            var j=journey(kind,stage);
            boolean success=stage==JourneyStage.ARRIVED && kind==JourneyKind.INDEPENDENT_GATE;
            assertEquals(success,IndependentArrival.confirmed(true,hunter,group,j));
            assertFalse(IndependentArrival.confirmed(true,hunter,other,j));
            assertFalse(IndependentArrival.confirmed(true,other,group,j));
        }
        assertFalse(IndependentArrival.confirmed(true,hunter,group,null));
    }

    @Test void missingPlanCannotConvertCurrentCancellationOrPendingTransitIntoArrival() {
        assertTrue(IndependentArrival.confirmed(false,hunter,group,null));
        var j=journey(JourneyKind.INDEPENDENT_GATE,JourneyStage.WAITING);
        assertFalse(IndependentArrival.confirmed(false,hunter,group,j));
        assertFalse(IndependentArrival.confirmed(false,hunter,other,j));
        j.stage=JourneyStage.CANCELLED;
        assertFalse(IndependentArrival.confirmed(false,hunter,group,j));
        assertTrue(IndependentArrival.confirmed(false,hunter,other,j));
        assertFalse(IndependentArrival.confirmed(false,hunter,null,j));
    }
}
