package com.huntersandgates.families.dragon.clienttest;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.dragon.BreathSweepController;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.Map;
import net.minecraft.client.Minecraft;
public final class DragonClientProbe implements FamilyClientProbe {
    private boolean charged,fired;
    public String familyId() { return "dragon"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals("dragon_breath_sweep"); }
    public void beforeCast(Host host,PowerCatalog.Ability ability) {
        host.action("reset actual dragon breath phases",()->{charged=false;fired=false;});
        host.observeFrames(event->{var level=Minecraft.getInstance().level;if(level==null)return;
            for(var entity:level.entitiesForRendering())if(entity instanceof BreathSweepController breath&&breath.sourceAbility().equals(ability.id())){
                if(breath.phaseAge()<12&&FamilyRenderAudit.inFrame(ability.id(),"dragon_breath_charge"))charged=true;
                if(breath.phaseAge()>=12&&breath.beam().lengthSqr()>.04&&FamilyRenderAudit.inFrame(ability.id(),"dragon_breath_firing"))fired=true;
            }
        });
        host.armFrameCapture("probe_"+ability.id()+"_mouth_charge",ability.id(),()->charged,()->Map.of("phase","actual_charging_mouth"));
        host.armFrameCapture("probe_"+ability.id()+"_clipped_stream",ability.id(),()->fired,()->Map.of("phase","actual_clipped_sweep"));
    }
    public void plan(Host host,PowerCatalog.Ability ability) {
        host.await("production mouth charge was drawn",()->charged);
        host.await("production clipped flame stream was drawn",()->fired);
        host.action("assert distinct production breath phases",()->host.check(charged&&fired,"One native breath renders an actual mouth charge and a clipped moving flame stream"));
        host.serverAwait("actual native breath damage settles",player->player.serverLevel().getEntitiesOfClass(BreathSweepController.class,
                player.getBoundingBox().inflate(12),b->b.ownedBy(player)&&b.confirmedHits()>0).size()==1);
        host.serverAction("assert conserved breath channel",player->{var breaths=player.serverLevel().getEntitiesOfClass(BreathSweepController.class,
                player.getBoundingBox().inflate(12),b->b.ownedBy(player));
            host.check(breaths.size()==1&&breaths.getFirst().confirmedHits()>0&&breaths.getFirst().confirmedHits()<=8&&breaths.getFirst().beam().lengthSqr()<=144.01,
                    "The rendered stream belongs to one real finite channel with confirmed native damage and a loaded clipped endpoint");
        });
    }
}
