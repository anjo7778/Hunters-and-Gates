package com.huntersandgates.families.ki;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** One interruptible charge followed by a clipped lance or travelling spiral. Unsaved. */
public final class KiWave extends LeasedFamilyController {
    private static final EntityDataAccessor<Float> DX = SynchedEntityData.defineId(KiWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DY = SynchedEntityData.defineId(KiWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DZ = SynchedEntityData.defineId(KiWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LENGTH = SynchedEntityData.defineId(KiWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(KiWave.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CHARGE = SynchedEntityData.defineId(KiWave.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SPIRAL = SynchedEntityData.defineId(KiWave.class, EntityDataSerializers.BOOLEAN);
    private final HashSet<UUID> victims = new HashSet<>();
    private int hurtStamp;
    private DamageSource previousDamage;
    private float previousVitals;
    private boolean released;
    public KiWave(EntityType<? extends KiWave> type, Level level) { super(type, level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {
        builder.define(DX, 0f); builder.define(DY, 0f); builder.define(DZ, 1f);
        builder.define(LENGTH, 0f); builder.define(AGE, 0); builder.define(CHARGE, 16); builder.define(SPIRAL, false);
    }
    @Override protected boolean initialize(FamilyExecution execution) {
        entityData.set(CHARGE, execution.step().integer("charge_ticks", 16));
        entityData.set(SPIRAL, execution.step().text("mode", "").equals("spiral"));
        hurtStamp = execution.actor().getLastHurtByMobTimestamp();
        previousDamage = execution.actor().getLastDamageSource();
        previousVitals = execution.actor().getHealth() + execution.actor().getAbsorptionAmount();
        aim(execution);
        return length() >= 1;
    }
    private void aim(FamilyExecution execution) {
        Vec3 direction = PowerTargets.aim(execution.actor()).normalize();
        setPos(execution.actor().getEyePosition().add(direction.scale(.7)));
        entityData.set(DX, (float) direction.x); entityData.set(DY, (float) direction.y); entityData.set(DZ, (float) direction.z);
        clip(execution);
    }
    private void clip(FamilyExecution execution) {
        double available = 0;
        double terrain = PowerCombat.blockedEnd(execution.level(), execution.actor(), position(),
                position().add(direction().scale(execution.step().number("range", 24)))).distanceTo(position());
        // Check every finite half-block cell before collision queries; never load a chunk.
        for (double distance = .25; distance <= terrain; distance += .25) {
            Vec3 point = position().add(direction().scale(distance));
            double width = spiral() ? .25 : .08;
            if (!execution.loaded(new AABB(point.subtract(width, width, width), point.add(width, width, width)))) break;
            available = distance;
        }
        entityData.set(LENGTH, (float) available);
    }
    @Override protected void serverTick(FamilyExecution execution, int age) {
        entityData.set(AGE, age);
        if (!released) {
            var damage = execution.actor().getLastDamageSource();
            float vitals = execution.actor().getHealth() + execution.actor().getAbsorptionAmount();
            if (vitals < previousVitals && damage != null && damage.getEntity() instanceof LivingEntity attacker
                    && (damage != previousDamage || execution.actor().getLastHurtByMobTimestamp() != hurtStamp)
                    && NativeHunterAccess.isValidTarget(execution.actor(), attacker)) { discard(); return; }
            previousDamage = damage; previousVitals = vitals;
            hurtStamp = execution.actor().getLastHurtByMobTimestamp();
            aim(execution); // Walking and aiming remain available during charge.
            if (age < chargeTicks()) return;
            released = true;
            execution.level().playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, .65f, spiral() ? .75f : 1.3f);
        }
        clip(execution); // A newly placed obstruction also clips an already released trajectory.
        if (!spiral()) {
            if (age == chargeTicks()) strike(execution, position(), position().add(direction().scale(length())), .12, 3);
            if (age >= chargeTicks() + 30) discard();
            return;
        }
        int flight = age - chargeTicks();
        double previous = Math.max(0, (flight - 1) * .7), head = Math.min(length(), flight * .7);
        if (previous < length()) strike(execution, position().add(direction().scale(previous)),
                position().add(direction().scale(head)), .6, 8);
        if (flight * .7 > length() + 3) discard();
    }
    private void strike(FamilyExecution execution, Vec3 from, Vec3 to, double radius, int cap) {
        for (var target : execution.hostiles(24, 16)) {
            if (victims.size() >= cap) break;
            AABB body = target.getBoundingBox().inflate(radius);
            if (!victims.contains(target.getUUID()) && (body.contains(from) || body.clip(from, to).isPresent())
                    && execution.hit(target, execution.step().number("damage", 0))) victims.add(target.getUUID());
        }
    }
    public Vec3 direction() { return new Vec3(entityData.get(DX), entityData.get(DY), entityData.get(DZ)).normalize(); }
    public float length() { return entityData.get(LENGTH); }
    public int visualAge() { return entityData.get(AGE); }
    public int chargeTicks() { return entityData.get(CHARGE); }
    public boolean spiral() { return entityData.get(SPIRAL); }
    public int hits() { return victims.size(); }
}
