package com.huntersandgates.families.gravity;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.Comparator;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Family-owned content; native skill payment, AI, outcomes and lifecycle remain shared. */
public final class GravityModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>, EntityType<GravityField>> FIELD;
    @Override public String familyId() { return "gravity"; }
    @Override public void register(Registrar registrar) {
        FIELD = registrar.controller("anchors", GravityField::new, .25f, .25f);
        registrar.handler("field", new FieldHandler(false));
        registrar.handler("sovereign", new FieldHandler(true));
        registrar.handler("exchange", new ExchangeHandler());
    }

    private static final class FieldHandler implements Handler {
        private final boolean sovereign;
        FieldHandler(boolean sovereign) { this.sovereign = sovereign; }
        @Override public Set<String> parameters() {
            return Set.of("mode", "node_count", "duration_ticks", "charge_ticks", "range", "radius", "strength", "damage");
        }
        @Override public Limits limits() { return new Limits(1, 3, 420, 24); }
        @Override public void validate(PowerCatalog.Step step) {
            if (GravityFieldSpec.read(step).mode().equals("sovereign") != sovereign)
                throw new IllegalArgumentException("Wrong gravity upkeep contract");
        }
        @Override public boolean execute(FamilyExecution execution) {
            return execution.spawn(new GravityField(FIELD.get(), execution.level()));
        }
        @Override public boolean nativeUpkeep() { return sovereign; }
        @Override public MasteryEvidence.Kind damageKind() { return MasteryEvidence.Kind.DOMAIN; }
        @Override public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            if (!threat(hunter, step.number("range", 24))) return false;
            return !sovereign || PowerTargets.hostiles(hunter, step.number("range", 24), 3).size() >= 2
                    || hunter.getTarget().getMaxHealth() >= hunter.getMaxHealth();
        }
    }

    private static final class ExchangeHandler implements Handler {
        @Override public Set<String> parameters() { return Set.of("range"); }
        @Override public Limits limits() { return new Limits(0, 0, 40, 24); }
        @Override public void validate(PowerCatalog.Step step) {
            var range = step.parameters().get("range");
            if (range == null || !range.isJsonPrimitive() || !range.getAsJsonPrimitive().isNumber()
                    || !Double.isFinite(range.getAsDouble()) || range.getAsDouble() < 1 || range.getAsDouble() > 24)
                throw new IllegalArgumentException("Invalid gravity exchange range");
        }
        @Override public boolean execute(FamilyExecution execution) {
            if (!execution.valid()) return false;
            var fields = execution.level().getEntitiesOfClass(GravityField.class,
                    execution.actor().getBoundingBox().inflate(execution.step().number("range", 24)),
                    field -> field.ownedBy(execution.actor()) && field.exchangeReady());
            var target = PowerTargets.aimed(execution.actor(), 24);
            var point = target == null ? execution.actor().position() : target.position();
            return fields.stream().filter(field -> PowerCombat.blockedEnd(execution.level(), execution.actor(),
                            execution.actor().getEyePosition(), field.position()).distanceToSqr(field.position()) < .001)
                    .min(Comparator.comparingDouble(field -> field.position().distanceToSqr(point)))
                    .map(field -> field.exchange(execution)).orElse(false);
        }
        @Override public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            if (!threat(hunter, step.number("range", 24))) return false;
            return !hunter.level().getEntitiesOfClass(GravityField.class, hunter.getBoundingBox().inflate(24),
                    field -> field.ownedBy(hunter) && field.exchangeReady()
                            && field.observedMovement(hunter.getTarget().getUUID()) > .1
                            && field.anchors().stream().anyMatch(anchor -> anchor.position().distanceToSqr(hunter.getTarget().position())
                                <= anchor.radius() * anchor.radius())).isEmpty();
        }
    }

    private static boolean threat(HunterEntity hunter, double range) {
        return hunter != null && hunter.getTarget() != null && hunter.getTarget().isAlive()
                && hunter.distanceToSqr(hunter.getTarget()) <= range * range
                && NativeHunterAccess.isValidTarget(hunter, hunter.getTarget())
                && PowerCombat.hasLoadedLineOfSight(hunter, hunter.getTarget());
    }
}
