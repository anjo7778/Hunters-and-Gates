package com.huntersandgates.history;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Server-thread chronology model. Observes committed outcomes; never creates
 * NPCs, grants rewards, advances the native clock or resolves encounters.
 * The native adapter must supply authoritative, stable source identities.
 */
public final class WorldChronicle {
    public static final int GENERATION_VERSION = 1;
    public static final int MAX_REGIONS = 64;
    public static final int MAX_EVENTS = 32_768;
    public static final int MAX_LINKS = 8;
    public static final int MAX_PENDING = 1024;
    public static final int MAX_DRAIN_BUDGET = 32;
    public static final int PAGE_SIZE = 128;
    public enum Era { FIRST_AWAKENING, DEVELOPING, ESTABLISHED, VETERAN }
    public enum Origin { BACKSTORY, COMMITTED, RUMOR }
    public enum Visibility { PUBLIC, PRIVATE }
    public enum Kind {
        EARLY_GATE_ACCOUNTS, INSTITUTIONAL_HISTORY, PAST_GENERATIONS,
        AWAKENING, RANK_ASSESSMENT, GUILD_FORMED, ASSOCIATION_FORMED,
        ACADEMY_OPENED, MARKET_ESTABLISHED, CRAFT_DISCOVERY, RAID_FAILED,
        RAID_CLEARED, GATE_DISASTER, SUCCESSION, ALLIANCE, RIVALRY,
        LEGEND_RECOGNIZED, CRISIS_RECOVERED, TOURNAMENT_RESULT,
        MONSTER_THREAT, MONSTER_CONFLICT, MONSTER_RECOVERY,
        REGISTRATION_REPORTED, REASSESSMENT_REPORTED, OPERATION_SUCCESS_REPORTED,
        OPERATION_FAILURE_REPORTED, RESCUE_REPORTED, DISCOVERY_REPORTED,
        RETIREMENT_REPORTED, MEMORIAL_RECORDED, MIGRATION_REPORTED,
        GUILD_LEADERSHIP_REPORTED, COMPETITION_REPORTED,
        HUNTER_ACHIEVEMENT, HUNTER_RETIRED, HUNTER_DECEASED,
        RELATION_NEUTRAL, CONFLICT_STARTED, CONFLICT_ENDED,
        INVESTIGATION_OPENED, RESPONSE_STARTED, RECOVERY_STARTED,
        COMPETITION_COMPLETED, HUNTER_RAID_CLEAR, HUNTER_RESCUE, HUNTER_DISCOVERY,
        PROFESSIONAL_SUCCESSION, DIPLOMACY_COOPERATIVE, DIPLOMACY_CLOSED, DIPLOMACY_NEUTRAL,
        MONSTER_INCIDENT_OBSERVED, MONSTER_RESPONDERS_RECORDED,
        MONSTER_INFESTATION_OBSERVED, MONSTER_EVACUATION_OBSERVED, MONSTER_DISASTER_OBSERVED,
        MONSTER_CONTAINMENT_OBSERVED, MONSTER_RECLAMATION_OBSERVED,
        MONSTER_RECOVERY_OBSERVED, MONSTER_RESOLUTION_OBSERVED,
        STORY_DEFENSE_ACCEPTED, STORY_DEFENSE_COMPLETED, STORY_DEFENSE_ABANDONED,
        AWAKENING_WITNESSED_PRIVATE,
        GUILD_FUNCTIONAL_OBSERVED, ASSOCIATION_STAFFED_OBSERVED,
        ACADEMY_STAFFED_OBSERVED, MARKET_TRADE_OBSERVED,
        GUILD_COOPERATION_OBSERVED, GUILD_CONTEST_OBSERVED,
        STORY_SCOUT_ACCEPTED, STORY_SCOUT_COMPLETED, STORY_SCOUT_ABANDONED,
        STORY_RECOVERY_ACCEPTED, STORY_RECOVERY_COMPLETED, STORY_RECOVERY_ABANDONED,
        STORY_CASE_AVAILABLE, STORY_CASE_ACCEPTED, STORY_CASE_FUNDED, STORY_CASE_COMPLETED, STORY_CASE_ABANDONED,
        CITY_GATE_BREAK_REPORTED, CITY_ESCAPE_REPORTED, CITY_FIRE_REPORTED, CITY_ACCIDENT_REPORTED,
        CITY_EVACUATION_OBSERVED, CITY_RESPONSE_OBSERVED, CITY_RECOVERY_OBSERVED, CITY_CLOSED_OBSERVED,
        CITY_REPAIR_STARTED, CITY_REPAIR_PARTIAL, CITY_REPAIR_COMPLETED, CITY_MEMORIAL_INSTALLED,
        HUNTER_MEMORIAL_INSTALLED, CITY_REPAIR_NEEDED,
        STORY_CITY_AID_ACCEPTED, STORY_CITY_AID_COMPLETED, STORY_CITY_AID_ABANDONED,
        STORY_CITY_REPAIR_ACCEPTED, STORY_CITY_REPAIR_COMPLETED, STORY_CITY_REPAIR_ABANDONED,
        STORY_CITY_RESCUE_ACCEPTED, STORY_CITY_RESCUE_DISPATCHED, STORY_CITY_RESCUE_COMPLETED, STORY_CITY_RESCUE_ABANDONED,
        GENERATED_HUNTER_BACKGROUND, GENERATED_GUILD_BACKGROUND, GENERATED_INSTITUTION_BACKGROUND,
        HUNTER_INDUSTRY_OBSERVED
    }
    public enum Result { ADDED, DUPLICATE, CONFLICT, MISSING_CAUSE, FULL }
    public enum Offer { QUEUED, ALREADY_QUEUED, ALREADY_RECORDED, CONFLICT, FULL }
    public record Drain(int examined, int recorded, int waiting, int invalid, boolean archiveFull) {}
    private static final Comparator<Event> CHRONOLOGICAL =
            Comparator.comparingLong(Event::cycle).thenComparing(Event::id);

    public record Event(UUID id, long cycle, UUID region, Kind kind, Origin origin,
                        Visibility visibility, List<UUID> subjects, List<UUID> causes) {
        public Event {
            Objects.requireNonNull(id); Objects.requireNonNull(region);
            Objects.requireNonNull(kind); Objects.requireNonNull(origin);
            Objects.requireNonNull(visibility);
            subjects = checkedLinks(subjects);
            causes = checkedLinks(causes);
            if (causes.contains(id)) throw new IllegalArgumentException("Self cause");
            if (kind == Kind.AWAKENING_WITNESSED_PRIVATE &&
                    (origin != Origin.COMMITTED || visibility != Visibility.PRIVATE ||
                            subjects.size() != 1 || !causes.isEmpty()))
                throw new IllegalArgumentException("Invalid private awakening evidence");
            if (kind == Kind.STORY_DEFENSE_ACCEPTED || kind == Kind.STORY_DEFENSE_COMPLETED ||
                    kind == Kind.STORY_DEFENSE_ABANDONED) {
                int subjectCount = kind == Kind.STORY_DEFENSE_COMPLETED ? 2 : 1;
                if (origin != Origin.COMMITTED || visibility != Visibility.PRIVATE ||
                        subjects.size() != subjectCount || causes.size() != 1)
                    throw new IllegalArgumentException("Invalid private story record");
            }
            if (kind == Kind.STORY_CASE_AVAILABLE) {
                if (origin != Origin.COMMITTED || visibility != Visibility.PRIVATE || subjects.size() != 2 || !causes.isEmpty())
                    throw new IllegalArgumentException("Invalid private investigation context");
            } else if (kind.name().startsWith("STORY_SCOUT_") || kind.name().startsWith("STORY_RECOVERY_") || kind.name().startsWith("STORY_CASE_") || kind.name().startsWith("STORY_CITY_")) {
                boolean evidence = kind == Kind.STORY_SCOUT_COMPLETED || kind == Kind.STORY_RECOVERY_COMPLETED ||
                        kind == Kind.STORY_CASE_FUNDED || kind == Kind.STORY_CASE_COMPLETED ||
                        kind == Kind.STORY_CITY_AID_COMPLETED || kind == Kind.STORY_CITY_REPAIR_COMPLETED ||
                        kind == Kind.STORY_CITY_RESCUE_COMPLETED;
                if (origin != Origin.COMMITTED || visibility != Visibility.PRIVATE ||
                        subjects.size() != (kind == Kind.STORY_CITY_RESCUE_DISPATCHED ? 4 : evidence ? 2 : 1) || causes.size() != (kind == Kind.STORY_RECOVERY_COMPLETED ? 2 : 1))
                    throw new IllegalArgumentException("Invalid private contextual objective");
            }
            if ((kind == Kind.GUILD_COOPERATION_OBSERVED || kind == Kind.GUILD_CONTEST_OBSERVED) &&
                    (origin != Origin.COMMITTED || visibility != Visibility.PUBLIC || (subjects.size() != 2 && !subjects.isEmpty()) || !causes.isEmpty()))
                throw new IllegalArgumentException("Invalid guild relation evidence");
            if (kind == Kind.HUNTER_MEMORIAL_INSTALLED &&
                    (origin != Origin.COMMITTED || visibility != Visibility.PUBLIC ||
                            (subjects.size() != 2 && !subjects.isEmpty()) || (causes.size() != 1 && !causes.isEmpty())))
                throw new IllegalArgumentException("Invalid Hunter memorial receipt");
            boolean generatedContext = generatedFoundingKind(kind);
            boolean historicalTopic = kind.ordinal() <= Kind.PAST_GENERATIONS.ordinal() || generatedContext;
            if ((origin == Origin.BACKSTORY) != historicalTopic)
                throw new IllegalArgumentException("Backstory topic/origin mismatch");
            if (origin == Origin.BACKSTORY && (visibility != Visibility.PUBLIC ||
                    !generatedContext && !subjects.isEmpty()))
                throw new IllegalArgumentException("Backstory cannot assert live actors or private facts");
            if (generatedContext && !subjects.isEmpty() && subjects.size() !=
                    (kind == Kind.GENERATED_GUILD_BACKGROUND ? 2 : 1))
                throw new IllegalArgumentException("Invalid generated founding identity context");
            if (kind == Kind.HUNTER_INDUSTRY_OBSERVED && (origin != Origin.COMMITTED ||
                    visibility != Visibility.PUBLIC || subjects.size() > 1 || !causes.isEmpty()))
                throw new IllegalArgumentException("Invalid committed Hunter industry observation");
        }
    }

    /** A capture gap is a diagnostic, never an invented historical event or acknowledgment. */
    public record CaptureGap(long count, UUID firstSource, long firstCycle) {
        public CaptureGap {
            if (count < 0 || (count == 0 && (firstSource != null || firstCycle != -1)) ||
                    (count > 0 && (firstSource == null || firstCycle < 0)))
                throw new IllegalArgumentException("Invalid capture gap");
        }
        public static CaptureGap none() { return new CaptureGap(0, null, -1); }
    }

    public record Snapshot(int generationVersion, long seed, long startCycle, Era initialEra,
                           boolean migrated, List<UUID> regions, List<Event> events, List<Event> pending,
                           CaptureGap captureGap, long countryRevisionFloor) {
        public Snapshot(int generationVersion, long seed, long startCycle, Era initialEra,
                        boolean migrated, List<UUID> regions, List<Event> events, List<Event> pending,
                        CaptureGap captureGap) {
            this(generationVersion, seed, startCycle, initialEra, migrated, regions, events,
                    pending, captureGap, -1);
        }
        public Snapshot(int generationVersion, long seed, long startCycle, Era initialEra,
                        boolean migrated, List<UUID> regions, List<Event> events, List<Event> pending) {
            this(generationVersion, seed, startCycle, initialEra, migrated, regions, events,
                    pending, CaptureGap.none());
        }
        public Snapshot(int generationVersion, long seed, long startCycle, Era initialEra,
                        boolean migrated, List<UUID> regions, List<Event> events) {
            this(generationVersion, seed, startCycle, initialEra, migrated, regions, events, List.of());
        }
        public Snapshot {
            Objects.requireNonNull(initialEra);
            Objects.requireNonNull(captureGap);
            if (captureGap.count() > 0 && captureGap.firstCycle() < startCycle)
                throw new IllegalArgumentException("Capture gap predates history");
            regions = List.copyOf(regions);
            events = List.copyOf(events);
            pending = List.copyOf(pending);
            if (generationVersion != GENERATION_VERSION || startCycle < 0 || countryRevisionFloor < -1 ||
                    regions.isEmpty() || regions.size() > MAX_REGIONS || events.size() > MAX_EVENTS || pending.size() > MAX_PENDING)
                throw new IllegalArgumentException("Unsupported or oversized chronology");
        }
    }

    private final int version;
    private final long seed;
    private final long startCycle;
    private final Era initialEra;
    private final boolean migrated;
    private final List<UUID> regions;
    private final Set<UUID> regionSet;
    private final Map<UUID, Event> byId = new HashMap<>();
    private final List<Event> insertionOrder = new ArrayList<>();
    private final LinkedHashMap<UUID, Event> pending = new LinkedHashMap<>();
    private final Map<UUID, EnumSet<Kind>> publicMilestones = new HashMap<>();
    private CaptureGap captureGap = CaptureGap.none();
    private long countryRevisionFloor = -1;

    private WorldChronicle(int version, long seed, long startCycle, Era era,
                           boolean migrated, Collection<UUID> regions) {
        if (version != GENERATION_VERSION || startCycle < 0 ||
                regions.isEmpty() || regions.size() > MAX_REGIONS)
            throw new IllegalArgumentException("Invalid chronology initialization");
        this.version = version;
        this.seed = seed;
        this.startCycle = startCycle;
        this.initialEra = Objects.requireNonNull(era);
        this.migrated = migrated;
        var ordered = new TreeSet<>(regions);
        if (ordered.size() != regions.size()) throw new IllegalArgumentException("Duplicate region");
        this.regions = List.copyOf(ordered);
        this.regionSet = Set.copyOf(ordered);
        for (UUID region : ordered) publicMilestones.put(region, EnumSet.noneOf(Kind.class));
    }

    /** Call only after the shared owner-authorized new-world contract is frozen. */
    public static WorldChronicle newWorld(long seed, long startCycle, Era era,
                                          Collection<UUID> regions) {
        return newWorld(seed, seed, startCycle, era, regions);
    }

    /** Country identity and the owner-authorized society seed may be different. */
    public static WorldChronicle newWorld(long seed, long societySeed, long startCycle, Era era,
                                          Collection<UUID> regions) {
        var result = new WorldChronicle(GENERATION_VERSION, seed, startCycle, era, false, regions);
        // Contextual archive topics, not fabricated raids, people, loot or native facts.
        // Retain the generated records in saves; never reroll them on rejoin.
        for (UUID region : result.regions) {
            UUID previous = null;
            for (int i = 0; i < era.ordinal(); i++) {
                Kind kind = Kind.values()[i];
                UUID id = UUID.nameUUIDFromBytes(("huntersgates:history:backstory:" +
                        GENERATION_VERSION + ":" + societySeed + ":" + region + ":" + kind.name())
                        .getBytes(StandardCharsets.UTF_8));
                long years = switch (era) {
                    case FIRST_AWAKENING -> throw new IllegalStateException("No pre-world history");
                    case DEVELOPING -> 1;
                    case ESTABLISHED -> i == 0 ? 8 : 3;
                    case VETERAN -> i == 0 ? 30 : i == 1 ? 18 : 6;
                };
                long distance = years * 365L + Math.floorMod(id.getLeastSignificantBits(), 90);
                var event = new Event(id, startCycle - distance, region, kind, Origin.BACKSTORY,
                        Visibility.PUBLIC, List.of(), previous == null ? List.of() : List.of(previous));
                if (result.insert(event) != Result.ADDED) throw new IllegalStateException("Backstory identity collision");
                previous = id;
            }
        }
        return result;
    }

    /** Existing saves are opt-in, preserve native state and invent no pre-world outcomes. */
    public static WorldChronicle existingWorld(long seed, long nativeCycle, Era confirmedEra,
                                               Collection<UUID> regions) {
        return new WorldChronicle(GENERATION_VERSION, seed, nativeCycle, confirmedEra, true, regions);
    }

    /** Freeze the exact country revision when an owner opts in, including same-day transitions. */
    public static WorldChronicle existingWorld(long seed, long nativeCycle, Era confirmedEra,
                                               Collection<UUID> regions, long countryRevisionFloor) {
        if (countryRevisionFloor < 0) throw new IllegalArgumentException("Missing migration revision");
        WorldChronicle result = existingWorld(seed, nativeCycle, confirmedEra, regions);
        result.countryRevisionFloor = countryRevisionFloor;
        return result;
    }

    public static WorldChronicle restore(Snapshot saved) {
        var result = new WorldChronicle(saved.generationVersion(), saved.seed(), saved.startCycle(),
                saved.initialEra(), saved.migrated(), saved.regions());
        for (Event event : saved.events()) {
            if (result.insert(event) != Result.ADDED)
                throw new IllegalArgumentException("Invalid saved chronology");
        }
        for (Event event : saved.pending()) {
            if (result.enqueue(event) != Offer.QUEUED)
                throw new IllegalArgumentException("Invalid pending chronology");
        }
        result.captureGap = saved.captureGap();
        result.countryRevisionFloor = saved.countryRevisionFloor();
        return result;
    }

    public Snapshot snapshot() {
        return new Snapshot(version, seed, startCycle, initialEra, migrated, regions, insertionOrder, List.copyOf(pending.values()), captureGap, countryRevisionFloor);
    }

    public long startCycle() { return startCycle; }
    public long seed() { return seed; }
    public long countryRevisionFloor() { return countryRevisionFloor; }
    public boolean containsRegion(UUID region) { return regionSet.contains(region); }

    /** Actual archived evidence only. Pending source records are not causal parents yet. */
    public java.util.Optional<Event> archivedEvent(UUID id) {
        return java.util.Optional.ofNullable(byId.get(id));
    }

    /** Server-only source reconciliation; a repeated observation keeps its first retained date. */
    public java.util.Optional<Event> retainedEvent(UUID id) {
        Event event = byId.get(id);
        return java.util.Optional.ofNullable(event == null ? pending.get(id) : event);
    }

    public int pendingCount() { return pending.size(); }
    public int archivedCount() { return insertionOrder.size(); }
    public Event archivedAt(int index) { return insertionOrder.get(index); }
    public List<UUID> regions() { return regions; }
    public CaptureGap captureGap() { return captureGap; }
    public Era initialEra() { return initialEra; }
    public boolean migrated() { return migrated; }

    public static boolean generatedFoundingKind(Kind kind) {
        return kind == Kind.GENERATED_HUNTER_BACKGROUND || kind == Kind.GENERATED_GUILD_BACKGROUND ||
                kind == Kind.GENERATED_INSTITUTION_BACKGROUND;
    }

    /**
     * Link the persisted founding plan to identities only after their native owner
     * really creates them. The adapter authenticates that saved plan and owner.
     * This is generated context, never a live achievement or institution milestone.
     */
    public Result attachGeneratedFoundingContext(Event event) {
        Objects.requireNonNull(event);
        if (migrated || event.origin() != Origin.BACKSTORY || !generatedFoundingKind(event.kind()) ||
                event.subjects().size() != (event.kind() == Kind.GENERATED_GUILD_BACKGROUND ? 2 : 1))
            throw new IllegalArgumentException("Not authenticated generated founding context");
        return insert(event);
    }

    /**
     * Record an explicit gap if a native publication cannot be retained.
     * Native activity must continue even when the historical archive is full.
     * The count is of failed capture attempts, not a count of proven lost events.
     */
    public void noteCaptureFailure(UUID source, long cycle) {
        Objects.requireNonNull(source);
        if (cycle < startCycle) throw new IllegalArgumentException("Capture gap predates history");
        if (captureGap.count() == 0) captureGap = new CaptureGap(1, source, cycle);
        else if (captureGap.count() < Long.MAX_VALUE)
            captureGap = new CaptureGap(captureGap.count() + 1, captureGap.firstSource(), captureGap.firstCycle());
    }

    /** Prefer durable queue, but allow immediate independent observations when only the inbox is full. */
    public Offer capture(Event event) {
        Offer offer = enqueue(event);
        if (offer != Offer.FULL) return offer;
        Result result = observe(event);
        return switch (result) {
            case ADDED, DUPLICATE -> Offer.ALREADY_RECORDED;
            case CONFLICT -> Offer.CONFLICT;
            case FULL, MISSING_CAUSE -> Offer.FULL;
        };
    }

    /**
     * Accept an authenticated source event into the same durable save as the
     * chronology. A producer may acknowledge QUEUED only with its own
     * transaction's persistence; FULL/CONFLICT must retain the source.
     */
    public Offer enqueue(Event event) {
        validateLive(event);
        Event recorded = byId.get(event.id());
        if (recorded != null) return recorded.equals(event) ? Offer.ALREADY_RECORDED : Offer.CONFLICT;
        Event previous = pending.get(event.id());
        if (previous != null) return previous.equals(event) ? Offer.ALREADY_QUEUED : Offer.CONFLICT;
        if (pending.size() >= MAX_PENDING) return Offer.FULL;
        pending.put(event.id(), event);
        return Offer.QUEUED;
    }

    /** Bounded round-robin retry; dependency-blocked or invalid records stay retained. */
    public Drain drain(int budget) {
        if (budget < 1 || budget > MAX_DRAIN_BUDGET)
            throw new IllegalArgumentException("Invalid history drain budget");
        int examined = 0, recorded = 0, waiting = 0, invalid = 0;
        boolean full = false;
        int count = Math.min(budget, pending.size());
        for (int i = 0; i < count; i++) {
            Event event = pending.firstEntry().getValue();
            examined++;
            Result result;
            try { result = insert(event); }
            catch (IllegalArgumentException badCause) {
                invalid++;
                pending.remove(event.id());
                pending.put(event.id(), event);
                continue;
            }
            if (result == Result.FULL) { full = true; break; }
            pending.remove(event.id());
            if (result == Result.ADDED || result == Result.DUPLICATE) {
                recorded++;
            } else {
                if (result == Result.MISSING_CAUSE) waiting++;
                else invalid++;
                pending.put(event.id(), event);
            }
        }
        return new Drain(examined, recorded, waiting, invalid, full);
    }

    private void validateLive(Event event) {
        Objects.requireNonNull(event);
        if (event.origin() == Origin.BACKSTORY)
            throw new IllegalArgumentException("Backstory can only be initialized");
        if ((event.kind() == Kind.GUILD_COOPERATION_OBSERVED || event.kind() == Kind.GUILD_CONTEST_OBSERVED) && event.subjects().size() != 2)
            throw new IllegalArgumentException("Cannot queue a redacted guild signal");
        if (event.kind() == Kind.HUNTER_INDUSTRY_OBSERVED && event.subjects().size() != 1)
            throw new IllegalArgumentException("Cannot queue industrial activity without its native receipt");
        if (event.kind() == Kind.HUNTER_MEMORIAL_INSTALLED &&
                (event.subjects().size() != 2 || event.causes().size() != 1))
            throw new IllegalArgumentException("Cannot queue redacted Hunter memorial evidence");
        if (!regionSet.contains(event.region()) || event.cycle() < startCycle)
            throw new IllegalArgumentException("Event outside its chronology");
    }

    /** Not a network or command endpoint. The caller must authenticate the source first. */
    public Result observe(Event event) {
        validateLive(event);
        Event queued = pending.get(event.id());
        if (queued != null && !queued.equals(event)) return Result.CONFLICT;
        Result result = insert(event);
        if (queued != null && (result == Result.ADDED || result == Result.DUPLICATE))
            pending.remove(event.id());
        return result;
    }

    private Result insert(Event event) {
        if (!regionSet.contains(event.region())) throw new IllegalArgumentException("Unknown region");
        if (generatedFoundingKind(event.kind()) && event.subjects().size() !=
                (event.kind() == Kind.GENERATED_GUILD_BACKGROUND ? 2 : 1))
            throw new IllegalArgumentException("Cannot archive a redacted generated founding identity");
        if (event.kind() == Kind.HUNTER_INDUSTRY_OBSERVED && event.subjects().size() != 1)
            throw new IllegalArgumentException("Cannot archive industrial activity without its native receipt");
        if (event.kind() == Kind.HUNTER_MEMORIAL_INSTALLED &&
                (event.subjects().size() != 2 || event.causes().size() != 1))
            throw new IllegalArgumentException("Cannot archive redacted Hunter memorial evidence");
        if ((event.kind() == Kind.GUILD_COOPERATION_OBSERVED || event.kind() == Kind.GUILD_CONTEST_OBSERVED) && event.subjects().size() != 2)
            throw new IllegalArgumentException("Cannot archive a redacted guild signal");
        if (event.origin() == Origin.BACKSTORY ?
                (migrated || event.cycle() >= startCycle) : event.cycle() < startCycle)
            throw new IllegalArgumentException("Event outside its chronology");
        Event existing = byId.get(event.id());
        if (existing != null) return existing.equals(event) ? Result.DUPLICATE : Result.CONFLICT;
        for (UUID cause : event.causes()) {
            Event prior = byId.get(cause);
            if (prior == null) return Result.MISSING_CAUSE;
            if (prior.cycle() > event.cycle() ||
                    (event.origin() == Origin.COMMITTED && prior.origin() == Origin.RUMOR))
                throw new IllegalArgumentException("Invalid causal order or provenance");
        }
        if (insertionOrder.size() == MAX_EVENTS) return Result.FULL;
        insertionOrder.add(event);
        byId.put(event.id(), event);
        if (isPublicMilestone(event))
            publicMilestones.get(event.region()).add(event.kind());
        return Result.ADDED;
    }

    public static boolean individualAchievement(Kind kind) {
        return kind == Kind.HUNTER_ACHIEVEMENT || kind == Kind.HUNTER_RAID_CLEAR ||
                kind == Kind.HUNTER_RESCUE || kind == Kind.HUNTER_DISCOVERY;
    }

    /** A recognition claim is not a regional milestone without disclosed actor-linked proof. */
    private boolean isPublicMilestone(Event event) {
        if (event.origin() != Origin.COMMITTED || event.visibility() != Visibility.PUBLIC) return false;
        if (event.kind() == Kind.MONSTER_RESOLUTION_OBSERVED) {
            if (event.causes().size() != 1 || !event.subjects().isEmpty()) return false;
            Event root = byId.get(event.causes().getFirst());
            return root != null && root.kind() == Kind.MONSTER_INCIDENT_OBSERVED &&
                    root.origin() == Origin.COMMITTED && root.visibility() == Visibility.PUBLIC &&
                    root.region().equals(event.region()) && root.subjects().isEmpty();
        }
        if (event.kind() != Kind.LEGEND_RECOGNIZED) return true;
        if (event.subjects().size() != 1) return false;
        return event.causes().stream().map(byId::get).anyMatch(cause ->
                cause != null && cause.origin() == Origin.COMMITTED &&
                cause.visibility() == Visibility.PUBLIC && individualAchievement(cause.kind()) &&
                cause.subjects().equals(event.subjects()) && cause.cycle() <= event.cycle());
    }

    /** Regional recognition only; thresholds provisional, no date-based promotion. */
    public Era recognizedEra(UUID region) {
        EnumSet<Kind> milestones = publicMilestones.get(region);
        if (milestones == null) throw new IllegalArgumentException("Unknown region");
        Era era = initialEra;
        if (era == Era.FIRST_AWAKENING && milestones.contains(Kind.AWAKENING) &&
                either(milestones, Kind.GUILD_FORMED, Kind.GUILD_FUNCTIONAL_OBSERVED) &&
                either(milestones, Kind.ASSOCIATION_FORMED, Kind.ASSOCIATION_STAFFED_OBSERVED)) era = Era.DEVELOPING;
        if (era == Era.DEVELOPING &&
                either(milestones, Kind.ACADEMY_OPENED, Kind.ACADEMY_STAFFED_OBSERVED) &&
                either(milestones, Kind.MARKET_ESTABLISHED, Kind.MARKET_TRADE_OBSERVED)) era = Era.ESTABLISHED;
        if (era == Era.ESTABLISHED && milestones.containsAll(Set.of(Kind.SUCCESSION, Kind.LEGEND_RECOGNIZED)) &&
                either(milestones, Kind.CRISIS_RECOVERED, Kind.MONSTER_RESOLUTION_OBSERVED)) era = Era.VETERAN;
        return era;
    }

    private static boolean either(Set<Kind> facts, Kind one, Kind other) {
        return facts.contains(one) || facts.contains(other);
    }

    /** First verified public event for a regional milestone; no second fabricated event. */
    public boolean hasMilestone(UUID region, Kind kind) {
        var milestones = publicMilestones.get(Objects.requireNonNull(region));
        if (milestones == null) throw new IllegalArgumentException("Unknown region");
        return milestones.contains(Objects.requireNonNull(kind));
    }

    /** First verified public event for a regional milestone; no second fabricated event. */
    public java.util.Optional<Event> milestone(UUID region, Kind kind) {
        if (!regionSet.contains(region)) throw new IllegalArgumentException("Unknown region");
        return insertionOrder.stream().filter(e -> e.region().equals(region) &&
                e.kind() == kind && isPublicMilestone(e)).min(CHRONOLOGICAL).map(this::publicEvent);
    }

    /** Default public archive is anonymous until a current actor disclosure policy is supplied. */
    public List<Event> publicPage(int offset, int limit) {
        return publicPage(offset, limit, id -> false);
    }

    /** Never serialize the internal snapshot to a client. */
    public List<Event> publicPage(int offset, int limit, Predicate<UUID> mayDisclose) {
        Objects.requireNonNull(mayDisclose);
        if (offset < 0 || offset > MAX_EVENTS || limit < 1 || limit > PAGE_SIZE)
            throw new IllegalArgumentException("Invalid archive page");
        return insertionOrder.stream().filter(e -> e.visibility() == Visibility.PUBLIC)
                .sorted(CHRONOLOGICAL).skip(offset).limit(limit).map(e -> publicEvent(e, mayDisclose)).toList();
    }

    private Event publicEvent(Event event) {
        return publicEvent(event, id -> false);
    }

    private Event publicEvent(Event event, Predicate<UUID> mayDisclose) {
        boolean allVisible = event.subjects().stream().allMatch(mayDisclose);
        var visibleCauses = allVisible ? event.causes().stream()
                .filter(id -> {
                    Event cause = byId.get(id);
                    return cause.visibility() == Visibility.PUBLIC &&
                            cause.subjects().stream().allMatch(mayDisclose);
                }).toList() : List.<UUID>of();
        return new Event(event.id(), event.cycle(), event.region(), event.kind(), event.origin(),
                event.visibility(), allVisible ? event.subjects() : List.of(), visibleCauses);
    }

    private static List<UUID> checkedLinks(List<UUID> links) {
        links = List.copyOf(links);
        if (links.size() > MAX_LINKS || new HashSet<>(links).size() != links.size())
            throw new IllegalArgumentException("Too many or duplicate links");
        return links;
    }
}
