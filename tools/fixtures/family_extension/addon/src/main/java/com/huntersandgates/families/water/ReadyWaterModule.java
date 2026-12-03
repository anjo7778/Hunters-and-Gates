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
    public static DeferredHolder<EntityType<?>,EntityType<ReadyWaterCells>> CELLS;
    public String familyId(){return "water";}
    public void register(Registrar registrar){
        CELLS=registrar.controller("ready_cells",ReadyWaterCells::new,.25f,.25f);
        registrar.handler("ready_cells",new CellsHandler());
        registrar.handler("default_denied",new DefaultDenied());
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
}
