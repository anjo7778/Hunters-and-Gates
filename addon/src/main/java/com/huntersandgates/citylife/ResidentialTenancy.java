package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.OwnerKind;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only evidence of a destination right for one whole household, after settlement.
 * No payment, move, guest grant, reservation or release of the previous home.
 * Recheck against the same living state and cycle immediately before the society owner
 * commits the household, members, access changes and previous deed together.
 */
public record ResidentialTenancy(String infrastructure, UUID household, List<UUID> members,
                                 String from, long fromVersion, String to, long toVersion,
                                 int country, int city, UUID holder, long exclusiveExpiry) {
    public ResidentialTenancy {
        members = List.copyOf(members);
    }

    public static Optional<ResidentialTenancy> confirm(CityLifeState state, ImportedPremises district,
            ImportedPremises.Survey survey, UUID householdId, String destination, long cycle) {
        if (state == null || district == null || destination == null || cycle < 0) return Optional.empty();
        var family = state.households.get(householdId);
        var site = district.sites().get(destination);
        if (family == null || site == null || family.home().equals(destination)
                || !CityLifeState.RESIDENTIAL.contains(site.kind().name())
                || !district.ready(state,destination,survey)) return Optional.empty();
        var room = survey.room(site);
        var old = state.property(family.home());
        var next = state.property(destination);
        if (room == null || !room.fits(site) || old == null || !CityLifeState.RESIDENTIAL.contains(old.kind())
                || old.version() == Long.MAX_VALUE || next.version() == Long.MAX_VALUE
                || state.households.values().stream().anyMatch(h -> h.home().equals(destination)))
            return Optional.empty();
        UUID holder;
        long until;
        if (next.owner().kind() == OwnerKind.CIVILIAN && !next.listed() && next.renter() == null) {
            holder = next.owner().id();
            until = -1;
        } else if (next.owner().kind() == OwnerKind.PUBLIC && next.renter() != null
                && cycle < next.rentalUntil() && family.members().size() == 1 && next.guests().isEmpty()) {
            // Current deeds have one renter. Never substitute permanent guests for expiring co-tenants.
            holder = next.renter();
            until = next.rentalUntil();
        } else return Optional.empty();
        if (!family.members().contains(holder)) return Optional.empty();
        for (UUID member : family.members()) {
            var person = state.civilian(member);
            if (person == null || !family.id().equals(person.household()) || !family.home().equals(person.home())
                    || person.city() != old.city() || person.country() != old.country()
                    || !next.mayEnter(member,cycle)) return Optional.empty();
        }
        return Optional.of(new ResidentialTenancy(state.infrastructureFingerprint(),family.id(),family.members(),
                old.id(),old.version(),next.id(),next.version(),next.country(),next.city(),holder,until));
    }

    public boolean current(CityLifeState state, ImportedPremises district, ImportedPremises.Survey survey, long cycle) {
        return confirm(state,district,survey,household,to,cycle).filter(this::equals).isPresent();
    }
}
