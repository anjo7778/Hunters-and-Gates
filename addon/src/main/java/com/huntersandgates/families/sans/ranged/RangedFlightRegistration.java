package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyModule;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class RangedFlightRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedFlightController>> TYPE;
    private RangedFlightRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_flight",RangedFlightController::new,.1f,.1f);
        registrar.handler("ranged_flight",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,1,40,4);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean sustainedController(){return true;}
        public void validate(PowerCatalog.Step step){if(step!=RangedExecutionDefinitions.FLIGHT)throw new IllegalArgumentException("Private native personal flight shape required");}
        public boolean execute(FamilyExecution value){var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(value);
            return plan!=null&&plan.flightAction()&&value.spawnFunded(new RangedFlightController(TYPE.get(),value.level()));}
    }
}
