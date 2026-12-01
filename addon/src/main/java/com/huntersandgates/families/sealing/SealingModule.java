package com.huntersandgates.families.sealing;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Seals use the canonical native decision, payment, control and lifecycle owners. */
public final class SealingModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>, EntityType<SealArrayController>> ARRAY;
    public static DeferredHolder<EntityType<?>, EntityType<SealReadingController>> READING;
    public static final Map<String, Integer> MODES = Map.of("prepared", 3, "binding", 4, "array", 6, "living", 8);
    public String familyId() { return "sealing"; }
    public void register(Registrar registrar) {
        ARRAY = registrar.controller("seal_array", SealArrayController::new, .25f, .25f);
        READING = registrar.controller("seal_reading", SealReadingController::new, .2f, .2f);
        registrar.handler("script", new ScriptHandler());
        registrar.handler("reading", new ReadingHandler());
        registrar.handler("counter", new CounterHandler());
    }

    public static final class ScriptHandler implements Handler {
        public Set<String> parameters() { return Set.of("mode", "node_count", "duration_ticks", "range", "bind_ticks"); }
        public Limits limits() { return new Limits(1, 8, 300, 12); }
        public Set<String> controls() { return Set.of("root", "suppress"); }
        public void validate(PowerCatalog.Step step) {
            String mode = step.text("mode", "");
            double binding = step.number("bind_ticks", 0);
            if (!MODES.containsKey(mode) || step.integer("node_count", 0) != MODES.get(mode)
                    || binding < 1 || binding > 60 || binding != Math.rint(binding))
                throw new IllegalArgumentException("Unsupported seal script or binding budget");
        }
        public boolean execute(FamilyExecution execution) {
            if (!execution.valid()) return false;
            var existing = execution.level().getEntitiesOfClass(SealArrayController.class,
                    execution.actor().getBoundingBox().inflate(12), e -> e.ownedBy(execution.actor()));
            // A lower-stage paid preparation can repair a living script without resetting its life/charges.
            if (execution.step().text("mode", "").equals("prepared")) {
                var living = existing.stream().filter(e -> e.mode().equals("living") && e.leaseValid()).findFirst();
                if (living.isPresent()) return living.get().reweave(execution);
            }
            var next = new SealArrayController(ARRAY.get(), execution.level());
            if (!execution.spawn(next)) return false;
            existing.forEach(SealArrayController::discard);
            return true;
        }
        public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            var target = hunter == null ? null : hunter.getTarget();
            String control = step.text("mode", "").equals("living") ? "suppress" : "root";
            return target != null && target.isAlive() && hunter.distanceToSqr(target) <= (step.text("mode", "").equals("prepared") ? 36 : 64)
                    && PowerCombat.hasLoadedLineOfSight(hunter, target) && !PowerOperations.controlled(target, control);
        }
    }

    static Optional<SealArrayController> exposedArray(LivingEntity actor,
                                                     List<LivingEntity> targets) {
        if (actor == null || targets.isEmpty() || targets.size() > 8) return Optional.empty();
        return actor.level().getEntitiesOfClass(SealArrayController.class, actor.getBoundingBox().inflate(12),
                        array -> targets.stream().anyMatch(array::ownedBy)).stream()
                .filter(array -> array.readableBy(actor))
                .min(Comparator.comparingDouble(array -> array.nodes().getFirst().distanceToSqr(actor.position())));
    }
    static List<SealReadingController> readings(LivingEntity actor) {
        return actor.level().getEntitiesOfClass(SealReadingController.class, actor.getBoundingBox().inflate(12), read -> read.ownedBy(actor));
    }
    private static List<LivingEntity> intent(FamilyExecution execution) {
        if (execution.actor() instanceof HunterEntity hunter) return hunter.getTarget() == null ? List.of() : List.of(hunter.getTarget());
        return execution.hostiles(12, 8);
    }
    public static final class ReadingHandler implements Handler {
        public Set<String> parameters() { return Set.of("duration_ticks", "range"); }
        public Limits limits() { return new Limits(1, 1, 100, 12); }
        public void validate(PowerCatalog.Step step) {
            if (step.number("duration_ticks", 0) != 100 || step.number("range", 0) != 12)
                throw new IllegalArgumentException("A seal reading has a fixed finite observation window");
        }
        public boolean execute(FamilyExecution execution) {
            if (!execution.valid()) return false;
            var source = exposedArray(execution.actor(), intent(execution));
            if (source.isEmpty()) return false;
            var next = new SealReadingController(READING.get(), execution.level());
            next.observe(source.get());
            var previous = readings(execution.actor());
            if (!execution.spawn(next)) return false;
            previous.forEach(SealReadingController::discard);
            return true;
        }
        public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            return hunter != null && hunter.getTarget() != null
                    && readings(hunter).stream().noneMatch(SealReadingController::leaseValid)
                    && exposedArray(hunter, List.of(hunter.getTarget())).isPresent();
        }
    }
    public static final class CounterHandler implements Handler {
        public Set<String> parameters() { return Set.of("duration_ticks", "range"); }
        public Limits limits() { return new Limits(0, 0, 20, 12); }
        public Set<String> controls() { return Set.of("suppress"); }
        public void validate(PowerCatalog.Step step) {
            if (step.number("duration_ticks", 0) != 20 || step.number("range", 0) != 12)
                throw new IllegalArgumentException("A counter-sigil uses one short native suppression");
        }
        public boolean execute(FamilyExecution execution) {
            if (!execution.valid()) return false;
            for (var reading : readings(execution.actor())) if (reading.counter(execution)) return true;
            return false;
        }
        public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            return hunter != null && readings(hunter).stream().anyMatch(read -> read.readyFor(hunter));
        }
    }
}
