package com.huntersandgates.families.poison.clienttest;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
public final class PoisonClientProbe implements FamilyClientProbe {
    private boolean flight,impact;
    private boolean closeCapture,cameraInstalled;
    public String familyId(){return "poison";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals("poison_corrosive_spit");}
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        host.action("install scoped native acid capture camera",()->{
            if(cameraInstalled)return;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,false,
                    net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent.class,
                    event->{if(closeCapture)event.setDistance(5.5f);});
            cameraInstalled=true;
        });
        host.action("reset corrosive delivery observations",()->{flight=false;impact=false;});
        host.observeFrames(event->{flight|=FamilyRenderAudit.inFrame(ability.id(),"corrosive_glob");
            impact|=FamilyRenderAudit.inFrame(ability.id(),"corrosive_impact");});
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        host.await("observe native corrosive glob",()->flight);
        host.action("assert real ballistic glob rendering",()->host.check(flight,"The production renderer draws the real travelling acid glob"));
        host.await("observe corrosive impact",()->impact);
        host.action("assert distinct native impact rendering",()->host.check(impact,"The same source changes to finite impact geometry"));
        host.action("use native close acid impact view",()->closeCapture=true);
        host.capture("probe_poison_corrosive_spit_impact",ability.id(),-1,0);
        host.action("release scoped acid capture camera",()->closeCapture=false);
    }
}
