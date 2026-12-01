package com.huntersandgates.families.earth;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Ground-connected eruptions; shared leases retain all policy, payment and cleanup. */
public final class EarthModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>,EntityType<FaultField>> FIELDS;
    public String familyId(){return "earth";}
    public void register(Registrar registrar){
        FIELDS=registrar.controller("fault_field",FaultField::new,.25f,.25f);
        registrar.handler("fault_field",new FaultHandler());
    }
    public static final class FaultHandler implements Handler {
        public Set<String> parameters(){return Set.of("mode","node_count","range","duration_ticks","charge_ticks","damage");}
        public Limits limits(){return new Limits(1,9,180,16);}
        public Set<String> controls(){return Set.of("root");}
        public void validate(PowerCatalog.Step step){
            String mode=step.text("mode","");
            int count=mode.equals("fault_line")?4:mode.equals("terraces")?9:-1;
            if(count<0||step.integer("node_count",0)!=count||step.number("damage",0)<=0||step.number("damage",0)>6
                    ||step.number("charge_ticks",0)!=step.integer("charge_ticks",0)
                    ||step.integer("charge_ticks",0)<12||step.integer("charge_ticks",0)>30
                    ||step.integer("duration_ticks",0)<80||step.number("range",0)!=16)
                throw new IllegalArgumentException("Earth supports only bounded ground-connected faults and terraces");
        }
        public boolean execute(FamilyExecution execution){return execution.spawn(new FaultField(FIELDS.get(),execution.level()));}
        public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step){
            var target=hunter.getTarget();
            return target!=null&&target.isAlive()&&hunter.distanceToSqr(target)<=16*16
                    &&Math.abs(hunter.getY()-target.getY())<.7&&PowerCombat.hasLoadedLineOfSight(hunter,target);
        }
    }
}
