package com.huntersandgates.families.dragon;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.Set;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

public final class DragonModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>,EntityType<BreathSweepController>> BREATH;
    public String familyId() { return "dragon"; }
    public void register(Registrar registrar) {
        BREATH = registrar.controller("breath_sweep", BreathSweepController::new, .2f, .2f);
        registrar.handler("breath_sweep", new BreathSweep());
    }
    public static final class BreathSweep implements Handler {
        public Set<String> parameters() { return Set.of("node_count", "range", "duration_ticks", "damage"); }
        public Limits limits() { return new Limits(1, 1, 64, 12); }
        public MasteryEvidence.Kind damageKind() { return MasteryEvidence.Kind.BEAM; }
        public void validate(PowerCatalog.Step step) {
            if (step.number("node_count", 0) != 1 || step.number("range", 0) != 12
                    || step.number("duration_ticks", 0) != 64 || step.number("damage", 0) != 4)
                throw new IllegalArgumentException("Breath Sweep uses one finite clipped channel and a fixed pulse budget");
        }
        public boolean execute(FamilyExecution execution) {
            if (!execution.valid() || !execution.level().getEntitiesOfClass(BreathSweepController.class,
                    execution.actor().getBoundingBox().inflate(12), b -> b.ownedBy(execution.actor())).isEmpty()) return false;
            if (!execution.spawn(new BreathSweepController(BREATH.get(), execution.level()))) return false;
            execution.level().playSound(null, execution.actor().blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, .45f, 1.2f);
            return true;
        }
        public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            var target = hunter == null ? null : hunter.getTarget();
            return target != null && target.isAlive() && hunter.distanceToSqr(target) <= 144
                    && PowerCombat.hasLoadedLineOfSight(hunter, target);
        }
    }
}
