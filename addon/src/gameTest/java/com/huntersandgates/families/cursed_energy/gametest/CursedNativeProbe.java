package com.huntersandgates.families.cursed_energy.gametest;

import com.huntersandgates.families.cursed_energy.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

public final class CursedNativeProbe implements FamilyGameTestProbe {
    private record Before(float health,int nativeTicks) {}
    private final Map<net.minecraft.world.entity.LivingEntity,Object> preparing=new IdentityHashMap<>();
    private final Map<net.minecraft.world.entity.LivingEntity,Before> placement=new IdentityHashMap<>();
    private final Map<net.minecraft.world.entity.LivingEntity,List<String>> traces=new IdentityHashMap<>();
    private final Map<net.minecraft.world.entity.LivingEntity,Map<net.minecraft.core.BlockPos,net.minecraft.world.level.block.state.BlockState>> scenery=new IdentityHashMap<>();
    private void web(Context context) {
        if(!context.npc())return;
        var feet=context.actor().blockPosition();
        scenery.computeIfAbsent(context.actor(),actor->new HashMap<>()).putIfAbsent(feet,context.helper().getLevel().getBlockState(feet));
        context.helper().getLevel().setBlockAndUpdate(feet,net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState());
    }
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
        // Ordinary fixture terrain contains native movement during the paid
        // cadence too. Chasing an actor-relative opponent must not leave the
        // GameTest's loaded/ticking volume before the final cast.
        web(context);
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
        web(context);
        placement.put(context.actor(),new Before(context.target().getHealth(),context.target().tickCount));
    }
    @Override public Object capture(Context context) {
        Objects.requireNonNull(placement.get(context.actor()),"Actual pre-cast fixture placement is required");
        return new Before(context.target().getHealth(),context.target().tickCount);
    }
    @Override public void afterCast(Context context,Object before) {
        String mode=context.ability().steps().getFirst().text("mode","");
        if(mode.equals("flow"))return;
        int contactTick=mode.equals("sense")?3:10;
        var trace=new ArrayList<String>();traces.put(context.actor(),trace);
        // Readiness was checked at close range in beforeCast. Keep the native
        // opponent out of autonomous melee until this scenario's one contact;
        // repeated native attacks must not refresh the victim's hurt window.
        double waitingDistance=mode.equals("domain")?4.4:12;
        var anchor=context.actor().position();
        context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+12);
        int[] elapsed={0};
        context.helper().startSequence().thenExecuteFor(45,()->{
            int tick=++elapsed[0];
            if(context.actor().isRemoved()||context.target().isRemoved())return;
            if(tick==contactTick) {
                context.target().teleportTo(context.actor().getX(),context.actor().getY(),context.actor().getZ()+2.2);
                if(mode.equals("sense")) { if(context.target() instanceof Mob mob)mob.doHurtTarget(context.actor()); }
                else if(context.actor() instanceof ServerPlayer player)player.attack(context.target());
                else if(context.actor() instanceof Mob mob)mob.doHurtTarget(context.target());
                var after=mode.equals("domain")?anchor:context.actor().position();
                context.target().teleportTo(after.x,after.y,after.z+waitingDistance);
            } else if(tick<contactTick||context.npc()||mode.equals("domain"))
            {
                var after=mode.equals("domain")&&tick>contactTick?anchor:context.actor().position();
                context.target().teleportTo(after.x,after.y,after.z+(tick<contactTick?12:waitingDistance));
            }
            if(Set.of(1,10,11,24,33,34,35,40,45).contains(tick))trace.add("tick="+tick
                    +" hp="+context.target().getHealth()+" hurt="+context.target().invulnerableTime
                    +" range="+context.actor().distanceTo(context.target())
                    +" native_ticks="+context.target().tickCount+" ticking="+context.helper().getLevel().isPositionEntityTicking(context.target().blockPosition())
                    +" actor="+context.actor().position()+" victim="+context.target().position()+" anchor="+anchor
                    +" sight="+com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(context.actor(),context.target())
                    +" valid="+com.huntersandgates.integration.NativeHunterAccess.isValidTarget(context.actor(),context.target())
                    +" budget="+com.huntersandgates.formation.FormationCombatBudget.mayHit(context.actor(),context.target().getUUID())
                    +" damage="+PowerEngine.damage(context.actor(),context.ability().steps().getFirst().number("damage",0))
                    +" fields="+context.helper().getLevel().getEntitiesOfClass(CursedExpression.class,context.actor().getBoundingBox().inflate(24),
                            field->field.ownedBy(context.actor())&&field.sourceAbility().equals(context.ability().id())).stream()
                            .map(field->field.controllerAge()+":"+field.nodes()+":"+field.confirmedReactions()+":observed="+field.observedTarget()).toList());
        });
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) { return 45; }
    @Override public void cleanup(Context context) { preparing.remove(context.actor());retireFixture(context); }
    private void retireFixture(Context context) {
        placement.remove(context.actor());traces.remove(context.actor());
        var blocks=scenery.remove(context.actor());
        if(blocks!=null)blocks.forEach((position,block)->{
            context.helper().getLevel().setBlockAndUpdate(position,block);
            context.helper().assertTrue(context.helper().getLevel().getBlockState(position).equals(block),
                    "Preparation/cast scenery restores each original native block");
        });
    }
    @Override public void verify(Context context,Object captured) {
        var before=(Before)captured;
        try {
            context.helper().assertTrue(context.target().tickCount>=before.nativeTicks()+35,
                    "The real opponent advances native entity ticks throughout observation");
            if(context.npc())context.helper().assertTrue(!((Mob)context.actor()).isNoAi(),
                    "Ordinary fixture containment preserves native NPC AI eligibility");
            var fields=context.helper().getLevel().getEntitiesOfClass(CursedExpression.class,context.actor().getBoundingBox().inflate(24),
                    field->field.ownedBy(context.actor())&&field.sourceAbility().equals(context.ability().id()));
            context.helper().assertTrue(fields.size()==1&&fields.getFirst().leaseValid(),"One canonical paid cursed expression owns its finite state");
            var field=fields.getFirst();
            if(field.mode().equals("flow")) context.helper().assertTrue(field.nodes()>0&&field.nodes()<=4,"Native preparation provides a bounded allocation, not another mana or XP owner");
            else if(field.mode().equals("sense")) context.helper().assertTrue(field.observations()>0&&field.observedTarget()==context.target(),"Residual Sense observes an actual native hostile strike");
            else {
                boolean reacted=field.confirmedReactions()==1&&field.nodes()<CursedEnergyModule.flowCost(field.mode())
                            &&context.target().getHealth()<before.health();
                if(!reacted)com.mojang.logging.LogUtils.getLogger().error("Cursed native release {} trace={}",context.ability().id(),traces.get(context.actor()));
                context.helper().assertTrue(reacted,
                    "A prepared node is spent by a real native melee contact and one admitted delayed/control reaction: "
                            +context.ability().id()+" mode="+field.mode()+" nodes="+field.nodes()+" age="+field.visibleAge()
                            +" reactions="+field.confirmedReactions()+" health="+context.target().getHealth()+" before="+before.health()
                            +" observed="+field.observedTarget()+" expected="+context.target());
            }
        } finally {
            retireFixture(context);
        }
    }
}
