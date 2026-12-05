package com.huntersandgates.society.life;

import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import java.math.BigInteger;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Prospective chronology within the original LifeState. It grants no health,
 * lifespan, power, population, work, money or awakening. All elapsed amounts are
 * accepted civil days; original native-cycle records keep their original units.
 */
public final class CivilAgingState {
    public static final int DAYS_PER_YEAR = 365;
    public static final int MAX_IDENTITIES = LifeState.MAX_PEOPLE + FamilyState.MAX_DEPENDENTS;
    // Retain canceled factors as well as the current normalized fraction. Every
    // historical anchor then divides this basis, reserving room for /365 and
    // each identity's original (at most 365-cycle) fractional year.
    public static final int MAX_CARRY_BITS = 280;
    public static final CivilAgeFraction MAX_DAYS = CivilAgeFraction.of(CalendarPosition.MAX_SOLAR_DAY);
    public enum Origin { LEGACY_PERSON, LEGACY_DEPENDENT, NEW_PERSON, NEW_DEPENDENT }
    public enum Status { ADOPTED, ADVANCING, DISABLED, CLOCK_UNAVAILABLE, OWNER_NOT_READY, CLOCK_CHANGED, TIME_DISCONTINUITY, NUMERIC_LIMIT }
    public enum Event { PARENT_AT_BIRTH, BIRTHDAY, AWAKENING, SLUMBER_ONSET }
    public enum WitnessRole { FIRST_BIRTH_PARENT, SECOND_BIRTH_PARENT, LAST_BIRTHDAY, ADULTHOOD, AWAKENING, SLUMBER_ONSET }
    public record WitnessKey(UUID dependent, WitnessRole role) {
        public WitnessKey { Objects.requireNonNull(dependent); Objects.requireNonNull(role); }
    }
    record BirthProofs(Proof firstParent, Proof secondParent) {}

    /** A committed original solar-clock checkpoint, never a wall-clock timestamp. */
    public record Observation(UUID epoch, long settingsRevision, LivingTimeSettings settings,
                              CalendarPosition position, long gameTime, long nativeCycle) {
        public Observation {
            Objects.requireNonNull(epoch); Objects.requireNonNull(settings); Objects.requireNonNull(position);
            if (settingsRevision < 0 || gameTime < 0 || nativeCycle < 0 || !settings.enabled())
                throw new IllegalArgumentException("Invalid civil-aging clock checkpoint");
        }
    }
    public record Seed(UUID id, Origin origin, CivilAgeFraction years, boolean known, boolean legacyCapped, boolean dead) {
        public Seed {
            Objects.requireNonNull(id); Objects.requireNonNull(origin); Objects.requireNonNull(years);
            if (years.compareTo(CivilAgeFraction.of(100)) > 0 || !known && !years.equals(CivilAgeFraction.ZERO)
                    || legacyCapped && (!known || !years.equals(CivilAgeFraction.of(100)))
                    || origin != Origin.LEGACY_PERSON && origin != Origin.LEGACY_DEPENDENT)
                throw new IllegalArgumentException("Invalid legacy age anchor");
        }
    }
    /** Original chronology is immutable. Only native death suspension is accumulated. */
    public static final class Age {
        final UUID id;
        final Origin origin;
        final long sourceCycle;
        final CivilAgeFraction initialYears, startDays;
        final boolean known, legacyCapped;
        CivilAgeFraction deadDays = CivilAgeFraction.ZERO;
        CivilAgeFraction frozenAt;
        long lastStatusCycle;

        Age(UUID id, Origin origin, long cycle, CivilAgeFraction years, CivilAgeFraction start,
            boolean known, boolean capped, boolean dead) {
            this.id = Objects.requireNonNull(id); this.origin = Objects.requireNonNull(origin);
            sourceCycle = cycle; initialYears = Objects.requireNonNull(years); startDays = Objects.requireNonNull(start);
            this.known = known; legacyCapped = capped; frozenAt = dead ? start : null; lastStatusCycle = cycle;
        }
        public UUID id() { return id; }
        public Origin origin() { return origin; }
        public long sourceCycle() { return sourceCycle; }
        public CivilAgeFraction initialYears() { return initialYears; }
        public CivilAgeFraction startDays() { return startDays; }
        public boolean known() { return known; }
        public boolean legacyCapped() { return legacyCapped; }
        public boolean deceased() { return frozenAt != null; }
    }
    /** The age proof binds one original family identity, its parents, and its admitted clock checkpoint. */
    public record Proof(Event event, UUID adoption, UUID subject, UUID dependent, UUID firstParent, UUID secondParent,
                        long nativeCycle, CivilAgeFraction progressDays, CivilAgeFraction deadDays, Observation clock) {
        public Proof {
            Objects.requireNonNull(event); Objects.requireNonNull(adoption); Objects.requireNonNull(subject);
            Objects.requireNonNull(dependent); Objects.requireNonNull(firstParent); Objects.requireNonNull(secondParent);
            Objects.requireNonNull(progressDays); Objects.requireNonNull(deadDays); Objects.requireNonNull(clock);
            if (nativeCycle < clock.nativeCycle() || firstParent.compareTo(secondParent) >= 0
                    || dependent.equals(firstParent) || dependent.equals(secondParent)
                    || (event == Event.PARENT_AT_BIRTH ? !subject.equals(firstParent) && !subject.equals(secondParent) : !subject.equals(dependent)))
                throw new IllegalArgumentException("Invalid civil family event identity");
        }
    }

    final UUID adoption;
    final Observation adoptedAt;
    final LinkedHashMap<UUID, Age> ages = new LinkedHashMap<>();
    // Only actual issued family receipts are retained. This is bounded by six
    // roles per dependent; ordinary clock observations never append history.
    final LinkedHashMap<WitnessKey, Proof> witnesses = new LinkedHashMap<>();
    Observation checkpoint;
    CivilAgeFraction days = CivilAgeFraction.ZERO;
    BigInteger carryDenominator = BigInteger.ONE;
    boolean enabled = true;
    boolean continuous = true;
    boolean exhausted;
    Status status = Status.ADOPTED;
    Status lastExclusion;
    long excludedIntervals, excludedNativeTicks, changes;
    long greatestGameTime;

    CivilAgingState(UUID adoption, Observation adoptedAt) {
        this.adoption = Objects.requireNonNull(adoption); this.adoptedAt = Objects.requireNonNull(adoptedAt); checkpoint = adoptedAt;
        greatestGameTime = adoptedAt.gameTime();
    }
    public static CivilAgingState adopt(UUID adoption, Observation point, Collection<Seed> seeds) {
        if (seeds.size() > MAX_IDENTITIES) throw new IllegalArgumentException("Too many original civil identities");
        CivilAgingState state = new CivilAgingState(adoption, point);
        for (Seed seed : seeds) {
            Age age = new Age(seed.id(), seed.origin(), point.nativeCycle(), seed.years(), CivilAgeFraction.ZERO,
                    seed.known(), seed.legacyCapped(), seed.dead());
            if (state.ages.put(age.id, age) != null) throw new IllegalArgumentException("Duplicate original civil identity");
        }
        return state;
    }
    public UUID adoption() { return adoption; }
    public Observation adoptedAt() { return adoptedAt; }
    public Observation checkpoint() { return checkpoint; }
    public boolean enabled() { return enabled; }
    public boolean exhausted() { return exhausted; }
    public Status status() { return status; }
    public Status lastExclusion() { return lastExclusion; }
    public long excludedIntervals() { return excludedIntervals; }
    public long excludedNativeTicks() { return excludedNativeTicks; }
    public CivilAgeFraction acceptedDays() { return days; }
    public long changes() { return changes; }
    public Age age(UUID id) { return ages.get(id); }
    public Map<UUID, Age> ages() { return Map.copyOf(ages); }

    /** The enclosing native owner bounds events even while the civil clock is held. */
    void validateNativeCycle(long nativeCycle) {
        if (nativeCycle < 0 || adoptedAt.nativeCycle() > nativeCycle || checkpoint.nativeCycle() > nativeCycle)
            throw new IllegalArgumentException("Civil chronology exceeds its original native owner cycle");
        for (Age age : ages.values()) {
            if (age.sourceCycle > nativeCycle || age.lastStatusCycle > nativeCycle)
                throw new IllegalArgumentException("Civil age anchor exceeds its original native owner cycle");
        }
        for (Proof proof : witnesses.values()) {
            if (proof.nativeCycle() > nativeCycle || proof.clock().nativeCycle() > nativeCycle)
                throw new IllegalArgumentException("Civil family witness exceeds its original native owner cycle");
        }
    }

    /** Expected native ticks must explain the complete solar change; offline jumps cannot pass this test. */
    public void observe(Observation current) {
        Objects.requireNonNull(current);
        if (current.equals(checkpoint) && continuous) return;
        if (current.nativeCycle() < checkpoint.nativeCycle()) {
            // Native cycle provenance is monotonic. Retain the last valid
            // boundary until its owner is reconciled; never persist a rewind.
            if (continuous || status != Status.TIME_DISCONTINUITY) {
                exclude(Status.TIME_DISCONTINUITY); continuous = false; changes = saturatedAdd(changes, 1);
            }
            return;
        }
        Observation previous = checkpoint;
        Status excluded = null;
        if (exhausted) excluded = Status.NUMERIC_LIMIT;
        else if (!enabled) excluded = Status.DISABLED;
        else if (!continuous) excluded = lastExclusion == null ? Status.CLOCK_UNAVAILABLE : lastExclusion;
        else if (!previous.epoch().equals(current.epoch()) || previous.settingsRevision() != current.settingsRevision()
                || !previous.settings().equals(current.settings())) excluded = Status.CLOCK_CHANGED;
        else if (current.gameTime() < previous.gameTime() || current.nativeCycle() < previous.nativeCycle()) excluded = Status.TIME_DISCONTINUITY;
        else {
            boolean explained;
            try { explained = previous.position().advance(current.gameTime() - previous.gameTime(), previous.settings()).equals(current.position()); }
            catch (ArithmeticException | IllegalArgumentException | IllegalStateException unsupported) { explained = false; }
            if (!explained) excluded = Status.TIME_DISCONTINUITY;
            else try {
                    CivilAgeFraction advance = positionDays(current.position()).subtract(positionDays(previous.position()));
                    CivilAgeFraction next = days.add(advance);
                    BigInteger basis = carryDenominator.divide(carryDenominator.gcd(advance.denominator())).multiply(advance.denominator());
                    if (next.compareTo(MAX_DAYS) > 0 || basis.bitLength() > MAX_CARRY_BITS)
                        throw new IllegalArgumentException("Civil chronology range exhausted");
                    days = next; carryDenominator = basis; status = Status.ADVANCING;
            } catch (ArithmeticException | IllegalArgumentException | IllegalStateException invalid) {
                exhausted = true; excluded = Status.NUMERIC_LIMIT;
            }
        }
        if (excluded != null) {
            exclude(excluded);
            if (current.gameTime() >= previous.gameTime()) excludedNativeTicks = saturatedAdd(excludedNativeTicks, current.gameTime() - previous.gameTime());
        }
        checkpoint = current; greatestGameTime = Math.max(greatestGameTime, current.gameTime()); continuous = !exhausted;
        changes = saturatedAdd(changes, 1);
    }
    public void unavailable(Status reason) {
        if (reason != Status.CLOCK_UNAVAILABLE && reason != Status.OWNER_NOT_READY)
            throw new IllegalArgumentException("Unsupported civil-aging deferral");
        if (exhausted) reason = Status.NUMERIC_LIMIT;
        if (!continuous && status == reason) return;
        exclude(reason); continuous = false; changes = saturatedAdd(changes, 1);
    }
    /** A policy transition itself consumes its boundary, even if no intermediate tick was observed. */
    public void enabled(boolean value, Observation boundary) {
        if (boundary == null) unavailable(Status.CLOCK_UNAVAILABLE); else observe(boundary);
        if (enabled == value) return;
        if (value && exhausted) throw new IllegalStateException("Civil age numeric range is exhausted; its original record is preserved");
        enabled = value;
        if (!value && !exhausted) exclude(Status.DISABLED);
        else if (!exhausted) status = Status.ADOPTED;
        changes = saturatedAdd(changes, 1);
    }
    private void exclude(Status reason) {
        if (status != reason) excludedIntervals = saturatedAdd(excludedIntervals, 1);
        status = reason; lastExclusion = reason;
    }

    public CivilAgeFraction exactYears(UUID id) {
        Age age = require(id);
        if (!age.known) return CivilAgeFraction.ZERO;
        CivilAgeFraction until = age.frozenAt == null ? days : age.frozenAt;
        return age.initialYears.add(until.subtract(age.startDays).subtract(age.deadDays).divide(DAYS_PER_YEAR));
    }
    public long years(UUID id) { return exactYears(id).floor(); }

    /** New biography enrollment uses its original owner-authored initial age, never old calendar time. */
    void enroll(UUID id, long cycle, int initialAge) {
        if (ages.containsKey(id)) return; // An awakened dependent keeps its existing civil identity and age.
        if (cycle < checkpoint.nativeCycle() || initialAge < 0 || initialAge > 100)
            throw new IllegalArgumentException("Invalid prospective adult age");
        add(new Age(id, Origin.NEW_PERSON, cycle, CivilAgeFraction.of(initialAge), days, initialAge != 0, false, false));
    }
    BirthProofs born(UUID id, UUID firstParent, UUID secondParent, long cycle) {
        var firstKey = new WitnessKey(id, WitnessRole.FIRST_BIRTH_PARENT);
        var secondKey = new WitnessKey(id, WitnessRole.SECOND_BIRTH_PARENT);
        if (!mayRecord(cycle) || ages.containsKey(id) || ages.size() >= MAX_IDENTITIES
                || witnesses.containsKey(firstKey) || witnesses.containsKey(secondKey)
                || witnesses.size() > FamilyState.MAX_DEPENDENTS * WitnessRole.values().length - 2)
            throw new IllegalStateException("Civil birth identity, timeline or witness capacity is unavailable");
        // Construct and validate everything before installing any original
        // anchor or witness. A rejected birth must leave no orphan receipt.
        Proof first = newProof(Event.PARENT_AT_BIRTH, firstParent, id, firstParent, secondParent, cycle);
        Proof second = newProof(Event.PARENT_AT_BIRTH, secondParent, id, firstParent, secondParent, cycle);
        roleMatches(WitnessRole.FIRST_BIRTH_PARENT, first); roleMatches(WitnessRole.SECOND_BIRTH_PARENT, second);
        Age newborn = new Age(id, Origin.NEW_DEPENDENT, cycle, CivilAgeFraction.ZERO, days, true, false, false);
        ages.put(id, newborn); witnesses.put(firstKey, first); witnesses.put(secondKey, second);
        changes = saturatedAdd(changes, 1); return new BirthProofs(first, second);
    }
    private void add(Age age) {
        if (ages.size() >= MAX_IDENTITIES || ages.containsKey(age.id)) throw new IllegalStateException("Civil identity capacity or collision");
        ages.put(age.id, age); changes = saturatedAdd(changes, 1);
    }
    /** Only LifeState's observation of an original native status transition calls this method. */
    void observeNativeDeath(UUID id, boolean dead, long cycle) {
        Age age = require(id);
        if (cycle < age.lastStatusCycle || dead == age.deceased()) return;
        if (dead) age.frozenAt = days;
        else { age.deadDays = age.deadDays.add(days.subtract(age.frozenAt)); age.frozenAt = null; }
        age.lastStatusCycle = cycle; changes = saturatedAdd(changes, 1);
    }
    boolean mayRecord(long cycle) { return cycle >= checkpoint.nativeCycle() && cycle >= adoptedAt.nativeCycle(); }
    Proof issue(WitnessRole role, Event event, UUID subject, UUID dependent, UUID first, UUID second, long cycle) {
        if (event == Event.PARENT_AT_BIRTH) throw new IllegalArgumentException("Birth receipts require their original atomic birth transition");
        Proof proof = newProof(event, subject, dependent, first, second, cycle);
        roleMatches(role, proof);
        WitnessKey key = new WitnessKey(dependent, role); Proof previous = witnesses.get(key);
        if (previous != null && role != WitnessRole.LAST_BIRTHDAY && !previous.equals(proof))
            throw new IllegalStateException("An original completed family witness cannot be replaced");
        if (previous == null && witnesses.size() >= FamilyState.MAX_DEPENDENTS * WitnessRole.values().length)
            throw new IllegalStateException("Original family witness capacity exhausted");
        if (!proof.equals(previous)) { witnesses.put(key, proof); changes = saturatedAdd(changes, 1); }
        return proof;
    }
    private Proof newProof(Event event, UUID subject, UUID dependent, UUID first, UUID second, long cycle) {
        if (!mayRecord(cycle)) throw new IllegalStateException("Family event precedes its civil age checkpoint");
        Age age = require(subject);
        CivilAgeFraction excluded = currentDeadDays(age);
        return new Proof(event, adoption, subject, dependent, first, second, cycle, days, excluded, checkpoint);
    }
    CivilAgeFraction validateProof(Proof proof, WitnessRole role, Event event, UUID subject, UUID dependent, UUID first, UUID second, long cycle) {
        if (proof == null || proof.event() != event || !adoption.equals(proof.adoption())
                || !subject.equals(proof.subject()) || !dependent.equals(proof.dependent())
                || !first.equals(proof.firstParent()) || !second.equals(proof.secondParent()) || proof.nativeCycle() != cycle)
            throw new IllegalArgumentException("Civil family proof does not bind its original event");
        roleMatches(role, proof);
        if (!proof.equals(witnesses.get(new WitnessKey(dependent, role))))
            throw new IllegalArgumentException("Civil family proof differs from its original issued witness");
        Age age = require(subject);
        if (!age.known || cycle < age.sourceCycle || !hasCarry(proof.progressDays()) || !hasCarry(proof.deadDays())
                || proof.progressDays().compareTo(age.startDays) < 0
                || proof.progressDays().compareTo(days) > 0 || proof.deadDays().compareTo(currentDeadDays(age)) > 0
                || proof.clock().nativeCycle() < adoptedAt.nativeCycle()
                || proof.clock().nativeCycle() > checkpoint.nativeCycle() || proof.clock().gameTime() > greatestGameTime
                || proof.clock().epoch().equals(checkpoint.epoch()) && (proof.clock().gameTime() > checkpoint.gameTime()
                || proof.clock().settingsRevision() > checkpoint.settingsRevision()
                || positionDays(proof.clock().position()).compareTo(positionDays(checkpoint.position())) > 0))
            throw new IllegalArgumentException("Future or unsupported civil family age proof");
        var years = age.initialYears.add(proof.progressDays().subtract(age.startDays).subtract(proof.deadDays()).divide(DAYS_PER_YEAR));
        if (years.compareTo(exactYears(subject)) > 0) throw new IllegalArgumentException("A historical age cannot exceed the original current age");
        return years;
    }
    static void roleMatches(WitnessRole role, Proof proof) {
        boolean valid = switch (role) {
            case FIRST_BIRTH_PARENT -> proof.event() == Event.PARENT_AT_BIRTH && proof.subject().equals(proof.firstParent());
            case SECOND_BIRTH_PARENT -> proof.event() == Event.PARENT_AT_BIRTH && proof.subject().equals(proof.secondParent());
            case LAST_BIRTHDAY, ADULTHOOD -> proof.event() == Event.BIRTHDAY;
            case AWAKENING -> proof.event() == Event.AWAKENING;
            case SLUMBER_ONSET -> proof.event() == Event.SLUMBER_ONSET;
        };
        if (!valid) throw new IllegalArgumentException("Civil family witness role mismatch");
    }
    private CivilAgeFraction currentDeadDays(Age age) {
        return age.frozenAt == null ? age.deadDays : age.deadDays.add(days.subtract(age.frozenAt));
    }
    private Age require(UUID id) {
        Age age = ages.get(id); if (age == null) throw new IllegalStateException("Missing original civil age identity"); return age;
    }
    boolean hasCarry(CivilAgeFraction value) { return carryDenominator.mod(value.denominator()).signum() == 0; }
    static CivilAgeFraction positionDays(CalendarPosition point) {
        BigInteger day = BigInteger.valueOf(point.solarDay()).multiply(point.denominator());
        BigInteger offset = BigInteger.valueOf(point.phase().start()).multiply(point.denominator())
                .add(point.numerator().multiply(BigInteger.valueOf(point.phase().span())));
        return new CivilAgeFraction(day.multiply(BigInteger.valueOf(24_000)).add(offset), point.denominator().multiply(BigInteger.valueOf(24_000)));
    }
    static long saturatedAdd(long a, long b) { return b > Long.MAX_VALUE - a ? Long.MAX_VALUE : a + b; }
}
