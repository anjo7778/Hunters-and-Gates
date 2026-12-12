package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.registries.*;

/** Private native player-only execution, no NPC availability or natural spawn. */
public final class RangedBoneRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedBoneController>> TYPE;
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,HuntersGates.ID);
    public static final DeferredHolder<EntityType<?>,EntityType<RangedPrisonCore>> CORE=TYPES.register("families/sans/ranged_prison_core",
            ()->EntityType.Builder.<RangedPrisonCore>of(RangedPrisonCore::new,MobCategory.MISC).sized(.6f,.8f).clientTrackingRange(10).updateInterval(1)
                    .noSave().noSummon().build(HuntersGates.ID+":families/sans/ranged_prison_core"));
    private RangedBoneRegistration(){}
    public static void bootstrap(net.neoforged.bus.api.IEventBus bus){TYPES.register(bus);bus.addListener(RangedBoneRegistration::attributes);}
    private static void attributes(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event){event.put(CORE.get(),RangedPrisonCore.attributes().build());}
    public static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("ranged_bones",RangedBoneController::new,.1f,.1f);registrar.handler("ranged_bones",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("damage","range","node_count","primitive_limit","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,64,1024,128);}
        public boolean fundedControllerAdmission(){return true;}public boolean extendedRange(){return true;}
        public Set<String> controls(){return Set.of("root");}
        public Map<String,Double> damageBudgets(){return Map.of("entry",1.0);}
        public void validate(PowerCatalog.Step step){if(step!=RangedExecutionDefinitions.BONES||step.integer("primitive_limit",0)!=384)throw new IllegalArgumentException("Private finite grouped bone shape required");}
        public boolean execute(FamilyExecution e){var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(e);
            return plan!=null&&plan.boneAction()&&e.spawnFunded(new RangedBoneController(TYPE.get(),e.level()));}
    }
}
