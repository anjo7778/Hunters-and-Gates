package com.huntersandgates.society.raid;

/** Bounded preferences for real admitted power actions; does not execute, aim, spend or estimate exact damage. */
public final class TacticalActionPriority {
    public record Situation(int healthPercent, int targetHealthPercent, int fatigue,
                            int distanceBlocks, int nearbyHostiles, boolean chargedGuard, ObservedRaidThreat threat) {
        public Situation(int healthPercent,int targetHealthPercent,int fatigue,int distanceBlocks,int nearbyHostiles,boolean chargedGuard) {
            this(healthPercent,targetHealthPercent,fatigue,distanceBlocks,nearbyHostiles,chargedGuard,ObservedRaidThreat.UNKNOWN);
        }
        public Situation {
            java.util.Objects.requireNonNull(threat);
            if (healthPercent < 0 || healthPercent > 100 || targetHealthPercent < 0 || targetHealthPercent > 100
                    || fatigue < 0 || fatigue > 100 || distanceBlocks < 0 || distanceBlocks > 64
                    || nearbyHostiles < 1 || nearbyHostiles > 4) throw new IllegalArgumentException("Invalid tactical observation");
        }
    }
    public record Action(int fatigueCost, boolean ranged, boolean area, boolean control,
                         boolean protection, boolean recovery, boolean guardRelease, boolean offensive) {
        public Action {
            if (fatigueCost < 1 || fatigueCost > 100) throw new IllegalArgumentException("Invalid native action cost");
        }
    }
    private TacticalActionPriority() {}

    /** Higher means more useful right now. Final readiness, targets and native resource commitment are elsewhere. */
    public static int score(Situation s, Action a) {
        if (a.fatigueCost() > 100 - s.fatigue()) return Integer.MIN_VALUE;
        int score = 0;
        if (a.guardRelease() && s.chargedGuard()) score += 200;
        if (s.healthPercent() <= 35) {
            if (a.recovery()) score += 80;
            if (a.protection()) score += 65;
            if (a.control()) score += 20;
        } else if (s.healthPercent() <= 65) {
            if (a.recovery()) score += 25;
            if (a.protection()) score += 20;
        }
        if (a.offensive()) {
            if (a.ranged() && s.distanceBlocks() >= 9) score += 25;
            if (a.area() && s.nearbyHostiles() >= 2) score += 18 * (s.nearbyHostiles() - 1);
            if (a.control() && s.distanceBlocks() <= 5) score += 12;
        }
        score += s.threat().preference(s,a);
        // Conserve resources against a nearly defeated target and when already tired.
        int costWeight = s.targetHealthPercent() <= 20 ? 3 : s.fatigue() >= 65 ? 2 : s.fatigue() >= 40 ? 1 : 0;
        return score - costWeight * a.fatigueCost();
    }
}
