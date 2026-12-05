package com.huntersandgates.progression.epic;

import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.progression.NativeAttributeProjection;
import com.huntersandgates.progression.NativeEpicPhysicalMath;
import com.huntersandgates.progression.NativeEpicPhysicalMath.Component;
import com.huntersandgates.progression.NativePhysicalObservations;
import com.huntersandgates.progression.NativePlayerPhysicalMath;
import com.huntersandgates.society.EvolutionCombatMath;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.event.types.entity.ModifyBaseDamageEvent;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.api.utils.math.ValueModifier;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;
import yesman.epicfight.world.damagesource.EpicFightDamageTypeTags;
import yesman.epicfight.world.damagesource.ExtraDamageInstance;

/**
 * Transient observations of one original animation collision and its real damage
 * settlement. No method spends resources, advances an animator, or repeats a
 * native calculator. Public native calls without their exact caller permit mask
 * suspended observations and retain their original result.
 */
public final class NativeEpicPhysicalRuntime {
    private static final ThreadLocal<Permit> PERMIT = new ThreadLocal<>();
    private static final ThreadLocal<Collision> COLLISION = new ThreadLocal<>();
    private static final ThreadLocal<Invocation> INVOCATION = new ThreadLocal<>();
    private static final ThreadLocal<Attack> ATTACK = new ThreadLocal<>();
    private static final ThreadLocal<Hit> HIT = new ThreadLocal<>();
    private static final ThreadLocal<Hit> ACTIVE_HITS = new ThreadLocal<>();
    private static final ThreadLocal<Hook> HOOK = new ThreadLocal<>();
    private static final ThreadLocal<Base> BASE = new ThreadLocal<>();
    private static final ThreadLocal<Evaluation> EVALUATION = new ThreadLocal<>();
    private static final ThreadLocal<SourceCalculation> SOURCE = new ThreadLocal<>();
    private static final ThreadLocal<Extra> EXTRA = new ThreadLocal<>();
    private static final ThreadLocal<KnownExtra> KNOWN = new ThreadLocal<>();
    private static final Map<ServerPlayer, Long> LAST_NOTICE = new WeakHashMap<>();
    private static final NativePhysicalObservations.Observer COLLISION_OBSERVER = new NativePhysicalObservations.Observer() {
        @Override public void invalidActor(ServerPlayer actor) { invalidate(actor); }
    };
    private static final int MAX_SOURCES_PER_COLLISION = 128;
    private static final int MAX_EXTRAS = 32;

    private static final class Permit {
        final Object call;
        boolean used;
        Permit(Object call) { this.call = call; }
    }
    private record CollisionCall(AttackAnimation animation, LivingEntityPatch<?> patch,
                                 float previous, float current, EntityState before,
                                 EntityState after, AttackAnimation.Phase phase) {}
    private record PatchCall(Collision collision, EpicFightDamageSource source, Entity target,
                             InteractionHand hand) {}
    private record PlayerCall(Invocation invocation, Player actor, Entity target) {}
    private record PreCall(LivingDamageEvent.Pre event, LivingEntity target, DamageSource source,
                           float amount, Consumer<Float> consumer) {}
    private record BaseCall(Hook hook, LivingEntityPatch<?> patch, float amount) {}
    private record EvaluationCall(Base base, ModifyBaseDamageEvent event) {}
    private static final class SourceCall {
        private final Hook hook;
        private final EpicFightDamageSource source;
        private final Entity actor;
        private final LivingEntity target;
        private final float amount;
        boolean observed;
        float result;
        Component additional;
        SourceCall(Hook hook, EpicFightDamageSource source, Entity actor, LivingEntity target, float amount) {
            this.hook = hook; this.source = source; this.actor = actor; this.target = target; this.amount = amount;
        }
        Hook hook() { return hook; }
        EpicFightDamageSource source() { return source; }
        Entity actor() { return actor; }
        LivingEntity target() { return target; }
        float amount() { return amount; }
    }
    private record ExtraCall(SourceCalculation source, ExtraDamageInstance extra,
                             LivingEntity actor, ItemStack item, LivingEntity target, float amount) {}
    private record KnownCall(Extra extra, ExtraKind kind, LivingEntity actor, ItemStack item,
                             LivingEntity target, float amount, float[] params) {}
    private enum ExtraKind { SWEEPING, MISSING_HEALTH }

    private static final class Collision {
        final Collision parent;
        final CollisionCall call;
        final ServerPlayer actor;
        final ServerPlayerPatch patch;
        final long revision;
        final AnimationPlayer player;
        final Object playing;
        final Set<EpicFightDamageSource> sources = identitySet();
        EpicFightDamageSource pendingSource;
        Entity pendingTarget;
        boolean invalid;
        boolean closed;
        Collision(Collision parent, CollisionCall call, ServerPlayer actor, ServerPlayerPatch patch,
                  long revision, AnimationPlayer player) {
            this.parent = parent; this.call = call; this.actor = actor; this.patch = patch;
            this.revision = revision; this.player = player;
            this.playing = player == null ? null : player.getAnimation();
        }
    }

    private static final class Invocation implements NativePhysicalObservations.Observer {
        final Invocation parent;
        final PatchCall call;
        boolean playerUsed;
        boolean invalid;
        boolean unsupported;
        boolean closed;
        Invocation(Invocation parent, PatchCall call) { this.parent = parent; this.call = call; }
        @Override public void attack(Player actor, Entity target, Runnable original) {
            playerAttack(this, actor, target, original);
        }
        @Override public void attribute(Player actor, Holder<Attribute> type, double result) {
            Attack attack = currentAttack(this, actor);
            if (attack == null) return;
            if (attack.attributeSeen || !type.equals(Attributes.ATTACK_DAMAGE)) { attack.invalid = true; return; }
            attack.attributeSeen = true;
            var attribute = actor.getAttribute(type);
            if (attribute == null || !((Object) attribute instanceof NativeAttributeProjection observation)) {
                unsupported(attack); return;
            }
            // The original read has already calculated and sanitized this exact
            // cache. Read its observation without invoking the getter again.
            var sample = observation.hg$physicalProjection();
            if (sample == null || Double.doubleToRawLongBits(sample.sanitized()) != Double.doubleToRawLongBits(result)) {
                unsupported(attack); return;
            }
            attack.attribute = NativePlayerPhysicalMath.attribute(sample.unsanitized(), sample.sanitized());
            if (!attack.attribute.supported()) unsupported(attack);
        }
        @Override public void strength(Player actor, float result) {
            Attack attack = currentAttack(this, actor); if (attack == null) return;
            if (attack.cooldownSeen || !Float.isFinite(result) || result < 0 || result > 1) unsupported(attack);
            attack.cooldownSeen = true;
        }
        @Override public void itemInput(Player actor, Entity target, DamageSource source, float attribute) {
            Attack attack = currentAttack(this, actor); if (attack == null) return;
            if (attack.itemSeen || target != call.target() || source != call.source()
                    || !Float.isFinite(attribute) || attribute < 0) unsupported(attack);
            attack.itemSeen = true; attack.cooledAttribute = attribute;
        }
        @Override public void critical(Player actor, float result) {
            Attack attack = currentAttack(this, actor); if (attack == null) return;
            if (attack.criticalSeen || !Float.isFinite(result) || result < 0) unsupported(attack);
            attack.criticalSeen = true; attack.critical = result;
        }
        @Override public boolean hit(boolean primary, Player actor, Entity target, DamageSource source,
                                     float amount, BooleanSupplier original) {
            return nativeHit(this, primary, actor, target, source, amount, original);
        }
        @Override public void incoming(LivingEntity target, DamageContainer container) {
            Hit hit = HIT.get();
            if (hit != null && hit.attack.invocation == this && live(hit) && hit.container == null
                    && container != null && hit.target == target && container.getSource() == call.source())
                hit.container = container;
        }
        @Override public void projected(LivingDamageEvent.Pre event, LivingEntity attacker, float input, float output,
                                         EvolutionCombatMath.Scale attackScale, EvolutionCombatMath.Scale defense) {
            Hit hit = HIT.get();
            if (hit == null || hit.attack.invocation != this || !live(hit) || hit.sharedSeen
                    || event.getEntity() != hit.target || attacker != call.collision().actor
                    || event.getSource() != call.source() || event.getContainer() != hit.container
                    || hit.container == null) return;
            hit.sharedSeen = true;
            if (attackScale.outputLog2() != 0 || !NativeEpicPhysicalMath.unchangedBaseline(output, event.getNewDamage())) {
                hit.invalid = true; return;
            }
            hit.additional = NativeEpicPhysicalMath.recovered(input, hit.amount, hit.attributePart,
                    hit.attack.attribute.excessLog2(), defense.durabilityLog2());
            if (!hit.additional.supported()) { hit.invalid = true; unsupported = true; return; }
            hit.event = event; hit.baseline = output;
            // This observation is called only after the shared HIGH setter has
            // returned. Its own normalization write cannot invalidate this arm.
            hit.watchingWrites = true;
        }
        @Override public void invalidActor(ServerPlayer actor) { invalidate(actor); }
    }

    private static final class Attack {
        final Attack parent;
        final Invocation invocation;
        final boolean admitted;
        NativePlayerPhysicalMath.Projection attribute;
        boolean attributeSeen, cooldownSeen, itemSeen, criticalSeen, hitUsed, invalid, closed;
        float cooledAttribute;
        float critical = 1;
        Attack(Attack parent, Invocation invocation, boolean admitted) {
            this.parent = parent; this.invocation = invocation; this.admitted = admitted;
        }
    }
    private static final class Hit {
        final Hit parent;
        final Attack attack;
        final LivingEntity target;
        final float amount;
        final double attributePart;
        DamageContainer container;
        LivingDamageEvent.Pre event;
        Component additional;
        float baseline;
        boolean sharedSeen, watchingWrites, laterWrite, entered, invalid, closed;
        Hit(Hit parent, Attack attack, LivingEntity target, float amount, double attributePart) {
            this.parent = parent; this.attack = attack; this.target = target; this.amount = amount;
            this.attributePart = attributePart;
        }
    }
    private static final class Hook {
        final Hit hit;
        boolean baseUsed, sourceUsed, invalid;
        float baseResult;
        Component baseAdditional;
        Hook(Hit hit) { this.hit = hit; }
    }
    private static final class Base {
        final BaseCall call;
        boolean evaluationUsed;
        float result;
        Component additional;
        Base(BaseCall call) { this.call = call; }
    }
    private static final class Evaluation {
        final EvaluationCall call;
        boolean used;
        float result;
        Component additional;
        Evaluation(EvaluationCall call) { this.call = call; }
    }
    private static final class SourceCalculation {
        final SourceCall call;
        final Set<ExtraDamageInstance> expected;
        final Set<ExtraDamageInstance> seen = identitySet();
        boolean calculatorUsed, invalid;
        float nativeSum;
        Component additional;
        SourceCalculation(SourceCall call, Set<ExtraDamageInstance> expected) { this.call = call; this.expected = expected; }
    }
    private static final class Extra {
        final ExtraCall call;
        final ExtraKind kind;
        boolean functionUsed, knownUsed;
        float nativeResult;
        Component additional;
        Extra(ExtraCall call, ExtraKind kind) { this.call = call; this.kind = kind; }
    }
    private static final class KnownExtra {
        final KnownCall call;
        boolean enchantmentSeen;
        boolean invalid;
        float ratio;
        KnownExtra(KnownCall call) { this.call = call; }
    }

    public static void collisionCall(AttackAnimation animation, LivingEntityPatch<?> patch, float previous,
                                     float current, EntityState before, EntityState after,
                                     AttackAnimation.Phase phase, Runnable original) {
        permit(new CollisionCall(animation, patch, previous, current, before, after, phase),
                () -> { original.run(); return null; });
    }

    public static void collisions(AttackAnimation animation, LivingEntityPatch<?> patch, float previous,
                                  float current, EntityState before, EntityState after,
                                  AttackAnimation.Phase phase, Runnable original) {
        CollisionCall call = claim(CollisionCall.class);
        boolean match = call != null && call.animation() == animation && call.patch() == patch
                && bits(call.previous(), previous) && bits(call.current(), current)
                && call.before() == before && call.after() == after && call.phase() == phase;
        ServerPlayer actor = patch.getOriginal() instanceof ServerPlayer player ? player : null;
        long revision = eligible(actor);
        ServerPlayerPatch nativePatch = patch instanceof ServerPlayerPatch playerPatch ? playerPatch : null;
        AnimationPlayer player = match && revision >= 0 && nativePatch != null
                ? patch.getAnimator().getPlayerFor(animation.getAccessor()) : null;
        if (player == null || !Float.isFinite(previous) || !Float.isFinite(current) || previous < 0 || current < previous
                || !bits(player.getPrevElapsedTime(), previous) || !bits(player.getElapsedTime(), current)
                || animation.getAccessor().get() != animation
                || EpicFightCapabilities.getEntityPatch(actor, ServerPlayerPatch.class) != nativePatch) {
            actor = null; nativePatch = null; revision = -1; player = null;
        }
        Collision old = COLLISION.get();
        Collision next = new Collision(old, match ? call : null, actor, nativePatch, revision, player);
        COLLISION.set(next);
        // Source-location and collision callbacks run before patchAttack. They
        // can observe a temporarily invalid native session through an ordinary
        // attack; that observation must retire this already-captured collision.
        // All other observer callbacks retain their no-op/original defaults.
        try { NativePhysicalObservations.within(COLLISION_OBSERVER, () -> { original.run(); return null; }); }
        finally { next.closed = true; restore(COLLISION, old); }
    }

    public static EpicFightDamageSource sourceCreated(AttackAnimation animation, LivingEntityPatch<?> patch,
            Entity target, AttackAnimation.Phase phase, Supplier<EpicFightDamageSource> original) {
        Collision scope = COLLISION.get();
        if (scope != null) { scope.pendingSource = null; scope.pendingTarget = null; }
        EpicFightDamageSource source = original.get();
        if (live(scope) && scope.call.animation() == animation && scope.patch == patch && scope.call.phase() == phase
                && sourceMatches(scope, source) && scope.sources.size() < MAX_SOURCES_PER_COLLISION
                && !scope.sources.contains(source)) {
            scope.pendingSource = source; scope.pendingTarget = target;
        }
        return source;
    }

    public static AttackResult patchCall(LivingEntityPatch<?> patch, EpicFightDamageSource source, Entity target,
                                         InteractionHand hand, Supplier<AttackResult> original) {
        Collision scope = COLLISION.get();
        PatchCall call = live(scope) && scope.patch == patch && scope.pendingSource == source && scope.pendingTarget == target
                && sourceMatches(scope, source) && scope.sources.add(source) ? new PatchCall(scope, source, target, hand) : null;
        if (scope != null) { scope.pendingSource = null; scope.pendingTarget = null; }
        return permit(call, original);
    }

    public static AttackResult patchAttack(PlayerPatch<?> patch, EpicFightDamageSource source, Entity target,
                                           InteractionHand hand, Supplier<AttackResult> original) {
        PatchCall call = claim(PatchCall.class);
        if (patch.getOriginal() instanceof ServerPlayer actor) eligible(actor); // Latch observed invalidity on entry.
        if (call == null || !live(call.collision()) || call.collision().patch != patch
                || call.source() != source || call.target() != target || call.hand() != hand) call = null;
        Invocation old = INVOCATION.get();
        Invocation next = new Invocation(old, call);
        INVOCATION.set(next);
        try { return NativePhysicalObservations.within(next, original); }
        finally {
            next.closed = true;
            if (next.unsupported && next.call != null) notice(next.call.collision().actor);
            restore(INVOCATION, old);
        }
    }

    public static void playerCall(Player actor, Entity target, Runnable original) {
        Invocation current = INVOCATION.get();
        permit(new PlayerCall(current, actor, target), () -> { original.run(); return null; });
    }

    private static void playerAttack(Invocation invocation, Player actor, Entity target, Runnable original) {
        PlayerCall call = claim(PlayerCall.class);
        if (actor instanceof ServerPlayer player) eligible(player);
        boolean admitted = call != null && call.invocation() == invocation && call.actor() == actor
                && call.target() == target && live(invocation) && !invocation.playerUsed
                && invocation.call.collision().actor == actor && invocation.call.target() == target;
        if (admitted) invocation.playerUsed = true;
        Attack old = ATTACK.get(); Attack next = new Attack(old, invocation, admitted); ATTACK.set(next);
        try { original.run(); }
        finally { next.closed = true; restore(ATTACK, old); }
    }

    private static boolean nativeHit(Invocation invocation, boolean primary, Player actor, Entity target,
                                     DamageSource source, float amount, BooleanSupplier original) {
        Attack attack = currentAttack(invocation, actor);
        boolean admitted = primary && ready(attack) && !attack.hitUsed && source == invocation.call.source()
                && target == invocation.call.target() && target instanceof LivingEntity;
        if (attack != null && primary) attack.hitUsed = true;
        double part = admitted ? NativePlayerPhysicalMath.primaryPart(attack.cooledAttribute, attack.critical) : 0;
        if (admitted && (!Float.isFinite(amount) || amount <= 0 || !Double.isFinite(part) || part < 0 || part > amount)) {
            unsupported(attack); admitted = false;
        }
        Hit old = HIT.get(); Hit active = ACTIVE_HITS.get();
        Hit next = admitted && attack.attribute.excessLog2() > 0
                ? new Hit(active, attack, (LivingEntity) target, amount, part) : null;
        // Vanilla sweep and unqualified nested strikes may not borrow a primary witness.
        HIT.set(next);
        if (next != null) ACTIVE_HITS.set(next);
        try { return original.getAsBoolean(); }
        finally {
            if (next != null) next.closed = true;
            restore(HIT, old); restore(ACTIVE_HITS, active);
        }
    }

    /** Any actual subsequent write retires this arm, including zero -> zero. */
    public static void damageWritten(DamageContainer container) {
        for (Hit hit = ACTIVE_HITS.get(); hit != null; hit = hit.parent)
            if (!hit.closed && hit.watchingWrites && !hit.entered && hit.container == container) {
                hit.laterWrite = true; hit.watchingWrites = false;
            }
    }

    public static void preCall(LivingDamageEvent.Pre event, LivingEntity target, DamageSource source,
                                float amount, Consumer<Float> consumer, Runnable original) {
        permit(new PreCall(event, target, source, amount, consumer), () -> { original.run(); return null; });
    }

    public static void pre(LivingEntity target, DamageSource source, float amount,
                            Consumer<Float> consumer, Runnable original) {
        PreCall call = claim(PreCall.class); Hit hit = HIT.get();
        boolean admitted = call != null && call.target() == target && call.source() == source
                && call.consumer() == consumer && bits(call.amount(), amount) && live(hit)
                && hit.event == call.event() && hit.container == call.event().getContainer()
                && hit.target == target && hit.attack.invocation.call.source() == source
                && hit.sharedSeen && !hit.entered && !hit.laterWrite && hit.watchingWrites
                && NativeEpicPhysicalMath.unchangedBaseline(hit.baseline, amount)
                && NativeEpicPhysicalMath.unchangedBaseline(hit.baseline, call.event().getNewDamage());
        Hook old = HOOK.get(); Hook next = admitted ? new Hook(hit) : null; HOOK.set(next);
        if (hit != null && hit.event == (call == null ? null : call.event())) {
            hit.entered = true; hit.watchingWrites = false;
        }
        try { original.run(); }
        finally { restore(HOOK, old); }
    }

    public static float baseCall(LivingEntityPatch<?> patch, float amount, Supplier<Float> original) {
        Hook hook = HOOK.get();
        BaseCall call = live(hook) && !hook.baseUsed && patch == hook.hit.attack.invocation.call.collision().patch
                && bits(amount, hook.hit.baseline) ? new BaseCall(hook, patch, amount) : null;
        if (hook != null) hook.baseUsed = true;
        return permit(call, original);
    }

    public static float base(LivingEntityPatch<?> patch, float amount, Supplier<Float> original) {
        BaseCall call = claim(BaseCall.class);
        if (call == null || !live(call.hook()) || call.patch() != patch || !bits(call.amount(), amount)) call = null;
        Base old = BASE.get(); Base next = call == null ? null : new Base(call); BASE.set(next);
        try {
            float result = original.get();
            if (next != null) {
                Hook hook = next.call.hook();
                if (live(hook) && next.evaluationUsed && next.additional != null && next.additional.supported()
                        && bits(next.result, result)) {
                    hook.baseResult = result; hook.baseAdditional = next.additional;
                } else unsupported(hook);
            }
            return result;
        } finally { restore(BASE, old); }
    }

    public static float evaluationCall(ModifyBaseDamageEvent event, Supplier<Float> original) {
        Base base = BASE.get();
        EvaluationCall call = base != null && live(base.call.hook()) && !base.evaluationUsed
                && event.getClass() == ModifyBaseDamageEvent.class && bits(event.getBaseDamage(), base.call.amount())
                ? new EvaluationCall(base, event) : null;
        if (base != null) base.evaluationUsed = true;
        return permit(call, original);
    }

    public static float evaluation(ModifyBaseDamageEvent event, Supplier<Float> original) {
        EvaluationCall call = claim(EvaluationCall.class);
        if (call == null || BASE.get() != call.base() || call.event() != event || !live(call.base().call.hook())) call = null;
        Evaluation old = EVALUATION.get(); Evaluation next = call == null ? null : new Evaluation(call); EVALUATION.set(next);
        try {
            float result = original.get();
            if (next != null && next.used && next.additional != null && bits(next.result, result)) {
                next.call.base().result = result; next.call.base().additional = next.additional;
            }
            return result;
        } finally { restore(EVALUATION, old); }
    }

    public static float baseCalculator(ValueModifier.ResultCalculator calculator, float input, Supplier<Float> original) {
        Evaluation evaluation = EVALUATION.get();
        boolean admitted = evaluation != null && !evaluation.used && live(evaluation.call.base().call.hook())
                && bits(input, evaluation.call.base().call.amount());
        if (evaluation != null) evaluation.used = true;
        var before = fields(calculator); float result = original.get(); var after = fields(calculator);
        if (admitted) {
            evaluation.result = result;
            evaluation.additional = sameFields(before, after)
                    ? NativeEpicPhysicalMath.calculator(evaluation.call.base().call.hook().hit.additional, before, input, result)
                    : Component.UNSUPPORTED;
        }
        return result;
    }

    /** Only the exact return to the actual Epic event hook may alter damage. */
    public static float sourceCall(EpicFightDamageSource source, Entity actor, LivingEntity target,
                                    float amount, Supplier<Float> original) {
        Hook hook = HOOK.get();
        SourceCall call = live(hook) && !hook.sourceUsed && hook.baseUsed && hook.baseAdditional != null
                && source == hook.hit.attack.invocation.call.source() && actor == hook.hit.attack.invocation.call.collision().actor
                && target == hook.hit.target && bits(amount, hook.baseResult)
                ? new SourceCall(hook, source, actor, target, amount) : null;
        if (hook != null) hook.sourceUsed = true;
        float result = permit(call, original);
        if (call == null) return result;
        if (!live(hook) || !call.observed || !bits(call.result, result)) {
            unsupported(hook); return result;
        }
        var combined = NativeEpicPhysicalMath.combine(result, call.additional);
        if (!combined.supported()) { unsupported(hook); return result; }
        return combined.damage();
    }

    public static float source(EpicFightDamageSource source, Entity actor, LivingEntity target,
                                float amount, Supplier<Float> original) {
        SourceCall call = claim(SourceCall.class);
        if (call == null || !live(call.hook()) || call.source() != source || call.actor() != actor
                || call.target() != target || !bits(call.amount(), amount)) call = null;
        Set<ExtraDamageInstance> expected = call == null ? null : extras(source);
        SourceCalculation old = SOURCE.get();
        SourceCalculation next = call == null || expected == null ? null : new SourceCalculation(call, expected); SOURCE.set(next);
        try {
            float result = original.get();
            if (call == null) return result;
            if (next == null || !live(call.hook()) || next.invalid || !next.calculatorUsed || next.additional == null
                    || !next.additional.supported() || !sameIdentitySet(next.expected, next.seen)
                    || !sameIdentitySet(next.expected, extras(source)) || !bits(next.nativeSum, result)) {
                unsupported(call.hook()); return result;
            }
            call.observed = true; call.result = result; call.additional = next.additional;
            return result;
        } finally { restore(SOURCE, old); }
    }

    public static float sourceCalculator(ValueModifier.ResultCalculator calculator, float amount, Supplier<Float> original) {
        SourceCalculation source = SOURCE.get();
        boolean admitted = source != null && !source.calculatorUsed && live(source.call.hook()) && bits(source.call.amount(), amount);
        if (source != null) source.calculatorUsed = true;
        var before = fields(calculator); float result = original.get(); var after = fields(calculator);
        if (admitted) {
            source.nativeSum = result;
            source.additional = sameFields(before, after)
                    ? NativeEpicPhysicalMath.calculator(source.call.hook().baseAdditional, before, amount, result)
                    : Component.UNSUPPORTED;
        } else if (source != null) source.invalid = true;
        return result;
    }

    public static float extraCall(EpicFightDamageSource owner, ExtraDamageInstance extra, LivingEntity actor,
                                   ItemStack item, LivingEntity target, float amount, Supplier<Float> original) {
        SourceCalculation source = SOURCE.get();
        ExtraCall call = source != null && live(source.call.hook()) && source.calculatorUsed && !source.invalid
                && source.call.source() == owner && source.call.actor() == actor && source.call.target() == target
                && bits(source.call.amount(), amount) && source.expected.contains(extra) && source.seen.add(extra)
                ? new ExtraCall(source, extra, actor, item, target, amount) : null;
        if (call == null && source != null) source.invalid = true;
        return permit(call, original);
    }

    public static float extra(ExtraDamageInstance extra, LivingEntity actor, ItemStack item,
                               LivingEntity target, float amount, Supplier<Float> original) {
        ExtraCall call = claim(ExtraCall.class);
        if (call == null || SOURCE.get() != call.source() || !live(call.source().call.hook()) || call.extra() != extra
                || call.actor() != actor || call.item() != item || call.target() != target || !bits(call.amount(), amount)) call = null;
        ExtraKind kind = kind(extra);
        Extra old = EXTRA.get(); Extra next = call == null || kind == null ? null : new Extra(call, kind); EXTRA.set(next);
        try {
            float result = original.get();
            if (call != null) {
                if (next != null && next.functionUsed && next.knownUsed && next.additional != null
                        && next.additional.supported() && Float.isFinite(result) && result >= 0 && bits(next.nativeResult, result)) {
                    call.source().nativeSum += result;
                    call.source().additional = NativeEpicPhysicalMath.add(call.source().additional, next.additional);
                } else call.source().invalid = true;
            }
            return result;
        } finally { restore(EXTRA, old); }
    }

    public static float extraFunction(ExtraDamageInstance.ExtraDamageFunction function, LivingEntity actor,
            ItemStack item, LivingEntity target, float amount, float[] params, Supplier<Float> original) {
        Extra extra = EXTRA.get();
        boolean originalFunction = function != null && function.getClass().isSynthetic() && function.getClass().isHidden()
                && function.getClass().getNestHost() == ExtraDamageInstance.class;
        KnownCall call = extra != null && !extra.functionUsed && originalFunction && live(extra.call.source().call.hook())
                && extra.call.actor() == actor && extra.call.item() == item && extra.call.target() == target
                && bits(extra.call.amount(), amount) && function == function(extra.call.extra())
                ? new KnownCall(extra, extra.kind, actor, item, target, amount, params) : null;
        if (extra != null) extra.functionUsed = true;
        float result = permit(call, original);
        if (call != null && (!extra.knownUsed || !bits(extra.nativeResult, result))) extra.additional = Component.UNSUPPORTED;
        return result;
    }

    public static float knownExtra(boolean sweeping, LivingEntity actor, ItemStack item,
            LivingEntity target, float amount, float[] params, Supplier<Float> original) {
        KnownCall call = claim(KnownCall.class);
        if (call == null || EXTRA.get() != call.extra() || call.kind() != (sweeping ? ExtraKind.SWEEPING : ExtraKind.MISSING_HEALTH)
                || call.actor() != actor || call.item() != item || call.target() != target
                || !bits(call.amount(), amount) || call.params() != params || !live(call.extra().call.source().call.hook())) call = null;
        KnownExtra old = KNOWN.get(); KnownExtra next = call == null ? null : new KnownExtra(call); KNOWN.set(next);
        try {
            float result = original.get();
            if (next != null) {
                Extra extra = next.call.extra(); extra.knownUsed = true; extra.nativeResult = result;
                if (!Float.isFinite(result) || result < 0) extra.additional = Component.UNSUPPORTED;
                else if (!sweeping) extra.additional = Component.ZERO;
                else if (next.invalid || !next.enchantmentSeen || !bits(result, amount * next.ratio)) extra.additional = Component.UNSUPPORTED;
                else extra.additional = NativeEpicPhysicalMath.multiply(extra.call.source().call.hook().baseAdditional, next.ratio);
            }
            return result;
        } finally { restore(KNOWN, old); }
    }

    public static void sweepingLevel(ItemStack item, Holder<?> enchantment, int level) {
        KnownExtra known = KNOWN.get();
        if (known == null || known.call.kind() != ExtraKind.SWEEPING) return;
        if (known.enchantmentSeen || known.call.item() != item
                || enchantment.unwrapKey().filter(key -> key.equals(Enchantments.SWEEPING_EDGE)).isEmpty()) {
            known.invalid = true; return;
        }
        known.enchantmentSeen = true;
        known.ratio = level > 0 ? (float) level / ((float) level + 1F) : 0;
    }

    private static NativeEpicPhysicalMath.Calculator fields(ValueModifier.ResultCalculator calculator) {
        return calculator != null && calculator.getClass() == ValueModifier.ResultCalculator.class
                && (Object) calculator instanceof NativeEpicPhysicalAccess.Calculator access
                ? access.hg$epicPhysicalFields() : null;
    }
    private static boolean sameFields(NativeEpicPhysicalMath.Calculator first, NativeEpicPhysicalMath.Calculator second) {
        return first != null && second != null && bits(first.setter(), second.setter())
                && bits(first.addition(), second.addition()) && bits(first.multiplier(), second.multiplier());
    }
    private static ExtraKind kind(ExtraDamageInstance extra) {
        if (extra == null || extra.getClass() != ExtraDamageInstance.class
                || !((Object) extra instanceof NativeEpicPhysicalAccess.Extra access)) return null;
        var definition = access.hg$epicPhysicalDefinition();
        return definition == ExtraDamageInstance.SWEEPING_EDGE_ENCHANTMENT ? ExtraKind.SWEEPING
                : definition == ExtraDamageInstance.EVISCERATE_LOST_HEALTH ? ExtraKind.MISSING_HEALTH : null;
    }
    private static ExtraDamageInstance.ExtraDamageFunction function(ExtraDamageInstance extra) {
        if (!((Object) extra instanceof NativeEpicPhysicalAccess.Extra access)) return null;
        var definition = access.hg$epicPhysicalDefinition();
        return definition != null && definition.getClass() == ExtraDamageInstance.ExtraDamage.class
                && (Object) definition instanceof NativeEpicPhysicalAccess.ExtraDefinition view
                ? view.hg$epicPhysicalFunction() : null;
    }
    private static Set<ExtraDamageInstance> extras(EpicFightDamageSource source) {
        if (source.getClass() != EpicFightDamageSource.class || !((Object) source instanceof NativeEpicPhysicalAccess.Source access)) return null;
        var nativeSet = access.hg$epicPhysicalExtras();
        if (nativeSet == null || nativeSet.size() > MAX_EXTRAS) return null;
        Set<ExtraDamageInstance> result = identitySet(); result.addAll(nativeSet);
        return result.contains(null) ? null : result;
    }
    private static boolean sameIdentitySet(Set<?> first, Set<?> second) {
        return first != null && second != null && first.size() == second.size() && first.containsAll(second);
    }
    private static <T> Set<T> identitySet() { return Collections.newSetFromMap(new IdentityHashMap<>()); }
    private static Attack currentAttack(Invocation invocation, Player actor) {
        Attack attack = ATTACK.get();
        return attack != null && attack.invocation == invocation && attack.admitted && !attack.closed
                && invocation.call != null && invocation.call.collision().actor == actor ? attack : null;
    }
    private static boolean ready(Attack attack) {
        return attack != null && ATTACK.get() == attack && attack.admitted && !attack.invalid && !attack.closed
                && attack.attributeSeen && attack.cooldownSeen && attack.itemSeen && attack.attribute != null
                && attack.attribute.supported() && live(attack.invocation);
    }
    private static boolean live(Hit hit) {
        return hit != null && HIT.get() == hit && !hit.closed && !hit.invalid && ready(hit.attack);
    }
    private static boolean live(Hook hook) { return hook != null && HOOK.get() == hook && !hook.invalid && live(hook.hit); }
    private static boolean live(Invocation invocation) {
        return invocation != null && INVOCATION.get() == invocation && !invocation.closed && !invocation.invalid
                && invocation.call != null && live(invocation.call.collision())
                && sourceMatches(invocation.call.collision(), invocation.call.source());
    }
    private static boolean live(Collision scope) {
        if (scope == null || COLLISION.get() != scope || scope.closed || scope.invalid || scope.actor == null || scope.call == null) return false;
        if (eligible(scope.actor) != scope.revision
                || EpicFightCapabilities.getEntityPatch(scope.actor, ServerPlayerPatch.class) != scope.patch
                || scope.patch.getAnimator().getPlayerFor(scope.call.animation().getAccessor()) != scope.player
                || scope.player.getAnimation() != scope.playing
                || !bits(scope.player.getPrevElapsedTime(), scope.call.previous())
                || !bits(scope.player.getElapsedTime(), scope.call.current())) {
            invalidate(scope.actor); return false;
        }
        return true;
    }
    private static boolean sourceMatches(Collision scope, EpicFightDamageSource source) {
        return source != null && source.getClass() == EpicFightDamageSource.class && source.is(DamageTypes.PLAYER_ATTACK)
                && source.getEntity() == scope.actor && source.getDirectEntity() == scope.actor
                && (Object) source.getAnimation() == scope.call.animation().getAccessor() && !source.is(EpicFightDamageTypeTags.EXECUTION);
    }
    private static long eligible(ServerPlayer actor) {
        if (!canonical(actor) || !NativeHunterAccess.isAwakened(actor)) { invalidate(actor); return -1; }
        var policy = EvolutionPolicyServer.snapshot(actor.server);
        if (!policy.healthy() || !policy.policy().playerPhysical()) { invalidate(actor); return -1; }
        return policy.policy().revision();
    }
    private static boolean canonical(ServerPlayer actor) {
        return actor != null && actor.getServer() != null && actor.server.isSameThread()
                && actor.server.getPlayerList().getPlayer(actor.getUUID()) == actor && actor.isAlive() && !actor.isRemoved();
    }
    private static void invalidate(ServerPlayer actor) {
        if (actor == null) return;
        for (Collision scope = COLLISION.get(); scope != null; scope = scope.parent)
            if (scope.actor == actor && !scope.closed) scope.invalid = true;
        for (Invocation invocation = INVOCATION.get(); invocation != null; invocation = invocation.parent)
            if (invocation.call != null && invocation.call.collision().actor == actor) invocation.invalid = true;
        for (Attack attack = ATTACK.get(); attack != null; attack = attack.parent)
            if (attack.invocation.call != null && attack.invocation.call.collision().actor == actor) attack.invalid = true;
    }
    private static void unsupported(Attack attack) { attack.invalid = true; attack.invocation.unsupported = true; }
    private static void unsupported(Hook hook) { hook.invalid = true; hook.hit.attack.invocation.unsupported = true; }
    private static void notice(ServerPlayer actor) {
        if (!canonical(actor)) return;
        long now = actor.server.overworld().getGameTime();
        synchronized (LAST_NOTICE) {
            Long previous = LAST_NOTICE.get(actor);
            if (previous != null && now >= previous && now - previous < 1_200) return;
            LAST_NOTICE.put(actor, now);
        }
        actor.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "This native Epic Fight hit cannot represent continued physical strength safely; its original damage and costs were retained."));
    }
    private static boolean bits(float first, float second) { return NativeEpicPhysicalMath.sameBits(first, second); }
    private static <T> T permit(Object call, Supplier<T> original) {
        Permit previous = PERMIT.get(); PERMIT.set(new Permit(call));
        try { return original.get(); } finally { restore(PERMIT, previous); }
    }
    private static <T> T claim(Class<T> type) {
        Permit permit = PERMIT.get();
        if (permit == null || permit.used || !type.isInstance(permit.call)) return null;
        permit.used = true; return type.cast(permit.call);
    }
    private static <T> void restore(ThreadLocal<T> local, T previous) {
        if (previous == null) local.remove(); else local.set(previous);
    }
    private NativeEpicPhysicalRuntime() {}
}
