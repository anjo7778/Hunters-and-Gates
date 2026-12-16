package com.huntersandgates.society.civic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.policy.PowerHolder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Optional;

/** Public civil records around native identities. This ledger never owns strength, money, equipment or XP. */
public final class CivicState {
    // Runtime-only observer; native civic persistence and transactions remain authoritative.
    private transient java.util.function.Consumer<News> historyPublisher;
    public void bindHistoryPublisher(java.util.function.Consumer<News> observer) {
        historyPublisher = observer;
    }
    private transient java.util.function.Consumer<HistoryFact> historyFactPublisher;
    public enum HistoryFactKind { RAID_CLEAR, RESCUE, DISCOVERY, RANK_CHANGE, RETIREMENT, DEATH }
    /** Public, committed civic fact; no names, strength, private power or System fields. */
    public record HistoryFact(UUID source, UUID hunter, int country, long cycle,
                              HistoryFactKind kind, long committedTotal) {
        public HistoryFact {
            Objects.requireNonNull(source); Objects.requireNonNull(hunter); Objects.requireNonNull(kind);
            validCountry(country);
            if (cycle < 0 || committedTotal < 0) invalid("Invalid historical fact");
        }
    }
    public void bindHistoryFactPublisher(java.util.function.Consumer<HistoryFact> observer) {
        historyFactPublisher = observer;
    }
    private void historyFact(UUID source, Registration person, int country, long cycle,
                             HistoryFactKind kind, long total) {
        if (historyFactPublisher == null || person.concealed() ||
                person.status() == LicenseStatus.UNREGISTERED) return;
        try {
            historyFactPublisher.accept(new HistoryFact(source, person.id(), country, cycle, kind, total));
        } catch (RuntimeException failure) {
            com.mojang.logging.LogUtils.getLogger().error("World history fact observer failed; civic transaction retained", failure);
        }
    }
    public static final int MAX_PEOPLE = 16_384, MAX_EVENTS = 8192, MAX_CASES = 2048, MAX_NEWS = 512;
    public static final int MAX_AUTHORITY_DISCLOSURES = com.huntersandgates.policy.AuthorityLedger.MAX_FRAGMENTS;
    public static final int MAX_BYTES = 64 * 1024 * 1024;
    private static final List<String> RANKS = List.of("E","D","C","B","A","S","SS","SSS","EX","X","GOD");
    static final Gson JSON = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();
    // Preserve streaming serialization of the large existing civic domain instead of
    // building an entire second JSON tree merely to omit an empty extension.
    private static final Gson LEGACY_JSON = writer(3);
    private static final Gson AUTHORITY_JSON = writer(4);
    private static final Gson SOLO_JSON = writer(5);
    private static Gson writer(int version) {
        return new GsonBuilder().disableHtmlEscaping().serializeNulls()
            .addSerializationExclusionStrategy(new com.google.gson.ExclusionStrategy() {
                public boolean shouldSkipField(com.google.gson.FieldAttributes field) {
                    return field.getDeclaringClass() == Saved.class && (field.getName().equals("sDefeats")
                            || version<5 && field.getName().equals("soloS")
                            || version<4 && field.getName().equals("authorityDisclosures"));
                }
                public boolean shouldSkipClass(Class<?> type) { return false; }
            }).create();
    }
    public enum LicenseStatus { UNREGISTERED, ACTIVE, SUSPENDED, RETIRED, DECEASED }
    public enum PublicUse { ALLOWED, LICENSED, EMERGENCY_ONLY }
    public enum Offense { ASSAULT, KILLING, PROPERTY_DAMAGE, UNLICENSED_POWER, THEFT, BRIBERY, ILLEGAL_GATE_ENTRY }
    public enum CaseStatus { REPORTED, INVESTIGATING, WARRANT, DISMISSED, RESOLVED, EXPIRED }
    public enum Source { REPORT, WITNESS, VERIFIED }
    public enum Topic { REGISTRATION, REASSESSMENT, RAID_SUCCESS, RAID_FAILURE, RESCUE, DISCOVERY,
        RETIREMENT, MEMORIAL, MIGRATION, GUILD_LEADERSHIP, WARRANT, CASE_RESOLVED, COUNCIL, COMPETITION }
    public enum Department { REGISTRATION, EVALUATION, RESEARCH, GATES, INVESTIGATIONS,
        EMERGENCY_RESPONSE, MEDICAL, TRAINING, INTELLIGENCE }

    public record Law(int country, boolean requireLicense, boolean recognizeNeutral, PublicUse publicUse,
                      boolean protectProperty, boolean enforceWarrants) {
        public Law { validCountry(country); Objects.requireNonNull(publicUse); }
        public static Law defaults(int country) { return new Law(country, false, true, PublicUse.ALLOWED, true, true); }
    }
    public record Registration(UUID id, boolean player, String name, int country, String rank,
                               LicenseStatus status, boolean concealed, long registeredCycle,
                               long evaluatedCycle, long raids, long rescues, long discoveries,
                               long lastObservedCycle) {
        public Registration {
            Objects.requireNonNull(id); name = text(name, 80); validCountry(country); rank = validRank(rank);
            if (!player && "GOD".equals(rank)) invalid("An NPC Hunter cannot exceed the human rank ceiling");
            Objects.requireNonNull(status);
            if (registeredCycle < 0 || evaluatedCycle < registeredCycle || raids < 0 || rescues < 0
                    || discoveries < 0 || lastObservedCycle < registeredCycle) invalid("Invalid registration");
        }
        Registration observed(String nextName, int nextCountry, String nextRank, LicenseStatus nextStatus, long cycle) {
            return new Registration(id, player, nextName, nextCountry, nextRank, nextStatus, concealed,
                    registeredCycle, rank.equals(nextRank) ? evaluatedCycle : cycle, raids, rescues, discoveries, cycle);
        }
        Registration conceal(boolean value) { return new Registration(id, player, name, country, rank, status,
                value, registeredCycle, evaluatedCycle, raids, rescues, discoveries, lastObservedCycle); }
        Registration achievement(Topic kind) { return new Registration(id, player, name, country, rank, status,
                concealed, registeredCycle, evaluatedCycle,
                kind == Topic.RAID_SUCCESS ? Math.addExact(raids, 1) : raids,
                kind == Topic.RESCUE ? Math.addExact(rescues, 1) : rescues,
                kind == Topic.DISCOVERY ? Math.addExact(discoveries, 1) : discoveries, lastObservedCycle); }
    }
    /** Evidence identifies an observation. It contains no ability, hidden potential, System or private stat fields. */
    public record Evidence(UUID witness, Source source, long cycle) {
        public Evidence { Objects.requireNonNull(witness); Objects.requireNonNull(source); if (cycle < 0) invalid("Invalid evidence time"); }
    }
    public record Investigation(UUID id, UUID subject, int country, Offense offense, long openedCycle,
                                long reviewedCycle, CaseStatus status, UUID investigator,
                                List<Evidence> evidence, long warrantUntil) {
        public Investigation {
            Objects.requireNonNull(id); Objects.requireNonNull(subject); validCountry(country);
            Objects.requireNonNull(offense); Objects.requireNonNull(status); evidence = List.copyOf(evidence);
            if (openedCycle < 0 || reviewedCycle < -1 || evidence.isEmpty() || evidence.size() > 16
                    || warrantUntil < -1 || (status == CaseStatus.WARRANT && warrantUntil < openedCycle)) invalid("Invalid investigation");
            Set<UUID> witnesses = new LinkedHashSet<>();
            for (Evidence item : evidence) if (item.witness().equals(subject) || item.cycle() < openedCycle
                    || !witnesses.add(item.witness())) invalid("Invalid or duplicate witness");
            if(status==CaseStatus.WARRANT&&(investigator==null||reviewedCycle<openedCycle
                    ||evidence.stream().noneMatch(e->e.source()==Source.VERIFIED)
                    &&evidence.stream().filter(e->e.source()==Source.WITNESS).count()<2))invalid("Unsupported civil warrant");
        }
        boolean supported() { return supportedAt(Long.MAX_VALUE); }
        private boolean supportedAt(long cycle) {
            return evidence.stream().anyMatch(e -> e.cycle() <= cycle && e.source() == Source.VERIFIED)
                    || evidence.stream().filter(e -> e.cycle() <= cycle && e.source() == Source.WITNESS).count() >= 2;
        }
        /** Both individual and guild restrictions start at the committed Association review. */
        boolean activeWarrant(long cycle) {
            return status == CaseStatus.WARRANT && reviewedCycle <= cycle && cycle <= warrantUntil
                    && supportedAt(cycle);
        }
        boolean awaitingWork() { return status == CaseStatus.REPORTED && investigator == null; }
        boolean canResolve(long cycle) { return !terminal() && cycle >= openedCycle && cycle >= reviewedCycle; }
        boolean terminal() { return status == CaseStatus.DISMISSED || status == CaseStatus.RESOLVED || status == CaseStatus.EXPIRED; }
    }
    public record News(UUID id, Topic topic, UUID subject, int country, long cycle, String name, String detail,
                       boolean anonymous, boolean verified) {
        public News {
            Objects.requireNonNull(id); Objects.requireNonNull(topic); Objects.requireNonNull(subject);
            validCountry(country); name = text(name, 80); detail = text(detail, 160);
            if (cycle < 0) invalid("Invalid news time");
        }
    }
    public record Office(int country, Department department, List<UUID> staff, long lastWorkedCycle, long completedCases) {
        public Office {
            validCountry(country); Objects.requireNonNull(department); staff = List.copyOf(staff);
            if (staff.size() > 4 || new LinkedHashSet<>(staff).size() != staff.size()
                    || lastWorkedCycle < -1 || completedCases < 0) invalid("Invalid Association office");
        }
    }
    public record Recognition(int issuer, int destination, boolean recognized) {
        public Recognition { validCountry(issuer); validCountry(destination); if (issuer == destination) invalid("Domestic license is already recognized"); }
    }
    public record Memorial(UUID subject, String name, int country, long cycle, long rescues, long raids) {
        public Memorial { Objects.requireNonNull(subject); name = text(name, 80); validCountry(country);
            if (cycle < 0 || rescues < 0 || raids < 0) invalid("Invalid memorial"); }
    }
    public record EventReceipt(UUID id, long cycle) {
        public EventReceipt { Objects.requireNonNull(id); if (cycle < 0) invalid("Invalid receipt"); }
    }
    /** Permanent civic receipt; never stores the private fragment, family, location or custody. */
    record AuthorityDisclosure(UUID event, UUID subject, long cycle) {
        AuthorityDisclosure {
            Objects.requireNonNull(event); Objects.requireNonNull(subject);
            if (event.equals(new UUID(0, 0)) || cycle < 0) invalid("Invalid Authority disclosure");
        }
    }
    public record Council(int country, List<UUID> members, long electedCycle) {
        public Council { validCountry(country); members = List.copyOf(members);
            if (members.size() > 5 || new LinkedHashSet<>(members).size() != members.size()
                    || electedCycle < 0) invalid("Invalid council"); }
    }
    public record CouncilDirective(int country, long cycle, UUID caseId, List<UUID> voters) {
        public CouncilDirective {
            validCountry(country); Objects.requireNonNull(caseId); voters = List.copyOf(voters);
            if (cycle < 0 || voters.size() < 2 || voters.size() > 5 || new LinkedHashSet<>(voters).size() != voters.size()) invalid("Invalid council directive");
        }
    }
    public record PublicProfile(UUID id, String name, int country, String rank, LicenseStatus license,
                                String title, long raids, long rescues, long discoveries) {}
    public record Permit(boolean allowed, String reason) {
        public static Permit allow() { return new Permit(true, "Association authorization accepted."); }
        public static Permit deny(String reason) { return new Permit(false, reason); }
    }
    record Saved(int schema, long revision, int crimeIntensity, List<Law> laws, List<Registration> people,
                 List<Recognition> recognitions, List<Investigation> cases, List<News> news, List<Office> offices,
                 List<Memorial> memorials, List<Council> councils, List<EventReceipt> events, long eventFloor,
                 long completedCycle, long workCycle, List<UUID> pending, int cursor, int untrackedPopulation, CivicCrimeState.Saved underground,
                 CivicContractsState.Saved contracts, List<CouncilDirective> directives, CivicCompetitionState.Saved competitions,
                 GateRightsState.Saved gateRights, List<NationalRecognitionRules.Award> nationalAwards,
                 List<AuthorityDisclosure> authorityDisclosures, List<SoloSClearance.Proof> soloS, List<SMonsterDefeat> sDefeats) {}

    private final Map<Integer, Law> laws = new LinkedHashMap<>();
    private final Map<UUID, Registration> people = new LinkedHashMap<>();
    private final Map<Integer, Recognition> recognition = new LinkedHashMap<>();
    private final Map<UUID, Investigation> cases = new LinkedHashMap<>();
    private final Map<Integer, Office> offices = new LinkedHashMap<>();
    private final Map<UUID, Memorial> memorials = new LinkedHashMap<>();
    private final Map<Integer, Council> councils = new LinkedHashMap<>();
    private final Map<Integer, CouncilDirective> directives = new LinkedHashMap<>();
    private final Map<UUID, NationalRecognitionRules.Award> nationalAwards = new LinkedHashMap<>();
    private final Map<UUID,SMonsterDefeat> sDefeats = new LinkedHashMap<>();
    private final Set<UUID> creditedMonsters = new LinkedHashSet<>();
    private final Map<UUID, SoloSClearance.Proof> soloS = new LinkedHashMap<>();
    private final Map<UUID, EventReceipt> events = new LinkedHashMap<>();
    private final Map<UUID, AuthorityDisclosure> authorityDisclosures = new LinkedHashMap<>();
    private final List<News> news = new ArrayList<>();
    private long revision, changes, eventFloor = -1, completedCycle = -1, workCycle = -1;
    private int crimeIntensity, cursor, untrackedPopulation;
    private List<UUID> pending = List.of();
    private CivicCrimeState underground = new CivicCrimeState();
    private CivicContractsState contracts = new CivicContractsState();
    private CivicCompetitionState competitions = new CivicCompetitionState();
    private GateRightsState gateRights = new GateRightsState();

    public long changes() { return changes + underground.changes() + contracts.changes() + competitions.changes() + gateRights.changes(); }
    /** Conservative UTF-8 proof for every logical cap together, including six-byte JSON escapes per UTF-16 character. */
    public static long maximumValidJsonBytes() {
        // Each ceiling includes the exact field names, maximum scalar widths, nested records and one separating comma.
        // Full names, histories and tombstones may coexist; none of these collections is assumed sparse.
        long civil=32L*140+MAX_PEOPLE*826L+992L*50+MAX_CASES*1918L+MAX_NEWS*1660L
                +32L*Department.values().length*290+MAX_PEOPLE*640L+32L*257+MAX_EVENTS*74L+MAX_PEOPLE*39L+MAX_AUTHORITY_DISCLOSURES*144L;
        long privateRecords=CivicCrimeState.MAX_CELLS*434L+CivicCrimeState.MAX_TRANSFERS*350L+CivicCrimeState.MAX_DOSSIERS*1202L;
        long contracts=CivicContractsState.MAX_BOUNTIES*303L+CivicContractsState.MAX_BRIBES*574L+32L*297;
        long competitions=CivicCompetitionState.MAX_CHALLENGES*524L+MAX_PEOPLE*73L;
        return civil+privateRecords+contracts+competitions+GateRightsState.maximumValidJsonBytes()+4096+MAX_PEOPLE*512L+MAX_PEOPLE*192L+MAX_PEOPLE*192L+288; // root and nested wrapper fields, delimiters and scalar checkpoints
    }
    /** One durable achievement per licensed Hunter. Duplicate notifications have no effect. */
    public boolean recordSDefeat(SMonsterDefeat proof, boolean player,
                                 com.huntersandgates.monster.MonsterDisasters.Incident current) {
        return recordConfirmedDefeat(proof,player,current,current);
    }

    /** Resolve both episodes through the same authoritative disaster ledger. A missing
     * or rolled-back owner never authorizes discarding a saved receipt. */
    public boolean recordLiveSDefeat(SMonsterDefeat proof,boolean player,
                                     com.huntersandgates.monster.MonsterDisasters ledger) {
        if (proof==null || ledger==null) return false;
        var prior=sDefeats.get(proof.hunter());
        return recordConfirmedDefeat(proof,player,ledger.incident(proof.incident()).orElse(null),
                prior==null ? null : ledger.incident(prior.incident()).orElse(null));
    }

    private boolean recordConfirmedDefeat(SMonsterDefeat proof,boolean player,
            com.huntersandgates.monster.MonsterDisasters.Incident current,
            com.huntersandgates.monster.MonsterDisasters.Incident previous) {
        if (proof==null || current==null || !current.id().equals(proof.incident())
                || !com.huntersandgates.history.MonsterChronicleSource.confirmedEscape(
                        current,proof.creature(),proof.episode())) return false;
        var person = people.get(proof.hunter());
        if (person == null || person.player()!=player || person.status()!=LicenseStatus.ACTIVE
                || memorials.containsKey(proof.hunter()) || creditedMonsters.contains(proof.creature())) return false;
        var prior=sDefeats.get(proof.hunter());
        if (prior!=null) {
            // A reopened break expires the earlier episode at review. Rotate a single slot only
            // after confirming a different casualty and the older episode's permanent tombstone.
            if (previous==null || !previous.id().equals(prior.incident())
                    || previous.civilEpisode()<=prior.episode()
                    || !previous.hasConfirmedLoss(prior.creature())
                    || previous.members().stream().noneMatch(m -> m.id().equals(prior.creature())
                        && m.status()==com.huntersandgates.monster.MonsterDisasters.MemberStatus.DEAD))
                return false;
            creditedMonsters.remove(prior.creature());
        }
        creditedMonsters.add(proof.creature());
        sDefeats.put(proof.hunter(),proof);
        changes++;
        return true;
    }

    /** Private Association decision only. The rights owner must bind and consume the actual permit. */
    public SoloSClearance.Decision reviewSoloS(UUID hunter, GateRightsState.GateKey gate, int assessedRank,
                                               List<? extends SoloSClearance.Evidence> evidence) {
        return reviewSoloS(hunter,gate,assessedRank,evidence,null);
    }

    /** Only the calling world's live casualty ledger can substantiate a stored private credit. */
    public SoloSClearance.Decision reviewSoloS(UUID hunter, GateRightsState.GateKey gate, int assessedRank,
            List<? extends SoloSClearance.Evidence> evidence,
            com.huntersandgates.monster.MonsterDisasters current) {
        var person = people.get(hunter);
        var proof = SoloSClearance.creditedProof(soloS.get(hunter));
        boolean active = person != null && person.status() == LicenseStatus.ACTIVE && !memorials.containsKey(hunter);
        if (active && proof==null && sDefeats.containsKey(hunter)) {
            var facts=new ArrayList<SoloSClearance.Evidence>(evidence);
            var receipt = sDefeats.get(hunter);
            // Schema 6 records only explicitly S-ranked defeats. Revalidate the exact creature
            // and episode, including after restart. A new incident cannot inherit an old credit.
            facts.addFirst(SoloSClearance.escapedMonsterDefeat(hunter,receipt.creature(),new SoloSClearance.MonsterRecords() {
                public com.huntersandgates.monster.MonsterDisasters disasters() { return current; }
                public SoloSClearance.MonsterCredit creditedDefeat(UUID creature) {
                    if (current==null || !receipt.creature().equals(creature) || sDefeats.get(hunter)!=receipt)
                        return null;
                    var incident=current.incident(receipt.incident()).orElse(null);
                    if (incident==null || !com.huntersandgates.history.MonsterChronicleSource.confirmedEscape(
                            incident,creature,receipt.episode())) return null;
                    return new SoloSClearance.MonsterCredit(receipt.incident(),creature,hunter,6);
                }
            }));
            evidence=facts;
        }
        return SoloSClearance.review(this, hunter, gate, assessedRank, active, proof == null ? 0 : proof.raids().size(), evidence);
    }

    /** Call after the native owner has verified a committed result, including distant NPC simulation. */
    public boolean recordSoloS(SoloSClearance.Outcome outcome) {
        if (outcome == null || !outcome.qualifies() || !people.containsKey(outcome.hunter())) return false;
        var prior = SoloSClearance.creditedProof(soloS.get(outcome.hunter()));
        if (prior != null && (prior.raids().size() >= SoloSClearance.PERMANENT_AT
                || prior.raids().contains(outcome.raid()))) return false;
        // The same canonical raid cannot have two different sole entrants.
        // Check retained proofs only at settlement. A conflicting callback must
        // neither credit a second Hunter nor disturb the first committed result.
        for (var saved : soloS.values()) {
            if (saved.raids().contains(outcome.raid()) && SoloSClearance.creditedProof(saved) != null)
                return false;
        }
        var ids = prior == null ? new ArrayList<UUID>() : new ArrayList<>(prior.raids());
        ids.add(outcome.raid());
        soloS.put(outcome.hunter(), new SoloSClearance.Proof(outcome.hunter(), ids));
        changes++;
        return true;
    }
    public CivicCrimeState underground() { return underground; }
    public CivicContractsState contracts() { return contracts; }
    public CivicCompetitionState competitions() { return competitions; }
    public GateRightsState gateRights() { return gateRights; }
    public boolean competitions(long expectedRevision,boolean enabled) {
        if(expectedRevision!=revision)throw new IllegalStateException("Society policy changed. Refresh before applying.");
        if(competitions.enabled()==enabled)return false;long next=Math.addExact(revision,1);
        competitions.enabled(enabled);revision=next;changes++;return true;
    }
    public long revision() { return revision; }
    public int crimeIntensity() { return crimeIntensity; }
    public long completedCycle() { return completedCycle; }
    public long workCycle() { return workCycle; }
    public int pendingCount() { return pending.size() - cursor; }
    /** Native identities omitted from the latest pass because retained records already occupy the bounded registry. */
    public int untrackedPopulation() { return untrackedPopulation; }
    public boolean canObserve(UUID id) { return people.containsKey(id) || people.size() < MAX_PEOPLE; }
    public Registration registration(UUID id) { return people.get(id); }

    /**
     * Visible job identity derived from existing public registration and real office
     * assignment. No allocation, rank reassessment, private data or synthetic employee.
     * Ambiguous/stale multiple assignments are not presented as an official job.
     */
    public Department publicStaffDepartment(UUID id) {
        Registration person = people.get(id);
        if (person == null || person.player() || person.concealed()
                || person.status() != LicenseStatus.ACTIVE) return null;
        Department found = null;
        for (Department department : Department.values()) {
            Office office = offices.get(officeKey(person.country(), department));
            if (office == null || !office.staff().contains(id)) continue;
            if (found != null) return null;
            found = department;
        }
        return found;
    }
    /** Presentation only. The server authenticates the viewer and administrative role. */
    boolean identifiableInCase(UUID subject, UUID viewer, boolean administrator) {
        var person = people.get(subject);
        return viewer != null && person != null && (!person.concealed() || subject.equals(viewer) || administrator);
    }
    public Investigation investigation(UUID id) { return cases.get(id); }
    public List<Registration> registrations() { return List.copyOf(people.values()); }
    public List<Investigation> investigations() { return List.copyOf(cases.values()); }
    public List<Office> offices() { return List.copyOf(offices.values()); }
    public List<Memorial> memorials() { return List.copyOf(memorials.values()); }
    public Memorial memorial(UUID subject) { return memorials.get(subject); }
    public List<Council> councils() { return List.copyOf(councils.values()); }
    public NationalRecognitionRules.Award nationalAward(UUID id) { return nationalAwards.get(id); }
    public List<NationalRecognitionRules.Award> nationalAwards() { return List.copyOf(nationalAwards.values()); }
    public List<CouncilDirective> directives() { return List.copyOf(directives.values()); }
    public List<News> news() { return List.copyOf(news); }
    public List<Law> laws() { return List.copyOf(laws.values()); }
    public List<Recognition> recognitions() { return List.copyOf(recognition.values()); }
    public Law law(int country) { validCountry(country); return laws.getOrDefault(country, Law.defaults(country)); }

    public void ensureCountry(int country) {
        validCountry(country);
        if (laws.putIfAbsent(country, Law.defaults(country)) == null) changes++;
        for (Department department : Department.values()) {
            int key = officeKey(country, department);
            if (offices.putIfAbsent(key, new Office(country, department, List.of(), -1, 0)) == null) changes++;
        }
    }
    public boolean configure(long expectedRevision, int intensity, Law policy) {
        if (expectedRevision != revision) throw new IllegalStateException("Society policy changed. Refresh before applying.");
        if (intensity < 0 || intensity > 3) invalid("Crime intensity must be 0–3");
        Objects.requireNonNull(policy); ensureCountry(policy.country());
        if (intensity == crimeIntensity && law(policy.country()).equals(policy)) return false;
        long nextRevision = Math.addExact(revision, 1);
        crimeIntensity = intensity; laws.put(policy.country(), policy); revision = nextRevision; changes++; return true;
    }
    public boolean recognize(long expectedRevision, int issuer, int destination, boolean recognized) {
        if (expectedRevision != revision) throw new IllegalStateException("Society policy changed. Refresh before applying.");
        Recognition next = new Recognition(issuer, destination, recognized); int key = issuer * 32 + destination;
        if (next.equals(recognition.get(key))) return false;
        long nextRevision = Math.addExact(revision, 1); recognition.put(key, next); revision = nextRevision; changes++; return true;
    }
    public Registration observe(UUID id, boolean player, String name, int country, String registeredRank,
                                LicenseStatus status, long cycle) {
        return observe(id, player, name, country, registeredRank, status, cycle, null);
    }

    /** Only for a server-authorized correction of the exact suspension reviewed in this cycle.
     * The caller owns review authority. Never reconstruct the expected row from a branch or client. */
    boolean reinstateReviewed(Registration expected, long cycle) {
        if (expected == null || expected.status() != LicenseStatus.SUSPENDED || expected.lastObservedCycle() != cycle
                || people.get(expected.id()) != expected || memorials.containsKey(expected.id())) return false;
        return observe(expected.id(), expected.player(), expected.name(), expected.country(), expected.rank(),
                LicenseStatus.ACTIVE, cycle, expected).status() == LicenseStatus.ACTIVE;
    }

    private Registration observe(UUID id, boolean player, String name, int country, String registeredRank,
                                 LicenseStatus status, long cycle, Registration reviewed) {
        Objects.requireNonNull(id); if (cycle < 0) invalid("Invalid observation cycle"); validCountry(country);
        Registration existing = people.get(id);
        // A full extension must never crash the native owner's tick or evict an established identity.
        if (existing == null && people.size() >= MAX_PEOPLE) return null;
        if (existing != null) {
            if (existing.player() != player) invalid("Registered identity kind cannot change");
            if (!player && existing.status() == LicenseStatus.DECEASED) return existing;
            if (cycle < existing.lastObservedCycle()) return existing;
            // A snapshot has no ordering within a cycle. An unregistered row can also allow Gate entry.
            if (existing.status() == LicenseStatus.SUSPENDED && cycle == existing.lastObservedCycle()
                    && (status == LicenseStatus.ACTIVE || status == LicenseStatus.UNREGISTERED)
                    && reviewed != existing) return existing;
        }
        ensureCountry(country);
        if (existing == null) {
            Registration added = new Registration(id, player, name, country, registeredRank, status, false, cycle, cycle, 0, 0, 0, cycle);
            people.put(id, added); changes++; return added;
        }
        Registration next = existing.observed(name, country, registeredRank, status, cycle);
        if (next.equals(existing)) return existing;
        people.put(id, next); changes++;
        if(existing.country()!=country||status!=LicenseStatus.ACTIVE)removeStaff(id);
        // Initial enrollment does not manufacture historical activities or deaths.
        if (!existing.rank().equals(next.rank())) {
            UUID source = derived(id, "evaluation", cycle);
            if (publish(source, Topic.REASSESSMENT, id, country, cycle, "Registered rank " + next.rank(), true))
                historyFact(source, next, country, cycle, HistoryFactKind.RANK_CHANGE, 0);
        }
        if (existing.country() != country) publish(derived(id, "migration", cycle), Topic.MIGRATION, id, country, cycle, "Residence registered with this Association.", true);
        if (existing.status() != status && status == LicenseStatus.RETIRED) {
            UUID source = derived(id, "retirement", cycle);
            if (publish(source, Topic.RETIREMENT, id, country, cycle, "Retired from active Hunter duties.", true))
                historyFact(source, next, country, cycle, HistoryFactKind.RETIREMENT, 0);
        }
        if (existing.status() != status && status == LicenseStatus.DECEASED) {
            memorials.put(id, new Memorial(id, next.concealed() ? "Anonymous Hunter" : next.name(), country, cycle, next.rescues(), next.raids()));
            UUID source = derived(id, "memorial", cycle);
            if (publish(source, Topic.MEMORIAL, id, country, cycle, "Recorded deceased; achievements preserved.", true))
                historyFact(source, next, country, cycle, HistoryFactKind.DEATH, 0);
        }
        return next;
    }
    public boolean conceal(UUID id, boolean value) {
        Registration current = people.get(id); if (current == null || current.concealed() == value) return false;
        people.put(id, current.conceal(value)); changes++; return true;
    }
    public boolean licenseRecognized(int issuer, int destination, CountryState countries) {
        validCountry(issuer); validCountry(destination); if (issuer == destination) return true;
        if (countries == null || issuer >= countries.config().countryCount() || destination >= countries.config().countryCount()) return false;
        if (countries.relation(issuer, destination) == CountryModel.Relation.CLOSED) return false;
        Recognition explicit = recognition.get(issuer * 32 + destination);
        if (explicit != null) return explicit.recognized();
        return countries.relation(issuer, destination) == CountryModel.Relation.COOPERATIVE || law(destination).recognizeNeutral();
    }
    /** A legal permit never bypasses native rank, composition, resource, gate ownership or entry checks. */
    public Permit authorize(UUID id, int destination, CountryState countries, boolean emergency, long cycle) {
        validCountry(destination); Law policy = law(destination); Registration person = people.get(id);
        if (person == null) return policy.requireLicense() ? Permit.deny("Register with the Hunter Association before entering this country's Gates.") : Permit.allow();
        if (person.status() == LicenseStatus.DECEASED || person.status() == LicenseStatus.RETIRED)
            return Permit.deny("This Hunter is not registered for active duty.");
        if (person.status() == LicenseStatus.SUSPENDED) return Permit.deny("This Hunter's license is suspended.");
        if (crimeIntensity > 0 && policy.enforceWarrants() && wanted(id, destination, countries, cycle))
            return Permit.deny("An active recognized warrant prevents new Gate authorization.");
        CountryState.Citizen citizen = countries == null ? null : countries.citizen(id);
        if (citizen != null && !countries.canEnter(citizen, destination, emergency)) return Permit.deny("This country's border policy does not permit entry.");
        if (emergency && citizen != null && countries.canEnter(citizen, destination, true)) return Permit.allow();
        if (policy.requireLicense() && person.status() == LicenseStatus.UNREGISTERED)
            return Permit.deny("Register with the Hunter Association before entering this country's Gates.");
        if (policy.requireLicense() && !licenseRecognized(person.country(), destination, countries))
            return Permit.deny("This country's Association does not recognize the issuing license.");
        return Permit.allow();
    }
    public boolean wanted(UUID subject, int country, CountryState countries, long cycle) {
        return cases.values().stream().anyMatch(value -> value.subject().equals(subject) && value.activeWarrant(cycle)
                && (value.country() == country || licenseRecognized(value.country(), country, countries)));
    }
    public boolean publicUseAllowed(UUID subject, int country, boolean emergency) {
        Law policy = law(country);
        return switch (policy.publicUse()) {
            case ALLOWED -> true;
            case EMERGENCY_ONLY -> emergency;
            case LICENSED -> emergency || people.containsKey(subject) && people.get(subject).status() == LicenseStatus.ACTIVE;
        };
    }
    /** Caller must supply an actual observed event. Reports alone can never produce a warrant. */
    public boolean report(UUID eventId, UUID subject, int country, Offense offense, UUID witness, Source source, long cycle) {
        Objects.requireNonNull(eventId); Objects.requireNonNull(subject); Objects.requireNonNull(offense);
        if (crimeIntensity == 0 || !people.containsKey(subject) || cycle <= eventFloor || subject.equals(witness)) return false;
        if (offense == Offense.PROPERTY_DAMAGE && !law(country).protectProperty()) return false;
        Investigation current = cases.get(eventId); Evidence evidence = new Evidence(witness, source, cycle);
        if (current != null) {
            if (!current.subject().equals(subject) || current.country() != country || current.offense() != offense
                    || current.terminal() || cycle < current.openedCycle() || current.evidence().size() >= 16
                    || current.awaitingWork() && cycle < current.reviewedCycle()) return false;
            var observations = new ArrayList<>(current.evidence());
            int duplicate = -1;
            for (int i = 0; i < observations.size(); i++) if (observations.get(i).witness().equals(witness)) duplicate = i;
            if (duplicate >= 0) {
                if (observations.get(duplicate).source().ordinal() >= source.ordinal()) return false;
                observations.set(duplicate, evidence);
            } else observations.add(evidence);
            cases.put(eventId, new Investigation(current.id(), subject, country, offense, current.openedCycle(),
                    current.reviewedCycle(), current.status(), current.investigator(), observations, current.warrantUntil()));
            changes++; return true;
        }
        UUID oldestClosed = null;
        if (cases.size() >= MAX_CASES) {
            oldestClosed = cases.values().stream().filter(Investigation::terminal).min(Comparator.comparingLong(Investigation::openedCycle))
                    .map(Investigation::id).orElse(null);
            if (oldestClosed == null) return false;
        }
        if (!receipt(eventId, cycle)) return false;
        if (oldestClosed != null) cases.remove(oldestClosed);
        cases.put(eventId, new Investigation(eventId, subject, country, offense, cycle, -1, CaseStatus.REPORTED, null, List.of(evidence), -1));
        changes++; return true;
    }
    public boolean assignStaff(int country, Department department, UUID hunter) {
        ensureCountry(country); Registration person = people.get(hunter);
        if (person == null || person.player() || person.country() != country || person.status() != LicenseStatus.ACTIVE) return false;
        int key = officeKey(country, department); Office office = offices.get(key);
        if (office.staff().contains(hunter) || office.staff().size() >= 4) return false;
        List<UUID> staff = new ArrayList<>(office.staff()); staff.add(hunter);
        offices.put(key, new Office(country, department, staff, office.lastWorkedCycle(), office.completedCases())); changes++; return true;
    }
    public void removeStaff(UUID hunter) {
        for (var entry : offices.entrySet()) if (entry.getValue().staff().contains(hunter)) {
            Office old = entry.getValue(); var staff = new ArrayList<>(old.staff()); staff.remove(hunter);
            entry.setValue(new Office(old.country(), old.department(), staff, old.lastWorkedCycle(), old.completedCases())); changes++;
        }
    }
    /** At most one actual case per available office worker and committed day. No synthetic crime generation. */
    public int investigate(long cycle, Set<UUID> availableStaff, int budget) {
        if (crimeIntensity == 0 || cycle < 0 || budget < 1) return 0;
        int used = 0;
        for (var officeEntry : offices.entrySet()) {
            Office office = officeEntry.getValue();
            if (office.department() != Department.INVESTIGATIONS || office.lastWorkedCycle() >= cycle) continue;
            long completed = office.completedCases(); boolean worked = false;
            for (UUID investigator : office.staff()) {
                if (used >= budget) break;
                Registration officer = people.get(investigator);
                if (!availableStaff.contains(investigator) || officer == null || officer.status() != LicenseStatus.ACTIVE) continue;
                CouncilDirective directive = directives.get(office.country());
                UUID priority = directive != null && directive.cycle() == cycle ? directive.caseId() : null;
                Investigation pending = cases.values().stream().filter(c -> c.country() == office.country() && !c.terminal()
                        && c.status() != CaseStatus.WARRANT && c.openedCycle() < cycle && c.reviewedCycle() < cycle
                        && !c.subject().equals(investigator)).min(Comparator.comparingInt(c -> c.id().equals(priority) ? 0 : 1)).orElse(null);
                if (pending == null) break;
                // An offscreen review may resume before testimony already present in the save.
                // Neither use that testimony early nor dismiss a case with evidence still due.
                CaseStatus next = CaseStatus.INVESTIGATING;
                if (pending.supportedAt(cycle)) next = CaseStatus.WARRANT;
                else if (cycle - pending.openedCycle() >= 7 && pending.evidence().stream().allMatch(e -> e.cycle() <= cycle))
                    next = CaseStatus.DISMISSED;
                long until = next == CaseStatus.WARRANT ? addCycle(cycle, 30) : -1;
                cases.put(pending.id(), new Investigation(pending.id(), pending.subject(), pending.country(), pending.offense(),
                        pending.openedCycle(), cycle, next, investigator, pending.evidence(), until));
                if (next == CaseStatus.WARRANT) publish(derived(pending.id(), "warrant", cycle), Topic.WARRANT,
                        pending.subject(), pending.country(), cycle, "Association warrant: " + pending.offense().name().toLowerCase().replace('_', ' '), true);
                if (next == CaseStatus.WARRANT || next == CaseStatus.DISMISSED) completed = Math.addExact(completed, 1);
                used++; worked = true; changes++;
            }
            if (worked) { officeEntry.setValue(new Office(office.country(), office.department(), office.staff(), cycle, completed)); changes++; }
            if (used >= budget) break;
        }
        for (var entry : cases.entrySet()) {
            Investigation current = entry.getValue();
            if (current.status() == CaseStatus.WARRANT && current.warrantUntil() < cycle) {
                entry.setValue(new Investigation(current.id(), current.subject(), current.country(), current.offense(),
                        current.openedCycle(), cycle, CaseStatus.EXPIRED, current.investigator(), current.evidence(), current.warrantUntil())); changes++;
            }
        }
        return used;
    }
    public boolean resolve(UUID caseId, boolean exonerated, long cycle) {
        Investigation current = cases.get(caseId);
        if (current == null || !current.canResolve(cycle)) return false;
        CaseStatus next = exonerated ? CaseStatus.DISMISSED : CaseStatus.RESOLVED;
        cases.put(caseId, new Investigation(current.id(), current.subject(), current.country(), current.offense(),
                current.openedCycle(), cycle, next, current.investigator(), current.evidence(), current.warrantUntil()));
        publish(derived(caseId, "resolved", cycle), Topic.CASE_RESOLVED, current.subject(), current.country(), cycle,
                exonerated ? "Case dismissed after review." : "Case resolved by the Association.", true); changes++; return true;
    }
    /** Only the ruling made by this payment can be undone. A later adjudication stands. */
    void reviewCoverUps(long cycle) {
        if (crimeIntensity == 0) return;
        for (var payment : contracts.bribes()) {
            if (payment.exposed() || payment.cycle() > cycle) continue;
            var official = investigation(derived(payment.id(), "bribed_official", payment.cycle()));
            if (official == null || !official.activeWarrant(cycle) || official.offense() != Offense.BRIBERY
                    || !payment.official().equals(official.subject()) || official.openedCycle() != payment.cycle()) continue;
            var original = investigation(payment.caseId());
            if (original != null) {
                if (original.openedCycle() > cycle || original.reviewedCycle() > cycle) continue;
                if (payment.payer().equals(original.subject()) && original.reviewedCycle() == payment.cycle())
                    reopen(payment.caseId(), cycle);
            }
            removeStaff(payment.official());
            contracts.expose(payment.id());
        }
    }
    /** An exposed, actually paid cover-up can be reopened without deleting the original evidence or event identity. */
    public boolean reopen(UUID caseId, long cycle) {
        Investigation current = cases.get(caseId);
        if (crimeIntensity == 0 || current == null || current.status() != CaseStatus.DISMISSED
                || cycle < current.openedCycle() || cycle < current.reviewedCycle()) return false;
        // Retain the reopening date against delayed work and verdicts. No investigator has
        // worked this new review yet, so the transition cannot earn a bounty.
        cases.put(caseId,new Investigation(current.id(),current.subject(),current.country(),current.offense(),current.openedCycle(),
                cycle,CaseStatus.REPORTED,null,current.evidence(),-1)); changes++; return true;
    }
    public boolean achievement(UUID event, UUID subject, int country, Topic topic, long cycle, boolean disclosed) {
        if (!Set.of(Topic.RAID_SUCCESS, Topic.RAID_FAILURE, Topic.RESCUE, Topic.DISCOVERY).contains(topic)) invalid("Not an achievement event");
        Registration current = people.get(subject); if (current == null) return false;
        Registration next = disclosed ? current.achievement(topic) : current;
        validCountry(country);
        if (!receipt(event, cycle)) return false;
        if (disclosed) {
            people.put(subject, next);
            Memorial memorial=memorials.get(subject);
            if(memorial!=null)memorials.put(subject,new Memorial(subject,memorial.name(),memorial.country(),memorial.cycle(),next.rescues(),next.raids()));
            appendNews(new News(event, topic, subject, country, cycle, current.concealed() ? "Anonymous Hunter" : current.name(),
                    switch (topic) { case RAID_SUCCESS -> "Completed a recorded raid."; case RAID_FAILURE -> "Reported an unsuccessful raid.";
                        case RESCUE -> "Completed a recorded rescue."; default -> "Disclosed a verified discovery."; }, current.concealed(), true));
            switch (topic) {
                case RAID_SUCCESS -> historyFact(event, next, country, cycle, HistoryFactKind.RAID_CLEAR, next.raids());
                case RESCUE -> historyFact(event, next, country, cycle, HistoryFactKind.RESCUE, next.rescues());
                case DISCOVERY -> historyFact(event, next, country, cycle, HistoryFactKind.DISCOVERY, next.discoveries());
                default -> { /* Failed operations are reports, not successful achievements. */ }
            }
        }
        changes++; return true;
    }
    static UUID authorityDisclosureEvent(UUID discovery) {
        return derived(Objects.requireNonNull(discovery), "authority_disclosure_v1", 0);
    }

    boolean authorityDisclosed(UUID discovery) {
        return authorityDisclosures.containsKey(authorityDisclosureEvent(discovery));
    }

    /** Only the native service may supply an authenticated, voluntarily disclosed original discovery.
     * The permanent receipt and public counter belong to this same civic transaction. */
    boolean discloseAuthorityDiscovery(UUID discovery, PowerHolder finder, int country, long cycle) {
        if (finder == null || finder.kind() == PowerHolder.Kind.ENTITY_HUNTER) return false;
        UUID subject = finder.id();
        Registration current = people.get(subject);
        if (discovery == null || discovery.equals(new UUID(0, 0)) || current == null
                || current.player() != (finder.kind() == PowerHolder.Kind.PLAYER)
                || current.concealed() || current.status() != LicenseStatus.ACTIVE
                || current.country() != country || cycle < current.registeredCycle()
                || authorityDisclosures.size() >= MAX_AUTHORITY_DISCLOSURES) return false;
        // Ordinary NPC civic reporting is limited to one original disclosure per native day.
        if (!current.player() && authorityDisclosures.values().stream()
                .anyMatch(r -> r.subject().equals(subject) && r.cycle() >= cycle)) return false;
        UUID event = authorityDisclosureEvent(discovery);
        if (authorityDisclosures.containsKey(event) || news.stream().anyMatch(n -> n.id().equals(event))) return false;
        Registration next = current.achievement(Topic.DISCOVERY);
        var permanent = new AuthorityDisclosure(event, subject, cycle);
        var headline = new News(event, Topic.DISCOVERY, subject, country, cycle, current.name(),
                "Disclosed a verified Authority Fragment discovery.", false, true);
        if (!receipt(event, cycle)) return false;
        authorityDisclosures.put(event, permanent);
        people.put(subject, next);
        changes++;
        appendNews(headline);
        historyFact(event, next, country, cycle, HistoryFactKind.DISCOVERY, next.discoveries());
        return true;
    }

    public boolean publish(UUID event, Topic topic, UUID subject, int country, long cycle, String publicDetail, boolean verified) {
        Registration person = people.get(subject); if (person == null) return false;
        String name = person.concealed() ? "Anonymous Hunter" : person.name();
        News item = new News(event, topic, subject, country, cycle, name, publicDetail, person.concealed(), verified);
        if (!receipt(event, cycle)) return false;
        appendNews(item); return true;
    }
    public boolean publishOrganization(UUID event, Topic topic, UUID organization, String name, int country, long cycle, String detail) {
        if (!Set.of(Topic.RAID_SUCCESS, Topic.RAID_FAILURE, Topic.RESCUE, Topic.GUILD_LEADERSHIP).contains(topic)) invalid("Invalid organization report");
        News item = new News(event, topic, organization, country, cycle, name, detail, false, true);
        if (!receipt(event, cycle)) return false; appendNews(item); return true;
    }
    private void appendNews(News item) {
        news.add(item);
        while (news.size() > MAX_NEWS) news.removeFirst();
        changes++;
        // The runtime observer is bound only to the actual server-owned ledger.
        // Restore does not invoke it. A history failure must not invalidate native news.
        if (historyPublisher != null) {
            try { historyPublisher.accept(item); }
            catch (RuntimeException failure) {
                com.mojang.logging.LogUtils.getLogger().error("World history publication observer failed; civic report retained", failure);
            }
        }
    }
    /** Same disclosure gate and same fields as the public roster, without its top-N display limit. */
    public Optional<PublicProfile> publicProfile(UUID id) {
        var p=people.get(id);
        if(p==null||p.concealed()||p.status()==LicenseStatus.UNREGISTERED)return Optional.empty();
        return Optional.of(new PublicProfile(p.id(),p.name(),p.country(),p.rank(),p.status(),title(p),p.raids(),p.rescues(),p.discoveries()));
    }
    public List<PublicProfile> publicProfiles(int country, int limit) {
        if (limit < 0 || limit > 256) invalid("Invalid roster limit");
        return people.values().stream().filter(p -> country < 0 || p.country() == country).filter(p -> !p.concealed() && p.status() != LicenseStatus.UNREGISTERED)
                .sorted(Comparator.comparingLong(Registration::rescues).reversed().thenComparing(Registration::name).thenComparing(Registration::id))
                .limit(limit).map(p -> new PublicProfile(p.id(), p.name(), p.country(), p.rank(), p.status(), title(p), p.raids(), p.rescues(), p.discoveries())).toList();
    }
    public String title(Registration person) {
        var current = people.get(person.id());
        return current != null && !current.concealed() && !person.concealed()
                && nationalAwards.containsKey(person.id()) ? "National-level recognized Hunter"
            : person.rescues() >= 10 ? "Rescue Vanguard" : competitions.wins(person.id()) >= 3 ? "Raid Circuit Champion"
            : competitions.wins(person.id()) > 0 ? "Raid Circuit Winner" : person.discoveries() >= 3 ? "Verified Explorer"
            : person.raids() >= 25 ? "Veteran Hunter" : person.status() == LicenseStatus.RETIRED ? "Retired Hunter" : "Registered Hunter";
    }
    public boolean electCouncil(int country, List<UUID> eligibleCandidates, long cycle) {
        validCountry(country); if (cycle < 0) invalid("Invalid council cycle");
        List<UUID> members = eligibleCandidates.stream().distinct().filter(id -> {
            Registration p = people.get(id); return p != null && !p.player() && p.country() == country && !p.concealed()
                    && p.status() == LicenseStatus.ACTIVE && rankIndex(p.rank()) >= 5;
        }).limit(5).toList();
        Council previous = councils.get(country);
        if (previous != null && (cycle < previous.electedCycle() || previous.members().equals(members))) return false;
        councils.put(country, new Council(country, members, cycle)); changes++; return true;
    }
    /** A real national council grants one persistent civic distinction after an earned public service record. */
    public boolean recognizeNationalService(CountryState countries, int country, Set<UUID> nativeEligible,
                                           Set<UUID> availableCouncil, long cycle) {
        return recognizeNationalService(countries, country, nativeEligible, availableCouncil, cycle, Map.of());
    }

    /** Server-only player nominations are tied to this observation pass. Revalidate after any
     * identity change or reload. The player cannot vote and competes for the same single award. */
    public boolean recognizeNationalService(CountryState countries, int country, Set<UUID> nativeEligible,
            Set<UUID> availableCouncil, long cycle, Map<UUID, Registration> verifiedPlayers) {
        Objects.requireNonNull(countries); Objects.requireNonNull(nativeEligible); Objects.requireNonNull(availableCouncil);
        Objects.requireNonNull(verifiedPlayers);
        validCountry(country);
        if (workCycle >= 0 && (workCycle != cycle || nextPending() != null)) return false;
        if (country >= countries.config().countryCount() || cycle < NationalRecognitionRules.MIN_SERVICE_DAYS
                || cycle % NationalRecognitionRules.REVIEW_PERIOD != 0 || cycle <= completedCycle
                || nationalAwards.values().stream().anyMatch(a -> a.country() == country && a.cycle() >= cycle)) return false;
        var council = councils.get(country);
        if (council == null || council.electedCycle() > cycle) return false;
        // The checkpoint retains the original IDs until finishCycle, even after reload.
        // A stale caller list cannot add an unobserved voter or nominee to this pass.
        var present = council.members().stream().filter(availableCouncil::contains)
                .filter(id -> workCycle < 0 || pending.contains(id)).filter(id -> {
            var person = people.get(id); var citizen = countries.citizen(id);
            return person != null && !person.player() && !person.concealed()
                    && person.status() == LicenseStatus.ACTIVE && person.country() == country
                    && rankIndex(person.rank()) >= 5 && citizen != null && !citizen.player()
                    && citizen.active() && citizen.available()
                    && citizen.residence() == country && !wanted(id,country,countries,cycle);
        }).toList();
        if (present.size() < 2 || present.size() <= council.members().size()/2) return false;
        var candidates = new ArrayList<NationalRecognitionRules.Candidate>();
        for (UUID id : workCycle >= 0 ? pending : nativeEligible) {
            var person = people.get(id);
            if (person == null) continue;
            if (person.player()) {
                if (workCycle < 0 || nativeEligible.contains(id) || verifiedPlayers.get(id) != person
                        || person.lastObservedCycle() != cycle) continue;
            } else if (!nativeEligible.contains(id) || verifiedPlayers.containsKey(id)) continue;
            var citizen = countries.citizen(id);
            if (person.concealed() || person.country() != country
                    || person.status() != LicenseStatus.ACTIVE || nationalAwards.containsKey(id)
                    || rankIndex(person.rank()) < 5 || "GOD".equals(person.rank())
                    || citizen == null || citizen.player() != person.player() || !citizen.active()
                    || citizen.residence() != country || wanted(id,country,countries,cycle)) continue;
            long voterCount = present.stream().filter(voter -> !voter.equals(id)).count();
            if (voterCount < 2 || voterCount <= council.members().size()/2) continue;
            candidates.add(new NationalRecognitionRules.Candidate(id,person.rank(),person.registeredCycle(),
                    person.raids(),person.rescues(),true));
        }
        var selected = NationalRecognitionRules.select(cycle,candidates).orElse(null);
        if (selected == null || nationalAwards.size() >= MAX_PEOPLE) return false;
        var voters = present.stream().filter(id -> !id.equals(selected.hunter())).toList();
        var award = new NationalRecognitionRules.Award(selected.hunter(),country,cycle,selected.rank(),
                selected.clears(),selected.rescues(),voters);
        var event = derived(selected.hunter(),"national_service",cycle);
        if (!publish(event,Topic.COUNCIL,selected.hunter(),country,cycle,
                "Association granted national-level recognition for verified public Hunter service.",true)) return false;
        nationalAwards.put(award.hunter(),award); changes++; return true;
    }

    /**
     * One abstract bilateral policy summit on each scheduled day. No physical travel,
     * money, raid permission or government border changes are manufactured by it.
     * An existing explicit decision in either direction always wins.
     */
    public boolean holdRecognitionSummit(CountryState countries, Set<UUID> availableCouncil, long cycle) {
        Objects.requireNonNull(countries); Objects.requireNonNull(availableCouncil);
        if (cycle <= 0 || cycle % RecognitionSummitRules.PERIOD != 0
                || cycle <= completedCycle || revision == Long.MAX_VALUE) return false;
        int count = countries.config().countryCount();
        int[][] evidence = new int[count][count];
        long earliest = Math.max(0, cycle - RecognitionSummitRules.EVIDENCE_WINDOW);
        for (var response : countries.recentResponses())
            if (response.success() && response.from() != response.to() && response.cycle() >= earliest && response.cycle() <= cycle)
                evidence[response.from()][response.to()]++;
        int[] delegates = new int[count];
        for (int country = 0; country < count; country++) {
            Council council = councils.get(country);
            if (council == null || council.electedCycle() > cycle) continue;
            int present = 0;
            for (UUID id : council.members()) {
                Registration member = people.get(id);
                var citizen = countries.citizen(id);
                if (availableCouncil.contains(id) && member != null && !member.player() && !member.concealed()
                        && member.country() == country && member.status() == LicenseStatus.ACTIVE
                        && rankIndex(member.rank()) >= 5 && citizen != null && citizen.active()
                        && citizen.residence() == country && !wanted(id, country, countries, cycle)) present++;
            }
            if (present >= 2 && present > council.members().size() / 2) delegates[country] = present;
        }
        var agenda = new ArrayList<RecognitionSummitRules.Candidate>();
        for (int a = 0; a < count; a++) for (int b = a + 1; b < count; b++)
            agenda.add(new RecognitionSummitRules.Candidate(a, b, evidence[a][b], evidence[b][a],
                    delegates[a], delegates[b], countries.relation(a, b) == CountryModel.Relation.COOPERATIVE,
                    countries.allowsCrossing(a, b, true) && countries.allowsCrossing(b, a, true),
                    recognition.containsKey(a * 32 + b) || recognition.containsKey(b * 32 + a)));
        var choice = RecognitionSummitRules.choose(cycle, agenda).orElse(null);
        if (choice == null) return false;
        int a = choice.first(), b = choice.second();
        UUID forum = UUID.nameUUIDFromBytes("huntersgates:recognition-summit".getBytes(StandardCharsets.UTF_8));
        UUID event = derived(forum, "bilateral_agreement", cycle);
        var headline = new News(event, Topic.COUNCIL, forum, a, cycle, "Association license summit",
                "Regions " + (a + 1) + " and " + (b + 1) + " approved reciprocal license recognition after verified mutual aid. Existing border and raid rules remain.",
                false, true);
        // Receipt is global to the scheduled day, not to the selected pair.
        // It prevents a repeated callback from negotiating another agreement.
        if (!receipt(event, cycle)) return false;
        recognition.put(a * 32 + b, new Recognition(a, b, true));
        recognition.put(b * 32 + a, new Recognition(b, a, true));
        revision++; changes++; appendNews(headline); return true;
    }

    /** Councils allocate one existing investigation slot to serious actual reported harm; laws and budgets are unchanged. */
    public boolean deliberate(int country, Set<UUID> availableCouncil, Set<UUID> availableStaff, long cycle) {
        if (crimeIntensity == 0 || cycle < 0) return false;
        Council council = councils.get(country); CouncilDirective previous = directives.get(country);
        Office office = offices.get(officeKey(country,Department.INVESTIGATIONS));
        if (council == null || office == null || previous != null && previous.cycle() >= cycle
                || office.staff().stream().noneMatch(availableStaff::contains)) return false;
        var pending = cases.values().stream().filter(c -> c.country() == country && !c.terminal() && c.status() != CaseStatus.WARRANT
                && c.openedCycle() < cycle && c.reviewedCycle() < cycle)
                .min(Comparator.comparingInt((Investigation c) -> switch (c.offense()) {
                    case KILLING -> 0; case BRIBERY -> 1; case ASSAULT -> 2; case THEFT -> 3; case PROPERTY_DAMAGE -> 4; default -> 5;
                }).thenComparingLong(Investigation::openedCycle)).orElse(null);
        if (pending == null) return false;
        List<UUID> voters = council.members().stream().filter(availableCouncil::contains).filter(id -> !id.equals(pending.subject())).toList();
        if (voters.size() < 2) return false;
        directives.put(country,new CouncilDirective(country,cycle,pending.id(),voters)); changes++;
        // Report only the actual decision, not the case identity, witnesses,
        // secret evidence or a claim that a conviction/paid outcome occurred.
        UUID councilId=UUID.nameUUIDFromBytes(("huntersgates:association-council:"+country).getBytes(StandardCharsets.UTF_8));
        UUID event=derived(councilId,"recorded_directive",cycle);
        if(receipt(event,cycle))appendNews(new News(event,Topic.COUNCIL,councilId,country,cycle,
                "Hunter Association "+(country+1),"Council voted to prioritize an existing investigation with available staff. No finding of guilt was issued.",false,true));
        return true;
    }
    public boolean beginCycle(long cycle, List<UUID> currentIds) {
        if (cycle < 0 || workCycle >= 0 || cycle <= completedCycle) return false;
        // Existing native history is adopted once; missed wall time never becomes new society events.
        List<UUID> ids = currentIds.stream().filter(Objects::nonNull).distinct()
                .sorted(Comparator.comparing((UUID id) -> !people.containsKey(id)).thenComparing(Comparator.naturalOrder())).toList();
        int known = (int) ids.stream().filter(people::containsKey).count();
        int admitted = Math.min(ids.size() - known, MAX_PEOPLE - people.size());
        untrackedPopulation = ids.size() - known - admitted;
        pending = List.copyOf(ids.subList(0, known + admitted)); cursor = 0; workCycle = cycle; changes++; return true;
    }
    public UUID nextPending() { return cursor < pending.size() ? pending.get(cursor) : null; }
    public void consumed() {
        if (cursor >= pending.size()) invalid("No pending society observation");
        // A real player registration may fill the last slot after the pass was checkpointed.
        if (!people.containsKey(pending.get(cursor)) && people.size() >= MAX_PEOPLE && untrackedPopulation < Integer.MAX_VALUE)
            untrackedPopulation++;
        cursor++; changes++;
    }
    public boolean finishCycle() {
        if (workCycle < 0 || cursor < pending.size()) return false;
        completedCycle = workCycle; workCycle = -1; pending = List.of(); cursor = 0; changes++; return true;
    }
    /** A deliberate unauthorized crossing is unavailable while the incident ledger is closed or saturated. */
    public boolean canReportEntry(UUID subject,long cycle) {
        var r=people.get(subject);
        return r!=null && r.player() && r.status()==LicenseStatus.ACTIVE && crimeIntensity>0
                && cycle>=0 && cycle>eventFloor
                && (cases.size()<MAX_CASES || cases.values().stream().anyMatch(Investigation::terminal))
                && (events.size()<MAX_EVENTS || events.values().stream().anyMatch(e->e.cycle()<cycle));
    }
    private boolean receipt(UUID id, long cycle) {
        Objects.requireNonNull(id); if (cycle < 0) invalid("Invalid event time");
        if (cycle <= eventFloor || events.containsKey(id)) return false;
        if (events.size() >= MAX_EVENTS) {
            long oldest = events.values().stream().mapToLong(EventReceipt::cycle).min().orElseThrow();
            if (oldest >= cycle) return false;
            eventFloor = Math.max(eventFloor, oldest); events.values().removeIf(event -> event.cycle() <= eventFloor);
        }
        events.put(id, new EventReceipt(id, cycle)); changes++; return true;
    }
    public String toJson() {
        int schema = !sDefeats.isEmpty() ? 6 : !soloS.isEmpty() || cases.values().stream().anyMatch(c -> c.offense()==Offense.ILLEGAL_GATE_ENTRY) ? 5 : authorityDisclosures.isEmpty() ? 3 : 4;
        var saved = new Saved(schema, revision, crimeIntensity, List.copyOf(laws.values()), List.copyOf(people.values()),
                List.copyOf(recognition.values()), List.copyOf(cases.values()), List.copyOf(news), List.copyOf(offices.values()),
                List.copyOf(memorials.values()), List.copyOf(councils.values()), List.copyOf(events.values()), eventFloor,
                completedCycle, workCycle, pending, cursor, untrackedPopulation, underground.saved(),contracts.saved(),List.copyOf(directives.values()),competitions.saved(),gateRights.saved(),List.copyOf(nationalAwards.values()),List.copyOf(authorityDisclosures.values()),List.copyOf(soloS.values()),List.copyOf(sDefeats.values()));
        // Existing worlds retain their exact writer until the first new proof.
        String json = (schema == 3 ? LEGACY_JSON : schema == 4 ? AUTHORITY_JSON : schema == 5 ? SOLO_JSON : JSON).toJson(saved);
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw new IllegalStateException("Society civil checkpoint too large");
        return json;
    }
    public static CivicState fromJson(String json) { return CivicCodec.read(json); }
    static CivicState restore(Saved saved) {
        if (saved.schema() != 6 || saved.revision() < 0 || saved.crimeIntensity() < 0 || saved.crimeIntensity() > 3
                || saved.eventFloor() < -1 || saved.completedCycle() < -1 || saved.workCycle() < -1
                || saved.cursor() < 0 || saved.cursor() > saved.pending().size() || saved.untrackedPopulation() < 0
                || saved.workCycle() < 0 && (!saved.pending().isEmpty() || saved.cursor() != 0)
                || saved.workCycle() >= 0 && saved.workCycle() <= saved.completedCycle()) invalid("Invalid civic checkpoint");
        CivicState result = new CivicState(); result.revision = saved.revision(); result.crimeIntensity = saved.crimeIntensity();
        result.eventFloor = saved.eventFloor(); result.completedCycle = saved.completedCycle(); result.workCycle = saved.workCycle();
        result.pending = List.copyOf(saved.pending()); result.cursor = saved.cursor(); result.untrackedPopulation = saved.untrackedPopulation();
        if (new LinkedHashSet<>(result.pending).size() != result.pending.size()) invalid("Duplicate pending identity");
        for (Law value : saved.laws()) unique(result.laws, value.country(), value);
        for (Registration value : saved.people()) unique(result.people, value.id(), value);
        for (Recognition value : saved.recognitions()) unique(result.recognition, value.issuer() * 32 + value.destination(), value);
        for (Investigation value : saved.cases()) { if (!result.people.containsKey(value.subject())) invalid("Case subject is not registered"); unique(result.cases, value.id(), value); }
        for (Office value : saved.offices()) {
            for (UUID staff : value.staff()) if (!result.people.containsKey(staff)) invalid("Unknown Association worker");
            unique(result.offices, officeKey(value.country(), value.department()), value);
        }
        for (Memorial value : saved.memorials()) {
            var person = result.people.get(value.subject());
            if (person == null) invalid("Unknown memorial identity");
            unique(result.memorials, value.subject(), value);
            // Older passes could leave a memorial beside a suspended or reactivated NPC.
            // Keep the original history and receipts. Do not publish a second death.
            if (!person.player() && person.status() != LicenseStatus.DECEASED) {
                result.people.put(person.id(), person.observed(person.name(), person.country(), person.rank(),
                        LicenseStatus.DECEASED, person.lastObservedCycle()));
                result.removeStaff(person.id());
            }
        }
        for (Council value : saved.councils()) { for (UUID member : value.members()) if (!result.people.containsKey(member)) invalid("Unknown council member"); unique(result.councils, value.country(), value); }
        for (EventReceipt value : saved.events()) { if (value.cycle() <= result.eventFloor) invalid("Receipt predates replay floor"); unique(result.events, value.id(), value); }
        Set<UUID> headlines = new LinkedHashSet<>();
        for (News value : saved.news()) { if (!headlines.add(value.id())) invalid("Duplicate headline"); result.news.add(value); }
        var disclosureCounts = new LinkedHashMap<UUID, Long>();
        var npcDisclosureDays = new LinkedHashSet<String>();
        for (var disclosure : saved.authorityDisclosures()) {
            var person = result.people.get(disclosure.subject());
            if (person == null || disclosure.cycle() < person.registeredCycle()
                    || disclosureCounts.merge(person.id(), 1L, Long::sum) > person.discoveries()
                    || !person.player() && !npcDisclosureDays.add(person.id() + ":" + disclosure.cycle()))
                invalid("Unsupported Authority disclosure history");
            var recent = result.events.get(disclosure.event());
            if (disclosure.cycle() > result.eventFloor
                    && (recent == null || recent.cycle() != disclosure.cycle()))
                invalid("Missing original civic disclosure receipt");
            for (var headline : result.news) {
                if (headline.id().equals(disclosure.event()) && (headline.topic() != Topic.DISCOVERY
                        || !headline.subject().equals(disclosure.subject()) || headline.cycle() != disclosure.cycle()
                        || !headline.verified() || headline.anonymous()
                        || !headline.detail().equals("Disclosed a verified Authority Fragment discovery.")))
                    invalid("Changed Authority disclosure headline");
            }
            unique(result.authorityDisclosures, disclosure.event(), disclosure);
        }
        result.underground = CivicCrimeState.restore(saved.underground(), result.people.keySet());
        result.contracts = CivicContractsState.restore(saved.contracts(),result.people.keySet(),result.cases);
        result.competitions=CivicCompetitionState.restore(saved.competitions(),result.people.keySet());
        result.gateRights=GateRightsState.restore(saved.gateRights());
        for (var defeat : saved.sDefeats()) {
            if (!result.people.containsKey(defeat.hunter()) || !result.creditedMonsters.add(defeat.creature()))
                invalid("Unbound or reused S monster defeat");
            unique(result.sDefeats,defeat.hunter(),defeat);
        }
        for (var proof : saved.soloS()) {
            if (!result.people.containsKey(proof.hunter())) invalid("Unknown solo S Hunter");
            unique(result.soloS, proof.hunter(), proof);
        }
        var nationalDates = new java.util.HashSet<String>();
        for (var award : saved.nationalAwards()) {
            var person = result.people.get(award.hunter());
            if (person == null || award.cycle() < person.registeredCycle()
                    || award.cycle() - person.registeredCycle() < NationalRecognitionRules.MIN_SERVICE_DAYS
                    || award.clears() > person.raids() || award.rescues() > person.rescues()
                    || award.voters().stream().anyMatch(id -> !result.people.containsKey(id) || result.people.get(id).player())
                    || !nationalDates.add(award.country()+":"+award.cycle())) invalid("Invalid saved national recognition evidence");
            unique(result.nationalAwards,award.hunter(),award);
        }
        for (CouncilDirective value : saved.directives()) {
            for (UUID voter : value.voters()) if (!result.people.containsKey(voter)) invalid("Unknown council voter");
            unique(result.directives,value.country(),value);
        }
        return result;
    }
    private static <K,V> void unique(Map<K,V> map, K key, V value) { if (map.putIfAbsent(key, value) != null) invalid("Duplicate civic identity"); }
    static int officeKey(int country, Department department) { return country * Department.values().length + department.ordinal(); }
    static void validCountry(int country) { if (country < 0 || country > 31) invalid("Invalid country identity"); }
    static String validRank(String rank) { if (!RANKS.contains(rank)) invalid("Invalid public Hunter rank"); return rank; }
    static int rankIndex(String rank) { return RANKS.indexOf(rank); }
    static String text(String value, int max) { if (value == null || value.isBlank() || value.length() > max || value.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0xa7)) invalid("Invalid civil text"); return value; }
    static void invalid(String reason) { throw new IllegalArgumentException(reason); }
    public static UUID derived(UUID source, String kind, long cycle) { return UUID.nameUUIDFromBytes((source + ":" + kind + ":" + cycle).getBytes(StandardCharsets.UTF_8)); }
    static long addCycle(long cycle, long amount) { return cycle > Long.MAX_VALUE - amount ? Long.MAX_VALUE : cycle + amount; }
}
