package com.huntersandgates.families.destruction;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyModule;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Destruction-owned geometry; the shared native transaction still owns payment and cadence. */
public final class DestructionModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>, EntityType<DestructionBreath>> BREATH;
    public String familyId() { return "destruction"; }
    public void register(Registrar registrar) {
        BREATH = registrar.controller("monarch_breath", DestructionBreath::new, .1f, .1f);
        registrar.handler("monarch_breath", new BreathHandler());
    }

    public static final class BreathHandler implements Handler {
        public Set<String> parameters() {
            return Set.of("mode", "damage", "range", "duration_ticks", "charge_ticks", "pulse_ticks", "target_limit", "fire_ticks");
        }
        public Limits limits() { return new Limits(1, 0, DestructionBreathRules.LIFETIME, DestructionBreathRules.RANGE); }
        public MasteryEvidence.Kind damageKind() { return MasteryEvidence.Kind.BEAM; }
        public void validate(PowerCatalog.Step step) {
            if (!step.text("mode", "").equals("monarch_ruin") || step.number("damage", 0) != 10
                    || step.number("range", 0) != DestructionBreathRules.RANGE
                    || step.integer("duration_ticks", 0) != DestructionBreathRules.LIFETIME
                    || step.integer("charge_ticks", 0) != DestructionBreathRules.CHARGE
                    || step.integer("pulse_ticks", 0) != DestructionBreathRules.INTERVAL
                    || step.integer("target_limit", 0) != 8 || step.integer("fire_ticks", 0) != 40)
                throw new IllegalArgumentException("Destruction admits only its reviewed finite sovereign breath");
        }
        public boolean execute(FamilyExecution execution) { return execution.spawn(new DestructionBreath(BREATH.get(), execution.level())); }
        public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            var target = hunter.getTarget();
            return target != null && target.isAlive() && hunter.distanceToSqr(target) <= 24 * 24
                    && PowerCombat.hasLoadedLineOfSight(hunter, target);
        }
    }
}
