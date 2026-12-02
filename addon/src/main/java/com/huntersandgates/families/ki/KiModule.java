package com.huntersandgates.families.ki;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Ki trajectories retain the native cast, resource and progression owners. */
public final class KiModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>, EntityType<KiWave>> WAVE;
    @Override public String familyId() { return "ki"; }
    @Override public void register(Registrar registrar) {
        WAVE = registrar.controller("wave", KiWave::new, .2f, .2f);
        registrar.handler("wave", new WaveHandler());
    }

    public static final class WaveHandler implements Handler {
        @Override public Set<String> parameters() {
            return Set.of("mode", "range", "damage", "charge_ticks", "duration_ticks", "node_count");
        }
        @Override public Limits limits() { return new Limits(1, 24, 100, 24); }
        @Override public void validate(PowerCatalog.Step step) {
            String mode = step.text("mode", "");
            if (!Set.of("lance", "spiral").contains(mode)
                    || step.integer("node_count", 0) != (mode.equals("lance") ? 1 : 24)
                    || step.number("damage", 0) <= 0 || step.number("damage", 0) > 14
                    || step.integer("charge_ticks", 0) < 10 || step.integer("charge_ticks", 0) > 24
                    || step.integer("duration_ticks", 0) < step.integer("charge_ticks", 0) + 40
                    || step.number("range", 0) < 4)
                throw new IllegalArgumentException("Invalid bounded Ki trajectory");
        }
        @Override public boolean execute(FamilyExecution execution) {
            // Casting a second wave cannot multiply one paid channel into a formation.
            if (!execution.level().getEntitiesOfClass(KiWave.class,
                    execution.actor().getBoundingBox().inflate(48),
                    wave -> wave.ownedBy(execution.actor()) && !wave.isRemoved()).isEmpty()) return false;
            return execution.spawn(new KiWave(WAVE.get(), execution.level()));
        }
        @Override public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            var target = hunter == null ? null : hunter.getTarget();
            return target != null && target.isAlive() && hunter.distanceToSqr(target) >= 9
                    && hunter.distanceToSqr(target) <= step.number("range", 24) * step.number("range", 24)
                    && PowerCombat.hasLoadedLineOfSight(hunter, target);
        }
        @Override public MasteryEvidence.Kind damageKind() { return MasteryEvidence.Kind.BEAM; }
    }
}
