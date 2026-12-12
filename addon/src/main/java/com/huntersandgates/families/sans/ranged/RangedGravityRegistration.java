package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.*;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** No ordinary NPC enrollment; the exact private paid player frame is required. */
public final class RangedGravityRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedGravityController>> TYPE;
    private RangedGravityRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_gravity",RangedGravityController::new,.1f,.1f);registrar.handler("ranged_gravity",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("damage","range","node_count","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,16,224,64);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean extendedRange(){return true;}
        public Map<String,Double> damageBudgets(){return Map.of("entry",1.0);}
        public void validate(PowerCatalog.Step step){if(step!=RangedExecutionDefinitions.GRAVITY)throw new IllegalArgumentException("Private gravity shape required");}
        public boolean execute(FamilyExecution e){var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(e);return plan!=null&&plan.gravityAction()&&e.spawnFunded(new RangedGravityController(TYPE.get(),e.level()));}
    }
}
