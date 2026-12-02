package com.huntersandgates.families.shrine;

import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.*;
import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.solocraft.entity.HunterEntity;

/** One finite controller owns the exposed cutting surfaces and shared cut allocation. */
public final class ShrineCuts extends LeasedFamilyController {
    private static final EntityDataAccessor<Integer> PATTERN = SynchedEntityData.defineId(ShrineCuts.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(ShrineCuts.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> REMAINING = SynchedEntityData.defineId(ShrineCuts.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EXPOSED = SynchedEntityData.defineId(ShrineCuts.class, EntityDataSerializers.INT);
    private static final List<EntityDataAccessor<Float>> CLIPS = java.util.stream.IntStream.range(0, 5)
            .mapToObj(i -> SynchedEntityData.defineId(ShrineCuts.class, EntityDataSerializers.FLOAT)).toList();
    private String mode;
    private UUID observed;
    private Vec3 domainAnchor;
    private boolean struck;
    private int hits;

    public ShrineCuts(EntityType<? extends ShrineCuts> type, Level level) { super(type, level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {
        builder.define(PATTERN, 0); builder.define(AGE, 0); builder.define(REMAINING, 24); builder.define(EXPOSED, 0);
        CLIPS.forEach(key -> builder.define(key, 0f));
    }

    @Override protected boolean initialize(FamilyExecution execution) {
        mode = execution.step().text("mode", "");
        var target = PowerTargets.aimed(execution.actor(), mode.equals("cleave") ? 3 : 20);
        if (mode.equals("cleave")) {
            // A valid reading locks one exposed hostile surface; it cannot select allies or stale identities.
            for (var reading : execution.level().getEntitiesOfClass(ShrineCuts.class,
                    execution.actor().getBoundingBox().inflate(24),
                    cut -> cut.ownedBy(execution.actor()) && cut.pattern() == CutLattice.Pattern.READING && cut.leaseValid())) {
                var retained = execution.level().getEntity(reading.observed);
                if (retained instanceof LivingEntity living && execution.hostiles(3, 16).contains(living)) {
                    target = living;
                    break;
                }
            }
        }
        if (target == null) return false;
        observed = target.getUUID();
        setPos(target.getBoundingBox().getCenter());
        domainAnchor = position();
        setYRot(execution.actor().getYRot());
        var pattern = switch (mode) {
            case "reading" -> CutLattice.Pattern.READING;
            case "cleave" -> CutLattice.Pattern.CLEAVE;
            case "crosscut" -> CutLattice.Pattern.CROSSCUT;
            case "line" -> CutLattice.Pattern.LINE;
            case "surgical" -> CutLattice.Pattern.SPLIT;
            default -> throw new IllegalArgumentException("Unknown Shrine pattern");
        };
        entityData.set(PATTERN, pattern.ordinal());
        if (pattern == CutLattice.Pattern.LINE) setPos(execution.actor().position().add(0, 1, 0));
        updateExposed(execution);
        return entityData.get(EXPOSED) != 0;
    }

    @Override protected boolean validateFundedPlan(FamilyExecution execution) {
        if(!execution.planningValid()||observed==null||struck||hits!=0||remainingCuts()!=24)return false;
        var target=execution.level().getEntity(observed);
        if(!(target instanceof LivingEntity living)||!execution.hostiles(mode.equals("cleave")?3:20,16).contains(living))return false;
        var cuts=originalCuts();int mask=0;
        for(int i=0;i<5;i++) {
            float fraction=entityData.get(CLIPS.get(i));
            if(!Float.isFinite(fraction)||fraction<0||fraction>1||i>=cuts.size()&&fraction!=0)return false;
            if(fraction==0)continue;
            var cut=cuts.get(i);var end=cut.from().lerp(cut.to(),fraction);
            int slices=Math.max(1,Math.min(64,(int)Math.ceil(cut.from().distanceTo(end)*4)));
            Vec3 previous=cut.from();
            for(int slice=1;slice<=slices;slice++) {
                var next=cut.from().lerp(end,slice/(double)slices);
                if(!loaded(execution,new Surface(previous,next)))return false;
                previous=next;
            }
            mask|=1<<i;
        }
        return mask!=0&&mask==entityData.get(EXPOSED);
    }

    public CutLattice.Pattern pattern() { return CutLattice.Pattern.values()[entityData.get(PATTERN)]; }
    public int visibleAge() { return entityData.get(AGE); }
    public int remainingCuts() { return entityData.get(REMAINING); }
    public int confirmedHits() { return hits; }
    public UUID observedId() { return observed; }
    public boolean exposed(int index) { return (entityData.get(EXPOSED) & (1 << index)) != 0; }
    public record Surface(Vec3 from, Vec3 to) {}

    public List<Surface> worldCuts() {
        var original = originalCuts();
        var result = new ArrayList<Surface>();
        for (int i = 0; i < original.size(); i++) {
            var cut = original.get(i);
            result.add(new Surface(cut.from(), cut.from().lerp(cut.to(), entityData.get(CLIPS.get(i)))));
        }
        return List.copyOf(result);
    }

    private List<Surface> originalCuts() {
        double yaw = Math.toRadians(getYRot());
        return CutLattice.cuts(pattern()).stream().map(cut -> new Surface(world(cut.from(), yaw), world(cut.to(), yaw))).toList();
    }

    private Vec3 world(CutLattice.Point point, double yaw) {
        return position().add(point.x()*Math.cos(yaw)-point.z()*Math.sin(yaw), point.y(),
                point.x()*Math.sin(yaw)+point.z()*Math.cos(yaw));
    }

    private static boolean loaded(FamilyExecution execution, Surface cut) {
        return execution.loaded(new AABB(cut.from(), cut.to()).inflate(.08));
    }

    private void updateExposed(FamilyExecution execution) {
        int mask = 0;
        var cuts = originalCuts();
        for (int i = 0; i < 5; i++) {
            float fraction = 0;
            if (i < cuts.size()) {
                var cut = cuts.get(i);
                int slices = Math.max(1, Math.min(64, (int)Math.ceil(cut.from().distanceTo(cut.to()) * 4)));
                Vec3 previous = cut.from();
                for (int slice = 1; slice <= slices; slice++) {
                    float progress = slice / (float)slices;
                    Vec3 next = cut.from().lerp(cut.to(), progress);
                    if (!loaded(execution, new Surface(previous, next))) break;
                    fraction = progress;
                    previous = next;
                }
            }
            entityData.set(CLIPS.get(i), fraction);
            if (fraction > 0) mask |= 1 << i;
        }
        entityData.set(EXPOSED, mask);
    }

    @Override protected void serverTick(FamilyExecution execution, int age) {
        entityData.set(AGE, age);
        if (mode.equals("reading")) {
            var target = execution.level().getEntity(observed);
            if (!(target instanceof LivingEntity living) || !execution.hostiles(20, 16).contains(living)) { discard(); return; }
            setPos(living.getBoundingBox().getCenter());
            updateExposed(execution);
            return;
        }
        if (struck) return;
        if (age < 8 || (age - 8) % 20 != 0) return;
        if (mode.equals("surgical")) {
            // Focus deliberately trades five short crossing surfaces for one narrow forward line.
            boolean focus = execution.actor() instanceof HunterEntity
                    ? execution.hostiles(12, 3).size() == 1 : execution.actor().isShiftKeyDown();
            entityData.set(PATTERN, (focus ? CutLattice.Pattern.LINE : CutLattice.Pattern.SPLIT).ordinal());
            if (focus) { setPos(execution.actor().position().add(0, 1, 0)); setYRot(execution.actor().getYRot()); }
            else setPos(domainAnchor);
        }
        updateExposed(execution);
        var cuts = worldCuts();
        var victims = execution.hostiles(24, 8);
        int attempted = 0;
        for (var cut : cuts) {
            if (attempted >= remainingCuts()) break;
            attempted++;
            if (!loaded(execution, cut)) continue;
            for (var target : victims) {
                if (mode.equals("cleave") && execution.actor().distanceToSqr(target) > 9) continue;
                if (target.getBoundingBox().inflate(.18).clip(cut.from(), cut.to()).isPresent()
                        && execution.hit(target, execution.step().number("damage", 0))) hits++;
            }
        }
        entityData.set(REMAINING, CutLattice.remainingAfter(remainingCuts(), attempted));
        if (remainingCuts() == 0) discard();
        if (mode.equals("cleave") || mode.equals("line")) struck = true;
    }
}
