package com.huntersandgates.families.gate_of_babylon.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.gate_of_babylon.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;

/** Source-specific observations of the production renderer, after real native hotbar input. */
public final class TreasuryClientProbe implements FamilyClientProbe {
    private volatile boolean rendered,flying;private UUID ally;
    private volatile UUID sourceId;private volatile TreasuryController observed;
    private volatile Map<String,Object> nativeState=Map.of();
    public String familyId(){return "gate_of_babylon";}
    public boolean supports(PowerCatalog.Ability ability){return ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.EXTENSION);}
    private static PowerCatalog.Step step(PowerCatalog.Ability ability){return ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.EXTENSION).findFirst().orElseThrow();}
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        String mode=step(ability).text("mode","");
        host.action("reset treasury production-frame observations",()->{rendered=false;flying=false;ally=null;sourceId=null;observed=null;nativeState=Map.of();});
        host.serverAction("place the real treasury opponent beyond the opening array",player->{
            var target=PowerTargets.hostiles(player,24,1).stream().findFirst().orElseThrow();
            target.setPos(player.position().add(PowerTargets.aim(player).scale(12)));target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        });
        host.observeFrames(event->{
            if(event.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
            var level=Minecraft.getInstance().level;if(level==null)return;
            for(var entity:level.entitiesForRendering())if(entity instanceof TreasuryController treasury&&treasury.getUUID().equals(sourceId)&&treasury.sourceAbility().equals(ability.id())&&FamilyRenderAudit.inFrame(ability.id())){
                if(treasury.nodes().stream().anyMatch(n->n.role()!=TreasuryAllocation.Role.RETIRED))rendered=true;
                if(treasury.nodes().stream().anyMatch(n->n.role()==TreasuryAllocation.Role.FLIGHT))flying=true;
            }
        });
        if(!Set.of("shutter","cover","rampart").contains(mode))host.armFrameCapture("probe_"+ability.id()+"_flight",ability.id(),()->flying,
                ()->Map.of("phase","flight","source_controller",String.valueOf(sourceId),"native_state",nativeState));
        if(step(ability).text("mode","").equals("cover"))host.serverAction("prepare an actual eligible ally for treasury cover",player->{
            var wolf=EntityType.WOLF.create(player.serverLevel());wolf.setOwnerUUID(player.getUUID());wolf.setTame(true,true);wolf.setNoAi(true);wolf.setNoGravity(true);
            wolf.setPos(player.position().add(1,0,0));wolf.setHealth(wolf.getMaxHealth()*.5f);player.serverLevel().addFreshEntity(wolf);ally=wolf.getUUID();
        });
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        String mode=step(ability).text("mode","");boolean defense=Set.of("shutter","cover","return","rampart").contains(mode);
        host.serverAction("retain the exact admitted treasury source",player->{
            var found=player.serverLevel().getEntitiesOfClass(TreasuryController.class,player.getBoundingBox().inflate(32),c->c.ownedBy(player)&&c.sourceAbility().equals(ability.id()));
            host.check(found.size()==1,"The paid treasury input admits exactly one canonical controller");observed=found.getFirst();sourceId=observed.getUUID();
        });
        host.await("observe actual golden treasury geometry",()->rendered);
        host.action("assert production treasury renderer",()->host.check(rendered,"Source-matched finite treasury portals/weapons were actually drawn"));
        // The ordinary gallery already photographs this source's opening.
        // Avoid a second serialized readback over a short offensive flight.
        if(defense)host.capture("probe_"+ability.id()+"_apertures",ability.id(),-1,0);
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
            host.serverAwait("observe a released treasury weapon in a production frame",player->{
                var state=new LinkedHashMap<String,Object>();state.put("age",observed.controllerAge());state.put("removed",observed.isRemoved());state.put("volleys",observed.volleys());state.put("hits",observed.hits());state.put("interceptions",observed.interceptions());
                state.put("roles",observed.nodes().stream().collect(java.util.stream.Collectors.groupingBy(n->n.role().name(),java.util.stream.Collectors.counting())));
                state.put("hostiles",PowerTargets.hostiles(player,24,16).size());state.put("player_position",player.position().toString());
                state.put("nearby_husks",player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class,player.getBoundingBox().inflate(24)).stream().limit(4).map(h->Map.of("health",h.getHealth(),"position",h.position().toString(),"width",h.getBbWidth(),"height",h.getBbHeight())).toList());nativeState=Map.copyOf(state);
                if(!flying&&(observed.isRemoved()||observed.controllerAge()>step(ability).integer("charge_ticks",16)+120))throw new IllegalStateException("Treasury source ended without an observed flight frame: "+nativeState);
                return flying;
            });
            host.action("assert real weapon flight",()->host.check(flying,"A released weapon was rendered from its server-owned conserved channel"));
        }
        if(mode.equals("cover"))host.serverAction("remove only the disposable cover ally",player->{if(ally!=null&&player.serverLevel().getEntity(ally)instanceof Wolf wolf)wolf.discard();ally=null;});
    }
}
