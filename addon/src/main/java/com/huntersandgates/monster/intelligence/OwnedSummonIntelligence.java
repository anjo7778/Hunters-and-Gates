package com.huntersandgates.monster.intelligence;

import com.huntersandgates.monster.intelligence.model.CognitionTraits;
import com.huntersandgates.monster.intelligence.model.Decision;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.MonsterMind;
import com.huntersandgates.monster.intelligence.model.Observation;
import com.huntersandgates.monster.intelligence.model.TacticalContext;
import com.huntersandgates.monster.intelligence.model.TacticalContext.Action;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.power.PowerCombat;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * A paid summon lease owns this transient planning object. No global cache, saved
 * population, goals, attacks, attribute changes or lifetime extensions live here.
 * PowerRuntime remains the only owner of its summons' movement and paid effects.
 */
public final class OwnedSummonIntelligence {
    public record Plan(LivingEntity target, Vec3 destination, Vec3 lookAt, Action action,
            double stopDistanceSquared) {}
    public record Snapshot(UUID identity, long learnedExposures, int opponentCount,
            int receiptCount, Action lastAction, String reason) {}
    private record Senses(String species, double range, double fieldOfView, boolean nightVision) {}
    private record Warning(MonsterIntelligenceRuntime.VisibleThreat threat, long noticed) {}
    private static final int MAX_SUMMONS = 4;
    private static final int OWNER_MEMORY_TICKS = 120;
    private final UUID ownerId;
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    private static final class Entry {
        final LivingEntity body;
        final Senses senses;
        final MonsterMind mind;
        final int slot;
        Vec3 lastOwner, lastOwnerEye;
        long ownerSeen, nextDecision;
        float lastHealth;
        UUID lastTarget;
        Warning warning;
        Decision decision;
        Vec3 tacticalDestination;
        Entry(LivingEntity owner, LivingEntity body, Senses senses, int slot, long now) {
            this.body = body; this.senses = senses; this.slot = slot;
            this.mind = new MonsterMind(body.getUUID(), CognitionTraits.forSpecies(senses.species(), body.getUUID(), false));
            // Creation conveys one local formation order. It does not track the owner afterward.
            this.lastOwner = owner.position(); this.lastOwnerEye = owner.getEyePosition();
            this.ownerSeen = now; this.lastHealth = body.getHealth();
        }
    }

    public OwnedSummonIntelligence(LivingEntity owner, List<LivingEntity> summons) {
        if (summons.size() > MAX_SUMMONS) throw new IllegalArgumentException("Too many summon minds in one lease");
        ownerId = owner.getUUID();
        long now = clock(owner);
        for (int slot = 0; slot < summons.size(); slot++) {
            LivingEntity body = summons.get(slot);
            Senses senses = senses(body);
            if (senses != null && owned(owner, body))
                entries.put(body.getUUID(), new Entry(owner, body, senses, slot, now));
        }
    }

    /** Only reviewed bodies receive this coordinator; newer native controllers keep ownership. */
    public boolean supports(LivingEntity pet) {
        Entry entry = entries.get(pet.getUUID());
        return entry != null && entry.body == pet;
    }

    public Optional<Snapshot> snapshot(UUID petId) {
        Entry entry = entries.get(petId);
        if (entry == null || !entry.body.isAlive() || entry.body.isRemoved()) return Optional.empty();
        return Optional.of(new Snapshot(petId, entry.mind.learnedExposures(), entry.mind.opponentCount(),
                entry.mind.receiptCount(), entry.decision == null ? Action.CONTINUE_NATIVE : entry.decision.action(),
                entry.decision == null ? "new_paid_summon" : entry.decision.reason()));
    }
    public void retire(UUID petId) { entries.remove(petId); }
    public void clear() { entries.clear(); }

    /** Candidates have already passed the existing summoner's target policy and range limits. */
    public Plan plan(LivingEntity owner, LivingEntity pet, List<LivingEntity> eligible, String mode) {
        Entry entry = entries.get(pet.getUUID());
        if (entry == null || entry.body != pet || !ownerId.equals(owner.getUUID()) || !owned(owner, pet))
            return new Plan(null, pet.position(), pet.getEyePosition(), Action.CONTINUE_NATIVE, 0);
        long now = clock(pet);
        var level = (ServerLevel) pet.level();
        var saved = MonsterIntelligenceRuntime.data(level);
        if (!saved.healthy(level.getServer().overworld().getSeed()) || !saved.enabled()) {
            // The switch restores the existing scripted target/follow policy and does not train a mind.
            LivingEntity original = eligible.stream().limit(8).filter(candidate -> candidate.distanceToSqr(pet) < 100
                    && PowerCombat.hasLoadedLineOfSight(pet, candidate)).findFirst().orElse(null);
            Vec3 goal = original != null && !mode.equals("healer") ? original.position() : owner.position().add(1, 0, 1);
            return new Plan(original, goal, original == null ? owner.getEyePosition() : original.getEyePosition(),
                    Action.CONTINUE_NATIVE, 3);
        }
        LivingEntity target = eligible.stream().limit(8)
                .filter(candidate -> candidate.distanceToSqr(pet) < 100 && canSee(entry, candidate))
                .findFirst().orElse(null);
        boolean healer = mode.equals("healer"), ranged = mode.equals("ranged");
        boolean ownerVisible = canSee(entry, owner);
        if (ownerVisible) { entry.lastOwner = owner.position(); entry.lastOwnerEye = owner.getEyePosition(); entry.ownerSeen = now; }
        boolean remembersOwner = now >= entry.ownerSeen && now - entry.ownerSeen <= OWNER_MEMORY_TICKS;
        Vec3 formation = remembersOwner ? formation(entry.lastOwner, entry.slot) : pet.position();
        Vec3 destination = target == null || healer ? formation : attackPosition(pet, target, entry.slot, ranged);
        Vec3 lookAt = target != null ? target.getEyePosition()
                : remembersOwner ? entry.lastOwnerEye : pet.getEyePosition().add(pet.getLookAngle());
        var configured = saved.settings();
        var settings = new IntelligenceSettings(configured.sophistication(), IntelligenceSettings.Retention.ENCOUNTER,
                4, 4, 32, 1, Math.max(5, configured.decisionIntervalTicks()), 16, 1);
        if (now >= entry.nextDecision) {
            entry.nextDecision = now + settings.decisionIntervalTicks();
            decide(entry, owner, target, ranged, healer, ownerVisible, settings, now);
        }
        if (target == null && entry.lastTarget != null && !healer) {
            var memory = entry.mind.target(entry.lastTarget, now, settings);
            if (memory.isPresent() && remembersOwner
                    && vector(memory.orElseThrow().position()).distanceToSqr(entry.lastOwner) <= 144)
                destination = vector(memory.orElseThrow().position());
        }
        Action action = entry.decision == null ? Action.CONTINUE_NATIVE : entry.decision.action();
        if (entry.tacticalDestination != null && !locked(pet)) destination = entry.tacticalDestination;
        if (locked(pet)) destination = pet.position();
        double stop = action == Action.DODGE || action == Action.TAKE_COVER || action == Action.KITE
                || action == Action.RETREAT || action == Action.PROTECT_ALLY || ranged ? .3 : 3;
        return new Plan(target, destination, lookAt, action, stop);
    }

    private void decide(Entry entry, LivingEntity owner, LivingEntity target, boolean ranged, boolean healer,
            boolean ownerVisible, IntelligenceSettings settings, long now) {
        LivingEntity pet = entry.body;
        entry.mind.advance(now, settings);
        if (pet.getHealth() < entry.lastHealth) {
            UUID event = UUID.nameUUIDFromBytes((pet.getUUID() + ":felt_damage:" + now).getBytes(StandardCharsets.UTF_8));
            entry.mind.observe(new Observation(event, null, pet.getUUID(), "felt_damage", Observation.Sense.DAMAGE,
                    Observation.Outcome.HIT, now, point(pet.position()), .7), now, settings);
        }
        entry.lastHealth = pet.getHealth();
        if (target != null) {
            // plan admitted this body through the summon's actual loaded sight.
            // Durable native identities survive a guard/Hunter reprojection.
            entry.lastTarget = MonsterIntelligenceRuntime.observedIdentity(target);
            entry.mind.refreshTarget(new MonsterMind.TargetMemory(entry.lastTarget, point(target.position()), now,
                    Observation.Sense.VISUAL, .95, pet.getUUID()), now, settings);
        }
        if (entry.warning != null && entry.warning.threat().fireAt() < now) entry.warning = null;
        for (var threat : MonsterIntelligenceRuntime.visibleThreats(pet, entry.senses.range(),
                entry.senses.fieldOfView(), entry.senses.nightVision())) {
            entry.mind.observe(new Observation(threat.eventId(), threat.opponentId(), pet.getUUID(), threat.cue(),
                    Observation.Sense.VISUAL, Observation.Outcome.SEEN, now, point(threat.opponentPosition()), .85), now, settings);
            if (threat.fireAt() >= now && threatens(pet, threat)) {
                long noticed = entry.warning != null && entry.warning.threat().eventId().equals(threat.eventId())
                        ? entry.warning.noticed() : now;
                if (entry.warning == null || threat.fireAt() <= entry.warning.threat().fireAt())
                    entry.warning = new Warning(threat, noticed);
            }
        }
        var destinations = new EnumMap<Action, Vec3>(Action.class);
        var actions = EnumSet.of(Action.CONTINUE_NATIVE, Action.OBSERVE);
        boolean controlled = locked(pet);
        if (!controlled) {
            if (target != null) {
                Vec3 away = pet.position().subtract(target.position()).multiply(1, 0, 1).normalize();
                add(pet, destinations, actions, Action.RETREAT, pet.position().add(away.scale(3)));
                if (ranged) add(pet, destinations, actions, Action.KITE, pet.position().add(away.scale(2.5)));
                if (!healer && ownerVisible && owner.getHealth() < owner.getMaxHealth() * .4)
                    add(pet, destinations, actions, Action.PROTECT_ALLY, owner.position().lerp(target.position(), .3));
            }
            if (entry.warning != null) {
                var threat = entry.warning.threat();
                Vec3 side = new Vec3(-threat.direction().z, 0, threat.direction().x).normalize();
                double sign = entry.slot % 2 == 0 ? 1 : -1;
                if (!add(pet, destinations, actions, Action.DODGE, pet.position().add(side.scale(2.5 * sign))))
                    add(pet, destinations, actions, Action.DODGE, pet.position().add(side.scale(-2.5 * sign)));
                for (Vec3 offset : List.of(side.scale(3), side.scale(-3))) {
                    Vec3 candidate = pet.position().add(offset), eye = candidate.add(0, pet.getEyeHeight(), 0);
                    if (PowerCombat.blockedEnd((ServerLevel) pet.level(), pet, threat.origin(), eye).distanceToSqr(eye) > .25
                            && add(pet, destinations, actions, Action.TAKE_COVER, candidate)) break;
                }
            }
        }
        UUID known = entry.lastTarget;
        double distance = target == null ? 0 : pet.distanceTo(target);
        var context = TacticalContext.builder(now).target(known, target != null, false, distance).actions(actions)
                .condition(Math.clamp(pet.getHealth() / Math.max(1, pet.getMaxHealth()), 0, 1), 1)
                .reach(2.5).numbers(ownerVisible ? 1 : 0, target == null ? 0 : 1)
                .allyInDanger(ownerVisible && owner.getHealth() < owner.getMaxHealth() * .4)
                .committedUntil(controlled ? now + 1 : 0);
        if (entry.warning != null) {
            var warning = entry.warning;
            context.threat(new TacticalContext.Threat(warning.threat().cue(), warning.noticed(),
                    (int) Math.clamp(warning.threat().fireAt() - warning.noticed(), 0, 2400),
                    threatens(pet, warning.threat()), false, false, controlled));
        }
        entry.decision = entry.mind.decide(context.build(), settings);
        entry.tacticalDestination = destinations.get(entry.decision.action());
    }

    private static boolean add(LivingEntity pet, Map<Action, Vec3> destinations, EnumSet<Action> actions,
            Action action, Vec3 destination) {
        Vec3 delta = destination.subtract(pet.position());
        if (delta.lengthSqr() < .01 || !safeStep(pet, delta.normalize().scale(.18))) return false;
        destinations.put(action, destination); actions.add(action); return true;
    }

    /** Each actual step is rechecked by the scripted movement owner; no path or chunk is generated here. */
    public static boolean safeStep(LivingEntity pet, Vec3 motion) {
        if (!(pet.level() instanceof ServerLevel level) || locked(pet) || !Double.isFinite(motion.x)
                || !Double.isFinite(motion.y) || !Double.isFinite(motion.z) || motion.lengthSqr() > .180001 * .180001)
            return false;
        Vec3 move = pet.isNoGravity() ? motion : motion.multiply(1, 0, 1);
        var body = pet.getBoundingBox().move(move);
        if (!PowerCombat.isLoadedAndUnobstructed(level, pet, body) || level.containsAnyLiquid(body)) return false;
        if (pet.isNoGravity()) return true;
        BlockPos support = BlockPos.containing(pet.position().add(move).add(0, -.1, 0));
        // Native travel does not consume a NoAI body's horizontal contact
        // impulse. That impulse must not strand the paid movement owner when
        // the feet still touch real support. Preserve the impulse and flags;
        // actual vertical motion, hurt/control locks and airborne bodies deny.
        Vec3 momentum=pet.getDeltaMovement();
        boolean grounded = pet.onGround() || pet instanceof Mob mob && mob.isNoAi()
                && Double.isFinite(momentum.x)&&Double.isFinite(momentum.y)&&Double.isFinite(momentum.z)
                && Math.abs(momentum.y)<1.0e-8 && PowerCombat.hasLoadedBlockSupport(level, pet);
        return grounded && level.hasChunkAt(support)
                && level.getBlockState(support).isFaceSturdy(level, support, Direction.UP);
    }

    private static boolean locked(LivingEntity pet) {
        return !pet.isAlive() || pet.isRemoved() || pet.isPassenger() || pet.isUsingItem() || pet.swinging
                || pet.hurtTime > 0 || pet instanceof Mob mob && mob.isLeashed()
                || PowerOperations.movementControlled(pet);
    }
    private static boolean canSee(Entry entry, Entity target) {
        LivingEntity observer = entry.body;
        if (!(observer.level() instanceof ServerLevel level) || target == observer || target == null
                || target.level() != level || !target.isAlive() || target.isRemoved()
                || target.isInvisible() && !target.isCurrentlyGlowing() || !level.hasChunkAt(target.blockPosition())) return false;
        Vec3 start = observer.getEyePosition();
        Vec3 end = target instanceof LivingEntity living ? living.getEyePosition() : target.getBoundingBox().getCenter();
        double range = entry.senses.range();
        if (!entry.senses.nightVision() && level.getMaxLocalRawBrightness(target.blockPosition()) < 4) range *= .6;
        if (start.distanceToSqr(end) > range * range) return false;
        if (start.distanceToSqr(end) > .25 && Vec3.directionFromRotation(observer.getXRot(), observer.getYHeadRot())
                .dot(end.subtract(start).normalize()) < Math.cos(Math.toRadians(entry.senses.fieldOfView() / 2))) return false;
        return PowerCombat.blockedEnd(level, observer, start, end).distanceToSqr(end) < .0001;
    }
    private static boolean threatens(LivingEntity pet, MonsterIntelligenceRuntime.VisibleThreat threat) {
        Vec3 relative = pet.getBoundingBox().getCenter().subtract(threat.origin());
        double along = relative.dot(threat.direction());
        double radius = threat.radius() + pet.getBbWidth() / 2 + .2;
        return along >= 0 && along <= threat.range()
                && relative.subtract(threat.direction().scale(along)).lengthSqr() <= radius * radius;
    }
    private static Vec3 formation(Vec3 owner, int slot) {
        return owner.add(slot % 2 == 0 ? -1.8 : 1.8, 0, slot < 2 ? 1.8 : -1.8);
    }
    private static Vec3 attackPosition(LivingEntity pet, LivingEntity target, int slot, boolean ranged) {
        Vec3 away = pet.position().subtract(target.position()).multiply(1, 0, 1).normalize();
        if (away.lengthSqr() < .01) away = new Vec3(0, 0, 1);
        Vec3 side = new Vec3(-away.z, 0, away.x).scale((slot % 2 == 0 ? -1 : 1) * .65);
        return target.position().add(away.scale(ranged ? 5.5 : .3)).add(side);
    }
    private static boolean owned(LivingEntity owner, LivingEntity pet) {
        return owner.isAlive() && pet.isAlive() && !pet.isRemoved() && owner.level() == pet.level()
                && pet.getPersistentData().getBoolean("huntersgates_temporary_summon")
                && owner.getUUID().toString().equals(pet.getPersistentData().getString("huntersgates_summoner"));
    }
    private static Senses senses(LivingEntity pet) {
        return switch (BuiltInRegistries.ENTITY_TYPE.getKey(pet.getType()).toString()) {
            case "minecraft:wolf" -> new Senses("beast", 16, 160, true);
            case "minecraft:skeleton" -> new Senses("undead", 16, 140, true);
            case "minecraft:iron_golem" -> new Senses("golem", 14, 130, false);
            case "minecraft:phantom" -> new Senses("beast", 16, 160, true);
            case "minecraft:allay" -> new Senses("goblin", 16, 160, false);
            case "minecraft:armor_stand" -> new Senses("golem", 12, 120, false);
            default -> null;
        };
    }
    private static long clock(LivingEntity pet) {
        return pet.level() instanceof ServerLevel level ? level.getServer().overworld().getGameTime() : 0;
    }
    private static Observation.Point point(Vec3 value) { return new Observation.Point(value.x, value.y, value.z); }
    private static Vec3 vector(Observation.Point value) { return new Vec3(value.x(), value.y(), value.z()); }
}
