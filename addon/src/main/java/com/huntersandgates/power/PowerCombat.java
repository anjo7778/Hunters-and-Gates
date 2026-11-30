package com.huntersandgates.power;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-owned temporary combat state. No second mana pool or XP progression. */
public final class PowerCombat {
    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();
    private static final ResourceLocation MANTLE = ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "lightning_mantle");

    private PowerCombat() {}

    private static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player, p -> new State(p.level().getGameTime()));
    }

    public static UUID castSession(ServerPlayer player) { return state(player).session; }

    public static boolean isCurrentSession(ServerPlayer player, UUID session) {
        State state = STATES.get(player);
        return state != null && state.session.equals(session);
    }

    public static boolean eligible(ServerPlayer player, PowerFamily family) {
        return player.isAlive() && !player.isSpectator() && !player.isRemoved()
                && NativeHunterAccess.isAwakened(player)
                && PowerProfiles.family(player).filter(family::equals).isPresent();
    }

    public static float damage(ServerPlayer player, float base) {
        // Uses SLR's effective stats, including its temporary stat adjustments.
        return (float) Math.min(1024.0, base + Math.sqrt(NativeHunterAccess.intelligence(player)) * 0.65);
    }

    public static void recordGuard(ServerPlayer player, float blockedDamage) {
        if (!eligible(player, PowerFamily.KINETIC) || !Float.isFinite(blockedDamage) || blockedDamage <= 0) return;
        State state = state(player);
        long now = player.level().getGameTime();
        // The same guard can surface through a native combat hook and a shield hook.
        // Conservatively credit at most one confirmed guard per game tick.
        if (state.lastGuardTick == now) return;
        state.lastGuardTick = now;
        state.charge.absorb(blockedDamage, true, now);
        player.displayClientMessage(Component.literal("Kinetic energy: "
                + Math.round(state.charge.amount(now)) + "/40"), true);
        player.serverLevel().sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1,
                player.getZ(), 8, .35, .45, .35, .05);
    }

    public static double kineticEnergy(ServerPlayer player) {
        return state(player).charge.amount(player.level().getGameTime());
    }

    public static boolean releaseKinetic(ServerPlayer player) {
        double stored = kineticEnergy(player);
        if (stored < 1) return false;
        Vec3 direction = player.getLookAngle().multiply(1, 0, 1).normalize();
        List<LivingEntity> targets = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(5.5), target -> NativeHunterAccess.isValidTarget(player, target)
                        && player.hasLineOfSight(target)
                        && target.position().subtract(player.position()).normalize().dot(direction) > .2);
        if (targets.isEmpty()) return false;
        double spent = state(player).charge.discharge(player.level().getGameTime());
        for (LivingEntity target : targets.stream().limit(8).toList()) {
            if (NativeHunterAccess.hurt(player, target, (float) (3 + spent * .65))) {
                target.knockback(.7, player.getX() - target.getX(), player.getZ() - target.getZ());
            }
        }
        for (int i = -5; i <= 5; i++) {
            Vec3 edge = player.position().add(0, .7, 0).add(direction.yRot(i * .12f).scale(5));
            particles(player.serverLevel(), ParticleTypes.CRIT, player.position().add(0, .7, 0), edge, 12);
        }
        sound(player, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .8f);
        return true;
    }

    public static void lightningMantle(ServerPlayer player) {
        clearMantle(player);
        player.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(
                new AttributeModifier(MANTLE, .15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        player.getAttribute(Attributes.ATTACK_DAMAGE).addTransientModifier(
                new AttributeModifier(MANTLE, .20, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        state(player).mantleUntil = player.level().getGameTime() + 160;
        sound(player, SoundEvents.LIGHTNING_BOLT_IMPACT, .45f);
    }

    public static boolean arcLightning(ServerPlayer player) {
        LivingEntity first = targetAlongLook(player, 18);
        if (first == null) return false;
        LivingEntity current = first;
        var hit = new java.util.HashSet<java.util.UUID>();
        Vec3 previous = player.getEyePosition();
        for (int chain = 0; chain < 3 && current != null; chain++) {
            hit.add(current.getUUID());
            particles(player.serverLevel(), ParticleTypes.ELECTRIC_SPARK, previous, current.getEyePosition(), 22);
            NativeHunterAccess.hurt(player, current, damage(player, 5) * (1f - chain * .2f));
            LivingEntity origin = current;
            previous = current.getEyePosition();
            current = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                            current.getBoundingBox().inflate(4), target -> !hit.contains(target.getUUID())
                                    && NativeHunterAccess.isValidTarget(player, target) && origin.hasLineOfSight(target))
                    .stream().min(Comparator.comparingDouble(origin::distanceToSqr)).orElse(null);
        }
        sound(player, SoundEvents.LIGHTNING_BOLT_IMPACT, .5f);
        return true;
    }

    public static LivingEntity targetAlongLook(ServerPlayer player, double range) {
        Vec3 start = player.getEyePosition();
        Vec3 end = blockedEnd(player.serverLevel(), player, start, start.add(player.getLookAngle().scale(range)));
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                        new AABB(start, end).inflate(.8), target -> NativeHunterAccess.isValidTarget(player, target)
                                && player.hasLineOfSight(target)
                                && target.getBoundingBox().inflate(.4).clip(start, end).isPresent())
                .stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    public static Vec3 blockedEnd(ServerLevel level, net.minecraft.world.entity.Entity context, Vec3 start, Vec3 end) {
        Vec3 safeEnd = start;
        int steps = Math.max(1, (int) Math.ceil(start.distanceTo(end) * 2));
        for (int step = 0; step <= steps; step++) {
            Vec3 point = start.lerp(end, step / (double) steps);
            if (!level.hasChunkAt(BlockPos.containing(point)) || point.y < level.getMinBuildHeight()
                    || point.y >= level.getMaxBuildHeight() || !level.getWorldBorder().isWithinBounds(BlockPos.containing(point))) break;
            safeEnd = point;
        }
        var hit = level.clip(new ClipContext(start, safeEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context));
        return hit.getType() == HitResult.Type.MISS ? safeEnd : hit.getLocation();
    }

    /** Finds a loaded, supported, unobstructed destination; never generates chunks. */
    public static Vec3 shortcutDestination(ServerPlayer player) {
        Vec3 forward = player.getLookAngle().multiply(1, 0, 1);
        if (forward.lengthSqr() < .001) return null;
        forward = forward.normalize();
        Vec3 eye = player.getEyePosition();
        Vec3 allowed = blockedEnd(player.serverLevel(), player, eye, eye.add(forward.scale(6)));
        double maxDistance = Math.min(6, eye.distanceTo(allowed) - .4);
        for (double distance = maxDistance; distance >= 1; distance -= .5) {
            Vec3 destination = player.position().add(forward.scale(distance));
            BlockPos feet = BlockPos.containing(destination);
            AABB box = player.getBoundingBox().move(destination.subtract(player.position())).deflate(.01);
            if (player.serverLevel().hasChunkAt(feet) && player.serverLevel().hasChunkAt(feet.above())
                    && player.serverLevel().getWorldBorder().isWithinBounds(box)
                    && player.serverLevel().noCollision(player, box)
                    && !player.serverLevel().containsAnyLiquid(box)
                    && player.serverLevel().getBlockState(feet.below()).isFaceSturdy(
                            player.serverLevel(), feet.below(), Direction.UP)) {
                return destination;
            }
        }
        return null;
    }

    public static boolean shortcut(ServerPlayer player) {
        Vec3 destination = shortcutDestination(player);
        if (destination == null) return false;
        particles(player.serverLevel(), ParticleTypes.PORTAL, player.position().add(0, 1, 0),
                destination.add(0, 1, 0), 18);
        player.connection.teleport(destination.x, destination.y, destination.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        sound(player, SoundEvents.ENDERMAN_TELEPORT, .5f);
        return true;
    }

    public static void particles(ServerLevel level, ParticleOptions type, Vec3 start, Vec3 end, int count) {
        for (int i = 0; i <= count; i++) {
            Vec3 point = start.lerp(end, i / (double) count);
            level.sendParticles(type, point.x, point.y, point.z, 1, .015, .015, .015, .01);
        }
    }

    public static void sound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume) {
        player.serverLevel().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, 1.1f);
    }

    public static void clear(ServerPlayer player) {
        clearMantle(player);
        STATES.remove(player);
    }

    private static void clearMantle(ServerPlayer player) {
        player.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(MANTLE);
        player.getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(MANTLE);
        State state = STATES.get(player);
        if (state != null) state.mantleUntil = 0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void shieldBlock(LivingShieldBlockEvent event) {
        if (!event.isCanceled() && event.getBlocked() && event.getEntity() instanceof ServerPlayer player) {
            recordGuard(player, event.getBlockedDamage());
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        State state = STATES.get(player);
        if (state == null) return;
        if (!player.isAlive() || player.isSpectator()) { clear(player); return; }
        if (state.mantleUntil > 0) {
            if (state.mantleUntil <= player.level().getGameTime() || !eligible(player, PowerFamily.LIGHTNING)) {
                clearMantle(player);
            } else if (player.tickCount % 8 == 0) {
                player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1,
                        player.getZ(), 5, .3, .65, .3, .02);
            }
        }
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer original) clear(original);
        if (event.getEntity() instanceof ServerPlayer replacement) clear(replacement);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { STATES.clear(); }

    private static final class State {
        final UUID session = UUID.randomUUID();
        final KineticCharge charge;
        long mantleUntil;
        long lastGuardTick = Long.MIN_VALUE;
        State(long now) { charge = KineticCharge.standard(now); }
    }
}
