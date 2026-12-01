package com.huntersandgates.families.shrine;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

public final class ShrineModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>, EntityType<ShrineCuts>> CUTS;
    private static final Set<String> MODES = Set.of("reading", "cleave", "crosscut", "line", "surgical");

    @Override public String familyId() { return "shrine"; }

    @Override public void register(Registrar registrar) {
        CUTS = registrar.controller("surface_cuts", ShrineCuts::new, .2f, .2f);
        registrar.handler("surface_cuts", new SurfaceCuts());
    }

    public static final class SurfaceCuts implements Handler {
        @Override public Set<String> parameters() {
            return Set.of("mode", "node_count", "range", "duration_ticks", "damage");
        }
        @Override public Limits limits() { return new Limits(1, 5, 180, 24); }
        @Override public boolean fundedControllerAdmission() { return true; }
        @Override public MasteryEvidence.Kind damageKind() { return MasteryEvidence.Kind.DOMAIN; }

        @Override public void validate(PowerCatalog.Step step) {
            String mode = step.text("mode", "");
            double damage = step.number("damage", -1);
            if (!MODES.contains(mode) || !Double.isFinite(damage) || damage < 0 || damage > 6
                    || (mode.equals("reading") ? damage != 0 : damage <= 0)
                    || step.integer("node_count", 0) != 5)
                throw new IllegalArgumentException("Unsupported Shrine cut pattern or allocation");
        }

        @Override public boolean execute(FamilyExecution execution) {
            if (execution.level().getEntitiesOfClass(ShrineCuts.class,
                    execution.actor().getBoundingBox().inflate(48),
                    cut -> cut.ownedBy(execution.actor()) && cut.sourceAbility().equals(execution.abilityId())).size() > 0)
                return false;
            return execution.spawnFunded(new ShrineCuts(CUTS.get(), execution.level()));
        }

        @Override public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            double range = step.text("mode", "").equals("cleave") ? 3 : 20;
            return hunter != null && PowerTargets.aimed(hunter, range) != null;
        }
    }
}
