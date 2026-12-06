package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.ui.CityTerminalAccess;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.Path;
import com.huntersandgates.transport.roads.RoadFurnitureServer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Local activity destinations and employee interaction; no new worker, shop,
 * transaction, trip, clock, or persisted state. */
public final class CityCounterActivity {
    private static final int[][] STAFF={{-1,0},{-2,0},{-2,-1},{-2,1}};
    private static final int[][] CUSTOMER={{1,0},{2,0},{1,-1},{1,1},{2,1}};
    private enum Role { NONE, STAFF, CUSTOMER }
    // Transient pacing only; the existing society scheduler and native navigator remain owners.
    private static final Map<Villager,Integer> LAST_PATH_ATTEMPT=new WeakHashMap<>();
    private CityCounterActivity(){}

    private static boolean retail(FacilityKind kind){
        return kind==FacilityKind.SHOP||kind==FacilityKind.SUPERMARKET||kind==FacilityKind.RESTAURANT;
    }
    private static Role role(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility,Civilian person){
        if(state==null||person==null||state.civilian(person.id())!=person||person.health()<=0
                ||person.trip()!=null||!person.destination().isEmpty()||!person.location().equals(facility.id())
                ||!InfrastructureServer.isReady(level,facility.id()))return Role.NONE;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||!plan.fingerprint().equals(state.infrastructureFingerprint())
                ||plan.facility(facility.id()).filter(facility::equals).isEmpty())return Role.NONE;
        var property=state.property(facility.id());
        var business=state.business(facility.id());
        if(property==null||business==null||!property.kind().equals(facility.kind().name())
                ||property.country()!=facility.countryId()||property.city()!=facility.cityId()
                ||!property.mayEnter(person.id(),CityLifeService.cycle(level.getServer())))return Role.NONE;
        if(person.routine()==Routine.WORKING&&person.workplace().equals(facility.id())
                &&business.employees.contains(person.id()))return Role.STAFF;
        return person.routine()==Routine.SHOPPING&&retail(facility.kind())?Role.CUSTOMER:Role.NONE;
    }
    private static BlockPos counter(ServerLevel level,InfrastructurePlan.Facility facility){
        var pos=CityTerminalAccess.interiorPosition(facility).orElse(null);
        return pos!=null&&level.hasChunkAt(pos)&&level.getBlockState(pos).is(Blocks.LECTERN)?pos:null;
    }
    /** Only the existing local walking scheduler calls this. A blocked or unloaded
     * counter returns no target, rather than forcing chunks, teleporting or admitting a service. */
    static BlockPos destination(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility,Civilian person,Entity body){
        Role role=role(level,state,facility,person);
        if(role==Role.NONE)return null;
        BlockPos counter=counter(level,facility);if(counter==null)return null;
        for(BlockPos pos:candidates(counter,role==Role.STAFF,person.id().hashCode())){
            if(facility.usableBounds().contains(Vec3.atBottomCenterOf(pos))&&CityLifeService.safeSpawn(level,pos,body))return pos;
        }
        return null;
    }

    static List<BlockPos> candidates(BlockPos counter,boolean staff,int seed){
        int[][] choices=staff?STAFF:CUSTOMER;
        int start=Math.floorMod(seed,choices.length);
        List<BlockPos> result=new ArrayList<>(choices.length);
        for(int i=0;i<choices.length;i++){
            int[] offset=choices[(start+i)%choices.length];
            result.add(counter.offset(offset[0],0,offset[1]));
        }
        return List.copyOf(result);
    }

    /**
     * A safe standing cell is not proof that a villager can reach it.
     * Preserve any existing native task, try only bounded local candidates and
     * admit an exact complete path through already loaded terrain.
     * True means the valid local counter task is handled (possibly waiting).
     */
    static boolean navigate(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility,Civilian person,Villager body){
        Role role=role(level,state,facility,person);
        if(role==Role.NONE)return false;
        BlockPos counter=counter(level,facility);if(counter==null)return false;
        if(body.level()!=level||!body.getUUID().equals(person.id())
                ||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                ||body.isRemoved()||!body.isAlive()||body.isPassenger()
                ||!groundFloorApproach(facility,body.blockPosition())
                ||!level.hasChunkAt(body.blockPosition()))return false;
        // A valid local task must not fall through to generic navigation during
        // a native emergency, an existing passenger task, or disabled AI.
        if(body.isNoAi()||body.getLastHurtByMob()!=null||body.hurtTime>0)return true;
        boolean inside=insideGroundShell(facility,body.blockPosition());
        List<BlockPos> targets=candidates(counter,role==Role.STAFF,person.id().hashCode()).stream()
                .filter(pos->facility.usableBounds().contains(Vec3.atBottomCenterOf(pos))
                        &&CityLifeService.safeSpawn(level,pos,body)).toList();
        // Do not move a settled worker merely because another valid cell sorts first.
        for(BlockPos goal:targets){
            if(body.distanceToSqr(Vec3.atBottomCenterOf(goal))<=1&&body.onGround())return true;
        }
        if(targets.isEmpty())return true;
        var navigation=body.getNavigation();
        if(!navigation.isDone()||!body.onGround())return true;
        Integer previous=LAST_PATH_ATTEMPT.get(body);
        if(previous!=null&&body.tickCount>=previous&&body.tickCount-previous<20)return true;
        LAST_PATH_ATTEMPT.put(body,body.tickCount);
        for(BlockPos goal:targets){
            if(!RoadFurnitureServer.mayCross(level,body.position(),Vec3.atBottomCenterOf(goal)))continue;
            // createPath may reuse its previous path even for a new request.
            // This is reached only after the previous native task is already done.
            navigation.stop();
            Path path=navigation.createPath(goal,0);
            if(!localRoute(path,goal,facility,inside,level::hasChunkAt,
                    pos->openEntranceDoor(level,facility,pos)))continue;
            if(navigation.moveTo(path,.65))return true;
        }
        return true;
    }

    /** Ground-floor local work is confined to the reserved facility and the
     * original four-block passenger-arrival approach. No new road graph. */
    static boolean groundFloorApproach(InfrastructurePlan.Facility facility,BlockPos pos){
        if(pos.getY()!=facility.groundY()+1)return false;
        if(facility.footprint().contains(pos.getX(),pos.getZ()))return true;
        BlockPos entrance=facility.entrance();
        long dx=(long)pos.getX()-entrance.getX(),dz=(long)pos.getZ()-entrance.getZ();
        return Math.abs(dx)<=4&&Math.abs(dz)<=4&&dx*dx+dz*dz<=16;
    }
    static boolean insideGroundShell(InfrastructurePlan.Facility facility,BlockPos pos){
        var f=facility.footprint();
        return pos.getY()==facility.groundY()+1
                &&pos.getX()>=f.minX()+3&&pos.getX()<=f.maxX()-3
                &&pos.getZ()>=f.minZ()+3&&pos.getZ()<=f.maxZ()-3;
    }
    static boolean entranceCell(InfrastructurePlan.Facility facility,BlockPos pos){
        BlockPos middle=facility.entrance().relative(facility.facing().getOpposite(),2);
        var across=facility.facing().getClockWise();
        return pos.equals(middle)||pos.equals(middle.relative(across))||pos.equals(middle.relative(across.getOpposite()));
    }
    private static boolean openEntranceDoor(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos pos){
        if(!entranceCell(facility,pos)||!level.hasChunkAt(pos)||!level.hasChunkAt(pos.above()))return false;
        var lower=level.getBlockState(pos);var upper=level.getBlockState(pos.above());
        return lower.is(Blocks.IRON_DOOR)&&upper.is(Blocks.IRON_DOOR)
                &&lower.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER
                &&upper.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER
                &&lower.getValue(DoorBlock.FACING)==facility.facing()
                &&upper.getValue(DoorBlock.FACING)==facility.facing()
                &&lower.getValue(DoorBlock.OPEN)&&upper.getValue(DoorBlock.OPEN);
    }
    /** Native path only: a sidewalk arrival must cross the actual original open
     * doorway before the interior. An already-inside route stays inside.
     * Wrong-floor shortcuts, wall breaks and leaving the reserved property do
     * not grant counter admission. This changes neither blocks nor AI. */
    static boolean localRoute(Path path,BlockPos goal,InfrastructurePlan.Facility facility,boolean startsInside,
                              Predicate<BlockPos> loaded,Predicate<BlockPos> openDoor){
        if(!insideGroundShell(facility,goal)||!exactPath(path,goal,loaded))return false;
        boolean entered=startsInside,seenDoor=false;
        for(int i=0;i<path.getNodeCount();i++){
            var node=path.getNode(i);var pos=new BlockPos(node.x,node.y,node.z);
            if(!groundFloorApproach(facility,pos))return false;
            if(insideGroundShell(facility,pos)){
                if(!entered&&!seenDoor)return false;
                entered=true;
            }else{
                if(entered)return false;
                if(entranceCell(facility,pos)&&openDoor.test(pos))seenDoor=true;
                // After crossing a real doorway, do not admit a path that goes
                // back outside and later enters through a different opening.
                else if(seenDoor&&!entranceCell(facility,pos))return false;
            }
        }
        return entered;
    }

    static boolean exactPath(Path path,BlockPos goal,Predicate<BlockPos> loaded){
        if(path==null||!path.canReach()||path.getEndNode()==null||!goal.equals(path.getTarget())
                ||path.getEndNode().x!=goal.getX()||path.getEndNode().y!=goal.getY()||path.getEndNode().z!=goal.getZ()
                ||path.getNodeCount()==0||path.getNodeCount()>128)return false;
        for(int i=0;i<path.getNodeCount();i++){
            var node=path.getNode(i);
            if(!loaded.test(new BlockPos(node.x,node.y,node.z)))return false;
        }
        return true;
    }
    /** A real present employee may open its own original facility's service menu.
     * A name, vanilla profession, copied tag, remote assignment or saved location
     * alone does not establish this physical interaction. */
    public static Optional<String> staffAtCounter(ServerPlayer player,Entity target){
        if(!ModList.get().isLoaded("hunter_society")||!(target instanceof Villager worker)
                ||!player.isAlive()||player.isRemoved()||player.isSpectator()
                ||!worker.isAlive()||worker.isRemoved()||worker.isPassenger()
                ||worker.level()!=player.serverLevel()||player.distanceToSqr(worker)>6*6
                ||!worker.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))return Optional.empty();
        var level=player.serverLevel();
        if(level.getEntity(worker.getUUID())!=worker||!level.hasChunkAt(worker.blockPosition()))return Optional.empty();
        var state=CityLifeService.state(player.server);
        var person=state==null?null:state.civilian(worker.getUUID());
        if(person==null)return Optional.empty();
        var facility=InfrastructureServer.facility(level,person.location()).orElse(null);
        if(facility==null||role(level,state,facility,person)!=Role.STAFF
                ||!facility.usableBounds().contains(worker.position()))return Optional.empty();
        BlockPos counter=counter(level,facility);
        if(counter==null||!CityTerminalAccess.permittedInterior(player,facility.id(),counter))return Optional.empty();
        boolean present=false;
        for(int[] offset:STAFF){
            if(worker.distanceToSqr(Vec3.atBottomCenterOf(counter.offset(offset[0],0,offset[1])))<=1.25*1.25){present=true;break;}
        }
        return present?Optional.of(facility.id()):Optional.empty();
    }
}
