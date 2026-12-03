package com.huntersandgates.families.water;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Disposable SPI proof only; never a production Water power. */
public final class FundedFixtureModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>,EntityType<FundedFixtureController>> TYPE;
    public String familyId(){return "water";}
    public void register(Registrar registrar){TYPE=registrar.controller("funded_fixture",FundedFixtureController::new,.2f,.2f);registrar.handler("funded_fixture",new HandlerImpl());}
    public static final class HandlerImpl implements Handler {
        public Set<String> parameters(){return Set.of("mode","node_count","range","duration_ticks","damage");}
        public Limits limits(){return new Limits(1,1,80,16);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean nativeUpkeep(){return true;}
        public Set<String> controls(){return Set.of("root");}
        public void validate(PowerCatalog.Step step){if(!Set.of("normal","reserve").contains(step.text("mode",""))||step.integer("node_count",0)!=1
                ||step.number("damage",0)!=1||step.number("range",0)!=8||step.integer("duration_ticks",0)!=40)throw new IllegalArgumentException("Disposable funded fixture requires its exact finite plan");}
        public boolean execute(FamilyExecution execution){
            var field=new FundedFixtureController(TYPE.get(),execution.level());field.root=execution;
            field.rootDenied=FundedFixtureController.denied(execution);
            return execution.spawnFunded(field);
        }
        public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step){return hunter!=null&&PowerTargets.aimed(hunter,8)!=null;}
    }
}
