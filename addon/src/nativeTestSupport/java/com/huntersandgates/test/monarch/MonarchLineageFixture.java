package com.huntersandgates.test.monarch;

import com.huntersandgates.monarch.MonarchLineages;
import com.huntersandgates.monarch.MonarchFrostDevelopment;
import com.huntersandgates.monarch.MonarchIronDevelopment;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerPortfolio;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.SocietyPowerAccess;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.solocraft.entity.HunterEntity;

/** Explicit synthetic earned-state setup for isolated effect acceptance; it is never a progression playthrough. */
public final class MonarchLineageFixture {
    private MonarchLineageFixture() {}

    public static Scope prepare(LivingEntity actor, String abilityId) {
        return prepare(actor, abilityId, false);
    }

    /** Explicit effect/render fixture only. Baseline and real earning scenarios must use prepare or no certificate fixture. */
    public static Scope prepareAdvanced(LivingEntity actor, String abilityId) {
        return prepare(actor, abilityId, true);
    }

    private record Certificates(String family, List<String> ids) {}

    private static Certificates certificates(String identity, boolean advanced) {
        if (advanced && "frost".equals(identity)) return new Certificates("ice",
                List.of(MonarchFrostDevelopment.GUARDIANS, MonarchFrostDevelopment.BASTION).stream().sorted().toList());
        if (advanced && "iron_body".equals(identity)) return new Certificates("super_strength",
                List.of(MonarchIronDevelopment.TEMPERED_COUNTER, MonarchIronDevelopment.LIVING_RAMPART,
                        MonarchIronDevelopment.BREACH_COUNTER).stream().sorted().toList());
        var definitions = MonarchLineages.certificates().stream().filter(c -> c.monarch().equals(identity)).toList();
        return new Certificates(definitions.isEmpty() ? "" : definitions.getFirst().family(),
                definitions.stream().map(c -> c.challenge().id()).sorted().toList());
    }

    private static Scope prepare(LivingEntity actor, String abilityId, boolean advanced) {
        var identity = MonarchTechniques.requiredIdentity(abilityId).orElse(null);
        var definitions = certificates(identity, advanced);
        var scope = new Scope(actor, identity, definitions.ids());
        if (definitions.ids().isEmpty()) return scope;
        if (actor.getServer() == null || !actor.getServer().isSameThread()
                || !MonarchNativeAccess.identity(actor).filter(identity::equals).isPresent())
            throw new AssertionError("Lineage setup requires prior genuine native Monarch qualification");
        String family = definitions.family();
        var portfolio = PowerProgression.get(actor).orElseThrow();
        var original = portfolio.families().get(family);
        if (original == null || original.earned().ordinal() < PowerMastery.MASTER.ordinal()
                || PowerProgression.effective(actor, family).ordinal() < PowerMastery.MASTER.ordinal())
            throw new AssertionError("Lineage setup requires the existing earned/effective Master fixture");
        scope.original = portfolio;
        if (actor instanceof ServerPlayer player) scope.playerOriginal = player.getData(PowerProfiles.CLASS_ADVANCEMENTS).copy();
        var completed = new HashSet<>(original.completed());
        completed.addAll(scope.certificates);
        var supplied = new FamilyProgress(original.earned(), completed, original.evidence(), original.legacyAbilities(), original.lastOutcomeTick());
        var next = portfolio.progress(family, supplied);
        boolean changed = actor instanceof ServerPlayer player ? PowerProgression.updatePlayer(player, portfolio.revision(), next)
                : actor instanceof HunterEntity hunter && SocietyPowerAccess.updatePortfolio(hunter, portfolio.revision(), next);
        if (!changed || !PowerProgression.get(actor).map(p -> p.families().get(family))
                .map(p -> p.completed().containsAll(scope.certificates)).orElse(false)) {
            scope.close();
            throw new AssertionError("Synthetic earned lineage setup did not commit through the actual individual portfolio owner");
        }
        return scope;
    }

    /** A real hostile event after the tested source has paid; no canceled event is represented as actual damage. */
    public static float hostileHit(LivingEntity owner, LivingEntity hostile, float amount) {
        if (owner == null || hostile == null || owner.getServer() == null || !owner.getServer().isSameThread()
                || !Float.isFinite(amount) || amount <= 0) throw new AssertionError("Invalid disposable hostile-hit fixture");
        float[] confirmed = {0};
        Consumer<LivingIncomingDamageEvent> seed = event -> {
            if (event.getEntity() == owner && event.getSource().getEntity() == hostile && owner instanceof HunterEntity)
                owner.level().random.setSeed(2048L);
        };
        Consumer<LivingDamageEvent.Post> observed = event -> {
            if (event.getEntity() == owner && event.getSource().getEntity() == hostile) confirmed[0] += event.getNewDamage();
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, LivingIncomingDamageEvent.class, seed);
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, observed);
        try {
            owner.invulnerableTime = 0;
            owner.hurt(owner.damageSources().mobAttack(hostile), amount);
            return confirmed[0];
        } finally {
            NeoForge.EVENT_BUS.unregister(seed);
            NeoForge.EVENT_BUS.unregister(observed);
        }
    }

    public static final class Scope implements AutoCloseable {
        private final LivingEntity actor;
        private final String identity;
        private final List<String> certificates;
        private PowerPortfolio original;
        private CompoundTag playerOriginal;
        private boolean closed;
        private Scope(LivingEntity actor, String identity, List<String> certificates) {
            this.actor = actor; this.identity = identity; this.certificates = certificates;
        }
        public Map<String, Object> evidence() {
            return Map.of("setup", "synthetic_earned_certificates", "progression_playthrough", false,
                    "monarch_id", identity == null ? "" : identity, "certificate_ids", certificates,
                    "authenticated_identity", identity != null && MonarchNativeAccess.identity(actor).filter(identity::equals).isPresent(),
                    "original_portfolio_restored_on_close", true);
        }
        @Override public void close() {
            if (closed) return;
            closed = true;
            if (original == null) return;
            if (actor instanceof ServerPlayer player) player.setData(PowerProfiles.CLASS_ADVANCEMENTS, playerOriginal.copy());
            else if (actor instanceof HunterEntity hunter) {
                try {
                    Class.forName("com.huntersandgates.test.monarch.NativeSocietyMonarchQualificationFixture")
                            .getMethod("restorePortfolio", HunterEntity.class, PowerPortfolio.class).invoke(null, hunter, original);
                } catch (ReflectiveOperationException failure) {
                    throw new AssertionError("The optional native fixture could not restore its original portfolio", failure);
                }
            }
            if (!PowerProgression.get(actor).filter(original::equals).isPresent())
                throw new AssertionError("The original individual portfolio was not restored exactly");
        }
    }
}
