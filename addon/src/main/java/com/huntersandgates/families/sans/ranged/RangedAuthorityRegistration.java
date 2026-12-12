package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class RangedAuthorityRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedAuthorityController>> TYPE;
    private RangedAuthorityRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_authority",RangedAuthorityController::new,.1f,.1f);
        registrar.handler("ranged_authority",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,200,64);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean sustainedController(){return true;}
        public boolean extendedRange(){return true;}
        public void validate(PowerCatalog.Step step){
            if(step!=RangedExecutionDefinitions.AUTHORITY)throw new IllegalArgumentException("Private earned Authority shape required");
        }
        public boolean execute(FamilyExecution execution){
            var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(execution);
            return plan!=null&&plan.authorityAction()&&execution.spawnFunded(new RangedAuthorityController(TYPE.get(),execution.level()));
        }
    }
}
