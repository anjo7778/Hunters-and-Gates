package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.ResidentialFixtures;
import com.huntersandgates.citylife.CityLifeState.Civilian;
import com.huntersandgates.citylife.CityLifeState.Household;
import com.huntersandgates.citylife.CityLifeState.Routine;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BedPart;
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
                    &&claimHome(level,body,bed))return true;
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
        if(target==null){body.getNavigation().stop();return;}
        var point=Vec3.atBottomCenterOf(target);
        if(!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,body.position(),point)){
            body.getNavigation().stop();return;
        }
        if(body.distanceToSqr(point)>1&&body.getNavigation().isDone())
            body.getNavigation().moveTo(point.x,point.y,point.z,.65);
    }

    /** Native view retirement must release an occupied bed before its body
     * disappears. No household, inventory, money or saved home is recreated. */
    static void release(Villager body){
        forgetHome(body);
        if(!body.isSleeping())return;
        var bed=body.getSleepingPos().orElseThrow();
        if(body.level() instanceof ServerLevel level&&level.hasChunkAt(bed)&&!loadedAround(level,bed)){
            // Native wake only checks the bed chunk, then probes neighboring
            // dismount cells. Clear loaded vanilla furniture without neighbor
            // shape updates, and let the native wake finish pose/cooldown at
            // the body's actual position after its unsafe search is disabled.
            var state=level.getBlockState(bed);
            if(state.getBlock() instanceof BedBlock){
                int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE;
                level.setBlock(bed,state.setValue(BedBlock.OCCUPIED,false),flags);
                var other=bed.relative(BedBlock.getConnectedDirection(state));
                if(level.hasChunkAt(other)){
                    var partner=level.getBlockState(other);
                    if(partner.is(state.getBlock())&&partner.getValue(BedBlock.FACING)==state.getValue(BedBlock.FACING)
                            &&partner.getValue(BedBlock.PART)!=state.getValue(BedBlock.PART))
                        level.setBlock(other,partner.setValue(BedBlock.OCCUPIED,false),flags);
                }
            }
            body.clearSleepingPos();
        }
        // If the head itself is already unloaded, native wake also skips its
        // occupancy flag; resolving that persisted edge requires its chunk.
        body.stopSleeping();
    }
}
