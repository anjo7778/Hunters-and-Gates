package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.entity.ForgeHammerEntity;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.pathfinder.Path;
import net.solocraft.entity.HunterEntity;

/** Bounded local presentation of completed native crafting. No weapon equips,
 * attacks, extra drops, inventory changes, teleportation or remote entity materialization. */
public final class ForgePresentation {
    private static final double WORKSTATION_REACH_SQUARED=1.5*1.5;
    private static final int APPROACH_RADIUS=8,MAX_PATH_NODES=32;
    private static final long APPROACH_TICKS=160;
    private record Sequence(UUID owner,String facility,BlockPos anvil,long next,int remaining,Path approach,long deadline){}
    private record Workstation(BlockPos anvil,BlockPos stand,double distance){}
    private static final Map<HunterEntity,Sequence> ACTIVE=new WeakHashMap<>();
    private ForgePresentation(){}

    /** Registered before native idle wandering. Native combat (2/3) and owner
     * following (4) retain their higher priorities; this goal owns only MOVE. */
    public static void registerMovementGoal(HunterEntity body){
        body.goalSelector.addGoal(6,new WorkstationGoal(body));
    }
    private static final class WorkstationGoal extends Goal{
        private final HunterEntity body;
        WorkstationGoal(HunterEntity body){this.body=body;setFlags(EnumSet.of(Flag.MOVE));}
        @Override public boolean canUse(){return ownsMovement(body);}
        @Override public boolean canContinueToUse(){return ownsMovement(body);}
        @Override public void stop(){
            var sequence=ACTIVE.get(body);if(sequence!=null)cancel(body,sequence);
        }
        // begin and the ordinary entity Post tick retain the single path and
        // swing sequence. The native selector only arbitrates its ownership.
    }
    private static boolean ownsMovement(HunterEntity body){
        var sequence=ACTIVE.get(body);
        if(sequence==null||sequence.anvil()==null||body.isNoAi()
                ||!(body.level() instanceof ServerLevel level)
                ||com.huntersandgates.society.commerce.WorkshopPresentation.ownsActivity(body))return false;
        var data=SocietyServices.nativeData(level.getServer());
        var smith=data.getHunterProfile(sequence.owner());
        var facility=smith==null||HunterPresenceManager.profileFor(data,body)!=smith?null:workplace(body,smith);
        if(facility==null||!sequence.facility().equals(facility.id())
                ||!existingAnvil(level,facility,sequence.anvil()))return false;
        if(sequence.approach()!=null)return level.getGameTime()<=sequence.deadline()
                &&body.getNavigation().getPath()==sequence.approach()
                &&localPath(level,facility,sequence.approach())
                &&(!body.getNavigation().isDone()||reachableAnvil(level,body,facility,sequence.anvil()));
        return body.getNavigation().isDone()&&reachableAnvil(level,body,facility,sequence.anvil());
    }
    private static InfrastructurePlan.Facility workplace(HunterEntity body,SocietyHunterProfile smith){
        if(!(body.level() instanceof ServerLevel level)||level!=level.getServer().overworld()||!body.isAlive()
                ||body.isRemoved()||body.isPassenger()||body.getTarget()!=null||!level.hasChunkAt(body.blockPosition())
                ||smith.status!=HunterLifeStatus.ACTIVE||smith.retirementRequested||smith.injuryDaysRemaining>0||!smith.isOperationallyIdle())return null;
        var services=SocietyServices.state(level.getServer());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(services==null||plan==null||!plan.fingerprint().equals(services.cityLife().infrastructureFingerprint()))return null;
        var life=services.life().person(smith.hunterId);
        if(life==null||!life.active()||life.dead()||life.career()!=LifeState.Career.BLACKSMITH)return null;
        var f=plan.at(body.getBlockX(),body.getBlockY(),body.getBlockZ()).orElse(null);
        if(f==null||!f.kind().name().equals("WORKSHOP")||!f.usableBounds().contains(body.position())
                ||f.countryId()!=life.country()||!InfrastructureServer.isReady(level,f.id())
                ||services.cityLife().business(f.id())==null||services.cityLife().property(f.id())==null)return null;
        var property=services.cityLife().property(f.id());
        var journey=services.cityLife().hunterJourney(smith.hunterId);
        // Do not initiate or continue work inside a privately restricted deed,
        // rental or an active native travel operation.
        if(property.locked()||property.renter()!=null||property.owner().kind()==CityLifeState.OwnerKind.PLAYER
                ||journey!=null&&!journey.terminal())return null;
        return f;
    }
    /** A bounded scan of existing loaded chunk data only. Never generate a
     * workstation or inspect a neighboring facility to play an animation. */
    private static boolean existingAnvil(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos pos){
        if(!facility.usableBounds().contains(Vec3.atCenterOf(pos)))return false;
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return false;
        var block=chunk.getBlockState(pos);
        return block.is(Blocks.ANVIL)||block.is(Blocks.CHIPPED_ANVIL)||block.is(Blocks.DAMAGED_ANVIL);
    }
    private static boolean reachableAnvil(ServerLevel level,HunterEntity body,InfrastructurePlan.Facility facility,BlockPos pos){
        // A hand-held tool needs the adjacent station on the same floor. The
        // wider network visual safety radius is not a physical work position.
        return body.position().distanceToSqr(Vec3.atBottomCenterOf(pos))<=WORKSTATION_REACH_SQUARED
                &&Math.abs(body.getY()-pos.getY())<=.5&&existingAnvil(level,facility,pos);
    }
    private static boolean safeStand(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos pos){
        if(!facility.usableBounds().contains(Vec3.atBottomCenterOf(pos))
                ||!facility.usableBounds().contains(Vec3.atCenterOf(pos.above())))return false;
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        // A deliberately conservative ordinary air column and solid floor.
        return chunk!=null&&chunk.getBlockState(pos).isAir()&&chunk.getBlockState(pos.above()).isAir()
                &&chunk.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP);
    }
    private static boolean localPath(ServerLevel level,InfrastructurePlan.Facility facility,Path path){
        if(path==null||!path.canReach()||path.getNodeCount()<1||path.getNodeCount()>MAX_PATH_NODES)return false;
        for(int i=0;i<path.getNodeCount();i++){
            var node=path.getNode(i);
            BlockPos pos=new BlockPos(node.x,node.y,node.z);
            if(!facility.usableBounds().contains(Vec3.atBottomCenterOf(pos))
                    ||level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null)return false;
        }
        return true;
    }
    /** At most one path search per completed work event; no forced path retry.
     * Only an existing, loaded workstation on this floor is a candidate. */
    private static Sequence approach(ServerLevel level,HunterEntity body,InfrastructurePlan.Facility facility,UUID owner,long now){
        if(body.isNoAi()||!body.getNavigation().isDone()||!body.onGround()||now>Long.MAX_VALUE-APPROACH_TICKS)return null;
        BlockPos origin=body.blockPosition();
        Workstation best=null;
        for(BlockPos pos:BlockPos.betweenClosed(origin.offset(-APPROACH_RADIUS,0,-APPROACH_RADIUS),
                origin.offset(APPROACH_RADIUS,0,APPROACH_RADIUS))){
            if(!existingAnvil(level,facility,pos))continue;
            for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL){
                BlockPos stand=pos.relative(direction);
                double distance=body.position().distanceToSqr(Vec3.atBottomCenterOf(stand));
                if(distance>APPROACH_RADIUS*APPROACH_RADIUS||best!=null&&distance>=best.distance()
                        ||!safeStand(level,facility,stand))continue;
                best=new Workstation(pos.immutable(),stand.immutable(),distance);
            }
        }
        if(best==null)return null;
        var path=body.getNavigation().createPath(best.stand(),0);
        if(!localPath(level,facility,path))return null;
        if(!body.getNavigation().moveTo(path,.8)){
            // Native moveTo may install a path before discovering that it
            // cannot proceed. Clear only that exact attempted path.
            if(body.getNavigation().getPath()==path)body.getNavigation().stop();
            return null;
        }
        var owned=body.getNavigation().getPath();
        if(owned!=path||!localPath(level,facility,owned)){
            if(owned==path)body.getNavigation().stop();
            return null;
        }
        return new Sequence(owner,facility.id(),best.anvil(),now,3,path,now+APPROACH_TICKS);
    }
    private static void cancel(HunterEntity body,Sequence sequence){
        ACTIVE.remove(body);
        // Never stop a route installed by combat, travel, or another native goal.
        if(sequence.approach()!=null&&body.getNavigation().getPath()==sequence.approach())
            body.getNavigation().stop();
    }
    private static BlockPos nearestAnvil(ServerLevel level,HunterEntity body,InfrastructurePlan.Facility facility){
        BlockPos origin=body.blockPosition(),best=null;
        double distance=Double.POSITIVE_INFINITY;
        for(BlockPos pos:BlockPos.betweenClosed(origin.offset(-3,-1,-3),origin.offset(3,2,3))){
            if(!reachableAnvil(level,body,facility,pos))continue;
            double candidate=body.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos));
            if(candidate<distance){best=pos.immutable();distance=candidate;}
        }
        return best;
    }
    public static void begin(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile smith){
        if(smith.presenceEntityId==null)return;
        if(!(server.overworld().getEntity(smith.presenceEntityId) instanceof HunterEntity body)
                ||HunterPresenceManager.profileFor(data,body)!=smith)return;
        var facility=workplace(body,smith);if(facility==null||com.huntersandgates.society.commerce.WorkshopPresentation.ownsActivity(body))return;
        var previous=ACTIVE.remove(body);
        if(previous!=null)cancel(body,previous);
        // Existing movement belongs to native goals, not to this presentation.
        if(!body.getNavigation().isDone())return;
        long now=server.overworld().getGameTime();
        var anvil=nearestAnvil(server.overworld(),body,facility);
        var walking=anvil==null?approach(server.overworld(),body,facility,smith.hunterId,now):null;
        ACTIVE.put(body,walking!=null?walking:new Sequence(smith.hunterId,facility.id(),anvil,now,3,null,now));
    }
    public static void tick(HunterEntity body){
        var sequence=ACTIVE.get(body);if(sequence==null)return;
        if(com.huntersandgates.society.commerce.WorkshopPresentation.ownsActivity(body)){cancel(body,sequence);return;}
        if(!(body.level() instanceof ServerLevel level)){cancel(body,sequence);return;}
        var data=SocietyServices.nativeData(level.getServer());
        var smith=data.getHunterProfile(sequence.owner());
        var facility=smith==null||HunterPresenceManager.profileFor(data,body)!=smith?null:workplace(body,smith);
        if(facility==null||!sequence.facility().equals(facility.id())
                ||sequence.anvil()!=null&&!existingAnvil(level,facility,sequence.anvil())){
            cancel(body,sequence);return;
        }
        long now=level.getGameTime();
        if(sequence.approach()!=null){
            if(body.isNoAi()||now>sequence.deadline()||body.getNavigation().getPath()!=sequence.approach()
                    ||!localPath(level,facility,sequence.approach())){
                cancel(body,sequence);return;
            }
            if(!reachableAnvil(level,body,facility,sequence.anvil())){
                if(body.getNavigation().isDone())cancel(body,sequence);
                return;
            }
            // Reaching the actual anvil uses only native movement; switch to
            // the existing three-swing presentation without another work event.
            body.getNavigation().stop();
            sequence=new Sequence(sequence.owner(),sequence.facility(),sequence.anvil(),now,sequence.remaining(),null,now);
            ACTIVE.put(body,sequence);
        }
        if(!body.getNavigation().isDone()
                ||sequence.anvil()!=null&&!reachableAnvil(level,body,facility,sequence.anvil())){
            cancel(body,sequence);return;
        }
        if(now<sequence.next())return;
        Vec3 spark=body.position().add(0,1,0);BlockPos sound=body.blockPosition();
        boolean animatedImpact=false;
        if(sequence.anvil()!=null){
            // Native look controller only; no forced movement, held hammer
            // replacement or combat animation is introduced.
            Vec3 target=Vec3.atCenterOf(sequence.anvil());
            body.getLookControl().setLookAt(target.x,target.y,target.z,30f,30f);
            spark=target.add(0,.55,0);sound=sequence.anvil();
            UUID owner=sequence.owner();String workshop=sequence.facility();BlockPos anvil=sequence.anvil();
            animatedImpact=ForgeHammerEntity.begin(body,anvil,()->{
                var currentData=SocietyServices.nativeData(level.getServer());
                var currentSmith=currentData.getHunterProfile(owner);
                var current=currentSmith==null||HunterPresenceManager.profileFor(currentData,body)!=currentSmith
                        ?null:workplace(body,currentSmith);
                return current!=null&&workshop.equals(current.id())&&body.getNavigation().isDone()
                        &&!com.huntersandgates.society.commerce.WorkshopPresentation.ownsActivity(body)
                        &&reachableAnvil(level,body,current,anvil);
            })!=null;
        }
        body.swing(InteractionHand.MAIN_HAND,true);
        if(!animatedImpact){
            level.sendParticles(ParticleTypes.CRIT,spark.x,spark.y,spark.z,5,.2,.15,.2,.08);
            level.playSound(null,sound,SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.35f,1.1f);
        }
        if(sequence.remaining()<=1||now>Long.MAX_VALUE-12)ACTIVE.remove(body);
        else ACTIVE.put(body,new Sequence(sequence.owner(),sequence.facility(),sequence.anvil(),now+12,sequence.remaining()-1,null,now));
    }
    public static void stopped(MinecraftServer server){
        for(var body:java.util.List.copyOf(ACTIVE.keySet()))
            if(body.level() instanceof ServerLevel level&&level.getServer()==server){
                var sequence=ACTIVE.get(body);if(sequence!=null)cancel(body,sequence);
            }
    }
}
