package com.huntersandgates.monarch;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.families.sans.SansSpatialFields;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerMasteryEvents;
import com.huntersandgates.tournament.TournamentSuppression;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.solocraft.entity.HunterEntity;

/** Qualitative tactics on the original paid bodies. Native player Shadow remains entirely upstream. */
public final class MonarchArmyAuthority {
    private final LivingEntity actor;
    private final ServerLevel level;
    private final PowerEngine.StepLease lease;
    private final List<LivingEntity> bodies;
    private final String monarch;
    private final boolean completeAtAdmission;
    private final MonarchArmyAuthorityRules allowance;
    private boolean closed, moving, redirecting;
    private long lastExchangeCheck = -20, threatUntil = -1;
    private LivingEntity observedThreat;

    private MonarchArmyAuthority(LivingEntity actor, PowerEngine.StepLease lease, List<LivingEntity> bodies, String monarch) {
        this.actor = actor; level = (ServerLevel) actor.level(); this.lease = lease; this.bodies = List.copyOf(bodies); this.monarch = monarch;
        completeAtAdmission = MonarchAuthorityTrials.completeQualified(actor);
        allowance = new MonarchArmyAuthorityRules(completeAtAdmission, bodies.size(), level.getGameTime(), lease.step().integer("duration_ticks", 200));
    }

    /** Called once while the original paid source is admitted; gaining a later stage cannot retrofit this cohort. */
    public static MonarchArmyAuthority create(LivingEntity actor, PowerEngine.StepLease lease, List<LivingEntity> bodies) {
        if (actor == null || lease == null || !(actor.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !lease.valid(actor) || lease.step().type() != PowerCatalog.Operator.SUMMON || lease.nativeCastIdentity() == null
                || bodies == null || bodies.isEmpty() || bodies.size() > 6 || bodies.stream().distinct().count() != bodies.size()
                || bodies.stream().anyMatch(body -> body == null || body == actor || body.level() != level || !body.isAlive() || body.isRemoved())
                || TournamentSuppression.limited(actor) || !MonarchAuthorityTrials.partialQualified(actor)) return null;
        String monarch = switch (lease.abilityId()) {
            case MonarchTechniques.SHADOW_RETINUE -> "shadow";
            case MonarchTechniques.DESTRUCTION_MANIFESTATION -> "destruction";
            case MonarchTechniques.EVOLUTION_PACK -> "evolution";
            default -> "";
        };
        if (monarch.isEmpty() || !MonarchNativeAccess.identity(actor).filter(monarch::equals).isPresent()
                || monarch.equals("shadow") && !(actor instanceof HunterEntity)
                || !monarch.equals("shadow") && bodies.size() > 3) return null;
        int duration = lease.step().integer("duration_ticks", 200);
        return duration < 1 || duration > 1200 || level.getGameTime() > Long.MAX_VALUE - duration
                ? null : new MonarchArmyAuthority(actor, lease, bodies, monarch);
    }

    private boolean live() {
        return !closed && actor.level() == level && actor.isAlive() && !actor.isRemoved()
                && level.getServer().isSameThread() && level.getEntity(actor.getUUID()) == actor
                && !TournamentSuppression.limited(actor) && MonarchAuthorityTrials.partialQualified(actor)
                && MonarchNativeAccess.identity(actor).filter(monarch::equals).isPresent()
                && PowerRuntime.ownsArmyAuthority(actor, lease, this);
    }
    private boolean complete() { return completeAtAdmission && live() && MonarchAuthorityTrials.completeQualified(actor); }
    private boolean body(LivingEntity entity) {
        return entity != null && bodies.contains(entity) && entity.level() == level && entity.isAlive() && !entity.isRemoved()
                && entity.isAddedToLevel() && level.getEntity(entity.getUUID()) == entity
                && MonarchRetainers.boundDeployment(actor, entity, lease).isPresent();
    }
    private boolean hostile(LivingEntity target) {
        return target != null && target.level() == level && target.isAlive() && !target.isRemoved()
                && level.getEntity(target.getUUID()) == target && actor.distanceToSqr(target) <= 144
                && NativeHunterAccess.isValidTarget(actor, target) && PowerCombat.hasLoadedLineOfSight(actor, target);
    }
    private boolean visibleStrike(LivingEntity body, LivingEntity target) {
        return body(body) && hostile(target) && body.distanceToSqr(target) < 100 && PowerCombat.hasLoadedLineOfSight(body, target);
    }

    /** No new target query; the ordinary source supplies its original bounded native candidates. */
    public void tick(List<LivingEntity> candidates) {
        if (!monarch.equals("shadow") || !live() || moving || level.getGameTime() - lastExchangeCheck < 20
                || !(actor instanceof HunterEntity hunter) || !hostile(hunter.getTarget())
                || candidates == null || !candidates.contains(hunter.getTarget())) return;
        lastExchangeCheck = level.getGameTime(); var threat = hunter.getTarget();
        if (allowance.ownerExchangeReady() && actor.getHealth() <= actor.getMaxHealth() * .5 && actor.distanceToSqr(threat) <= 16) {
            var retreat = bodies.stream().filter(this::body).filter(unit -> unit.getHealth() > unit.getMaxHealth() * .5)
                    .filter(unit -> actor.distanceToSqr(unit) <= 36 && actor.distanceToSqr(unit) >= 4
                            && unit.distanceTo(threat) >= actor.distanceTo(threat) + 2)
                    .max(Comparator.comparingDouble(unit -> unit.distanceToSqr(threat))).orElse(null);
            if (retreat != null && interchange(actor, retreat, false)) return;
        }
        if (!complete() || !allowance.memberExchangeReady()) return;
        var wounded = bodies.stream().filter(this::body).filter(unit -> unit.getHealth() <= unit.getMaxHealth() * .3
                        && unit.distanceToSqr(threat) <= 16 && actor.distanceToSqr(unit) <= 36)
                .min(Comparator.comparingDouble(unit -> unit.getHealth() / unit.getMaxHealth())).orElse(null);
        if (wounded == null) return;
        var replacement = bodies.stream().filter(this::body).filter(unit -> unit != wounded && unit.getHealth() > unit.getMaxHealth() * .7
                        && actor.distanceToSqr(unit) <= 36 && wounded.distanceToSqr(unit) <= 36 && wounded.distanceToSqr(unit) >= 4
                        && unit.distanceTo(threat) >= wounded.distanceTo(threat) + 2)
                .max(Comparator.comparingDouble(unit -> unit.distanceToSqr(threat))).orElse(null);
        if (replacement != null) interchange(wounded, replacement, true);
    }

    /** Ordinary movement still supplies collision checks, native speed caps and the same source leash. */
    public Vec3 goal(LivingEntity body, LivingEntity target, Vec3 ordinaryGoal) {
        if (!live() || !body(body) || !hostile(target) || ordinaryGoal == null) return ordinaryGoal;
        int index = bodies.indexOf(body); Vec3 origin = actor.position(); Vec3 threat = target.position();
        Vec3 direction = threat.subtract(origin).multiply(1, 0, 1);
        if (direction.lengthSqr() < .01) return ordinaryGoal;
        direction = direction.normalize(); var side = new Vec3(-direction.z, 0, direction.x);
        Vec3 planned;
        if (monarch.equals("destruction")) {
            planned = threat.subtract(direction.scale(3)).add(side.scale((index - (bodies.size() - 1) / 2.0) * 2.5));
        } else if (monarch.equals("evolution")) {
            var deployment = MonarchRetainers.boundDeployment(actor, body, lease).orElseThrow();
            if (deployment.entityType().equals("minecraft:polar_bear")) {
                var actual = level.getGameTime() <= threatUntil && hostile(observedThreat) ? observedThreat : target;
                var incoming = actual.position().subtract(origin).multiply(1, 0, 1).normalize();
                planned = origin.add(incoming.scale(1.5));
            } else {
                planned = threat.add(side.scale(index % 2 == 0 ? 1.2 : -1.2));
            }
        } else return ordinaryGoal;
        return actor.distanceToSqr(planned) <= 144 && PowerTargets.standable(body, planned) ? planned : ordinaryGoal;
    }

    /** Each body retains its original number of attack opportunities even after policy suspension or repeated callbacks. */
    public boolean attackDue(LivingEntity body, boolean ordinaryPulse) {
        int member = bodies.indexOf(body);
        if (member < 0 || !body(body) || !PowerRuntime.ownsArmyAuthority(actor, lease, this)) return false;
        return allowance.pulse(member, level.getGameTime(), monarch.equals("destruction") && live(), ordinaryPulse);
    }

    /** A finite cleaving lane replaces this member's one ordinary hit and divides that already-calculated damage. */
    public boolean strike(LivingEntity body, LivingEntity target, float ordinaryDamage, List<LivingEntity> candidates) {
        int member = bodies.indexOf(body);
        if (!monarch.equals("destruction") || !complete() || !allowance.cleaveReady(member)
                || !allowance.currentPulse(member, level.getGameTime())
                || !visibleStrike(body, target) || !Float.isFinite(ordinaryDamage) || ordinaryDamage <= 0
                || candidates == null || candidates.size() > 8) return false;
        Vec3 start = body.getEyePosition(), aim = target.getBoundingBox().getCenter().subtract(start);
        if (aim.lengthSqr() < .25) return false;
        Vec3 end = start.add(aim.normalize().scale(Math.min(9.5, aim.length() + 4)));
        end = PowerCombat.blockedEnd(level, body, start, end);
        final Vec3 laneEnd = end;
        var second = candidates.stream().filter(other -> other != target && visibleStrike(body, other))
                .filter(other -> other.getBoundingBox().inflate(.2).clip(start, laneEnd).isPresent())
                .min(Comparator.comparingDouble(body::distanceToSqr)).orElse(null);
        if (second == null || !allowance.cleave(member)) return false;
        // The canonical original source owns the damage quote; a caller cannot enlarge its split portion.
        float ceiling = PowerEngine.damage(actor, MonarchFormationRules.damage(MonarchRetainers.role(body), lease.step().number("damage", 3)));
        ordinaryDamage = Math.min(ordinaryDamage, ceiling);
        float first = ordinaryDamage * .5f, rest = ordinaryDamage - first;
        PowerTargets.hit(actor, target, first, lease.step(), lease);
        if (complete() && visibleStrike(body, second)) {
            PowerTargets.hit(actor, second, rest, lease.step(), lease);
            PowerEffectEntity.spawn(actor, lease.abilityId(), PowerEffectEntity.ARC, start, second.getEyePosition(), .1f, 12);
        }
        return true;
    }

    /** One actual incoming owner attack can spend an already interposed original bear's real native health. */
    public float intercept(DamageSource damage, float incoming) {
        if (!monarch.equals("evolution") || !live() || redirecting || !Float.isFinite(incoming) || incoming <= 0
                || damage == null || damage.is(DamageTypeTags.IS_EXPLOSION) || damage.is(DamageTypeTags.IS_FIRE)
                || damage.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !(damage.getEntity() instanceof LivingEntity attacker) || !hostile(attacker)) return 0;
        var direct = damage.getDirectEntity();
        if (direct != attacker && !(direct instanceof Projectile)) return 0;
        observedThreat = attacker; threatUntil = level.getGameTime() + 40;
        if (!complete() || !allowance.interpositionReady()) return 0;
        Vec3 start = direct instanceof Projectile ? direct.position() : attacker.getEyePosition();
        Vec3 end = actor.getBoundingBox().getCenter();
        var guard = bodies.stream().filter(this::body).filter(unit -> actor.distanceToSqr(unit) <= 9)
                .filter(unit -> MonarchRetainers.boundDeployment(actor, unit, lease).orElseThrow().entityType().equals("minecraft:polar_bear"))
                .filter(unit -> !unit.getBoundingBox().contains(start) && unit.getBoundingBox().inflate(.15).clip(start, end).isPresent())
                .filter(unit -> PowerCombat.hasLoadedLineOfSight(attacker, unit) && PowerCombat.hasLoadedLineOfSight(unit, actor))
                .min(Comparator.comparingDouble(unit -> unit.position().distanceToSqr(start))).orElse(null);
        if (guard == null) return 0;
        float before = guard.getHealth() + guard.getAbsorptionAmount();
        float quoted = MonarchArmyAuthorityRules.redirect(incoming, before);
        if (quoted <= 0 || !allowance.interpose()) return 0;
        redirecting = true;
        try {
            if (!guard.hurt(damage, quoted)) return 0;
        } finally { redirecting = false; }
        float blocked = MonarchArmyAuthorityRules.confirmed(quoted, before, guard.getHealth() + guard.getAbsorptionAmount());
        if (blocked > 0 && live()) PowerMasteryEvents.defended(actor, attacker, lease, MasteryEvidence.Kind.INTERCEPT, blocked);
        return blocked;
    }

    private record Transform(LivingEntity entity, Vec3 position, Vec3 motion, float fall, float yaw, float pitch) {
        static Transform capture(LivingEntity entity) {
            return new Transform(entity, entity.position(), entity.getDeltaMovement(), entity.fallDistance, entity.getYRot(), entity.getXRot());
        }
        Transform movedTo(Vec3 destination) { return new Transform(entity, destination, Vec3.ZERO, 0, yaw, pitch); }
        boolean unchanged(ServerLevel level) {
            return entity.level() == level && entity.isAlive() && !entity.isRemoved() && level.getEntity(entity.getUUID()) == entity
                    && entity.position().equals(position) && entity.getDeltaMovement().equals(motion)
                    && entity.fallDistance == fall && entity.getYRot() == yaw && entity.getXRot() == pitch;
        }
    }
    private boolean travelReady(LivingEntity traveler, Vec3 destination) {
        return (traveler == actor || body(traveler)) && traveler.level() == level && !traveler.isPassenger() && !traveler.isVehicle()
                && !PowerOperations.externalMotionBlocked(traveler) && !PowerOperations.suppressed(traveler)
                && !TournamentSuppression.limited(traveler) && traveler.fallDistance <= .5f
                && PowerTargets.standable(traveler, traveler.position()) && PowerTargets.standable(traveler, destination)
                && level.getWorldBorder().isWithinBounds(traveler.getBoundingBox().move(destination.subtract(traveler.position())))
                && !SansSpatialFields.blocksTeleport(actor, traveler, destination, lease);
    }
    private boolean permit(LivingEntity traveler, Vec3 destination) {
        if (!travelReady(traveler, destination)) return false;
        var event = NeoForge.EVENT_BUS.post(new EntityTeleportEvent(traveler, destination.x, destination.y, destination.z));
        return !event.isCanceled() && event.getTarget().distanceToSqr(destination) < .00001;
    }
    private boolean interchange(LivingEntity first, LivingEntity second, boolean member) {
        if (moving || !live() || member && !complete() || first == second || !PowerCombat.hasLoadedLineOfSight(first, second)) return false;
        var a = Transform.capture(first); var b = Transform.capture(second);
        moving = true;
        try {
            // Both native event vetoes and every original transform are checked before either entity moves.
            if (!permit(first, b.position()) || !permit(second, a.position()) || !a.unchanged(level) || !b.unchanged(level)
                    || !live() || member && !complete() || !travelReady(first, b.position()) || !travelReady(second, a.position())) return false;
            if (!(member ? allowance.memberExchange() : allowance.ownerExchange())) return false;
            relocate(first, b.position());
            var ownFirst = a.movedTo(b.position());
            if (!ownFirst.unchanged(level) || !b.unchanged(level)) { rollback(a, ownFirst); return false; }
            relocate(second, a.position());
            var ownSecond = b.movedTo(a.position());
            if (!ownFirst.unchanged(level) || !ownSecond.unchanged(level)) {
                rollback(b, ownSecond); rollback(a, ownFirst); return false;
            }
            if (first == actor) PowerMasteryEvents.teleported(actor, a.position(), b.position(), lease);
            PowerEffectEntity.spawn(actor, lease.abilityId(), PowerEffectEntity.PORTAL, a.position(), a.position().add(0, 2, 0), .8f, 15);
            PowerEffectEntity.spawn(actor, lease.abilityId(), PowerEffectEntity.PORTAL, b.position(), b.position().add(0, 2, 0), .8f, 15);
            return true;
        } finally { moving = false; }
    }
    private static void relocate(LivingEntity traveler, Vec3 destination) {
        if (traveler instanceof ServerPlayer player)
            player.connection.teleport(destination.x, destination.y, destination.z, player.getYRot(), player.getXRot());
        else traveler.teleportTo(destination.x, destination.y, destination.z);
        traveler.setDeltaMovement(Vec3.ZERO); traveler.fallDistance = 0; traveler.hurtMarked = true;
    }
    private void rollback(Transform original, Transform ownMove) {
        // Never overwrite a server/plugin move that changed any of the transformation we just applied.
        if (!ownMove.unchanged(level) || !PowerTargets.standable(original.entity(), original.position())
                || PowerOperations.externalMotionBlocked(original.entity()) || PowerOperations.suppressed(original.entity())
                || SansSpatialFields.blocksTeleport(actor, original.entity(), original.position(), lease)) return;
        var event = NeoForge.EVENT_BUS.post(new EntityTeleportEvent(original.entity(), original.position().x, original.position().y, original.position().z));
        if (event.isCanceled() || event.getTarget().distanceToSqr(original.position()) >= .00001 || !ownMove.unchanged(level)) return;
        relocate(original.entity(), original.position());
        original.entity().setDeltaMovement(original.motion()); original.entity().fallDistance = original.fall();
    }

    public boolean completeAtAdmission() { return completeAtAdmission; }
    public int pulses(int member) { return allowance.pulseCount(member); }
    public boolean ownerExchangeRemaining() { return allowance.ownerExchangeReady(); }
    public boolean memberExchangeRemaining() { return allowance.memberExchangeReady(); }
    public boolean interpositionRemaining() { return allowance.interpositionReady(); }
    public boolean cleaveRemaining(int member) { return allowance.cleaveReady(member); }
    public void close() { closed = true; observedThreat = null; allowance.close(); }
}
