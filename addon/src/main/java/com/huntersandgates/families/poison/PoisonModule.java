package com.huntersandgates.families.poison;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Finite corrosive delivery, independent of the pending learned toxin library. */
public final class PoisonModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>, EntityType<CorrosiveGlob>> GLOB;
    public static DeferredHolder<EntityType<?>, EntityType<AdhesiveGlob>> ADHESIVE;
    public String familyId() { return "poison"; }
    public void register(Registrar registrar) {
        GLOB = registrar.controller("corrosive_glob", CorrosiveGlob::new, .2f, .2f);
        registrar.handler("corrosive_spit", new SpitHandler());
        ADHESIVE=registrar.controller("adhesive_glob",AdhesiveGlob::new,.2f,.2f);
        registrar.handler("adhesive_venom",new AdhesiveHandler());
    }
    public static final class SpitHandler implements Handler {
        public Set<String> parameters() { return Set.of("range", "damage", "duration_ticks", "node_count"); }
        public Limits limits() { return new Limits(1, 1, 60, 18); }
        public void validate(PowerCatalog.Step step) {
            if (step.integer("node_count", 0) != 1 || step.integer("duration_ticks", 0) < 40
                    || step.number("range", 0) < 6 || step.number("damage", 0) <= 0 || step.number("damage", 0) > 6)
                throw new IllegalArgumentException("Invalid finite corrosive glob");
        }
        public boolean execute(FamilyExecution execution) {
            return execution.spawn(new CorrosiveGlob(GLOB.get(), execution.level()));
        }
        public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            var target = hunter == null ? null : hunter.getTarget();
            return target != null && target.isAlive() && hunter.distanceToSqr(target) >= 4
                    && hunter.distanceToSqr(target) <= 12*12 && PowerCombat.hasLoadedLineOfSight(hunter, target);
        }
    }
}
