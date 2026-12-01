package com.huntersandgates.families.soul_manipulation;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One identity per link. Traces are observations, never detached copies of a character. */
public final class SoulLinks extends LeasedFamilyController {
    private static final EntityDataAccessor<String> MODE=SynchedEntityData.defineId(SoulLinks.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ACTIVE=SynchedEntityData.defineId(SoulLinks.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PINNED=SynchedEntityData.defineId(SoulLinks.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HOLLOW=SynchedEntityData.defineId(SoulLinks.class,EntityDataSerializers.INT);
    private static final List<EntityDataAccessor<Integer>> IDS=java.util.stream.IntStream.range(0,3)
            .mapToObj(i->SynchedEntityData.defineId(SoulLinks.class,EntityDataSerializers.INT)).toList();
    private static final List<EntityDataAccessor<Float>> POINTS=java.util.stream.IntStream.range(0,18)
            .mapToObj(i->SynchedEntityData.defineId(SoulLinks.class,EntityDataSerializers.FLOAT)).toList();
    private static final Set<String> CONTROLS=Set.of("root","stasis","suppress","pull","metal_pull","lift","tether","confuse","interrupt",
            "mark","blue_soul","soul_slam","gravity_reverse","soul_lock");
    private final List<LivingEntity> subjects=new ArrayList<>();
    private final List<Vec3> anchors=new ArrayList<>();
    private int confirmed;
    public SoulLinks(EntityType<? extends SoulLinks> type,Level level) { super(type,level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {
        builder.define(MODE,"");builder.define(ACTIVE,0);builder.define(PINNED,0);builder.define(HOLLOW,0);
        IDS.forEach(key->builder.define(key,-1));POINTS.forEach(key->builder.define(key,0f));
    }
    public static boolean mayPin(LivingEntity target) {
        return !(target instanceof com.huntersandgates.entity.PowerDecoyEntity)
                &&target.getType()!=EntityType.WITHER&&target.getType()!=EntityType.ENDER_DRAGON
                &&CONTROLS.stream().noneMatch(mode->PowerOperations.controlled(target,mode));
    }
    @Override protected boolean initialize(FamilyExecution execution) {
        String mode=execution.step().text("mode","");entityData.set(MODE,mode);setPos(execution.actor().position().add(0,.2,0));
        var candidates=execution.hostiles(16,8).stream().filter(target->observing(mode)||mayPin(target))
                .limit(mode.equals("constellation")?3:1).toList();
        if(candidates.isEmpty())return false;
        for(var target:candidates) {
            int slot=subjects.size();subjects.add(target);anchors.add(target.position());entityData.set(IDS.get(slot),target.getId());
            if(target instanceof com.huntersandgates.entity.PowerDecoyEntity)entityData.set(HOLLOW,entityData.get(HOLLOW)|(1<<slot));
            writePoint(slot,0,target.getBoundingBox().getCenter());writePoint(slot,1,target.getBoundingBox().getCenter());
            entityData.set(ACTIVE,entityData.get(ACTIVE)|(1<<slot));
        }
        return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution execution) {
        if(!execution.planningValid()||subjects.isEmpty()||subjects.size()>(mode().equals("constellation")?3:1)
                ||anchors.size()!=subjects.size()||confirmed!=0||entityData.get(PINNED)!=0)return false;
        for(int slot=0;slot<subjects.size();slot++) {
            var target=subjects.get(slot);
            if(!active(slot)||target.isRemoved()||target.level()!=level()||!NativeHunterAccess.isValidTarget(execution.actor(),target)
                    ||execution.actor().distanceToSqr(target)>256||!PowerCombat.hasLoadedLineOfSight(execution.actor(),target)
                    ||!execution.loaded(target.getBoundingBox())
                    ||!observing(mode())&&(!mayPin(target)||target.position().distanceToSqr(anchors.get(slot))>9))return false;
        }
        return true;
    }
    private static boolean observing(String mode) { return mode.equals("reading")||mode.equals("trace"); }
    public String mode() { return entityData.get(MODE); }
    public boolean active(int slot) { return (entityData.get(ACTIVE)&(1<<slot))!=0; }
    public boolean pinned(int slot) { return (entityData.get(PINNED)&(1<<slot))!=0; }
    /** Observes this actual native image body; never exposes or copies its owner. */
    public boolean hollow(int slot) { return active(slot)&&(entityData.get(HOLLOW)&(1<<slot))!=0; }
    public Entity subject(int slot) { return level().getEntity(entityData.get(IDS.get(slot))); }
    public int confirmedPins() { return confirmed; }
    public Vec3 point(int slot,int point) {
        int i=slot*6+point*3;return position().add(entityData.get(POINTS.get(i)),entityData.get(POINTS.get(i+1)),entityData.get(POINTS.get(i+2)));
    }
    private void writePoint(int slot,int point,Vec3 world) {
        var p=world.subtract(position());int i=slot*6+point*3;
        entityData.set(POINTS.get(i),(float)p.x);entityData.set(POINTS.get(i+1),(float)p.y);entityData.set(POINTS.get(i+2),(float)p.z);
    }
    @Override protected void serverTick(FamilyExecution execution,int age) {
        for(int slot=0;slot<subjects.size();slot++) {
            if(!active(slot))continue;
            var subject=subjects.get(slot);
            boolean visible=subject.isAlive()&&subject.level()==level()&&NativeHunterAccess.isValidTarget(execution.actor(),subject)
                    &&execution.actor().distanceToSqr(subject)<=256&&PowerCombat.hasLoadedLineOfSight(execution.actor(),subject);
            if(!visible||!observing(mode())&&(age>=48||subject.position().distanceToSqr(anchors.get(slot))>9)
                    ||pinned(slot)&&!PowerOperations.controlledBy(execution.actor(),subject,"soul_lock",execution.lease())) {
                retire(execution,slot);continue;
            }
            if(observing(mode())) {
                if(mode().equals("reading")||age%10==0) {
                    writePoint(slot,0,point(slot,1));writePoint(slot,1,subject.getBoundingBox().getCenter());
                }
            } else if(age==8) {
                if(mayPin(subject)&&execution.control(subject,"soul_lock",40)) {
                    if(!execution.valid())return;
                    entityData.set(PINNED,entityData.get(PINNED)|(1<<slot));confirmed++;
                } else retire(execution,slot);
            }
        }
        if(entityData.get(ACTIVE)==0)discard();
    }
    private void retire(FamilyExecution execution,int slot) {
        PowerOperations.releaseControl(execution.actor(),subjects.get(slot),execution.lease());
        entityData.set(ACTIVE,entityData.get(ACTIVE)&~(1<<slot));entityData.set(PINNED,entityData.get(PINNED)&~(1<<slot));
    }
    @Override protected void cleanup(FamilyExecution execution) {
        for(int slot=0;slot<subjects.size();slot++)retire(execution,slot);
    }
}
