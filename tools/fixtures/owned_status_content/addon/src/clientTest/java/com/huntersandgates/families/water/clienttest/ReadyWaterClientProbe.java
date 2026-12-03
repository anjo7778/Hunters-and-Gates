package com.huntersandgates.families.water.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.water.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.minecraft.client.Minecraft;

/** Observes the registered production renderer after ordinary native hotbar input. */
public final class ReadyWaterClientProbe implements FamilyClientProbe {
    private boolean rendered;
    public String familyId(){return "water";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals(ReadyWaterModule.ABILITY);}
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability){
        host.action("reset nine-cell frame observation",()->rendered=false);
        host.observeFrames(event->{
            var level=Minecraft.getInstance().level;if(level==null)return;
            for(var entity:level.entitiesForRendering())if(entity instanceof ReadyWaterCells cells&&cells.sourceAbility().equals(ability.id())
                    &&cells.nodes().size()==9&&FamilyRenderAudit.inFrame(ability.id(),"ready_nine_cells"))rendered=true;
        });
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        host.await("observe nine actual production-rendered cells",()->rendered);
        host.action("assert family renderer source and nine-node draw",()->host.check(rendered,"Nine synchronized Water contract cells were drawn by their registered production renderer"));
        host.serverAction("assert real leased controller",player->{
            var cells=player.serverLevel().getEntitiesOfClass(ReadyWaterCells.class,player.getBoundingBox().inflate(16),e->e.ownedBy(player)&&e.sourceAbility().equals(ability.id()));
            host.check(cells.size()==1&&cells.getFirst().nodes().size()==9&&cells.getFirst().leaseValid(),"The rendered nodes belong to one live canonical server controller");
        });
        host.capture("probe_"+ability.id()+"_nine_cells",ability.id(),-1,0);
    }
}
