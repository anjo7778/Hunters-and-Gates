package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyModule;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Separate sovereign technique; the existing player-only Sans trials and controllers are unchanged. */
public final class MonarchJudgmentRegistration {
    public static DeferredHolder<EntityType<?>, EntityType<MonarchJudgmentDomain>> DOMAIN;
    private MonarchJudgmentRegistration() {}
    public static void register(FamilyModule.Registrar registrar) {
        DOMAIN = registrar.controller("monarch_judgment", MonarchJudgmentDomain::new, .1f, .1f);
        registrar.handler("monarch_judgment", new JudgmentHandler());
    }
    public static final class JudgmentHandler implements FamilyModule.Handler {
        public Set<String> parameters() { return Set.of("mode", "damage", "range", "duration_ticks", "pulse_ticks", "target_limit"); }
        public FamilyModule.Limits limits() { return new FamilyModule.Limits(1, 0, 180, 7); }
        public Set<String> controls() { return Set.of("blue_soul", "root"); }
        public MasteryEvidence.Kind damageKind() { return MasteryEvidence.Kind.DOMAIN; }
        public void validate(PowerCatalog.Step step) {
            if (!step.text("mode", "").equals("monarch_judgment") || step.number("damage", 0) != 6
                    || step.number("range", 0) != 7 || step.integer("duration_ticks", 0) != 180
                    || step.integer("pulse_ticks", 0) != 20 || step.integer("target_limit", 0) != 8)
                throw new IllegalArgumentException("Judgment admits only its reviewed finite sovereign field");
        }
        public boolean execute(FamilyExecution execution) {
            var domain = new MonarchJudgmentDomain(DOMAIN.get(), execution.level());
            if (!execution.spawn(domain)) return false;
            // Preserve the existing core path; only the new specialization requires a positive native receipt.
            com.huntersandgates.power.NativeCastCommits.afterCommit(execution.actor(), execution.lease(),
                    receipt -> domain.admitPayment(execution, receipt));
            return true;
        }
        public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            var target = hunter.getTarget();
            return target != null && target.isAlive() && hunter.distanceToSqr(target) <= 49
                    && PowerCombat.hasLoadedLineOfSight(hunter, target);
        }
    }
}
