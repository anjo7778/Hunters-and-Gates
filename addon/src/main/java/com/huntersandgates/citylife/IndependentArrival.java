package com.huntersandgates.citylife;

import java.util.UUID;
import static com.huntersandgates.citylife.CityLifeState.*;

/** Only a matching, completed last mile can satisfy a trip that used city transport. */
public final class IndependentArrival {
    private IndependentArrival() {}

    public static boolean confirmed(boolean city, UUID hunter, UUID group, HunterJourney journey) {
        if (hunter == null || group == null) return false;
        if (journey == null) return !city;
        if (!hunter.equals(journey.hunter())) return false;
        if (!group.equals(journey.operation())) return !city && journey.terminal();
        return journey.kind() == JourneyKind.INDEPENDENT_GATE && journey.stage() == JourneyStage.ARRIVED;
    }
}
