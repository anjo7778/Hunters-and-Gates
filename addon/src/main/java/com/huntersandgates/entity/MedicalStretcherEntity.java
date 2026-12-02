package com.huntersandgates.entity;

import com.huntersandgates.citylife.CityMedicalResponse;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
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
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){}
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
        if(age%10==0){
            Vec3 lead=position().add(direction.scale(Math.min(2.6,remaining)));
            if(com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,worker.position(),lead)){
                worker.setNoAi(false);worker.getNavigation().moveTo(lead.x,lead.y,lead.z,.75);
            }else worker.getNavigation().stop();
        }
        if(worker.distanceToSqr(this)>9||!worker.hasLineOfSight(patient))return;
        Vec3 step=direction.scale(Math.min(STEP,remaining)),next=position().add(step);
        if(!CityMedicalResponse.stretcherSpace(patient,ticket,next,this)
                ||!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,position(),next))return;
        setYRot((float)Math.toDegrees(Math.atan2(-direction.x,direction.z)));
        move(MoverType.SELF,step);
        setDeltaMovement(Vec3.ZERO);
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
