package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Private native player skill path only; no ordinary Sans NPC availability. */
public final class RangedFlightRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedFlightController>> TYPE;
    private RangedFlightRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_flight",RangedFlightController::new,.1f,.1f);
        registrar.handler("ranged_flight",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,1024,1);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean nativeMovement(){return true;}
        public void validate(PowerCatalog.Step step){if(step!=RangedExecutionDefinitions.FLIGHT)throw new IllegalArgumentException("Private native personal levitation shape required");}
        public boolean execute(FamilyExecution e){
            var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(e);
            return plan!=null&&plan.flightAction()&&e.spawnFunded(new RangedFlightController(TYPE.get(),e.level()));
        }
    }
}
