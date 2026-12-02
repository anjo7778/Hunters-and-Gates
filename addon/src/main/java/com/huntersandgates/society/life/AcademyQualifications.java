package com.huntersandgates.society.life;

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

    /** Provisional curricula: actual additional paid study and native raid experience, not invented role-specific combat metrics. */
    public enum Track {
        FRONTLINE(20,7,4), PROTECTION(24,6,3), MARKSMAN(20,8,4), ARCANE(26,6,3),
        MEDIC(26,5,3), SCOUT(20,10,4), GENERAL(20,7,4);
        public final int lessons, raids, wins;
        Track(int lessons,int raids,int wins){this.lessons=lessons;this.raids=raids;this.wins=wins;}
    }

    /** Freeze the actual field qualification baseline so later field work, not lifetime totals alone, qualifies. */
    public record Specialization(Track track,long fieldCycle,int fieldLessons,long fieldTraining,long fieldRaids,long fieldWins) {
        public Specialization {
            Objects.requireNonNull(track);
            if(fieldCycle<0||!valid(fieldLessons,fieldTraining,fieldRaids,fieldWins)
                    ||!Tier.FIELD_READY.meets(fieldLessons,fieldTraining,fieldRaids,fieldWins))
                throw new IllegalArgumentException("Invalid field qualification baseline");
        }
        static Specialization from(Track track,Credential field){
            if(field==null||field.tier()!=Tier.FIELD_READY)throw new IllegalArgumentException("Missing field qualification");
            return new Specialization(track,field.cycle(),field.paidLessons(),field.nativeTraining(),field.nativeRaids(),field.nativeWins());
        }
        boolean fieldReady(long raids,long wins){
            return raids>=fieldRaids&&wins>=fieldWins&&wins-fieldWins<=raids-fieldRaids
                    &&raids-fieldRaids>=track.raids&&wins-fieldWins>=track.wins;
        }
        boolean meets(long cycle,int lessons,long training,long raids,long wins){
            return cycle>fieldCycle&&lessons>=fieldLessons&&training>=fieldTraining
                    &&lessons-fieldLessons>=track.lessons&&training-fieldTraining>=lessons-fieldLessons&&fieldReady(raids,wins);
        }
    }

    /** Frozen evidence at the actual assessment; later retirement or migration cannot rewrite it. */
    public record Credential(Tier tier, long cycle, UUID instructor, int country,
                             int paidLessons, long nativeTraining, long nativeRaids, long nativeWins,
                             Specialization specialization) {
        public Credential {
            Objects.requireNonNull(tier); Objects.requireNonNull(instructor);
            if (cycle < 0 || country < 0 || country > 63 || !valid(paidLessons, nativeTraining, nativeRaids, nativeWins)
                    || !tier.meets(paidLessons, nativeTraining, nativeRaids, nativeWins)
                    || specialization!=null&&(tier!=Tier.ADVANCED||!specialization.meets(cycle,paidLessons,nativeTraining,nativeRaids,nativeWins)))
                throw new IllegalArgumentException("Invalid earned academy credential");
        }
        /** Legacy schema-1 records do not claim a specialty examination that never occurred. */
        public Credential(Tier tier,long cycle,UUID instructor,int country,int paidLessons,long nativeTraining,long nativeRaids,long nativeWins){
            this(tier,cycle,instructor,country,paidLessons,nativeTraining,nativeRaids,nativeWins,null);
        }
    }

    private AcademyQualifications() {}

    public static Tier next(Credential credential) {
        if (credential == null) return Tier.FOUNDATIONS;
        int index = credential.tier().ordinal() + 1;
        return index == Tier.values().length ? null : Tier.values()[index];
    }

    public static Credential assess(Credential previous,long cycle,UUID instructor,int country,
                                     int paidLessons,long nativeTraining,long nativeRaids,long nativeWins){
        return assess(previous,Track.GENERAL,cycle,instructor,country,paidLessons,nativeTraining,nativeRaids,nativeWins);
    }

    /** Call only after the owning native lesson transaction commits. At most one tier per actual assessment. */
    public static Credential assess(Credential previous,Track track,long cycle,UUID instructor,int country,
                                     int paidLessons,long nativeTraining,long nativeRaids,long nativeWins) {
        Objects.requireNonNull(instructor);Objects.requireNonNull(track);
        if (cycle < 0 || country < 0 || country > 63 || !valid(paidLessons, nativeTraining, nativeRaids, nativeWins))
            throw new IllegalArgumentException("Invalid academy assessment evidence");
        if (previous != null && (cycle <= previous.cycle() || paidLessons <= previous.paidLessons()
                || nativeTraining <= previous.nativeTraining() || nativeRaids < previous.nativeRaids()
                || nativeWins < previous.nativeWins()
                || nativeTraining-previous.nativeTraining()<paidLessons-previous.paidLessons()
                || nativeWins-previous.nativeWins()>nativeRaids-previous.nativeRaids())) return previous;
        Tier target = next(previous);
        if (target == null || !target.meets(paidLessons, nativeTraining, nativeRaids, nativeWins)) return previous;
        Specialization spec=target==Tier.ADVANCED?Specialization.from(track,previous):null;
        if(spec!=null&&!spec.meets(cycle,paidLessons,nativeTraining,nativeRaids,nativeWins))return previous;
        return new Credential(target, cycle, instructor, country, paidLessons, nativeTraining, nativeRaids, nativeWins,spec);
    }

    /** When the next paid lesson would reach the study requirement, wait for real field experience
     * instead of charging for repeated failed exams. Invalid/regressed counters also defer. */
    public static boolean deferTuition(Credential previous,Track track,int lessons,long training,long raids,long wins){
        Objects.requireNonNull(track);
        if(!valid(lessons,training,raids,wins)||lessons==Integer.MAX_VALUE||training==Long.MAX_VALUE
                ||previous!=null&&(lessons<previous.paidLessons()||training<previous.nativeTraining()
                ||raids<previous.nativeRaids()||wins<previous.nativeWins()
                ||training-previous.nativeTraining()<lessons-previous.paidLessons()
                ||wins-previous.nativeWins()>raids-previous.nativeRaids()))return true;
        Tier target=next(previous);if(target==null)return true;
        if(target==Tier.FOUNDATIONS)return false;
        long requiredLessons=target.lessons,requiredTraining=target.training;
        boolean fieldReady=raids>=target.raids&&wins>=target.wins;
        if(target==Tier.ADVANCED){
            var spec=Specialization.from(track,previous);
            requiredLessons=Math.max(requiredLessons,(long)spec.fieldLessons()+track.lessons);
            // Saturating threshold arithmetic is avoided with differences below.
            if(requiredLessons>Integer.MAX_VALUE||spec.fieldTraining()>Long.MAX_VALUE-track.lessons)return true;
            requiredTraining=Math.max(requiredTraining,spec.fieldTraining()+track.lessons);
            fieldReady&=spec.fieldReady(raids,wins);
        }
        return lessons+1L>=requiredLessons&&training+1>=requiredTraining&&!fieldReady;
    }

    private static boolean valid(int paidLessons, long training, long raids, long wins) {
        return paidLessons >= 0 && training >= paidLessons && raids >= 0 && wins >= 0 && wins <= raids;
    }
}
