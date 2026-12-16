package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Survey;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;

/** Additional veto for a server-resolved, non-overlapping hotel room. No keys or cached grants. */
public final class HotelStay {
    private HotelStay() {}

    /** OUTSIDE is neutral. EXIT_ONLY permits one outward step, never interaction or entry. */
    public enum Movement { OUTSIDE, ALLOW, EXIT_ONLY, DENY }

    /** Check only when granting a new stay. An occupant or an open door must never
     * block the existing guest's exit. The rent handler still owns price and expiry. */
    static boolean vacant(ImportedPremises district, Survey survey, CityLifeState state, String id,
                          BiPredicate<String,CityLifeState> roomClear) {
        var site = id == null ? null : district.sites().get(id);
        if (site == null || site.kind() != FacilityKind.HOTEL || roomClear == null
                || !district.ready(state,id,survey) || survey.room(site) == null) return false;
        // Match the registered hotel business, without requiring an employee on duty.
        // An inconsistent employer must not sell a new night or revoke a paid guest's access.
        var hotel = state.business(id);
        return hotel != null && id.equals(hotel.facility()) && hotel.country() == state.property(id).country()
                && hotel.job() == CityLifeState.Job.CLERK && roomClear.test(id,state);
    }

    /** Shared renter check. Callers also verify the installed hotel and live approach. */
    static boolean active(CityLifeState state, String id, UUID actor, long cycle) {
        var deed = state.property(id);
        return deed != null && actor.equals(deed.renter()) && cycle < deed.rentalUntil() && deed.mayEnter(actor,cycle);
    }

    static Movement movement(ImportedPremises district, Survey survey, CityLifeState state, String id,
                             UUID actor, long cycle, Position from, Position to) {
        var site = id == null ? null : district.sites().get(id);
        if (site == null || site.kind() != FacilityKind.HOTEL || actor == null || cycle < 0
                || from == null || to == null || !survey.accepts(district)) return Movement.DENY;
        var room = survey.room(site);
        if (room == null) return Movement.DENY;
        if (!room.protects(from) && !room.protects(to)) return Movement.OUTSIDE;
        if (!district.ready(state,id,survey)) return Movement.DENY;
        return crossing(site,room,from,to,active(state,id,actor,cycle));
    }

    /** Shared room geometry. Each caller establishes its own current deed rights
     * and physical safety. Loss of access restricts motion to the way out. */
    static Movement crossing(ImportedPremises.Site site, ImportedRoom room, Position from,
                             Position to, boolean authorized) {
        boolean vertical = from.x() == to.x() && from.z() == to.z() && Math.abs(from.y()-to.y()) == 1;
        if (!vertical && !ImportedRoom.adjacent(from,to)) return Movement.DENY;

        var route = site.route();
        var door = room.door();
        int threshold = route.indexOf(door);
        var hall = route.get(threshold-1);
        var inside = route.get(threshold+1);
        if (from.equals(door) || to.equals(door)) {
            if (vertical) return Movement.DENY;
            if (from.equals(door) && to.equals(hall) || from.equals(inside) && to.equals(door))
                return authorized ? Movement.ALLOW : Movement.EXIT_ONLY;
            if (authorized && (from.equals(hall) && to.equals(door) || from.equals(door) && to.equals(inside)))
                return Movement.ALLOW;
            return Movement.DENY;
        }
        if (!room.interior(from) || !room.interior(to)) return Movement.DENY;
        if (authorized) return Movement.ALLOW;
        // Expiry mid-jump must still allow a landing inside this room.
        if (vertical) return to.y() < from.y() ? Movement.EXIT_ONLY : Movement.DENY;

        // Regain the reviewed path from a side cell, then follow it in reverse.
        // A blocked path needs native safe recovery, never a grant through a wall.
        int i = route.indexOf(from);
        boolean outward = i < 0
                ? distance(route,threshold+1,to) < distance(route,threshold+1,from)
                : i > threshold+1 && to.equals(route.get(i-1));
        return outward ? Movement.EXIT_ONLY : Movement.DENY;
    }

    private static int distance(List<Position> route, int start, Position p) {
        int nearest = Integer.MAX_VALUE;
        for (int i=start; i<route.size(); i++) {
            var cell = route.get(i);
            nearest = Math.min(nearest,Math.abs(cell.x()-p.x()) + Math.abs(cell.y()-p.y()) + Math.abs(cell.z()-p.z()));
        }
        return nearest;
    }

    /** The inventory owner must supply the stored owner and deed version for every component.
     * Unknown ownership, a previous stay or an expired menu cannot authorize access. */
    static boolean storage(ImportedPremises district, Survey survey, CityLifeState state, String id,
                           UUID actor, long cycle, Position feet, Position target, UUID owner, long version) {
        var site = id == null ? null : district.sites().get(id);
        if (site == null || site.kind() != FacilityKind.HOTEL || actor == null || !actor.equals(owner)
                || cycle < 0 || feet == null || target == null || !survey.accepts(district)) return false;
        var room = survey.room(site);
        return room != null && room.interior(feet) && room.interior(target)
                && district.ready(state,id,survey) && state.property(id).version() == version
                && active(state,id,actor,cycle);
    }
}
