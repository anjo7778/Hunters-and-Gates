package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyModule;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Native action implementation registration. Catalog roots remain authored by the common content owner. */
public final class SansNativeCombatRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<SansPhantomController>> PHANTOM;
    private SansNativeCombatRegistration() {}
    static void register(FamilyModule.Registrar registrar) {
        PHANTOM=registrar.controller("phantom_step",SansPhantomController::new,.1f,.1f);
        registrar.handler("phantom_step",new PhantomHandler());
    }
    private static final class PhantomHandler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,20,6);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean nativeMovement(){return true;}
        public double nativeManaPercent(PowerCatalog.Step step){return 5;}
        public void validate(PowerCatalog.Step step){
            if(step.number("range",6)!=6||step.integer("duration_ticks",20)!=20)
                throw new IllegalArgumentException("Phantom Step is bounded to six blocks and twenty controller ticks");
        }
        public boolean execute(FamilyExecution e){return e.actor() instanceof ServerPlayer&&e.spawnFunded(new SansPhantomController(PHANTOM.get(),e.level()));}
    }
}
