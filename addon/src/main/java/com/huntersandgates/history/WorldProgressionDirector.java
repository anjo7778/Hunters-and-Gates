package com.huntersandgates.history;

import com.huntersandgates.country.CountryState;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.society.raid.EmergencyResponderPolicy.Candidate;
import com.huntersandgates.society.raid.EmergencyResponderPolicy.Readiness;
import com.huntersandgates.society.civic.CivicState;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** Regional eligibility for existing Society events. Owns no clock, roster, or award state. */
public final class WorldProgressionDirector {
    private WorldProgressionDirector() {}

    /** Advice for a new, optional overworld incident only. Never filters a real escape or response. */
    public enum ThreatAdvice { DEFER, REASSESS, CONSIDER }
    public enum SiteReview { UNKNOWN, PROTECTED_START, UNAVAILABLE, ELIGIBLE }
    public record Proposal(UUID incident, MonsterDisasters.BlockAnchor anchor, int threat) {}

    /**
     * Server observations for one exact proposal. Site review includes the native era policy,
     * starter bounds, affected districts, recovery and player choices. Both slot counts are
     * remaining capacity for this proposal after active and pending commitments.
     */
    public record ThreatReview(Proposal proposal, long seed, long cycle, WorldChronicle.Era era,
                               SiteReview site, Candidate responder, int regionalSlots, int worldSlots) {}

    /**
     * Re-read from the current world before reservation. A changed assessment requires a new
     * decision, never an automatic upgrade. CONSIDER still requires native selection, rarity,
     * placement and an atomic capacity check. No reservation or reusable permission is issued.
     */
    public static ThreatAdvice reviewOptionalThreat(ChronicleStorage.Snapshot snapshot, CountryState countries,
            MonsterSocietyState monsters, long nativeCycle, ThreatReview proposed,
            Function<Proposal, ThreatReview> current) {
        if (snapshot == null || snapshot.status() != ChronicleStorage.Status.CONFIGURED
                || countries == null || monsters == null || proposed == null || current == null)
            return ThreatAdvice.REASSESS;
        var history = snapshot.chronicle();
        var request = proposed.proposal();
        if (request == null || request.incident() == null || request.anchor() == null
                || request.threat() < 1 || request.threat() > 9
                || proposed.seed() != history.seed() || countries.seed() != history.seed()
                || monsters.seed() != history.seed() || nativeCycle < history.startCycle()
                || proposed.cycle() != nativeCycle) return ThreatAdvice.REASSESS;
        var anchor = request.anchor();
        int country = countries.countryAt(anchor.x(), anchor.z());
        if (country < 0) return ThreatAdvice.REASSESS;
        UUID region = CivicChronicleSource.countryRegion(history.seed(), country);
        if (!history.containsRegion(region) || history.recognizedEra(region, nativeCycle) != proposed.era())
            return ThreatAdvice.REASSESS;

        var ledger = monsters.disasters();
        if (ledger.incident(request.incident()).isPresent()) return ThreatAdvice.DEFER;
        // The warning list omits recovery. Check the owner's exact witnessed site, without
        // treating its warning radius as a starter boundary or comparing two different clocks.
        for (var prior : ledger.incidents()) {
            if (!prior.detected() || !anchor.equals(prior.anchor())) continue;
            if (ledger.reportedPhase(prior.id()) != MonsterDisasters.Phase.RESOLVED
                    || !prior.nativeResolved() || !ledger.canResolve(monsters, prior.id()))
                return ThreatAdvice.DEFER;
            if (!MonsterChronicleSource.consistentResolution(history, prior, region, nativeCycle))
                return ThreatAdvice.REASSESS;
        }

        var live = current.apply(request);
        if (live == null || !request.equals(live.proposal()) || live.seed() != history.seed()
                || live.cycle() != nativeCycle || live.era() != proposed.era()) return ThreatAdvice.REASSESS;
        if (live.site() == SiteReview.PROTECTED_START || live.site() == SiteReview.UNAVAILABLE
                || live.regionalSlots() == 0 || live.worldSlots() == 0) return ThreatAdvice.DEFER;
        if (!live.equals(proposed) || live.site() != SiteReview.ELIGIBLE || live.responder() == null
                || live.responder().readiness() == Readiness.UNKNOWN
                || live.regionalSlots() < 0 || live.worldSlots() < 0) return ThreatAdvice.REASSESS;
        if (live.responder().readiness() != Readiness.READY) return ThreatAdvice.DEFER;
        return MonsterChronicleSource.retainedIncident(history, request.incident())
                ? ThreatAdvice.REASSESS : ThreatAdvice.CONSIDER;
    }

    /** Exactly one review path. A quarantined archive cannot stand in for a world
     * that has never enabled history. Current source data cannot award a prior day. */
    public static boolean reviewCouncil(ChronicleStorage.Snapshot snapshot, CountryState countries,
            CivicState civic, int country, Set<UUID> eligible, Set<UUID> present, long nativeCycle) {
        return reviewCouncil(snapshot, countries, civic, country, eligible, present, nativeCycle, Map.of());
    }

    /** One joint review. Supply the exact current civic rows only for server-verified player nominees.
     * NPC eligibility and council presence never substitute for player verification. */
    public static boolean reviewCouncil(ChronicleStorage.Snapshot snapshot, CountryState countries,
            CivicState civic, int country, Set<UUID> eligible, Set<UUID> present, long nativeCycle,
            Map<UUID, CivicState.Registration> verifiedPlayers) {
        if (snapshot == null || civic == null || nativeCycle < 0 || nativeCycle != civic.workCycle()
                || countries == null || eligible == null || present == null || verifiedPlayers == null) return false;
        return switch (snapshot.status()) {
            case QUARANTINED -> false;
            case ABSENT -> civic.recognizeNationalService(countries, country, eligible, present, nativeCycle, verifiedPlayers);
            case CONFIGURED -> reviewNationalService(snapshot.chronicle(), countries, civic,
                    country, eligible, present, nativeCycle, verifiedPlayers);
        };
    }

    /**
     * For the existing council review, after the native roster pass and before finishCycle().
     * Supply the server's current native candidates, available voters and committed simulation
     * cycle together. Live service totals cannot establish what a Hunter earned on a past day.
     */
    public static boolean reviewNationalService(WorldChronicle history, CountryState countries, CivicState civic,
                                                int country, Set<UUID> nativeEligible, Set<UUID> availableCouncil,
                                                long nativeCycle) {
        return reviewNationalService(history, countries, civic, country, nativeEligible, availableCouncil, nativeCycle, Map.of());
    }

    private static boolean reviewNationalService(WorldChronicle history, CountryState countries, CivicState civic,
            int country, Set<UUID> nativeEligible, Set<UUID> availableCouncil, long nativeCycle,
            Map<UUID, CivicState.Registration> verifiedPlayers) {
        if (history == null || countries == null || civic == null || nativeEligible == null || availableCouncil == null
                || country < 0 || country >= countries.config().countryCount() || history.seed() != countries.seed()
                || nativeCycle < history.startCycle() || nativeCycle != civic.workCycle()) return false;
        UUID region = CivicChronicleSource.countryRegion(countries.seed(), country);
        if (!history.containsRegion(region)) return false;

        // National recognition becomes possible with established institutions. The elected
        // council and verified service record still determine whether anyone is recognized.
        return switch (history.recognizedEra(region, nativeCycle)) {
            case FIRST_AWAKENING, DEVELOPING -> false;
            case ESTABLISHED, VETERAN -> civic.recognizeNationalService(
                    countries, country, nativeEligible, availableCouncil, nativeCycle, verifiedPlayers);
        };
    }
}
