package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;

/** A single fresh reserved home uses existing household savings and identities.
 * This owner requests work from CityDevelopment and uses original travel; it
 * never manufactures residents, construction materials, routes or arrivals. */
public final class CityHousingDemand {
    private CityHousingDemand(){}
    /** A settled mover must not be steered back to the old apartment by a
     * stale native HOME. Before occupancy the existing deed guards apply;
     * after occupancy the exact migrated household and former access are checked.
     * Saved home and property migration remain completeHousingOccupancy's. */
    static void beforeNativeTick(Entity entity){
        if(!(entity instanceof Villager body)||!(body.level() instanceof ServerLevel level))return;
        var brain=body.getBrain();var home=brain.getMemory(MemoryModuleType.HOME).orElse(null);
        if(!formerHomeOfArrivedMover(level,body,home))return;
        var walk=brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
        boolean sameHomeTarget=walk!=null&&walk.getTarget() instanceof BlockPosTracker
                &&walk.getTarget().currentBlockPosition().equals(home.pos());
        body.releasePoi(MemoryModuleType.HOME);
        if(brain.getMemory(MemoryModuleType.HOME).filter(home::equals).isPresent())
            brain.eraseMemory(MemoryModuleType.HOME);
        if(sameHomeTarget&&brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null)==walk)
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        // MoveToTargetSink observes the absent target and stops its own native
        // path. No other target, activity, navigation or body position is set.
    }
    /** AcquirePoi may run later in the same native tick. Keep actual native
     * sleep admission from aligning the settled mover with its former bed. */
    public static boolean mayStartNativeSleep(ServerLevel level,LivingEntity entity){
        if(!(entity instanceof Villager body))return true;
        return !formerHomeOfArrivedMover(level,body,body.getBrain().getMemory(MemoryModuleType.HOME).orElse(null));
    }
    private static boolean formerHomeOfArrivedMover(ServerLevel level,Villager body,GlobalPos home){
        if(home==null||!home.dimension().equals(level.dimension())||!level.getServer().isSameThread()
                ||body.level()!=level||!body.isAlive()||body.isRemoved()||body.isPassenger()||body.isSleeping()||body.isNoAi()
                ||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                ||level.getEntity(body.getUUID())!=body||!level.hasChunkAt(home.pos()))return false;
        var state=CityLifeService.state(level.getServer());var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||state.reconstructionCommit)return false;
        var demand=state.housingFor(body.getUUID());var person=state.civilian(body.getUUID());
        if(demand==null||!demand.purchased||person==null||!demand.members.contains(person.id)
                ||!demand.household.equals(person.household)
                ||!(demand.occupied?demand.facility:demand.origin).equals(person.home)
                ||!demand.facility.equals(person.location)||person.trip!=null||!person.destination.isEmpty()
                ||person.health<16||person.recoveryUntil>=0
                ||person.routine!=Routine.HOME&&person.routine!=Routine.COMMUTING
                ||(!demand.occupied&&!state.housingApplicantIntact(demand))||!CityRepairCrew.incidentFree(state,person)
                ||CityDevelopment.assigned(state,person)||CityRepairProcurement.carriedJob(state,person)!=null
                ||state.repairs.values().stream().anyMatch(job->person.id.equals(job.repairWorker)))return false;
        if(demand.occupied){
            var family=state.households.get(demand.household);var former=state.property(demand.origin);
            // A completed migration releases the old guest permissions. Do not
            // take a native HOME ticket away if the former residence permits
            // this member again, or if the saved household has since changed.
            if(family==null||!family.home().equals(demand.facility)||!family.members().equals(demand.members)
                    ||former==null||!former.kind.equals("APARTMENT")
                    ||former.mayEnter(person.id,CityLifeService.cycle(level.getServer())))return false;
        }
        var transport=com.huntersandgates.transport.service.TransportService.state(level.getServer());
        if(transport!=null&&transport.activeMedicalCrew(person.id)!=null)return false;
        var project=state.development(demand.facility);var target=plan.facility(demand.facility).orElse(null);
        var origin=plan.facility(demand.origin).orElse(null);var property=state.property(demand.facility);
        if(project==null||!project.commissioned||!project.facility.equals(demand.facility)
                ||target==null||!target.municipalHousingLot()||!InfrastructureServer.isReady(level,target.id())
                ||origin==null||origin.kind()!=FacilityKind.APARTMENT
                ||!origin.usableBounds().contains(home.pos().getX()+.5,home.pos().getY(),home.pos().getZ()+.5)
                ||property==null||property.version!=demand.deedVersion
                ||!property.owner.equals(new Owner(OwnerKind.CIVILIAN,demand.members.getFirst()))
                ||property.renter!=null||!property.guests.containsAll(demand.members)
                ||!property.mayEnter(person.id,CityLifeService.cycle(level.getServer())))return false;
        return true;
    }
    static void advance(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility target,long cycle){
        if(state.reconstructionCommit||!level.getServer().isSameThread()||!MunicipalPowerService.bound(state,plan)
                ||!target.municipalHousingLot()||state.districtShop(target.id())==null||!state.districtShop(target.id()).commissioned)return;
        long before=state.changes();
        if(state.housingFor(target.id())==null){
            // One original apartment exists in the admitted cohort. Bound
            // malformed/unusual larger owner sets without a demand timer.
            for(var family:state.households.values().stream().filter(h->{var home=state.property(h.home());return home!=null
                    &&home.country==target.countryId()&&home.city==target.cityId()&&home.kind.equals("APARTMENT");})
                    .sorted(Comparator.comparing(Household::id)).limit(32).toList()){
                long available=family.members().stream().map(state::civilian).filter(java.util.Objects::nonNull)
                        .mapToLong(c->Math.max(0,c.gold-100)).sum();
                if(available<CityLifeState.price("HOUSE")||!InfrastructureServer.isReady(level,family.home()))continue;
                if(state.reserveHousing(family,target.id(),target.countryId(),target.cityId(),cycle))break;
            }
        }
        var demand=state.housingFor(target.id());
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
                state.completeHousingOccupancy(demand,cycle,witnessed);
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
    static List<String> status(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility viewed){
        var plan=InfrastructureServer.planFor(level).orElse(null);if(!MunicipalPowerService.bound(state,plan))return List.of();
        var house=plan.powerFacilities(viewed.site()).stream().filter(InfrastructurePlan.Facility::municipalHousingLot).findFirst().orElse(null);
        if(house==null||!viewed.site().equals(house.site()))return List.of();
        var demand=state.housingFor(house.id());
        if(demand==null)return List.of("Reserved home: waiting for an existing household to fund the "+CityLifeState.price("HOUSE")+"-gold deed from its savings.");
        if(demand.occupied)return List.of("Home occupied by the original "+demand.members.size()+" household members at "+house.address()+".");
        var rows=new ArrayList<String>();var project=state.development(house.id());
        if(!demand.purchased)rows.add("Household deed reservation: "+demand.heldGold()+" gold held from existing savings.");
        if(project==null)rows.add("Home construction awaits clear loaded land, existing treasury labor funds, a reachable stop and spare utilities.");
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
