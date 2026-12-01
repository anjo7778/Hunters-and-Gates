package com.huntersandgates.families.sealing;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.extensions.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/** A finite observation of one real hostile array, never a copied capability or saved entitlement. */
public final class SealReadingController extends LeasedFamilyController {
    private static final EntityDataAccessor<CompoundTag> ROOT = SynchedEntityData.defineId(SealReadingController.class, EntityDataSerializers.COMPOUND_TAG);
    private SealArrayController observed;

    public SealReadingController(EntityType<? extends SealReadingController> type, Level level) { super(type, level); }
    void observe(SealArrayController source) { observed = source; }
    protected void defineFamilyData(SynchedEntityData.Builder builder) { builder.define(ROOT, new CompoundTag()); }
    protected boolean initialize(FamilyExecution execution) {
        if (!execution.planningValid() || observed == null || !observed.readableBy(execution.actor())) return false;
        Vec3 root = observed.nodes().getFirst();
        var data = new CompoundTag(); data.putBoolean("present", true);
        data.putDouble("x", root.x); data.putDouble("y", root.y); data.putDouble("z", root.z);
        entityData.set(ROOT, data); setPos(execution.actor().getEyePosition().add(0, -.2, 0));
        return true;
    }
    protected boolean validateFundedPlan(FamilyExecution execution) {
        return execution.planningValid() && observed != null && !observed.isRemoved()
                && observed.readableBy(execution.actor()) && entityData.get(ROOT).getBoolean("present")
                && root().equals(observed.nodes().getFirst())
                && position().distanceToSqr(execution.actor().getEyePosition().add(0, -.2, 0)) < .000001
                && (!(execution.actor() instanceof HunterEntity hunter) || hunter.getTarget() == observed.sourceCaster());
    }
    public boolean hasRoot() { return renderAdmitted() && entityData.get(ROOT).getBoolean("present"); }
    public Vec3 root() {
        var data = entityData.get(ROOT); return new Vec3(data.getDouble("x"), data.getDouble("y"), data.getDouble("z"));
    }
    public SealArrayController observedArray() { return observed; }
    public LivingEntity observedCaster() { return observed == null ? null : observed.sourceCaster(); }
    private boolean sourceVisibleTo(LivingEntity actor) {
        return ownedBy(actor) && leaseValid() && observed != null && !observed.isRemoved() && observed.readableBy(actor);
    }
    public boolean readyFor(LivingEntity actor) {
        return sourceVisibleTo(actor) && (!(actor instanceof HunterEntity hunter) || hunter.getTarget() == observed.sourceCaster());
    }
    public boolean counter(FamilyExecution execution) {
        if (!execution.valid() || !execution.family().equals("sealing")
                || !execution.step().text("handler", "").equals("sealing:counter") || !readyFor(execution.actor())) return false;
        var caster = observed.sourceCaster();
        if (!execution.control(caster, "suppress", execution.step().integer("duration_ticks", 20))) return false;
        execution.effect(PowerEffectEntity.SIGIL, root(), root(), .9f, 16);
        discard(); // One successful counter consumes the exact observation; a rejected one does not.
        return true;
    }
    protected void serverTick(FamilyExecution execution, int age) {
        setPos(execution.actor().getEyePosition().add(0, -.2, 0));
        if (!leaseValid()) { discard(); return; }
        // Looking at another threat does not erase knowledge; admission still
        // requires the NPC's current native target to match the observed caster.
        if (age % 5 == 0 && !sourceVisibleTo(execution.actor())) discard();
    }
}
