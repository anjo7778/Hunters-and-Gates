package com.huntersandgates.society.raid;

import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.raid.GateRaidRoster.Hunter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/** One existing E Gate and a neighboring city identified by the route owner. No relocation or booking. */
public record RegionalERequest(UUID gate, int country, int city, int neighbor) {
    public RegionalERequest {
        Objects.requireNonNull(gate);
    }

    static CountryState.Citizen eligibleResident(CountryState region, CivicState civic, long cycle,
                                                 int country, Hunter hunter) {
        var id = hunter.id();
        var resident = region.citizen(id);
        if (resident == null || resident.player() || !resident.active() || !resident.available()
                || resident.guild() != null || resident.residence() != country
                || (resident.physicalCountry() >= 0 && resident.physicalCountry() != country)) return null;
        var license = civic.registration(id);
        if (license == null || license.player() || license.status() != CivicState.LicenseStatus.ACTIVE
                || !civic.licenseRecognized(license.country(), country, region)
                || !civic.authorize(id, country, region, false, cycle).allowed()) return null;
        return resident;
    }

    /** Empty means this narrow one-vacancy fallback does not apply. Keep native seeker order. */
    Optional<RaidRecruitment.Plan> plan(CountryState region, CivicState civic, long cycle,
                                       List<Hunter> seekers, Function<UUID, RankOneParty.Candidate> stats,
                                       long required, Predicate<UUID> willing,
                                       Function<List<Hunter>, RaidRecruitment.Review> review) {
        if (region == null || civic == null || cycle < 0 || country < 0 || country >= region.config().countryCount()
                || city == neighbor || !RaidRecruitment.bounded(seekers.size())) return Optional.empty();
        var sites = region.country(country).cities();
        if (sites.stream().noneMatch(site -> site.id() == city)
                || sites.stream().noneMatch(site -> site.id() == neighbor)) return Optional.empty();

        var local = new ArrayList<Hunter>();
        var remote = new ArrayList<Hunter>();
        for (var hunter : RaidRecruitment.invitees(List.of(), seekers)) {
            var id = hunter.id();
            var resident = eligibleResident(region, civic, cycle, country, hunter);
            if (resident == null || (resident.city() != city && resident.city() != neighbor)) continue;
            var candidate = stats.apply(id);
            if (candidate == null || !id.equals(candidate.id()) || !RankOneParty.fits(List.of(candidate))) continue;
            (resident.city() == city ? local : remote).add(hunter);
        }
        // Do not solicit a visitor until a willing local pair actually needs its third member.
        local.removeIf(h -> !willing.test(h.id()));
        if (RankOneParty.shortage(local, stats, required).missingHunters() != 1) return Optional.empty();
        remote.removeIf(h -> !willing.test(h.id()));
        return Optional.of(RaidRecruitment.plan(GateRaidRoster.Gate.E, RankOneParty.SLOTS,
                local, remote, review));
    }
}
