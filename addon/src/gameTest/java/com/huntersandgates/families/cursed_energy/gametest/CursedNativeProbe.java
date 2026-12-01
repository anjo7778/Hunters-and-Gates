package com.huntersandgates.families.cursed_energy.gametest;

import com.huntersandgates.families.cursed_energy.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

public final class CursedNativeProbe implements FamilyGameTestProbe {
    private record Before(float health,net.minecraft.core.BlockPos feet,net.minecraft.world.level.block.state.BlockState block) {}
    @Override public String familyId() { return "cursed_energy"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step->step.text("handler","").equals("cursed_energy:expression")); }
    @Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability) {
        String mode=ability.steps().getFirst().text("mode","");
        return CursedEnergyModule.flowCost(mode)>0?List.of(new Prerequisite("cursed_energy_cursed_flow",3)):List.of();
    }
    @Override public Object capture(Context context) {
        context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+3.8);
        var feet=context.actor().blockPosition();var block=context.helper().getLevel().getBlockState(feet);
        if(context.npc())context.helper().getLevel().setBlockAndUpdate(feet,net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState());
        return new Before(context.target().getHealth(),feet,block);
    }
    @Override public void afterCast(Context context,Object before) {
        String mode=context.ability().steps().getFirst().text("mode","");
        if(mode.equals("flow"))return;
        int contactTick=mode.equals("sense")?3:10;
        // Keep the actual opponent outside ordinary melee reach until the explicit
        // contact stimulus. Disabling a hunter's AI would invalidate its lease.
        for(int tick=1;tick<contactTick;tick++)context.helper().runAfterDelay(tick,()->
                context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+3.8));
        context.helper().runAfterDelay(mode.equals("sense")?3:10,()->{
            context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+2.2);
            if(mode.equals("sense")) { if(context.target() instanceof Mob mob)mob.doHurtTarget(context.actor()); }
            else if(context.actor() instanceof ServerPlayer player)player.attack(context.target());
            else if(context.actor() instanceof Mob mob)mob.doHurtTarget(context.target());
        });
        if(context.npc())for(int tick=contactTick+1;tick<45;tick++)context.helper().runAfterDelay(tick,()->
                context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+3.8));
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) { return 45; }
    @Override public void verify(Context context,Object captured) {
        var before=(Before)captured;
        try {
            var fields=context.helper().getLevel().getEntitiesOfClass(CursedExpression.class,context.actor().getBoundingBox().inflate(24),
                    field->field.ownedBy(context.actor())&&field.sourceAbility().equals(context.ability().id()));
            context.helper().assertTrue(fields.size()==1&&fields.getFirst().leaseValid(),"One canonical paid cursed expression owns its finite state");
            var field=fields.getFirst();
            if(field.mode().equals("flow")) context.helper().assertTrue(field.nodes()>0&&field.nodes()<=4,"Native preparation provides a bounded allocation, not another mana or XP owner");
            else if(field.mode().equals("sense")) context.helper().assertTrue(field.observations()>0&&field.observedTarget()==context.target(),"Residual Sense observes an actual native hostile strike");
            else context.helper().assertTrue(field.confirmedReactions()==1&&field.nodes()<CursedEnergyModule.flowCost(field.mode())
                            &&context.target().getHealth()<before.health(),
                    "A prepared node is spent by a real native melee contact and one admitted delayed/control reaction: "
                            +context.ability().id()+" mode="+field.mode()+" nodes="+field.nodes()+" age="+field.visibleAge()
                            +" reactions="+field.confirmedReactions()+" health="+context.target().getHealth()+" before="+before.health());
        } finally { if(context.npc())context.helper().getLevel().setBlockAndUpdate(before.feet(),before.block()); }
    }
}
