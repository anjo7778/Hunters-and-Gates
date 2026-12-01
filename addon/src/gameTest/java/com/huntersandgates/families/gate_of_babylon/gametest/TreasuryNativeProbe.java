package com.huntersandgates.families.gate_of_babylon.gametest;

import com.huntersandgates.families.gate_of_babylon.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;

/** Native matrix owns skill invocation, progression invariants and player/NPC payment. */
public final class TreasuryNativeProbe implements FamilyGameTestProbe {
    private static final class Before {float targetHealth;Wolf ally;TreasuryController treasury;Arrow threat;}
    public String familyId(){return "gate_of_babylon";}
    public boolean supports(PowerCatalog.Ability ability){return ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.EXTENSION);}
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 85;}
    private static String mode(PowerCatalog.Ability ability){return ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.EXTENSION).findFirst().orElseThrow().text("mode","");}
    public Object capture(Context context){
        var before=new Before();before.targetHealth=context.target().getHealth();
        if(mode(context.ability()).equals("cover")){
            var wolf=EntityType.WOLF.create(context.helper().getLevel());wolf.setOwnerUUID(context.actor().getUUID());wolf.setTame(true,true);wolf.setNoAi(true);wolf.setNoGravity(true);
            wolf.setPos(context.actor().position().add(1,0,0));wolf.setHealth(wolf.getMaxHealth()*.5f);context.helper().getLevel().addFreshEntity(wolf);before.ally=wolf;
        }
        return before;
    }
    public void afterCast(Context context,Object snapshot){
        var before=(Before)snapshot;var found=context.helper().getLevel().getEntitiesOfClass(TreasuryController.class,context.actor().getBoundingBox().inflate(32),c->c.ownedBy(context.actor())&&c.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(found.size()==1,"A native paid treasury skill creates one canonical controller");before.treasury=found.getFirst();
        if(Set.of("shutter","cover","return","rampart").contains(mode(context.ability()))){
            int delay=context.ability().steps().stream().filter(s->s.type()==PowerCatalog.Operator.EXTENSION).findFirst().orElseThrow().integer("charge_ticks",16)+3;
            context.helper().runAfterDelay(delay,()->{
                var victim=before.ally==null?context.actor():before.ally;
                var arrow=new Arrow(EntityType.ARROW,context.helper().getLevel());arrow.setOwner(context.target());arrow.setNoGravity(true);
                Vec3 aim=context.target().getEyePosition().subtract(victim.getEyePosition()).normalize();arrow.setPos(victim.getEyePosition().add(aim.scale(3)));arrow.setDeltaMovement(aim.scale(-.6));
                context.helper().getLevel().addFreshEntity(arrow);before.threat=arrow;
            });
        }
    }
    public void verify(Context context,Object snapshot){
        var before=(Before)snapshot;var treasury=before.treasury;
        context.helper().assertTrue(treasury!=null&&treasury.sourceFamily().equals(familyId())&&treasury.nodeCount()<=64,"Every portal/weapon shares a bounded canonical family source");
        if(Set.of("shutter","cover","return","rampart").contains(mode(context.ability())))
            context.helper().assertTrue(treasury.interceptions()>0&&before.threat!=null&&before.threat.isRemoved(),"A real hostile projectile consumes a finite treasury shutter");
        else context.helper().assertTrue(treasury.hits()>0&&context.target().getHealth()<before.targetHealth,"The real projected trajectories cause confirmed native target damage");
        if(mode(context.ability()).equals("return"))context.helper().assertTrue(treasury.hits()>0,"A returned armament damages a hostile only after its real interception");
        if(before.ally!=null)before.ally.discard();
    }
}
