package com.huntersandgates.entity;

import com.huntersandgates.citylife.CityMedicalResponse;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** One temporary, owner-bound local medical loading aid. Never saved,
 * summoned by an item, used for autonomous travel or used as a healing source. */
public final class MedicalStretcherEntity extends Entity {
    public static final int MAX_TICKS=400;
    private static final double STEP=.08;
    private static final double PUSH_OFFSET=1.9;
    private static final EntityDataAccessor<Float> WHEEL_TRAVEL=SynchedEntityData.defineId(
            MedicalStretcherEntity.class,EntityDataSerializers.FLOAT);
    private UUID patientId,ticketId,clinicianId;
    private Vec3 target;
    private int age;
    public MedicalStretcherEntity(EntityType<? extends MedicalStretcherEntity> type,Level level){
        super(type,level);setNoGravity(true);
    }
    public static boolean start(ServerPlayer patient,TransportState.Trip ticket,Vec3 target){
        var level=patient.serverLevel();
        if(patient.isPassenger()||target==null||ticket==null||ticket.clinician()==null
                ||!patient.getUUID().equals(ticket.actor().id())||!CityMedicalResponse.stretcherSpace(patient,ticket,patient.position(),null))return false;
        var e=new MedicalStretcherEntity(PowerEntities.STRETCHER.get(),level);
        e.patientId=patient.getUUID();e.ticketId=ticket.id();e.clinicianId=ticket.clinician();e.target=target;
        e.setPos(patient.position());e.setYRot(patient.getYRot());
        if(!level.addFreshEntity(e)){e.discard();return false;}
        if(!patient.startRiding(e,true)){e.discard();return false;}
        return true;
    }
    public boolean owns(ServerPlayer player,TransportState.Trip ticket){
        return !isRemoved()&&ticket!=null&&patientId!=null&&patientId.equals(player.getUUID())
                &&ticket.id().equals(ticketId)&&ticket.clinician()!=null&&ticket.clinician().equals(clinicianId)
                &&player.getVehicle()==this;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){builder.define(WHEEL_TRAVEL,0f);}
    /** Client animation reads actual accumulated movement, never a guessed ticking speed. */
    public float wheelTravel(){return entityData.get(WHEEL_TRAVEL);}
    @Override protected void readAdditionalSaveData(CompoundTag tag){patientId=null;ticketId=null;clinicianId=null;target=null;}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
    @Override protected boolean canAddPassenger(Entity passenger){return patientId!=null&&patientId.equals(passenger.getUUID())&&getPassengers().isEmpty();}
    @Override public boolean isPickable(){return false;}
    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel level))return;
        if(!ModList.get().isLoaded("hunter_society")||!ModList.get().isLoaded("automobility")
                ||patientId==null||ticketId==null||target==null){discard();return;}
        var patient=level.getServer().getPlayerList().getPlayer(patientId);
        if(patient==null||patient.getVehicle()!=this||!patient.isAlive()||patient.isRemoved()){discard();return;}
        var transit=TransportService.state(level.getServer());var ticket=transit==null?null:transit.trip(ticketId);
        if(++age>=MAX_TICKS||ticket==null||!owns(patient,ticket)||!CityMedicalResponse.awaitingDispatch(patient,ticket)){
            finish(patient,false,"Stretcher assistance ended; reopen Travel to review your ticket.");return;
        }
        var worker=CityMedicalResponse.crewBody(level,ticket);
        if(worker==null||!CityMedicalResponse.assignedCrew(ticket,worker)||worker.isPassenger()||!worker.isAlive()){
            finish(patient,false,"The assigned clinician is unavailable.");return;
        }
        Vec3 delta=target.subtract(position());double remaining=delta.horizontalDistance();
        if(remaining<=.12){finish(patient,true,"Stretcher reached the boarding lane.");return;}
        Vec3 direction=new Vec3(delta.x,0,delta.z).normalize();
        setYRot((float)Math.toDegrees(Math.atan2(-direction.x,direction.z)));
        // The actual worker navigates to the rear push handle, not to a
        // point in front of the cot. No dragging or teleporting a clinician.
        Vec3 push=position().subtract(direction.scale(PUSH_OFFSET));
        if(age%5==0){
            var feet=net.minecraft.core.BlockPos.containing(push);
            if(level.hasChunkAt(feet)&&level.hasChunkAt(feet.below())
                    &&level.isPositionEntityTicking(feet)&&level.getWorldBorder().isWithinBounds(feet)
                    &&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),net.minecraft.core.Direction.UP)
                    &&com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,worker.position(),push)){
                worker.setNoAi(false);worker.getNavigation().moveTo(push.x,push.y,push.z,.75);
                worker.getLookControl().setLookAt(getX(),getY()+.8,getZ());
            }else worker.getNavigation().stop();
        }
        Vec3 relative=worker.position().subtract(position());
        double rear=-relative.dot(direction);
        double lateral=Math.abs(relative.dot(new Vec3(-direction.z,0,direction.x)));
        if(rear<1.35||rear>2.85||lateral>.8||Math.abs(relative.y)>.75
                ||worker.distanceToSqr(push)>1.25||!worker.hasLineOfSight(patient))return;
        Vec3 step=direction.scale(Math.min(STEP,remaining)),next=position().add(step);
        if(!CityMedicalResponse.stretcherSpace(patient,ticket,next,this)
                ||!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,position(),next))return;
        Vec3 before=position();
        move(MoverType.SELF,step);
        setDeltaMovement(Vec3.ZERO);
        float travelled=(float)position().subtract(before).horizontalDistance();
        if(travelled>0)entityData.set(WHEEL_TRAVEL,Math.min(32f,wheelTravel()+travelled));
    }
    private void finish(ServerPlayer patient,boolean board,String notice){
        var level=patient.serverLevel();
        var transit=TransportService.state(level.getServer());var ticket=transit==null?null:transit.trip(ticketId);
        Vec3 exit=position();
        // Keep vanilla local dismount as the fallback. A blocked space cannot
        // authorize a forced teleport, nor auto-boarding after failed dismount.
        boolean safe=CityMedicalResponse.stretcherSpace(patient,ticket,exit,this);
        patient.stopRiding();
        if(patient.isPassenger())return;
        if(safe&&patient.distanceToSqr(exit)<=16)patient.teleportTo(level,exit.x,exit.y,exit.z,patient.getYRot(),patient.getXRot());
        discard();
        patient.sendSystemMessage(Component.literal(notice));
        if(board&&safe&&ticket!=null&&!ticket.terminal()){
            var result=TransportService.board(patient,ticket.id());
            patient.sendSystemMessage(Component.literal(result.message()));
        }
    }
}
