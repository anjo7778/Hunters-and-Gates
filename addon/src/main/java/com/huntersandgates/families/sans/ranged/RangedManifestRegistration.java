package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class RangedManifestRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedManifestController>> TYPE;
    private RangedManifestRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_manifest",RangedManifestController::new,.1f,.1f);registrar.handler("ranged_manifest",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,RangedManifestPlanning.LIFETIME,1);}
        public boolean fundedControllerAdmission(){return true;}
        public void validate(PowerCatalog.Step step){if(step!=RangedExecutionDefinitions.MANIFESTATION)throw new IllegalArgumentException("Private native Manifestation shape required");}
        public boolean execute(FamilyExecution e){var p=com.huntersandgates.power.NativeCastCommits.rangedPlan(e);
            return p!=null&&p.manifestAction()&&e.spawnFunded(new RangedManifestController(TYPE.get(),e.level()));}
    }
}
