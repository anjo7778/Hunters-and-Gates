package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;

/** One current missing cover item uses actual supplier stock, the original
 * assigned worker, real paid travel and the existing public treasury. The
 * unpaid cargo is distinct from recovered native excavation inventory. */
final class MunicipalRoadCoverSupply {
    private MunicipalRoadCoverSupply(){}
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
    static boolean active(RepairJob job){return job.roadAccess!=null&&job.roadAccess.supplyIndex>=0;}
    private static BlockPos pos(MunicipalRoadAccessState.Part part){var p=part.before().position();return new BlockPos(p.x(),p.y(),p.z());}
    private static InfrastructurePlan.Facility source(ServerLevel level,CityLifeState state,RepairJob job){
        return CityRepairProcurement.supplier(level,state,job.facility);
    }
    private static MunicipalRoadAccessState.Part demand(ServerLevel level,CityLifeState state,RepairJob job){
        var a=job.roadAccess;
        if(a==null||a.uncertain||!a.placed||a.backfilled()||a.supplyIndex!=a.parts.size()-1-a.backfill
                ||!MunicipalRoadRepair.valid(level,state,job)||MunicipalRoadAccess.geometry(level,state,job)==null)return null;
        var part=a.parts.get(a.supplyIndex);var target=pos(part);
        return part.material()&&RepairMaterialPolicy.price(part.item())>0&&(!level.hasChunkAt(target)
                ||level.getBlockState(target).isAir()&&level.getBlockEntity(target)==null)?part:null;
    }
    private static boolean settled(Civilian worker,String facility){return worker.trip==null&&worker.destination.isEmpty()&&worker.location.equals(facility);}
    private static boolean payable(CityLifeState state,RepairJob job,InfrastructurePlan.Facility source,String item){
        var p=state.property(source.id());var company=state.business(source.id());var target=state.property(job.facility);long price=RepairMaterialPolicy.price(item);
        return price>0&&p!=null&&company!=null&&target!=null&&p.owner.equals(Owner.publicOwner(p.country))&&!p.locked&&p.renter==null
                &&source.countryId()==target.country&&source.cityId()==target.city&&company.country==target.country
                &&state.publicBalance(target.country)>=price&&company.cash<=CityLifeState.MAX_MONEY-price
                &&company.totalSales<=CityLifeState.MAX_MONEY-price;
    }
    static int intakeTarget(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String item){
        int wanted=0;
        for(var job:state.repairs.values()){
            if(!active(job)||job.roadAccess.recovery!=null)continue;var part=demand(level,state,job);if(part==null||!part.item().equals(item))continue;
            var original=source(level,state,job);
            if(original==null||!original.equals(source)||!payable(state,job,source,item))continue;
            if(job.roadAccess.carrier==null)continue;
            var body=CityLifeService.transitBody(level,job.roadAccess.carrier);
            if(body==null)continue;
            var type=BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
            int owned=MunicipalRoadMaterial.count(body.getInventory(),new MunicipalRoadMaterial.Owner(job.id,state.infrastructureFingerprint()),type);
            int carried=job.roadAccess.coverCargo==null?0:1;
            wanted=Math.max(wanted,Math.max(0,part.count()-owned-carried));
        }
        return wanted;
    }
    static boolean duty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(!active(job))return false;var a=job.roadAccess;
        if(a.uncertain||!worker.id.equals(a.carrier))return true;
        var source=source(level,state,job);if(source==null||!source.id().equals(worker.workplace))return true;
        var part=demand(level,state,job);var cargo=a.coverCargo;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(cargo!=null){
            boolean needed=part!=null&&part.item().equals(cargo.item())&&payable(state,job,source,cargo.item());
            String destination=needed?job.facility:source.id();
            if(settled(worker,destination)){
                worker.routine=Routine.WORKING;
                if(!needed)returnCargo(level,state,job,worker,source);
                return true;
            }
            if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,destination);}
            return true;
        }
        if(part==null){a.supplyIndex=-1;changed(level,state);return false;}
        var body=CityLifeService.transitBody(level,worker.id);var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(part.item()));
        if(body!=null&&MunicipalRoadMaterial.count(body.getInventory(),new MunicipalRoadMaterial.Owner(job.id,state.infrastructureFingerprint()),item)>=part.count()){
            a.supplyIndex=-1;changed(level,state);return false;
        }
        if(!payable(state,job,source,part.item()))return true;
        if(settled(worker,source.id())){
            worker.routine=Routine.WORKING;
            var stock=MunicipalRepairSupply.storage(level,state,source);
            if(stock==null||!CityRepairCrew.present(level,body,source,MunicipalRepairSupply.locker(source)))return true;
            for(int slot=0;slot<stock.getContainerSize();slot++)if(MunicipalRepairSupply.matches(stock.getItem(slot),item)){
                var actual=stock.removeItem(slot,1);
                if(actual.getCount()!=1||!MunicipalRepairSupply.matches(actual,item))throw new IllegalStateException("Original cover stock changed during native extraction");
                a.coverCargo=new RepairCargo(source.id(),worker.id,part.item(),a.supplyIndex);stock.setChanged();changed(level,state);break;
            }
            return true;
        }
        if(worker.trip==null){worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,source.id());}
        return true;
    }
    static boolean atSource(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,Villager body){
        if(!active(job))return false;
        var source=source(level,state,job);
        return source!=null&&settled(worker,source.id())&&CityRepairCrew.navigate(level,worker,body,source,MunicipalRepairSupply.locker(source));
    }
    private static boolean returnCargo(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,InfrastructurePlan.Facility source){
        var cargo=job.roadAccess.coverCargo;var body=CityLifeService.transitBody(level,worker.id);
        if(cargo==null||!worker.id.equals(cargo.carrier())||!cargo.supplier().equals(source.id())
                ||!CityRepairCrew.present(level,body,source,MunicipalRepairSupply.locker(source)))return false;
        var actual=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(cargo.item())));
        if(!MunicipalRepairSupply.insert(MunicipalRepairSupply.storage(level,state,source),actual))return false;
        job.roadAccess.coverCargo=null;changed(level,state);return true;
    }
    static boolean deliver(ServerLevel level,CityLifeState state,RepairJob job,Villager body){
        var a=job.roadAccess;var cargo=a.coverCargo;if(cargo==null)return true;
        var part=demand(level,state,job);var worker=state.civilian(a.carrier);var source=source(level,state,job);
        if(part==null||worker==null||source==null||!settled(worker,job.facility)||!worker.id.equals(cargo.carrier())
                ||!source.id().equals(cargo.supplier())||!part.item().equals(cargo.item())||!payable(state,job,source,cargo.item())
                ||!MunicipalRoadWork.attended(level,body,pos(part)))return false;
        var company=state.business(source.id());var property=state.property(job.facility);
        long price=RepairMaterialPolicy.price(cargo.item()),funds=state.publicBalance(property.country),cash=company.cash,sales=company.totalSales;
        var actual=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(cargo.item())));
        MunicipalRoadMaterial.mark(actual,new MunicipalRoadMaterial.Owner(job.id,state.infrastructureFingerprint()));
        boolean accepted=false,settled=false;job.writing=true;a.coverCargo=null;
        try{
            accepted=MunicipalRoadMaterial.put(body.getInventory(),actual,new MunicipalRoadMaterial.Owner(job.id,state.infrastructureFingerprint()));
            if(accepted&&CityLifeService.state(level.getServer())==state&&state.repairs.get(job.id)==job
                    &&state.business(company.facility)==company&&state.property(job.facility)==property
                    &&state.publicBalance(property.country)==funds&&company.cash==cash&&company.totalSales==sales){
                state.publicFunds.put(property.country,funds-price);company.cash+=price;company.totalSales+=price;settled=true;
            }else if(!actual.isEmpty())a.coverCargo=cargo;
            else{a.uncertain=true;a.coverUnsettled=cargo;}
        }finally{
            if(!settled&&a.coverCargo==null){
                if(!actual.isEmpty())a.coverCargo=cargo;
                else{a.uncertain=true;a.coverUnsettled=cargo;}
            }
            job.writing=false;changed(level,state);
        }
        return accepted&&!a.uncertain;
    }
}
