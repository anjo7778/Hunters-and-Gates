package com.huntersandgates.entity;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Short-lived server-authoritative magical constructs. Native item models supply
 * prototype visuals; no player skeleton or weapon animation is replaced.
 */
public final class PowerConstructEntity extends Entity {
    public static final int BONE = 0;
    public static final int SWORD = 1;
    public static final int BLASTER = 2;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(PowerConstructEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(PowerConstructEntity.class, EntityDataSerializers.BOOLEAN);
    private UUID ownerId;
    private UUID castSession;
    private float damage;
    private int age;
    private int slot;
    private Vec3 aim = new Vec3(0, 0, 1);

    public PowerConstructEntity(EntityType<? extends PowerConstructEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static PowerConstructEntity create(ServerPlayer owner, int kind, Vec3 position, Vec3 aim, float damage, int slot) {
        PowerConstructEntity entity = new PowerConstructEntity(PowerEntities.CONSTRUCT.get(), owner.serverLevel());
        entity.ownerId = owner.getUUID();
        entity.castSession = PowerCombat.castSession(owner);
        entity.entityData.set(KIND, kind);
        entity.damage = damage;
        entity.slot = slot;
        entity.aim = aim.normalize();
        entity.setPos(position);
        entity.face(entity.aim);
        if (kind == BONE) {
            entity.entityData.set(FLYING, true);
            entity.setDeltaMovement(entity.aim.scale(1.1));
        }
        return entity;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, BONE);
        builder.define(FLYING, false);
    }

    public int kind() { return entityData.get(KIND); }
    public boolean flying() { return entityData.get(FLYING); }
    public boolean ownedBy(ServerPlayer player) { return player.getUUID().equals(ownerId); }
    public ItemStack visualItem() {
        return new ItemStack(switch (kind()) {
            case SWORD -> Items.IRON_SWORD;
            case BLASTER -> Items.SKELETON_SKULL;
            default -> Items.BONE;
        });
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        age++;
        Entity owner = ownerId == null ? null : level.getEntity(ownerId);
        if (!(owner instanceof ServerPlayer player) || !PowerCombat.eligible(player,
                kind() == SWORD ? PowerFamily.SPIRIT_ARSENAL : PowerFamily.SANS)
                || !PowerCombat.isCurrentSession(player, castSession) || age > 70) {
            discard();
            return;
        }
        if (kind() == BLASTER) {
            tickBlaster(level, player);
        } else if (kind() == SWORD && !flying()) {
            double angle = age * .10 + slot * Math.PI * 2 / 3;
            Vec3 eye = player.getEyePosition();
            Vec3 proposed = player.position().add(Math.cos(angle) * 1.15,
                    1.45 + Math.sin(age * .1) * .08, Math.sin(angle) * 1.15);
            Vec3 clipped = PowerCombat.blockedEnd(level, player, eye, proposed);
            if (clipped.distanceToSqr(proposed) > .0001) {
                clipped = clipped.add(eye.subtract(clipped).normalize().scale(.25));
            }
            // The ray checks a center point. Retract the whole visual/projectile
            // volume as well when its edge grazes a pane or another thin shape.
            Vec3 safeOrbit = null;
            for (int step = 0; step <= 8; step++) {
                Vec3 candidate = clipped.lerp(eye, step / 8.0);
                if (PowerCombat.isLoadedAndUnobstructed(level, player,
                        new AABB(candidate.subtract(.1, .1, .1), candidate.add(.1, .1, .1)))) {
                    safeOrbit = candidate;
                    break;
                }
            }
            if (safeOrbit == null) {
                discard();
                return;
            }
            setPos(safeOrbit);
            face(player.getLookAngle());
            if (age >= 16 + slot * 7) {
                // Aim is taken at release, so the player can direct the formation.
                aim = player.getLookAngle().normalize();
                setDeltaMovement(aim.scale(1.25));
                entityData.set(FLYING, true);
            }
        } else {
            tickProjectile(level, player);
        }
    }

    private void tickProjectile(ServerLevel level, ServerPlayer player) {
        Vec3 start = position();
        Vec3 fullEnd = start.add(getDeltaMovement());
        Vec3 end = PowerCombat.blockedEnd(level, this, start, fullEnd);
        LivingEntity hit = level.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(.4),
                        target -> NativeHunterAccess.isValidTarget(player, target)
                                && target.getBoundingBox().inflate(.18).clip(start, end).isPresent()
                                && clearLineTo(level, start, target))
                .stream().min(Comparator.comparingDouble(target -> target.getBoundingBox().inflate(.18)
                        .clip(start, end).orElse(end).distanceToSqr(start))).orElse(null);
        if (hit != null) {
            NativeHunterAccess.hurt(player, hit, damage);
            level.sendParticles(ParticleTypes.CRIT, hit.getX(), hit.getY() + .8, hit.getZ(), 6, .2, .3, .2, .03);
            discard();
            return;
        }
        setPos(end);
        face(getDeltaMovement());
        if (end.distanceToSqr(fullEnd) > .0001) { discard(); return; }
        if (age % 2 == 0) level.sendParticles(kind() == SWORD ? ParticleTypes.ENCHANT : ParticleTypes.END_ROD,
                getX(), getY(), getZ(), 1, .02, .02, .02, 0);
    }

    private void tickBlaster(ServerLevel level, ServerPlayer player) {
        if (age < 24) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 2, .18, .18, .18, .01);
        }
        if (age >= 24 && age <= 30) {
            Vec3 end = PowerCombat.blockedEnd(level, this, position(), position().add(aim.scale(24)));
            PowerCombat.particles(level, ParticleTypes.END_ROD, position(), end, 30);
            if (age == 24) {
                level.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, .6f, 1.8f);
                level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), end).inflate(.7),
                                target -> NativeHunterAccess.isValidTarget(player, target)
                                        && target.getBoundingBox().inflate(.45).clip(position(), end).isPresent()
                                        && clearLineTo(level, position(), target))
                        .stream().sorted(Comparator.comparingDouble(this::distanceToSqr)).limit(5)
                        .forEach(target -> NativeHunterAccess.hurt(player, target, damage));
            }
        }
        if (age > 30) discard();
    }

    private void face(Vec3 direction) {
        setYRot((float) (Mth.atan2(direction.x, direction.z) * 180 / Math.PI));
        setXRot((float) (-Mth.atan2(direction.y, Math.sqrt(direction.x * direction.x + direction.z * direction.z)) * 180 / Math.PI));
    }

    private boolean clearLineTo(ServerLevel level, Vec3 start, LivingEntity target) {
        // Inflated hit boxes must not let a target immediately behind a thin wall be hit.
        Vec3 point = target.getEyePosition();
        return PowerCombat.blockedEnd(level, this, start, point).distanceToSqr(point) < .0001;
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        // noSave() means no active casts are restored. Reject externally constructed saved entities too.
        ownerId = null;
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean isPickable() { return false; }
}
