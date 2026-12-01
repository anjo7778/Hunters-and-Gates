package com.huntersandgates.families.dragon.clienttest;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.dragon.BreathSweepController;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
public final class DragonClientProbe implements FamilyClientProbe {
    private boolean charged,fired;
    private boolean chargingNow,firingNow;
    private record Sample(UUID controller,int age,net.minecraft.world.phys.Vec3 end,int hits) {}
    private volatile Sample sample;
    public String familyId() { return "dragon"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals("dragon_breath_sweep"); }
    public void beforeCast(Host host,PowerCatalog.Ability ability) {
        host.action("reset actual dragon breath phases",()->{charged=false;fired=false;chargingNow=false;firingNow=false;sample=null;});
        host.observeFrames(event->{chargingNow=false;firingNow=false;var level=Minecraft.getInstance().level;if(level==null)return;
            for(var entity:level.entitiesForRendering())if(entity instanceof BreathSweepController breath&&breath.sourceAbility().equals(ability.id())){
                sample=new Sample(breath.getUUID(),breath.phaseAge(),breath.beam(),breath.confirmedHits());
                if(breath.phaseAge()>=4&&breath.phaseAge()<12&&FamilyRenderAudit.inFrame(ability.id(),"dragon_breath_charge")){charged=true;chargingNow=true;}
                if(breath.phaseAge()>=16&&breath.beam().lengthSqr()>.04&&FamilyRenderAudit.inFrame(ability.id(),"dragon_breath_firing")){fired=true;firingNow=true;}
            }
        });
        host.armCasterFrameCapture("probe_"+ability.id()+"_mouth_charge",ability.id(),()->chargingNow,()->details("actual_charging_mouth"));
        host.armCasterFrameCapture("probe_"+ability.id()+"_clipped_stream",ability.id(),()->firingNow,()->details("actual_clipped_sweep"));
    }
    public void plan(Host host,PowerCatalog.Ability ability) {
        host.await("production mouth charge was drawn",()->charged);
        host.await("production clipped flame stream was drawn",()->fired);
        host.action("assert distinct production breath phases",()->host.check(charged&&fired,"One native breath renders an actual mouth charge and a clipped moving flame stream"));
        host.serverAwait("actual native breath damage settles",player->player.serverLevel().getEntitiesOfClass(BreathSweepController.class,
                player.getBoundingBox().inflate(12),b->b.ownedBy(player)&&b.confirmedHits()>0).size()==1);
        host.serverAction("assert conserved breath channel",player->{var breaths=player.serverLevel().getEntitiesOfClass(BreathSweepController.class,
                player.getBoundingBox().inflate(12),b->b.ownedBy(player));
            host.check(breaths.size()==1&&sample!=null&&breaths.getFirst().fundedActive()&&breaths.getFirst().getUUID().equals(sample.controller())&&breaths.getFirst().confirmedHits()>0&&breaths.getFirst().confirmedHits()<=8
                    &&breaths.getFirst().position().add(breaths.getFirst().beam()).distanceToSqr(player.position())<=144.0001,
                    "The rendered stream belongs to one real finite channel with confirmed native damage and a loaded clipped endpoint");
        });
    }
    private Map<String,Object> details(String phase) {
        var value=sample;if(value==null)throw new IllegalStateException("No actual breath frame sample");
        return Map.of("phase",phase,"controller_uuid",value.controller().toString(),"phase_age_ticks",value.age(),
                "clipped_endpoint_delta",List.of(value.end().x,value.end().y,value.end().z),"confirmed_native_hits",value.hits());
    }
}
