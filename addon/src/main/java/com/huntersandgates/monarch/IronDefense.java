package com.huntersandgates.monarch;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.PowerMasteryEvents;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Extra responses of one original paid Rebuke. PowerRuntime owns the source, defense reserve and ticking. */
public final class IronDefense {
    private static final ThreadLocal<Boolean> COUNTERING = ThreadLocal.withInitial(() -> false);
    private final LivingEntity actor;
    private final ServerLevel level;
    private final PowerEngine.StepLease lease;
    private final IronDefenseRules impacts = new IronDefenseRules();
    private boolean closed;

    private IronDefense(LivingEntity actor, ServerLevel level, PowerEngine.StepLease lease) {
        this.actor = actor; this.level = level; this.lease = lease;
    }
    public static IronDefense create(LivingEntity actor, PowerEngine.StepLease lease) {
        if (actor == null || lease == null || !(actor.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !MonarchTechniques.IRON_REBUKE.equals(lease.abilityId())
                || lease.step().type() != PowerCatalog.Operator.BARRIER || !lease.step().text("mode", "").equals("monarch_iron")) return null;
        return new IronDefense(actor, level, lease);
    }
    /** Original dungeon bodies only. A copied instance tag, a stat threshold,
     * a projectile or a stale claim is insufficient for reinforced absorption. */
    public float guard(DamageSource source, float incoming, float spent) {
        if (!(actor instanceof net.minecraft.server.level.ServerPlayer owner)
                || incoming*MonarchCombatRules.IRON_MITIGATION<=spent || spent<=0 || !live()
                || !(source.getEntity() instanceof net.minecraft.world.entity.Mob mob)
                || source.getDirectEntity()!=mob || !mob.isAlive() || mob.isRemoved()
                || mob.level()!=level || level.getEntity(mob.getUUID())!=mob
                || !NativeHunterAccess.isValidTarget(actor,mob)) return spent;
        String raw=owner.getPersistentData().getString("slr_dungeon_instance");
        if(raw.length()!=36)return spent;
        java.util.UUID id;
        try { id=java.util.UUID.fromString(raw); } catch (IllegalArgumentException malformed) { return spent; }
        if(!id.toString().equals(raw))return spent;
        var run=net.solocraft.dungeon.runtime.DungeonInstanceSavedData.get(owner.server).getInstance(id).orElse(null);
        if(run==null || run.completed() || !level.dimension().equals(run.dimension())
                || !run.participants().contains(owner.getUUID())
                || run.encounters().stream().noneMatch(e->e.activated()&&!e.completed()&&e.trackedMobs().contains(mob.getUUID()))
                || MonarchEndgameQualification.earnedAuthority(owner).orElse(null)
                    !=com.huntersandgates.policy.AuthorityLedger.Stage.COMPLETE) return spent;
        return MonarchCombatRules.dungeonBlock(incoming,spent);
    }
    public static boolean countering() { return COUNTERING.get(); }
    private boolean live() {
        return !closed && actor.level() == level && PowerRuntime.ownsIronDefense(actor, lease, this);
    }
    private boolean hostile(LivingEntity target, double range) {
        return target != null && target.isAlive() && !target.isRemoved() && target.level() == level
                && actor.distanceToSqr(target) <= range * range && NativeHunterAccess.isValidTarget(actor, target)
                && PowerCombat.hasLoadedLineOfSight(actor, target);
    }

    /** A quote only: the runtime debits its existing reserve and records the actual prevented outcome. */
    public float protection(LivingEntity patient, DamageSource source, float incoming, double remainingReserve) {
        // An indirect projectile may arrive from a different direction than its shooter.
        // Only an actual direct attacker supplies the reviewed interposition geometry.
        if (source == null || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_FIRE)
                || !(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker) return 0;
        if (countering() || !live() || !MonarchIronDevelopment.has(actor, MonarchIronDevelopment.LIVING_RAMPART)
                || patient == null || patient == actor || !patient.isAlive() || patient.isRemoved() || patient.level() != level
                || !PowerTargets.ally(actor, patient) || attacker == null || !attacker.isAlive() || attacker.isRemoved()
                || attacker.level() != level || !NativeHunterAccess.isValidTarget(actor, attacker)
                || !PowerCombat.hasLoadedLineOfSight(actor, patient) || !PowerCombat.hasLoadedLineOfSight(actor, attacker)) return 0;
        var rayStart = attacker.getEyePosition();
        var rayEnd = patient.getEyePosition();
        var body = actor.getBoundingBox().inflate(.7, .4, .7);
        boolean crossed = body.contains(rayStart) || body.clip(rayStart, rayEnd).isPresent();
        return IronDefenseRules.interposed(actor.distanceToSqr(patient), attacker.distanceToSqr(actor),
                attacker.distanceToSqr(patient), crossed) ? IronDefenseRules.protection(incoming, remainingReserve) : 0;
    }

    /** Called only after the original damage event spent this source's defense reserve. No synthetic cast or reflection can fund it. */
    public void defended(LivingEntity attacker, double actuallyPrevented, boolean alliedProtection) {
        if (countering() || !live() || !MonarchIronDevelopment.has(actor, MonarchIronDevelopment.TEMPERED_COUNTER)
                || !hostile(attacker, IronDefenseRules.COUNTER_RANGE)) return;
        impacts.prevented(attacker.getUUID(), level.getGameTime(), actuallyPrevented);
    }

    /** Runs after positive original native weapon damage, preserving Epic Fight/WoM's actual attack and damage pipeline. */
    public void melee(LivingDamageEvent.Post event) {
        if (event == null || countering() || !live() || event.getNewDamage() <= 0
                || !Float.isFinite(event.getNewDamage()) || event.getSource().getEntity() != actor
                || event.getSource().getDirectEntity() != actor
                || !(event.getSource().is(DamageTypes.PLAYER_ATTACK) || event.getSource().is(DamageTypes.MOB_ATTACK))
                || !MonarchIronDevelopment.has(actor, MonarchIronDevelopment.TEMPERED_COUNTER)) return;
        tick();
        var target = event.getEntity();
        if (!live() || !hostile(target, IronDefenseRules.COUNTER_RANGE)) return;
        double impact = impacts.consume(target.getUUID(), level.getGameTime());
        if (impact <= 0) return;
        var before = target.getDeltaMovement();
        target.knockback(IronDefenseRules.counterForce(impact), actor.getX() - target.getX(), actor.getZ() - target.getZ());
        boolean moved = before.distanceToSqr(target.getDeltaMovement()) > 1.0e-8;
        PowerMasteryEvents.control(actor, target, lease, moved);
        PowerEffectEntity.spawn(actor, lease.abilityId(), PowerEffectEntity.BURST,
                target.position().add(0, .7, 0), target.getEyePosition(), .65f, 10);
        if (live() && MonarchIronDevelopment.has(actor, MonarchIronDevelopment.BREACH_COUNTER)) breach(target, impact);
    }

    private void breach(LivingEntity struck, double impact) {
        var candidates = new ArrayList<LivingEntity>();
        level.getEntities(EntityTypeTest.forClass(LivingEntity.class), struck.getBoundingBox().inflate(IronDefenseRules.BREACH_RANGE),
                target -> target != struck && target != actor && target.isAlive() && !target.isRemoved()
                        && struck.distanceToSqr(target) <= IronDefenseRules.BREACH_RANGE * IronDefenseRules.BREACH_RANGE
                        && NativeHunterAccess.isValidTarget(actor, target) && PowerCombat.hasLoadedLineOfSight(actor, target)
                        && PowerCombat.hasLoadedLineOfSight(struck, target), candidates, 8);
        var targets = candidates.stream().sorted(Comparator.comparingDouble(struck::distanceToSqr))
                .limit(IronDefenseRules.SECONDARY_TARGETS).toList();
        if (targets.isEmpty()) return;
        float each = (float) (IronDefenseRules.breachBudget(impact) / targets.size());
        boolean previous = COUNTERING.get();
        try {
            COUNTERING.set(true);
            for (var target : targets) {
                if (!live()) break;
                if (target.isAlive() && !target.isRemoved() && target.level() == level
                        && struck.distanceToSqr(target) <= IronDefenseRules.BREACH_RANGE * IronDefenseRules.BREACH_RANGE
                        && PowerCombat.hasLoadedLineOfSight(struck, target) && PowerCombat.hasLoadedLineOfSight(actor, target))
                    PowerTargets.hit(actor, target, each, lease.step(), lease);
            }
        } finally { COUNTERING.set(previous); }
    }

    public void tick() {
        if (!live()) { impacts.clear(); return; }
        impacts.tick(level.getGameTime());
        for (var id : impacts.aggressors()) {
            var found = level.getEntity(id);
            if (!(found instanceof LivingEntity target) || !hostile(target, IronDefenseRules.COUNTER_RANGE)) impacts.forget(id);
        }
    }
    public void close() { closed = true; impacts.clear(); }
}
