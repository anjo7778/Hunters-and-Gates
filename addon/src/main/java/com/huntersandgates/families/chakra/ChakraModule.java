package com.huntersandgates.families.chakra;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Reviewed native controls; no separate chakra pool, scheduler or animation rig. */
public final class ChakraModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>, EntityType<ChakraWeave>> WEAVE;
    public String familyId() { return "chakra"; }
    public void register(Registrar registrar) {
        WEAVE = registrar.controller("weave", ChakraWeave::new, .2f, .2f);
        registrar.handler("weave", new WeaveHandler());
    }
    public static final class WeaveHandler implements Handler {
        public Set<String> parameters() {
            return Set.of("mode", "range", "damage", "duration_ticks", "node_count");
        }
        public Limits limits() { return new Limits(1, 4, 160, 16); }
        public Set<String> controls() { return Set.of("tether"); }
        public void validate(PowerCatalog.Step step) {
            String mode = step.text("mode", "");
            int nodes = mode.equals("palm") ? 1 : mode.equals("net") ? 3 : 4;
            if (!Set.of("net", "lattice", "palm").contains(mode)
                    || step.integer("node_count", 0) != nodes
                    || step.integer("duration_ticks", 0) < 20
                    || step.number("range", 0) < 2
                    || mode.equals("palm") && (step.number("range", 0) > 3.5
                        || step.number("damage", 0) <= 0 || step.number("damage", 0) > 10)
                    || !mode.equals("palm") && step.number("damage", 0) != 0)
                throw new IllegalArgumentException("Invalid finite Chakra weave");
        }
        public boolean execute(FamilyExecution execution) {
            // One attention channel: do not steal a second paid allocation.
            if (!execution.level().getEntitiesOfClass(ChakraWeave.class,
                    execution.actor().getBoundingBox().inflate(32),
                    weave -> weave.ownedBy(execution.actor()) && !weave.isRemoved()).isEmpty()) return false;
            return execution.spawn(new ChakraWeave(WEAVE.get(), execution.level()));
        }
        public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            var target = hunter == null ? null : hunter.getTarget();
            return target != null && target.isAlive()
                    && hunter.distanceToSqr(target) <= Math.pow(step.number("range", 12), 2)
                    && PowerCombat.hasLoadedLineOfSight(hunter, target)
                    && (step.text("mode", "").equals("palm") || !PowerOperations.externalMotionBlocked(target));
        }
    }
}
