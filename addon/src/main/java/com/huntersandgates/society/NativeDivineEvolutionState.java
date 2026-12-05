package com.huntersandgates.society;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Bounded, terminal provenance on one original Hunter profile. These value objects are not
 * gameplay capabilities: reading or constructing one cannot admit an attempt, award a
 * qualification, alter a native rank, or authorize a technique.
 *
 * <p>The live producer must separately authenticate the original admission, paid invocation,
 * useful outcomes, and uncancelled native death/drop pair. Partial attempts are never saved.</p>
 */
public record NativeDivineEvolutionState(UUID hunter, long worldSeed, Authority authority,
                                         Receipt qualification, Receipt ascension) {
    public static final String FAMILY = "divine_energy";
    public static final String DIMENSION = "sololeveling:dungeon_dimension_s";
    public static final int ROUTE_VERSION = 1;
    public static final int OFFENSIVE_CASTS = 3;

    /** Exact authored native templates; an S-rank carrier or a name is insufficient. */
    public enum Template {
        ABSOLUTE_BEING("slrdungeons:the_absolute_being", "slrdungeons:the_absolute_being_lair",
                "slrdungeons:that_which_made_them"),
        RULERS_VIGIL("slrdungeons:the_rulers_vigil", "slrdungeons:the_rulers_vigil_lair",
                "slrdungeons:ashkariel_last_of_the_rulers");

        private final String dungeon, room, bossType;
        Template(String dungeon, String room, String bossType) {
            this.dungeon = dungeon; this.room = room; this.bossType = bossType;
        }
        public String dungeon() { return dungeon; }
        public String room() { return room; }
        public String bossType() { return bossType; }
    }

    /** Both original attunements are retained so a replaced or recertified grant cannot match. */
    public record Authority(UUID partialFragment, long partialAttunedAt, long partialCertifiedAt,
                            UUID completeFragment, long completeAttunedAt, long completeCertifiedAt) {
        public Authority {
            identity(partialFragment); identity(completeFragment);
            if (partialFragment.equals(completeFragment) || partialAttunedAt < 0
                    || partialCertifiedAt <= partialAttunedAt || completeAttunedAt <= partialCertifiedAt
                    || completeCertifiedAt <= completeAttunedAt)
                throw new IllegalArgumentException("Divine evolution requires a complete original Authority grant");
        }
    }

    /** A snapshot of an actual helper admission, not an instruction to spawn or enroll one. */
    public record Admission(UUID hunter, UUID body, UUID castSession, UUID player, UUID party,
                            UUID gate, UUID instance, String dimension, Template template,
                            String encounter, String marker, UUID boss, long admittedAt,
                            String catalogueFingerprint, long powerPolicyRevision, long evolutionRevision) {
        public Admission {
            identity(hunter); identity(body); identity(castSession); identity(player); identity(party);
            identity(gate); identity(instance); identity(boss); Objects.requireNonNull(template);
            source(encounter); source(marker); fingerprint(catalogueFingerprint);
            if (!DIMENSION.equals(dimension) || body.equals(player) || body.equals(boss) || player.equals(boss) || admittedAt < 0
                    || powerPolicyRevision < 0 || evolutionRevision < 0)
                throw new IllegalArgumentException("Invalid original Divine raid admission");
        }
    }

    /** A saved projection of an actual completed MANAGED_FATIGUE receipt, never payment itself. */
    public record PaidCast(UUID identity, UUID body, UUID session, String ability, String catalogueFingerprint,
                           long policyRevision, long paidAt, int paidFatigue) {
        public PaidCast {
            NativeDivineEvolutionState.identity(identity); NativeDivineEvolutionState.identity(body);
            NativeDivineEvolutionState.identity(session); fingerprint(catalogueFingerprint);
            if (!List.of("divine_energy_1", "divine_energy_2", "divine_energy_authority").contains(ability)
                    || policyRevision < 0 || paidAt < 0 || paidFatigue <= 0)
                throw new IllegalArgumentException("Invalid original paid Divine cast");
        }
    }

    /** Only actual HP loss qualifies; native absorption loss alone cannot satisfy this route. */
    public record Damage(PaidCast cast, UUID target, long tick, double healthBefore, double healthAfter,
                         long altarWindowTicks) {
        public Damage {
            Objects.requireNonNull(cast); identity(target);
            if (!(cast.ability().equals("divine_energy_1") || cast.ability().equals("divine_energy_authority"))
                    || tick < cast.paidAt() || !Double.isFinite(healthBefore) || !Double.isFinite(healthAfter)
                    || healthAfter < 0 || healthBefore <= healthAfter || altarWindowTicks <= 0)
                throw new IllegalArgumentException("Divine offense needs positive native HP loss in an original altar window");
        }
        public double healthLost() { return healthBefore - healthAfter; }
    }

    public enum SupportKind { HEAL, GUARD }

    /**
     * Native hostile-wound healing or an original incoming-damage debit. The available budget
     * is observed before this contribution; saving it creates no heal, shield, or future credit.
     */
    public record Support(PaidCast cast, SupportKind kind, UUID recipient, UUID aggressor, UUID nativeEvent,
                          long tick, double available, double contributed) {
        public Support {
            Objects.requireNonNull(cast); Objects.requireNonNull(kind);
            identity(recipient); identity(aggressor); identity(nativeEvent);
            boolean supported = kind == SupportKind.HEAL ? cast.ability().equals("divine_energy_2")
                    : cast.ability().equals("divine_energy_2") || cast.ability().equals("divine_energy_authority");
            if (!supported || recipient.equals(aggressor) || tick < cast.paidAt()
                    || !Double.isFinite(available) || !Double.isFinite(contributed)
                    || contributed <= 0 || available < contributed)
                throw new IllegalArgumentException("Divine support needs an actual bounded native contribution");
        }
    }

    /** Exactly one completed encounter. There is no serialized active or partly completed state. */
    public record Receipt(Admission admission, List<Damage> damage, Support support, long deathTick, long dropsTick) {
        public Receipt {
            Objects.requireNonNull(admission); Objects.requireNonNull(damage); Objects.requireNonNull(support);
            if (damage.size() != OFFENSIVE_CASTS || damage.stream().anyMatch(Objects::isNull)
                    || deathTick <= admission.admittedAt() || dropsTick != deathTick)
                throw new IllegalArgumentException("Divine terminal evidence is incomplete or exceeds its fixed bound");
            damage = List.copyOf(damage);
            var casts = new HashSet<UUID>();
            long previousTick = admission.admittedAt();
            for (var hit : damage) {
                if (hit == null || !hit.target().equals(admission.boss()) || hit.tick() < previousTick
                        || hit.tick() > deathTick || !casts.add(hit.cast().identity()))
                    throw new IllegalArgumentException("Divine offense repeats or disagrees with the original encounter");
                checkCast(admission, hit.cast()); previousTick = hit.tick();
            }
            checkCast(admission, support.cast());
            if (!support.aggressor().equals(admission.boss()) || support.tick() > deathTick
                    || !support.recipient().equals(admission.body()) && !support.recipient().equals(admission.player())
                    || !casts.add(support.cast().identity()))
                throw new IllegalArgumentException("Divine support is foreign, late, or reuses an offensive cast");
            var payments = new java.util.ArrayList<PaidCast>(OFFENSIVE_CASTS + 1);
            damage.forEach(hit -> payments.add(hit.cast())); payments.add(support.cast());
            // Impact time does not order payments. Within one native tick there is no recorded
            // commit ordering; only strictly later payment ticks must have nondecreasing revisions.
            for (var earlier : payments) for (var later : payments)
                if (earlier.paidAt() < later.paidAt() && earlier.policyRevision() > later.policyRevision())
                    throw new IllegalArgumentException("Divine payment revisions move backwards in native time");
        }
        public long completedAt() { return dropsTick; }
        public long lastPaymentRevision() {
            return Math.max(support.cast().policyRevision(),
                    damage.stream().mapToLong(hit -> hit.cast().policyRevision()).max().orElseThrow());
        }
        private static void checkCast(Admission source, PaidCast cast) {
            if (!source.body().equals(cast.body()) || !source.castSession().equals(cast.session())
                    || !source.catalogueFingerprint().equals(cast.catalogueFingerprint())
                    || cast.policyRevision() < source.powerPolicyRevision() || cast.paidAt() < source.admittedAt())
                throw new IllegalArgumentException("Divine payment disagrees with its exact original admission");
        }
    }

    public NativeDivineEvolutionState {
        identity(hunter); Objects.requireNonNull(authority); Objects.requireNonNull(qualification);
        if (!qualification.admission().hunter().equals(hunter)
                || qualification.admission().template() != Template.ABSOLUTE_BEING
                || qualification.admission().admittedAt() <= authority.completeCertifiedAt())
            throw new IllegalArgumentException("Divine qualification must follow this owner's original Complete Authority");
        if (ascension != null) {
            if (!ascension.admission().hunter().equals(hunter) || ascension.admission().template() != Template.RULERS_VIGIL
                    || ascension.admission().admittedAt() <= qualification.completedAt()
                    || ascension.admission().powerPolicyRevision() < qualification.lastPaymentRevision()
                    || ascension.admission().instance().equals(qualification.admission().instance())
                    || ascension.admission().boss().equals(qualification.admission().boss()))
                throw new IllegalArgumentException("Divine Ascension requires a distinct later original instance");
            var casts = new HashSet<UUID>();
            qualification.damage().forEach(hit -> casts.add(hit.cast().identity()));
            casts.add(qualification.support().cast().identity());
            if (ascension.damage().stream().anyMatch(hit -> !casts.add(hit.cast().identity()))
                    || !casts.add(ascension.support().cast().identity())
                    || ascension.support().nativeEvent().equals(qualification.support().nativeEvent()))
                throw new IllegalArgumentException("Divine Ascension cannot replay qualification outcomes");
        }
    }

    /** Pure immutable transition; the live owner must require its private completed-encounter capability. */
    public NativeDivineEvolutionState withAscension(Receipt candidate) {
        Objects.requireNonNull(candidate);
        if (ascension != null) {
            if (ascension.equals(candidate)) return this;
            throw new IllegalStateException("A terminal Divine Ascension cannot be replaced");
        }
        return new NativeDivineEvolutionState(hunter, worldSeed, authority, qualification, candidate);
    }

    /** Necessary current-owner checks only. This does not check policy, live bodies, or authorize gameplay. */
    public boolean matchesCurrentOwner(UUID originalHunter, long originalSeed, String currentFamily,
                                       Authority currentAuthority, long currentTick) {
        return hunter.equals(originalHunter) && worldSeed == originalSeed && FAMILY.equals(currentFamily)
                && authority.equals(currentAuthority) && currentTick >= qualification.completedAt()
                && (ascension == null || currentTick >= ascension.completedAt());
    }

    /** Saved original receipts cannot claim transactions ahead of their current native owner. */
    public boolean matchesPowerOwnerRevision(long currentRevision) {
        return currentRevision >= qualification.lastPaymentRevision()
                && (ascension == null || currentRevision >= ascension.lastPaymentRevision());
    }

    private static void identity(UUID id) {
        if (id == null || id.getMostSignificantBits() == 0 && id.getLeastSignificantBits() == 0)
            throw new IllegalArgumentException("Missing Divine provenance identity");
    }
    private static void fingerprint(String value) {
        if (value == null || !value.matches("[a-f0-9]{64}"))
            throw new IllegalArgumentException("Invalid Divine catalogue fingerprint");
    }
    private static void source(String value) {
        if (value == null || !value.matches("[a-zA-Z0-9_.:/-]{1,160}"))
            throw new IllegalArgumentException("Invalid Divine encounter source");
    }
}
