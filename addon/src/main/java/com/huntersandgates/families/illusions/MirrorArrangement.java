package com.huntersandgates.families.illusions;

import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Repositions only this ability's existing native attackable images; never creates replacements. */
public final class MirrorArrangement extends LeasedFamilyController {
    private static final EntityDataAccessor<String> MODE=SynchedEntityData.defineId(MirrorArrangement.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ACTIVE=SynchedEntityData.defineId(MirrorArrangement.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> OBSERVER=SynchedEntityData.defineId(MirrorArrangement.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SHIFTS=SynchedEntityData.defineId(MirrorArrangement.class,EntityDataSerializers.INT);
    private static final List<EntityDataAccessor<Integer>> IMAGES=java.util.stream.IntStream.range(0,3)
            .mapToObj(i->SynchedEntityData.defineId(MirrorArrangement.class,EntityDataSerializers.INT)).toList();
    private final List<PowerDecoyEntity> images=new ArrayList<>();
    private Vec3 forward,side,anchor;
    public MirrorArrangement(EntityType<? extends MirrorArrangement> type,Level level) { super(type,level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {
        builder.define(MODE,"");builder.define(ACTIVE,0);builder.define(OBSERVER,-1);builder.define(SHIFTS,0);
        IMAGES.forEach(key->builder.define(key,-1));
    }
    @Override protected boolean initialize(FamilyExecution execution) {
        String mode=execution.step().text("mode","");entityData.set(MODE,mode);
        anchor=execution.actor().position();setPos(anchor.add(0,.2,0));
        forward=PowerTargets.aim(execution.actor()).multiply(1,0,1).normalize();if(forward.lengthSqr()<.5)forward=new Vec3(0,0,1);
        side=new Vec3(forward.z,0,-forward.x);
        String imageSource=mode.equals("reading")?"illusions_illusory_marker":execution.abilityId();
        images.addAll(execution.level().getEntitiesOfClass(PowerDecoyEntity.class,execution.actor().getBoundingBox().inflate(16),
                image->image.isAlive()&&image.ownerId().equals(execution.actor().getUUID())&&image.sourceAbility().equals(imageSource)).stream().limit(3).toList());
        if(images.isEmpty())return false;
        for(int i=0;i<images.size();i++) { entityData.set(IMAGES.get(i),images.get(i).getId());entityData.set(ACTIVE,entityData.get(ACTIVE)|(1<<i)); }
        return true;
    }
    public String mode() { return entityData.get(MODE); }
    public boolean active(int slot) { return (entityData.get(ACTIVE)&(1<<slot))!=0; }
    public Entity image(int slot) { return level().getEntity(entityData.get(IMAGES.get(slot))); }
    public Entity observer() { return level().getEntity(entityData.get(OBSERVER)); }
    public int shifts() { return entityData.get(SHIFTS); }
    private Vec3 positionFor(int slot,boolean cover,int shift) {
        if(cover)return anchor.add(forward.scale(1.6)).add(side.scale((slot-(images.size()-1)/2.)*.65));
        if(mode().equals("corridor"))return anchor.add(forward.scale(2+slot*2)).add(side.scale(slot%2==0?-1.2:1.2));
        if(mode().equals("displace"))return images.get(slot).position();
        double angle=slot*Math.PI*2/images.size()+shift*Math.PI/3;
        return anchor.add(side.scale(Math.cos(angle)*2.5)).add(forward.scale(2.5+Math.sin(angle)*2));
    }
    @Override protected void serverTick(FamilyExecution execution,int age) {
        for(int i=0;i<images.size();i++)if(active(i)) {
            var image=images.get(i);
            if(!image.isAlive()||image.isRemoved()||image.level()!=level()||image.distanceToSqr(execution.actor())>256) {
                entityData.set(ACTIVE,entityData.get(ACTIVE)&~(1<<i));
                // Reading never owns or retires its prerequisite's image.
                if(!mode().equals("reading")&&!image.isRemoved())image.discard();
            }
        }
        if(entityData.get(ACTIVE)==0) { discard();return; }
        var observers=execution.hostiles(16,8).stream().filter(target->target instanceof Mob mob
                &&images.stream().anyMatch(image->image.isAlive()&&mob.getTarget()==image)).toList();
        entityData.set(OBSERVER,observers.isEmpty()?-1:observers.getFirst().getId());
        if(mode().equals("reading"))return;
        boolean shift=age==1||(mode().equals("theatre")||mode().equals("manifested"))&&age%30==0&&shifts()<4;
        if(!shift)return;
        boolean cover=mode().equals("cover")||mode().equals("manifested")
                &&(execution.actor() instanceof net.solocraft.entity.HunterEntity
                ?execution.actor().getHealth()<execution.actor().getMaxHealth()*.5:execution.actor().isShiftKeyDown());
        int attempt=shifts();entityData.set(SHIFTS,attempt+1);
        for(int i=0;i<images.size();i++)if(active(i)) {
            if(!execution.valid())return;
            var image=images.get(i);var destination=positionFor(i,cover,attempt);
            if(destination.distanceToSqr(execution.actor().position())<=256
                    &&execution.loaded(image.getBoundingBox().move(destination.subtract(image.position())))
                    &&PowerTargets.standable(image,destination)&&execution.valid()
                    &&!PowerOperations.externalMotionBlocked(image))image.teleportTo(destination.x,destination.y,destination.z);
        }
    }
    @Override protected void cleanup(FamilyExecution execution) {
        if(!mode().equals("reading"))for(var image:images)if(!image.isRemoved())image.discard();
    }
}
