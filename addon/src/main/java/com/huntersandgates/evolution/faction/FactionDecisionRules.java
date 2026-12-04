package com.huntersandgates.evolution.faction;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Private decisions over existing native identities. This policy owns no people,
 * guilds, money, legal standing, relationships, or progression. A decision is not
 * evidence of a completed crime: the native transaction must still accept it.
 */
public final class FactionDecisionRules {
    public enum Motive { PROFIT, REVENGE, GUILD_ADVANTAGE }
    public enum Purpose { ROGUE, BLACK_MARKET, SECRET_RESEARCH }
    public enum GuildDisposition { INDEPENDENT_CELL, CRIMINAL_LEADERSHIP, RESTRAINED }

    public record Traits(int morality, int greed, int ambition, int discipline, int bravery, int loyalty) {
        public Traits {
            for (int value : new int[]{morality, greed, ambition, discipline, bravery, loyalty}) {
                if (value < 0 || value > 100) throw new IllegalArgumentException("Invalid native temperament");
            }
        }
        public boolean criminalIntent() {
            return morality <= 30 && (greed >= 65 || ambition >= 80);
        }
    }

    /** Rank is the public assessment, or -1 when no valid assessment is known. */
    public record Actor(UUID id, UUID guild, int assessedRank, long funds, Traits traits) {
        public Actor {
            Objects.requireNonNull(id); Objects.requireNonNull(traits);
            if (assessedRank < -1 || assessedRank > 31 || funds < 0)
                throw new IllegalArgumentException("Invalid actor assessment");
        }
    }

    public record Relationship(int trust, int rivalry, boolean partner) {
        public static final Relationship UNKNOWN = new Relationship(0, 0, false);
        public Relationship {
            if (trust < -100 || trust > 100 || rivalry < 0 || rivalry > 100)
                throw new IllegalArgumentException("Invalid existing relationship");
        }
        public boolean rival() { return rivalry >= 30 && trust < 0; }
        public boolean protectedBond() { return partner || trust >= 25; }
    }

    /** The adapter supplies an available, admitted participant in the same city. */
    public record Opportunity(Actor target, Relationship relationship, boolean sameCell) {
        public Opportunity { Objects.requireNonNull(target); Objects.requireNonNull(relationship); }
    }

    public record TheftPlan(UUID actor, UUID target, Motive motive, long amount, int priority) {
        public TheftPlan {
            Objects.requireNonNull(actor); Objects.requireNonNull(target); Objects.requireNonNull(motive);
            if (actor.equals(target) || amount < 1 || amount > 300 || priority < 0)
                throw new IllegalArgumentException("Invalid bounded theft decision");
        }
    }

    /** An intention to fight is neither damage nor evidence that the victim died. */
    public record AssaultPlan(UUID actor, UUID target, Motive motive, int priority) {
        public AssaultPlan {
            Objects.requireNonNull(actor); Objects.requireNonNull(target); Objects.requireNonNull(motive);
            if (actor.equals(target) || priority < 0) throw new IllegalArgumentException("Invalid physical encounter");
        }
    }

    /** Private current leadership assessment, not a public guilty/innocent label. */
    public record GuildIntent(UUID guild, UUID leader, GuildDisposition disposition,
                              Purpose purpose, int willingMembers) {
        public GuildIntent {
            Objects.requireNonNull(disposition); Objects.requireNonNull(purpose);
            if (willingMembers < 0 || willingMembers > 50
                    || disposition == GuildDisposition.CRIMINAL_LEADERSHIP && (guild == null || leader == null))
                throw new IllegalArgumentException("Invalid guild intent");
        }
    }

    private FactionDecisionRules() {}

    /** Stable native traits select the actual supported operation, not a random moral label. */
    public static Purpose purpose(Traits traits) {
        Objects.requireNonNull(traits);
        if (traits.discipline() >= 75 && traits.ambition() >= 70 && traits.greed() < 80)
            return Purpose.SECRET_RESEARCH;
        if (traits.discipline() >= 55 && traits.greed() >= 80) return Purpose.BLACK_MARKET;
        return Purpose.ROGUE;
    }

    /**
     * Recomputed from the current validated native roster. A leader's intentions
     * do not conscript honourable members or publicly convict the entire guild.
     */
    public static GuildIntent guildIntent(UUID guild, UUID leader, List<Actor> currentMembers) {
        Objects.requireNonNull(currentMembers);
        if (currentMembers.size() > 50) throw new IllegalArgumentException("Oversized native guild roster");
        var identities = new HashSet<UUID>();
        for (Actor member : currentMembers) {
            if (!identities.add(member.id()) || !Objects.equals(guild, member.guild()))
                throw new IllegalArgumentException("Conflicting native guild membership");
        }
        if (guild == null || leader == null)
            return new GuildIntent(guild, leader, GuildDisposition.INDEPENDENT_CELL, Purpose.ROGUE, 0);
        Actor currentLeader = currentMembers.stream().filter(p -> p.id().equals(leader)).findFirst().orElse(null);
        int willing = (int) currentMembers.stream().filter(p -> p.traits().criminalIntent()).count();
        if (currentLeader == null || !currentLeader.traits().criminalIntent() || willing < 2)
            return new GuildIntent(guild, leader, GuildDisposition.RESTRAINED, Purpose.ROGUE, willing);
        return new GuildIntent(guild, leader, GuildDisposition.CRIMINAL_LEADERSHIP,
                purpose(currentLeader.traits()), willing);
    }

    /** No player level, hidden target power, or global rank distribution is an input. */
    public static Optional<TheftPlan> chooseTheft(Actor actor, List<Opportunity> opportunities, int intensity,
                                                 boolean guildDirected) {
        Objects.requireNonNull(actor); Objects.requireNonNull(opportunities);
        if (intensity < 0 || intensity > 3) throw new IllegalArgumentException("Invalid crime intensity");
        if (intensity == 0 || !actor.traits().criminalIntent()) return Optional.empty();
        if (opportunities.size() > 128) throw new IllegalArgumentException("Candidate budget exceeded");
        var seen = new HashSet<UUID>();
        for (Opportunity opportunity : opportunities) {
            if (!seen.add(opportunity.target().id())) throw new IllegalArgumentException("Duplicate encounter candidate");
        }
        return opportunities.stream().map(candidate -> assess(actor, candidate, intensity, guildDirected))
                .flatMap(Optional::stream)
                .max(Comparator.comparingInt(TheftPlan::priority)
                        .thenComparing(TheftPlan::target, Comparator.reverseOrder()));
    }

    private static Optional<TheftPlan> assess(Actor actor, Opportunity opportunity, int intensity,
                                              boolean guildDirected) {
        Actor target = opportunity.target(); Relationship bond = opportunity.relationship();
        if (actor.id().equals(target.id()) || opportunity.sameCell() || bond.protectedBond()
                || actor.guild() != null && actor.guild().equals(target.guild()) || target.funds() < 20)
            return Optional.empty();
        // Unknown power stays unknown. A cautious thief does not magically infer it.
        if (target.assessedRank() < 0 && actor.traits().bravery() < 85) return Optional.empty();
        int gap = actor.assessedRank() < 0 || target.assessedRank() < 0 ? 1
                : Math.max(0, target.assessedRank() - actor.assessedRank());
        int admittedGap = actor.traits().bravery() >= 85 ? 2 : actor.traits().bravery() >= 60 ? 1 : 0;
        if (gap > admittedGap) return Optional.empty();
        long amount = Math.min(100L * intensity, Math.max(1L, target.funds() / 20));
        if (actor.funds() > Long.MAX_VALUE - amount) return Optional.empty();
        Motive motive = bond.rival() ? Motive.REVENGE : guildDirected ? Motive.GUILD_ADVANTAGE : Motive.PROFIT;
        int priority = (int) amount + actor.traits().greed() - gap * 80
                + (motive == Motive.REVENGE ? 400 + bond.rivalry() : motive == Motive.GUILD_ADVANTAGE ? 40 : 0);
        return Optional.of(new TheftPlan(actor.id(), target.id(), motive, amount, Math.max(0, priority)));
    }

    /**
     * Only an established personal conflict can motivate this first physical
     * escalation. A poor morality score, a guild name, or another actor's wealth
     * alone cannot invent a feud. Lower crime intensity requires a longer feud.
     */
    public static Optional<AssaultPlan> chooseAssault(Actor actor, List<Opportunity> opportunities, int intensity,
                                                    boolean guildDirected) {
        Objects.requireNonNull(actor); Objects.requireNonNull(opportunities);
        if (intensity < 0 || intensity > 3 || opportunities.size() > 128)
            throw new IllegalArgumentException("Invalid physical encounter budget");
        if (intensity == 0 || actor.traits().morality() > 15 || actor.traits().bravery() < 60
                || !actor.traits().criminalIntent()) return Optional.empty();
        var seen = new HashSet<UUID>();
        for (var opportunity : opportunities)
            if (!seen.add(opportunity.target().id())) throw new IllegalArgumentException("Duplicate physical participant");
        return opportunities.stream().filter(opportunity -> {
            Actor target = opportunity.target(); Relationship bond = opportunity.relationship();
            if (actor.id().equals(target.id()) || opportunity.sameCell() || bond.protectedBond()
                    || actor.guild() != null && actor.guild().equals(target.guild())
                    || bond.trust() > -25 || bond.rivalry() < 120 - intensity * 30) return false;
            // A disclosed assessment is required for a lethal decision. Neither
            // hidden native power nor the player's current level is consulted.
            if (actor.assessedRank() < 0 || target.assessedRank() < 0) return false;
            return target.assessedRank() <= actor.assessedRank() + (actor.traits().bravery() >= 85 ? 1 : 0);
        }).map(opportunity -> new AssaultPlan(actor.id(), opportunity.target().id(),
                guildDirected && opportunity.target().guild() != null ? Motive.GUILD_ADVANTAGE : Motive.REVENGE,
                opportunity.relationship().rivalry() * 10 - opportunity.relationship().trust()))
                .max(Comparator.comparingInt(AssaultPlan::priority)
                        .thenComparing(AssaultPlan::target, Comparator.reverseOrder()));
    }

    /** Rotate a bounded window without overflowing when the native cycle is very large. */
    public static int windowStart(long cycle, int size, int width) {
        if (cycle < 0 || size < 1 || width < 1 || width > 128)
            throw new IllegalArgumentException("Invalid encounter window");
        return (int) ((cycle % size) * (long) width % size);
    }
}
