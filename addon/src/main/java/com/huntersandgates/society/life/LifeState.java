package com.huntersandgates.society.life;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Persistent social consequences of native lives. This is not another population or XP ledger. */
public final class LifeState {
    public static final int MAX_PEOPLE = 16_384;
    public static final int MAX_RELATIONSHIPS = 32_768;
    public static final int MAX_RELATIONS_PER_PERSON = 16;
    public static final int MAX_MEMORIES = 24;
    public static final int MAX_ACADEMIES = 64;
    public static final int MAX_PUPILS = 4;
    public static final int MAX_JSON_BYTES = 512 * 1024 * 1024;
    // Field-by-field maximum-shape controls cover these compact UTF-8 records.
    static final int MAX_PERSON_SCALAR_BYTES = 2_432;
    static final int MAX_CIVIL_AGE_BYTES = 1_408;
    static final int MAX_PHYSIOLOGY_BYTES = 1_536;
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();

    public enum Career {
        HUNTER, INSTRUCTOR, RESEARCHER, BLACKSMITH, ENCHANTER, ALCHEMIST,
        ENGINEER, ASSOCIATION, CIVILIAN, NATIVE_STAFF, RETIRED,
        POLICE_OFFICER, SOLDIER, GATE_MINER, MATERIAL_COLLECTOR, PORTER, MEDICAL_WORKER, REPORTER;

        /** Civilian employment, not a new awakening class or automatic raid authority. */
        public boolean immersionProfession() {
            return switch (this) {
                case POLICE_OFFICER, SOLDIER, GATE_MINER, MATERIAL_COLLECTOR, PORTER, MEDICAL_WORKER, REPORTER -> true;
                default -> false;
            };
        }
        public boolean combat() { return this == HUNTER; }
        public boolean specialist() {
            return this == BLACKSMITH || this == ENCHANTER || this == ALCHEMIST
                    || this == ENGINEER || this == RESEARCHER;
        }
    }
    public enum Specialty { FRONTLINE, PROTECTION, MARKSMAN, ARCANE, MEDIC, SCOUT, GENERAL }
    public enum Activity { TRAINING, RAID_SUCCESS, RAID_FAILURE, RESCUE, BETRAYAL, CONVERSATION, COMPETITION }
    public enum Routine { AVAILABLE, WORKING, INSTRUCTING, STUDYING, SOCIALIZING, NATIVE_ACTIVITY, RECOVERING, RETIRED, DECEASED }
    public enum Bond { ACQUAINTANCE, FRIEND, RIVAL, PARTNER }
    public record Memory(long cycle, String kind, UUID other, String text, boolean publicRecord) {}
    public record View(UUID id, Career career, Specialty specialty, String ambition, Routine routine,
                       UUID mentor, int lessons, boolean active, List<Memory> publicHistory) {}
    public record RelationshipView(UUID first, UUID second, Bond bond, int trust, int affection,
                                   int rivalry, int interactions, long lastCycle) {}

    /** Private biography; fields are not a network payload. */
    public static final class Person {
        private final UUID id;
        private Career career;
        private final Specialty specialty;
        private final String ambition;
        private final boolean canonical;
        private final int adultAgeAtEnrollment;
        private final boolean romanceOptIn;
        private final long enrolledCycle;
        private long lastCycle;
        private long observedTraining;
        private long nativeTrainingCycle = -1;
        private long observedRaids;
        private long lessonCycle = -1;
        private long supportCycle = -1;
        private int lessons;
        private AcademyQualifications.Credential credential;
        private int workDays;
        private long lastWorkCycle = -1;
        // Custom codec below; absent old biographies gain no field or alternate persistence owner.
        private transient HunterPhysiologyState physiology;
        private boolean active = true;
        private boolean dead;
        private Routine routine = Routine.AVAILABLE;
        private UUID mentor;
        private UUID partner;
        private long partnershipCycle = -1;
        private UUID predecessor;
        private UUID successor;
        private int country = -1;
        private final Map<UUID, Long> playerConversations = new LinkedHashMap<>();
        private final List<Memory> memories = new ArrayList<>();

        private Person(UUID id, Career career, Specialty specialty, String ambition,
                       boolean canonical, int age, boolean romance, long cycle, long training, long raids) {
            this.id = Objects.requireNonNull(id); this.career = Objects.requireNonNull(career);
            this.specialty = Objects.requireNonNull(specialty); this.ambition = limited(ambition, 80);
            this.canonical = canonical; this.adultAgeAtEnrollment = age; this.romanceOptIn = romance;
            this.enrolledCycle = cycle; this.lastCycle = cycle - 1;
            this.observedTraining = training; this.observedRaids = raids;
        }
        public UUID id() { return id; }
        public Career career() { return career; }
        public Specialty specialty() { return specialty; }
        public boolean canonical() { return canonical; }
        public boolean active() { return active; }
        public boolean dead() { return dead; }
        public int country() { return country; }
        public long lastCycle() { return lastCycle; }
        public long enrolledCycle() { return enrolledCycle; }
        public long observedTraining() { return observedTraining; }
        public long nativeTrainingCycle() { return nativeTrainingCycle; }
        public long observedRaids() { return observedRaids; }
        public long lessonCycle() { return lessonCycle; }
        public int lessons() { return lessons; }
        public AcademyQualifications.Credential credential() { return credential; }
        public int workDays() { return workDays; }
        public UUID mentor() { return mentor; }
        public UUID partner() { return partner; }
        public long partnershipCycle() { return partnershipCycle; }
        public UUID predecessor() { return predecessor; }
        public UUID successor() { return successor; }
        public List<Memory> memories() { return List.copyOf(memories); }
        public long lastWorkCycle() { return lastWorkCycle; }
        public HunterPhysiologyState physiology() { return physiology; }
        /** Read-only checkpoint of an accepted in-person conversation. */
        public long lastConversationWith(UUID player) { return playerConversations.getOrDefault(player, -1L); }
    }
    private static final class Relationship {
        UUID first; UUID second; int trust; int affection; int rivalry; int interactions;
        long lastCycle = -1;
        // Each event stream has a monotonic native outcome checkpoint. Old events cannot replay after pruning.
        final Map<String, Long> checkpoints = new LinkedHashMap<>();
        Relationship(UUID a, UUID b) { first = a.compareTo(b) < 0 ? a : b; second = first.equals(a) ? b : a; }
    }
    public static final class Academy {
        private final int country;
        private final String name;
        private final List<UUID> instructors = new ArrayList<>();
        private int completedLessons;
        Academy(int country, String name) { this.country = country; this.name = limited(name, 80); }
        public int country() { return country; }
        public String name() { return name; }
        public List<UUID> instructors() { return List.copyOf(instructors); }
        public int completedLessons() { return completedLessons; }
    }

    private final Map<UUID, Person> people = new LinkedHashMap<>();
    private final Map<String, Relationship> relationships = new LinkedHashMap<>();
    private final Map<Integer, Academy> academies = new LinkedHashMap<>();
    // Academic enrolment and certificates live in the existing native life checkpoint.
    private final Map<UUID, PlayerAcademyProgress.Profile> playerAcademies = new LinkedHashMap<>();
    private final Map<UUID, Integer> relationshipCounts = new HashMap<>();
    private final Map<UUID, Integer> pupilCounts = new HashMap<>();
    private final Map<String, LinkedHashSet<UUID>> instructorsByRegion = new HashMap<>();
    private final Map<String, LinkedHashSet<UUID>> predecessorsByRegion = new HashMap<>();
    private final Map<Integer, LinkedHashSet<UUID>> guardiansByRegion = new HashMap<>();
    private FamilyState families = new FamilyState();
    private CivilAgingState civilAging;
    private HunterPhysiologyState.Policy physiologyPolicy;
    private List<UUID> pending = List.of();
    private int cursor;
    private long workCycle = -1;
    private long completedCycle = -1;
    private long establishedCycle = -1;
    private long changes;
    private int untrackedPopulation;
    private boolean autonomousCareers = true;
    private boolean relationshipsEnabled = true;
    private Boolean retiredTeaching;
    private Boolean retiredManagement;

    public LifeState() {}
    /** Conservative UTF-8 bound for every simultaneously valid logical record; never allocates a maximum-sized save. */
    public static long maximumValidJsonBytes() {
        // Printable narrative text uses at most 3 UTF-8 bytes per UTF-16 character; metadata is ASCII.
        // 2,432 bytes cover all biography scalar fields, the frozen academy evidence
        // and all sixteen player-conversation checkpoints.
        long biographies = (long) MAX_PEOPLE * (MAX_PERSON_SCALAR_BYTES + MAX_MEMORIES * 736L);
        long bonds = (long) MAX_RELATIONSHIPS * (256 + 12 * (96 + 32L));
        // A historical instructor may appear in every academy; do not assume each name is listed once.
        long schools = (long) MAX_ACADEMIES * (512 + MAX_PEOPLE * 40L);
        // Six bounded witness slots and their exact family references supplement
        // (never replace) original biography/family fields. Each maximal proof
        // fits 1,536 UTF-8 bytes with 280-bit admitted-day carry and native IDs.
        long lineage = (long) FamilyState.MAX_DEPENDENTS * (2_048 + 2 * 6 * 1_536);
        long chronology = ((long) MAX_PEOPLE + FamilyState.MAX_DEPENDENTS) * MAX_CIVIL_AGE_BYTES;
        // Every biography may carry its own compact physiological checkpoint.
        // The exact solar phase remains only in the original civil owner.
        long physiology = (long) MAX_PEOPLE * MAX_PHYSIOLOGY_BYTES;
        long work = ((long) MAX_PEOPLE + FamilyState.MAX_DEPENDENTS) * 40;
        long playerCourses = (long) PlayerAcademyProgress.MAX_STUDENTS * 2_048;
        return biographies + bonds + schools + lineage + chronology + physiology + work + playerCourses + 65_536;
    }
    public long changes() { return changes + families.changes() + (civilAging == null ? 0 : civilAging.changes()); }
    public FamilyState families() { return families; }
    public CivilAgingState civilAging() { return civilAging; }
    public HunterPhysiologyState.Policy physiologyPolicy() { return physiologyPolicy; }

    /** Explicit, bounded owner transaction. Existing ages/condition are not rewritten. */
    public boolean adoptPhysiology(UUID adoption, long cycle,
            java.util.function.Function<UUID, HunterPhysiologyState.Availability> nativeStatus) {
        if (physiologyPolicy != null) return false;
        if (civilAging == null || !civilAging.enabled() || civilAging.exhausted() || !civilAging.continuous
                || cycle < civilAging.checkpoint().nativeCycle())
            throw new IllegalStateException("Healthy adopted civil chronology is required for physiology");
        var candidate = new HunterPhysiologyState.Policy(adoption, civilAging.adoption(), civilAging.checkpoint(), cycle, true);
        var records = new LinkedHashMap<Person, HunterPhysiologyState>();
        for (Person p : people.values()) {
            var point = physiologyPoint(p, cycle, Objects.requireNonNull(nativeStatus.apply(p.id)));
            if (point != null && point.availability() == HunterPhysiologyState.Availability.PRESENT && point.clockVerified())
                records.put(p, HunterPhysiologyState.adopt(candidate, point));
        }
        // No mutable state is exposed until every original record and exact boundary passes.
        physiologyPolicy = candidate; records.forEach((person, value) -> person.physiology = value); changes++; return true;
    }

    /** Pause/resume consumes every existing person's boundary in the same explicit owner transaction. */
    public boolean physiologyEnabled(boolean enabled, long cycle,
            java.util.function.Function<UUID, HunterPhysiologyState.Availability> nativeStatus) {
        if (physiologyPolicy == null || physiologyPolicy.enabled() == enabled) return false;
        var candidate = physiologyPolicy.enabled(enabled);
        var records = new LinkedHashMap<Person, HunterPhysiologyState>();
        for (Person p : people.values()) {
            var point = physiologyPoint(p, cycle, Objects.requireNonNull(nativeStatus.apply(p.id)));
            HunterPhysiologyState value = p.physiology;
            if (value != null) value = point == null ? value.suspend()
                    : value.observe(physiologyPolicy, point).observe(candidate, point);
            else if (enabled && point != null && point.availability() == HunterPhysiologyState.Availability.PRESENT && point.clockVerified())
                value = HunterPhysiologyState.adopt(candidate, point);
            records.put(p, value);
        }
        physiologyPolicy = candidate; records.forEach((person, value) -> person.physiology = value); changes++; return true;
    }

    /** Called by the existing bounded native-life work, never an elapsed-day replay loop. */
    public boolean observePhysiology(UUID id, long cycle, HunterPhysiologyState.Availability availability) {
        Person p = people.get(id);
        if (p == null || physiologyPolicy == null) return false;
        var point = physiologyPoint(p, cycle, availability);
        HunterPhysiologyState previous = p.physiology, next = previous;
        if (previous == null) {
            if (physiologyPolicy.enabled() && point != null
                    && point.availability() == HunterPhysiologyState.Availability.PRESENT && point.clockVerified())
                next = HunterPhysiologyState.adopt(physiologyPolicy, point);
        } else next = point == null ? previous.suspend() : previous.observe(physiologyPolicy, point);
        if (Objects.equals(previous, next)) return false;
        p.physiology = next; changes++; return true;
    }

    private HunterPhysiologyState.Observation physiologyPoint(Person person, long cycle,
            HunterPhysiologyState.Availability nativeAvailability) {
        if (civilAging == null || physiologyPolicy != null && !physiologyPolicy.civilAdoption().equals(civilAging.adoption())) return null;
        var age = civilAging.age(person.id);
        if (age == null || person.canonical || !age.known() || age.legacyCapped()) return null;
        boolean verified = civilAging.enabled() && !civilAging.exhausted() && civilAging.continuous;
        return new HunterPhysiologyState.Observation(person.id, civilAging.adoption(), civilAging.exactYears(person.id),
                civilAging.checkpoint(), cycle, nativeAvailability, verified);
    }

    /** This text is exposed only inside the existing world-owner biography. */
    public String physiologyDescription(UUID id) {
        if (physiologyPolicy == null) return "Physiology not adopted; original condition and lifespan rules remain active.";
        Person person = people.get(id); var record = person == null ? null : person.physiology;
        if (record == null) return "Physiology is not enrolled for this identity. Unknown ages, original story characters and ages recorded at the old limit remain unchanged. Natural lifespan is unknown.";
        return String.format(java.util.Locale.ROOT, "Prospective condition %.2f%% · %s · native injuries remain separate. Natural lifespan is unknown; no age immunity.",
                record.conditionFactor() * 100.0, physiologyPolicy.enabled() ? "future aging enabled" : "future aging paused; existing condition retained");
    }
    /** Called before exposing a loaded extension, with the fully loaded original Society cycle. */
    public void validateCivilNativeCycle(long nativeCycle) {
        if (civilAging == null) return; // Preserve untouched legacy load behavior.
        civilAging.validateNativeCycle(nativeCycle);
        if (workCycle > nativeCycle || completedCycle > nativeCycle)
            throw new IllegalArgumentException("Adopted life work exceeds its original native owner cycle");
        for (Person person : people.values()) {
            if (person.enrolledCycle > nativeCycle || person.lastCycle > nativeCycle)
                throw new IllegalArgumentException("Adopted biography exceeds its original native owner cycle");
        }
        families.validateCivilNativeCycle(nativeCycle);
        if (physiologyPolicy != null) {
            if (physiologyPolicy.adoptedCycle() > nativeCycle)
                throw new IllegalArgumentException("Physiology adoption exceeds its original native owner cycle");
            for (Person p : people.values()) if (p.physiology != null && p.physiology.observedCycle() > nativeCycle)
                throw new IllegalArgumentException("Physiology exceeds its original native owner cycle");
        }
    }
    /** Explicit owner adoption preflights the bounded roster and installs one original owner atomically. */
    public boolean adoptCivilAging(UUID adoption, CivilAgingState.Observation point) {
        if (civilAging != null) return false;
        if (families.hasCivilRecords()) throw new IllegalStateException("Civil family owner is unavailable");
        var seeds = new ArrayList<CivilAgingState.Seed>();
        for (Person p : people.values()) {
            if (p.enrolledCycle > point.nativeCycle() || p.lastCycle > point.nativeCycle())
                throw new IllegalArgumentException("Original biography extends beyond the current native cycle");
            if (families.dependent(p.id) != null) continue;
            var years = legacyYears(p, point.nativeCycle());
            seeds.add(new CivilAgingState.Seed(p.id, CivilAgingState.Origin.LEGACY_PERSON, years, p.adultAgeAtEnrollment != 0,
                    p.adultAgeAtEnrollment != 0 && years.floor() == 100, p.dead));
        }
        for (FamilyState.Dependent child : families.dependents()) {
            var person = people.get(child.id()); var years = child.legacyYears(point.nativeCycle());
            seeds.add(new CivilAgingState.Seed(child.id(), CivilAgingState.Origin.LEGACY_DEPENDENT, years, true, years.floor() == 100,
                    person != null && person.dead));
        }
        CivilAgingState candidate = CivilAgingState.adopt(adoption, point, seeds);
        families.adoptCivil(candidate); civilAging = candidate; changes++; return true;
    }
    public long ageYears(UUID id, long cycle) {
        FamilyState.Dependent child = families.dependent(id);
        if (child != null) return child.age(cycle);
        Person p = people.get(id);
        if (p == null || p.adultAgeAtEnrollment == 0) return 0;
        if (civilAging != null) return civilAging.years(id);
        return (int) Math.min(100, p.adultAgeAtEnrollment
                + Math.max(0, cycle - p.enrolledCycle) / FamilyState.DEFAULT_CYCLES_PER_YEAR);
    }
    /** Existing owner-only biography/family views retain cap and unknown-age provenance. */
    public String ageDescription(UUID id, long cycle) {
        if (families.dependent(id) == null && (people.get(id) == null || people.get(id).adultAgeAtEnrollment == 0))
            return "chronological age unknown";
        long years = ageYears(id, cycle);
        if (civilAging == null) return years + " recorded years under legacy native cycles";
        var record = civilAging.age(id);
        String description = years + " recorded years under civil aging";
        if (record.legacyCapped()) description += "; older legacy chronology unknown";
        if (record.deceased()) description += "; frozen at native death observation";
        return description;
    }
    private static CivilAgeFraction legacyYears(Person p, long cycle) {
        if (cycle < p.enrolledCycle) throw new IllegalArgumentException("Civil adoption precedes an original enrollment");
        if (p.adultAgeAtEnrollment == 0) return CivilAgeFraction.ZERO;
        long elapsed = cycle - p.enrolledCycle;
        if (p.adultAgeAtEnrollment + elapsed / FamilyState.DEFAULT_CYCLES_PER_YEAR >= 100) return CivilAgeFraction.of(100);
        return CivilAgeFraction.of(p.adultAgeAtEnrollment).add(CivilAgeFraction.of(elapsed, FamilyState.DEFAULT_CYCLES_PER_YEAR));
    }
    /** Private memories are written only after an actual family lifecycle transition. */
    public void familyMemory(UUID id, long cycle, String kind, UUID other, String text) {
        Person p = people.get(id); if (p == null || cycle < 0) return;
        remember(p, cycle, kind, other, text, false); changes++;
    }
    public Collection<Person> people() { return List.copyOf(people.values()); }
    public Person person(UUID id) { return people.get(id); }
    public Collection<Academy> academies() { return List.copyOf(academies.values()); }
    public PlayerAcademyProgress.Profile playerAcademy(UUID player){
        return playerAcademies.getOrDefault(Objects.requireNonNull(player),PlayerAcademyProgress.Profile.EMPTY);
    }
    public boolean canTrackPlayerAcademy(UUID player){
        return player!=null&&(playerAcademies.containsKey(player)||playerAcademies.size()<PlayerAcademyProgress.MAX_STUDENTS);
    }
    /** Server-thread service supplies an exact previously checked transition; never resets a student's serial. */
    public boolean storePlayerAcademy(UUID player,PlayerAcademyProgress.Profile expected,PlayerAcademyProgress.Profile next){
        if(player==null||expected==null||next==null||!canTrackPlayerAcademy(player)||!playerAcademy(player).equals(expected)
                ||expected.revision()==Long.MAX_VALUE||next.revision()!=expected.revision()+1)return false;
        // Accept only the shape of a real enrollment, withdrawal or one successful exam.
        boolean valid;
        if(expected.enrollment()==null){
            var e=next.enrollment();
            valid=e!=null&&expected.enroll(e.country(),e.started(),e.baseline()).equals(next);
        }else if(next.certificates().equals(expected.certificates())){
            valid=expected.withdraw().equals(next);
        }else{
            var c=next.certificates().isEmpty()?null:next.certificates().getLast();
            valid=c!=null&&expected.exam(c.country(),c.awarded(),c.verifiedClears()).equals(next);
        }
        if(!valid||next.enrollment()!=null&&!academies.containsKey(next.enrollment().country())
                ||next.certificates().stream().anyMatch(c->!academies.containsKey(c.country())))return false;
        playerAcademies.put(player,next);changes++;return true;
    }
    public int untrackedPopulation() { return untrackedPopulation; }
    public boolean needsCycle(long cycle) { return nextWork() == null && cycle > completedCycle; }
    public List<UUID> candidateMentors(int country, Specialty specialty) {
        return instructorsByRegion.getOrDefault(region(country, specialty), new LinkedHashSet<>()).stream().limit(32).toList();
    }
    public List<UUID> candidatePredecessors(int country, Specialty specialty) {
        return predecessorsByRegion.getOrDefault(region(country, specialty), new LinkedHashSet<>()).stream().limit(32).toList();
    }
    public List<UUID> candidateGuardians(int country) {
        return guardiansByRegion.getOrDefault(country, new LinkedHashSet<>()).stream().limit(32).toList();
    }
    public boolean autonomousCareers() { return autonomousCareers; }
    public boolean retiredTeachingEnabled() { return Boolean.TRUE.equals(retiredTeaching); }
    /** Explicit prospective adoption; original active/dead and career fields keep their meanings. */
    public boolean retiredTeaching(boolean enabled) {
        if (retiredTeachingEnabled() == enabled) return false;
        retiredTeaching = enabled;
        instructorsByRegion.clear();
        people.values().forEach(this::indexInstructor);
        changes++; return true;
    }
    public boolean retiredManagementEnabled() { return Boolean.TRUE.equals(retiredManagement); }
    /** Independent prospective adoption; no native career, activity or wallet is changed. */
    public boolean retiredManagement(boolean enabled) {
        if (retiredManagementEnabled() == enabled) return false;
        retiredManagement = enabled; changes++; return true;
    }
    /** Biography eligibility only; the native paid service must also authenticate the current retired owner. */
    public boolean permitsRetiredManagement(UUID id) {
        Person person = people.get(id);
        return retiredManagementEnabled() && person != null && !person.active && !person.dead
                && (person.career == Career.ASSOCIATION || person.career == Career.CIVILIAN || person.career == Career.RESEARCHER);
    }
    private boolean mayInstruct(Person person) {
        return person != null && !person.dead && person.career == Career.INSTRUCTOR
                && (person.active || retiredTeachingEnabled());
    }
    public long establishedCycle() { return establishedCycle; }
    public boolean relationshipsEnabled() { return relationshipsEnabled; }
    public void settings(boolean careers, boolean relationships) {
        if (autonomousCareers != careers || relationshipsEnabled != relationships) {
            autonomousCareers = careers; relationshipsEnabled = relationships; changes++;
        }
    }

    public Person enroll(UUID id, Career career, Specialty specialty, String ambition, boolean canonical,
                         int age, boolean romanceOptIn, long cycle, long training, long raids) {
        Objects.requireNonNull(id);
        if (people.containsKey(id)) return people.get(id);
        if (people.size() >= MAX_PEOPLE) return null;
        if (cycle < 0 || training < 0 || raids < 0 || age < 0 || age > 100) throw new IllegalArgumentException("Invalid biography");
        if (career.immersionProfession() && (canonical || age < 18))
            throw new IllegalArgumentException("An immersion profession requires an adult original identity");
        Person person = new Person(id, career, specialty, ambition, canonical, age,
                !canonical && age >= 18 && romanceOptIn, cycle, training, raids);
        if (civilAging != null) civilAging.enroll(id, cycle, age);
        people.put(id, person); remember(person, cycle, "CAREER", null, "Began a career as " + display(career) + ".", true);
        changes++; return person;
    }

    /** Only a live, idle native adapter may request this. Native careers are never secretly rerolled. */
    public boolean changeCareer(UUID id, Career career, long cycle) {
        Person person = people.get(id);
        if (person == null || !person.active || person.canonical || career == null || career == Career.RETIRED
                || career == person.career || cycle < person.enrolledCycle
                || career.immersionProfession() && ageYears(id, cycle) < 18) return false;
        unindex(person); removeMentor(person); person.career = career; index(person);
        remember(person, cycle, "CAREER", null, "Changed career to " + display(career) + ".", true);
        changes++; return true;
    }

    public boolean beginCycle(long cycle, Collection<UUID> nativeIds) {
        if (cycle < 0 || (cursor < pending.size()) || cycle <= completedCycle) return false;
        var identities = nativeIds.stream().filter(Objects::nonNull).distinct()
                .sorted(Comparator.comparing((UUID id) -> !people.containsKey(id)).thenComparing(Comparator.naturalOrder())).toList();
        untrackedPopulation = Math.max(0, identities.size() - MAX_PEOPLE);
        pending = List.copyOf(identities.subList(0, Math.min(MAX_PEOPLE, identities.size())));
        if (establishedCycle < 0) establishedCycle = cycle;
        cursor = 0; workCycle = cycle;
        if (pending.isEmpty()) completedCycle = cycle;
        changes++; return true;
    }
    public UUID nextWork() { return cursor < pending.size() ? pending.get(cursor) : null; }
    public long workCycle() { return workCycle; }
    public int backlog() { return pending.size() - cursor; }
    public void finishWork(UUID id) {
        if (nextWork() == null || !nextWork().equals(id)) throw new IllegalStateException("Life work cursor mismatch");
        cursor++;
        if (cursor == pending.size()) { completedCycle = workCycle; pending = List.of(); cursor = 0; }
        changes++;
    }

    public boolean observe(UUID id, long cycle, long training, long raids, boolean active, boolean dead,
                           int country, Routine routine) {
        Person p = people.get(id); if (p == null) return false;
        if (cycle < p.lastCycle || training < 0 || raids < 0 || country < -1 || country > 63) return false;
        boolean changed = p.lastCycle != cycle || p.observedTraining != training || p.observedRaids != raids
                || p.active != active || p.dead != dead || p.country != country || p.routine != routine;
        if (!changed) return false;
        if (civilAging != null) civilAging.observeNativeDeath(id, dead, cycle);
        unindex(p);
        if (p.active && !active) {
            remember(p, cycle, dead ? "MEMORIAL" : "RETIREMENT", null,
                    dead ? "Died; their recorded life and relationships are retained." : "Retired from active service.", true);
            removeMentor(p);
            if (dead && p.partner != null) {
                Person survivor = people.get(p.partner);
                if (survivor != null) {
                    remember(survivor, cycle, "BEREAVEMENT", p.id, "Mourns a partner whose death was recorded by Hunter Society.", false);
                    survivor.partner = null; survivor.partnershipCycle = -1;
                }
                p.partner = null; p.partnershipCycle = -1;
            }
        }
        if (training > p.observedTraining) p.nativeTrainingCycle = cycle;
        p.lastCycle = cycle; p.observedTraining = training; p.observedRaids = raids;
        p.active = active; p.dead = dead; p.country = country; p.routine = routine;
        index(p);
        changes++; return true;
    }
    public void working(UUID id, long cycle) {
        Person p = people.get(id);
        if (p == null || !p.active || cycle <= p.lastCycle || p.career.combat()) return;
        p.routine = p.career == Career.INSTRUCTOR ? Routine.INSTRUCTING : Routine.WORKING; changes++;
    }
    /** Read-only existing professional work checkpoint, not a separate cooldown owner. */
    public boolean canRecordProfessionalWork(UUID id, long cycle) {
        Person p = people.get(id);
        return p != null && p.active && !p.dead && !p.career.combat()
                && cycle >= p.enrolledCycle && cycle > p.lastWorkCycle;
    }
    /** Called after actual native/commission/department work, never merely for an idle day. */
    public boolean recordProfessionalWork(UUID id, long cycle) {
        if (!canRecordProfessionalWork(id, cycle)) return false;
        Person p = people.get(id);
        p.lastWorkCycle = cycle;
        if (p.workDays < Integer.MAX_VALUE) p.workDays++;
        changes++; return true;
    }
    /** Called only after the original manager contract performs actual paid account work. */
    public boolean recordRetiredManagementWork(UUID id, long cycle) {
        Person person = people.get(id);
        if (!permitsRetiredManagement(id) || cycle < person.enrolledCycle || cycle <= person.lastWorkCycle) return false;
        person.lastWorkCycle = cycle;
        if (person.workDays < Integer.MAX_VALUE) person.workDays++;
        changes++; return true;
    }
    /** The completed academy transaction alone may extend the existing work checkpoint into retirement. */
    private boolean recordTeachingWork(UUID id, long cycle) {
        if (canRecordProfessionalWork(id, cycle)) return recordProfessionalWork(id, cycle);
        Person person = people.get(id);
        if (!mayInstruct(person) || person.active || cycle < person.enrolledCycle || cycle <= person.lastWorkCycle) return false;
        person.lastWorkCycle = cycle;
        if (person.workDays < Integer.MAX_VALUE) person.workDays++;
        changes++; return true;
    }
    public boolean assignMentor(UUID student, UUID instructor, long cycle) {
        return assignMentor(student, instructor, cycle, false);
    }
    /** The native adapter alone supplies current, verified continued-study eligibility. Nothing is migrated here. */
    public boolean assignMentor(UUID student, UUID instructor, long cycle, boolean continuedStudy) {
        Person pupil = people.get(student), teacher = people.get(instructor);
        if (pupil == null || teacher == null || !pupil.active || !mayInstruct(teacher) || student.equals(instructor)
                || teacher.career != Career.INSTRUCTOR || pupil.specialty != teacher.specialty
                || pupil.country < 0 || pupil.country != teacher.country || pupil.mentor != null
                || !AcademyQualifications.acceptsLessons(pupil.credential, continuedStudy)
                || pupilCounts.getOrDefault(instructor, 0) >= MAX_PUPILS) return false;
        pupil.mentor = instructor;
        pupilCounts.merge(instructor, 1, Integer::sum);
        Academy academy = academy(pupil.country);
        if (!academy.instructors.contains(instructor)) academy.instructors.add(instructor);
        remember(pupil, cycle, "MENTOR", instructor, "Accepted a mentor in " + display(pupil.specialty) + ".", true);
        changes++; return true;
    }
    public void releaseMentor(UUID student, long cycle) {
        Person pupil = people.get(student); if (pupil == null || pupil.mentor == null) return;
        UUID old = pupil.mentor; removeMentor(pupil);
        remember(pupil, cycle, "MENTOR", old, "Mentorship ended.", true); changes++;
    }
    public boolean canCompleteLesson(UUID student, UUID teacher, long cycle) {
        return canCompleteLesson(student, teacher, cycle, false);
    }
    public boolean canCompleteLesson(UUID student, UUID teacher, long cycle, boolean continuedStudy) {
        Person p = people.get(student), t = people.get(teacher);
        return p != null && t != null && p.active && mayInstruct(t) && teacher.equals(p.mentor)
                && t.career == Career.INSTRUCTOR && p.country >= 0 && p.country == t.country
                && p.specialty == t.specialty && AcademyQualifications.acceptsLessons(p.credential, continuedStudy)
                && cycle > p.lessonCycle && cycle > p.nativeTrainingCycle;
    }
    /** Call only after one native training transaction has actually completed. */
    public boolean completeLesson(UUID student, UUID teacher, long cycle, long nativeTrainingCount) {
        return completeLesson(student, teacher, cycle, nativeTrainingCount, false);
    }
    public boolean completeLesson(UUID student, UUID teacher, long cycle, long nativeTrainingCount, boolean continuedStudy) {
        if (!canCompleteLesson(student, teacher, cycle, continuedStudy)) return false;
        Person p = people.get(student);
        if (nativeTrainingCount <= p.observedTraining) return false;
        p.lessonCycle = cycle; p.observedTraining = nativeTrainingCount; p.nativeTrainingCycle = cycle;
        if (p.lessons < Integer.MAX_VALUE) p.lessons++;
        p.routine = Routine.STUDYING;
        Academy academy = academy(p.country);
        if (academy.completedLessons < Integer.MAX_VALUE) academy.completedLessons++;
        remember(p, cycle, "LESSON", teacher, "Completed a paid academy lesson.", true);
        recordTeachingWork(teacher, cycle);
        relationshipEvent(student, teacher, Activity.TRAINING, cycle, "academy:" + student, nativeTrainingCount);
        changes++; return true;
    }
    /**
     * Assess only a committed paid lesson on the same native cycle. The native
     * adapter supplies its actual cumulative raid counters. No credential
     * creates a raid result, native rank, mastery XP, license or reward.
     */
    public AcademyQualifications.Credential assessPaidLesson(UUID student, UUID teacher, long cycle,
            long nativeTraining, long nativeRaids, long nativeWins) {
        Person p = people.get(student), t = people.get(teacher);
        if (p == null || t == null || !p.active || !mayInstruct(t) || p.mentor == null || !p.mentor.equals(teacher)
                || p.lessonCycle != cycle || cycle < p.enrolledCycle || p.observedTraining != nativeTraining
                || nativeTraining < p.lessons || nativeRaids < p.observedRaids || nativeWins < 0 || nativeWins > nativeRaids
                || p.country < 0 || p.country != t.country || t.career != Career.INSTRUCTOR || p.specialty != t.specialty
                || p.credential != null && p.credential.cycle() >= cycle) return null;
        var assessed = AcademyQualifications.assess(p.credential, cycle, teacher, p.country, p.lessons,
                nativeTraining, nativeRaids, nativeWins);
        if (assessed == p.credential) return null;
        p.credential = assessed;
        remember(p, cycle, "ACADEMY_CERTIFICATE", null, "Earned " + assessed.tier().label
                + " in " + display(p.specialty) + " after a paid academy assessment.", true);
        changes++;
        return assessed;
    }

    public void recordNativeTraining(UUID id, long cycle, long counter) {
        Person p = people.get(id);
        if (p != null && counter >= p.observedTraining && cycle >= p.nativeTrainingCycle
                && (counter != p.observedTraining || cycle != p.nativeTrainingCycle)) {
            p.observedTraining = counter; p.nativeTrainingCycle = cycle; changes++;
        }
    }
    private Academy academy(int country) {
        if (country < 0 || country >= MAX_ACADEMIES) throw new IllegalArgumentException("Invalid academy country");
        return academies.computeIfAbsent(country, key -> new Academy(key, "Hunter Academy " + (key + 1)));
    }
    public void registerInstructor(UUID id) {
        Person person = people.get(id);
        if (!mayInstruct(person) || person.country < 0) return;
        Academy academy = academy(person.country);
        if (!academy.instructors.contains(id)) { academy.instructors.add(id); changes++; }
    }
    public boolean playerConversation(UUID hunter, UUID player, long cycle) {
        Person person = people.get(hunter);
        if (person == null || !person.active || cycle < 0 || player == null
                || person.playerConversations.getOrDefault(player, -1L) >= cycle
                || (!person.playerConversations.containsKey(player) && person.playerConversations.size() >= 16)) return false;
        person.playerConversations.put(player, cycle);
        remember(person, cycle, "CONVERSATION", player, "Spoke with a visiting Hunter.", false);
        changes++; return true;
    }
    public boolean canSupportPartner(UUID donor, UUID recipient, long cycle) {
        Person a = people.get(donor), b = people.get(recipient);
        return a != null && b != null && a.active && b.active && recipient.equals(a.partner)
                && donor.equals(b.partner) && cycle > a.supportCycle;
    }
    public boolean partnerSupport(UUID donor, UUID recipient, long cycle, long actualAmount) {
        if (actualAmount <= 0 || !canSupportPartner(donor, recipient, cycle)) return false;
        Person a = people.get(donor), b = people.get(recipient); a.supportCycle = cycle;
        remember(a, cycle, "FAMILY_SUPPORT", recipient, "Paid " + actualAmount + " gold to support an injured partner.", false);
        remember(b, cycle, "FAMILY_SUPPORT", donor, "Received " + actualAmount + " gold from a partner during recovery.", false);
        changes++; return true;
    }

    /** An event is eligible only when both identities participated in an actual native action. */
    public boolean relationshipEvent(UUID first, UUID second, Activity activity, long cycle,
                                     String stream, long sequence) {
        Person a = people.get(first), b = people.get(second);
        if (!relationshipsEnabled || a == null || b == null || first.equals(second)
                || activity == null || cycle < 0 || sequence < 0) return false;
        stream = metadata(stream, 96);
        if (stream.isBlank()) return false;
        String key = key(first, second);
        Relationship r = relationships.get(key);
        if (r == null) {
            if (relationships.size() >= MAX_RELATIONSHIPS || relationCount(first) >= MAX_RELATIONS_PER_PERSON
                    || relationCount(second) >= MAX_RELATIONS_PER_PERSON) return false;
            r = new Relationship(first, second); relationships.put(key, r);
            relationshipCounts.merge(first, 1, Integer::sum); relationshipCounts.merge(second, 1, Integer::sum);
        }
        long previous = r.checkpoints.getOrDefault(stream, -1L);
        if (sequence <= previous || cycle < r.lastCycle) return false;
        // Streams are event classes + durable source IDs, not arbitrary unbounded user strings.
        if (!r.checkpoints.containsKey(stream) && r.checkpoints.size() >= 12) return false;
        r.checkpoints.put(stream, sequence);
        int trust = switch (activity) { case RAID_SUCCESS -> 5; case RESCUE -> 15; case BETRAYAL -> -35;
            case RAID_FAILURE -> -1; case COMPETITION -> 1; default -> 2; };
        int affection = switch (activity) { case RESCUE -> 8; case RAID_SUCCESS -> 3;
            case CONVERSATION -> 4; case BETRAYAL -> -25; default -> 1; };
        int rivalry = switch (activity) { case BETRAYAL -> 30; case COMPETITION -> 4; case RAID_FAILURE -> 2;
            case RESCUE -> -8; default -> -1; };
        r.trust = clamp(r.trust + trust, -100, 100); r.affection = clamp(r.affection + affection, -100, 100);
        r.rivalry = clamp(r.rivalry + rivalry, 0, 100); r.lastCycle = cycle;
        if (r.interactions < Integer.MAX_VALUE) r.interactions++;
        String text = switch (activity) { case TRAINING -> "Trained together."; case RAID_SUCCESS -> "Returned from a successful shared raid.";
            case RAID_FAILURE -> "Survived a failed shared raid."; case RESCUE -> "Helped in an actual rescue.";
            case BETRAYAL -> "Recorded a witnessed betrayal."; case CONVERSATION -> "Spent time together.";
            case COMPETITION -> "Competed in a recorded event."; };
        remember(a, cycle, activity.name(), second, text, activity != Activity.CONVERSATION);
        remember(b, cycle, activity.name(), first, text, activity != Activity.CONVERSATION);
        if (a.active && b.active && a.partner == null && b.partner == null
                && ageYears(first, cycle) >= 18 && ageYears(second, cycle) >= 18
                && a.romanceOptIn && b.romanceOptIn && !a.canonical && !b.canonical
                && !families.related(first, second)
                && r.interactions >= 12 && r.trust >= 60 && r.affection >= 40 && r.rivalry < 20) {
            a.partner = second; b.partner = first;
            a.partnershipCycle = cycle; b.partnershipCycle = cycle;
            remember(a, cycle, "PARTNER", second, "Both chose a committed relationship.", false);
            remember(b, cycle, "PARTNER", first, "Both chose a committed relationship.", false);
        }
        if (activity == Activity.BETRAYAL && r.trust < 0 && second.equals(a.partner)) {
            a.partner = null; b.partner = null;
            a.partnershipCycle = -1; b.partnershipCycle = -1;
            remember(a, cycle, "SEPARATION", second, "Ended a relationship after a recorded betrayal.", false);
            remember(b, cycle, "SEPARATION", first, "Ended a relationship after a recorded betrayal.", false);
        }
        changes++; return true;
    }
    /** Professional succession connects existing native identities; it does not invent children or spawn NPCs. */
    public boolean succession(UUID former, UUID successor, long cycle) {
        Person a = people.get(former), b = people.get(successor);
        if (a == null || b == null || a.active || !b.active || a.canonical || b.canonical
                || a.successor != null || b.predecessor != null || a.id.equals(b.id)
                || a.country < 0 || a.country != b.country || a.specialty != b.specialty
                || b.enrolledCycle <= a.enrolledCycle) return false;
        a.successor = successor; b.predecessor = former;
        unindex(a);
        if (b.career == Career.HUNTER && a.career.specialist()) b.career = a.career;
        remember(b, cycle, "SUCCESSION", former, "Took up a retired or deceased Hunter's professional legacy.", true);
        changes++; return true;
    }
    public RelationshipView relationship(UUID a, UUID b) {
        Relationship r = relationships.get(key(a, b)); if (r == null) return null;
        Person first = people.get(r.first);
        Bond bond = first != null && r.second.equals(first.partner) ? Bond.PARTNER : r.rivalry >= 30 ? Bond.RIVAL
                : r.trust >= 25 ? Bond.FRIEND : Bond.ACQUAINTANCE;
        return new RelationshipView(r.first, r.second, bond, r.trust, r.affection, r.rivalry, r.interactions, r.lastCycle);
    }
    public View publicView(UUID id) {
        Person p = people.get(id); if (p == null) return null;
        return new View(p.id, p.career, p.specialty, p.ambition, p.routine, p.mentor, p.lessons, p.active,
                p.memories.stream().filter(Memory::publicRecord).toList());
    }
    private long relationCount(UUID id) { return relationshipCounts.getOrDefault(id, 0); }
    private static String region(int country, Specialty specialty) { return country + ":" + specialty.name(); }
    private void indexInstructor(Person person) {
        if (person.country >= 0 && mayInstruct(person))
            instructorsByRegion.computeIfAbsent(region(person.country, person.specialty), ignored -> new LinkedHashSet<>()).add(person.id);
    }
    private void index(Person p) {
        if (p.country < 0) return;
        String key = region(p.country, p.specialty);
        indexInstructor(p);
        if (p.active && p.career == Career.ASSOCIATION) guardiansByRegion.computeIfAbsent(p.country, ignored -> new LinkedHashSet<>()).add(p.id);
        if (!p.active && !p.canonical && p.successor == null) predecessorsByRegion.computeIfAbsent(key, ignored -> new LinkedHashSet<>()).add(p.id);
    }
    private void unindex(Person p) {
        String key = region(p.country, p.specialty);
        var teachers = instructorsByRegion.get(key); if (teachers != null) teachers.remove(p.id);
        var predecessors = predecessorsByRegion.get(key); if (predecessors != null) predecessors.remove(p.id);
        var guardians = guardiansByRegion.get(p.country); if (guardians != null) guardians.remove(p.id);
    }
    private void removeMentor(Person p) {
        if (p.mentor != null) { pupilCounts.computeIfPresent(p.mentor, (id, count) -> count <= 1 ? null : count - 1); p.mentor = null; }
    }
    private static String key(UUID a, UUID b) { return a.compareTo(b) < 0 ? a + "/" + b : b + "/" + a; }
    private static String display(Enum<?> value) { return value.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' '); }
    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }
    private static String limited(String value, int limit) {
        if (value == null || value.length() > limit || value.chars().anyMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029))
            throw new IllegalArgumentException("Invalid life text");
        return value;
    }
    private static String metadata(String value, int limit) {
        limited(value, limit);
        if (!value.chars().allMatch(c -> c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'
                || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == ':' || c == '/'))
            throw new IllegalArgumentException("Invalid life event metadata");
        return value;
    }
    private static void remember(Person p, long cycle, String kind, UUID other, String text, boolean visible) {
        p.memories.add(new Memory(cycle, metadata(kind, 32), other, limited(text, 180), visible));
        if (p.memories.size() > MAX_MEMORIES) p.memories.removeFirst();
    }

    public String toJson() {
        JsonObject root = new JsonObject(); root.addProperty("schema", physiologyPolicy != null ? 6 : retiredManagement != null ? 5 : retiredTeaching != null ? 4 : civilAging == null ? 2 : 3);
        root.addProperty("autonomousCareers", autonomousCareers); root.addProperty("relationshipsEnabled", relationshipsEnabled);
        if (retiredTeaching != null) root.addProperty("retiredTeaching", retiredTeaching);
        if (retiredManagement != null) root.addProperty("retiredManagement", retiredManagement);
        root.addProperty("workCycle", workCycle); root.addProperty("completedCycle", completedCycle); root.addProperty("cursor", cursor);
        root.addProperty("establishedCycle", establishedCycle);
        root.addProperty("untrackedPopulation", untrackedPopulation);
        root.add("pending", JSON.toJsonTree(pending));
        root.add("families", JsonParser.parseString(families.toJson()));
        if (civilAging != null) root.add("civilAging", CivilAgingCodec.write(civilAging));
        if (physiologyPolicy != null) root.add("physiology", HunterPhysiologyCodec.writePolicy(physiologyPolicy));
        JsonArray persons = new JsonArray();
        people.values().forEach(p -> {
            JsonObject row = JSON.toJsonTree(p).getAsJsonObject();
            if (p.physiology != null) row.add("physiology", HunterPhysiologyCodec.write(p.physiology));
            persons.add(row);
        }); root.add("people", persons);
        JsonArray bonds = new JsonArray(); relationships.values().forEach(r -> bonds.add(JSON.toJsonTree(r))); root.add("relationships", bonds);
        JsonArray schools = new JsonArray(); academies.values().forEach(a -> schools.add(JSON.toJsonTree(a))); root.add("academies", schools);
        JsonArray courses=new JsonArray();
        playerAcademies.forEach((id,profile)->{
            JsonObject row=new JsonObject();row.addProperty("id",id.toString());row.addProperty("revision",profile.revision());
            row.add("certificates",JSON.toJsonTree(profile.certificates()));
            if(profile.enrollment()!=null)row.add("enrollment",JSON.toJsonTree(profile.enrollment()));
            courses.add(row);
        });root.add("playerAcademies",courses);
        String json = JSON.toJson(root);
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_JSON_BYTES) throw new IllegalStateException("Life checkpoint too large");
        return json;
    }

    /** Reject, rather than reroll, malformed or future saves; outer native owner preserves the raw tag. */
    public static LifeState fromJson(String json) {
        if (json == null || json.getBytes(StandardCharsets.UTF_8).length > MAX_JSON_BYTES) throw new IllegalArgumentException("Life checkpoint too large");
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        long schema=number(root,"schema",1,6);
        if (schema < 6 && root.has("physiology")) throw new IllegalArgumentException("Physiology requires explicit life schema 6");
        if(schema==1&&root.has("playerAcademies"))throw new IllegalArgumentException("Academy records require life schema 2");
        if (schema < 3 && root.has("civilAging")) throw new IllegalArgumentException("Civil chronology cannot downgrade to legacy cycles");
        if (schema < 4 && root.has("retiredTeaching")) throw new IllegalArgumentException("Retired teaching requires explicit life schema 4");
        if (schema < 5 && root.has("retiredManagement")) throw new IllegalArgumentException("Retired management requires explicit life schema 5");
        if (schema == 3) CivilAgingCodec.keys(root, java.util.Set.of("schema", "autonomousCareers", "relationshipsEnabled", "workCycle", "completedCycle", "cursor", "establishedCycle",
                "untrackedPopulation", "pending", "families", "civilAging", "people", "relationships", "academies", "playerAcademies"), java.util.Set.of());
        if (schema == 4) CivilAgingCodec.keys(root, java.util.Set.of("schema", "autonomousCareers", "relationshipsEnabled", "workCycle", "completedCycle", "cursor", "establishedCycle",
                "untrackedPopulation", "pending", "families", "people", "relationships", "academies", "playerAcademies", "retiredTeaching"), java.util.Set.of("civilAging"));
        if (schema == 5) CivilAgingCodec.keys(root, java.util.Set.of("schema", "autonomousCareers", "relationshipsEnabled", "workCycle", "completedCycle", "cursor", "establishedCycle",
                "untrackedPopulation", "pending", "families", "people", "relationships", "academies", "playerAcademies", "retiredManagement"), java.util.Set.of("civilAging", "retiredTeaching"));
        if (schema == 6) CivilAgingCodec.keys(root, java.util.Set.of("schema", "autonomousCareers", "relationshipsEnabled", "workCycle", "completedCycle", "cursor", "establishedCycle",
                "untrackedPopulation", "pending", "families", "people", "relationships", "academies", "playerAcademies", "civilAging", "physiology"), java.util.Set.of("retiredTeaching", "retiredManagement"));
        LifeState state = new LifeState();
        state.autonomousCareers = bool(root, "autonomousCareers"); state.relationshipsEnabled = bool(root, "relationshipsEnabled");
        if (schema >= 4 && root.has("retiredTeaching")) state.retiredTeaching = bool(root, "retiredTeaching");
        if (schema >= 5 && root.has("retiredManagement")) state.retiredManagement = bool(root, "retiredManagement");
        if (schema == 6) state.physiologyPolicy = HunterPhysiologyCodec.readPolicy(CivilAgingCodec.object(root, "physiology"));
        state.workCycle = number(root, "workCycle", -1, Long.MAX_VALUE); state.completedCycle = number(root, "completedCycle", -1, state.workCycle);
        state.establishedCycle = number(root, "establishedCycle", -1, Long.MAX_VALUE);
        state.untrackedPopulation = (int) number(root, "untrackedPopulation", 0, Integer.MAX_VALUE);
        List<UUID> pending = new ArrayList<>(); var pendingIds = new HashSet<UUID>();
        for (JsonElement item : array(root, "pending", MAX_PEOPLE)) {
            UUID id = UUID.fromString(item.getAsString()); if (!pendingIds.add(id)) throw new IllegalArgumentException("Duplicate life work"); pending.add(id);
        }
        state.pending = List.copyOf(pending); state.cursor = (int) number(root, "cursor", 0, pending.size());
        for (JsonElement item : array(root, "people", MAX_PEOPLE)) {
            JsonObject p = item.getAsJsonObject(); UUID id = uuid(p, "id", false);
            Career career = Career.valueOf(string(p, "career", 32)); Specialty specialty = Specialty.valueOf(string(p, "specialty", 32));
            long enrolled = number(p, "enrolledCycle", 0, Long.MAX_VALUE);
            Person person = new Person(id, career, specialty, string(p, "ambition", 80), bool(p, "canonical"),
                    (int) number(p, "adultAgeAtEnrollment", 0, 100), bool(p, "romanceOptIn"), enrolled,
                    number(p, "observedTraining", 0, Long.MAX_VALUE), number(p, "observedRaids", 0, Long.MAX_VALUE));
            person.lastCycle = number(p, "lastCycle", enrolled - 1, Long.MAX_VALUE);
            person.nativeTrainingCycle = number(p, "nativeTrainingCycle", -1, Long.MAX_VALUE);
            person.lessonCycle = number(p, "lessonCycle", -1, Long.MAX_VALUE);
            person.supportCycle = number(p, "supportCycle", -1, Long.MAX_VALUE);
            person.lessons = (int) number(p, "lessons", 0, Integer.MAX_VALUE); person.workDays = (int) number(p, "workDays", 0, Integer.MAX_VALUE);
            if (p.has("credential")) {
                JsonObject c = p.getAsJsonObject("credential");
                person.credential = new AcademyQualifications.Credential(
                        AcademyQualifications.Tier.valueOf(string(c, "tier", 32)),
                        number(c, "cycle", enrolled, person.lessonCycle), uuid(c, "instructor", false),
                        (int) number(c, "country", 0, 63), (int) number(c, "paidLessons", 1, person.lessons),
                        number(c, "nativeTraining", 0, Long.MAX_VALUE), number(c, "nativeRaids", 0, Long.MAX_VALUE),
                        number(c, "nativeWins", 0, Long.MAX_VALUE));
            }
            person.lastWorkCycle = number(p, "lastWorkCycle", -1, Long.MAX_VALUE);
            if (p.has("physiology")) {
                if (schema < 6) throw new IllegalArgumentException("A physiology record cannot downgrade its original owner");
                person.physiology = HunterPhysiologyCodec.read(CivilAgingCodec.object(p, "physiology"));
            }
            person.active = bool(p, "active"); person.dead = bool(p, "dead");
            if (person.active && person.dead) throw new IllegalArgumentException("Dead active biography");
            if (person.romanceOptIn && (person.canonical || person.adultAgeAtEnrollment < 18)) throw new IllegalArgumentException("Invalid romance policy");
            person.routine = Routine.valueOf(string(p, "routine", 32)); person.country = (int) number(p, "country", -1, 63);
            JsonObject conversations = p.getAsJsonObject("playerConversations");
            if (conversations == null || conversations.size() > 16) throw new IllegalArgumentException("Invalid conversation checkpoint");
            for (var entry : conversations.entrySet()) person.playerConversations.put(UUID.fromString(entry.getKey()), integral(entry.getValue(), 0, Long.MAX_VALUE));
            person.mentor = uuid(p, "mentor", true); person.partner = uuid(p, "partner", true);
            person.partnershipCycle = p.has("partnershipCycle") ? number(p, "partnershipCycle", -1, Long.MAX_VALUE)
                    : person.partner == null ? -1 : person.enrolledCycle;
            person.predecessor = uuid(p, "predecessor", true); person.successor = uuid(p, "successor", true);
            for (JsonElement memory : array(p, "memories", MAX_MEMORIES)) {
                JsonObject m = memory.getAsJsonObject();
                person.memories.add(new Memory(number(m, "cycle", 0, Long.MAX_VALUE), metadata(string(m, "kind", 32), 32),
                        uuid(m, "other", true), string(m, "text", 180), bool(m, "publicRecord")));
            }
            if (state.people.put(id, person) != null) throw new IllegalArgumentException("Duplicate life identity");
        }
        for (JsonElement item : array(root, "relationships", MAX_RELATIONSHIPS)) {
            JsonObject r = item.getAsJsonObject(); UUID a = uuid(r, "first", false), b = uuid(r, "second", false);
            if (a.equals(b) || !state.people.containsKey(a) || !state.people.containsKey(b)) throw new IllegalArgumentException("Invalid relationship identity");
            Relationship relation = new Relationship(a, b);
            relation.trust = (int) number(r, "trust", -100, 100); relation.affection = (int) number(r, "affection", -100, 100);
            relation.rivalry = (int) number(r, "rivalry", 0, 100); relation.interactions = (int) number(r, "interactions", 0, Integer.MAX_VALUE);
            relation.lastCycle = number(r, "lastCycle", -1, Long.MAX_VALUE);
            JsonObject checkpoints = r.getAsJsonObject("checkpoints");
            if (checkpoints == null || checkpoints.size() > 12) throw new IllegalArgumentException("Invalid relation checkpoints");
            for (var entry : checkpoints.entrySet()) relation.checkpoints.put(metadata(entry.getKey(), 96), integral(entry.getValue(), 0, Long.MAX_VALUE));
            if (state.relationships.put(key(a, b), relation) != null) throw new IllegalArgumentException("Duplicate relationship");
            state.relationshipCounts.merge(a, 1, Integer::sum); state.relationshipCounts.merge(b, 1, Integer::sum);
        }
        for (JsonElement item : array(root, "academies", MAX_ACADEMIES)) {
            JsonObject a = item.getAsJsonObject(); int country = (int) number(a, "country", 0, 63);
            Academy academy = new Academy(country, string(a, "name", 80));
            academy.completedLessons = (int) number(a, "completedLessons", 0, Integer.MAX_VALUE);
            for (JsonElement id : array(a, "instructors", MAX_PEOPLE)) {
                UUID instructor = UUID.fromString(id.getAsString());
                if (!state.people.containsKey(instructor) || academy.instructors.contains(instructor)) throw new IllegalArgumentException("Invalid academy instructor");
                academy.instructors.add(instructor);
            }
            if (state.academies.put(country, academy) != null) throw new IllegalArgumentException("Duplicate academy");
        }
        if(schema>=2)for(JsonElement item:array(root,"playerAcademies",PlayerAcademyProgress.MAX_STUDENTS)){
            JsonObject row=item.getAsJsonObject();UUID id=uuid(row,"id",false);
            var certificates=new ArrayList<PlayerAcademyProgress.Certificate>();
            for(JsonElement entry:array(row,"certificates",PlayerAcademyProgress.Course.values().length)){
                JsonObject c=entry.getAsJsonObject();
                int region=(int)number(c,"country",0,63);
                if(!state.academies.containsKey(region))throw new IllegalArgumentException("Unknown certificate academy");
                certificates.add(new PlayerAcademyProgress.Certificate(
                        PlayerAcademyProgress.Course.valueOf(string(c,"course",32)),region,
                        number(c,"started",0,Long.MAX_VALUE),number(c,"awarded",0,Long.MAX_VALUE),
                        number(c,"baseline",0,Long.MAX_VALUE),number(c,"verifiedClears",0,Long.MAX_VALUE)));
            }
            PlayerAcademyProgress.Enrollment enrollment=null;
            if(row.has("enrollment")){
                JsonObject e=row.getAsJsonObject("enrollment");int region=(int)number(e,"country",0,63);
                if(!state.academies.containsKey(region))throw new IllegalArgumentException("Unknown enrolled academy");
                enrollment=new PlayerAcademyProgress.Enrollment(region,number(e,"started",0,Long.MAX_VALUE),number(e,"baseline",0,Long.MAX_VALUE));
            }
            var profile=new PlayerAcademyProgress.Profile(number(row,"revision",1,Long.MAX_VALUE),certificates,enrollment);
            if(state.playerAcademies.put(id,profile)!=null)throw new IllegalArgumentException("Duplicate player academy record");
        }
        if (root.has("families")) state.families = FamilyState.fromJson(root.get("families").toString());
        if (root.has("civilAging")) {
            state.civilAging = CivilAgingCodec.read(CivilAgingCodec.object(root, "civilAging"));
            state.families.bindCivil(state.civilAging);
            var expected = new HashSet<>(state.people.keySet());
            state.families.dependents().forEach(child -> expected.add(child.id()));
            if (!state.civilAging.ages.keySet().equals(expected)) throw new IllegalArgumentException("Civil chronology differs from original identities");
            for (var age : state.civilAging.ages.values()) {
                Person person = state.people.get(age.id);
                if (age.deceased() != (person != null && person.dead)) throw new IllegalArgumentException("Chronology does not match original native death observation");
                if (state.families.dependent(age.id) != null) continue;
                if (person == null || age.origin != CivilAgingState.Origin.LEGACY_PERSON && age.origin != CivilAgingState.Origin.NEW_PERSON
                        || age.known != (person.adultAgeAtEnrollment != 0)) throw new IllegalArgumentException("Invalid original biography chronology");
                if (age.origin == CivilAgingState.Origin.LEGACY_PERSON) {
                    var years = legacyYears(person, state.civilAging.adoptedAt.nativeCycle());
                    if (!age.initialYears.equals(years) || age.legacyCapped != (age.known && years.floor() == 100))
                        throw new IllegalArgumentException("Original biography age was reinterpreted");
                } else if (age.sourceCycle != person.enrolledCycle || !age.initialYears.equals(CivilAgeFraction.of(person.adultAgeAtEnrollment)))
                    throw new IllegalArgumentException("Prospective biography age differs from original enrollment");
            }
        } else if (state.families.hasCivilRecords()) throw new IllegalArgumentException("Prospective family proofs require their original life owner");
        if (state.physiologyPolicy != null) {
            var policy = state.physiologyPolicy; var aging = state.civilAging;
            if (aging == null || !policy.civilAdoption().equals(aging.adoption())
                    || policy.adoptedCycle() < aging.adoptedAt().nativeCycle()
                    || policy.adoptedAt().nativeCycle() < aging.adoptedAt().nativeCycle()
                    || policy.adoptedAt().nativeCycle() > aging.checkpoint().nativeCycle()
                    || policy.adoptedAt().gameTime() < aging.adoptedAt().gameTime()
                    || policy.adoptedAt().gameTime() > aging.greatestGameTime)
                throw new IllegalArgumentException("Physiology requires its exact original civil owner");
            for (Person person : state.people.values()) if (person.physiology != null)
                person.physiology.validate(policy, person, aging);
        }
        state.families.validateReferences(state.people.keySet());
        for (Person p : state.people.values()) {
            state.index(p);
            if (p.mentor != null) state.pupilCounts.merge(p.mentor, 1, Integer::sum);
            if (state.relationCount(p.id) > MAX_RELATIONS_PER_PERSON) throw new IllegalArgumentException("Too many relationships");
            for (UUID reference : new UUID[]{p.mentor, p.partner, p.predecessor, p.successor})
                if (reference != null && (reference.equals(p.id) || !state.people.containsKey(reference))) throw new IllegalArgumentException("Invalid life reference");
            if (p.credential != null && (p.id.equals(p.credential.instructor())
                    || !state.people.containsKey(p.credential.instructor())
                    || !state.academies.containsKey(p.credential.country())))
                throw new IllegalArgumentException("Invalid saved academy credential reference");
            if (p.partner != null && !p.id.equals(state.people.get(p.partner).partner)) throw new IllegalArgumentException("Nonmutual partnership");
            if (p.partner == null && p.partnershipCycle != -1 || p.partner != null && (p.partnershipCycle < 0
                    || p.partnershipCycle != state.people.get(p.partner).partnershipCycle
                    || state.families.related(p.id, p.partner))) throw new IllegalArgumentException("Invalid saved partnership");
            if (p.predecessor != null && !p.id.equals(state.people.get(p.predecessor).successor)) throw new IllegalArgumentException("Nonmutual succession");
            if (p.successor != null && !p.id.equals(state.people.get(p.successor).predecessor)) throw new IllegalArgumentException("Nonmutual succession");
        }
        if (state.pupilCounts.values().stream().anyMatch(count -> count > MAX_PUPILS)) throw new IllegalArgumentException("Mentor capacity exceeded");
        return state;
    }
    private static JsonArray array(JsonObject root, String key, int max) {
        JsonElement value = root.get(key); if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() > max) throw new IllegalArgumentException("Invalid life " + key);
        return value.getAsJsonArray();
    }
    private static String string(JsonObject root, String key, int max) {
        JsonElement value = root.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("Invalid life " + key);
        return limited(value.getAsString(), max);
    }
    private static boolean bool(JsonObject root, String key) {
        JsonElement value = root.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException("Invalid life " + key);
        return value.getAsBoolean();
    }
    private static UUID uuid(JsonObject root, String key, boolean optional) {
        JsonElement value = root.get(key); if (optional && (value == null || value.isJsonNull())) return null;
        return UUID.fromString(string(root, key, 36));
    }
    private static long number(JsonObject root, String key, long min, long max) { return integral(root.get(key), min, max); }
    private static long integral(JsonElement value, long min, long max) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Invalid life number");
        long result;
        try { result = value.getAsBigDecimal().longValueExact(); } catch (ArithmeticException invalid) { throw new IllegalArgumentException("Invalid life integer", invalid); }
        if (result < min || result > max) throw new IllegalArgumentException("Life number out of range"); return result;
    }
}
