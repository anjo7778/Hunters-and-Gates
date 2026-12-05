package com.huntersandgates.society.life;

import java.util.Objects;
import java.util.UUID;
import com.huntersandgates.evolution.time.LivingTimeSettings;

/**
 * One prospective condition record inside the original LifeState.Person.
 * Chronology, injury, health, death and resources remain their original owners.
 */
public record HunterPhysiologyState(UUID hunter, UUID adoption, UUID civilAdoption,
        CivilAgeFraction adoptedYears, CivilAgeFraction observedYears, CivilAgeFraction wearYears,
        Clock checkpoint, long adoptedCycle, long observedCycle,
        Availability availability, boolean continuous) {
    public static final CivilAgeFraction THRESHOLD_YEARS = CivilAgeFraction.of(60);
    public static final CivilAgeFraction MAX_WEAR_YEARS = CivilAgeFraction.of(50);
    public static final double MIN_CONDITION = 0.75;

    /** Original profile presence/lifecycle, not another death or retirement flag. */
    public enum Availability { PRESENT, DEAD, MISSING, INELIGIBLE }

    /** The civil owner retains the solar fraction; this dependent checkpoint never duplicates it. */
    public record Clock(UUID epoch, long settingsRevision, LivingTimeSettings settings,
                        long gameTime, long nativeCycle) {
        public Clock {
            Objects.requireNonNull(epoch); Objects.requireNonNull(settings);
            if (settingsRevision < 0 || gameTime < 0 || nativeCycle < 0 || !settings.enabled())
                throw new IllegalArgumentException("Invalid original physiology clock boundary");
        }
        static Clock from(CivilAgingState.Observation value) {
            return new Clock(value.epoch(), value.settingsRevision(), value.settings(), value.gameTime(), value.nativeCycle());
        }
    }

    /** Explicit independent option, stored only in the same original LifeState. */
    public record Policy(UUID adoption, UUID civilAdoption, CivilAgingState.Observation adoptedAt,
                         long adoptedCycle, boolean enabled) {
        public Policy {
            Objects.requireNonNull(adoption); Objects.requireNonNull(civilAdoption); Objects.requireNonNull(adoptedAt);
            if (adoptedCycle < adoptedAt.nativeCycle()) throw new IllegalArgumentException("Physiology adoption precedes its native clock");
        }
        public Policy enabled(boolean value) { return new Policy(adoption, civilAdoption, adoptedAt, adoptedCycle, value); }
    }

    /** Supplied only from the existing civil owner and an actual original profile lookup. */
    public record Observation(UUID hunter, UUID civilAdoption, CivilAgeFraction years,
            CivilAgingState.Observation clock, long nativeCycle, Availability availability, boolean clockVerified) {
        public Observation {
            Objects.requireNonNull(hunter); Objects.requireNonNull(civilAdoption); Objects.requireNonNull(years);
            Objects.requireNonNull(clock); Objects.requireNonNull(availability);
            if (nativeCycle < clock.nativeCycle()) throw new IllegalArgumentException("Physiology observation precedes its original clock");
        }
    }

    public HunterPhysiologyState {
        Objects.requireNonNull(hunter); Objects.requireNonNull(adoption); Objects.requireNonNull(civilAdoption);
        Objects.requireNonNull(adoptedYears); Objects.requireNonNull(observedYears); Objects.requireNonNull(wearYears);
        Objects.requireNonNull(checkpoint); Objects.requireNonNull(availability);
        if (adoptedCycle < 0 || observedCycle < adoptedCycle || checkpoint.nativeCycle() > observedCycle
                || observedYears.compareTo(adoptedYears) < 0 || wearYears.compareTo(MAX_WEAR_YEARS) > 0
                || wearYears.compareTo(eligibleYears(adoptedYears, observedYears)) > 0
                || continuous && availability != Availability.PRESENT)
            throw new IllegalArgumentException("Invalid original physiology checkpoint");
    }

    public static HunterPhysiologyState adopt(Policy policy, Observation point) {
        if (!policy.civilAdoption().equals(point.civilAdoption())
                || point.availability() != Availability.PRESENT || !point.clockVerified()
                || point.nativeCycle() < policy.adoptedCycle())
            throw new IllegalArgumentException("Original chronology and living identity are required for physiology adoption");
        return new HunterPhysiologyState(point.hunter(), policy.adoption(), policy.civilAdoption(),
                point.years(), point.years(), CivilAgeFraction.ZERO, Clock.from(point.clock()), point.nativeCycle(),
                point.nativeCycle(), point.availability(), policy.enabled());
    }

    /** A verified original interval is consumed once; no disabled or unavailable interval is banked. */
    public HunterPhysiologyState observe(Policy policy, Observation point) {
        if (!hunter.equals(point.hunter()) || !adoption.equals(policy.adoption())
                || !civilAdoption.equals(policy.civilAdoption()) || !civilAdoption.equals(point.civilAdoption()))
            throw new IllegalArgumentException("Physiology belongs to another original owner");
        if (point.nativeCycle() < observedCycle || point.years().compareTo(observedYears) < 0
                || point.clock().nativeCycle() < checkpoint.nativeCycle()
                || point.clock().gameTime() < checkpoint.gameTime())
            return suspend(); // Retain the proven boundary; a rewind cannot be persisted as a new baseline.
        boolean ready = policy.enabled() && point.clockVerified() && point.availability() == Availability.PRESENT;
        boolean sameClock = checkpoint.epoch().equals(point.clock().epoch())
                && checkpoint.settingsRevision() == point.clock().settingsRevision()
                && checkpoint.settings().equals(point.clock().settings());
        CivilAgeFraction nextWear = wearYears;
        if (ready && continuous && availability == Availability.PRESENT && sameClock) {
            CivilAgeFraction increment = eligibleYears(observedYears, point.years());
            CivilAgeFraction remaining = MAX_WEAR_YEARS.subtract(wearYears);
            nextWear = increment.compareTo(remaining) >= 0 ? MAX_WEAR_YEARS : wearYears.add(increment);
        }
        return new HunterPhysiologyState(hunter, adoption, civilAdoption, adoptedYears, point.years(), nextWear,
                Clock.from(point.clock()), adoptedCycle, point.nativeCycle(), point.availability(), ready);
    }

    public HunterPhysiologyState suspend() {
        return !continuous ? this : new HunterPhysiologyState(hunter, adoption, civilAdoption,
                adoptedYears, observedYears, wearYears, checkpoint, adoptedCycle, observedCycle, availability, false);
    }

    /** Authored tuning: 0.5 percentage points per future eligible year, with a 0.75 floor. */
    public double conditionFactor() {
        double years = wearYears.numerator().doubleValue() / wearYears.denominator().doubleValue();
        return Math.max(MIN_CONDITION, Math.min(1.0, 1.0 - years / 200.0));
    }

    static CivilAgeFraction eligibleYears(CivilAgeFraction from, CivilAgeFraction to) {
        if (to.compareTo(from) < 0) throw new IllegalArgumentException("Physiology chronology moved backwards");
        CivilAgeFraction start = from.compareTo(THRESHOLD_YEARS) < 0 ? THRESHOLD_YEARS : from;
        return to.compareTo(start) <= 0 ? CivilAgeFraction.ZERO : to.subtract(start);
    }

    /** Cross-owner validation runs after the original Life and civil records have both decoded. */
    public void validate(Policy policy, LifeState.Person person, CivilAgingState aging) {
        var age = aging == null ? null : aging.age(person.id());
        if (!person.id().equals(hunter) || person.canonical() || age == null || !age.known() || age.legacyCapped()
                || !adoption.equals(policy.adoption()) || !civilAdoption.equals(policy.civilAdoption())
                || !civilAdoption.equals(aging.adoption()) || adoptedCycle < policy.adoptedCycle()
                || adoptedCycle < person.enrolledCycle() || observedYears.compareTo(aging.exactYears(hunter)) > 0
                || checkpoint.nativeCycle() < policy.adoptedAt().nativeCycle()
                || checkpoint.nativeCycle() > aging.checkpoint().nativeCycle()
                || checkpoint.gameTime() < policy.adoptedAt().gameTime()
                || checkpoint.gameTime() > aging.greatestGameTime
                || checkpoint.epoch().equals(aging.checkpoint().epoch())
                    && (checkpoint.settingsRevision() > aging.checkpoint().settingsRevision()
                        || checkpoint.settingsRevision() == aging.checkpoint().settingsRevision()
                            && !checkpoint.settings().equals(aging.checkpoint().settings()))
                || checkpoint.epoch().equals(policy.adoptedAt().epoch())
                    && checkpoint.settingsRevision() == policy.adoptedAt().settingsRevision()
                    && !checkpoint.settings().equals(policy.adoptedAt().settings()))
            throw new IllegalArgumentException("Physiology differs from its original biography or civil owner");
    }
}
