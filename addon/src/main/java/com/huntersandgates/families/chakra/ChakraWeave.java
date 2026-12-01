package com.huntersandgates.families.chakra;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.List;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Four data nodes at most. A severed strand releases its exact native control immediately. */
public final class ChakraWeave extends LeasedFamilyController {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(ChakraWeave.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(ChakraWeave.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(ChakraWeave.class, EntityDataSerializers.INT);
    private static final List<EntityDataAccessor<Integer>> TARGETS = List.of(
            SynchedEntityData.defineId(ChakraWeave.class, EntityDataSerializers.INT),
            SynchedEntityData.defineId(ChakraWeave.class, EntityDataSerializers.INT),
            SynchedEntityData.defineId(ChakraWeave.class, EntityDataSerializers.INT),
            SynchedEntityData.defineId(ChakraWeave.class, EntityDataSerializers.INT));
    private final LivingEntity[] targets = new LivingEntity[4];
    private final boolean[] claimed = new boolean[4];
    private int hits;
    public ChakraWeave(EntityType<? extends ChakraWeave> type, Level level) { super(type, level); }
    protected void defineFamilyData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, -1); builder.define(MODE, 0); builder.define(AGE, 0);
        TARGETS.forEach(key -> builder.define(key, -1));
    }
    protected boolean initialize(FamilyExecution execution) {
        String mode = execution.step().text("mode", "net");
        entityData.set(MODE, mode.equals("palm") ? 2 : mode.equals("lattice") ? 1 : 0);
        entityData.set(OWNER, execution.actor().getId());
        setPos(execution.actor().getEyePosition());
        int index = 0, limit = execution.step().integer("node_count", 1);
        for (var target : execution.hostiles(execution.step().number("range", 12), 16)) {
            if (index >= limit) break;
            if (!palm() && PowerOperations.externalMotionBlocked(target)) continue;
            Vec3 direction = target.getEyePosition().subtract(execution.actor().getEyePosition()).normalize();
            if (mode.equals("net") && direction.dot(PowerTargets.aim(execution.actor())) < .3
                    || palm() && direction.dot(PowerTargets.aim(execution.actor())) < .65) continue;
            targets[index] = target; entityData.set(TARGETS.get(index), target.getId()); index++;
        }
        // No controls or damage before world admission/native payment.
        return index > 0;
    }
    protected void serverTick(FamilyExecution execution, int age) {
        setPos(execution.actor().getEyePosition()); entityData.set(AGE, age);
        int live = 0;
        for (int i = 0; i < targets.length; i++) {
            var target = targets[i]; if (target == null) continue;
            boolean valid = target.isAlive() && target.level() == execution.level()
                    && NativeHunterAccess.isValidTarget(execution.actor(), target)
                    && execution.actor().distanceToSqr(target) <= Math.pow(execution.step().number("range", 12), 2)
                    && PowerCombat.hasLoadedLineOfSight(execution.actor(), target);
            if (palm()) {
                if (age == 6 && valid && target.getEyePosition().subtract(execution.actor().getEyePosition()).normalize()
                        .dot(PowerTargets.aim(execution.actor())) >= .65
                        && execution.hit(target, execution.step().number("damage", 0))) {
                    hits++;
                    execution.level().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
                            SoundSource.PLAYERS, .7f, 1.15f);
                }
                if (age >= 20) discard();
                continue;
            }
            boolean ownControl = PowerOperations.controlledBy(execution.actor(), target, "tether", execution.lease());
            // Revalidate every strand; never reassert a removed control or steal another source's binding.
            if (!valid || claimed[i] && !ownControl || !claimed[i] && PowerOperations.externalMotionBlocked(target)) {
                release(execution, i); continue;
            }
            if (!claimed[i]) {
                claimed[i] = execution.control(target, "tether", Math.max(1, execution.step().integer("duration_ticks", 80) - age));
                if (!claimed[i]) { release(execution, i); continue; }
            }
            live++;
        }
        if (!palm() && live == 0) discard();
    }
    private void release(FamilyExecution execution, int index) {
        PowerOperations.releaseControl(execution.actor(), targets[index], execution.lease());
        targets[index] = null; claimed[index] = false; entityData.set(TARGETS.get(index), -1);
    }
    protected void cleanup(FamilyExecution execution) {
        PowerOperations.releaseControls(execution.actor(), execution.lease());
    }
    public int bindings() { int count = 0; for (boolean bound : claimed) if (bound) count++; return count; }
    public int hits() { return hits; }
    public int visualAge() { return entityData.get(AGE); }
    public boolean palm() { return entityData.get(MODE) == 2; }
    public boolean lattice() { return entityData.get(MODE) == 1; }
    public Entity ownerEntity() { return level().getEntity(entityData.get(OWNER)); }
    public Entity targetEntity(int index) { return level().getEntity(entityData.get(TARGETS.get(index))); }
}
