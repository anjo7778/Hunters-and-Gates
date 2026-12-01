package com.huntersandgates.families.time;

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

/** At most three pending paid interactions; an applied short stasis is already a settled native event. */
public final class ChronalWindow extends LeasedFamilyController {
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(ChronalWindow.class,EntityDataSerializers.COMPOUND_TAG);
    public record Moment(Vec3 lastSeen,int due,TemporalSchedule.Kind kind,boolean consumed,boolean confirmed) {}
    private final Map<UUID,Vec3> lastSeen=new HashMap<>();
    private final Set<Integer> confirmed=new HashSet<>();
    private TemporalSchedule schedule;
    private String mode,reorderSource="";
    private int charge,hits,controls,lastReorder=-100;
    public ChronalWindow(EntityType<? extends ChronalWindow> type,Level level) { super(type,level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) { builder.define(FRAME,new CompoundTag()); }
    @Override protected boolean initialize(FamilyExecution execution) {
        mode=execution.step().text("mode",""); charge=execution.step().integer("charge_ticks",20);
        var primary=PowerTargets.aimed(execution.actor(),execution.step().number("range",24)); if(primary==null) return false;
        var candidates=new ArrayList<LivingEntity>(3); candidates.add(primary);
        for(var target:execution.hostiles(execution.step().number("range",24),3)) if(candidates.size()<3 && target!=primary) candidates.add(target);
        var slots=new ArrayList<TemporalSchedule.Slot>(3);
        if(mode.equals("strike")) slots.add(new TemporalSchedule.Slot(charge,new TemporalSchedule.Action(0,primary.getUUID(),TemporalSchedule.Kind.STRIKE)));
        else if(mode.equals("sphere")) for(int i=0;i<3;i++) slots.add(new TemporalSchedule.Slot(charge+i*30,
                new TemporalSchedule.Action(i,candidates.get(i%candidates.size()).getUUID(),TemporalSchedule.Kind.STASIS)));
        else {
            slots.add(new TemporalSchedule.Slot(charge,new TemporalSchedule.Action(0,primary.getUUID(),TemporalSchedule.Kind.STASIS)));
            slots.add(new TemporalSchedule.Slot(charge+100,new TemporalSchedule.Action(1,primary.getUUID(),TemporalSchedule.Kind.STRIKE)));
            slots.add(new TemporalSchedule.Slot(charge+140,new TemporalSchedule.Action(2,primary.getUUID(),TemporalSchedule.Kind.STASIS)));
        }
        schedule=new TemporalSchedule(slots); candidates.forEach(target -> lastSeen.put(target.getUUID(),target.getEyePosition()));
        setPos(mode.equals("sovereign")?execution.actor().position().add(0,2,0):primary.position().add(0,.8,0)); publish(); return true;
    }
    @Override protected void serverTick(FamilyExecution execution,int age) {
        for(var id:lastSeen.keySet()) if(execution.level().getEntity(id) instanceof LivingEntity target && eligible(execution,target)) lastSeen.put(id,target.getEyePosition());
        for(var action:schedule.takeDue(age)) {
            if(isRemoved() || !execution.valid()) return;
            if(!(execution.level().getEntity(action.target()) instanceof LivingEntity target) || !eligible(execution,target)) continue;
            boolean success;
            if(action.kind()==TemporalSchedule.Kind.STRIKE) { success=execution.hit(target,execution.step().number("damage",0)); if(success) hits++; }
            else { success=!PowerOperations.externalMotionBlocked(target) && execution.control(target,"stasis",20); if(success) controls++; }
            if(success) confirmed.add(action.id());
        }
        if(age%2==0) publish();
    }
    private boolean eligible(FamilyExecution execution,LivingEntity target) {
        return !isRemoved() && execution.valid() && leaseValid() && NativeHunterAccess.isValidTarget(execution.actor(),target)
                && execution.actor().distanceToSqr(target)<=Math.pow(execution.step().number("range",24),2)
                && PowerCombat.hasLoadedLineOfSight(execution.actor(),target);
    }
    public boolean reorderReady() {
        return !isRemoved() && schedule!=null && mode.equals("sovereign") && leaseValid() && !schedule.reordered()
                && schedule.slots().stream().filter(slot -> slot.dueTick()>controllerAge() && !schedule.consumed(slot.action().id())).count()>=2;
    }
    public boolean reorder(FamilyExecution action) {
        if(!reorderReady() || !action.valid() || !ownedBy(action.actor()) || !action.family().equals("time")
                || !action.abilityId().equals("time_reorder_moment") || !action.step().text("handler","").equals("time:reorder")
                || !schedule.reorderPending(controllerAge())) return false;
        reorderSource=action.abilityId(); lastReorder=controllerAge(); publish(); return true;
    }
    public List<TemporalSchedule.Slot> scheduled() { return schedule==null?List.of():schedule.slots(); }
    public int resolved() { return schedule==null?0:schedule.resolved(); }
    public int hits() { return hits; }
    public int controls() { return controls; }
    public boolean reordered() { return schedule!=null && schedule.reordered(); }
    public String mode() { return entityData.get(FRAME).getString("mode"); }
    public String reorderSource() { return entityData.get(FRAME).getString("reorder_source"); }
    public boolean reorderActive() { return entityData.get(FRAME).getBoolean("reorder_active"); }
    public int visualAge() { return entityData.get(FRAME).getInt("age"); }
    public List<Moment> moments() {
        int[] encoded=entityData.get(FRAME).getIntArray("moments"); if(encoded.length<7 || encoded.length>21 || encoded.length%7!=0) return List.of();
        var result=new ArrayList<Moment>(3);
        for(int i=0;i<encoded.length;i+=7) {
            if(encoded[i+3]<1 || encoded[i+3]>180 || encoded[i+4]<0 || encoded[i+4]>=TemporalSchedule.Kind.values().length) return List.of();
            result.add(new Moment(position().add(encoded[i]/4096.,encoded[i+1]/4096.,encoded[i+2]/4096.),encoded[i+3],TemporalSchedule.Kind.values()[encoded[i+4]],encoded[i+5]==1,encoded[i+6]==1));
        }
        return List.copyOf(result);
    }
    private void publish() {
        int[] encoded=new int[schedule.slots().size()*7];
        for(int i=0;i<schedule.slots().size();i++) {
            var slot=schedule.slots().get(i); Vec3 relative=lastSeen.get(slot.action().target()).subtract(position()); int at=i*7;
            encoded[at]=(int)Math.round(relative.x*4096); encoded[at+1]=(int)Math.round(relative.y*4096); encoded[at+2]=(int)Math.round(relative.z*4096);
            encoded[at+3]=slot.dueTick(); encoded[at+4]=slot.action().kind().ordinal(); encoded[at+5]=schedule.consumed(slot.action().id())?1:0; encoded[at+6]=confirmed.contains(slot.action().id())?1:0;
        }
        var frame=new CompoundTag(); frame.putIntArray("moments",encoded); frame.putString("mode",mode); frame.putInt("age",controllerAge());
        frame.putString("reorder_source",reorderSource); frame.putBoolean("reorder_active",!reorderSource.isEmpty() && controllerAge()-lastReorder<=18); entityData.set(FRAME,frame);
    }
}
