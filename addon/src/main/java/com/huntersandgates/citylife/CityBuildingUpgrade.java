package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Bounded additive physical retrofits for an operating public shop annex.
 * The original land, blueprint, property, business and repair/cargo owners
 * remain authoritative. No capacity, utility or sales multiplier is granted. */
final class CityBuildingUpgrade {
    static final String POLICY="shop_lighting_v1";
    static final long SALES_THRESHOLD=256, TREASURY_RESERVE=100;
    private CityBuildingUpgrade(){}

    static boolean validReceiptFacility(CityLifeState state,String facility){
        var p=state.property(facility);var project=state.development(facility);
        return p!=null&&p.kind.equals("SHOP")&&project!=null&&project.commissioned
                &&!project.housing()&&project.reservationFingerprint!=null&&state.business(facility)!=null;
    }
    static boolean validSaved(CityLifeState state,RepairJob job){
        var policy=BuildingUpgradePolicy.find(job.upgradePolicy);
        if(policy==null||job.funding==null||job.roadTarget!=null
                ||job.work!=RepairWork.RESTORE_BLOCK||job.blocks.size()!=1||job.bucketReturn||job.supportState()
                ||!validReceiptFacility(state,job.facility))return false;
        var p=state.property(job.facility);var block=job.blocks.getFirst();
        return job.funding.owner().equals(Owner.publicOwner(p.country))
                &&block.block().equals(policy.material)&&block.properties().equals(policy.properties);
    }
    /** Called only after a successful live native write and its settled
     * invoice. An externally installed block or interrupted write cannot
     * acquire this historical paid bit merely by matching the template. */
    static void recordPaidInstallation(CityLifeState state,RepairJob job){
        if(job.upgradePolicy==null||state.repairs.get(job.id)!=job||!validSaved(state,job)
                ||!job.complete()||job.restored!=1||job.repairCargo!=null||job.repairPayment!=null||job.repairEscrow!=0)return;
        var policy=BuildingUpgradePolicy.find(job.upgradePolicy);
        int old=state.buildingUpgradeReceipt(job.facility),next=policy.record(old);
        if(old!=next){state.buildingUpgradeReceipts.put(job.facility,next);state.changed();}
    }
    static boolean authorized(CityLifeState state,RepairJob job){
        if(!validSaved(state,job))return false;
        var p=state.property(job.facility);var company=state.business(job.facility);
        var policy=BuildingUpgradePolicy.find(job.upgradePolicy);
        return p.owner.equals(job.funding.owner())&&p.version==job.funding.propertyVersion()
                &&!p.locked&&!p.listed&&p.renter==null&&company.totalSales>=policy.sales
                &&state.incidents.values().stream().noneMatch(i->i.country==p.country&&i.city==p.city&&i.status!=IncidentStatus.CLOSED)
                &&state.repairs.values().stream().noneMatch(r->r!=job&&r.upgradePolicy==null&&!r.complete()&&r.facility.equals(p.id));
    }

    private static boolean eligibleFacility(InfrastructurePlan.Facility f){
        return f!=null&&f.municipalExpansionLot()&&f.kind()==FacilityKind.SHOP;
    }
    private static BlockPos point(InfrastructurePlan.Facility f,BuildingUpgradePolicy policy){
        return new BlockPos(f.footprint().minX()+policy.x,f.groundY()+policy.y,f.footprint().minZ()+policy.z);
    }
    private static RepairBlock record(InfrastructurePlan.Facility f,BuildingUpgradePolicy policy){
        var p=point(f,policy);
        return new RepairBlock(new Position(p.getX(),p.getY(),p.getZ()),policy.material,policy.properties);
    }
    private static BlockState template(InfrastructurePlan.Facility f,BlockPos p){
        return ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ());
    }
    /** Only versioned empty interior cells with their exact original
     * floor or roof support can be improved. */
    static CityOriginalRepair.Target target(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f,
            RepairJob job,BlockPos p,BlockState requested){
        if(!eligibleFacility(f)||!validSaved(state,job)||!f.id().equals(job.facility))return null;
        var policy=BuildingUpgradePolicy.find(job.upgradePolicy);
        if(!p.equals(point(f,policy))||requested==null||!requested.equals(CityReconstruction.restore(record(f,policy))))return null;
        var project=state.development(f.id());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||plan.growthReservation(f.id())
                .filter(reservation->reservation.facility().equals(f)&&reservation.fingerprint().equals(project.reservationFingerprint)
                        &&reservation.supplier().equals(project.supplier)).isEmpty())return null;
        var original=template(f,p);var support=p.above(policy.support);var expectedSupport=template(f,support);
        if(original==null||!original.isAir()||expectedSupport==null||expectedSupport.isAir()
                ||!level.hasChunkAt(support)||!DevelopmentBlueprint.matchesInstalled(level.getBlockState(support),expectedSupport)
                ||level.getBlockEntity(support)!=null)return null;
        var required=CityOriginalRepair.required(requested);
        return required==null?null:new CityOriginalRepair.Target(f,p,requested,required,
                List.of(new CityOriginalRepair.Cell(p,requested)));
    }

    /** Admission owns neither money nor items; the original reconstruction
     * queue, guarded invoice and actual worker handle every subsequent step. */
    static boolean admit(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility f,long cycle){
        if(state==null||state.reconstructionCommit||!level.getServer().isSameThread()
                ||!MunicipalPowerService.bound(state,plan)||state.repairs.size()>=256
                ||!eligibleFacility(f)||!CityOriginalRepair.commissioned(state,f)||!InfrastructureServer.isReady(level,f.id()))return false;
        var property=state.property(f.id());var retail=state.business(f.id());
        if(property==null||retail==null||retail.totalSales<SALES_THRESHOLD
                ||state.repairs.values().stream().anyMatch(r->r.facility.equals(f.id())
                    &&(!r.complete()||r.repairCargo!=null||r.repairPayment!=null)))return false;
        var source=plan.repairSupplier(f.site()).orElse(null);
        if(!CityDevelopment.sourceReady(level,state,source)||!source.municipalConstructionWorkshop()
                ||state.repairs.values().stream().anyMatch(r->!r.complete()&&r.facility.equals(source.id())))return false;
        var company=state.business(source.id());
        if(company.employees.stream().map(state::civilian).noneMatch(c->CityDevelopment.eligible(state,c,company)
                &&!CityDevelopment.assigned(state,c)&&c.trip==null&&c.destination.isEmpty()
                &&c.routine==Routine.WORKING&&source.id().equals(c.location)))return false;
        for(var policy:BuildingUpgradePolicy.values()){
            if(retail.totalSales<policy.sales
                    ||state.publicBalance(f.countryId())<CityPropertyRepairFunding.invoice(policy.material)+TREASURY_RESERVE)continue;
            var p=point(f,policy);var original=record(f,policy);
            var job=new RepairJob(UUID.randomUUID(),f.id(),List.of(original),cycle);
            job.funding=new RepairFunding(property.owner,property.version);job.upgradePolicy=policy.id;
            // A historical receipt is not proof the current native block
            // survives. A missing paid improvement may be rebuilt using
            // another real material and invoice, never its former contents.
            if(!authorized(state,job)||CityOriginalRepair.inspect(level,target(level,state,f,job,p,CityReconstruction.restore(original)))
                    !=CityOriginalRepair.Check.READY)continue;
            state.repairs.put(job.id,job);state.changed();SocietyServices.changed(level.getServer());return true;
        }
        return false;
    }

    static void retireIfEmpty(CityLifeState state,RepairJob job){
        if(job.upgradePolicy==null||job.complete()||job.repairWorker!=null||job.repairCargo!=null||job.repairPayment!=null
                ||job.repairEscrow!=0||CityRepairProcurement.hasConstructionWork(state,job))return;
        job.abandonRemaining();state.changed();
    }

    static List<String> status(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f){
        if(state==null||!eligibleFacility(f)||!CityOriginalRepair.commissioned(state,f))return List.of();
        var company=state.business(f.id());if(company==null)return List.of();
        var active=state.repairs.values().stream().filter(r->r.facility.equals(f.id())&&r.upgradePolicy!=null&&!r.complete()).findFirst().orElse(null);
        if(active!=null)return List.of("Shop "+BuildingUpgradePolicy.find(active.upgradePolicy).label+": awaiting funded native material and engineer.");
        var rows=new ArrayList<String>();int paid=state.buildingUpgradeReceipt(f.id());
        for(var policy:BuildingUpgradePolicy.values()){
            var p=point(f,policy);var expected=CityReconstruction.restore(record(f,policy));
            boolean present=level.hasChunkAt(p)&&expected!=null&&DevelopmentBlueprint.matches(level.getBlockState(p),expected);
            rows.add(policy.label+": "+(present?(policy.recorded(paid)?"paid, present":"present; no paid receipt"):
                    policy.recorded(paid)?"previously paid; live cell unconfirmed":
                            Math.min(company.totalSales,policy.sales)+"/"+policy.sales+" sales"));
        }
        return List.of("Shop upgrades: "+String.join("; ",rows)+".");
    }
}
