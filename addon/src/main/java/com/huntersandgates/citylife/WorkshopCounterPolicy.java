package com.huntersandgates.citylife;

import com.huntersandgates.equipment.EquipmentPriceRules.Kind;
import java.util.List;
import java.util.UUID;

/** Checks persistent workshop records without assigning staff, opening a property or changing stock. */
final class WorkshopCounterPolicy {
    private WorkshopCounterPolicy() {}

    static boolean available(CityLifeState city, String fingerprint, String id, int country, int district) {
        if (!fingerprint.equals(city.infrastructureFingerprint()) || !city.sharedNativeWorkshop(id)) return false;
        var property = city.property(id);
        var business = city.business(id);
        // A matching employee and employer in saved data alone cannot establish the workshop role.
        return business.job() == CityLifeState.Job.ENGINEER && id.equals(business.facility())
                && property.country() == country && property.city() == district
                && city.repairs().stream().noneMatch(job -> id.equals(job.facility()) && !job.complete());
    }

    // Only a new view can select another employee. Recheck duty and presence for each candidate.
    static List<UUID> candidates(CityLifeState.Business business, UUID quoted) {
        if (quoted == null) return business.employees().stream().sorted().toList();
        return business.employees.contains(quoted) ? List.of(quoted) : List.of();
    }

    static boolean currentQuote(long issued, long now) {
        return issued >= 0 && now >= issued && now - issued < 1200;
    }

    static boolean onDuty(CityLifeState city, String id, UUID employee) {
        var business = city.business(id);
        var person = city.civilian(employee);
        return business != null && business.employees.contains(employee) && person != null && employee.equals(person.id())
                && person.job() == business.job() && person.country() == business.country()
                && person.health() > 0 && person.routine() == CityLifeState.Routine.WORKING
                && person.trip() == null && id.equals(person.workplace()) && id.equals(person.location());
    }

    static boolean finishedGear(Kind kind) {
        return switch (kind) {
            case WEAPON, ARMOR, ARTIFACT -> true;
            default -> false;
        };
    }
}
