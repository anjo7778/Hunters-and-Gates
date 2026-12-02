package com.huntersandgates.families.portals;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** One unsaved leased allocation. An aperture never changes terrain or transports another entity. */
public final class PortalGraph extends LeasedFamilyController {
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(PortalGraph.class,EntityDataSerializers.COMPOUND_TAG);
    public record Node(Vec3 feet,int destination,boolean open) {}
    private final List<Vec3> nodes=new ArrayList<>(6);
    private final PortalTopology.TransitGuard guard=new PortalTopology.TransitGuard();
    private PortalTopology topology;
    private int charge,transits,invalidated,relinks,lastRelink=-100;
    private Vec3 lastDeparture,lastArrival;
    private String relinkSource="";
    private String firstBoundary="not charged";
    private Vec3 originalEntry;
    private int primingMoves;
    private FamilyExecution inFlight;
    private Vec3 admittedDestination;
    public PortalGraph(EntityType<? extends PortalGraph> type,Level level) { super(type,level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) { builder.define(FRAME,new CompoundTag()); }
    @Override protected boolean initialize(FamilyExecution execution) {
        var actor=execution.actor(); var aim=PowerTargets.aim(actor).multiply(1,0,1);
        if(!finite(aim) || aim.lengthSqr()<.01 || PowerOperations.externalMotionBlocked(actor)
                || actor.isPassenger() || actor.isVehicle() || actor.noPhysics) return false;
        aim=aim.normalize(); Vec3 side=new Vec3(aim.z,0,-aim.x); setPos(actor.position());
        topology=new PortalTopology(execution.step().integer("node_count",2)/2); charge=execution.step().integer("charge_ticks",8);
        int pairs=topology.nodes()/2;
        for(int i=0;i<pairs;i++) {
            double lateral=i==0?0:i==1?-2.5:2.5;
            Vec3 entry=findFloor(execution,actor.position().add(side.scale(lateral)));
            Vec3 exit=findFloor(execution,actor.position().add(side.scale(lateral)).add(aim.scale(execution.step().number("span",6))));
            if(entry==null || exit==null) return false;
            nodes.add(entry); nodes.add(exit);
        }
        originalEntry=nodes.getFirst(); publish(); return true;
    }
    private Vec3 findFloor(FamilyExecution execution,Vec3 at) {
        for(int down=0;down<=3;down++) {
            Vec3 candidate=at.add(0,-down,0);
            if(safeExit(execution,candidate)) return candidate;
        }
        return null;
    }
    @Override protected void serverTick(FamilyExecution execution,int age) {
        if(inFlight!=null)return;
        if(age<=charge && topology.destination(0)==1 && !PowerOperations.externalMotionBlocked(execution.actor())) {
            Vec3 entry=findFloor(execution,execution.actor().position());
            if(entry==null || entry.distanceToSqr(nodes.getFirst())>.5*.5 || entry.distanceToSqr(originalEntry)>4*4) {
                if(topology.close(0)) invalidated++;
            } else {
                Vec3 shift=entry.subtract(nodes.getFirst()),exit=nodes.get(1).add(shift);
                if(!safeExit(execution,entry)||!safeExit(execution,exit)) { if(topology.close(0)) invalidated++; }
                else if(shift.lengthSqr()>1e-8) { nodes.set(0,entry); nodes.set(1,exit); primingMoves++; }
            }
        }
        for(int i=0;i<nodes.size();i++) if(topology.open(i) && !safeExit(execution,nodes.get(i))) {
            if(topology.close(i)) invalidated++;
        }
        if(Arrays.stream(topology.links()).noneMatch(link -> link>=0)) { discard(); return; }
        var actor=execution.actor(); int entry=-1;
        for(int i=0;i<nodes.size();i++) if(topology.destination(i)>=0 && actor.position().distanceToSqr(nodes.get(i))<=1.6) {
            if(entry<0 || actor.position().distanceToSqr(nodes.get(i))<actor.position().distanceToSqr(nodes.get(entry))) entry=i;
        }
        guard.observe(entry>=0);
        if(age==charge) firstBoundary="entry="+entry+", position="+actor.position()+", motion="+actor.getDeltaMovement()
                +", blocked="+PowerOperations.externalMotionBlocked(actor)+", advance="+(actor instanceof net.solocraft.entity.HunterEntity hunter?PortalModule.approach(hunter):true);
        if(age>=charge && entry>=0 && guard.ready(execution.level().getGameTime())
                && !actor.isPassenger() && !actor.isVehicle() && !actor.noPhysics && !PowerOperations.externalMotionBlocked(actor)) {
            Vec3 destination=nodes.get(topology.destination(entry));
            Vec3 departure=actor.position();
            // The canonical transport seam repeats lease, safe body and NPC movement admission.
            if(safeExit(execution,destination)) {
                boolean moved;inFlight=execution;admittedDestination=destination;
                try {moved=guard.traverse(execution.level().getGameTime(),()->execution.teleport(destination));}
                finally {inFlight=null;admittedDestination=null;}
                if(isRemoved() || !execution.valid() || !leaseValid()) return;
                if(moved) {transits++; lastDeparture=departure; lastArrival=actor.position();}
            }
        }
        if(age%2==0) publish();
    }
    private boolean safeExit(FamilyExecution execution,Vec3 feet) {
        var actor=execution.actor(); if(!execution.valid() || !finite(feet) || !finite(actor.position())) return false;
        AABB body=actor.getBoundingBox().move(feet.subtract(actor.position()));
        if(body.getXsize()>8 || body.getYsize()>8 || body.getZsize()>8 || !finite(body.getMinPosition()) || !finite(body.getMaxPosition())
                || !execution.level().getWorldBorder().isWithinBounds(body) || body.minY<execution.level().getMinBuildHeight()+1
                || body.maxY>execution.level().getMaxBuildHeight()
                || feet.distanceToSqr(actor.position())>Math.pow(execution.step().number("range",24),2)) return false;
        AABB query=body.expandTowards(0,-1,0);
        int x0=(int)Math.floor(query.minX)>>4,x1=(int)Math.floor(query.maxX)>>4;
        int z0=(int)Math.floor(query.minZ)>>4,z1=(int)Math.floor(query.maxZ)>>4;
        for(int x=x0;x<=x1;x++) for(int z=z0;z<=z1;z++) if(execution.level().getChunkSource().getChunkNow(x,z)==null) return false;
        if(!PowerTargets.standable(actor,feet) || !execution.loaded(new AABB(feet.add(-.1,.1,-.1),feet.add(.1,.3,.1)))
                || PowerCombat.blockedEnd(execution.level(),actor,actor.getEyePosition(),feet.add(0,1,0)).distanceToSqr(feet.add(0,1,0))>.001) return false;
        if(execution.level().getBlockStates(query).anyMatch(state -> state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CACTUS) || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE))) return false;
        return execution.level().getEntitiesOfClass(LivingEntity.class,body.inflate(.05),other -> other!=actor
                && other.isAlive() && other.getBoundingBox().intersects(body.inflate(.05))).isEmpty();
    }
    /** A delayed graph grants movement only to its exact current leased traversal. */
    public Vec3 inFlightDestination(LivingEntity actor,PowerCatalog.Step step) {
        return !isRemoved()&&ownedBy(actor)&&leaseValid()&&inFlight!=null&&inFlight.valid()&&inFlight.step()==step?admittedDestination:null;
    }
    public boolean relinkReady() { return !isRemoved() && topology!=null && topology.nodes()==6 && leaseValid()
            && controllerAge()>=charge && controllerAge()-lastRelink>=20 && Arrays.stream(topology.links()).allMatch(link -> link>=0); }
    public boolean relink(FamilyExecution execution) {
        if(!relinkReady() || !execution.valid() || !ownedBy(execution.actor()) || !execution.family().equals("portals")
                || !execution.abilityId().equals("portals_relink_thresholds") || !execution.step().text("handler","").equals("portals:relink")) return false;
        if(nodes.stream().anyMatch(node -> !safeExit(execution,node)) || !topology.relink()) return false;
        relinks++; lastRelink=controllerAge(); relinkSource=execution.abilityId(); publish(); return true;
    }
    public int transits() { return transits; }
    public String diagnostic() { return "age="+controllerAge()+", transits="+transits+", invalidated="+invalidated+", priming="+primingMoves+", first="+firstBoundary; }
    public int invalidated() { return invalidated; }
    public int relinks() { return relinks; }
    public Vec3 lastDeparture() { return lastDeparture; }
    public Vec3 lastArrival() { return lastArrival; }
    public List<Node> nodes() {
        var frame=entityData.get(FRAME); int[] encoded=frame.getIntArray("nodes");
        if(encoded.length<10 || encoded.length>30 || encoded.length%5!=0) return List.of();
        var result=new ArrayList<Node>(encoded.length/5);
        for(int i=0;i<encoded.length;i+=5) {
            int link=encoded[i+3]; if(link < -1 || link>=encoded.length/5) return List.of();
            result.add(new Node(position().add(encoded[i]/4096.,encoded[i+1]/4096.,encoded[i+2]/4096.),link,encoded[i+4]==1));
        }
        return List.copyOf(result);
    }
    public boolean charged() { return entityData.get(FRAME).getBoolean("charged"); }
    public String relinkSource() { return entityData.get(FRAME).getString("relink_source"); }
    public boolean relinkActive() { return entityData.get(FRAME).getBoolean("relink_active"); }
    private void publish() {
        int[] encoded=new int[nodes.size()*5];
        for(int i=0;i<nodes.size();i++) {
            Vec3 relative=nodes.get(i).subtract(position()); int at=i*5;
            encoded[at]=(int)Math.round(relative.x*4096); encoded[at+1]=(int)Math.round(relative.y*4096); encoded[at+2]=(int)Math.round(relative.z*4096);
            encoded[at+3]=topology.destination(i); encoded[at+4]=topology.open(i)?1:0;
        }
        var frame=new CompoundTag(); frame.putIntArray("nodes",encoded); frame.putBoolean("charged",controllerAge()>=charge);
        frame.putString("relink_source",relinkSource); frame.putBoolean("relink_active",!relinkSource.isEmpty() && controllerAge()-lastRelink<=18);
        entityData.set(FRAME,frame);
    }
    private static boolean finite(Vec3 value) { return Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z); }
}
