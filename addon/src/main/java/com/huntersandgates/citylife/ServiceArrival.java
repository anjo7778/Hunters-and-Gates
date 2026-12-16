package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Survey;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/** Check one server-selected site. No search, placement, treatment or payment.
 * The caller supplies the player's actual home id and a live safety check. */
public enum ServiceArrival {
    HOSPITAL, HOME;

    Optional<Position> candidate(ImportedPremises district, Survey survey, CityLifeState state,
                                 String id, UUID player, long cycle, Predicate<Position> safeNow) {
        var site = id == null ? null : district.sites().get(id);
        if (site == null || state == null || player == null || cycle < 0 || safeNow == null
                || survey == null || !survey.accepts(district)) return Optional.empty();
        var feet = site.destination();
        if (this == HOSPITAL) {
            if (site.kind() != FacilityKind.HOSPITAL) return Optional.empty();
            var counter = survey.counter(site);
            var deed = state.property(id);
            if (counter == null || !ImportedRoom.adjacent(feet,counter) || deed == null || deed.locked())
                return Optional.empty();
        } else {
            if (!CityLifeState.RESIDENTIAL.contains(site.kind().name())) return Optional.empty();
            var room = survey.room(site);
            if (room == null || !room.interior(feet)) return Optional.empty();
        }
        // atService checks the reviewed floor beside the desk or bed, the entire
        // loaded approach, local closure and current deed rights at this cycle.
        if (!district.atService(state,id,survey,feet,player,cycle) || !safeNow.test(feet))
            return Optional.empty();
        return Optional.of(feet);
    }
}
