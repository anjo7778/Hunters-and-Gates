package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A first bounded physical retrofit for an operating public shop annex.
 * The original land, blueprint, property, business and repair/cargo owners
 * remain authoritative. No capacity, utility or sales multiplier is granted. */
final class CityBuildingUpgrade {
    static final String POLICY="shop_lighting_v1";
    static final long SALES_THRESHOLD=256, TREASURY_RESERVE=100;
    private static final String MATERIAL="minecraft:sea_lantern";
    private CityBuildingUpgrade(){}

    static boolean validSaved(CityLifeState state,RepairJob job){
        if(!POLICY.equals(job.upgradePolicy)||job.funding==null||job.roadTarget!=null
                ||job.work!=RepairWork.RESTORE_BLOCK||job.blocks.size()!=1||job.bucketReturn||job.supportState())return false;
        var p=state.property(job.facility);var project=state.development(job.facility);
        return p!=null&&p.kind.equals("SHOP")&&project!=null&&project.commissioned
                &&!project.housing()&&project.reservationFingerprint!=null
                &&state.business(job.facility)!=null&&job.funding.owner().equals(Owner.publicOwner(p.country))
                &&job.blocks.getFirst().block().equals(MATERIAL)&&job.blocks.getFirst().properties().isEmpty();
    }
    static boolean authorized(CityLifeState state,RepairJob job){
        if(!validSaved(state,job))return false;
        var p=state.property(job.facility);var company=state.business(job.facility);
        return p.owner.equals(job.funding.owner())&&p.version==job.funding.propertyVersion()
                &&!p.locked&&!p.listed&&p.renter==null&&company.totalSales>=SALES_THRESHOLD
                &&state.incidents.values().stream().noneMatch(i->i.country==p.country&&i.city==p.city&&i.status!=IncidentStatus.CLOSED)
                &&state.repairs.values().stream().noneMatch(r->r!=job&&r.upgradePolicy==null&&!r.complete()&&r.facility.equals(p.id));
    }

    private static boolean eligibleFacility(InfrastructurePlan.Facility f){
        return f!=null&&f.municipalExpansionLot()&&f.kind()==FacilityKind.SHOP;
    }
    private static BlockPos point(InfrastructurePlan.Facility f){
        return new BlockPos(f.footprint().minX()+6,f.groundY()+4,f.footprint().minZ()+6);
    }
    private static BlockState template(InfrastructurePlan.Facility f,BlockPos p){
        return ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ());
    }
    /** The only permitted improvement cell is a versioned empty ceiling
     * location. Its original solid roof must remain intact. */
    static CityOriginalRepair.Target target(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f,
            RepairJob job,BlockPos p,BlockState requested){
        if(!eligibleFacility(f)||!validSaved(state,job)||!f.id().equals(job.facility)||!p.equals(point(f))
                ||requested==null||!requested.equals(Blocks.SEA_LANTERN.defaultBlockState()))return null;
        var project=state.development(f.id());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||plan.growthReservation(f.id())
                .filter(reservation->reservation.facility().equals(f)&&reservation.fingerprint().equals(project.reservationFingerprint)
                        &&reservation.supplier().equals(project.supplier)).isEmpty())return null;
        var original=template(f,p);var roof=p.above();var expectedRoof=template(f,roof);
        if(original==null||!original.isAir()||expectedRoof==null||expectedRoof.isAir()
                ||!level.hasChunkAt(roof)||!DevelopmentBlueprint.matchesInstalled(level.getBlockState(roof),expectedRoof)
                ||level.getBlockEntity(roof)!=null)return null;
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
                ||state.publicBalance(f.countryId())<CityPropertyRepairFunding.invoice(MATERIAL)+TREASURY_RESERVE
                ||state.repairs.values().stream().anyMatch(r->r.facility.equals(f.id())
                    &&(!r.complete()||r.repairCargo!=null||r.repairPayment!=null)))return false;
        var source=plan.repairSupplier(f.site()).orElse(null);
        if(!CityDevelopment.sourceReady(level,state,source)||!source.municipalConstructionWorkshop()
                ||state.repairs.values().stream().anyMatch(r->!r.complete()&&r.facility.equals(source.id())))return false;
        var company=state.business(source.id());
        if(company.employees.stream().map(state::civilian).noneMatch(c->CityDevelopment.eligible(state,c,company)
                &&!CityDevelopment.assigned(state,c)&&c.trip==null&&c.destination.isEmpty()
                &&c.routine==Routine.WORKING&&source.id().equals(c.location)))return false;
        var p=point(f);var job=new RepairJob(UUID.randomUUID(),f.id(),
                List.of(new RepairBlock(new Position(p.getX(),p.getY(),p.getZ()),MATERIAL,Map.of())),cycle);
        job.funding=new RepairFunding(property.owner,property.version);job.upgradePolicy=POLICY;
        if(!authorized(state,job)||CityOriginalRepair.inspect(level,target(level,state,f,job,p,Blocks.SEA_LANTERN.defaultBlockState()))
                !=CityOriginalRepair.Check.READY)return false;
        state.repairs.put(job.id,job);state.changed();SocietyServices.changed(level.getServer());return true;
    }

    static void retireIfEmpty(CityLifeState state,RepairJob job){
        if(job.upgradePolicy==null||job.complete()||job.repairWorker!=null||job.repairCargo!=null||job.repairPayment!=null
                ||job.repairEscrow!=0||CityRepairProcurement.hasConstructionWork(state,job))return;
        job.abandonRemaining();state.changed();
    }

    static List<String> status(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility f){
        if(state==null||!eligibleFacility(f)||!CityOriginalRepair.commissioned(state,f))return List.of();
        if(state.repairs.values().stream().anyMatch(r->r.facility.equals(f.id())&&POLICY.equals(r.upgradePolicy)&&!r.complete()))
            return List.of("Shop lighting retrofit: awaiting funded native material and engineer.");
        var p=point(f);
        if(level.hasChunkAt(p)&&level.getBlockState(p).is(Blocks.SEA_LANTERN))
            return List.of("Shop additional ceiling lighting: native block present.");
        var company=state.business(f.id());
        return company==null?List.of():List.of("Optional shop lighting: "+Math.min(company.totalSales,SALES_THRESHOLD)
                +"/"+SALES_THRESHOLD+" gold of this shop's sales; public funds and actual material required.");
    }
}
