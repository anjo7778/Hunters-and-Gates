package com.huntersandgates.city.ui;

import com.huntersandgates.citylife.CityLifeState.Position;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Road GPS ends at a forecourt. Only the same current public desk can identify the door. */
final class OfficeRoadArrival<D> {
    record Hint(String message, boolean waitForExit) {}
    private final String office, infrastructure;
    private final boolean reserved;
    private final WeakReference<D> expected;
    private int prompts;

    OfficeRoadArrival(String office,String infrastructure,ImportedDeskVisits<?,D,?> visits) {
        this.office=office;
        this.infrastructure=infrastructure;
        reserved=visits!=null && visits.reserved(office);
        expected=new WeakReference<>(reserved ? visits.directions(office,Optional::of).orElse(null) : null);
    }

    boolean waiting() { return prompts>0; }

    Hint atRoad(String address, String current, ImportedDeskVisits<?,D,?> visits,
                boolean passenger, Function<D,Optional<List<Position>>> approach) {
        boolean held=visits!=null && visits.reserved(office);
        if (!reserved && !held) return new Hint("Arrived · "+address,false);
        var unavailable=new Hint("Road reached · Office directions unavailable",false);
        D desk=expected.get();
        if (!held || desk==null || !infrastructure.equals(current) || !visits.active(office,desk))
            return unavailable;
        // One poll per second, only while still at the road endpoint. Never dismount a rider.
        if (passenger) return ++prompts<=30
                ? new Hint("Road reached · Park and step out for door directions",true)
                : new Hint("Road reached · Door directions expired",false);
        var publicPath=visits.directions(office,approach);
        if (publicPath.isEmpty() || publicPath.get().isEmpty()) return unavailable;
        var door=publicPath.get().getLast();
        return new Hint("Public entrance · "+door.x()+", "+door.y()+", "+door.z()+" · "+address,false);
    }
}
