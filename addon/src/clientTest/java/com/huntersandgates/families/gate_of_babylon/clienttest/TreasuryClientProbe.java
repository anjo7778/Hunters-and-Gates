package com.huntersandgates.families.gate_of_babylon.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.gate_of_babylon.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;

/** Source-specific observations of the production renderer, after real native hotbar input. */
public final class TreasuryClientProbe implements FamilyClientProbe {
    private boolean rendered,flying;private UUID ally;
    public String familyId(){return "gate_of_babylon";}
    public boolean supports(PowerCatalog.Ability ability){return ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.EXTENSION);}
    private static PowerCatalog.Step step(PowerCatalog.Ability ability){return ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.EXTENSION).findFirst().orElseThrow();}
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        host.action("reset treasury production-frame observations",()->{rendered=false;flying=false;ally=null;});
        host.observeFrames(event->{
            var level=Minecraft.getInstance().level;if(level==null)return;
            for(var entity:level.entitiesForRendering())if(entity instanceof TreasuryController treasury&&treasury.sourceAbility().equals(ability.id())&&FamilyRenderAudit.inFrame(ability.id())){
                if(treasury.nodes().stream().anyMatch(n->n.role()!=TreasuryAllocation.Role.RETIRED))rendered=true;
                if(treasury.nodes().stream().anyMatch(n->n.role()==TreasuryAllocation.Role.FLIGHT))flying=true;
            }
        });
        if(step(ability).text("mode","").equals("cover"))host.serverAction("prepare an actual eligible ally for treasury cover",player->{
            var wolf=EntityType.WOLF.create(player.serverLevel());wolf.setOwnerUUID(player.getUUID());wolf.setTame(true,true);wolf.setNoAi(true);wolf.setNoGravity(true);
            wolf.setPos(player.position().add(1,0,0));wolf.setHealth(wolf.getMaxHealth()*.5f);player.serverLevel().addFreshEntity(wolf);ally=wolf.getUUID();
        });
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        String mode=step(ability).text("mode","");boolean defense=Set.of("shutter","cover","return","rampart").contains(mode);
        host.await("observe actual golden treasury geometry",()->rendered);
        host.action("assert production treasury renderer",()->host.check(rendered,"Source-matched finite treasury portals/weapons were actually drawn"));
        host.capture("probe_"+ability.id()+"_apertures",ability.id(),-1,0);
        if(defense){
            host.serverAwait("wait for a charged canonical treasury",player->player.serverLevel().getEntitiesOfClass(TreasuryController.class,player.getBoundingBox().inflate(32),c->c.ownedBy(player)&&c.sourceAbility().equals(ability.id())).stream().anyMatch(c->c.controllerAge()>=step(ability).integer("charge_ticks",16)));
            host.serverAction("send an actual hostile projectile toward treasury protection",player->{
                var target=PowerTargets.hostiles(player,24,1).stream().findFirst().orElseThrow();
                var victim=ally!=null&&player.serverLevel().getEntity(ally)instanceof Wolf wolf?wolf:player;
                var aim=target.getEyePosition().subtract(victim.getEyePosition()).normalize();var arrow=new Arrow(EntityType.ARROW,player.serverLevel());
                arrow.setOwner(target);arrow.setNoGravity(true);arrow.setPos(victim.getEyePosition().add(aim.scale(3)));arrow.setDeltaMovement(aim.scale(-.6));player.serverLevel().addFreshEntity(arrow);
            });
            host.serverAwait("observe real treasury interception",player->player.serverLevel().getEntitiesOfClass(TreasuryController.class,player.getBoundingBox().inflate(32),c->c.ownedBy(player)&&c.sourceAbility().equals(ability.id())).stream().anyMatch(c->c.interceptions()>0));
        }
        if(!defense||mode.equals("return")){
            host.await("observe a released treasury weapon in a production frame",()->flying);
            host.action("assert real weapon flight",()->host.check(flying,"A released weapon was rendered from its server-owned conserved channel"));
            host.capture("probe_"+ability.id()+"_flight",ability.id(),-1,0);
        }
        if(mode.equals("cover"))host.serverAction("remove only the disposable cover ally",player->{if(ally!=null&&player.serverLevel().getEntity(ally)instanceof Wolf wolf)wolf.discard();ally=null;});
    }
}
