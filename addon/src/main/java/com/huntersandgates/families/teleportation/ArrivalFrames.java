package com.huntersandgates.families.teleportation;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Stored solid poses. Only a fresh, separately paid canonical arrival may use one. */
public final class ArrivalFrames extends LeasedFamilyController {
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(ArrivalFrames.class,EntityDataSerializers.COMPOUND_TAG);
    public record Frame(Vec3 feet,float yaw,float pitch,int state) {}
    private ArrivalBook book;
    private final Set<Integer> confirmed=new HashSet<>();
    private record Admission(PowerEngine.StepLease lease,int index) {}
    private Admission admission;
    private int arrivals,lastArrival=-100;
    private float bodyWidth=.6f,bodyHeight=1.8f;
    private String arrivalSource="";
    public ArrivalFrames(EntityType<? extends ArrivalFrames> type,Level level) { super(type,level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) { builder.define(FRAME,new CompoundTag()); }
    private static ArrivalBook.Pose pose(LivingEntity actor) { return new ArrivalBook.Pose(actor.getX(),actor.getY(),actor.getZ(),actor.getYRot(),actor.getXRot()); }
    private static Vec3 point(ArrivalBook.Pose pose) { return new Vec3(pose.x(),pose.y(),pose.z()); }
    @Override protected boolean initialize(FamilyExecution execution) {
        var actor=execution.actor(); if(!admissible(execution)) return false;
        Vec3 aim=PowerTargets.aim(actor).multiply(1,0,1); if(!finite(aim)||aim.lengthSqr()<.01) return false;
        aim=aim.normalize(); Vec3 side=new Vec3(aim.z,0,-aim.x); int count=execution.step().integer("node_count",1);
        var frames=new ArrayList<ArrivalBook.Pose>(3);
        for(int i=0;i<count;i++) {
            Vec3 candidate=actor.position().add(i==0?Vec3.ZERO:i==1?aim.scale(6):aim.scale(3).add(side.scale(4)));
            if(!safe(execution,candidate)) return false;
            frames.add(new ArrivalBook.Pose(candidate.x,candidate.y,candidate.z,actor.getYRot(),actor.getXRot()));
        }
        book=new ArrivalBook(frames); bodyWidth=actor.getBbWidth(); bodyHeight=actor.getBbHeight(); setPos(actor.position()); publish(); return true;
    }
    @Override protected void serverTick(FamilyExecution execution,int age) {
        for(int i=0;i<book.frames().size();i++) if(book.available(i)&&!safe(execution,point(book.frames().get(i)))) book.invalidate(i);
        if(Float.isFinite(execution.actor().getBbWidth())&&Float.isFinite(execution.actor().getBbHeight())
                &&execution.actor().getBbWidth()>0&&execution.actor().getBbWidth()<=8&&execution.actor().getBbHeight()>0&&execution.actor().getBbHeight()<=8) {
            bodyWidth=execution.actor().getBbWidth(); bodyHeight=execution.actor().getBbHeight();
        }
        if(age%2==0) publish();
    }
    private boolean admissible(FamilyExecution execution) {
        var actor=execution.actor(); return !isRemoved()&&execution.valid()&&!PowerOperations.externalMotionBlocked(actor)
                && !actor.noPhysics&&!actor.isPassenger()&&!actor.isVehicle()&&finite(actor.position())&&validFacing(actor);
    }
    private boolean safe(FamilyExecution execution,Vec3 feet) {
        if(!admissible(execution)||!finite(feet)) return false;
        var actor=execution.actor(); AABB body=actor.getBoundingBox().move(feet.subtract(actor.position()));
        if(!finite(body.getMinPosition())||!finite(body.getMaxPosition())||body.getXsize()>8||body.getYsize()>8||body.getZsize()>8
                ||feet.distanceToSqr(actor.position())>24*24||!execution.level().getWorldBorder().isWithinBounds(body)
                ||body.minY<execution.level().getMinBuildHeight()+1||body.maxY>execution.level().getMaxBuildHeight()) return false;
        AABB support=body.expandTowards(0,-1,0);
        for(int x=(int)Math.floor(support.minX)>>4;x<=(int)Math.floor(support.maxX)>>4;x++)
            for(int z=(int)Math.floor(support.minZ)>>4;z<=(int)Math.floor(support.maxZ)>>4;z++)
                if(execution.level().getChunkSource().getChunkNow(x,z)==null) return false;
        if(!PowerTargets.standable(actor,feet)||!execution.loaded(new AABB(feet.add(-.1,.1,-.1),feet.add(.1,.3,.1)))) return false;
        if(PowerCombat.blockedEnd(execution.level(),actor,actor.getEyePosition(),feet.add(0,1,0)).distanceToSqr(feet.add(0,1,0))>.001) return false;
        if(execution.level().getBlockStates(support).anyMatch(state->state.is(BlockTags.FIRE)||state.is(Blocks.MAGMA_BLOCK)||state.is(Blocks.CACTUS)
                ||state.is(Blocks.WITHER_ROSE)||state.is(Blocks.SWEET_BERRY_BUSH)||state.is(Blocks.CAMPFIRE)||state.is(Blocks.SOUL_CAMPFIRE))) return false;
        return execution.level().getEntitiesOfClass(LivingEntity.class,body.inflate(.05),other->other!=actor&&other.isAlive()&&other.getBoundingBox().intersects(body.inflate(.05))).isEmpty();
    }
    public int candidate(LivingEntity actor,boolean originOnly) {
        if(isRemoved()||book==null||!leaseValid()||!ownedBy(actor)||!validFacing(actor)) return -1;
        int index=originOnly?book.available(0)&&book.frames().getFirst().distanceSquared(pose(actor))>=4?0:-1:book.next(pose(actor));
        return index;
    }
    public boolean arrive(FamilyExecution action,boolean originOnly) {
        if(admission!=null||!admissible(action)||!ownedBy(action.actor())||!action.family().equals("teleportation")
                ||!action.step().text("handler","").equals("teleportation:arrive")) return false;
        int index=candidate(action.actor(),originOnly); if(index<0) return false;
        var frame=book.frames().get(index);
        var target=action.step().number("damage",0)>0?PowerTargets.aimed(action.actor(),24):null;
        if(!safe(action,point(frame))) { book.invalidate(index); publish(); return false; }
        // Consume before native transport callbacks. A denial never falls through
        // to another pose, duplicates this one or rolls back settled world state.
        if(!book.consume(index)) return false;
        boolean moved;
        admission=new Admission(action.lease(),index);
        try { moved=action.teleport(point(frame)); }
        finally { admission=null; }
        if(isRemoved()||!action.valid()||!leaseValid()) return moved;
        if(moved) {
            // Facing is stored/rendered as guidance. Restoring server+client yaw
            // waits for a reviewed canonical pose-transport seam.
            arrivals++; lastArrival=controllerAge(); arrivalSource=action.abilityId();
            confirmed.add(index);
            if(target!=null&&action.step().number("damage",0)>0&&action.actor().distanceToSqr(target)<=8*8)
                action.hit(target,action.step().number("damage",0));
        }
        if(!isRemoved()&&action.valid()&&leaseValid()) publish(); return moved;
    }
    /** Read-only exact admission for the native movement boundary after consume.
     * It cannot authorize a fresh action or reselect a later pose. */
    public Vec3 inFlightDestination(LivingEntity actor,PowerCatalog.Step step) {
        if(isRemoved()||!ownedBy(actor)||!leaseValid()||admission==null||admission.lease().step()!=step
                ||!admission.lease().valid(actor)||!admission.lease().abilityId().equals(PowerEngine.currentAbility(actor))) return null;
        return point(book.frames().get(admission.index()));
    }
    public int arrivals() { return arrivals; }
    public String arrivalSource() { return entityData.get(FRAME).getString("arrival_source"); }
    public boolean arrivalActive() { return entityData.get(FRAME).getBoolean("arrival_active"); }
    public float bodyWidth() { float value=entityData.get(FRAME).getFloat("width"); return Float.isFinite(value)&&value>0&&value<=8?value:.6f; }
    public float bodyHeight() { float value=entityData.get(FRAME).getFloat("height"); return Float.isFinite(value)&&value>0&&value<=8?value:1.8f; }
    public List<Frame> frames() {
        int[] data=entityData.get(FRAME).getIntArray("poses"); if(data.length<6||data.length>18||data.length%6!=0) return List.of();
        var result=new ArrayList<Frame>(3);
        for(int i=0;i<data.length;i+=6) {
            if(data[i+5]<0||data[i+5]>3) return List.of();
            result.add(new Frame(position().add(data[i]/4096.,data[i+1]/4096.,data[i+2]/4096.),data[i+3]/100f,data[i+4]/100f,data[i+5]));
        }
        return List.copyOf(result);
    }
    private void publish() {
        int[] data=new int[book.frames().size()*6];
        for(int i=0;i<book.frames().size();i++) {
            var frame=book.frames().get(i); var relative=point(frame).subtract(position()); int at=i*6;
            data[at]=(int)Math.round(relative.x*4096); data[at+1]=(int)Math.round(relative.y*4096); data[at+2]=(int)Math.round(relative.z*4096);
            data[at+3]=Math.round(frame.yaw()*100); data[at+4]=Math.round(frame.pitch()*100); data[at+5]=book.available(i)?0:book.consumed(i)?confirmed.contains(i)?1:3:2;
        }
        var frame=new CompoundTag(); frame.putIntArray("poses",data); frame.putString("arrival_source",arrivalSource);
        frame.putFloat("width",bodyWidth); frame.putFloat("height",bodyHeight);
        frame.putBoolean("arrival_active",!arrivalSource.isEmpty()&&controllerAge()-lastArrival<=18); entityData.set(FRAME,frame);
    }
    private static boolean finite(Vec3 value) { return Double.isFinite(value.x)&&Double.isFinite(value.y)&&Double.isFinite(value.z); }
    private static boolean validFacing(LivingEntity actor) { return Float.isFinite(actor.getYRot())&&Float.isFinite(actor.getXRot())&&Math.abs(actor.getXRot())<=90; }
}
