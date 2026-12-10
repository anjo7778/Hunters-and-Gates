package com.huntersandgates.monster.intelligence.model;

import java.util.Objects;
import java.util.UUID;

/** A fact an adapter actually sensed. sourceId identifies the original observer, not the attacker. */
public record Observation(UUID eventId, UUID opponentId, UUID sourceId, String cue, Sense sense,
        Outcome outcome, long observedTick, Point position, double confidence) {
    public enum Sense { VISUAL, AUDITORY, DAMAGE, ALLY_REPORT }
    /** Outcomes concern the observer's defense against the observed attack. */
    public enum Outcome { SEEN, HIT, DODGED, BLOCKED, FAILED_COUNTER, ALLY_LOST, ENEMY_WITHDREW }
    public record Point(double x,double y,double z) {
        public Point {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)
                    ||Math.abs(x)>30_000_000||Math.abs(z)>30_000_000||Math.abs(y)>4096)
                throw new IllegalArgumentException("Invalid observed position");
        }
        public double distanceSquared(Point other) {
            double dx=x-other.x,dy=y-other.y,dz=z-other.z;return dx*dx+dy*dy+dz*dz;
        }
    }
    public Observation {
        Objects.requireNonNull(eventId); Objects.requireNonNull(sourceId); Objects.requireNonNull(sense);
        Objects.requireNonNull(outcome); Objects.requireNonNull(position); validateCue(cue);
        if(observedTick<0 || !Double.isFinite(confidence) || confidence<=0 || confidence>1)
            throw new IllegalArgumentException("Invalid observation");
        // A noise or felt impact need not identify an attacker. Neither reveals a hidden UUID.
        if(opponentId==null && !(sense==Sense.AUDITORY&&outcome==Outcome.SEEN)
                && !(sense==Sense.DAMAGE&&outcome==Outcome.HIT))
            throw new IllegalArgumentException("Only an unidentified sound or impact may omit its opponent");
    }
    public Observation asReport(double trust) {
        if(opponentId==null)throw new IllegalStateException("An unidentified observation is not an identified opponent report");
        if(!Double.isFinite(trust)||trust<=0||trust>1)throw new IllegalArgumentException("Invalid report trust");
        return new Observation(eventId,opponentId,sourceId,cue,Sense.ALLY_REPORT,outcome,observedTick,position,
                Math.min(.85,confidence*trust));
    }
    public static void validateCue(String cue) {
        Objects.requireNonNull(cue);
        if(cue.isBlank()||cue.length()>128||cue.chars().anyMatch(c->Character.isISOControl(c)))
            throw new IllegalArgumentException("Invalid observed cue");
    }
}
