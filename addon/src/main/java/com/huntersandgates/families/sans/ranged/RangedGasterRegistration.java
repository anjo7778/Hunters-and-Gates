package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Private player-native execution shape. No ordinary NPC enrollment. */
public final class RangedGasterRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedGasterController>> TYPE;
    private RangedGasterRegistration(){}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_gaster",RangedGasterController::new,.1f,.1f);
        registrar.handler("ranged_gaster",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("damage","range","node_count","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,64,1024,128);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean extendedRange(){return true;}
        public Map<String,Double> damageBudgets(){return Map.of("entry",1.0);}
        public com.huntersandgates.progression.MasteryEvidence.Kind damageKind(){return com.huntersandgates.progression.MasteryEvidence.Kind.BEAM;}
        public void validate(PowerCatalog.Step step){
            if(step!=RangedExecutionDefinitions.GASTER)throw new IllegalArgumentException("Private ranged shape required");
        }
        public boolean execute(FamilyExecution e){
            return com.huntersandgates.power.NativeCastCommits.rangedPlan(e)!=null
                    &&e.spawnFunded(new RangedGasterController(TYPE.get(),e.level()));
        }
    }
}
