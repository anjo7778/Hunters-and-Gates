package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A local visit identifies a site. The scoped portal still authorizes each action.
 * Property identity deliberately changes on codec reload, even for an unchanged address. */
public final class InstitutionVisit {
    private final UUID actor;
    private final CityLifeState.Property property;
    private final long version;
    private final Set<UUID> officeInspections;

    private InstitutionVisit(UUID actor, CityLifeState.Property property, Set<UUID> officeInspections) {
        this.actor = actor;
        this.property = property;
        this.version = property.version();
        this.officeInspections = officeInspections;
    }

    public static boolean required(FacilityKind kind) {
        return kind == FacilityKind.AUCTION_HOUSE || kind == FacilityKind.ASSOCIATION || kind == FacilityKind.GUILD_HQ;
    }

    public static InstitutionVisit current(CityLifeState state, String fingerprint, String id,
                                           FacilityKind kind, int country, int city, UUID actor, long cycle) {
        if (!required(kind) || actor == null || cycle < 0 || state.infrastructureFingerprint().isEmpty()
                || !state.infrastructureFingerprint().equals(fingerprint)) return null;
        var property = state.property(id);
        if (property == null || !property.kind().equals(kind.name())
                || property.country() != country || property.city() != city || property.listed()
                || !property.mayEnter(actor, cycle)) return null;
        if (kind != FacilityKind.ASSOCIATION && kind != FacilityKind.GUILD_HQ)
            return state.hasPendingRepair(id) ? null : new InstitutionVisit(actor, property, Set.of());

        // A branch may close and reopen without changing the deed or receiving a request.
        // Remember only this office's inspection IDs, never the blocks or the whole ledger.
        var inspections = new HashSet<UUID>();
        if (property.lastAssociationRepair != null) inspections.add(property.lastAssociationRepair);
        for (var job : state.repairs.values()) {
            if (!id.equals(job.facility())) continue;
            if (!job.complete()) return null;
            inspections.add(job.id());
        }
        return new InstitutionVisit(actor, property, Set.copyOf(inspections));
    }

    public boolean continues(InstitutionVisit previous) {
        return previous != null && property == previous.property
                && version == previous.version && actor.equals(previous.actor)
                // Expiring old records is harmless. A new inspection requires a fresh form.
                && previous.officeInspections.containsAll(officeInspections);
    }
}
