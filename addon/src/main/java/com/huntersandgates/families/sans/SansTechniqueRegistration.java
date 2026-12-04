package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyModule;
import java.util.Set;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Reviewed, player-owned Sans techniques. The native cast frame is the sole entry payment owner. */
public final class SansTechniqueRegistration {
    public static DeferredHolder<EntityType<?>,EntityType<SansSpatialController>> SPATIAL;
    public static DeferredHolder<EntityType<?>,EntityType<SansBoneStructureController>> BONES;
    public static DeferredHolder<EntityType<?>,EntityType<SansSoulController>> SOUL;
    public static DeferredHolder<EntityType<?>,EntityType<SansOrangeController>> ORANGE;
    public static DeferredHolder<EntityType<?>,EntityType<SansSpatialFieldController>> FIELDS;
    private SansTechniqueRegistration() {}
    static void register(FamilyModule.Registrar registrar) {
        SPATIAL=registrar.controller("spatial_technique",SansSpatialController::new,.1f,.1f);
        for(var mode:SansSpatialController.Mode.values())registrar.handler(mode.handler(),new SpatialHandler(mode));
        BONES=registrar.controller("bone_structure",SansBoneStructureController::new,.1f,.1f);
        for(var kind:SansBoneStructureLayout.Kind.values())registrar.handler(kind.handler,new BoneHandler(kind));
        SOUL=registrar.controller("soul_channel",SansSoulController::new,.1f,.1f);
        for(var mode:SansSoulController.Mode.values())registrar.handler(mode.handler,new SoulHandler(mode));
        ORANGE=registrar.controller("orange_bones",SansOrangeController::new,.1f,.1f);
        registrar.handler("orange_bones",new OrangeHandler());
        FIELDS=registrar.controller("spatial_field",SansSpatialFieldController::new,.1f,.1f);
        for(var mode:SansSpatialFieldController.Mode.values())registrar.handler(mode.handler,new FieldHandler(mode));
    }
    private record FieldHandler(SansSpatialFieldController.Mode mode) implements FamilyModule.Handler {
        public Set<String> parameters(){return mode==SansSpatialFieldController.Mode.LAST_CORRIDOR?Set.of("range","radius","duration_ticks","damage"):Set.of("range","radius","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,mode==SansSpatialFieldController.Mode.LAST_CORRIDOR?16:0,mode.lifetime(),48);}
        public boolean fundedControllerAdmission(){return true;}
        public double nativeManaPercent(PowerCatalog.Step step){return mode.percent;}
        public Set<String> controls(){return mode==SansSpatialFieldController.Mode.LAST_CORRIDOR?Set.of("interrupt"):Set.of();}
        public Map<String,FamilyModule.SpendRule> nativeSpends(){return mode==SansSpatialFieldController.Mode.LAST_CORRIDOR?Map.of("pulse",new FamilyModule.SpendRule(1,20)):Map.of();}
        public Map<String,Double> damageBudgets(){return mode==SansSpatialFieldController.Mode.LAST_CORRIDOR?Map.of("pulse",.25):Map.of();}
        public void validate(PowerCatalog.Step step){
            if(step.number("range",0)!=24||step.number("radius",0)!=mode.radius||step.integer("duration_ticks",0)!=mode.lifetime())
                throw new IllegalArgumentException("Unreviewed Sans spatial field geometry or lifetime");
            if(mode==SansSpatialFieldController.Mode.LAST_CORRIDOR&&step.number("damage",0)!=12)throw new IllegalArgumentException("Unreviewed Corridor damage");
        }
        public boolean execute(FamilyExecution e){return e.actor() instanceof ServerPlayer&&e.spawnFunded(new SansSpatialFieldController(FIELDS.get(),e.level()));}
    }
    private static final class OrangeHandler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks","damage");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,12,SansOrangeController.LIFETIME,32);}
        public boolean fundedControllerAdmission(){return true;}
        public double nativeManaPercent(PowerCatalog.Step step){return 5;}
        public void validate(PowerCatalog.Step step){
            if(step.number("range",0)!=16||step.integer("duration_ticks",0)!=SansOrangeController.LIFETIME||step.number("damage",0)!=7)
                throw new IllegalArgumentException("Unreviewed Orange Bones geometry or damage");
        }
        public boolean execute(FamilyExecution e){return e.actor() instanceof ServerPlayer&&e.spawnFunded(new SansOrangeController(ORANGE.get(),e.level()));}
    }
    private record SoulHandler(SansSoulController.Mode mode) implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks","damage");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,mode.lifetime,mode==SansSoulController.Mode.MARIONETTE?128:24);}
        public boolean extendedRange(){return mode==SansSoulController.Mode.MARIONETTE;}
        public boolean fundedControllerAdmission(){return true;}
        public double nativeManaPercent(PowerCatalog.Step step){return mode.percent;}
        public boolean sustainedController(){return mode==SansSoulController.Mode.LEVITATION;}
        public int exitCooldownTicks(){return mode==SansSoulController.Mode.LEVITATION?40:0;}
        public double maxRefundFraction(){return mode==SansSoulController.Mode.DRAIN?.5:0;}
        public Set<String> controls(){return mode==SansSoulController.Mode.MARIONETTE?Set.of("interrupt"):Set.of();}
        public Map<String,FamilyModule.SpendRule> nativeSpends(){return mode==SansSoulController.Mode.DRAIN?Map.of():mode==SansSoulController.Mode.MARIONETTE
                ?Map.of("upkeep",new FamilyModule.SpendRule(1,20),"parallel",new FamilyModule.SpendRule(3,20)):Map.of("upkeep",new FamilyModule.SpendRule(1,20));}
        public void validate(PowerCatalog.Step step){
            if(step.number("range",0)!=(mode==SansSoulController.Mode.MARIONETTE?24:16)||step.integer("duration_ticks",0)!=mode.lifetime
                    ||step.number("damage",0)!=(mode==SansSoulController.Mode.DRAIN?7:0))
                throw new IllegalArgumentException("Unreviewed soul channel range, damage or lifetime");
        }
        public boolean execute(FamilyExecution e){return e.actor() instanceof ServerPlayer&&e.spawnFunded(new SansSoulController(SOUL.get(),e.level(),mode));}
    }
    private record BoneHandler(SansBoneStructureLayout.Kind kind) implements FamilyModule.Handler {
        public boolean npcUseful(net.solocraft.entity.HunterEntity hunter,PowerCatalog.Step step){
            return kind==SansBoneStructureLayout.Kind.WALL&&hunter.getTarget()!=null
                    &&com.huntersandgates.integration.NativeHunterAccess.isValidTarget(hunter,hunter.getTarget())
                    &&hunter.distanceToSqr(hunter.getTarget())<=kind.placement*kind.placement;
        }
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,kind.panels().size(),kind.duration(),32);}
        public boolean fundedControllerAdmission(){return true;}
        public double nativeManaPercent(PowerCatalog.Step step){return kind.percent;}
        public void validate(PowerCatalog.Step step){
            if(step.number("range",0)!=kind.placement||step.integer("duration_ticks",0)!=kind.duration())
                throw new IllegalArgumentException("Unreviewed bone structure geometry or lifetime");
        }
        public boolean execute(FamilyExecution e){return (e.actor() instanceof ServerPlayer||kind==SansBoneStructureLayout.Kind.WALL)
                &&e.spawnFunded(new SansBoneStructureController(BONES.get(),e.level()));}
    }
    private record SpatialHandler(SansSpatialController.Mode mode) implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,mode.lifetime(),mode.range());}
        public boolean fundedControllerAdmission(){return true;}
        public boolean nativeMovement(){return true;}
        public boolean extendedRange(){return mode==SansSpatialController.Mode.CAUSALITY;}
        public Set<String> controls(){return mode==SansSpatialController.Mode.EXCHANGE||mode==SansSpatialController.Mode.CAUSALITY?Set.of("interrupt"):Set.of();}
        public Map<String,FamilyModule.SpendRule> nativeSpends(){return mode==SansSpatialController.Mode.CAUSALITY?Map.of("recall",new FamilyModule.SpendRule(5,1200)):Map.of();}
        public double nativeManaPercent(PowerCatalog.Step step){return mode.percent();}
        public void validate(PowerCatalog.Step step){
            if(step.number("range",0)!=(mode==SansSpatialController.Mode.CAUSALITY?96:mode.range())||step.integer("duration_ticks",0)!=mode.lifetime())
                throw new IllegalArgumentException("Unreviewed Sans spatial range or lifetime");
        }
        public boolean execute(FamilyExecution e){
            return e.actor() instanceof ServerPlayer&&e.spawnFunded(new SansSpatialController(SPATIAL.get(),e.level()));
        }
    }
}
