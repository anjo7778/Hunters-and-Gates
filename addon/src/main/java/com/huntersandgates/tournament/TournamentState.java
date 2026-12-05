package com.huntersandgates.tournament;

import com.huntersandgates.platform.HumanPotential.Rank;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Bounded tournament records. Only the owning server's observed physical bouts may resolve matches. */
public final class TournamentState {
    public static final int MAX_EVENTS = 128, MAX_ACTIVE = 8, MAX_ENTRANTS = 32,
            MAX_ARENAS = 32, MAX_STANDINGS = 16_384, MAX_GUILDS = 4_096, MAX_ISSUED = 8_192;
    public static final long MAX_PRIZE = 1_000_000, SEASON_DAYS = 90;
    public enum Kind { TRAINING, ACADEMY, NATIONAL, INTERNATIONAL }
    public enum Division { NEWCOMER, OPEN_SUPPRESSED }
    public enum Format { INDIVIDUAL, GUILD }
    public enum Status { ENROLLMENT, RUNNING, FINISHED, CANCELLED }
    public enum Outcome { KNOCKOUT, SURRENDER, RING_OUT, TIMEOUT, DISQUALIFICATION, BYE }

    public record Rules(Kind kind, Division division, Format format, Rank cap, int country,
                        int capacity, long boutTicks, long recoveryTicks) {
        public Rules {
            Objects.requireNonNull(kind); Objects.requireNonNull(division); Objects.requireNonNull(format); Objects.requireNonNull(cap);
            validCountry(country);
            if (cap == Rank.GOD || capacity < 2 || capacity > MAX_ENTRANTS || boutTicks < 20 || boutTicks > 72_000
                    || recoveryTicks < 0 || recoveryTicks > 12_000) invalid("Invalid tournament rules");
        }
        public boolean official() { return kind != Kind.TRAINING; }
    }
    /** Center is the arena floor; this value never requests chunks or writes blocks. */
    public record Arena(String dimension, int x, int y, int z, int radius) {
        public Arena {
            if (dimension == null || dimension.length() > 128 || !dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    || Math.abs((long) x) > 29_999_000 || Math.abs((long) z) > 29_999_000
                    || y < -2048 || y > 2047 || radius < 6 || radius > 32) invalid("Invalid tournament arena");
        }
    }
    public record ArenaSite(UUID id, String name, Arena arena) {
        public ArenaSite { Objects.requireNonNull(id); validText(name, 64); Objects.requireNonNull(arena); }
    }
    /** Canonical identity and unsuppressed rank are snapshotted by the server at enrollment. */
    public record Entrant(UUID id, boolean player, String name, int country, UUID guild,
                          Rank trueRank, Rank registeredRank, boolean newcomer, boolean registered) {
        public Entrant {
            Objects.requireNonNull(id); validText(name, 64); validCountry(country);
            Objects.requireNonNull(trueRank); Objects.requireNonNull(registeredRank);
            if (!player && (trueRank == Rank.GOD || registeredRank == Rank.GOD)) invalid("An NPC cannot exceed the human rank ceiling");
        }
    }
    public record Match(UUID id, int round, int slot, UUID first, UUID second, UUID winner,
                        Outcome outcome, long resolvedTick, boolean contested) {
        public Match {
            Objects.requireNonNull(id);
            if (round < 0 || round > 4 || slot < 0 || slot >= MAX_ENTRANTS / 2 || resolvedTick < -1
                    || first != null && first.equals(second)
                    || outcome == null && (winner != null || resolvedTick != -1 || contested || first == null || second == null)
                    || outcome != null && resolvedTick < 0
                    || winner != null && !winner.equals(first) && !winner.equals(second)
                    || outcome == Outcome.BYE && (contested || first != null && second != null || !Objects.equals(winner, first == null ? second : first))
                    || outcome != null && outcome != Outcome.BYE && (first == null || second == null)
                    || outcome != null && winner == null && outcome != Outcome.TIMEOUT && outcome != Outcome.DISQUALIFICATION && outcome != Outcome.BYE) invalid("Invalid tournament match");
        }
        public boolean resolved() { return outcome != null; }
    }
    public record Event(UUID id, String name, Rules rules, Arena arena, long createdCycle, long season, long seed,
                        Status status, List<Entrant> entrants, List<Match> matches, UUID champion,
                        long prizePool, UUID sponsor, boolean prizeClaimed, boolean refundClaimed,
                        long startedTick, long closedTick) {
        public Event {
            Objects.requireNonNull(id); validText(name, 80); Objects.requireNonNull(rules); Objects.requireNonNull(arena); Objects.requireNonNull(status);
            entrants = List.copyOf(entrants); matches = List.copyOf(matches);
            if (createdCycle < 0 || season != createdCycle / SEASON_DAYS || entrants.size() > rules.capacity()
                    || matches.size() > MAX_ENTRANTS - 1 || prizePool < 0 || prizePool > MAX_PRIZE
                    || prizePool > 0 && sponsor == null || prizePool == 0 && sponsor != null
                    || !rules.official() && prizePool != 0 || startedTick < -1 || closedTick < -1
                    || prizeClaimed && refundClaimed || prizePool == 0 && (prizeClaimed || refundClaimed)
                    || status == Status.ENROLLMENT && (!matches.isEmpty() || champion != null || startedTick != -1 || closedTick != -1)
                    || status == Status.RUNNING && (startedTick < 0 || closedTick != -1 || champion != null || entrants.size() < 2)
                    || status == Status.FINISHED && (startedTick < 0 || closedTick < startedTick || entrants.size() < 2)
                    || status == Status.CANCELLED && (closedTick < 0 || champion != null)
                    || prizeClaimed && (status != Status.FINISHED || champion == null)
                    || refundClaimed && status != Status.CANCELLED && status != Status.FINISHED) invalid("Invalid tournament event");
        }
        public Entrant entrant(UUID identity) { return entrants.stream().filter(e -> e.id().equals(identity)).findFirst().orElse(null); }
        public boolean active() { return status == Status.ENROLLMENT || status == Status.RUNNING; }
    }
    public record Standing(UUID id, String name, int country, long matches, long wins, long titles, long points,
                           long season, long seasonWins, long seasonTitles, long seasonPoints) {
        public Standing {
            Objects.requireNonNull(id); validText(name, 64); validCountry(country);
            validTotals(matches, wins, titles, points, season, seasonWins, seasonTitles, seasonPoints);
        }
        public boolean sponsorshipEligible() { return wins >= 3 && titles >= 1; }
    }
    public record GuildStanding(UUID guild, long matches, long wins, long titles, long points,
                                long season, long seasonWins, long seasonTitles, long seasonPoints) {
        public GuildStanding { Objects.requireNonNull(guild); validTotals(matches, wins, titles, points, season, seasonWins, seasonTitles, seasonPoints); }
    }
    record Saved(int schema, long revision, boolean enabled, int eventIntervalDays, long nextOfferCycle,
                 long eventFloor, List<UUID> issued, List<ArenaSite> arenas, List<Event> events, List<Standing> standings,
                 List<GuildStanding> guildStandings, List<AnnualTournamentSchedule> annualSchedules) {}

    private final Map<UUID, ArenaSite> arenas = new LinkedHashMap<>();
    private final Map<UUID, Event> events = new LinkedHashMap<>();
    private final Map<UUID, Standing> standings = new LinkedHashMap<>();
    private final Map<UUID, GuildStanding> guildStandings = new LinkedHashMap<>();
    private final Set<UUID> issued = new java.util.LinkedHashSet<>();
    private final Map<UUID, AnnualTournamentSchedule> annualSchedules = new LinkedHashMap<>();
    private long revision, nextOfferCycle, eventFloor = -1;
    private boolean enabled = true;
    private int eventIntervalDays = 7;

    public TournamentState() {}
    public long revision() { return revision; }
    public long changes() { return revision; }
    public boolean enabled() { return enabled; }
    public int eventIntervalDays() { return eventIntervalDays; }
    public long nextOfferCycle() { return nextOfferCycle; }
    public long eventFloor() { return eventFloor; }
    public List<AnnualTournamentSchedule> annualSchedules() { return List.copyOf(annualSchedules.values()); }
    public AnnualTournamentSchedule annualSchedule(UUID venue) { return annualSchedules.get(venue); }
    public List<ArenaSite> arenas() { return List.copyOf(arenas.values()); }
    public ArenaSite arenaSite(UUID id) { return arenas.get(id); }
    public List<Event> events() { return List.copyOf(events.values()); }
    public Event event(UUID id) { return events.get(id); }
    public Event activeEvent(UUID entrant) { return events.values().stream().filter(e -> e.active() && e.entrant(entrant) != null).findFirst().orElse(null); }
    public List<Standing> standings() { return standings.values().stream().sorted(Comparator.comparingLong(Standing::points).reversed().thenComparing(Standing::id)).toList(); }
    public Standing standing(UUID id) { return standings.get(id); }
    public List<GuildStanding> guildStandings() { return guildStandings.values().stream().sorted(Comparator.comparingLong(GuildStanding::points).reversed().thenComparing(GuildStanding::guild)).toList(); }

    public boolean registerArena(ArenaSite site) {
        Objects.requireNonNull(site);
        if (!canRegisterArena(site)) return false;
        long next = Math.addExact(revision, 1); arenas.put(site.id(), site); revision = next; return true;
    }
    public boolean canRegisterArena(ArenaSite site) {
        return site != null && revision < Long.MAX_VALUE && !arenas.containsKey(site.id()) && arenas.size() < MAX_ARENAS
                && arenas.values().stream().noneMatch(existing -> overlaps(existing.arena(), site.arena()));
    }
    public boolean configure(boolean value, int intervalDays) {
        if (intervalDays < 1 || intervalDays > 365) invalid("Competition frequency must be 1 to 365 native days");
        if (enabled == value && eventIntervalDays == intervalDays) return false;
        long next = Math.addExact(revision, 1); enabled = value; eventIntervalDays = intervalDays; revision = next; return true;
    }
    public boolean offerDue(long cycle) { return enabled && cycle >= 0 && cycle >= nextOfferCycle; }
    public boolean recordOffer(long cycle) {
        if (!offerDue(cycle)) return false;
        long next = Math.addExact(revision, 1), offer = Math.addExact(cycle, eventIntervalDays);
        nextOfferCycle = offer; revision = next; return true;
    }

    public boolean configureAnnual(UUID venue, int month, int day, Rules rules, UUID epoch, int offsetMinutes, long localDay) {
        if (!arenas.containsKey(venue)) throw new IllegalArgumentException("Choose an existing registered tournament venue");
        return annual(AnnualTournamentSchedule.configure(annualSchedules.get(venue), venue, month, day, rules, epoch, offsetMinutes, localDay));
    }
    public boolean disableAnnual(UUID venue) {
        var existing = annualSchedules.get(venue); return existing != null && annual(existing.disabled());
    }
    public boolean observeAnnual(UUID venue, UUID epoch, long localDay, int offsetMinutes, AnnualTournamentSchedule.Notice baseline) {
        var existing = annualSchedules.get(venue); return existing != null && annual(existing.observe(epoch, localDay, offsetMinutes, baseline));
    }
    public boolean blockAnnual(UUID venue, AnnualTournamentSchedule.Notice reason) {
        var existing = annualSchedules.get(venue); return existing != null && annual(existing.blocked(reason));
    }
    private boolean annual(AnnualTournamentSchedule next) {
        if (next.equals(annualSchedules.get(next.venue())) || revision == Long.MAX_VALUE) return false;
        long updated = Math.addExact(revision, 1); annualSchedules.put(next.venue(), next); revision = updated; return true;
    }
    /** Opening and its occurrence receipt are one original tournament-state revision. No money is created. */
    public Event createAnnual(UUID venue, long cycle, long seed) {
        var schedule = annualSchedules.get(venue); var site = arenas.get(venue);
        if (schedule == null || site == null || !schedule.enabled() || schedule.eligibleYear() == 0 || !enabled
                || revision == Long.MAX_VALUE) return null;
        var consumed = schedule.opened(cycle);
        var event = create(schedule.occurrenceId(), "Annual " + schedule.rules().kind().name().toLowerCase(java.util.Locale.ROOT)
                + " Cup · Year " + schedule.eligibleYear(), schedule.rules(), site.arena(), cycle, seed, 0);
        if (event != null) annualSchedules.put(venue, consumed);
        return event;
    }

    public Event create(UUID id, String name, Rules rules, Arena arena, long cycle, long seed, long prizePool) {
        return create(id, name, rules, arena, cycle, seed, prizePool, null);
    }
    /** The caller must atomically debit a real native sponsor wallet for a nonzero pool. */
    public Event create(UUID id, String name, Rules rules, Arena arena, long cycle, long seed, long prizePool, UUID sponsor) {
        Event value = new Event(id, name, rules, arena, cycle, cycle / SEASON_DAYS, seed, Status.ENROLLMENT,
                List.of(), List.of(), null, prizePool, sponsor, false, false, -1, -1);
        if (!enabled || cycle <= eventFloor || issued.contains(id) || issued.size() >= MAX_ISSUED || events.values().stream().filter(Event::active).count() >= MAX_ACTIVE
                || arenas.values().stream().noneMatch(site -> site.arena().equals(arena))
                || events.values().stream().anyMatch(e -> e.active() && overlaps(e.arena(), arena))) return null;
        Event evicted = null;
        if (events.size() >= MAX_EVENTS) {
            evicted = events.values().stream().filter(e -> !e.active() && settled(e) && e.createdCycle() < cycle)
                    .min(Comparator.comparingLong(Event::createdCycle).thenComparing(Event::id)).orElse(null);
            if (evicted == null) return null;
        }
        long next = Math.addExact(revision, 1);
        if (evicted != null) { events.remove(evicted.id()); eventFloor = Math.max(eventFloor, evicted.createdCycle()); }
        events.put(id, value); issued.add(id); revision = next; return value;
    }
    /** Read-only admission query; browsing never reserves an entrant or changes a bracket. */
    public boolean canEnroll(UUID eventId, Entrant entrant) {
        return canEnrollPreview(events.get(eventId), entrant);
    }
    /** Read-only native admission for the annual adapter's detached registration preview. */
    boolean canEnrollPreview(Event event, Entrant entrant) {
        return entrant != null && revision < Long.MAX_VALUE && event != null && enabled
                && event.status() == Status.ENROLLMENT && event.entrants().size() < event.rules().capacity()
                && event.entrant(entrant.id()) == null
                && activeEvent(entrant.id()) == null && eligible(event.rules(), entrant, standings.get(entrant.id()))
                && trackingCapacity(event.rules(), entrant)
                && (event.rules().format() != Format.GUILD || event.entrants().stream().noneMatch(e -> e.guild().equals(entrant.guild())));
    }
    public boolean enroll(UUID eventId, Entrant entrant) {
        Objects.requireNonNull(entrant);
        if (!canEnroll(eventId, entrant)) return false;
        Event event = events.get(eventId);
        var entries = new ArrayList<>(event.entrants()); entries.add(entrant);
        long next = Math.addExact(revision, 1); events.put(eventId, copy(event, Status.ENROLLMENT, entries, event.matches(), null, -1, -1,
                event.prizePool(), event.sponsor(), false, false)); revision = next; return true;
    }
    public boolean withdraw(UUID eventId, UUID entrant) {
        Event event = events.get(eventId);
        if (event == null || event.status() != Status.ENROLLMENT || event.entrant(entrant) == null) return false;
        var entries = event.entrants().stream().filter(e -> !e.id().equals(entrant)).toList(); long next = Math.addExact(revision, 1);
        events.put(eventId, copy(event, Status.ENROLLMENT, entries, event.matches(), null, -1, -1, event.prizePool(), event.sponsor(), false, false));
        revision = next; return true;
    }
    public boolean start(UUID eventId, long tick) {
        if (tick < 0) invalid("Negative tournament tick"); Event event = events.get(eventId);
        if (event == null || !enabled || event.status() != Status.ENROLLMENT || event.entrants().size() < 2) return false;
        long missing = event.entrants().stream().filter(e -> !standings.containsKey(e.id())).count();
        long missingGuilds = event.entrants().stream().map(Entrant::guild).filter(Objects::nonNull).distinct().filter(g -> !guildStandings.containsKey(g)).count();
        if (event.rules().official() && (standings.size() + missing > MAX_STANDINGS
                || event.rules().format() == Format.GUILD && guildStandings.size() + missingGuilds > MAX_GUILDS)) return false;
        var seeded = seeded(event); int size = bracketSize(seeded.size()), byes = size - seeded.size(); var matches = new ArrayList<Match>();
        for (int slot = 0; slot < size / 2; slot++) {
            int index = slot < byes ? slot : byes + (slot - byes) * 2;
            UUID first = seeded.get(index).id(), second = slot < byes ? null : seeded.get(index + 1).id();
            matches.add(new Match(matchId(event.id(), 0, slot), 0, slot, first, second, second == null ? first : null,
                    second == null ? Outcome.BYE : null, second == null ? tick : -1, false));
        }
        long next = Math.addExact(revision, 1);
        events.put(eventId, copy(event, Status.RUNNING, event.entrants(), matches, null, tick, -1,
                event.prizePool(), event.sponsor(), false, false)); revision = next; return true;
    }
    public Match activeMatch(UUID eventId) {
        Event event = events.get(eventId);
        return event == null || event.status() != Status.RUNNING ? null : event.matches().stream().filter(m -> !m.resolved()).findFirst().orElse(null);
    }
    public boolean resolve(UUID eventId, UUID matchId, UUID winner, Outcome outcome, long tick) {
        return resolve(eventId, matchId, winner, outcome, tick, outcome != Outcome.DISQUALIFICATION);
    }
    /** A false contested flag records an observed conclusion without performance rewards, including surrender before engagement. */
    public boolean resolve(UUID eventId, UUID matchId, UUID winner, Outcome outcome, long tick, boolean contested) {
        Objects.requireNonNull(outcome);
        if (outcome == Outcome.BYE || tick < 0) return false;
        Event event = events.get(eventId); Match current = activeMatch(eventId);
        if (event == null || current == null || !current.id().equals(matchId) || tick < event.startedTick()
                || event.matches().stream().anyMatch(m -> m.resolved() && m.resolvedTick() > tick)) return false;
        Match result = new Match(current.id(), current.round(), current.slot(), current.first(), current.second(), winner, outcome, tick, contested);
        var matches = new ArrayList<>(event.matches()); matches.set(matches.indexOf(current), result);
        var advanced = advanceBracket(event, matches, tick);
        var nextStandings = new LinkedHashMap<>(standings); var nextGuilds = new LinkedHashMap<>(guildStandings);
        if (event.rules().official() && contested) {
            updateStanding(nextStandings, event.entrant(current.first()), event.season(), winner, false);
            updateStanding(nextStandings, event.entrant(current.second()), event.season(), winner, false);
            if (event.rules().format() == Format.GUILD) {
                updateGuild(nextGuilds, event.entrant(current.first()).guild(), event.season(), Objects.equals(winner, current.first()), false);
                updateGuild(nextGuilds, event.entrant(current.second()).guild(), event.season(), Objects.equals(winner, current.second()), false);
            }
        }
        if (advanced.status() == Status.FINISHED && awardable(advanced)) {
            var champion = event.entrant(advanced.champion()); updateStanding(nextStandings, champion, event.season(), champion.id(), true);
            if (event.rules().format() == Format.GUILD) updateGuild(nextGuilds, champion.guild(), event.season(), true, true);
        }
        if (nextStandings.size() > MAX_STANDINGS || nextGuilds.size() > MAX_GUILDS) return false;
        long next = Math.addExact(revision, 1); events.put(eventId, advanced); standings.clear(); standings.putAll(nextStandings);
        guildStandings.clear(); guildStandings.putAll(nextGuilds); revision = next; return true;
    }
    public boolean cancel(UUID eventId, long tick) {
        Event event = events.get(eventId);
        if (event == null || !event.active() || tick < 0 || event.startedTick() > tick
                || event.matches().stream().anyMatch(m -> m.resolved() && m.resolvedTick() > tick)) return false;
        long next = Math.addExact(revision, 1); events.put(eventId, copy(event, Status.CANCELLED, event.entrants(), event.matches(), null,
                event.startedTick(), tick, event.prizePool(), event.sponsor(), false, false)); revision = next; return true;
    }
    public boolean canFund(UUID eventId, UUID sponsor, long amount) {
        Event event = events.get(eventId);
        return revision < Long.MAX_VALUE && event != null && event.status() == Status.ENROLLMENT && event.rules().official() && sponsor != null
                && amount > 0 && amount <= MAX_PRIZE - event.prizePool() && (event.sponsor() == null || event.sponsor().equals(sponsor));
    }
    /** Root must preflight/debit the native wallet in the same owning-thread transaction. */
    public boolean fund(UUID eventId, UUID sponsor, long amount) {
        if (!canFund(eventId, sponsor, amount)) return false; Event event = events.get(eventId); long next = Math.addExact(revision, 1);
        events.put(eventId, copy(event, event.status(), event.entrants(), event.matches(), null, -1, -1,
                Math.addExact(event.prizePool(), amount), sponsor, false, false)); revision = next; return true;
    }
    public long prizeEntitlement(UUID eventId, UUID entrant) {
        Event event = events.get(eventId);
        return event != null && awardable(event) && Objects.equals(entrant, event.champion()) && !event.prizeClaimed() && !event.refundClaimed() ? event.prizePool() : 0;
    }
    public long refundEntitlement(UUID eventId, UUID sponsor) {
        Event event = events.get(eventId);
        return event != null && Objects.equals(sponsor, event.sponsor()) && !event.prizeClaimed() && !event.refundClaimed()
                && (event.status() == Status.CANCELLED || event.status() == Status.FINISHED && !awardable(event)) ? event.prizePool() : 0;
    }
    public long claimPrize(UUID eventId, UUID entrant) { return claim(eventId, entrant, false); }
    public long claimRefund(UUID eventId, UUID sponsor) { return claim(eventId, sponsor, true); }
    private long claim(UUID id, UUID actor, boolean refund) {
        long amount = refund ? refundEntitlement(id, actor) : prizeEntitlement(id, actor); if (amount == 0) return 0;
        Event event = events.get(id); long next = Math.addExact(revision, 1);
        events.put(id, copy(event, event.status(), event.entrants(), event.matches(), event.champion(), event.startedTick(), event.closedTick(),
                event.prizePool(), event.sponsor(), !refund, refund)); revision = next; return amount;
    }

    Saved save() { return new Saved(annualSchedules.isEmpty() ? 1 : 2, revision, enabled, eventIntervalDays, nextOfferCycle, eventFloor,
            List.copyOf(issued), arenas(), events(), List.copyOf(standings.values()), List.copyOf(guildStandings.values()), annualSchedules()); }
    static TournamentState restore(Saved saved) {
        Objects.requireNonNull(saved);
        if (saved.schema() != 1 && saved.schema() != 2 || saved.revision() < 0 || saved.eventIntervalDays() < 1 || saved.eventIntervalDays() > 365
                || saved.nextOfferCycle() < 0 || saved.eventFloor() < -1 || saved.arenas().size() > MAX_ARENAS
                || saved.issued().size() > MAX_ISSUED || saved.events().size() > MAX_EVENTS || saved.standings().size() > MAX_STANDINGS || saved.guildStandings().size() > MAX_GUILDS) invalid("Invalid tournament checkpoint");
        TournamentState result = new TournamentState(); result.enabled = saved.enabled(); result.eventIntervalDays = saved.eventIntervalDays();
        result.nextOfferCycle = saved.nextOfferCycle(); result.eventFloor = saved.eventFloor(); result.revision = saved.revision();
        for (UUID id : saved.issued()) if (id == null || !result.issued.add(id)) invalid("Duplicate issued tournament identity");
        for (ArenaSite site : saved.arenas()) {
            if (result.arenas.values().stream().anyMatch(s -> overlaps(s.arena(), site.arena())) || result.arenas.putIfAbsent(site.id(), site) != null) invalid("Duplicate or overlapping arena");
        }
        for (Standing standing : saved.standings()) if (result.standings.putIfAbsent(standing.id(), standing) != null) invalid("Duplicate tournament standing");
        for (GuildStanding standing : saved.guildStandings()) if (result.guildStandings.putIfAbsent(standing.guild(), standing) != null) invalid("Duplicate guild standing");
        Set<UUID> entered = new HashSet<>(); List<Arena> activeArenas = new ArrayList<>(); int active = 0;
        for (Event event : saved.events()) {
            if (!result.issued.contains(event.id()) || result.events.putIfAbsent(event.id(), event) != null
                    || result.arenas.values().stream().noneMatch(a -> a.arena().equals(event.arena()))) invalid("Unknown arena or duplicate tournament");
            validateEvent(event);
            if (event.active()) {
                if (++active > MAX_ACTIVE || activeArenas.stream().anyMatch(a -> overlaps(a, event.arena()))) invalid("Overlapping active tournaments");
                activeArenas.add(event.arena());
                for (Entrant entrant : event.entrants()) if (!entered.add(entrant.id())) invalid("Duplicate active entrant");
            }
        }
        validateStandings(result);
        if (saved.schema() == 1 && saved.annualSchedules() != null && !saved.annualSchedules().isEmpty()
                || saved.schema() == 2 && (saved.annualSchedules() == null || saved.annualSchedules().isEmpty()
                || saved.annualSchedules().size() > MAX_ARENAS)) invalid("Invalid annual tournament checkpoint");
        if (saved.annualSchedules() != null) for (var annual : saved.annualSchedules()) {
            var site = result.arenas.get(annual.venue()); var receipt = annual.receipt();
            if (site == null || result.annualSchedules.putIfAbsent(annual.venue(), annual) != null
                    || receipt != null && (!result.issued.contains(receipt.event())
                    || result.events.containsKey(receipt.event()) && (!result.events.get(receipt.event()).arena().equals(site.arena())
                    || result.events.get(receipt.event()).createdCycle() != receipt.nativeCycle())))
                invalid("Annual occurrence does not belong to its original native tournament");
        }
        return result;
    }

    private static Event advanceBracket(Event event, List<Match> matches, long tick) {
        while (matches.stream().noneMatch(m -> !m.resolved())) {
            int round = matches.getLast().round(); var completed = matches.stream().filter(m -> m.round() == round).toList();
            if (completed.size() == 1) return copy(event, Status.FINISHED, event.entrants(), matches, completed.getFirst().winner(),
                    event.startedTick(), tick, event.prizePool(), event.sponsor(), false, false);
            for (int slot = 0; slot < completed.size() / 2; slot++) {
                UUID first = completed.get(slot * 2).winner(), second = completed.get(slot * 2 + 1).winner(); boolean bye = first == null || second == null;
                matches.add(new Match(matchId(event.id(), round + 1, slot), round + 1, slot, first, second,
                        bye ? first == null ? second : first : null, bye ? Outcome.BYE : null, bye ? tick : -1, false));
            }
        }
        return copy(event, Status.RUNNING, event.entrants(), matches, null, event.startedTick(), -1,
                event.prizePool(), event.sponsor(), false, false);
    }
    private static boolean eligible(Rules rules, Entrant entrant, Standing standing) {
        return (!rules.official() || entrant.registered())
                && (rules.kind() == Kind.INTERNATIONAL || entrant.country() == rules.country())
                && (rules.kind() != Kind.ACADEMY || entrant.newcomer())
                && (rules.format() != Format.GUILD || entrant.guild() != null)
                && (rules.division() != Division.NEWCOMER || entrant.newcomer() && entrant.trueRank().ordinal() <= rules.cap().ordinal()
                        && entrant.registeredRank().ordinal() <= rules.cap().ordinal() && (standing == null || standing.matches() == 0));
    }
    private boolean trackingCapacity(Rules rules, Entrant entrant) {
        if (!rules.official()) return true;
        var people = new HashSet<>(standings.keySet()); var guilds = new HashSet<>(guildStandings.keySet());
        for (Event event : events.values()) if (event.active() && event.rules().official()) for (Entrant active : event.entrants()) {
            people.add(active.id()); if (event.rules().format() == Format.GUILD) guilds.add(active.guild());
        }
        people.add(entrant.id()); if (rules.format() == Format.GUILD) guilds.add(entrant.guild());
        return people.size() <= MAX_STANDINGS && guilds.size() <= MAX_GUILDS;
    }
    private static boolean awardable(Event event) {
        return event.status() == Status.FINISHED && event.rules().official() && event.champion() != null
                && event.matches().stream().anyMatch(m -> m.contested() && event.champion().equals(m.winner()));
    }
    private static boolean settled(Event event) { return event.prizePool() == 0 || event.prizeClaimed() || event.refundClaimed(); }
    private static List<Entrant> seeded(Event event) {
        return event.entrants().stream().sorted((a, b) -> {
            int compared = Long.compareUnsigned(seedKey(event.seed(), a.id()), seedKey(event.seed(), b.id()));
            return compared == 0 ? a.id().compareTo(b.id()) : compared;
        }).toList();
    }
    private static long seedKey(long seed, UUID id) {
        long value = seed ^ id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 17);
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L; value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
    private static int bracketSize(int size) { int bracket = 2; while (bracket < size) bracket *= 2; return bracket; }
    private static UUID matchId(UUID event, int round, int slot) { return UUID.nameUUIDFromBytes((event + ":bout:" + round + ":" + slot).getBytes(StandardCharsets.UTF_8)); }
    private static void updateStanding(Map<UUID, Standing> standings, Entrant entrant, long season, UUID winner, boolean title) {
        Standing prior = standings.get(entrant.id()); if (prior == null) prior = new Standing(entrant.id(), entrant.name(), entrant.country(), 0, 0, 0, 0, season, 0, 0, 0);
        boolean won = Objects.equals(winner, entrant.id()); long wins = title ? 0 : won ? 1 : 0, titles = title ? 1 : 0;
        long points = title ? 10 : won ? 3 : 1; boolean same = prior.season() == season;
        standings.put(entrant.id(), new Standing(entrant.id(), entrant.name(), entrant.country(), Math.addExact(prior.matches(), title ? 0 : 1),
                Math.addExact(prior.wins(), wins), Math.addExact(prior.titles(), titles), Math.addExact(prior.points(), points), Math.max(season, prior.season()),
                season < prior.season() ? prior.seasonWins() : Math.addExact(same ? prior.seasonWins() : 0, wins),
                season < prior.season() ? prior.seasonTitles() : Math.addExact(same ? prior.seasonTitles() : 0, titles),
                season < prior.season() ? prior.seasonPoints() : Math.addExact(same ? prior.seasonPoints() : 0, points)));
    }
    private static void updateGuild(Map<UUID, GuildStanding> standings, UUID guild, long season, boolean won, boolean title) {
        GuildStanding prior = standings.get(guild); if (prior == null) prior = new GuildStanding(guild, 0, 0, 0, 0, season, 0, 0, 0);
        long wins = title ? 0 : won ? 1 : 0, titles = title ? 1 : 0, points = title ? 10 : won ? 3 : 1; boolean same = prior.season() == season;
        standings.put(guild, new GuildStanding(guild, Math.addExact(prior.matches(), title ? 0 : 1), Math.addExact(prior.wins(), wins),
                Math.addExact(prior.titles(), titles), Math.addExact(prior.points(), points), Math.max(season, prior.season()),
                season < prior.season() ? prior.seasonWins() : Math.addExact(same ? prior.seasonWins() : 0, wins),
                season < prior.season() ? prior.seasonTitles() : Math.addExact(same ? prior.seasonTitles() : 0, titles),
                season < prior.season() ? prior.seasonPoints() : Math.addExact(same ? prior.seasonPoints() : 0, points)));
    }
    private static Event copy(Event event, Status status, List<Entrant> entrants, List<Match> matches, UUID champion,
                              long startedTick, long closedTick, long prizePool, UUID sponsor, boolean prizeClaimed, boolean refundClaimed) {
        return new Event(event.id(), event.name(), event.rules(), event.arena(), event.createdCycle(), event.season(), event.seed(), status,
                entrants, matches, champion, prizePool, sponsor, prizeClaimed, refundClaimed, startedTick, closedTick);
    }
    private static void validateEvent(Event event) {
        var people = new HashSet<UUID>(); var guilds = new HashSet<UUID>();
        for (Entrant entrant : event.entrants()) {
            if (!people.add(entrant.id()) || !eligible(event.rules(), entrant, null)
                    || event.rules().format() == Format.GUILD && !guilds.add(entrant.guild())) invalid("Invalid tournament enrollment");
        }
        if (event.status() == Status.ENROLLMENT || event.status() == Status.CANCELLED && event.startedTick() == -1) {
            if (!event.matches().isEmpty()) invalid("Unstarted event has matches"); return;
        }
        if (event.entrants().size() < 2 || event.matches().isEmpty()) invalid("Started tournament lacks bracket");
        var seeded = seeded(event); int size = bracketSize(seeded.size()), byes = size - seeded.size(); int at = 0, round = 0;
        List<Match> prior = List.of(); boolean unresolved = false; long lastTick = event.startedTick();
        while (at < event.matches().size()) {
            int count = size / 2; var thisRound = new ArrayList<Match>();
            if (event.matches().size() - at < count) invalid("Truncated tournament round");
            for (int slot = 0; slot < count; slot++) {
                Match match = event.matches().get(at++); UUID first, second;
                if (round == 0) { int index = slot < byes ? slot : byes + (slot - byes) * 2; first = seeded.get(index).id(); second = slot < byes ? null : seeded.get(index + 1).id(); }
                else { first = prior.get(slot * 2).winner(); second = prior.get(slot * 2 + 1).winner(); }
                if (!match.id().equals(matchId(event.id(), round, slot)) || match.round() != round || match.slot() != slot
                        || !Objects.equals(match.first(), first) || !Objects.equals(match.second(), second)
                        || (first == null || second == null) != (match.outcome() == Outcome.BYE)
                        || match.resolved() && match.resolvedTick() < event.startedTick()
                        || match.resolved() && event.closedTick() >= 0 && match.resolvedTick() > event.closedTick()) invalid("Forged tournament bracket");
                if (match.outcome() != Outcome.BYE) {
                    if (!match.resolved()) unresolved = true;
                    else { if (unresolved || match.resolvedTick() < lastTick) invalid("Tournament result order changed"); lastTick = match.resolvedTick(); }
                }
                thisRound.add(match);
            }
            if (at < event.matches().size() && (unresolved || count == 1)) invalid("Tournament advanced unfinished round");
            prior = thisRound; size /= 2; round++;
        }
        Match finalMatch = prior.size() == 1 ? prior.getFirst() : null;
        if (event.status() == Status.FINISHED && (unresolved || finalMatch == null || !Objects.equals(event.champion(), finalMatch.winner()))
                || event.status() == Status.RUNNING && !unresolved
                || event.status() != Status.FINISHED && event.champion() != null
                || event.prizeClaimed() && !awardable(event)
                || event.refundClaimed() && event.status() == Status.FINISHED && awardable(event)) invalid("Invalid tournament completion");
    }
    private static void validateStandings(TournamentState state) {
        // Retained bouts must be represented in lifetime totals; older compacted bouts may add more.
        Map<UUID, long[]> required = new LinkedHashMap<>(), requiredGuilds = new LinkedHashMap<>();
        for (Event event : state.events.values()) {
            if (!event.rules().official()) continue;
            for (Match match : event.matches()) if (match.contested()) for (UUID id : List.of(match.first(), match.second())) {
                var totals = required.computeIfAbsent(id, unused -> new long[3]); totals[0]++;
                if (id.equals(match.winner())) totals[1]++;
                if (event.rules().format() == Format.GUILD) {
                    var guildTotals = requiredGuilds.computeIfAbsent(event.entrant(id).guild(), unused -> new long[3]); guildTotals[0]++;
                    if (id.equals(match.winner())) guildTotals[1]++;
                }
            }
            if (awardable(event)) {
                required.computeIfAbsent(event.champion(), unused -> new long[3])[2]++;
                if (event.rules().format() == Format.GUILD) requiredGuilds.computeIfAbsent(event.entrant(event.champion()).guild(), unused -> new long[3])[2]++;
            }
        }
        required.forEach((id, counts) -> { Standing s = state.standings.get(id); if (s == null || s.matches() < counts[0] || s.wins() < counts[1] || s.titles() < counts[2]) invalid("Missing recorded tournament standings"); });
        requiredGuilds.forEach((id, counts) -> { GuildStanding s = state.guildStandings.get(id); if (s == null || s.matches() < counts[0] || s.wins() < counts[1] || s.titles() < counts[2]) invalid("Missing recorded guild standings"); });
        if (state.eventFloor == -1) {
            if (state.standings.size() != required.size() || state.guildStandings.size() != requiredGuilds.size()) invalid("Unrecorded tournament standing");
            required.forEach((id, counts) -> { Standing s = state.standings.get(id); if (s.matches() != counts[0] || s.wins() != counts[1] || s.titles() != counts[2]) invalid("Inflated tournament standing"); });
            requiredGuilds.forEach((id, counts) -> { GuildStanding s = state.guildStandings.get(id); if (s.matches() != counts[0] || s.wins() != counts[1] || s.titles() != counts[2]) invalid("Inflated guild standing"); });
        }
        for (Event event : state.events.values()) if (event.active()) for (Entrant entrant : event.entrants())
            if (!state.trackingCapacity(event.rules(), entrant)) invalid("Tournament standings reservation exceeded");
    }
    private static boolean overlaps(Arena a, Arena b) {
        long clearance = a.radius() + b.radius() + 8L;
        return a.dimension().equals(b.dimension()) && Math.abs((long) a.x() - b.x()) <= clearance && Math.abs((long) a.z() - b.z()) <= clearance;
    }
    private static void validTotals(long matches, long wins, long titles, long points, long season, long seasonWins, long seasonTitles, long seasonPoints) {
        if (matches < 0 || wins < 0 || wins > matches || titles < 0 || titles > wins || points < 0 || season < 0
                || seasonWins < 0 || seasonWins > wins || seasonTitles < 0 || seasonTitles > titles || seasonTitles > seasonWins
                || seasonPoints < 0 || seasonPoints > points) invalid("Invalid tournament totals");
        try { if (points != Math.addExact(Math.addExact(matches, Math.multiplyExact(wins, 2)), Math.multiplyExact(titles, 10))) invalid("Invalid tournament points"); }
        catch (ArithmeticException overflow) { invalid("Tournament total overflow"); }
    }
    private static void validCountry(int country) { if (country < 0 || country >= 32) invalid("Invalid tournament country"); }
    private static void validText(String text, int max) { if (text == null || text.isBlank() || text.length() > max || text.chars().anyMatch(Character::isISOControl)) invalid("Invalid tournament text"); }
    private static void invalid(String message) { throw new IllegalArgumentException(message); }
}
