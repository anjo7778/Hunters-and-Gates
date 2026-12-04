package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyModule;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class SansGasterRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<SansGasterController>> GASTER;
    private SansGasterRegistration() {}
    static void register(FamilyModule.Registrar registrar) {
        GASTER=registrar.controller("gaster_sequence",SansGasterController::new,.1f,.1f);
        for(var mode:SansGasterController.Mode.values())registrar.handler(mode.handler,new Handler(mode));
    }
    private record Handler(SansGasterController.Mode mode) implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("damage","range","duration_ticks","node_count");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,mode.nodes,mode.lifetime,512);}
        public boolean extendedRange(){return true;}
        public boolean fundedControllerAdmission(){return true;}
        public boolean sustainedController(){return mode==SansGasterController.Mode.CONSTELLATION;}
        public double nativeManaPercent(PowerCatalog.Step step){return mode==SansGasterController.Mode.CONSTELLATION?10:30;}
        public Set<String> controls(){return mode==SansGasterController.Mode.FINAL||mode==SansGasterController.Mode.ARMAGEDDON?Set.of("interrupt"):Set.of();}
        public Map<String,FamilyModule.SpendRule> nativeSpends(){return switch(mode){
            case CONSTELLATION->Map.of("upkeep",new FamilyModule.SpendRule(.5,20),"volley",new FamilyModule.SpendRule(2,40));
            case ARMAGEDDON->Map.of("upkeep",new FamilyModule.SpendRule(2,20));
            case FINAL->Map.of();
        };}
        public Map<String,Double> damageBudgets(){return switch(mode){
            case CONSTELLATION->Map.of("volley",.6);case ARMAGEDDON->Map.of("entry",4.0);case FINAL->Map.of("entry",3.0);
        };}
        public com.huntersandgates.progression.MasteryEvidence.Kind damageKind(){return com.huntersandgates.progression.MasteryEvidence.Kind.BEAM;}
        public void validate(PowerCatalog.Step step){
            if(step.number("damage",0)!=12||step.number("range",0)!=512||step.integer("node_count",0)!=mode.nodes
                    ||step.integer("duration_ticks",0)!=mode.lifetime)throw new IllegalArgumentException("Unreviewed Gaster sequence allocation");
        }
        public boolean execute(FamilyExecution e){return e.actor() instanceof ServerPlayer&&e.spawnFunded(new SansGasterController(GASTER.get(),e.level()));}
    }
}
