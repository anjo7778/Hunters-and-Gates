package com.huntersandgates.families.mind_manipulation;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** Reads public combat intent and briefly interrupts eligible mobs; never controls a player. */
public final class CognitionLinks extends LeasedFamilyController {
    private static final List<EntityDataAccessor<Integer>> TARGETS = java.util.stream.IntStream.range(0,3)
            .mapToObj(i -> SynchedEntityData.defineId(CognitionLinks.class, EntityDataSerializers.INT)).toList();
    private static final EntityDataAccessor<Integer> ACTIVE = SynchedEntityData.defineId(CognitionLinks.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> READING = SynchedEntityData.defineId(CognitionLinks.class, EntityDataSerializers.BOOLEAN);
    private record Link(Mob target, LivingEntity previousTarget, String control, int until, int slot) {}
    private final Map<UUID, Link> links = new LinkedHashMap<>();
    private AttentionBudget budget;
    private String mode;
    private int confirmed;

    public CognitionLinks(EntityType<? extends CognitionLinks> type, Level level) { super(type,level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {
        TARGETS.forEach(key -> builder.define(key, -1)); builder.define(ACTIVE,0); builder.define(READING,false);
    }
    public static boolean threatening(LivingEntity actor, LivingEntity target) {
        return target instanceof Mob mob && !mob.isNoAi() && mob.getTarget() != null
                && target.getType() != EntityType.WITHER && target.getType() != EntityType.ENDER_DRAGON
                && Set.of("root","stasis","suppress","pull","metal_pull","lift","tether","confuse","interrupt",
                        "mark","blue_soul","soul_slam","gravity_reverse","soul_lock").stream().noneMatch(control -> PowerOperations.controlled(target,control))
                && mob.getTarget().isAlive() && PowerTargets.ally(actor, mob.getTarget());
    }
    @Override protected boolean initialize(FamilyExecution execution) {
        mode = execution.step().text("mode", "");
        var candidates = execution.hostiles(16, 8).stream().filter(target -> threatening(execution.actor(), target)).toList();
        if (candidates.isEmpty()) return false;
        budget = new AttentionBudget(mode.equals("cognition") ? 6 : mode.equals("theatre") ? 3 : 1);
        setPos(execution.actor().position().add(0,.2,0));
        entityData.set(READING,mode.equals("reading"));
        if (mode.equals("reading")) { entityData.set(TARGETS.getFirst(),candidates.getFirst().getId()); entityData.set(ACTIVE,1); }
        return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution execution) {
        if(!execution.planningValid()||budget==null||!links.isEmpty()||confirmed!=0)return false;
        if(reading()) {
            var observed=target(0);
            return observed instanceof LivingEntity living&&active(0)
                    &&execution.hostiles(16,8).contains(living)&&threatening(execution.actor(),living)
                    &&execution.loaded(living.getBoundingBox());
        }
        return execution.hostiles(16,8).stream().anyMatch(target->threatening(execution.actor(),target)
                &&(!mode.equals("boundary")||execution.actor().distanceToSqr(target)<=36)
                &&execution.loaded(target.getBoundingBox()));
    }
    public Entity target(int slot) { return level().getEntity(entityData.get(TARGETS.get(slot))); }
    public boolean active(int slot) { return (entityData.get(ACTIVE) & (1 << slot)) != 0; }
    public boolean reading() { return entityData.get(READING); }
    public int confirmedControls() { return confirmed; }
    public int remainingAttention() { return budget == null ? 0 : budget.remaining(); }

    @Override protected void serverTick(FamilyExecution execution, int age) {
        setPos(execution.actor().position().add(0,.2,0));
        if (reading()) {
            var observed = target(0);
            if (!(observed instanceof LivingEntity living) || !execution.hostiles(16,8).contains(living)
                    || !threatening(execution.actor(),living)) discard();
            return;
        }
        for (var link : List.copyOf(links.values())) {
            boolean owned = PowerOperations.controlledBy(execution.actor(),link.target(),link.control(),execution.lease());
            if (age >= link.until() || !owned || !link.target().isAlive() || !execution.hostiles(16,16).contains(link.target())) release(execution,link);
        }
        if (age != 1 && (!mode.equals("cognition") && !mode.equals("boundary") || age % 10 != 0)) return;
        int admissions = mode.equals("theatre") ? 3 : 1;
        var candidates = execution.hostiles(16,8).stream().filter(target -> threatening(execution.actor(),target))
                .sorted(Comparator.comparingDouble(target -> ((Mob)target).getTarget().getHealth()/Math.max(1,((Mob)target).getTarget().getMaxHealth())))
                .toList();
        for (var target : candidates) {
            if (admissions == 0 || !budget.mayEngage(target.getUUID())) continue;
            if (mode.equals("boundary") && execution.actor().distanceToSqr(target) > 36) continue;
            var mob = (Mob)target;
            var previous = mob.getTarget();
            String control = mode.equals("boundary") || mode.equals("cognition") && mob.distanceToSqr(previous) <= 16 ? "interrupt" : "confuse";
            if (!execution.control(mob,control,60)) {
                PowerOperations.releaseControl(execution.actor(),mob,execution.lease());
                continue;
            }
            if(!execution.valid())return;
            if (!budget.engage(target.getUUID())) { PowerOperations.releaseControl(execution.actor(),mob,execution.lease()); continue; }
            int slot=0; while (slot<3 && active(slot)) slot++;
            if (slot>=3) throw new IllegalStateException("Attention exceeded its reviewed capacity");
            links.put(target.getUUID(),new Link(mob,previous,control,age+40,slot));
            entityData.set(TARGETS.get(slot),target.getId()); entityData.set(ACTIVE,entityData.get(ACTIVE) | (1 << slot));
            confirmed++; admissions--;
        }
    }

    private void release(FamilyExecution execution, Link link) {
        boolean wasNoAi = link.target().isNoAi();
        PowerOperations.releaseControl(execution.actor(),link.target(),execution.lease());
        // Only restore the intent when releasing this source actually returned AI control.
        if (wasNoAi && !link.target().isNoAi() && link.target().getTarget() == null && link.previousTarget().isAlive()
                && mayResumeNativeTarget(link.target(),link.previousTarget())) link.target().setTarget(link.previousTarget());
        budget.release(link.target().getUUID()); links.remove(link.target().getUUID());
        entityData.set(TARGETS.get(link.slot()),-1); entityData.set(ACTIVE,entityData.get(ACTIVE) & ~(1 << link.slot()));
    }
    private static boolean mayResumeNativeTarget(Mob mob,LivingEntity target) {
        if (mob instanceof net.solocraft.entity.HunterEntity) return NativeHunterAccess.isValidTarget(mob,target);
        return mob.level()==target.level() && !target.isSpectator() && mob.canAttack(target) && !mob.isAlliedTo(target);
    }
    @Override protected void cleanup(FamilyExecution execution) {
        for (var link : List.copyOf(links.values())) release(execution,link);
        PowerOperations.releaseControls(execution.actor(),execution.lease());
    }
}
