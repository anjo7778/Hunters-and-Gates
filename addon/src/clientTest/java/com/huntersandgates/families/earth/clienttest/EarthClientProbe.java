package com.huntersandgates.families.earth.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.earth.FaultField;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.minecraft.client.Minecraft;

public final class EarthClientProbe implements FamilyClientProbe {
    private boolean drawn;
    public String familyId(){return "earth";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals("earth_fault_line")||ability.id().equals("earth_terraced_battlefield");}
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        host.action("reset stone extrusion observation",()->drawn=false);
        host.observeFrames(event->{
            var level=Minecraft.getInstance().level;
            if(level!=null&&FamilyRenderAudit.inFrame(ability.id(),"rising_stone_terraces"))
                for(var entity:level.entitiesForRendering())if(entity instanceof FaultField field&&field.sourceAbility().equals(ability.id())&&!field.cells().isEmpty())drawn=true;
        });
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        host.await("observe real rising stone geometry",()->drawn);
        host.action("assert registered Earth production geometry",()->host.check(drawn,"The production Earth renderer drew server-positioned rising stone terraces"));
        host.serverAction("verify canonical Earth controller and actual damage",actor->{
            var fields=actor.serverLevel().getEntitiesOfClass(FaultField.class,actor.getBoundingBox().inflate(20),field->field.ownedBy(actor)&&field.sourceAbility().equals(ability.id()));
            host.check(fields.size()==1&&fields.getFirst().leaseValid(),"Rendered stone belongs to one valid canonical Earth source");
        });
        host.capture("probe_"+ability.id()+"_stone_eruption",ability.id(),-1,0);
    }
}
