package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Native, transient interior approach. Existing blocks and native paths own
 * every step; reaching a waypoint never completes a trip or changes a person. */
public final class CityInteriorNavigation {
    private static final int MAX_RANGE=48;
    private CityInteriorNavigation(){}
    private static final class InteriorTarget extends WalkTarget {
        final String building;final int flight;final Path path;
        InteriorTarget(BlockPos point,String building,int flight,Path path){
            super(point,1F,0);this.building=building;this.flight=flight;this.path=path;
        }
    }

    /** Owns only the pending physical approach, including its bounded native
     * replan cadence. A true result is never an arrival or movement receipt. */
    public static boolean towards(ServerLevel level,Mob body,InfrastructurePlan.Facility facility,BlockPos destination){
        if(!level.getServer().isSameThread())return false;
        if(facility==null||destination==null||body.level()!=level||!body.isAlive()||body.isRemoved()||body.isPassenger()
                ||body.getBbWidth()>.9F||body.getBbHeight()>2.4F||facility.kind().floors()<2
                ||!facility.usableBounds().contains(body.position())||body.getY()-destination.getY()<2){release(body);return false;}
        if(body instanceof Villager villager&&villager.getBrain().isActive(Activity.PANIC)){release(body);return false;}
        int upper=(int)Math.ceil((body.getY()-(facility.groundY()+1)-.001)/5);
        if(upper<1||upper>=facility.kind().floors()){release(body);return false;}
        int flight=upper-1;var box=facility.footprint();
        var columns=new ArrayList<Integer>();
        for(int x:new int[]{box.minX()+box.width()-6,box.minX()+box.width()-7})
            if(originalFlight(level,facility,x,flight))columns.add(x);
        if(columns.isEmpty()){release(body);return false;}
        String building=facility.id()+"/"+box+"/"+facility.groundY();
        var navigation=body.getNavigation();
        if(body instanceof Villager villager){
            var memory=villager.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
            if(memory instanceof InteriorTarget owned&&owned.building.equals(building)&&owned.flight==flight
                    &&navigation.getPath()==owned.path&&owned.path.canReach()&&!navigation.isDone()&&!navigation.isStuck())return true;
        }
        if(Math.floorMod(level.getGameTime(),10)!=Math.floorMod(body.getUUID().hashCode(),10))return true;
        int range=loadedRange(level,body.blockPosition());
        if(range<8){release(body);return false;}
        var candidates=new LinkedHashSet<BlockPos>();
        for(int x:columns)candidates.add(new BlockPos(x,facility.groundY()+flight*5+1,box.minZ()+3));
        var upperLandings=new ArrayList<BlockPos>();
        for(int x:columns){var point=new BlockPos(x,facility.groundY()+upper*5+1,box.minZ()+9);upperLandings.add(point);candidates.add(point);}
        // Long interiors still use short original native searches. Each such
        // target is a real supported cell on this same existing floor.
        var goal=upperLandings.getFirst();Vec3 delta=Vec3.atBottomCenterOf(goal).subtract(body.position());
        double horizontal=Math.hypot(delta.x,delta.z);
        if(horizontal>12){
            double step=Math.min(12,range-4),dx=delta.x/horizontal,dz=delta.z/horizontal;
            for(int side:new int[]{0,2,-2})candidates.add(BlockPos.containing(body.getX()+dx*step-dz*side,
                    facility.groundY()+upper*5+1,body.getZ()+dz*step+dx*side));
        }
        for(var point:candidates){
            if(!facility.usableBounds().contains(Vec3.atBottomCenterOf(point))||!supported(level,body,point))continue;
            if(!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,body.position(),Vec3.atBottomCenterOf(point)))continue;
            var old=navigation.getPath();
            if(old!=null&&!old.canReach()&&old.getTarget().equals(point))navigation.stop();
            var path=navigation.createPath(point,0,range);
            if(path==null||!path.canReach()||path.getEndNode()==null||!path.getEndNode().asBlockPos().equals(point))continue;
            if(!navigation.moveTo(path,1))continue;
            body.setNoAi(false);
            if(body instanceof Villager villager){
                var target=new InteriorTarget(point,building,flight,path);
                villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET,target);
                villager.getBrain().setMemory(MemoryModuleType.PATH,path);
                villager.getBrain().eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
            }
            return true;
        }
        release(body);return false;
    }

    private static boolean originalFlight(ServerLevel level,InfrastructurePlan.Facility facility,int x,int flight){
        for(int step=0;step<5;step++){
            var pos=new BlockPos(x,facility.groundY()+flight*5+step+1,facility.footprint().minZ()+step+4);
            if(!level.hasChunkAt(pos))return false;
            var expected=ModernFacilityTemplates.block(facility,pos.getX(),pos.getY(),pos.getZ());
            if(expected==null||!expected.is(Blocks.SMOOTH_QUARTZ_STAIRS)||!expected.equals(level.getBlockState(pos))
                    ||!level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty()
                    ||!level.getBlockState(pos.above(2)).getCollisionShape(level,pos.above(2)).isEmpty())return false;
        }
        return true;
    }
    private static int loadedRange(ServerLevel level,BlockPos at){
        for(int range=MAX_RANGE;range>=8;range-=8){
            int radius=range+8;boolean loaded=true;
            for(int x=Math.floorDiv(at.getX()-radius,16);x<=Math.floorDiv(at.getX()+radius,16)&&loaded;x++)
                for(int z=Math.floorDiv(at.getZ()-radius,16);z<=Math.floorDiv(at.getZ()+radius,16);z++)
                    if(!level.hasChunk(x,z)){loaded=false;break;}
            if(loaded)return range;
        }
        return 0;
    }
    private static boolean supported(ServerLevel level,Mob body,BlockPos feet){
        if(!level.hasChunkAt(feet)||!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP))return false;
        var box=body.getBoundingBox().move(Vec3.atBottomCenterOf(feet).subtract(body.position()));
        return level.noCollision(body,box)&&!level.containsAnyLiquid(box);
    }
    /** Retire only this transient navigation owner's memory and native path. */
    public static void release(Mob body){
        if(!(body instanceof Villager villager)||!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var memory=villager.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
        if(!(memory instanceof InteriorTarget owned))return;
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        if(villager.getBrain().getMemory(MemoryModuleType.PATH).filter(path->path==owned.path).isPresent())
            villager.getBrain().eraseMemory(MemoryModuleType.PATH);
        if(body.getNavigation().getPath()==owned.path)body.getNavigation().stop();
    }
}
