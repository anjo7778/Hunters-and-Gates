package com.huntersandgates.society.raid;

import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.raid.GateRaidRoster.Hunter;
import com.huntersandgates.society.raid.TacticalRaidAssessment.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/** One ordinary E vacancy. A reply is private planning evidence only, never a booking or clearance. */
public record LocalERequest(UUID request, UUID gate, int country, int city, List<UUID> pair,
                            Optional<Role> role, long openedTick, long endExclusive) {
    public LocalERequest {
        Objects.requireNonNull(request);
        Objects.requireNonNull(gate);
        pair = List.copyOf(pair);
        Objects.requireNonNull(role);
    }

    public record Invitation(LocalERequest mission, UUID volunteer) {}
    public enum Reply { PENDING, DECLINED, ACCEPTED }
    public record Decision(Invitation invitation, Reply reply) {}

    /** One synchronous, read-only server view. Missing evidence never counts as consent. */
    public interface Checks {
        // Resolve the still open E Gate, original request, consenting pair and native deadline.
        // Return null on reassignment, reassessment, missing proof or closure.
        LocalERequest current(UUID request);
        RankOneParty.Candidate stats(UUID hunter);
        Role role(UUID hunter);
        // Recheck local presence, duty, rights, route, compatibility and encounter needs.
        // Support both the fixed pair and the final team. Return null if evidence is missing.
        RaidRecruitment.Review review(List<Hunter> party);
    }

    public interface Owner extends Checks {
        // Only an explicit current answer may accept. PENDING permits an offer, null skips.
        Decision decision(Invitation invitation);
    }

    /** Server projections only. Neither an entry grant nor a reservation identifies an invitation. */
    public record Site(GateKey key, String incarnation) {}
    public record Evidence(Decision decision, Site original, int originCity, long recordedTick) {}

    public interface RestoredOwner extends Checks {
        Site currentSite(UUID gate);
        // Read the original answer by request and recipient across BOTH routes. Never infer a
        // pending answer from absence or replace a refusal with general willingness.
        Evidence recorded(UUID request, UUID volunteer);
    }

    /**
     * Resume existing offers only. A pending offer must wait, never send it again. No result
     * authorizes a retry via a fresh shortlist. Use the same evidence for any regional fallback.
     */
    public static Optional<Decision> resume(UUID id, CountryState region, CivicState civic, long cycle, long tick,
                                            List<Hunter> seekers, long required, RestoredOwner owner,
                                            Optional<RegionalERequest> fallback) {
        if (id == null || owner == null || fallback == null || region == null) return Optional.empty();
        var job = owner.current(id);
        if (job == null || !id.equals(job.request)) return Optional.empty();
        var site = owner.currentSite(job.gate);
        if (site == null || site.key == null || !job.gate.equals(site.key.gateId())
                || site.incarnation == null || site.incarnation.isBlank()) return Optional.empty();
        Function<Invitation, Decision> verified = offer -> {
            var saved = owner.recorded(id, offer.volunteer());
            if (saved == null || !site.equals(saved.original) || saved.recordedTick < job.openedTick
                    || saved.recordedTick > tick || saved.decision == null
                    || !offer.equals(saved.decision.invitation())) return null;
            var resident = region.citizen(offer.volunteer());
            return resident != null && resident.city() == saved.originCity ? saved.decision : null;
        };
        var result = choose(job, region, civic, cycle, tick, seekers, required, owner, verified, fallback);
        // A restored snapshot can go stale while the party is being reviewed.
        return result.filter(answer -> answer.equals(verified.apply(answer.invitation()))
                && job.equals(owner.current(id)) && site.equals(owner.currentSite(job.gate)));
    }

    /**
     * Supply the current ordered local shortlist including both fixed members, the real E power
     * requirement, civic cycle and world tick. Repeat on reply and immediately before reservation.
     * Empty means no verified option in this pass. Never infer extinction or replace either member.
     */
    public static Optional<Decision> next(UUID id, CountryState region, CivicState civic, long cycle, long tick,
                                          List<Hunter> seekers, long required, Owner owner) {
        if (id == null || owner == null) return Optional.empty();
        var job = owner.current(id);
        if (job == null || !id.equals(job.request)) return Optional.empty();
        return choose(job, region, civic, cycle, tick, seekers, required, owner, owner::decision, Optional.empty());
    }

    private static Optional<Decision> choose(LocalERequest job, CountryState region, CivicState civic,
            long cycle, long tick, List<Hunter> seekers, long required, Checks owner,
            Function<Invitation, Decision> response, Optional<RegionalERequest> fallback) {
        if (region == null || civic == null || cycle < 0 || required <= 0
                || seekers == null || !RaidRecruitment.bounded(seekers.size())
                || seekers.stream().anyMatch(Objects::isNull)) return Optional.empty();
        if (job.openedTick < 0 || tick < job.openedTick
                || tick >= job.endExclusive || job.role.orElse(null) == Role.UNKNOWN
                || job.country < 0 || job.country >= region.config().countryCount()
                || region.country(job.country).cities().stream().noneMatch(site -> site.id() == job.city)
                || job.pair.size() != 2 || job.pair.getFirst().equals(job.pair.getLast())) return Optional.empty();

        // Exclude conflicting snapshots before filtering, including conflicts for the fixed pair.
        var eligible = RaidRecruitment.invitees(List.of(), seekers).stream().filter(h -> {
            var resident = RegionalERequest.eligibleResident(region, civic, cycle, job.country, h);
            return resident != null
                    && h.rank() == GateRaidRoster.Rank.registered(civic.registration(h.id()).rank());
        }).toList();
        var local = eligible.stream().filter(h -> region.citizen(h.id()).city() == job.city).toList();
        var fixed = job.pair.stream().flatMap(member -> local.stream().filter(h -> member.equals(h.id()))).toList();
        if (fixed.size() != 2) return Optional.empty();
        var stats = job.pair.stream().map(owner::stats).toList();
        if (!matches(stats.getFirst(), job.pair.getFirst()) || !matches(stats.getLast(), job.pair.getLast())
                || !RankOneParty.fits(stats)) return Optional.empty();

        var candidates = local.stream().filter(h -> !job.pair.contains(h.id())).toList();
        // Ask only about otherwise valid teams. The existing search stops at its first valid leaf.
        class Review {
            Decision selected;
            RaidRecruitment.Review check(List<Hunter> party) {
                if (party.size() < fixed.size() || !party.subList(0, fixed.size()).equals(fixed))
                    return RaidRecruitment.unverified();
                if (party.size() == RankOneParty.SLOTS) {
                    var volunteer = party.getLast().id();
                    var next = owner.stats(volunteer);
                    if (!matches(next, volunteer) || !RankOneParty.completes(stats, next, required)
                            || (job.role.isPresent() && job.role.get() != owner.role(volunteer)))
                        return RaidRecruitment.unverified();
                }
                var review = owner.review(party);
                if (review == null) return RaidRecruitment.unverified();
                if (party.size() == RankOneParty.SLOTS && review.permitted() && review.compatible()
                        && review.combat().ready()) {
                    var offer = new Invitation(job, party.getLast().id());
                    var answer = response.apply(offer);
                    if (answer == null || !offer.equals(answer.invitation())
                            || (answer.reply() != Reply.PENDING && answer.reply() != Reply.ACCEPTED))
                        return new RaidRecruitment.Review(false, review.compatible(), review.combat());
                    selected = answer;
                }
                return review;
            }
        }
        var review = new Review();
        var plan = RaidRecruitment.plan(GateRaidRoster.Gate.E, RankOneParty.SLOTS, fixed, candidates, review::check);
        if (plan.status() == RaidRecruitment.Status.PROPOSAL) return Optional.ofNullable(review.selected);
        if (plan.status() != RaidRecruitment.Status.RECRUIT || fallback.isEmpty()) return Optional.empty();

        var route = fallback.get();
        if (!job.gate.equals(route.gate()) || job.country != route.country() || job.city != route.city())
            return Optional.empty();
        // Preserve fixed order and the regional owner's one-vacancy rule. A general willingness
        // predicate cannot substitute for a reply, even when the volunteer changed cities.
        var ordered = new ArrayList<>(fixed);
        for (var hunter : eligible) if (!job.pair.contains(hunter.id())) ordered.add(hunter);
        var regional = route.plan(region, civic, cycle, ordered, owner::stats, required, hunter -> {
            if (job.pair.contains(hunter)) return true;
            var answer = response.apply(new Invitation(job, hunter));
            return answer != null && (answer.reply() == Reply.ACCEPTED || answer.reply() == Reply.PENDING);
        }, review::check);
        return regional.filter(p -> p.status() == RaidRecruitment.Status.PROPOSAL).map(p -> review.selected);
    }

    private static boolean matches(RankOneParty.Candidate stats, UUID id) {
        return stats != null && id.equals(stats.id());
    }
}
