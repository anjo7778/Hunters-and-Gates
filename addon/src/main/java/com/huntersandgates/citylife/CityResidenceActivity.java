package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.ResidentialFixtures;
import com.huntersandgates.citylife.CityLifeState.Civilian;
import com.huntersandgates.citylife.CityLifeState.Household;
import com.huntersandgates.citylife.CityLifeState.Routine;
import com.huntersandgates.society.mixin.CityResidenceChunkAccessor;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Local use of the original household's actual home. Native beds, navigation
 * and containers remain the owners of their physical behavior; the Society
 * household remains the only resident identity and saved home assignment. */
public final class CityResidenceActivity {
    public record Assignment(InfrastructurePlan.Facility facility,ResidentialFixtures.Unit unit,
                             BlockPos bed,List<BlockPos> storage) {
        public Assignment { storage=List.copyOf(storage); }
    }
    /** Native WALK_TARGET has no saved codec. Keep the approach owner and its
     * exact native path together, without a second resident or movement ledger. */
    private static final class ResidenceWalkTarget extends WalkTarget {
        private Path path;
        ResidenceWalkTarget(BlockPos target){super(target,.65F,0);}
    }
    private CityResidenceActivity(){}

    /** A deterministic expectation, never a receipt that the bed exists or
     * that its resident has arrived. Legacy buildings keep their real capacity. */
    public static Optional<Assignment> assignment(ServerLevel level,CityLifeState state,Civilian person){
        if(level.dimension()!=Level.OVERWORLD||state==null||person==null
                ||CityLifeService.state(level.getServer())!=state||state.civilian(person.id())!=person||person.health()<=0)
            return Optional.empty();
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var facility=plan==null?null:plan.facility(person.home()).orElse(null);
        if(facility==null||!plan.fingerprint().equals(state.infrastructureFingerprint())
                ||!InfrastructureServer.isReady(level,facility.id()))return Optional.empty();
        var property=state.property(facility.id());var household=state.households.get(person.household());
        if(property==null||!property.kind().equals(facility.kind().name())||property.country()!=facility.countryId()
                ||property.city()!=facility.cityId()||!property.mayEnter(person.id(),CityLifeService.cycle(level.getServer()))
                ||household==null||!household.home().equals(facility.id())||!household.members().contains(person.id()))
            return Optional.empty();
        var units=ResidentialFixtures.units(facility);
        var unit=unit(state,facility,household,units);
        int member=household.members().indexOf(person.id());
        if(unit==null||member>=unit.beds().size())return Optional.empty();
        return Optional.of(new Assignment(facility,unit,unit.beds().get(member),unit.storage()));
    }

    private static ResidentialFixtures.Unit unit(CityLifeState state,InfrastructurePlan.Facility facility,
                                                  Household household,List<ResidentialFixtures.Unit> units){
        // Existing generated household IDs already encode their unit. Moving
        // another family out must not reshuffle those remaining residents.
        for(var unit:units)if(CityLifeState.identity("household:"+facility.id()+":"+unit.index()).equals(household.id()))return unit;
        var original=units.stream().map(u->CityLifeState.identity("household:"+facility.id()+":"+u.index())).toList();
        var newcomers=state.households.values().stream().filter(h->h.home().equals(facility.id())&&!original.contains(h.id()))
                .sorted(Comparator.comparing(Household::id)).limit(units.size()+1L).toList();
        int index=newcomers.indexOf(household);
        if(index<0)return null;
        var free=units.stream().filter(u->{
            var existing=state.households.get(CityLifeState.identity("household:"+facility.id()+":"+u.index()));
            return existing==null||!existing.home().equals(facility.id());
        }).toList();
        return index<free.size()?free.get(index):null;
    }

    private static boolean settled(Civilian person){
        return person!=null&&person.routine()==Routine.HOME&&person.trip()==null&&person.destination().isEmpty()
                &&person.location().equals(person.home())&&person.recoveryUntil<0;
    }

    /** The ordinary view publisher may choose a supported position in this
     * resident's own unit. An existing body always walks there normally. */
    static BlockPos destination(ServerLevel level,CityLifeState state,Civilian person,Entity body){
        if(!settled(person)||body!=null&&!person.id().equals(body.getUUID()))return null;
        var home=assignment(level,state,person).orElse(null);
        return home==null?null:standing(level,home,body);
    }

    private static boolean canonical(ServerLevel level,Civilian person,Villager body){
        return person!=null&&person.id().equals(body.getUUID())&&body.level()==level
                &&level.getEntity(body.getUUID())==body&&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG);
    }

    private static Assignment activeHome(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        if(!canonical(level,person,body)||!settled(person)||!body.isAlive()||body.isRemoved()||body.isPassenger()
                ||body.getTarget()!=null||body.getBrain().hasMemoryValue(MemoryModuleType.HURT_BY)
                ||body.getBrain().hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE))return null;
        return assignment(level,state,person).orElse(null);
    }

    /** Final native startSleeping admission. Vanilla AcquirePoi can publish HOME
     * between the ordinary view ticks; that memory cannot authorize a different
     * household bed or bypass the same physical arrival checks used below. */
    public static boolean maySleep(Villager body,BlockPos bed){
        if(body.level() instanceof ServerLevel level){
            var state=CityLifeService.state(level.getServer());
            var person=state==null?null:state.civilian(body.getUUID());
            var home=activeHome(level,state,person,body);
            if(home!=null&&home.bed().equals(bed)&&readyToSleep(level,home,body,standing(level,home,body))
                    &&claimHome(level,body,bed)){
                releaseWalk(body);return true;
            }
        }
        forgetHome(body);
        return false;
    }

    /** HOME always represents a real native POI ticket, including when vanilla
     * discovery acquired the assigned bed before our physical arrival check. */
    private static boolean claimHome(ServerLevel level,Villager body,BlockPos bed){
        var home=GlobalPos.of(level.dimension(),bed);var poi=level.getPoiManager();
        if(body.getBrain().getMemory(MemoryModuleType.HOME).filter(home::equals).isPresent()
                &&poi.existsAtPosition(PoiTypes.HOME,bed)&&poi.getFreeTickets(bed)==0)return true;
        forgetHome(body);
        if(poi.take(type->type.is(PoiTypes.HOME),(type,pos)->pos.equals(bed),bed,1).isEmpty())return false;
        body.getBrain().setMemory(MemoryModuleType.HOME,home);
        return true;
    }

    private static void forgetHome(Villager body){
        // Native release may read its saved POI section, but does not request
        // terrain chunks. Erasing first would lose the only native claim key.
        body.releasePoi(MemoryModuleType.HOME);
        body.getBrain().eraseMemory(MemoryModuleType.HOME);
    }

    private static boolean readyToSleep(ServerLevel level,Assignment home,Villager body,BlockPos target){
        return !body.isSleeping()&&Math.floorMod(level.getDayTime(),24_000L)>=12_000&&realBed(level,home)
                &&!level.getBlockState(home.bed()).getValue(BedBlock.OCCUPIED)
                &&target!=null&&body.onGround()&&Math.abs(body.getY()-home.bed().getY())<.5
                &&body.distanceToSqr(Vec3.atBottomCenterOf(target))<=1
                &&body.distanceToSqr(Vec3.atBottomCenterOf(home.bed()))<=2.25&&visibleBed(level,body,home.bed());
    }

    /** Called for the canonical loaded civilian body, including on ordinary
     * entity ticks so injury, departures and revoked access release the bed. */
    static boolean tick(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        if(!canonical(level,person,body))return false;
        var home=activeHome(level,state,person,body);
        if(home==null){
            if(approachPurchasedHome(level,state,person,body))return true;
            release(body);return false;
        }
        long dayTime=Math.floorMod(level.getDayTime(),24_000L);
        boolean rest=dayTime>=12_000&&realBed(level,home);
        if(body.isSleeping()){
            if(rest&&body.getSleepingPos().filter(home.bed()::equals).isPresent())return true;
            release(body);
        }
        var target=standing(level,home,body);
        if(readyToSleep(level,home,body,target)){
            // The native entry guard repeats the physical check and acquires
            // the exact native HOME ticket before any pose or position change.
            body.getNavigation().stop();body.startSleeping(home.bed());
        }else{
            forgetHome(body);
            walk(level,body,target);
        }
        return true;
    }

    /** A paid arrival ends at the entrance. Until the entire family is inside,
     * home() must still be the old apartment, so neither its bed assignment
     * nor an arbitrary activity point owns this short walk. Occupancy remains
     * exclusively the live all-member observation in CityHousingDemand. */
    private static boolean approachPurchasedHome(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        var demand=state.housing;
        if(demand==null||!demand.purchased||demand.occupied||state.reconstructionCommit
                ||!demand.members.contains(person.id())||!demand.facility.equals(person.location())
                ||person.routine()!=Routine.HOME||person.trip()!=null||!person.destination().isEmpty()
                ||person.health()<16||person.recoveryUntil>=0||!body.isAlive()||body.isRemoved()
                ||body.isPassenger()||body.isSleeping()||body.getTarget()!=null
                ||body.getBrain().hasMemoryValue(MemoryModuleType.HURT_BY)
                ||body.getBrain().hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE)
                ||!CityRepairCrew.incidentFree(state,person)||!state.housingApplicantIntact())return false;
        var deed=state.property(demand.facility);
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var house=plan==null?null:plan.facility(demand.facility).orElse(null);
        if(deed==null||deed.version()!=demand.deedVersion||!deed.mayEnter(person.id(),CityLifeService.cycle(level.getServer()))
                ||house==null||!house.municipalHousingLot()||!MunicipalPowerService.bound(state,plan)
                ||!InfrastructureServer.isReady(level,house.id()))return false;
        // Distinct supported floor targets so the first arrival clears the door.
        int side=demand.members.indexOf(person.id())%2==0?1:-1;
        for(int depth=3;depth<=5;depth++){
            var center=house.entrance().relative(house.facing().getOpposite(),depth);
            for(int offset:new int[]{side,0,-side}){
                var target=center.relative(house.facing().getClockWise(),offset);
                if(!house.usableBounds().contains(Vec3.atBottomCenterOf(target))
                        ||!loadedAround(level,target)||!CityLifeService.safeSpawn(level,target,body))continue;
                forgetHome(body);
                walk(level,body,target);
                return true;
            }
        }
        return false;
    }

    private static boolean realBed(ServerLevel level,Assignment home){
        var head=home.bed();
        if(!level.hasChunkAt(head)||!loadedAround(level,head))return false;
        var expected=ModernFacilityTemplates.block(home.facility(),head.getX(),head.getY(),head.getZ());
        if(expected==null||!(expected.getBlock() instanceof BedBlock)||expected.getValue(BedBlock.PART)!=BedPart.HEAD)return false;
        var facing=expected.getValue(BedBlock.FACING);var foot=head.relative(facing.getOpposite());
        if(!level.hasChunkAt(foot)||!level.hasChunkAt(head.above())||!level.hasChunkAt(foot.above()))return false;
        var actual=level.getBlockState(head);var other=level.getBlockState(foot);
        return actual.is(expected.getBlock())&&actual.getValue(BedBlock.PART)==BedPart.HEAD&&actual.getValue(BedBlock.FACING)==facing
                &&other.is(expected.getBlock())&&other.getValue(BedBlock.PART)==BedPart.FOOT&&other.getValue(BedBlock.FACING)==facing
                &&level.getBlockState(head.above()).getCollisionShape(level,head.above()).isEmpty()
                &&level.getBlockState(foot.above()).getCollisionShape(level,foot.above()).isEmpty();
    }

    // Include the collision margin around native wake's two-block search.
    // Checking residency must never make a boundary bed load its neighbors.
    private static boolean loadedAround(ServerLevel level,BlockPos bed){
        for(int x=-3;x<=3;x+=3)for(int z=-3;z<=3;z+=3)
            if(!level.hasChunkAt(bed.offset(x,0,z)))return false;
        return true;
    }

    private static boolean visibleBed(ServerLevel level,Villager body,BlockPos bed){
        var hit=level.clip(new ClipContext(body.getEyePosition(),Vec3.atCenterOf(bed),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(bed);
    }

    private static BlockPos standing(ServerLevel level,Assignment home,Entity body){
        var bed=home.bed();
        // Side access reaches the head without stepping through the other
        // sleeper or walking on native furniture. Keep it within this unit.
        for(var facing:List.of(Direction.EAST,Direction.WEST,Direction.SOUTH,Direction.NORTH)){
            var pos=bed.relative(facing);
            if(home.unit().room().bounds().contains(Vec3.atBottomCenterOf(pos))&&CityLifeService.safeSpawn(level,pos,body))return pos;
        }
        return null;
    }

    private static void walk(ServerLevel level,Villager body,BlockPos target){
        if(target==null){releaseWalk(body);body.getNavigation().stop();return;}
        var point=Vec3.atBottomCenterOf(target);
        if(!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,body.position(),point)){
            releaseWalk(body);body.getNavigation().stop();return;
        }
        var brain=body.getBrain();var navigation=body.getNavigation();
        var previous=brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
        var intent=previous instanceof ResidenceWalkTarget owned&&owned.getTarget().currentBlockPosition().equals(target)
                ?owned:new ResidenceWalkTarget(target);
        if(intent!=previous){
            brain.setMemory(MemoryModuleType.WALK_TARGET,intent);
            brain.eraseMemory(MemoryModuleType.PATH);
            navigation.stop();
        }
        double distance=body.distanceToSqr(point);
        if(distance>1){
            var path=navigation.getPath();
            if(navigation.isDone()||!target.equals(path.getTarget())){
                // A native Rest goal may own an unfinished partial path to a
                // wall/roof. The cached navigation target can still name our
                // bedside, and the native sink ignores target changes <=2
                // blocks. Invalidate the actual path before native replanning.
                navigation.stop();brain.eraseMemory(MemoryModuleType.PATH);
                navigation.moveTo(point.x,point.y,point.z,.65);
            }
            intent.path=navigation.getPath();
        }else if(distance>.01){
            // Native path waypoint tolerance can finish with the body still
            // overlapping the bed edge, supported at bed-top height. Keep the
            // strict floor/arrival sleep check; native movement and collision
            // finish the small approach to the supported bedside center.
            navigation.stop();brain.eraseMemory(MemoryModuleType.PATH);intent.path=null;
            body.getMoveControl().setWantedPosition(point.x,point.y,point.z,.65);
        }
    }

    private static void releaseWalk(Villager body){
        var brain=body.getBrain();
        if(!(brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null) instanceof ResidenceWalkTarget intent))return;
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        // Another duty may already have replaced either the whole request or
        // just native navigation. Retire only this request's recorded path;
        // the native sink remains responsible for its own later behavior stop.
        if(intent.path!=null){
            if(body.getNavigation().getPath()==intent.path)body.getNavigation().stop();
            if(brain.getMemory(MemoryModuleType.PATH).orElse(null)==intent.path)brain.eraseMemory(MemoryModuleType.PATH);
        }
    }

    /** Native view retirement must release an occupied bed before its body
     * disappears. No household, inventory, money or saved home is recreated. */
    static void release(Villager body){
        releaseWalk(body);
        forgetHome(body);
        if(!body.isSleeping())return;
        var bed=body.getSleepingPos().orElseThrow();
        if(body.level() instanceof ServerLevel level&&(!level.hasChunkAt(bed)||!loadedAround(level,bed))){
            // Native wake only checks the bed chunk, then probes neighboring
            // dismount cells. Ticket demotion also makes hasChunkAt false
            // before the native leave callback, while the original FULL chunk
            // still belongs to its holder and awaits its ordinary save.
            var chunk=residentChunk(level,body,bed);
            var state=chunk==null?null:chunk.getBlockState(bed);
            if(state!=null&&state.getBlock() instanceof BedBlock&&state.getValue(BedBlock.PART)==BedPart.HEAD){
                clearOccupied(level,chunk,bed);
                var other=bed.relative(BedBlock.getConnectedDirection(state));
                var otherChunk=residentChunk(level,body,other);
                if(otherChunk!=null){
                    var partner=otherChunk.getBlockState(other);
                    if(partner.is(state.getBlock())&&partner.getValue(BedBlock.FACING)==state.getValue(BedBlock.FACING)
                            &&partner.getValue(BedBlock.PART)!=state.getValue(BedBlock.PART))
                        clearOccupied(level,otherChunk,other);
                }
            }
            // Disable the unsafe dismount search. Native wake still restores
            // pose and cooldown at the body's actual position without a move
            // into a guessed or unavailable neighboring cell.
            body.clearSleepingPos();
        }
        body.stopSleeping();
    }

    /** Read only the original holder's completed FULL value. This is needed
     * during its synchronous visibility-loss callback, before native saving;
     * it neither creates a holder nor requests a future, ticket or terrain. */
    private static LevelChunk residentChunk(ServerLevel level,Villager body,BlockPos position){
        if(level.getEntity(body.getUUID())!=body||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))return null;
        var holder=((CityResidenceChunkAccessor)(Object)level.getChunkSource().chunkMap)
                .hg$residenceChunk(ChunkPos.asLong(position));
        var chunk=holder==null?null:holder.getChunkIfPresentUnchecked(ChunkStatus.FULL);
        return chunk instanceof LevelChunk loaded&&loaded.getLevel()==level?loaded:null;
    }

    private static void clearOccupied(ServerLevel level,LevelChunk chunk,BlockPos position){
        var state=chunk.getBlockState(position);
        if(!state.getValue(BedBlock.OCCUPIED))return;
        var released=state.setValue(BedBlock.OCCUPIED,false);
        if(level.hasChunkAt(position))level.setBlock(position,released,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        else{
            // The native holder still owns this exact retiring chunk. Its
            // setter marks the changed state for the pending native save.
            // Identical bed type/shape needs no neighbor or POI type update.
            chunk.setBlockState(position,released,false);
        }
    }
}
