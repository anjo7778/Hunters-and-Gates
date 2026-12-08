package com.huntersandgates.citylife;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.*;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Recover one actual public barrel drop into its recorded empty original
 * storage cell. Never replay destroyed contents, issue a replacement item,
 * collect private/unmarked drops, or grant work from elapsed time. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MunicipalStorageRecovery {
    private static final String TAG="huntersgates_municipal_storage_drop";
    record Input(InfrastructurePlan.Facility source,ItemEntity entity,ItemStack before){}
    private MunicipalStorageRecovery(){}
    private static boolean pending(CityLifeState state,InfrastructurePlan.Facility source){
        var pos=MunicipalRepairSupply.locker(source);
        return state.repairs.values().stream().anyMatch(j->!j.complete()&&j.work==CityLifeState.RepairWork.RESTORE_BLOCK
                &&j.facility.equals(source.id())&&j.blocks.subList(j.cursor,j.blocks.size()).stream().anyMatch(b->{
                    var p=b.position();return p.x()==pos.getX()&&p.y()==pos.getY()&&p.z()==pos.getZ()
                            &&MunicipalWorkshopAssets.required(source,pos,CityReconstruction.restore(b))!=null;
                }));
    }
    private static boolean owner(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility source){
        if(!MunicipalPowerService.bound(state,plan)||source==null||!source.municipalStorageRecovery()
                ||plan.facility(source.id()).filter(source::equals).isEmpty()||!InfrastructureServer.isReady(level,source.id()))return false;
        var p=state.property(source.id());
        return p!=null&&p.owner().equals(CityLifeState.Owner.publicOwner(source.countryId()))&&!p.locked()&&p.renter()==null
                &&p.country()==source.countryId()&&p.city()==source.cityId()&&p.kind().equals(source.kind().name());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void drops(BlockDropsEvent event){
        if(event.isCanceled()||!ModList.get().isLoaded("hunter_society"))return;
        var level=event.getLevel();var plan=InfrastructureServer.planFor(level).orElse(null);var state=CityLifeService.state(level.getServer());
        if(plan==null||state==null)return;
        var pos=event.getPos();var source=plan.at(pos.getX(),pos.getY(),pos.getZ()).orElse(null);
        if(!owner(level,state,plan,source)||!pos.equals(MunicipalRepairSupply.locker(source))||!pending(state,source)
                ||MunicipalWorkshopAssets.required(source,pos,event.getState())==null
                ||!(event.getBlockEntity() instanceof BarrelBlockEntity barrel)||barrel.getType()!=BlockEntityType.BARREL
                ||!barrel.getBlockPos().equals(pos))return;
        // Vanilla merges ItemEntities only when target UUIDs agree. This
        // original facility identity keeps public salvage separate from a
        // nearby player's otherwise identical private stack.
        for(var item:event.getDrops())if(item.level()==level&&item.getTarget()==null&&level.getEntity(item.getUUID())==null
                &&MunicipalRepairSupply.matches(item.getItem(),Items.BARREL)){
            item.setTarget(source.identity());var marker=new CompoundTag();marker.putInt("schema",1);
            marker.putString("facility",source.id());marker.putString("infrastructure",plan.fingerprint());
            item.getPersistentData().put(TAG,marker);
        }
    }
    private static boolean original(ServerLevel level,InfrastructurePlan plan,InfrastructurePlan.Facility source,ItemEntity entity){
        if(entity==null||entity.isRemoved()||entity.level()!=level||level.getEntity(entity.getUUID())!=entity
                ||!level.hasChunkAt(entity.blockPosition())||!source.identity().equals(entity.getTarget())
                ||!MunicipalRepairSupply.matches(entity.getItem(),Items.BARREL)||entity.getItem().getCount()>64
                ||!entity.getPersistentData().contains(TAG,Tag.TAG_COMPOUND))return false;
        var marker=entity.getPersistentData().getCompound(TAG);
        return marker.getAllKeys().equals(java.util.Set.of("schema","facility","infrastructure"))
                &&marker.contains("schema",Tag.TAG_INT)&&marker.getInt("schema")==1
                &&marker.contains("facility",Tag.TAG_STRING)&&marker.getString("facility").equals(source.id())
                &&marker.contains("infrastructure",Tag.TAG_STRING)&&marker.getString("infrastructure").equals(plan.fingerprint());
    }
    static Input prepare(ServerLevel level,CityLifeState state,CityLifeState.RepairJob job){
        if(!level.getServer().isSameThread()||job==null||state.repairs.get(job.id)!=job||job.complete()||job.writing
                ||job.work!=CityLifeState.RepairWork.RESTORE_BLOCK||job.supportState()||job.repairCargo!=null||job.paidAhead.contains(job.cursor))return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);var source=plan==null?null:plan.facility(job.facility).orElse(null);
        if(!owner(level,state,plan,source))return null;
        var record=job.blocks.get(job.cursor);var pos=MunicipalRepairSupply.locker(source);var p=record.position();
        if(p.x()!=pos.getX()||p.y()!=pos.getY()||p.z()!=pos.getZ()||!level.hasChunkAt(pos)
                ||!level.getBlockState(pos).isAir()||level.getBlockEntity(pos)!=null)return null;
        var required=MunicipalWorkshopAssets.required(source,pos,CityReconstruction.restore(record));
        if(required==null||required.item()!=Items.BARREL||MunicipalRepairUnit.blocked(level,source,MunicipalRepairUnit.resolve(source,pos,required.replacement()))!=null)return null;
        var drop=level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(4),e->original(level,plan,source,e))
                .stream().min(Comparator.comparingDouble((ItemEntity e)->e.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)))
                        .thenComparing(ItemEntity::getUUID)).orElse(null);
        return drop==null?null:new Input(source,drop,drop.getItem().copy());
    }
    /** Attend the surviving material and missing work cell together using
     * twelve loaded original-workshop stances and ordinary native movement. */
    static boolean navigate(ServerLevel level,CityLifeState.Civilian worker,Villager body,Input input){
        var source=input.source();var point=MunicipalRepairSupply.locker(source);var drop=input.entity();
        if(body.distanceToSqr(drop)<=16&&body.hasLineOfSight(drop)&&CityRepairCrew.present(level,body,source,point))
            return CityRepairCrew.navigate(level,worker,body,source,point);
        var stances=new java.util.ArrayList<BlockPos>();
        for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL)for(int distance=2;distance<=4;distance++){
            var at=point.relative(direction,distance);var feet=net.minecraft.world.phys.Vec3.atBottomCenterOf(at);
            if(!source.usableBounds().contains(feet)||feet.distanceToSqr(drop.position())>9
                    ||!CityRepairCrew.loadedBetween(level,body.blockPosition(),at)||!CityLifeService.safeSpawn(level,at,body))continue;
            var sight=level.clip(new net.minecraft.world.level.ClipContext(feet.add(0,body.getEyeHeight(),0),drop.position(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,body));
            if(sight.getType()==net.minecraft.world.phys.HitResult.Type.MISS)stances.add(at);
        }
        stances.sort(Comparator.comparingDouble(at->body.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(at))));
        for(var at:stances){
            var path=body.getNavigation().createPath(at,0);
            if(path==null||!path.canReach()||!path.getTarget().equals(at)||path.getEndNode()==null||!path.getEndNode().asBlockPos().equals(at))continue;
            HunterCityTravel.navigateTransit(level,body,at,.25);return true;
        }
        body.getNavigation().stop();return true;
    }
    static boolean consume(ServerLevel level,CityLifeState state,Input input,Villager body,MunicipalRepairUnit.WriteAttempt write){
        if(input==null||!state.reconstructionCommit||body==null||body.isRemoved()||!body.isAlive()||body.level()!=level||body.isPassenger()
                ||level.getEntity(body.getUUID())!=body||body.distanceToSqr(input.entity())>16||!body.hasLineOfSight(input.entity())
                ||!original(level,InfrastructureServer.planFor(level).orElseThrow(),input.source(),input.entity())
                ||!ItemStack.matches(input.before(),input.entity().getItem()))return false;
        var entity=input.entity();entity.setItem(input.before().copyWithCount(input.before().getCount()-1));
        boolean completed=false;
        try{completed=write.write()==MunicipalRepairUnit.WriteOutcome.COMPLETED;return completed;}
        finally{
            if(completed||write.outcome()!=MunicipalRepairUnit.WriteOutcome.ROLLED_BACK){
                if(entity.getItem().isEmpty()&&!entity.isRemoved())entity.discard();
            }else if(!entity.isRemoved()&&level.getEntity(entity.getUUID())==entity
                    &&(entity.getItem().isEmpty()||ItemStack.isSameItemSameComponents(entity.getItem(),input.before()))
                    &&entity.getItem().getCount()==input.before().getCount()-1)entity.setItem(input.before().copy());
            else{
                var returned=new ItemEntity(level,entity.getX(),entity.getY(),entity.getZ(),new ItemStack(Items.BARREL));
                returned.setTarget(input.source().identity());returned.getPersistentData().put(TAG,entity.getPersistentData().getCompound(TAG).copy());
                if(!level.addFreshEntity(returned))throw new IllegalStateException("Could not return actual reserved public storage material");
            }
        }
    }
}
