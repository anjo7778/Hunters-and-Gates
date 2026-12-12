package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class RangedEyeRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedEyeController>> TYPE;
    private RangedEyeRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_eye",RangedEyeController::new,.1f,.1f);registrar.handler("ranged_eye",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,RangedEyePlanning.LIFETIME,1);}
        public boolean fundedControllerAdmission(){return true;}
        public void validate(PowerCatalog.Step step){if(step!=RangedExecutionDefinitions.EYE)throw new IllegalArgumentException("Private native awakened Eye shape required");}
        public boolean execute(FamilyExecution e){var p=com.huntersandgates.power.NativeCastCommits.rangedPlan(e);
            return p!=null&&p.eyeAction()&&e.spawnFunded(new RangedEyeController(TYPE.get(),e.level()));}
    }
}
