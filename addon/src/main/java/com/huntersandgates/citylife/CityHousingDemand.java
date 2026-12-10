package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;

/** Each enrolled city's reserved home uses existing household savings and identities.
 * This owner requests work from CityDevelopment and uses original travel; it
 * never manufactures residents, construction materials, routes or arrivals. */
public final class CityHousingDemand {
    // Only brains temporarily claimed by this unfinished move. No durable
    // identity, trip, home or arrival is stored outside the original owners.
    private static final java.util.Map<Villager,net.minecraft.world.entity.ai.Brain<?>> MOVE_BRAINS=new java.util.WeakHashMap<>();
    private CityHousingDemand(){}
    static void advance(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility target,long cycle){
        if(state.reconstructionCommit||!level.getServer().isSameThread()||!MunicipalPowerService.bound(state,plan)
                ||!target.municipalHousingLot()||!state.commissionedDevelopment(target.countryId(),target.cityId()))return;
        long before=state.changes();
        if(state.housing(target.id())==null&&CityDevelopment.registrationAvailable(state,target.id(),true)){
            // One original apartment exists in the admitted cohort. Bound
            // malformed/unusual larger owner sets without a demand timer.
            for(var family:state.households.values().stream().filter(h->{var home=state.property(h.home());return home!=null
                    &&home.country==target.countryId()&&home.city==target.cityId()&&home.kind.equals("APARTMENT");})
                    .sorted(Comparator.comparing(Household::id)).limit(32).toList()){
                long available=family.members().stream().map(state::civilian).filter(java.util.Objects::nonNull)
                        .mapToLong(c->Math.max(0,c.gold-100)).sum();
                if(available<CityLifeState.price("HOUSE")||!InfrastructureServer.isReady(level,family.home()))continue;
                // All applicants share this lot. If it cannot open now,
                // leave every original wallet intact and retry normally.
                if(!CityDevelopment.housingOpeningReady(level,state,plan,target))break;
                if(state.reserveHousing(family,target.id(),target.countryId(),target.cityId(),cycle,
                        plan.growthReservation(target.id()).map(InfrastructurePlan.GrowthReservation::fingerprint).orElse(null)))break;
            }
        }
        var demand=state.housing(target.id());
        if(demand!=null&&demand.purchased&&!demand.occupied&&demand.facility.equals(target.id())
                &&InfrastructureServer.isReady(level,target.id())&&state.housingApplicantIntact(demand)
                &&MunicipalPowerService.allowsOrdinaryRetail(level,state,plan,target.id())
                &&MunicipalWaterService.allowsOrdinaryRetail(level,state,plan,target.id())){
            var steps=DevelopmentBlueprint.steps(target);
            if(InfrastructureGeneration.developmentClear(level,target,steps,steps.size())){
                var witnessed=new HashSet<java.util.UUID>();
                for(var id:demand.members){
                    var member=state.civilian(id);var entity=level.getEntity(id);
                    if(member!=null&&member.health>0&&member.trip==null&&member.destination.isEmpty()&&member.location.equals(target.id())
                            &&entity instanceof Villager body&&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&body.onGround()
                            &&target.usableBounds().contains(body.position()))witnessed.add(id);
                }
                if(state.completeHousingOccupancy(target.id(),cycle,witnessed))
                    for(var id:demand.members)if(level.getEntity(id) instanceof Villager body)
                        releaseWalk(level,state,state.civilian(id),body);
            }
        }
        if(state.changes()!=before)SocietyServices.changed(level.getServer());
    }
    /** The ordinary civilian loop gives emergency/repair/construction duties
     * precedence. Only this purchased household's unfinished move is claimed. */
    static boolean duty(ServerLevel level,CityLifeState state,Civilian person){
        var demand=state.housingFor(person.id);
        if(state.reconstructionCommit||demand==null||!demand.purchased||demand.occupied||!demand.members.contains(person.id)
                ||person.health<16||person.recoveryUntil>=0||!CityRepairCrew.incidentFree(state,person))return false;
        var plan=InfrastructureServer.planFor(level).orElse(null);var target=plan==null?null:plan.facility(demand.facility).orElse(null);
        var property=state.property(demand.facility);
        if(!MunicipalPowerService.bound(state,plan)||target==null||!target.municipalHousingLot()
                ||property==null||!InfrastructureServer.isReady(level,target.id())||!property.mayEnter(person.id,CityLifeService.cycle(level.getServer()))
                ||!state.housingApplicantIntact(demand))return false;
        if(person.trip!=null)CityLifeService.updateTrip(level.getServer(),state,person);
        if(person.trip==null){
            if(person.location.equals(target.id())&&person.destination.isEmpty())person.routine=Routine.HOME;
            else{person.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,person,target.id());}
        }
        state.changed();return true;
    }
    /** After the original paid trip finishes, its ledger location is not a
     * physical room entry. Give only this original applicant the remaining
     * native walk; the original all-member occupancy predicate stays above. */
    static boolean physicalResponse(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        var demand=state.housingFor(person.id);
        if(state.reconstructionCommit)return demand!=null&&demand.purchased&&!demand.occupied;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var target=plan==null||demand==null?null:plan.facility(demand.facility).orElse(null);
        var property=target==null?null:state.property(target.id());
        if(demand==null||!demand.purchased||demand.occupied
                ||person.health<16||person.recoveryUntil>=0||!CityRepairCrew.incidentFree(state,person)
                ||person.trip!=null||!person.destination.isEmpty()||target==null||!person.location.equals(target.id())
                ||!MunicipalPowerService.bound(state,plan)||!target.municipalHousingLot()
                ||property==null||!property.mayEnter(person.id,CityLifeService.cycle(level.getServer()))
                ||!InfrastructureServer.isReady(level,target.id())||!state.housingApplicantIntact(demand)
                ||!body.isAlive()||body.isRemoved()||body.isPassenger()||level.getEntity(person.id)!=body
                ||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)){
            releaseWalk(level,state,person,body);return false;
        }
        person.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        if(!com.huntersandgates.integration.ManagedWorkforceBrain.managed(body)){
            com.huntersandgates.integration.ManagedWorkforceBrain.configure(level,body);
            MOVE_BRAINS.put(body,body.getBrain());
        }
        if(body.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC))return true;
        if(body.onGround()&&target.usableBounds().contains(body.position())){
            body.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
            body.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH);
            body.getNavigation().stop();return true;
        }
        var cell=CityLifeService.housingActivityPoint(level,target,person.id,body);
        if(cell==null){
            body.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
            body.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH);
            body.getNavigation().stop();return true;
        }
        body.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET,
                new net.minecraft.world.entity.ai.memory.WalkTarget(cell,.65f,0));
        HunterCityTravel.navigateTransit(level,body,cell,.25);
        return true;
    }
    /** Restore ordinary native schedules only for the exact brain this move
     * temporarily claimed. A pre-existing managed worker keeps its owner. */
    private static void releaseWalk(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        var claimed=MOVE_BRAINS.remove(body);
        if(claimed==null||body.getBrain()!=claimed||level.getEntity(body.getUUID())!=body)return;
        var demand=person==null?null:state.housingFor(person.id);
        if(demand!=null&&demand.occupied&&person.home.equals(demand.facility)){
            var origin=InfrastructureServer.facility(level,demand.origin).orElse(null);
            var home=body.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME).orElse(null);
            if(origin!=null&&home!=null&&home.dimension().equals(level.dimension())
                    &&origin.usableBounds().contains(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.pos()))){
                body.releasePoi(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME);
                body.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME);
            }
        }
        body.getNavigation().stop();
        body.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
        body.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH);
        body.refreshBrain(level);
    }
    static List<String> status(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility viewed){
        var plan=InfrastructureServer.planFor(level).orElse(null);if(!MunicipalPowerService.bound(state,plan))return List.of();
        var house=viewed.municipalHousingLot()?viewed:plan.powerFacilities(viewed.site()).stream().filter(InfrastructurePlan.Facility::municipalHousingLot)
                .sorted(Comparator.comparing((InfrastructurePlan.Facility f)->{var h=state.housing(f.id());return h!=null&&h.occupied;})
                    .thenComparing(InfrastructurePlan.Facility::id)).findFirst().orElse(null);
        if(house==null||!viewed.site().equals(house.site()))return List.of();
        var demand=state.housing(house.id());
        if(demand==null)return List.of("Reserved home: requires an eligible household with "+CityLifeState.price("HOUSE")+" gold of available savings.",
                "Deed funds stay with the household until the original lot, municipal labor funds, a nearby access point and spare utility capacity admit construction.");
        if(demand.occupied)return List.of("Home occupied by the original "+demand.members.size()+" household members at "+house.address()+".");
        var rows=new ArrayList<String>();var project=state.development(house.id());
        if(!demand.purchased)rows.add("Household deed reservation: "+demand.heldGold()+" gold held from existing savings.");
        if(project==null)rows.add("Home construction awaits clear loaded land, existing treasury labor funds, a nearby access point and spare utilities.");
        else if(!project.commissioned){
            rows.add("Home construction: "+project.cursor+"/"+project.steps+" material placements; "+project.escrow+" gold of unpaid labor reserved.");
            var steps=DevelopmentBlueprint.steps(house);
            if(!InfrastructureGeneration.developmentClear(level,house,steps,project.cursor,project.repairIndex))rows.add("Home construction held for loaded-site inspection; changed blocks are preserved.");
            rows.add(project.worker==null?"Waiting for an original available workshop engineer.":project.cargoReturn?"Engineer returning retained material to its original supplier.":project.cargoCount>0?"Engineer carries "+project.cargoCount+" × "+project.cargoItem+".":"Engineer collecting actual supplier materials.");
        }else rows.add("Home deed settled. The same household members must travel to and enter the completed house before their saved home changes.");
        if(!state.housingApplicantIntact(demand))rows.add("Household move held: original residents or property permissions changed; existing ownership is preserved.");
        return List.copyOf(rows);
    }
}
