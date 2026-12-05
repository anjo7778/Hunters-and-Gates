package com.huntersandgates.society;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Private prospective learning efficiencies inside the original native Hunter growth owner. */
public record NativeDisciplineTalents(UUID hunter, Map<Discipline, Aptitude> disciplines,
                                     NativePaidLessonReceipt lastLesson, NativeSparringReceipt lastSparring) {
    public static final String RULE = "native-discipline-learning-v1";
    public enum Discipline { PHYSICAL, WEAPON_TECHNIQUE, ARCANE, HEALING }

    /** Existing source and schema-1 callers do not invent a historical training bout. */
    public NativeDisciplineTalents(UUID hunter, Map<Discipline, Aptitude> disciplines, NativePaidLessonReceipt lastLesson) {
        this(hunter, disciplines, lastLesson, null);
    }

    /** Earned efficiency is not XP, a spendable resource, or a count of invented activities. */
    public record Aptitude(int initialPermille, long earnedPermille) {
        public Aptitude {
            if (initialPermille < 850 || initialPermille > 1_150 || earnedPermille < 0)
                throw new IllegalArgumentException("Invalid native discipline aptitude");
        }
        Aptitude improve() {
            return earnedPermille == Long.MAX_VALUE ? this : new Aptitude(initialPermille, earnedPermille + 1);
        }
    }

    public NativeDisciplineTalents {
        Objects.requireNonNull(hunter); Objects.requireNonNull(disciplines);
        if (disciplines.size() != Discipline.values().length)
            throw new IllegalArgumentException("Missing or unknown native discipline");
        var copy = new EnumMap<Discipline, Aptitude>(Discipline.class);
        for (var discipline : Discipline.values()) {
            var aptitude = Objects.requireNonNull(disciplines.get(discipline));
            if (aptitude.initialPermille() != initial(hunter, discipline))
                throw new IllegalArgumentException("Native discipline belongs to another identity or rule");
            copy.put(discipline, aptitude);
        }
        if (lastLesson != null && !hunter.equals(lastLesson.hunter()))
            throw new IllegalArgumentException("Foreign native lesson checkpoint");
        if (lastSparring != null && !hunter.equals(lastSparring.hunter()))
            throw new IllegalArgumentException("Foreign native sparring checkpoint");
        disciplines = Collections.unmodifiableMap(copy);
    }

    /** No rank, family, morality, old aptitude, presence, clock or player enters this authored distribution. */
    public static NativeDisciplineTalents enroll(UUID hunter) {
        Objects.requireNonNull(hunter);
        var values = new EnumMap<Discipline, Aptitude>(Discipline.class);
        for (var discipline : Discipline.values()) values.put(discipline, new Aptitude(initial(hunter, discipline), 0));
        return new NativeDisciplineTalents(hunter, values, null);
    }

    /**
     * Preserve the frozen legacy scalar. Only the admitted source supplies a discipline.
     * The existing native arithmetic accepts at most 10,000 permille; this numeric
     * projection does not erase earned efficiency or establish a terminal level.
     */
    public int efficiency(int legacyPermille, Discipline discipline) {
        if (legacyPermille < 1 || legacyPermille > 10_000) throw new IllegalArgumentException("Invalid legacy efficiency");
        var value = disciplines.get(Objects.requireNonNull(discipline));
        long factor = value.initialPermille() + Math.min(10_000_000L, value.earnedPermille());
        return (int) Math.clamp((long) legacyPermille * factor / 1_000, 1, 10_000);
    }

    /** Disabled completions still consume their original native cycle and training checkpoint. */
    public NativeDisciplineTalents completedLesson(NativePaidLessonReceipt receipt, boolean mayImprove) {
        Objects.requireNonNull(receipt);
        if (!hunter.equals(receipt.hunter())) throw new IllegalArgumentException("Foreign native paid lesson");
        if (lastLesson != null && (receipt.cycle() <= lastLesson.cycle()
                || receipt.trainingSessions() <= lastLesson.trainingSessions())) return this;
        var values = improved(receipt.discipline(), mayImprove);
        return new NativeDisciplineTalents(hunter, values, receipt, lastSparring);
    }

    /** The enclosing original medical receipt owns replay protection; no second support counter is created. */
    NativeDisciplineTalents completedMedical(NativeMedicalSupportReceipt receipt, boolean mayImprove) {
        if (!hunter.equals(receipt.hunter())) throw new IllegalArgumentException("Foreign native medical work");
        // A full useful health point is the disclosed provisional learning threshold.
        if (!mayImprove || receipt.restoredMilliHealth() < 1_000) return this;
        return new NativeDisciplineTalents(hunter, improved(Discipline.HEALING, true), lastLesson, lastSparring);
    }

    /** Original native cycles limit repeated practice; a paused completed source remains consumed. */
    NativeDisciplineTalents completedSparring(NativeSparringReceipt receipt, boolean mayImprove) {
        Objects.requireNonNull(receipt);
        if (!hunter.equals(receipt.hunter())) throw new IllegalArgumentException("Foreign completed native sparring");
        if (lastSparring != null && (receipt.cycle() <= lastSparring.cycle()
                || receipt.startedTick() <= lastSparring.completedTick()
                || receipt.match().equals(lastSparring.match()))) return this;
        return new NativeDisciplineTalents(hunter, improved(receipt.discipline(), mayImprove), lastLesson, receipt);
    }

    private Map<Discipline, Aptitude> improved(Discipline discipline, boolean allowed) {
        if (!allowed) return disciplines;
        var values = new EnumMap<Discipline, Aptitude>(disciplines);
        values.put(discipline, values.get(discipline).improve());
        return values;
    }

    private static int initial(UUID id, Discipline discipline) {
        // Explicit salts are versioned semantic names, never enum ordinal persistence.
        long salt = switch (discipline) {
            case PHYSICAL -> 0x7d26b41f9a086c13L;
            case WEAPON_TECHNIQUE -> 0x51abf62d0e38c749L;
            case ARCANE -> 0x2e618f5ac93740bdL;
            case HEALING -> 0x6c3a290d8157e4fbL;
        };
        long value = mix(id.getMostSignificantBits()) ^ Long.rotateLeft(mix(id.getLeastSignificantBits()), 23) ^ salt;
        // Provisional 31 authored steps. These are not measured population rarity categories.
        return 850 + 10 * (int) Long.remainderUnsigned(mix(value), 31);
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
