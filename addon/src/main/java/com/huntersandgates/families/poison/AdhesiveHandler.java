package com.huntersandgates.families.poison;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import net.solocraft.entity.HunterEntity;

/** The ordinary native scheduler decides whether to spend on this floor bond. */
public final class AdhesiveHandler implements FamilyModule.Handler {
    public Set<String> parameters(){return Set.of("range","duration_ticks","hold_ticks","node_count");}
    public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,1,90,18);}
    public Set<String> controls(){return Set.of("root");}
    public void validate(PowerCatalog.Step step){
        int hold=step.integer("hold_ticks",0),life=step.integer("duration_ticks",0);
        if(step.integer("node_count",0)!=1||hold<10||hold>40||life<35+hold
                ||step.number("range",0)<6||step.number("range",0)>18)
            throw new IllegalArgumentException("Invalid finite adhesive delivery");
    }
    public boolean execute(FamilyExecution execution){
        return execution.spawn(new AdhesiveGlob(PoisonModule.ADHESIVE.get(),execution.level()));
    }
    public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step){
        var target=hunter==null?null:hunter.getTarget();
        return target!=null&&AdhesiveGlob.bindable(hunter,target)&&hunter.distanceToSqr(target)>=4
                &&hunter.distanceToSqr(target)<=12*12&&PowerCombat.hasLoadedLineOfSight(hunter,target);
    }
}
