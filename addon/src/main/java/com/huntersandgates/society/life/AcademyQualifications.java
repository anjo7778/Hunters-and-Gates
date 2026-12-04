package com.huntersandgates.society.life;

import java.math.BigInteger;
import java.util.Objects;
import java.util.UUID;

/** Qualification evidence from paid native lessons and recorded field activity; no rank, XP or item award. */
public final class AcademyQualifications {
    public enum Tier {
        FOUNDATIONS(8, 8, 0, 0, "Foundations"),
        FIELD_READY(20, 20, 5, 2, "Field qualification"),
        ADVANCED(40, 40, 12, 6, "Advanced specialization");

        public final int lessons, training, raids, wins;
        public final String label;
        Tier(int lessons, int training, int raids, int wins, String label) {
            this.lessons = lessons; this.training = training; this.raids = raids; this.wins = wins;
            this.label = label;
        }
        public boolean meets(int paidLessons, long nativeTraining, long nativeRaids, long nativeWins) {
            return paidLessons >= lessons && nativeTraining >= training && nativeRaids >= raids && nativeWins >= wins;
        }
    }

    /** Frozen evidence at the actual assessment; later retirement or migration cannot rewrite it. */
    public record Credential(Tier tier, long cycle, UUID instructor, int country,
                             int paidLessons, long nativeTraining, long nativeRaids, long nativeWins) {
        public Credential {
            Objects.requireNonNull(tier); Objects.requireNonNull(instructor);
            if (cycle < 0 || country < 0 || country > 63 || !valid(paidLessons, nativeTraining, nativeRaids, nativeWins)
                    || !tier.meets(paidLessons, nativeTraining, nativeRaids, nativeWins))
                throw new IllegalArgumentException("Invalid earned academy credential");
        }
    }

    private AcademyQualifications() {}

    public static Tier next(Credential credential) {
        if (credential == null) return Tier.FOUNDATIONS;
        int index = credential.tier().ordinal() + 1;
        return index == Tier.values().length ? null : Tier.values()[index];
    }

    /** Further paid practice preserves the earned certificate; it does not invent another qualification. */
    public static boolean acceptsLessons(Credential credential, boolean continuationActive) {
        return continuationActive || next(credential) != null;
    }

    /** The same five-level teaching requirement, without narrowing continued levels to a primitive carrier. */
    public static boolean mentorLevelGap(BigInteger pupil, BigInteger teacher) {
        return pupil != null && teacher != null && pupil.signum() > 0 && teacher.signum() > 0
                && teacher.compareTo(pupil.add(BigInteger.valueOf(5))) >= 0;
    }

    /** Call only after the owning native lesson transaction commits. At most one tier per actual assessment. */
    public static Credential assess(Credential previous, long cycle, UUID instructor, int country,
                                     int paidLessons, long nativeTraining, long nativeRaids, long nativeWins) {
        Objects.requireNonNull(instructor);
        if (cycle < 0 || country < 0 || country > 63 || !valid(paidLessons, nativeTraining, nativeRaids, nativeWins))
            throw new IllegalArgumentException("Invalid academy assessment evidence");
        if (previous != null && (cycle <= previous.cycle() || paidLessons <= previous.paidLessons()
                || nativeTraining <= previous.nativeTraining() || nativeRaids < previous.nativeRaids()
                || nativeWins < previous.nativeWins())) return previous;
        Tier target = next(previous);
        if (target == null || !target.meets(paidLessons, nativeTraining, nativeRaids, nativeWins)) return previous;
        return new Credential(target, cycle, instructor, country, paidLessons, nativeTraining, nativeRaids, nativeWins);
    }

    private static boolean valid(int paidLessons, long training, long raids, long wins) {
        return paidLessons >= 0 && training >= paidLessons && raids >= 0 && wins >= 0 && wins <= raids;
    }
}
