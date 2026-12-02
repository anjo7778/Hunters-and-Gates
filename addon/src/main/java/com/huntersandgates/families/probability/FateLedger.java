package com.huntersandgates.families.probability;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Finite unsaved declaration: three distinct targets, at most three rolls and one success. */
public final class FateLedger extends LeasedFamilyController {
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(FateLedger.class,EntityDataSerializers.COMPOUND_TAG);
    public record Slot(Vec3 lastSeen,int state) {} // 0 blank, 1 pending, 2 failed, 3 confirmed, 4 forfeited, 5 native-blocked
    private final List<UUID> targets=new ArrayList<>(3);
    private final Map<UUID,Vec3> lastSeen=new HashMap<>();
    private final Set<UUID> confirmed=new HashSet<>();
    private OutcomeLedger ledger;
    private String mode,resolveSource="";
    private int capacity,charge,confirmedHits,lastResolve=-100;
    public FateLedger(EntityType<? extends FateLedger> type,Level level) { super(type,level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) { builder.define(FRAME,new CompoundTag()); }
    @Override protected boolean initialize(FamilyExecution execution) {
        capacity=execution.step().integer("node_count",1); charge=execution.step().integer("charge_ticks",20); mode=execution.step().text("mode","");
        double range=execution.step().number("range",20);
        var primary=PowerTargets.aimed(execution.actor(),range);
        if(mode.equals("declared") && primary==null) return false;
        var candidates=new ArrayList<LivingEntity>(capacity);
        if(primary!=null) candidates.add(primary);
        for(var target:execution.hostiles(range,capacity)) if(candidates.size()<capacity && target!=primary) candidates.add(target);
        if(candidates.isEmpty()) return false;
        for(var target:candidates) { targets.add(target.getUUID()); lastSeen.put(target.getUUID(),target.getEyePosition()); }
        ledger=new OutcomeLedger(targets,execution.step().number("chance",.5));
        setPos(execution.actor().position().add(0,2.3,0)); publish(); return true;
    }
    @Override protected void serverTick(FamilyExecution execution,int age) {
        for(var id:targets) if(execution.level().getEntity(id) instanceof LivingEntity target && eligible(execution,target))
            lastSeen.put(id,target.getEyePosition()); // Hidden targets retain only their previously visible position.
        if(!manual() && age>=charge && (age-charge)%20==0 && !ledger.settled()) {
            for(var id:targets) if(ledger.pending(id) && execution.level().getEntity(id) instanceof LivingEntity target && eligible(execution,target)) {
                resolveAdmitted(execution,target); break;
            }
        }
        if(age%2==0) publish();
    }
    private boolean eligible(FamilyExecution execution,LivingEntity target) {
        return !isRemoved() && execution.valid() && leaseValid() && NativeHunterAccess.isValidTarget(execution.actor(),target)
                && execution.actor().distanceToSqr(target)<=Math.pow(execution.step().number("range",20),2)
                && PowerCombat.hasLoadedLineOfSight(execution.actor(),target);
    }
    public boolean manual() { return level().isClientSide ? entityData.get(FRAME).getString("mode").equals("ledger") : mode!=null && mode.equals("ledger"); }
    public boolean pending(UUID target) { return !isRemoved() && ledger!=null && leaseValid() && controllerAge()>=charge && ledger.pending(target); }
    public boolean resolve(FamilyExecution action,LivingEntity target) {
        if(!manual() || !pending(target.getUUID()) || !action.valid() || !ownedBy(action.actor()) || !action.family().equals("probability")
                || !action.abilityId().equals("probability_resolve_outcome") || !action.step().text("handler","").equals("probability:resolve")
                || !eligible(action,target)) return false;
        return resolveAdmitted(action,target);
    }
    private boolean resolveAdmitted(FamilyExecution execution,LivingEntity target) {
        if(!eligible(execution,target)) return false;
        var result=ledger.resolve(target.getUUID(),()->execution.actor().getRandom().nextDouble());
        if(result.isEmpty()) return false;
        // Every real attempt, including a failed risk or a native-blocked hit, consumes its declaration.
        // A winning draw forfeits every other alternative, even if native defenses prevent the damage.
        if(result.get().success() && execution.hit(target,execution.step().number("damage",0))) {
            confirmedHits++; confirmed.add(target.getUUID());
        }
        resolveSource=execution.abilityId(); lastResolve=controllerAge();
        execution.effect(PowerEffectEntity.BURST,target.getEyePosition(),target.getEyePosition(),.8f,12);
        publish(); return true;
    }
    public int attempts() { return ledger==null?0:ledger.attempts(); }
    public int confirmedHits() { return confirmedHits; }
    public boolean settled() { return ledger!=null && ledger.settled(); }
    public List<OutcomeLedger.Resolution> resolutions() { return ledger==null?List.of():ledger.resolutions(); }
    public List<UUID> declaredTargets() { return List.copyOf(targets); }
    public String resolveSource() { return entityData.get(FRAME).getString("resolve_source"); }
    public boolean resolveActive() { return entityData.get(FRAME).getBoolean("resolve_active"); }
    public boolean charged() { return entityData.get(FRAME).getBoolean("charged"); }
    public List<Slot> slots() {
        int[] encoded=entityData.get(FRAME).getIntArray("slots"); if(encoded.length<4 || encoded.length>12 || encoded.length%4!=0) return List.of();
        var result=new ArrayList<Slot>(3);
        for(int i=0;i<encoded.length;i+=4) {
            if(encoded[i+3]<0 || encoded[i+3]>5) return List.of();
            result.add(new Slot(position().add(encoded[i]/4096.,encoded[i+1]/4096.,encoded[i+2]/4096.),encoded[i+3]));
        }
        return List.copyOf(result);
    }
    private void publish() {
        int[] encoded=new int[capacity*4];
        for(int i=0;i<targets.size();i++) {
            UUID id=targets.get(i); Vec3 relative=lastSeen.get(id).subtract(position()); int at=i*4;
            encoded[at]=(int)Math.round(relative.x*4096); encoded[at+1]=(int)Math.round(relative.y*4096); encoded[at+2]=(int)Math.round(relative.z*4096);
            encoded[at+3]=ledger.resolutions().stream().filter(value -> value.target().equals(id)).findFirst()
                    .map(value -> value.success() ? confirmed.contains(id)?3:5 : 2).orElse(ledger.settled()?4:1);
        }
        var frame=new CompoundTag(); frame.putIntArray("slots",encoded); frame.putString("mode",mode); frame.putBoolean("charged",controllerAge()>=charge);
        frame.putString("resolve_source",resolveSource); frame.putBoolean("resolve_active",!resolveSource.isEmpty() && controllerAge()-lastResolve<=18);
        entityData.set(FRAME,frame);
    }
}
