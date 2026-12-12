package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Private native execution for the canonical learned root, one funded body. */
public final class RangedManifestationRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedManifestationController>> TYPE;
    private RangedManifestationRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_manifestation",RangedManifestationController::new,.1f,.1f);
        registrar.handler("ranged_manifestation",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,40,4);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean sustainedController(){return true;}
        public void validate(PowerCatalog.Step step){
            if(step!=RangedExecutionDefinitions.MANIFESTATION)throw new IllegalArgumentException("Private Low Manifestation shape required");
        }
        public boolean execute(FamilyExecution execution){
            var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(execution);
            return plan!=null&&plan.manifestationAction()
                    &&execution.spawnFunded(new RangedManifestationController(TYPE.get(),execution.level()));
        }
    }
}
