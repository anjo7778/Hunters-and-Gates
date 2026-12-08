package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Demand-driven regional hand crafting. No new station, worker, stock
 * generator, wage or persistent production owner. Existing public employees
 * must actually attend the original regional locker. */
public final class MunicipalRegionalProduction {
    private MunicipalRegionalProduction(){}

    private static boolean needed(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        if(state==null||state.reconstructionCommit||!level.getServer().isSameThread()
                ||level!=level.getServer().overworld()||!MunicipalPowerService.bound(state,plan))return false;
        var source=plan.repairSupplier().orElse(null);
        if(source==null||!source.municipalWorkshopAssetRepair()||state.publicBalance(source.countryId())<=100
                ||state.parcels.values().stream().anyMatch(p->p.destination.equals(source.id())&&p.status!=ParcelStatus.CLAIMED
                    &&(p.municipalDonation()||p.municipalPublicSupply()))
                ||MunicipalSupplyIntake.donationPlan(level,state,source.id(),new ItemStack(Items.CRAFTING_TABLE))==null)return false;
        int inspected=0;
        for(var job:state.repairs.values()){
            if(++inspected>256)break;
            if(MunicipalRepairProduction.workshopHardwareRequired(level,state,job,source)==Items.CRAFTING_TABLE
                    &&!MunicipalRepairProduction.workshopHardwareAvailable(level,state,job,source))return true;
        }
        return false;
    }
    private static InfrastructurePlan.Facility donor(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Civilian person){
        if(person==null||state.civilian(person.id)!=person||person.job!=Job.CLERK||person.health<16||person.recoveryUntil>=0
                ||person.routine!=Routine.WORKING||person.trip!=null||!person.destination.isEmpty()
                ||!person.location.equals(person.workplace)||!CityRepairCrew.incidentFree(state,person)
                ||CityDevelopment.assigned(state,person)||CityRepairProcurement.carriedJob(state,person)!=null
                ||CityMedicalResponse.reserved(level.getServer(),state,person))return null;
        if(state.housing!=null&&state.housing.purchased&&!state.housing.occupied&&state.housing.members.contains(person.id))return null;
        var f=plan.facility(person.workplace).orElse(null);
        var company=state.business(person.workplace);
        return f!=null&&f.regionalRecoveryDonor()&&plan.municipalFreightOrigin(f)
                &&company!=null&&company.job==Job.CLERK&&company.employees.contains(person.id)?f:null;
    }
    /** Voluntary contribution only: exact final missing quantity on a
     * detached native recipe proof. Modified/excess/unrelated items remain
     * in the player's hand. No purchase or currency is created. */
    public static Outcome contribute(ServerPlayer player,String facility){
        var level=player.serverLevel();var state=CityLifeService.state(level.getServer());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!needed(level,state,plan)||!player.isAlive()||player.isRemoved()||player.isCreative()
                ||player.isSpectator()||!player.isShiftKeyDown()||TrainingService.active(player))
            return CityLifeService.fail("No eligible current regional replacement bench demand.");
        var f=plan.facility(facility).orElse(null);
        if(f==null||!f.regionalRecoveryDonor()||!plan.municipalFreightOrigin(f))
            return CityLifeService.fail("Use an enrolled regional government reserve.");
        var pos=MunicipalRepairSupply.locker(f);
        if(player.distanceToSqr(Vec3.atCenterOf(pos))>8*8||!CityLifeService.mayUse(player,pos,false))
            return CityLifeService.fail("Attend the original public reserve locker.");
        var barrel=MunicipalStorageRecovery.donorStock(level,state,f);
        if(barrel==null)return CityLifeService.fail("The original public stock is unavailable.");
        var held=player.getMainHandItem();
        if(!(held.is(Items.OAK_LOG)||held.is(Items.OAK_PLANKS))||!MunicipalRepairSupply.matches(held,held.getItem())
                ||held.getCount()>held.getMaxStackSize())return CityLifeService.fail("Hold ordinary oak logs or planks.");
        var before=MunicipalRawSupply.snapshot(barrel);
        if(MunicipalRawSupply.count(before,Items.CRAFTING_TABLE)>0
                ||MunicipalRepairProduction.handBenchFirstBatch(level,before)!=null)
            return CityLifeService.fail("Existing stock already supports one replacement.");
        for(int count=1;count<=Math.min(held.getCount(),held.is(Items.OAK_LOG)?1:4);count++){
            var prospective=new ArrayList<>(before);var offered=held.copyWithCount(count);
            if(!MunicipalRawSupply.insert(prospective,offered)
                    ||MunicipalRepairProduction.handBenchFirstBatch(level,prospective)==null)continue;
            var receiving=MunicipalSupplyIntake.receivingSlot(barrel,before,offered);
            if(receiving==null)continue;
            int quantity=count;boolean accepted=false;state.reconstructionCommit=true;
            try{
                try{barrel.setItem(receiving.slot(),receiving.expected().copy());}
                finally{
                    if(ItemStack.matches(barrel.getItem(receiving.slot()),receiving.expected())){
                        held.shrink(quantity);accepted=true;
                        state.changed();SocietyServices.changed(level.getServer());
                    }
                }
            }finally{state.reconstructionCommit=false;}
            return accepted?CityLifeService.ok("Contributed "+quantity+" actual material(s); local staff must craft the replacement.",facility)
                    :CityLifeService.fail("The native reserve did not accept the contribution.");
        }
        return CityLifeService.fail("The offered material cannot finish the current native recipe.");
    }
    /** The existing once-per-second freight pass tries at most one recipe
     * batch. Actual finished reserves are dispatched before this method. */
    static void advance(ServerLevel level,CityLifeState state){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!needed(level,state,plan))return;
        for(var f:plan.regionalRecoveryDonors()){
            var barrel=MunicipalStorageRecovery.donorStock(level,state,f);
            if(barrel==null)continue;
            var before=List.copyOf(MunicipalRawSupply.snapshot(barrel));
            var after=MunicipalRepairProduction.handBenchFirstBatch(level,before);
            if(after==null)continue;
            var company=state.business(f.id());
            if(company==null)continue;
            for(var id:company.employees){
                var person=state.civilian(id);
                if(!f.equals(donor(level,state,plan,person)))continue;
                var body=CityLifeService.transitBody(level,id);
                if(!CityRepairCrew.present(level,body,f,MunicipalRepairSupply.locker(f))
                        ||body.isOnFire()||body.isInWater())continue;
                if(MunicipalStorageRecovery.donorStock(level,state,f)!=barrel
                        ||!MunicipalRawSupply.unchanged(barrel,before))continue;
                state.reconstructionCommit=true;
                try{
                    MunicipalRawSupply.commit(barrel,before,after);
                    state.changed();SocietyServices.changed(level.getServer());
                }finally{state.reconstructionCommit=false;}
                return;
            }
        }
    }
    /** Existing native worksite navigation, no teleport or forced loading. */
    static boolean physicalResponse(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        if(state==null||body==null||!body.isAlive()||body.isRemoved()||body.isPassenger()
                ||level.getEntity(person.id)!=body)return false;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||plan.regionalRecoveryDonors().isEmpty())return false;
        var f=donor(level,state,plan,person);
        if(f==null||!needed(level,state,plan))return false;
        var barrel=MunicipalStorageRecovery.donorStock(level,state,f);
        if(barrel==null||MunicipalRepairProduction.handBenchFirstBatch(level,MunicipalRawSupply.snapshot(barrel))==null)return false;
        return CityRepairCrew.navigate(level,person,body,f,MunicipalRepairSupply.locker(f));
    }
}
