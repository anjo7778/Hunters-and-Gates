package com.huntersandgates.story.quest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Pure, bounded evidence ledger. Only the server encounter owner supplies observations. */
public record QuestProgress(int schema, UUID owner, long revision, boolean started, int slot, int chapter,
                            Phase phase, Route route, Faction faction, Ending ending,
                            List<Actor> actors, List<ChapterRecord> history, Run run) {
    public static final int SCHEMA = 1, MAX_SLOTS = 4096, CHAPTERS = 7;
    public enum Phase { READY, ACTIVE, WITHDRAWN, CLEARED, ENDED }
    public enum Route { UNDECIDED, RESCUE, RESEARCH }
    public enum Faction { UNDECIDED, WARDENS, SEEKERS }
    public enum Ending { UNDECIDED, GUARDIAN, SEEKER, VANGUARD }
    public enum NativeProof { NONE, INITIAL_SYSTEM_RECORD, RETURN_TRIAL_RECORD, DECLINED_SELECTION_RECORD }
    public enum Status { PRESENT, SAFE, LOST, MISSING }
    public enum Role {
        SCOUT("Mara Vale", "expedition_lead"), ARCHIVIST("Ivo Ren", "association"), WARDEN("Sera Holt", "expedition_lead");
        private final String name, profile;
        Role(String name, String profile) { this.name = name; this.profile = profile; }
        public String displayName() { return name; }
        public String profile() { return "huntersgates:" + profile; }
    }
    public record Actor(Role role, UUID id, Status status, int trust) {
        public Actor {
            Objects.requireNonNull(role); Objects.requireNonNull(id); Objects.requireNonNull(status);
            if (trust < 0 || trust > 4) throw new IllegalArgumentException("Actor trust outside narrative bounds");
        }
        public boolean living() { return status == Status.PRESENT || status == Status.SAFE; }
    }
    public record Run(UUID id, int chapter, List<UUID> enemies, List<UUID> defeated, List<UUID> participants,
                      List<UUID> escorted, List<UUID> rescued, int sites, NativeProof nativeProof) {
        public Run {
            Objects.requireNonNull(id); Objects.requireNonNull(nativeProof);
            enemies = ids(enemies, 12); defeated = ids(defeated, 12); participants = ids(participants, 3);
            escorted = ids(escorted, 3); rescued = ids(rescued, 3);
            if (chapter < 0 || chapter >= CHAPTERS || sites < 0 || sites > 15 || enemies.isEmpty()
                    || !enemies.containsAll(defeated) || !participants.containsAll(escorted) || !escorted.containsAll(rescued)
                    || !java.util.Collections.disjoint(enemies, participants)
                    || (chapter == 1) != (nativeProof != NativeProof.NONE))
                throw new IllegalArgumentException("Invalid quest attempt evidence");
        }
    }
    public record ChapterRecord(int chapter, long worldDay, UUID attempt, NativeProof nativeProof,
                                Route route, Faction faction, Ending ending, int defeated, int sites,
                                List<UUID> rescued, List<UUID> lost, List<UUID> missing) {
        public ChapterRecord {
            Objects.requireNonNull(attempt); Objects.requireNonNull(nativeProof); Objects.requireNonNull(route);
            Objects.requireNonNull(faction); Objects.requireNonNull(ending);
            rescued = ids(rescued, 3); lost = ids(lost, 3); missing = ids(missing, 3);
            if (chapter < 0 || chapter >= CHAPTERS || worldDay < 0 || defeated < 1 || defeated > 12 || sites < 1 || sites > 4
                    || (chapter == 1) != (nativeProof != NativeProof.NONE)
                    || !java.util.Collections.disjoint(rescued, lost) || !java.util.Collections.disjoint(rescued, missing)
                    || !java.util.Collections.disjoint(lost, missing)) throw new IllegalArgumentException("Invalid chapter receipt");
        }
    }

    public QuestProgress {
        Objects.requireNonNull(owner); Objects.requireNonNull(phase); Objects.requireNonNull(route);
        Objects.requireNonNull(faction); Objects.requireNonNull(ending);
        actors = List.copyOf(actors); history = List.copyOf(history);
        if (schema != SCHEMA || revision < 0 || revision == Long.MAX_VALUE || chapter < 0 || chapter >= CHAPTERS
                || slot < -1 || slot >= MAX_SLOTS || actors.size() > 3 || history.size() > CHAPTERS
                || actors.stream().map(Actor::id).distinct().count() != actors.size()
                || actors.stream().map(Actor::role).distinct().count() != actors.size())
            throw new IllegalArgumentException("Invalid quest state");
        if (!started && (slot != -1 || chapter != 0 || phase != Phase.READY || route != Route.UNDECIDED
                || revision != 0 || faction != Faction.UNDECIDED || ending != Ending.UNDECIDED || run != null || !actors.isEmpty() || !history.isEmpty()))
            throw new IllegalArgumentException("Unstarted quest contains progress");
        if (started && slot < 0) throw new IllegalArgumentException("Started quest needs an owned world slot");
        if (phase == Phase.READY && run != null || phase == Phase.ENDED && chapter != CHAPTERS - 1
                || actors.stream().anyMatch(a -> a.id.equals(owner) || a.role.ordinal() + 2 > chapter)
                || history.stream().map(ChapterRecord::attempt).distinct().count() != history.size())
            throw new IllegalArgumentException("Quest identity or phase is inconsistent");
        if (history.size() != (phase == Phase.ENDED ? CHAPTERS : chapter))
            throw new IllegalArgumentException("Chapter history is not contiguous");
        for (int i = 0; i < history.size(); i++) {
            var receipt = history.get(i);
            if (receipt.chapter != i || receipt.defeated != enemiesFor(i, receipt.route, receipt.faction, receipt.ending)
                    || receipt.sites != sitesFor(i, receipt.route, receipt.faction, receipt.ending))
                throw new IllegalArgumentException("Chapter receipt does not meet its operation");
            var known = actors.stream().map(Actor::id).toList();
            if (!known.containsAll(receipt.rescued) || !known.containsAll(receipt.lost) || !known.containsAll(receipt.missing))
                throw new IllegalArgumentException("Receipt cites an unknown actor");
        }
        if ((phase == Phase.ACTIVE || phase == Phase.WITHDRAWN || phase == Phase.CLEARED || phase == Phase.ENDED) && run == null)
            throw new IllegalArgumentException("Quest phase needs a real attempt");
        if (run != null) {
            if (run.chapter != chapter || run.enemies.size() != enemiesFor(chapter, route, faction, ending)
                    || (run.sites & ~siteMask(chapter, route, faction, ending)) != 0
                    || !actors.stream().map(Actor::id).toList().containsAll(run.participants) || run.enemies.contains(owner)
                    || !new HashSet<>(participantsFor(chapter, actors)).equals(new HashSet<>(run.participants))
                    || chapter >= 2 && actors.stream().noneMatch(a -> a.role == Role.SCOUT)
                    || chapter >= 3 && actors.stream().noneMatch(a -> a.role == Role.ARCHIVIST)
                    || chapter >= 4 && actors.stream().noneMatch(a -> a.role == Role.WARDEN))
                throw new IllegalArgumentException("Attempt belongs to another operation");
            if ((phase == Phase.CLEARED || phase == Phase.ENDED) && !objectivesMet(run, actors, route, faction, ending))
                throw new IllegalArgumentException("Cleared quest lacks physical evidence");
        }
        if (chapter >= 2 && phase != Phase.READY && route == Route.UNDECIDED
                || chapter > 2 && route == Route.UNDECIDED || chapter >= 5 && phase != Phase.READY && faction == Faction.UNDECIDED
                || chapter > 5 && faction == Faction.UNDECIDED || chapter == 6 && phase != Phase.READY && ending == Ending.UNDECIDED)
            throw new IllegalArgumentException("Operation lacks its authored decision");
    }

    public static QuestProgress empty(UUID owner) {
        return new QuestProgress(SCHEMA, owner, 0, false, -1, 0, Phase.READY, Route.UNDECIDED,
                Faction.UNDECIDED, Ending.UNDECIDED, List.of(), List.of(), null);
    }
    public QuestProgress start(int slot) {
        if (started) return this;
        return next(true, slot, chapter, phase, route, faction, ending, actors, history, null);
    }
    public QuestProgress choose(String choice) {
        if (!started || phase != Phase.READY || run != null) return this;
        if (chapter == 2 && route == Route.UNDECIDED && (choice.equals("RESCUE") || choice.equals("RESEARCH")))
            return next(true, slot, chapter, phase, Route.valueOf(choice), faction, ending, actors, history, null);
        if (chapter == 5 && faction == Faction.UNDECIDED && (choice.equals("WARDENS") || choice.equals("SEEKERS")))
            return next(true, slot, chapter, phase, route, Faction.valueOf(choice), ending, actors, history, null);
        if (chapter == 6 && ending == Ending.UNDECIDED && (choice.equals("GUARDIAN") || choice.equals("SEEKER") || choice.equals("VANGUARD")))
            return next(true, slot, chapter, phase, route, faction, Ending.valueOf(choice), actors, history, null);
        return this;
    }
    public boolean hasDecision() {
        return (chapter != 2 || route != Route.UNDECIDED) && (chapter != 5 || faction != Faction.UNDECIDED)
                && (chapter != 6 || ending != Ending.UNDECIDED);
    }
    /** Actors must already exist in the real server world before their identities enter the ledger. */
    public QuestProgress begin(UUID attempt, List<UUID> enemies, List<Actor> observedActors, List<UUID> participants, NativeProof nativeProof) {
        if (!started || !hasDecision() || phase != Phase.READY && phase != Phase.WITHDRAWN)
            throw new IllegalStateException("Operation cannot begin");
        for (var actor : actors) {
            var replacement = observedActors.stream().filter(a -> a.id.equals(actor.id)).findFirst().orElseThrow();
            if (replacement.role != actor.role || !actor.living() && replacement.status != actor.status)
                throw new IllegalArgumentException("An attempt cannot resurrect or replace an actor");
        }
        var attemptState = new Run(attempt, chapter, enemies, List.of(), participants, List.of(), List.of(), 0, nativeProof);
        return next(true, slot, chapter, Phase.ACTIVE, route, faction, ending, observedActors, history, attemptState);
    }
    public QuestProgress resume() {
        return phase == Phase.WITHDRAWN ? next(true, slot, chapter, Phase.ACTIVE, route, faction, ending, actors, history, run) : this;
    }
    public QuestProgress withdraw() {
        return phase == Phase.ACTIVE ? next(true, slot, chapter, Phase.WITHDRAWN, route, faction, ending, actors, history, run) : this;
    }
    public QuestProgress defeated(UUID entity) {
        if (phase != Phase.ACTIVE || !run.enemies.contains(entity) || run.defeated.contains(entity)) return this;
        var defeated = append(run.defeated, entity);
        return observed(new Run(run.id, chapter, run.enemies, defeated, run.participants, run.escorted, run.rescued, run.sites, run.nativeProof), actors);
    }
    public QuestProgress inspect(int site) {
        if (phase != Phase.ACTIVE || site < 0 || site >= requiredSites() || (run.sites & 1 << site) != 0) return this;
        return observed(new Run(run.id, chapter, run.enemies, run.defeated, run.participants, run.escorted, run.rescued,
                run.sites | 1 << site, run.nativeProof), actors);
    }
    public QuestProgress escort(UUID entity) {
        if (phase != Phase.ACTIVE || !run.participants.contains(entity) || run.escorted.contains(entity)
                || actors.stream().noneMatch(a -> a.id.equals(entity) && a.living())) return this;
        return observed(new Run(run.id, chapter, run.enemies, run.defeated, run.participants, append(run.escorted, entity),
                run.rescued, run.sites, run.nativeProof), actors);
    }
    public QuestProgress rescued(UUID entity) {
        if (phase != Phase.ACTIVE || !run.escorted.contains(entity) || run.rescued.contains(entity)
                || actors.stream().noneMatch(a -> a.id.equals(entity) && a.living())) return this;
        var people = actors.stream().map(a -> a.id.equals(entity) ? new Actor(a.role, a.id, Status.SAFE, a.trust) : a).toList();
        return observed(new Run(run.id, chapter, run.enemies, run.defeated, run.participants, run.escorted,
                append(run.rescued, entity), run.sites, run.nativeProof), people);
    }
    /** Missing is not a death receipt. It preserves identity and never manufactures a rescue or resurrection. */
    public QuestProgress actorUnavailable(UUID entity, Status unavailable) {
        if (unavailable != Status.LOST && unavailable != Status.MISSING) throw new IllegalArgumentException("Not an absence outcome");
        if (!started || actors.stream().noneMatch(a -> a.id.equals(entity) && a.living())) return this;
        var people = actors.stream().map(a -> a.id.equals(entity) ? new Actor(a.role, a.id, unavailable, a.trust) : a).toList();
        Run updated = run;
        if (phase != Phase.ENDED && run != null && run.rescued.contains(entity)) updated = new Run(run.id, chapter, run.enemies, run.defeated,
                run.participants, run.escorted, run.rescued.stream().filter(id -> !id.equals(entity)).toList(), run.sites, run.nativeProof);
        return phase == Phase.ACTIVE ? observed(updated, people) : next(true, slot, chapter, phase, route, faction, ending, people, history, updated);
    }
    /** The button can archive an already proved operation; it cannot supply objective evidence. */
    public QuestProgress advance(long worldDay) {
        if (phase != Phase.CLEARED || worldDay < 0) return this;
        var lost = actors.stream().filter(a -> run.participants.contains(a.id) && a.status == Status.LOST).map(Actor::id).toList();
        var missing = actors.stream().filter(a -> run.participants.contains(a.id) && a.status == Status.MISSING).map(Actor::id).toList();
        var record = new ChapterRecord(chapter, worldDay, run.id, run.nativeProof, route, faction, ending,
                run.defeated.size(), Integer.bitCount(run.sites), run.rescued, lost, missing);
        var records = append(history, record);
        var people = actors.stream().map(a -> run.rescued.contains(a.id)
                ? new Actor(a.role, a.id, a.status, Math.min(4, a.trust + (route == Route.RESCUE ? 2 : 1))) : a).toList();
        return next(true, slot, chapter == CHAPTERS - 1 ? chapter : chapter + 1,
                chapter == CHAPTERS - 1 ? Phase.ENDED : Phase.READY, route, faction, ending, people, records,
                chapter == CHAPTERS - 1 ? run : null);
    }
    public int requiredEnemies() { return enemiesFor(chapter, route, faction, ending); }
    public int requiredSites() { return sitesFor(chapter, route, faction, ending); }
    public static List<UUID> participantsFor(int chapter, List<Actor> actors) {
        return actors.stream().filter(a -> chapter == 2 && a.role == Role.SCOUT || chapter == 3 && a.role == Role.ARCHIVIST || chapter == 4)
                .map(Actor::id).toList();
    }
    public static int enemiesFor(int chapter, Route route, Faction faction, Ending ending) {
        int base = CampaignQuestCatalog.chapter(chapter).enemies();
        return base + (chapter == 2 && route == Route.RESEARCH ? 2 : 0)
                + (chapter == 5 && faction == Faction.SEEKERS ? 2 : 0)
                + (chapter == 6 && ending == Ending.VANGUARD ? 2 : 0);
    }
    public static int sitesFor(int chapter, Route route, Faction faction, Ending ending) {
        if (chapter == 6) return ending == Ending.SEEKER ? 4 : ending == Ending.VANGUARD ? 2 : 3;
        return CampaignQuestCatalog.chapter(chapter).sites() + (chapter == 2 && route == Route.RESEARCH ? 1 : 0)
                + (chapter == 5 && faction == Faction.SEEKERS ? 1 : 0);
    }
    private static int siteMask(int chapter, Route route, Faction faction, Ending ending) { return (1 << sitesFor(chapter, route, faction, ending)) - 1; }
    private static boolean objectivesMet(Run r, List<Actor> actors, Route route, Faction faction, Ending ending) {
        return r.defeated.size() == r.enemies.size() && r.sites == siteMask(r.chapter, route, faction, ending)
                && r.participants.stream().allMatch(id -> r.rescued.contains(id) || actors.stream()
                    .anyMatch(a -> a.id.equals(id) && (a.status == Status.LOST || a.status == Status.MISSING)));
    }
    private QuestProgress observed(Run evidence, List<Actor> people) {
        return next(true, slot, chapter, objectivesMet(evidence, people, route, faction, ending) ? Phase.CLEARED : Phase.ACTIVE,
                route, faction, ending, people, history, evidence);
    }
    private QuestProgress next(boolean started, int slot, int chapter, Phase phase, Route route, Faction faction, Ending ending,
                               List<Actor> actors, List<ChapterRecord> history, Run run) {
        return new QuestProgress(SCHEMA, owner, revision + 1, started, slot, chapter, phase, route, faction, ending, actors, history, run);
    }
    private static List<UUID> ids(List<UUID> values, int bound) {
        var result = List.copyOf(values);
        if (result.size() > bound || new HashSet<>(result).size() != result.size()) throw new IllegalArgumentException("Unbounded or duplicate quest identities");
        return result;
    }
    private static <T> List<T> append(List<T> before, T value) { var values = new ArrayList<>(before); values.add(value); return List.copyOf(values); }
}
