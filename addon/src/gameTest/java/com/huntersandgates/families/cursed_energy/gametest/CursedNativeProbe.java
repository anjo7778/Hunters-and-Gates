package com.huntersandgates.families.cursed_energy.gametest;

import com.huntersandgates.families.cursed_energy.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

public final class CursedNativeProbe implements FamilyGameTestProbe {
    private record Before(float health,net.minecraft.core.BlockPos feet,net.minecraft.world.level.block.state.BlockState block) {}
    private final Map<net.minecraft.world.entity.LivingEntity,Object> preparing=new IdentityHashMap<>();
    private final Map<net.minecraft.world.entity.LivingEntity,Before> placement=new IdentityHashMap<>();
    @Override public String familyId() { return "cursed_energy"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step->step.text("handler","").equals("cursed_energy:expression")); }
    @Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability) {
        String mode=ability.steps().getFirst().text("mode","");
        return CursedEnergyModule.flowCost(mode)>0?List.of(new Prerequisite("cursed_energy_cursed_flow",3)):List.of();
    }
    @Override public void beforePreparation(Context context) {
        if(!context.npc()||prerequisites(context.ability()).isEmpty())return;
        preparing.entrySet().removeIf(entry->entry.getKey().isRemoved());
        context.helper().assertTrue(!preparing.containsKey(context.actor()),"One controlled encounter starts one paid preparation plan");
        var scenario=new Object();preparing.put(context.actor(),scenario);
        context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+14);
        // One bounded sequence avoids modifying GameTest's currently iterated
        // callback map with hundreds of runAfterDelay registrations.
        context.helper().startSequence().thenExecuteFor(250,()->{
            if(preparing.get(context.actor())==scenario&&!context.actor().isRemoved()&&!context.target().isRemoved())
                context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+14);
        });
    }
    @Override public void beforeCast(Context context) {
        preparing.remove(context.actor());placement.entrySet().removeIf(entry->entry.getKey().isRemoved());
        context.helper().assertTrue(!placement.containsKey(context.actor()),"One final native readiness window admits one explicit cast");
        context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+3.8);
        var feet=context.actor().blockPosition();var block=context.helper().getLevel().getBlockState(feet);
        if(context.npc())context.helper().getLevel().setBlockAndUpdate(feet,net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState());
        placement.put(context.actor(),new Before(context.target().getHealth(),feet,block));
    }
    @Override public Object capture(Context context) {
        var setup=Objects.requireNonNull(placement.get(context.actor()),"Actual pre-cast fixture placement is required");
        return new Before(context.target().getHealth(),setup.feet(),setup.block());
    }
    @Override public void afterCast(Context context,Object before) {
        String mode=context.ability().steps().getFirst().text("mode","");
        if(mode.equals("flow"))return;
        int contactTick=mode.equals("sense")?3:10;
        int[] elapsed={0};
        context.helper().startSequence().thenExecuteFor(45,()->{
            int tick=++elapsed[0];
            if(context.actor().isRemoved()||context.target().isRemoved())return;
            if(tick==contactTick) {
                context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+2.2);
                if(mode.equals("sense")) { if(context.target() instanceof Mob mob)mob.doHurtTarget(context.actor()); }
                else if(context.actor() instanceof ServerPlayer player)player.attack(context.target());
                else if(context.actor() instanceof Mob mob)mob.doHurtTarget(context.target());
            } else if(tick<contactTick||context.npc())
                context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+3.8);
        });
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
        } finally {
            placement.remove(context.actor());
            if(context.npc())context.helper().getLevel().setBlockAndUpdate(before.feet(),before.block());
        }
    }
}
