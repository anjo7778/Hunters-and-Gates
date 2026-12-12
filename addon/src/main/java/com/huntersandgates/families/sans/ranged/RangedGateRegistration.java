package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.*;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class RangedGateRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedGateController>> TYPE;
    private RangedGateRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_gate",RangedGateController::new,.1f,.1f);registrar.handler("ranged_gate",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("damage","range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,RangedGatePlanning.LIFETIME,RangedGatePlanning.RANGE);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean extendedRange(){return true;}
        public Map<String,Double> damageBudgets(){return Map.of("entry",1.0);}
        public void validate(PowerCatalog.Step step){if(step!=RangedExecutionDefinitions.GATE)throw new IllegalArgumentException("Exact private native Gate shape required");}
        public boolean execute(FamilyExecution execution){var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(execution);
            return plan!=null&&plan.gateAction()&&execution.spawnFunded(new RangedGateController(TYPE.get(),execution.level()));}
    }
}
