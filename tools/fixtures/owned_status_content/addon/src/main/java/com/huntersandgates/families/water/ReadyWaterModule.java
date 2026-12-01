package com.huntersandgates.families.water;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Disposable contribution proof, not a completed Water technique. */
public final class ReadyWaterModule implements FamilyModule {
    public static final String ABILITY="water_ready_contract_cells";
    public static final String SELF="water_ready_status_self",ALLY="water_ready_status_ally",HOSTILE="water_ready_status_hostile";
    public static DeferredHolder<EntityType<?>,EntityType<ReadyWaterCells>> CELLS;
    public static DeferredHolder<EntityType<?>,EntityType<ReadyWaterStatus>> STATUS;
    public String familyId(){return "water";}
    public void register(Registrar registrar){
        CELLS=registrar.controller("ready_cells",ReadyWaterCells::new,.25f,.25f);
        registrar.handler("ready_cells",new CellsHandler());
        registrar.handler("default_denied",new DefaultDenied());
        STATUS=registrar.controller("ready_status",ReadyWaterStatus::new,.25f,.25f);
        registrar.handler("status_undeclared",new UndeclaredStatus());
        registrar.handler("status_self",new StatusHandler("self","minecraft:speed",StatusRule.Relation.SELF));
        registrar.handler("status_ally",new StatusHandler("ally","minecraft:speed",StatusRule.Relation.ALLY_OR_SELF));
        registrar.handler("status_hostile",new StatusHandler("hostile","minecraft:slowness",StatusRule.Relation.HOSTILE));
    }
    public static class DefaultDenied implements Handler {
        public Set<String> parameters(){return Set.of();}
        public void validate(PowerCatalog.Step step){}
        public boolean execute(FamilyExecution execution){return false;}
    }
    private static final class CellsHandler extends DefaultDenied {
        @Override public Set<String> parameters(){return Set.of("mode","node_count","range","duration_ticks","damage");}
        @Override public Limits limits(){return new Limits(1,9,100,12);}
        @Override public void validate(PowerCatalog.Step step){
            if(!step.text("mode","").equals("nine_cells")||step.integer("node_count",0)!=9
                    ||step.number("damage",0)<=0||step.number("damage",0)>4)
                throw new IllegalArgumentException("Only the reviewed nine-cell contract is supported");
        }
        @Override public boolean execute(FamilyExecution execution){return execution.spawn(new ReadyWaterCells(CELLS.get(),execution.level()));}
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step){
            return hunter!=null&&hunter.getTarget()!=null&&hunter.getTarget().isAlive()
                    &&hunter.distanceToSqr(hunter.getTarget())<=144
                    &&com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(hunter,hunter.getTarget());
        }
    }
    /** The first canonical SELF step intentionally has the default empty capability. */
    private static class UndeclaredStatus extends DefaultDenied {
        @Override public Set<String> parameters(){return Set.of("recipient","effect","amplifier","duration_ticks","range");}
        @Override public Limits limits(){return new Limits(0,0,80,8);}
        @Override public void validate(PowerCatalog.Step step){
            if(!Set.of("self","ally","hostile").contains(step.text("recipient",""))||step.integer("amplifier",-1)!=0
                    ||step.integer("duration_ticks",0)!=80||step.number("range",0)!=8)
                throw new IllegalArgumentException("Only explicit bounded status proof parameters are supported");
        }
        @Override public boolean execute(FamilyExecution execution){
            if(execution.status(execution.actor(),new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,80,0)))
                throw new AssertionError("An undeclared EXTENSION must never fall through to untracked player addEffect");
            return false;
        }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step){return hunter!=null&&hunter.isAlive();}
    }
    private static final class StatusHandler extends UndeclaredStatus {
        private final String recipient,effect;private final StatusRule.Relation relation;
        StatusHandler(String recipient,String effect,StatusRule.Relation relation){this.recipient=recipient;this.effect=effect;this.relation=relation;}
        @Override public Limits limits(){return new Limits(1,0,80,8);}
        @Override public Set<StatusRule> statusRules(){return Set.of(new StatusRule(effect,relation,0,80));}
        @Override public void validate(PowerCatalog.Step step){
            super.validate(step);if(!recipient.equals(step.text("recipient",""))||!effect.equals(step.text("effect","")))
                throw new IllegalArgumentException("Unreviewed status recipient or effect");
        }
        @Override public boolean execute(FamilyExecution execution){return execution.spawn(new ReadyWaterStatus(STATUS.get(),execution.level()));}
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step){
            if(hunter==null||!hunter.isAlive())return false;
            return switch(recipient){
                case "self"->!hunter.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED);
                case "ally"->com.huntersandgates.platform.PowerTargets.allies(hunter,8).stream().anyMatch(e->e!=hunter&&!e.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED));
                default->hunter.getTarget()!=null&&com.huntersandgates.integration.NativeHunterAccess.isValidTarget(hunter,hunter.getTarget())
                        &&hunter.distanceToSqr(hunter.getTarget())<=64&&!hunter.getTarget().hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
            };
        }
    }
}
