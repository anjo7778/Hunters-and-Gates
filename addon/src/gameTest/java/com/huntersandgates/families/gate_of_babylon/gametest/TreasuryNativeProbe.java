package com.huntersandgates.families.gate_of_babylon.gametest;

import com.huntersandgates.families.gate_of_babylon.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.solocraft.api.HunterMana;

/** Native matrix owns skill invocation, progression invariants and player/NPC payment. */
public final class TreasuryNativeProbe implements FamilyGameTestProbe {
    private static final class Before {float targetHealth;Wolf ally;TreasuryController treasury;Arrow threat;}
    public String familyId(){return "gate_of_babylon";}
    public boolean supports(PowerCatalog.Ability ability){return ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.EXTENSION);}
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 85;}
    private static String mode(PowerCatalog.Ability ability){return ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.EXTENSION).findFirst().orElseThrow().text("mode","");}
    public void beforePreparation(Context context){
        if(mode(context.ability()).equals("cover")){
            var wolf=EntityType.WOLF.create(context.helper().getLevel());wolf.setOwnerUUID(context.actor().getUUID());wolf.setTame(true,true);wolf.setNoAi(true);wolf.setNoGravity(true);
            wolf.setPos(context.actor().position().add(1,0,0));wolf.setHealth(wolf.getMaxHealth()*.5f);context.helper().getLevel().addFreshEntity(wolf);
        }
    }
    public void beforeCast(Context context){
        if(mode(context.ability()).equals("cover"))coverAlly(context,64).setPos(context.actor().position().add(1,0,0));
    }
    private static Wolf coverAlly(Context context,int range){
        var allies=context.helper().getLevel().getEntitiesOfClass(Wolf.class,context.actor().getBoundingBox().inflate(range),w->context.actor().getUUID().equals(w.getOwnerUUID()));
        context.helper().assertTrue(allies.size()==1,"One independent native ally exists before the paid cover cast");return allies.getFirst();
    }
    public Object capture(Context context){
        var before=new Before();before.targetHealth=context.target().getHealth();
        if(mode(context.ability()).equals("cover"))before.ally=coverAlly(context,6);
        return before;
    }
    public void afterCast(Context context,Object snapshot){
        var before=(Before)snapshot;var found=context.helper().getLevel().getEntitiesOfClass(TreasuryController.class,context.actor().getBoundingBox().inflate(32),c->c.ownedBy(context.actor())&&c.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(found.size()==1,"A native paid treasury skill creates one canonical controller");before.treasury=found.getFirst();
        if(mode(context.ability()).equals("dominion"))blockedOpening(context,before.treasury);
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
    private static double nativeBudget(Context context){
        if(!context.npc())return HunterMana.current(context.actor());
        try{
            var owner=Class.forName("com.nexshey.huntersociety.combat.HunterCombatAIManager");
            return context.actor().getPersistentData().getInt((String)owner.getField("TAG_FATIGUE").get(null));
        }catch(ReflectiveOperationException error){throw new AssertionError("Native NPC upkeep proof requires the existing fatigue owner",error);}
    }
    private static void blockedOpening(Context context,TreasuryController treasury){
        var helper=context.helper();var level=helper.getLevel();var original=new HashMap<BlockPos,BlockState>();
        Vec3 targetPosition=context.target().position();
        try{
            // Place the existing hostile along the clear reserved lane. No new resource,
            // cooldown or progression owner is introduced by this terrain fixture.
            context.target().setPos(context.actor().position().add(12,0,0));
            int charge=context.ability().steps().getFirst().integer("charge_ticks",20);
            while(treasury.controllerAge()<charge-1)treasury.tick();
            int blocked=0;
            for(var node:treasury.nodes())if(node.role()==TreasuryAllocation.Role.READY){
                var pos=BlockPos.containing(node.aperture());original.putIfAbsent(pos,level.getBlockState(pos));level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());blocked++;
            }
            helper.assertTrue(blocked>0&&PowerCombat.hasLoadedLineOfSight(context.actor(),context.target())
                    &&treasury.nodes().stream().anyMatch(n->n.role()==TreasuryAllocation.Role.SHUTTER&&level.noCollision(new AABB(n.aperture().subtract(.16,.16,.16),n.aperture().add(.16,.16,.16)))),
                    "The native upkeep fixture blocks every ready offensive aperture while retaining a clear guard and hostile LOS");
            double budget=nativeBudget(context);treasury.tick();
            helper.assertTrue(treasury.volleys()==0&&nativeBudget(context)==budget,
                    "A blocked opening pays no native "+(context.npc()?"NPC fatigue":"player mana")+" upkeep");
        }finally{original.forEach((pos,state)->level.setBlockAndUpdate(pos,state));context.target().setPos(targetPosition);}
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
