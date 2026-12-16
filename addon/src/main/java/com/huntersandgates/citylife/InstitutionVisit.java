package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import java.util.UUID;

/** A local visit identifies a site. The scoped portal still authorizes each action.
 * Property identity deliberately changes on codec reload, even for an unchanged address. */
public final class InstitutionVisit {
    private final UUID actor;
    private final CityLifeState.Property property;
    private final long version;

    private InstitutionVisit(UUID actor, CityLifeState.Property property) {
        this.actor = actor;
        this.property = property;
        this.version = property.version();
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
                || !property.mayEnter(actor, cycle)
                || state.repairs().stream().anyMatch(job -> id.equals(job.facility()) && !job.complete()))
            return null;
        return new InstitutionVisit(actor, property);
    }

    public boolean continues(InstitutionVisit previous) {
        return previous != null && property == previous.property
                && version == previous.version && actor.equals(previous.actor);
    }
}
