package com.huntersandgates.families.mind_manipulation;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

public final class CognitionModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>, EntityType<CognitionLinks>> LINKS;
    @Override public String familyId() { return "mind_manipulation"; }
    @Override public void register(Registrar registrar) {
        LINKS = registrar.controller("attention_links", CognitionLinks::new, .2f, .2f);
        registrar.handler("attention_links", new AttentionHandler());
    }
    public static final class AttentionHandler implements Handler {
        @Override public Set<String> parameters() { return Set.of("mode", "node_count", "range", "duration_ticks"); }
        @Override public Limits limits() { return new Limits(1, 3, 180, 16); }
        @Override public boolean fundedControllerAdmission() { return true; }
        @Override public Set<String> controls() { return Set.of("confuse", "interrupt"); }
        @Override public void validate(PowerCatalog.Step step) {
            if (!Set.of("reading", "boundary", "conflict", "theatre", "cognition").contains(step.text("mode", ""))
                    || step.integer("node_count", 0) != 3)
                throw new IllegalArgumentException("Unsupported cognitive attention mode");
        }
        @Override public boolean execute(FamilyExecution execution) {
            return execution.spawnFunded(new CognitionLinks(LINKS.get(), execution.level()));
        }
        @Override public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            return hunter != null && PowerTargets.hostiles(hunter, 16, 8).stream().anyMatch(target -> CognitionLinks.threatening(hunter, target));
        }
    }
}
