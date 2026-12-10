package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Actual private player cast only. No NPC movement availability added. */
public final class RangedShortcutRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<RangedShortcutController>> TYPE;
    private RangedShortcutRegistration(){}
    public static void register(FamilyModule.Registrar registrar){TYPE=registrar.controller("ranged_shortcut",RangedShortcutController::new,.1f,.1f);registrar.handler("ranged_shortcut",new Handler());registrar.handler("ranged_evasion",new EvasionHandler());}
    private static final class EvasionHandler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,4,8);}
        public boolean fundedControllerAdmission(){return true;}public boolean nativeMovement(){return true;}
        public void validate(PowerCatalog.Step step){if(step!=RangedExecutionDefinitions.EVASION)throw new IllegalArgumentException("Private native paid evasion required");}
        public boolean execute(FamilyExecution e){var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(e);return plan!=null&&plan.evasionAction()&&e.spawnFunded(new RangedShortcutController(TYPE.get(),e.level()));}
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,4,128);}
        public boolean fundedControllerAdmission(){return true;}public boolean extendedRange(){return true;}public boolean nativeMovement(){return true;}
        public void validate(PowerCatalog.Step step){if(step!=RangedExecutionDefinitions.SHORTCUT)throw new IllegalArgumentException("Private paid personal Shortcut required");}
        public boolean execute(FamilyExecution e){var plan=com.huntersandgates.power.NativeCastCommits.rangedPlan(e);return plan!=null&&plan.shortcutAction()&&e.spawnFunded(new RangedShortcutController(TYPE.get(),e.level()));}
    }
}
