package com.huntersandgates.monarch;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerCombat;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** Complete Creation Authority reconfigures one original material-paid guardian into an attackable interposition body. */
public final class CreationAuthorityConstruct {
    private final LivingEntity actor;
    private final ServerLevel level;
    private final PowerEngine.StepLease lease;
    private final List<LivingEntity> originals;
    private final boolean admitted;
    private boolean guarding, transferring, closed;
    private Vec3 station;

    private CreationAuthorityConstruct(LivingEntity actor, PowerEngine.StepLease lease, List<LivingEntity> originals) {
        this.actor = actor; this.lease = lease; level = (ServerLevel) actor.level(); this.originals = List.copyOf(originals);
        admitted = MonarchAuthorityTrials.completeQualified(actor);
    }

    public static CreationAuthorityConstruct create(LivingEntity actor, PowerEngine.StepLease lease, List<LivingEntity> originals) {
        return actor != null && actor.level() instanceof ServerLevel && lease != null
                && MonarchTechniques.CREATION_CONSTRUCT.equals(lease.abilityId()) && lease.step().type() == PowerCatalog.Operator.SUMMON
                && originals != null && originals.size() == 1 && MonarchAuthorityTrials.completeQualified(actor)
                ? new CreationAuthorityConstruct(actor, lease, originals) : null;
    }

    private boolean live() {
        return admitted && !closed && actor.level() == level && actor.isAlive() && !actor.isRemoved()
                && !com.huntersandgates.tournament.TournamentSuppression.limited(actor)
                && MonarchAuthorityTrials.completeQualified(actor) && PowerRuntime.ownsCreationAuthority(actor, lease, this);
    }

    private boolean body(LivingEntity body) {
        return live() && originals.contains(body) && body.isAlive() && !body.isRemoved() && body.level() == level
                && level.getEntity(body.getUUID()) == body && PowerRuntime.livePaidCreationGuardians(actor).contains(body)
                && actor.distanceToSqr(body) <= 256 && PowerCombat.hasLoadedLineOfSight(actor, body);
    }

    /** One conversion per paid body, preserving material cost, current health and original retirement. */
    public boolean guard() {
        if (!live() || guarding || originals.isEmpty()) return false;
        var body = originals.getFirst();
        if (!body(body) || !PowerTargets.standable(body, body.position())) return false;
        guarding = true; station = body.position();
        PowerEffectEntity.spawn(actor, lease.abilityId(), PowerEffectEntity.DOME,
                station, station.add(0, 2, 0), 1.2f, 20);
        return true;
    }

    public void tick() {
        if (!live()) { guarding = false; return; }
        if (!guarding && actor instanceof net.solocraft.entity.HunterEntity && actor.getHealth() < actor.getMaxHealth() * .5) guard();
    }

    public Vec3 goal(LivingEntity body, Vec3 ordinary) { return guarding && body(body) ? station : ordinary; }
    public boolean mayAttack(LivingEntity body) { return !guarding || !body(body); }

    /** Shares the original guardian's real health; no invisible shield or reserve is created. */
    public float intercept(LivingEntity patient, DamageSource damage, float incoming) {
        if (!guarding || transferring || !live() || !Float.isFinite(incoming) || incoming <= 0 || damage == null
                || damage.is(DamageTypeTags.IS_FIRE) || damage.is(DamageTypeTags.IS_EXPLOSION)
                || patient == null || !patient.isAlive() || patient.isRemoved() || patient.level() != level
                || originals.contains(patient) || !PowerTargets.ally(actor, patient)
                || !(damage.getEntity() instanceof LivingEntity attacker) || !NativeHunterAccess.isValidTarget(actor, attacker)) return 0;
        var body = originals.getFirst();
        var direct = damage.getDirectEntity();
        if (!body(body) || body.distanceToSqr(patient) > 16 || direct != attacker && !(direct instanceof Projectile)
                || !PowerCombat.hasLoadedLineOfSight(body, patient) || !PowerCombat.hasLoadedLineOfSight(attacker, body)) return 0;
        Vec3 start = direct instanceof Projectile ? new Vec3(direct.xo, direct.yo, direct.zo) : attacker.getEyePosition();
        Vec3 end = patient.getBoundingBox().getCenter();
        if (!Double.isFinite(start.lengthSqr()) || start.distanceToSqr(end) > 144
                || body.getBoundingBox().contains(start) || body.getBoundingBox().inflate(.25).clip(start, end).isEmpty()) return 0;
        float before = body.getHealth() + body.getAbsorptionAmount();
        float quoted = Math.min(6, Math.min(incoming * .5f, before));
        if (quoted <= 0) return 0;
        transferring = true;
        try { if (!body.hurt(damage, quoted)) return 0; }
        finally { transferring = false; }
        float actual = Math.min(quoted, Math.max(0, before - body.getHealth() - body.getAbsorptionAmount()));
        if (actual > 0) PowerEffectEntity.spawn(actor, lease.abilityId(), PowerEffectEntity.TETHER,
                body.getEyePosition(), patient.getEyePosition(), .12f, 10);
        return actual;
    }

    public void close() { closed = true; guarding = false; station = null; }
}
