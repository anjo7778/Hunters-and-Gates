package com.huntersandgates.monster.intelligence.model;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Native adapters supply only perceived circumstances and currently lawful native actions. */
public record TacticalContext(long now, UUID targetId, boolean visibleTarget, boolean heardTarget,
        Set<Action> legalActions, double healthFraction, double resourceFraction, double distance,
        double attackReach, int allies, int observedEnemies, boolean objectiveThreatened,
        boolean allyInDanger, boolean communicationAvailable, boolean leaderLost,
        long committedUntil, Threat threat) {
    public enum Action {
        CONTINUE_NATIVE, OBSERVE, SEARCH, REPOSITION, DODGE, TAKE_COVER, RETREAT,
        FLANK, AMBUSH, KITE, INTERRUPT, BLOCK, PROTECT_ALLY, RALLY, FEINT, RECOVER
    }
    /** A visible/heard warning; all opportunities must additionally exist in legalActions. */
    public record Threat(String cue,long observedAt,int warningTicks,boolean threatensSelf,
            boolean blockable,boolean interruptible,boolean movementConstrained) {
        public Threat {
            Observation.validateCue(cue);
            if(observedAt<0||warningTicks<0||warningTicks>2400)throw new IllegalArgumentException("Invalid attack warning");
        }
    }
    public TacticalContext {
        Objects.requireNonNull(legalActions); legalActions=Set.copyOf(legalActions);
        if(now<0||committedUntil<0||!fraction(healthFraction)||!fraction(resourceFraction)
                ||!Double.isFinite(distance)||distance<0||distance>60_000_000
                ||!Double.isFinite(attackReach)||attackReach<0||attackReach>4096
                ||allies<0||allies>1024||observedEnemies<0||observedEnemies>1024
                ||(visibleTarget||heardTarget)&&targetId==null || threat!=null && threat.observedAt()>now)
            throw new IllegalArgumentException("Invalid tactical context");
    }
    private static boolean fraction(double value){return Double.isFinite(value)&&value>=0&&value<=1;}
    public boolean can(Action action){return action==Action.CONTINUE_NATIVE||legalActions.contains(action);}
    /** Preserve the perceived warning and legal responses when the opponent cannot be identified. */
    TacticalContext withoutTarget() {
        return new TacticalContext(now,null,false,false,legalActions,healthFraction,resourceFraction,0,
                attackReach,allies,observedEnemies,objectiveThreatened,allyInDanger,communicationAvailable,
                leaderLost,committedUntil,threat);
    }
    public static Builder builder(long now){return new Builder(now);}
    public static final class Builder {
        private final long now;
        private UUID targetId;private boolean visible,heard,objective,allyDanger,communication,leaderLost;
        private Set<Action> actions=EnumSet.of(Action.CONTINUE_NATIVE);
        private double health=1,resources=1,distance,reach=2.5;
        private int allies,enemies;private long committed;private Threat threat;
        private Builder(long now){this.now=now;}
        public Builder target(UUID id,boolean visible,boolean heard,double distance){targetId=id;this.visible=visible;this.heard=heard;this.distance=distance;return this;}
        public Builder actions(Set<Action> value){actions=value;return this;}
        public Builder actions(Action... value){actions=value.length==0?EnumSet.noneOf(Action.class):EnumSet.copyOf(java.util.List.of(value));return this;}
        public Builder condition(double health,double resources){this.health=health;this.resources=resources;return this;}
        public Builder reach(double value){reach=value;return this;}
        public Builder numbers(int allies,int enemies){this.allies=allies;this.enemies=enemies;return this;}
        public Builder objectiveThreatened(boolean value){objective=value;return this;}
        public Builder allyInDanger(boolean value){allyDanger=value;return this;}
        public Builder communication(boolean value){communication=value;return this;}
        public Builder leaderLost(boolean value){leaderLost=value;return this;}
        public Builder committedUntil(long value){committed=value;return this;}
        public Builder threat(Threat value){threat=value;return this;}
        public TacticalContext build(){return new TacticalContext(now,targetId,visible,heard,actions,health,resources,distance,reach,allies,enemies,objective,allyDanger,communication,leaderLost,committed,threat);}
    }
}
