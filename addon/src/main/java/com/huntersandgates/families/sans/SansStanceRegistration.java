package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyModule;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class SansStanceRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<SansStanceController>> STANCE;
    private SansStanceRegistration() {}
    static void register(FamilyModule.Registrar registrar) {
        STANCE = registrar.controller("combat_stance",SansStanceController::new,.1f,.1f);
        registrar.handler("soul_overdrive",new Handler(true));
        registrar.handler("battle_trance",new Handler(false));
    }
    private record Handler(boolean overdrive) implements FamilyModule.Handler {
        public Set<String> parameters() { return Set.of("duration_ticks"); }
        public FamilyModule.Limits limits() { return new FamilyModule.Limits(1,0,overdrive?1200:300,4); }
        public boolean fundedControllerAdmission() { return true; }
        public double nativeManaPercent(PowerCatalog.Step step) { return overdrive?2:10; }
        public boolean sustainedController() { return overdrive; }
        public int exitCooldownTicks() { return overdrive?200:0; }
        public Map<String,FamilyModule.SpendRule> nativeSpends() {
            return overdrive?Map.of("upkeep",new FamilyModule.SpendRule(2,20)):Map.of();
        }
        public void validate(PowerCatalog.Step step) {
            if(step.integer("duration_ticks",0)!=(overdrive?1200:300))throw new IllegalArgumentException("Unreviewed Sans stance duration");
        }
        public boolean execute(FamilyExecution e) {
            return e.actor() instanceof ServerPlayer && e.spawnFunded(new SansStanceController(STANCE.get(),e.level()));
        }
    }
}
