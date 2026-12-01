package com.huntersandgates.families.poison.clienttest;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
public final class PoisonClientProbe implements FamilyClientProbe {
    private boolean flight,impact;
    private boolean closeCaptured;
    public String familyId(){return "poison";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals("poison_corrosive_spit")||ability.id().equals("poison_adhesive_venom");}
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        boolean adhesive=ability.id().equals("poison_adhesive_venom");
        String flightTag=adhesive?"adhesive_flight":"corrosive_glob",impactTag=adhesive?"adhesive_bond":"corrosive_impact";
        host.action("reset corrosive delivery observations",()->{flight=false;impact=false;closeCaptured=false;});
        host.observeFrames(event->{flight|=FamilyRenderAudit.inFrame(ability.id(),flightTag);
            impact|=FamilyRenderAudit.inFrame(ability.id(),impactTag);});
        host.armCasterFrameCapture("probe_"+ability.id()+"_close",ability.id(),
                ()->FamilyRenderAudit.inFrame(ability.id(),impactTag),()->{
                    closeCaptured=true;
                    return java.util.Map.of("actor","player","source",ability.id(),"family","poison","geometry",impactTag);
                });
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        if(ability.id().equals("poison_adhesive_venom")){
            host.await("observe actual adhesive flight",()->flight);
            host.await("observe actual adhesive floor bond",()->impact);
            host.action("assert separate production flight and bond geometry",()->host.check(flight&&impact,
                    "The actual pellet becomes a grounded ankle lattice on native contact"));
            host.serverAction("assert real source-owned adhesive control",player->{
                var globs=player.serverLevel().getEntitiesOfClass(com.huntersandgates.families.poison.AdhesiveGlob.class,
                        player.getBoundingBox().inflate(24),g->g.ownedBy(player));
                host.check(globs.size()==1&&globs.getFirst().leaseValid()&&globs.getFirst().holding()
                                &&globs.getFirst().targetEntity() instanceof net.minecraft.world.entity.LivingEntity target
                                &&com.huntersandgates.platform.PowerOperations.controlled(target,"root"),
                        "The rendered adhesive bond is backed by actual finite native control");
            });
            host.await("native close adhesive framebuffer saved",()->closeCaptured);
            host.capture("probe_poison_adhesive_venom_bond",ability.id(),-1,0);return;
        }
        host.await("observe native corrosive glob",()->flight);
        host.action("assert real ballistic glob rendering",()->host.check(flight,"The production renderer draws the real travelling acid glob"));
        host.await("observe corrosive impact",()->impact);
        host.action("assert distinct native impact rendering",()->host.check(impact,"The same source changes to finite impact geometry"));
        host.await("native close corrosive framebuffer saved",()->closeCaptured);
        host.capture("probe_poison_corrosive_spit_impact",ability.id(),-1,0);
    }
}
