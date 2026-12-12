package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyModule;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class RangedVerdictRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedVerdictController>> TYPE;
    private RangedVerdictRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_verdict",RangedVerdictController::new,.1f,.1f);
        registrar.handler("ranged_verdict",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("damage","range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,1,RangedVerdictPlanning.LIFETIME_TICKS,RangedVerdictPlanning.RANGE);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean extendedRange(){return true;}
        public Map<String,Double> damageBudgets(){return Map.of("entry",1.0);}
        public void validate(PowerCatalog.Step step){if(step!=RangedExecutionDefinitions.VERDICT)throw new IllegalArgumentException("Private earned Verdict shape required");}
        public boolean execute(FamilyExecution value){var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(value);
            return plan!=null&&plan.verdictAction()&&value.spawnFunded(new RangedVerdictController(TYPE.get(),value.level()));}
    }
}
