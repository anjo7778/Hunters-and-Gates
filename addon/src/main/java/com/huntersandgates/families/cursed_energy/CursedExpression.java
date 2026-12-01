package com.huntersandgates.families.cursed_energy;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Finite prepared nodes route confirmed native melee, never a second mana pool. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class CursedExpression extends LeasedFamilyController {
    private static final EntityDataAccessor<String> MODE=SynchedEntityData.defineId(CursedExpression.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> NODES=SynchedEntityData.defineId(CursedExpression.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(CursedExpression.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET=SynchedEntityData.defineId(CursedExpression.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BINDING=SynchedEntityData.defineId(CursedExpression.class,EntityDataSerializers.BOOLEAN);
    private static final ThreadLocal<Boolean> RESOLVING=ThreadLocal.withInitial(()->false);
    private record Contact(UUID target,int due,int until,boolean binding) {}
    private final List<Contact> pending=new ArrayList<>();
    private final Set<UUID> contacted=new HashSet<>();
    private FamilyExecution source;
    private int allocated,confirmed,observations;
    private boolean inheritedBinding;
    private Vec3 anchor;

    public CursedExpression(EntityType<? extends CursedExpression> type,Level level) { super(type,level); }
    void allocation(int count,boolean binding) { allocated=count; inheritedBinding=binding; }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {
        builder.define(MODE,"");builder.define(NODES,0);builder.define(AGE,0);builder.define(TARGET,-1);builder.define(BINDING,false);
    }
    @Override protected boolean initialize(FamilyExecution execution) {
        source=execution; String mode=execution.step().text("mode","");
        if(execution.hostiles(16,1).isEmpty()||allocated!=CursedEnergyModule.flowCost(mode))return false;
        entityData.set(MODE,mode); anchor=execution.actor().position(); setPos(anchor.add(0,.2,0));
        boolean binding=inheritedBinding;
        if(mode.equals("flow")) {
            binding=execution.actor() instanceof net.solocraft.entity.HunterEntity hunter
                    ?hunter.getTarget()!=null&&hunter.getTarget().getDeltaMovement().horizontalDistanceSqr()>.01:execution.actor().isShiftKeyDown();
            entityData.set(NODES,flowCapacity(execution.actor()));
        } else entityData.set(NODES,mode.equals("sense")?1:allocated);
        entityData.set(BINDING,binding);
        return true;
    }
    private static int flowCapacity(LivingEntity actor) {
        return switch(PowerProgression.effective(actor,"cursed_energy")) { case BEGINNER,INTERMEDIATE,ADVANCED -> 2; case EXPERT -> 3; default -> 4; };
    }
    public static CursedExpression flow(LivingEntity actor,int required) {
        return actor.level().getEntitiesOfClass(CursedExpression.class,actor.getBoundingBox().inflate(32),
                field->field.ownedBy(actor)&&field.mode().equals("flow")&&field.leaseValid()&&field.available()>=required)
                .stream().findFirst().orElse(null);
    }
    public int available() { return source==null?0:Math.min(entityData.get(NODES),flowCapacity(source.actor())); }
    boolean transfer(int count) {
        if(count<1||count>2||!mode().equals("flow")||!leaseValid()||available()<count)return false;
        entityData.set(NODES,available()-count); return true;
    }
    public String mode() { return entityData.get(MODE); }
    public int nodes() { return entityData.get(NODES); }
    public int visibleAge() { return entityData.get(AGE); }
    public boolean bindingExpression() { return entityData.get(BINDING); }
    public Entity observedTarget() { return level().getEntity(entityData.get(TARGET)); }
    public int confirmedReactions() { return confirmed; }
    public int observations() { return observations; }
    public static boolean blackFlashWindow(int age) { return age>=8&&age<=14; }

    @SubscribeEvent public static void nativeMelee(LivingDamageEvent.Post event) {
        if(RESOLVING.get()||event.getEntity().level().isClientSide||event.getNewDamage()<=0
                ||!(event.getSource().getEntity() instanceof LivingEntity attacker)
                ||event.getSource().getDirectEntity()!=attacker
                ||!(event.getSource().is(DamageTypes.PLAYER_ATTACK)||event.getSource().is(DamageTypes.MOB_ATTACK)))return;
        var victim=event.getEntity();
        for(var field:attacker.level().getEntitiesOfClass(CursedExpression.class,attacker.getBoundingBox().inflate(16),
                candidate->candidate.ownedBy(attacker)&&candidate.leaseValid()).stream().limit(4).toList()) field.contact(victim);
        // Sense records a witnessed native strike, not private character data or an invented receipt.
        for(var field:attacker.level().getEntitiesOfClass(CursedExpression.class,attacker.getBoundingBox().inflate(16),
                candidate->candidate.mode().equals("sense")&&candidate.leaseValid()).stream().limit(16).toList()) {
            var execution=field.source;
            if(NativeHunterAccess.isValidTarget(execution.actor(),attacker)
                    &&PowerTargets.ally(execution.actor(),victim)&&PowerCombat.hasLoadedLineOfSight(execution.actor(),attacker)) {
                field.entityData.set(TARGET,attacker.getId());field.observations=Math.min(64,field.observations+1);
            }
        }
    }
    private void contact(LivingEntity victim) {
        if(source==null||!source.valid()||Set.of("flow","sense").contains(mode())||nodes()<1
                ||pending.size()>=4||contacted.contains(victim.getUUID())
                ||source.actor().distanceToSqr(victim)>16||!NativeHunterAccess.isValidTarget(source.actor(),victim))return;
        if(mode().equals("domain")&&(source.actor().position().distanceToSqr(anchor)>25||victim.position().distanceToSqr(anchor)>25))return;
        contacted.add(victim.getUUID());entityData.set(NODES,nodes()-1);
        if(mode().equals("black_flash")&&!blackFlashWindow(controllerAge()))return;
        boolean binding=mode().equals("residue")||mode().equals("domain")&&bindingExpression()
                ||mode().equals("refined")&&(source.actor() instanceof net.solocraft.entity.HunterEntity
                ?victim.getDeltaMovement().horizontalDistanceSqr()>.01:source.actor().isShiftKeyDown());
        entityData.set(BINDING,binding);entityData.set(TARGET,victim.getId());
        pending.add(new Contact(victim.getUUID(),controllerAge()+(binding?1:mode().equals("black_flash")?1:24),controllerAge()+32,binding));
    }
    @Override protected void serverTick(FamilyExecution execution,int age) {
        entityData.set(AGE,age);
        if(mode().equals("domain")) { if(execution.actor().position().distanceToSqr(anchor)>25) { discard(); return; } }
        else setPos(execution.actor().position().add(0,.2,0));
        if(mode().equals("flow")) { entityData.set(NODES,available()); if(nodes()==0)discard(); return; }
        for(var contact:List.copyOf(pending)) {
            if(age<contact.due())continue;
            var entity=execution.level().getEntity(contact.target());
            if(age>contact.until()||!(entity instanceof LivingEntity victim)||!victim.isAlive()) { pending.remove(contact);continue; }
            if(mode().equals("domain")&&victim.position().distanceToSqr(anchor)>25) { pending.remove(contact);continue; }
            // A timed release never clears or outranks the native melee hurt window.
            // Wait a bounded interval for the existing damage owner to admit a hit.
            if(!contact.binding()&&victim.invulnerableTime>0)continue;
            pending.remove(contact);
            RESOLVING.set(true);
            try {
                boolean changed;
                if(contact.binding()) changed=Set.of("root","stasis","suppress","pull","metal_pull","lift","tether","confuse","interrupt",
                        "blue_soul","soul_slam","gravity_reverse","soul_lock").stream().noneMatch(mode->PowerOperations.controlled(victim,mode))
                        &&execution.control(victim,"root",60);
                else changed=execution.hit(victim,execution.step().number("damage",0));
                if(changed&&execution.valid()) {
                    confirmed++;
                    execution.effect(com.huntersandgates.entity.PowerEffectEntity.BURST,victim.getBoundingBox().getCenter(),victim.getEyePosition(),.7f,20);
                    if(mode().equals("black_flash")) {
                        execution.level().sendParticles(ParticleTypes.CRIT,victim.getX(),victim.getY()+1,victim.getZ(),12,.25,.4,.25,.08);
                        execution.level().playSound(null,victim.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.PLAYERS,.8f,.85f);
                    }
                }
            } finally { RESOLVING.set(false); }
        }
    }
    @Override protected void cleanup(FamilyExecution execution) {
        pending.clear();PowerOperations.releaseControls(execution.actor(),execution.lease());
    }
}
