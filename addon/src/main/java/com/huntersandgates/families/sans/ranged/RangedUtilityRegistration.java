package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyModule;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class RangedUtilityRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedUtilityController>> TYPE;
    private RangedUtilityRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_utility",RangedUtilityController::new,.1f,.1f);
        registrar.handler("ranged_utility",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("mode","range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,1,RangedUtilityRules.EYE_TICKS,RangedUtilityRules.EYE_RANGE);}
        public boolean fundedControllerAdmission(){return true;}
        public void validate(PowerCatalog.Step step){
            boolean eye="eye".equals(step.text("mode","")),release="break_free".equals(step.text("mode",""));
            if(!eye&&!release||step.number("range",0)!=(eye?RangedUtilityRules.EYE_RANGE:4)
                    ||step.integer("duration_ticks",0)!=(eye?RangedUtilityRules.EYE_TICKS:2))throw new IllegalArgumentException("Exact finite ranged utility shape required");
        }
        public boolean execute(FamilyExecution value){var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(value);
            return plan!=null&&plan.utilityAction()&&value.step()==RangedExecutionDefinitions.utilityStep(plan.utility().mode())
                    &&value.spawnFunded(new RangedUtilityController(TYPE.get(),value.level()));}
    }
}
