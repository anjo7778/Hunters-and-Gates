package com.huntersandgates.monarch;

import com.huntersandgates.entity.FrostConstructEntity;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.entity.PowerEntities;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerMasteryEvents;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * Finite earned ice bodies hosted by one existing PowerRuntime Active. This object neither
 * schedules itself nor persists another army: the Ice portfolio saves the learned techniques.
 */
public final class MonarchFrostState {
    private final LivingEntity actor;
    private final PowerEngine.StepLease lease;
    private final ServerLevel level;
    private final boolean bastion;
    private final Vec3 anchor;
    private final boolean partialAuthority, completeAuthority;
    private final List<FrostConstructEntity> bodies = new ArrayList<>();
    private final java.util.Map<UUID, Vec3> reforming = new java.util.HashMap<>();
    private boolean committed, closed, transferring;
    private boolean holding, reformed;
    private Vec3 heldPosition;
    private UUID targetId;
    private long nextTarget, nextAttack;

    private MonarchFrostState(LivingEntity actor, PowerEngine.StepLease lease) {
        this.actor = actor; this.lease = lease; level = (ServerLevel) actor.level();
        bastion = MonarchTechniques.FROST_DOMAIN.equals(lease.abilityId());
        anchor = actor.position();
        partialAuthority = MonarchAuthorityTrials.partialQualified(actor);
        completeAuthority = MonarchAuthorityTrials.completeQualified(actor);
    }

    /** Pure admission: no body or protection exists before the runtime's matching paid callback. */
    public static MonarchFrostState create(LivingEntity actor, PowerEngine.StepLease lease) {
        if (actor == null || lease == null || !(actor.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || !lease.valid(actor)) return null;
        String certificate = switch (lease.abilityId()) {
            case MonarchTechniques.FROST_MANIFESTATION -> MonarchFrostDevelopment.GUARDIANS;
            case MonarchTechniques.FROST_DOMAIN -> MonarchFrostDevelopment.BASTION;
            default -> null;
        };
        return certificate != null && MonarchFrostDevelopment.has(actor, certificate) ? new MonarchFrostState(actor, lease) : null;
    }

    /** A receipt is checked against the exact retained source, not just a remembered invocation UUID. */
    public boolean paidCommit(NativeCastCommits.Receipt receipt) {
        if (closed || committed || receipt == null || receipt.borrowed() || receipt.paidAmount() <= 0
                || receipt.level() != level || receipt.tick() != level.getGameTime()
                || !receipt.actorId().equals(actor.getUUID()) || !receipt.abilityId().equals(lease.abilityId())
                || !Objects.equals(receipt.eventId(), lease.nativeCastIdentity())
                || !PowerCombat.isCurrentSession(actor, receipt.castSession())
                || !PowerRuntime.ownsFrostState(actor, lease, this)) return false;
        committed = true;
        if (!live()) { close(); return false; }
        Vec3 forward = PowerTargets.aim(actor).multiply(1, 0, 1).normalize();
        if (forward.lengthSqr() < .5) forward = new Vec3(-Math.sin(Math.toRadians(actor.getYRot())), 0, Math.cos(Math.toRadians(actor.getYRot())));
        Vec3 side = new Vec3(forward.z, 0, -forward.x);
        int count = bastion ? MonarchFrostRules.MAX_PILLARS : MonarchFrostRules.MAX_GUARDIANS;
        for (int index = 0; index < count && live(); index++) {
            Vec3 position = bastion ? anchor.add(forward.scale(2.6)).add(side.scale((index - 1) * 1.05))
                    : anchor.add(forward.scale(2.1)).add(side.scale(1.5));
            admit(position);
        }
        nextTarget = level.getGameTime(); nextAttack = level.getGameTime() + MonarchFrostRules.ATTACK_INTERVAL;
        return !bodies.isEmpty();
    }

    private void admit(Vec3 position) {
        if (!live() || !PowerCombat.constructBudget(actor, 1)
                || !com.huntersandgates.tournament.TournamentSuppression.allowSummons(actor, 1)) return;
        var body = new FrostConstructEntity(PowerEntities.FROST_CONSTRUCT.get(), level);
        body.setPos(position);
        // Reserve the exact body before bind or any entity-join callback can reenter admission.
        bodies.add(body);
        if (!body.bind(this, bastion) || !PowerRuntime.markTemporarySummon(actor, body) || !standable(body)) {
            body.discard(); bodies.remove(body); return;
        }
        body.setYRot(actor.getYRot()); body.yBodyRot = actor.getYRot(); body.yHeadRot = actor.getYRot();
        body.setCustomName(Component.literal(bastion ? "Cold Bastion" : "Winter Guardian"));
        body.setCustomNameVisible(false);
        PowerCombat.trackSharedConstruct(body);
        if (!live() || !level.addFreshEntity(body) || !liveBody(body)) {
            body.discard(); bodies.remove(body); return;
        }
        com.huntersandgates.tournament.TournamentSuppression.inheritSummonLimit(actor, body);
    }

    private boolean standable(FrostConstructEntity body) {
        var feet = body.blockPosition();
        return Double.isFinite(body.position().lengthSqr()) && level.hasChunkAt(feet.below())
                && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                && !level.containsAnyLiquid(body.getBoundingBox())
                && PowerCombat.isLoadedAndUnobstructed(level, body, body.getBoundingBox())
                && PowerCombat.hasLoadedLineOfSight(actor, body);
    }

    private boolean live() {
        return committed && !closed && actor.isAlive() && !actor.isRemoved() && actor.level() == level
                && PowerRuntime.ownsFrostState(actor, lease, this)
                && MonarchFrostDevelopment.has(actor, bastion ? MonarchFrostDevelopment.BASTION : MonarchFrostDevelopment.GUARDIANS);
    }

    /** The shared construct budget also includes reservations made before world join. */
    public boolean reserved(FrostConstructEntity body) {
        return body != null && live() && bodies.contains(body) && body.level() == level && !body.isRemoved();
    }
    public boolean ownedBy(LivingEntity owner) { return owner == actor; }
    public boolean ownedBy(LivingEntity owner, PowerEngine.StepLease exact) { return owner == actor && exact == lease; }
    public String abilityId() { return lease.abilityId(); }
    public boolean liveBody(FrostConstructEntity body) {
        return reserved(body) && body.isAlive() && body.isAddedToLevel() && level.getEntity(body.getUUID()) == body;
    }
    public List<FrostConstructEntity> bodies() { return bodies.stream().filter(this::liveBody).toList(); }
    public static boolean ownsGuardian(LivingEntity actor, PowerEngine.StepLease lease, LivingEntity body) {
        return body instanceof FrostConstructEntity construct && !construct.pillar()
                && construct.ownedBy(actor, lease) && construct.paidLive();
    }
    public void removed(FrostConstructEntity body) { bodies.remove(body); }

    /** Partial Authority directs the original guardian; it creates no new body, health or source lifetime. */
    public boolean hold(boolean enabled) {
        if (bastion || !live() || !partialAuthority || !MonarchAuthorityTrials.partialQualified(actor)
                || com.huntersandgates.tournament.TournamentSuppression.limited(actor) || bodies.isEmpty()) return false;
        var guardian = bodies.getFirst();
        if (!liveBody(guardian) || guardian.isOnFire() || enabled == holding) return false;
        holding = enabled; heldPosition = enabled ? guardian.position() : null; targetId = null;
        return true;
    }

    /** Complete Authority reforms the existing wall once, through collision-aware movement and unchanged pillar health. */
    public boolean reform() {
        if (!bastion || !live() || !completeAuthority || !MonarchAuthorityTrials.completeQualified(actor) || reformed
                || com.huntersandgates.tournament.TournamentSuppression.limited(actor)) return false;
        var living = bodies();
        if (living.isEmpty() || living.stream().anyMatch(LivingEntity::isOnFire)) return false;
        var forward = PowerTargets.aim(actor).multiply(1, 0, 1).normalize();
        if (forward.lengthSqr() < .5) return false;
        var side = new Vec3(forward.z, 0, -forward.x);
        var planned = new java.util.LinkedHashMap<UUID, Vec3>();
        boolean moved = false;
        for (int i = 0; i < living.size(); i++) {
            var body = living.get(i);
            var destination = anchor.add(forward.scale(2.6)).add(side.scale((i - (living.size() - 1) * .5) * 1.05));
            if (!PowerTargets.standable(body, destination)
                    || PowerCombat.blockedEnd(level, body, body.getEyePosition(), destination.add(0, body.getEyeHeight(), 0))
                        .distanceToSqr(destination.add(0, body.getEyeHeight(), 0)) > .001) return false;
            moved |= body.position().distanceToSqr(destination) > .25;
            planned.put(body.getUUID(), destination);
        }
        if (!moved) return false;
        reformed = true; reforming.putAll(planned);
        return true;
    }

    private void reformTick() {
        if (!completeAuthority || !MonarchAuthorityTrials.completeQualified(actor)
                || com.huntersandgates.tournament.TournamentSuppression.limited(actor)) { reforming.clear(); return; }
        for (var body : bodies()) {
            var destination = reforming.get(body.getUUID());
            if (destination == null || body.isOnFire()) continue;
            var delta = destination.subtract(body.position()).multiply(1, 0, 1);
            if (delta.lengthSqr() < .01) { reforming.remove(body.getUUID()); continue; }
            var movement = delta.normalize().scale(Math.min(.12, delta.length()));
            var feet = net.minecraft.core.BlockPos.containing(body.position().add(movement));
            if (!level.hasChunkAt(feet.below()) || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                    || !PowerCombat.isLoadedAndUnobstructed(level, body, body.getBoundingBox().move(movement))) continue;
            body.move(MoverType.SELF, movement);
        }
    }

    /** Called only by the original runtime tick; target scans and commands have finite limits. */
    public void tick() {
        if (!live()) { close(); return; }
        for (var body : List.copyOf(bodies)) {
            double leash = bastion ? MonarchFrostRules.BASTION_LEASH : MonarchFrostRules.GUARDIAN_LEASH;
            if (!liveBody(body) || actor.distanceToSqr(body) > leash * leash
                    || !PowerCombat.hasLoadedLineOfSight(actor, body)
                    || !PowerCombat.isLoadedAndUnobstructed(level, body, body.getBoundingBox())) body.discard();
        }
        if (bastion) {
            if (actor instanceof net.solocraft.entity.HunterEntity && actor.getHealth() < actor.getMaxHealth() * .5) reform();
            reformTick(); return;
        }
        if (bodies.isEmpty()) return;
        if (holding && (!partialAuthority || !MonarchAuthorityTrials.partialQualified(actor)
                || com.huntersandgates.tournament.TournamentSuppression.limited(actor))) { holding = false; heldPosition = null; }
        if (!holding && actor instanceof net.solocraft.entity.HunterEntity && actor.getHealth() < actor.getMaxHealth() * .5) hold(true);
        var guardian = bodies.getFirst();
        if (!liveBody(guardian) || guardian.isOnFire()) { targetId = null; return; }
        long now = level.getGameTime();
        if (now >= nextTarget) {
            nextTarget = now + MonarchFrostRules.TARGET_INTERVAL;
            var trialTarget=MonarchAuthorityTrials.npcTrialTargetRule(actor).orElse(null);
            var candidates = new ArrayList<LivingEntity>();
            level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(LivingEntity.class),
                    actor.getBoundingBox().inflate(MonarchFrostRules.GUARDIAN_RANGE),
                    target -> target.isAlive() && !target.isRemoved()
                            &&(trialTarget==null||trialTarget.matches(target.getUUID()))
                            && actor.distanceToSqr(target) <= MonarchFrostRules.GUARDIAN_RANGE * MonarchFrostRules.GUARDIAN_RANGE
                            && NativeHunterAccess.isValidTarget(actor, target)
                            && PowerCombat.hasLoadedLineOfSight(actor, target)
                            && PowerCombat.hasLoadedLineOfSight(guardian, target), candidates, 8);
            targetId = candidates.stream()
                    .min(Comparator.comparingDouble(guardian::distanceToSqr)).map(LivingEntity::getUUID).orElse(null);
        }
        LivingEntity target = target();
        Vec3 goal = holding && heldPosition != null ? heldPosition : target == null ? actor.position().add(1.8, 0, 1.8) : target.position();
        Vec3 delta = goal.subtract(guardian.position()).multiply(1, 0, 1);
        if (delta.lengthSqr() > 4) {
            Vec3 move = delta.normalize().scale(com.huntersandgates.tournament.TournamentSuppression.summonMovement(actor, .18));
            Vec3 destination = guardian.position().add(move);
            var feet = net.minecraft.core.BlockPos.containing(destination);
            if (level.hasChunkAt(feet.below()) && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                    && PowerCombat.isLoadedAndUnobstructed(level, guardian, guardian.getBoundingBox().move(move))) guardian.move(MoverType.SELF, move);
        }
        if (delta.lengthSqr() > .01) {
            float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
            guardian.setYRot(yaw); guardian.yBodyRot = yaw; guardian.yHeadRot = yaw;
        }
        if (now < nextAttack || target == null || guardian.distanceToSqr(target) > 3.5 * 3.5) return;
        nextAttack = now + MonarchFrostRules.ATTACK_INTERVAL;
        if (!live() || !PowerCombat.hasLoadedLineOfSight(guardian, target) || !NativeHunterAccess.isValidTarget(actor, target)) return;
        float before = target.getHealth() + target.getAbsorptionAmount();
        // The source's TRANSFORMATION step must not misclassify these hits as generic form HIT evidence.
        float damage = Math.min(1024, PowerEngine.damage(actor, MonarchFrostRules.GUARDIAN_DAMAGE));
        if (!NativeHunterAccess.hurt(actor, target, damage)) return;
        float actual = Math.max(0, before - target.getHealth() - target.getAbsorptionAmount());
        if (actual > 0 && ownsGuardian(actor, lease, guardian)) {
            guardian.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            PowerMasteryEvents.frostGuardianDamage(actor, guardian, target, lease, actual);
            PowerEffectEntity.spawn(actor, lease.abilityId(), PowerEffectEntity.SLASH,
                    guardian.getEyePosition(), target.getEyePosition(), .15f, 10);
        }
    }

    private LivingEntity target() {
        var found = targetId == null ? null : level.getEntity(targetId);
        if (!(found instanceof LivingEntity target) || !target.isAlive() || target.isRemoved()
                || actor.distanceToSqr(target) > MonarchFrostRules.GUARDIAN_RANGE * MonarchFrostRules.GUARDIAN_RANGE
                || !NativeHunterAccess.isValidTarget(actor, target) || !PowerCombat.hasLoadedLineOfSight(actor, target)) return null;
        return target;
    }

    /** Return only prevention purchased by real, visible pillar health on the attack's actual line. */
    public float intercept(LivingEntity patient, DamageSource damage, float incoming) {
        if (!bastion || transferring || !live() || patient == null || patient instanceof FrostConstructEntity
                || patient.level() != level || !patient.isAlive() || patient.isRemoved()
                || !Float.isFinite(incoming) || incoming <= 0 || patient.position().distanceToSqr(anchor) > MonarchFrostRules.PROTECTED_RADIUS * MonarchFrostRules.PROTECTED_RADIUS
                || !PowerTargets.ally(actor, patient) || !PowerCombat.hasLoadedLineOfSight(actor, patient)
                || damage == null || damage.is(DamageTypeTags.IS_EXPLOSION) || damage.is(DamageTypeTags.IS_FIRE)
                || !(damage.getEntity() instanceof LivingEntity attacker) || !NativeHunterAccess.isValidTarget(actor, attacker)
                || !PowerCombat.hasLoadedLineOfSight(actor, attacker)) return 0;
        var direct = damage.getDirectEntity();
        if (direct != attacker && !(direct instanceof Projectile)) return 0;
        Vec3 start = direct instanceof Projectile ? direct.position() : attacker.getEyePosition();
        Vec3 end = patient.getBoundingBox().getCenter();
        var pillar = bodies.stream().filter(this::liveBody).filter(body -> !body.isOnFire())
                .filter(body -> !body.getBoundingBox().contains(start))
                .filter(body -> body.getBoundingBox().clip(start, end).isPresent())
                .filter(body -> PowerCombat.hasLoadedLineOfSight(attacker, body) && PowerCombat.hasLoadedLineOfSight(body, patient))
                .min(Comparator.comparingDouble(body -> body.position().distanceToSqr(start))).orElse(null);
        if (pillar == null) return 0;
        float before = pillar.getHealth() + pillar.getAbsorptionAmount();
        float quoted = MonarchFrostRules.intercept(incoming, before);
        if (quoted <= 0) return 0;
        transferring = true;
        try {
            if (!pillar.hurt(damage, quoted)) return 0;
        } finally { transferring = false; }
        float spent = MonarchFrostRules.confirmed(quoted, before, pillar.getHealth() + pillar.getAbsorptionAmount());
        if (spent > 0 && live()) PowerMasteryEvents.defended(actor, attacker, lease, MasteryEvidence.Kind.INTERCEPT, spent);
        return spent;
    }

    /** No health refunds, terrain rollback, lingering protection or new body after source retirement. */
    public void close() {
        if (closed) return;
        closed = true; targetId = null; reforming.clear(); heldPosition = null;
        var retired = List.copyOf(bodies); bodies.clear(); retired.forEach(FrostConstructEntity::discard);
    }
}
