package com.huntersandgates.families.super_strength.clienttest;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.super_strength.GroundGrip;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.minecraft.world.phys.Vec3;
public final class SuperStrengthClientProbe implements FamilyClientProbe {
    private boolean drawn;
    private boolean closeCaptured;
    public String familyId(){return "super_strength";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals("super_strength_ground_grapple");}
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        host.action("reset grounded grip observations",()->{drawn=false;closeCaptured=false;});
        host.serverAction("prepare actual close physical contact",player->{
            var targets=PowerTargets.hostiles(player,8,1);
            host.check(!targets.isEmpty(),"Ground Grapple has a real eligible hostile fixture");
            if(targets.isEmpty())return;
            targets.getFirst().setPos(player.position().add(PowerTargets.aim(player).multiply(1,0,1).normalize().scale(2)));
            targets.getFirst().setDeltaMovement(Vec3.ZERO);
        });
        host.observeFrames(event->drawn|=FamilyRenderAudit.inFrame(ability.id(),"ground_grip"));
        host.armCasterFrameCapture("probe_super_strength_ground_grapple_close",ability.id(),
                ()->FamilyRenderAudit.inFrame(ability.id(),"ground_grip"),()->{
                    closeCaptured=true;
                    return java.util.Map.of("actor","player","source",ability.id(),"family","super_strength","geometry","ground_grip");
                });
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        host.await("observe actual physical brace geometry",()->drawn);
        host.action("assert production contact rendering",()->host.check(drawn,"The production renderer draws the actual contact bodies"));
        host.serverAction("assert grounded native hold",player->{
            var grips=player.serverLevel().getEntitiesOfClass(GroundGrip.class,player.getBoundingBox().inflate(8),g->g.ownedBy(player));
            host.check(grips.size()==1&&grips.getFirst().leaseValid()&&grips.getFirst().holding(),"The visible hold has one canonical native restraint owner");
        });
        host.await("native close contact framebuffer saved",()->closeCaptured);
        host.capture("probe_super_strength_ground_grapple_contact",ability.id(),-1,0);
    }
}
