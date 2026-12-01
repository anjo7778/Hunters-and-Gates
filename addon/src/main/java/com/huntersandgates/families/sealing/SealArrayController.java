package com.huntersandgates.families.sealing;

import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.solocraft.entity.HunterEntity;

/** One unsaved leased body; eight render-only anchors at most. No terrain edits. */
public final class SealArrayController extends LeasedFamilyController {
    private static final EntityDataAccessor<CompoundTag> NODES = SynchedEntityData.defineId(SealArrayController.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> ACTIVE = SynchedEntityData.defineId(SealArrayController.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SPENT = SynchedEntityData.defineId(SealArrayController.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> MODE = SynchedEntityData.defineId(SealArrayController.class, EntityDataSerializers.STRING);
    private final Map<Integer, LivingEntity> bindings = new HashMap<>();
    private final Set<UUID> claimed = new HashSet<>();
    private BlockPos[] supports;
    private SealScript script;
    private int confirmed;
    private long nextFocusTick;

    public SealArrayController(EntityType<? extends SealArrayController> type, Level level) { super(type, level); }
    protected void defineFamilyData(SynchedEntityData.Builder builder) {
        builder.define(NODES, new CompoundTag()); builder.define(ACTIVE, 0); builder.define(SPENT, 0); builder.define(MODE, "");
    }
    protected boolean initialize(FamilyExecution execution) {
        String mode = execution.step().text("mode", "");
        int count = SealingModule.MODES.getOrDefault(mode, 0);
        if (count == 0) return false;
        int[] parents = new int[count]; parents[0] = -1;
        for (int i = 1; i < count; i++) parents[i] = (i - 1) / 2;
        script = new SealScript(parents, mode.equals("living") ? 2 : 0);
        supports = new BlockPos[count];
        double heading = Math.atan2(-execution.actor().getLookAngle().x, execution.actor().getLookAngle().z);
        setPos(execution.actor().position().add(-Math.sin(heading) * 2.4, .04, Math.cos(heading) * 2.4));
        var data = new CompoundTag(); data.putInt("count", count);
        for (int i = 0; i < count; i++) {
            double angle = heading + Math.PI * 2 * i / count;
            Vec3 point = position().add(-Math.sin(angle) * 2, 0, Math.cos(angle) * 2);
            BlockPos support = BlockPos.containing(point).below();
            if (!execution.level().hasChunkAt(support) || !execution.level().getBlockState(support).isFaceSturdy(execution.level(), support, Direction.UP)) return false;
            Vec3 center = new Vec3(point.x, support.getY() + 1.04, point.z);
            if (!execution.loaded(new AABB(center.subtract(.12, .02, .12), center.add(.12, .12, .12)))) return false;
            supports[i] = support;
            data.putDouble("x" + i, center.x); data.putDouble("y" + i, center.y); data.putDouble("z" + i, center.z);
        }
        entityData.set(NODES, data); entityData.set(MODE, mode); sync();
        return mode.equals("prepared") || !execution.hostiles(8, 1).isEmpty();
    }

    public String mode() { return entityData.get(MODE); }
    public int activeMask() { return entityData.get(ACTIVE); }
    public int spentMask() { return entityData.get(SPENT); }
    public int confirmedBindings() { return confirmed; }
    public List<Vec3> nodes() {
        var data = entityData.get(NODES); int count = Math.max(0, Math.min(8, data.getInt("count")));
        var result = new ArrayList<Vec3>(count);
        for (int i = 0; i < count; i++) result.add(new Vec3(data.getDouble("x" + i), data.getDouble("y" + i), data.getDouble("z" + i)));
        return List.copyOf(result);
    }
    public BlockPos support(int index) { return supports[index]; }
    private void sync() { entityData.set(ACTIVE, script.activeMask()); entityData.set(SPENT, script.spentMask()); }

    public boolean reweave(FamilyExecution paid) {
        if (!leaseValid() || !mode().equals("living") || !paid.valid() || !ownedBy(paid.actor())
                || !paid.family().equals("sealing") || !paid.step().text("mode", "").equals("prepared")) return false;
        for (int i = 1; i < script.size(); i++) {
            var block = supports[i];
            if (paid.level().hasChunkAt(block) && paid.level().getBlockState(block).isFaceSturdy(paid.level(), block, Direction.UP) && script.repair(i)) {
                sync(); return true;
            }
        }
        return false;
    }

    protected void serverTick(FamilyExecution execution, int age) {
        if (age % 5 != 0) return;
        var points = nodes();
        for (int i = 0; i < supports.length; i++) {
            BlockPos block = supports[i]; Vec3 point = points.get(i);
            if (script.active(i) && (!execution.level().hasChunkAt(block)
                    || !execution.level().getBlockState(block).isFaceSturdy(execution.level(), block, Direction.UP)
                    || !execution.loaded(new AABB(point.subtract(.12, .02, .12), point.add(.12, .12, .12))))) script.breakAnchor(i);
        }
        bindings.entrySet().removeIf(entry -> {
            var target = entry.getValue();
            boolean retained = script.active(entry.getKey()) && target.isAlive() && target.level() == execution.level()
                    && target.position().distanceToSqr(points.get(entry.getKey())) <= 16
                    && PowerOperations.controlledBy(execution.actor(), target, mode().equals("living") ? "suppress" : "root", execution.lease());
            if (!retained) PowerOperations.releaseControl(execution.actor(), target, execution.lease());
            return !retained;
        });
        if (script.activeMask() == 0) { discard(); return; }
        boolean living = mode().equals("living");
        boolean prepared = mode().equals("prepared");
        int limit = living || mode().equals("array") ? 3 : 1;
        if (claimed.size() >= limit || living && (!bindings.isEmpty() || execution.level().getGameTime() < nextFocusTick)) { sync(); return; }
        for (var target : execution.hostiles(8, 8)) {
            if (execution.actor() instanceof HunterEntity hunter && hunter.getTarget() != target || claimed.contains(target.getUUID())) continue;
            for (int i = script.size() - 1; i >= 0; i--) {
                if (!script.expression(i) || !script.available(i) || target.position().distanceToSqr(points.get(i)) > (prepared ? 6.25 : 16)) continue;
                int ticks = execution.step().integer("bind_ticks", 40);
                if (execution.control(target, living ? "suppress" : "root", ticks)) {
                    script.spend(i); bindings.put(i, target); claimed.add(target.getUUID()); confirmed++;
                    // Breaking a focus early cannot skip its original duration or recovery gap.
                    if (living) nextFocusTick = execution.level().getGameTime() + ticks + 20;
                    execution.level().playSound(null, points.get(i).x, points.get(i).y, points.get(i).z,
                            SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, .4f, living ? .7f : 1.2f);
                }
                break;
            }
            if (claimed.size() >= limit || living && !bindings.isEmpty()) break;
        }
        sync();
    }
    protected void cleanup(FamilyExecution execution) {
        PowerOperations.releaseControls(execution.actor(), execution.lease()); bindings.clear(); claimed.clear();
    }
}
