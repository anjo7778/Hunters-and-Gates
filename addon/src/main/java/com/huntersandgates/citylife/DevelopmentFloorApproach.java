package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Transient endpoint intent for one body's current construction work. The
 * floor graph never becomes a native Path: every chosen endpoint still needs
 * an exact supported native route and the existing travel owner installs it. */
final class DevelopmentFloorApproach {
    private static final int MAX_CELLS=256,MAX_QUERIES=8;
    private static final int[] DX={0,1,0,-1},DZ={-1,0,1,0};
    private static final Map<Villager,Intent> INTENTS=new WeakHashMap<>();
    private DevelopmentFloorApproach(){}

    private static final class WorkTarget extends net.minecraft.world.entity.ai.memory.WalkTarget {
        final Path path;
        WorkTarget(Path path){super(path.getTarget(),1.05F,0);this.path=path;}
    }
    /** Only the current paid-work owner publishes an already validated native
     * path. An idle Brain walk must not replace it between work updates. */
    static void retainPath(Villager body,Path path){
        if(!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        if(body.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC)){releasePath(body);return;}
        var brain=body.getBrain();
        var current=brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).orElse(null);
        if(current instanceof WorkTarget owned&&owned.path==path)return;
        brain.setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET,new WorkTarget(path));
        brain.setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH,path);
        brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
    }
    /** Retire only this owner's intent; later native panic/home walks survive. */
    static void releasePath(Villager body){
        if(!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var brain=body.getBrain();
        var current=brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).orElse(null);
        if(!(current instanceof WorkTarget owned))return;
        brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
        if(brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH).orElse(null)==owned.path)
            brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH);
        if(body.getNavigation().getPath()==owned.path)body.getNavigation().stop();
    }
    static void clear(Villager body){INTENTS.remove(body);releasePath(body);}
    static Intent current(Villager body,Object project,InfrastructurePlan.Facility facility,BlockPos work){
        var intent=INTENTS.get(body);
        if(intent!=null&&(intent.project!=project||!intent.facility.equals(facility)||!intent.work.equals(work))){
            clear(body);return null;
        }
        return intent;
    }
    static Intent create(Villager body,Object project,InfrastructurePlan.Facility facility,BlockPos work,double arrivalRadius){
        releasePath(body);var intent=new Intent(project,facility,work,arrivalRadius);INTENTS.put(body,intent);return intent;
    }

    static final class Intent {
        final Object project;
        final InfrastructurePlan.Facility facility;
        final BlockPos work;
        final Set<BlockPos> retiredEndpoints=new HashSet<>();
        final double arrivalSquared;
        List<BlockPos> route=List.of();
        int retired,selected=-1;
        BlockPos finalDestination;
        boolean rebuild=true;
        Intent(Object project,InfrastructurePlan.Facility facility,BlockPos work,double radius){
            this.project=project;this.facility=facility;this.work=work.immutable();arrivalSquared=radius*radius;
        }
        BlockPos destination(){return finalDestination!=null?finalDestination:selected<0?null:route.get(selected);}
        void finishAt(BlockPos point){finalDestination=point.immutable();}
        void invalidate(){selected=-1;finalDestination=null;rebuild=true;}
        boolean arrived(Villager body){
            var destination=destination();
            if(destination==null||body.distanceToSqr(Vec3.atBottomCenterOf(destination))>arrivalSquared)return false;
            if(finalDestination!=null)finalDestination=null;
            else{retiredEndpoints.add(destination);retired=selected;selected=-1;}
            return true;
        }
        BlockPos select(ServerLevel level,Villager body,List<BlockPos> goals,Predicate<Path> supported){
            var floor=Floor.capture(level,body,facility);
            if(floor==null)return null;
            // Replan only a missing or invalidated floor route, retaining the
            // actual endpoints already visited for this same work cell.
            if(rebuild||route.isEmpty()||!goals.contains(route.getLast())||!floor.remaining(route,retired)){
                route=floor.route(body,goals);selected=-1;rebuild=false;
                // The first cell contains the actual body. It is a graph
                // origin, not a reported arrival. A sole centering goal is
                // still allowed when the actual eye cannot attend the work.
                retired=route.size()==1?-1:0;
            }
            while(retired+1<route.size()
                    &&body.distanceToSqr(Vec3.atBottomCenterOf(route.get(retired+1)))<=arrivalSquared){
                retired++;if(retired<route.size()-1)retiredEndpoints.add(route.get(retired));
            }
            var available=new ArrayList<Integer>();
            for(int i=retired+1;i<route.size();i++)if(i==route.size()-1||!retiredEndpoints.contains(route.get(i)))available.add(i);
            if(available.isEmpty())return null;
            // Sample farther endpoints on the same simple route. Reserve the
            // last query for its nearest unvisited cell, allowing sideways
            // and away detours that still advance through this finite route.
            int queries=0;
            for(int distance=available.size();distance>1&&queries<MAX_QUERIES-1;distance/=2){
                queries++;if(admit(body,available.get(distance-1),supported))return destination();
            }
            return admit(body,available.getFirst(),supported)?destination():null;
        }
        /** The caller has verified this body's actual current contact.
         * Connectivity here only selects a landing endpoint; the original
         * native path and travel owner still perform every movement. */
        BlockPos landing(ServerLevel level,Villager body,List<BlockPos> goals,Predicate<Path> supported){
            double drop=body.getY()-(facility.groundY()+1);
            if(!body.onGround()||drop<=.01||drop>1)return null;
            var floor=Floor.capture(level,body,facility);
            if(floor==null)return null;
            var candidates=new ArrayList<BlockPos>();
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)if(dx!=0||dz!=0){
                var at=new BlockPos(body.getBlockX()+dx,floor.y,body.getBlockZ()+dz);
                int index=floor.index(at);
                if(index>=0&&floor.clear[index]&&!floor.route(index,goals).isEmpty())candidates.add(at);
            }
            candidates.sort(java.util.Comparator.comparingDouble(at->goals.stream()
                    .mapToDouble(goal->goal.distSqr(at)).min().orElse(Double.POSITIVE_INFINITY)));
            for(var at:candidates){
                var path=body.getNavigation().createPath(at,0);
                if(path==null||!path.canReach()||!path.getTarget().equals(at)||path.getEndNode()==null
                        ||!path.getEndNode().asBlockPos().equals(at)||!supported.test(path))continue;
                boolean down=true;
                for(int i=0;i<path.getNodeCount();i++)
                    if(path.getNode(i).y>body.getY()+.01||i>0&&path.getNode(i).y!=floor.y){down=false;break;}
                if(down)return at;
            }
            return null;
        }
        private boolean admit(Villager body,int index,Predicate<Path> supported){
            var point=route.get(index);var path=body.getNavigation().createPath(point,0);
            if(path==null||!path.canReach()||!path.getTarget().equals(point)||path.getEndNode()==null
                    ||!path.getEndNode().asBlockPos().equals(point)||!supported.test(path))return false;
            if(index==route.size()-1){finalDestination=point;selected=-1;}
            else selected=index;
            return true;
        }
    }

    /** At most the existing shop's 16x16 ground cells, with full swept-body
     * cardinal clearance. This contains endpoint connectivity, never native
     * navigation nodes or a substitute executable path. */
    private static final class Floor {
        final int minX,minZ,width,depth,y;
        final boolean[] clear;
        final int[] edges;
        Floor(InfrastructurePlan.Facility facility){
            var box=facility.footprint();minX=box.minX();minZ=box.minZ();width=box.width();depth=box.depth();
            y=facility.groundY()+1;clear=new boolean[width*depth];edges=new int[clear.length];
        }
        static Floor capture(ServerLevel level,Villager body,InfrastructurePlan.Facility facility){
            var box=facility.footprint();long count=(long)box.width()*box.depth();
            if(count<1||count>MAX_CELLS)return null;
            var floor=new Floor(facility);
            for(int i=0;i<floor.clear.length;i++)floor.clear[i]=CityLifeService.safeSpawn(level,floor.point(i),body);
            for(int i=0;i<floor.clear.length;i++)if(floor.clear[i])for(int direction=0;direction<4;direction++){
                int neighbour=floor.neighbour(i,direction);
                if(neighbour<0||!floor.clear[neighbour])continue;
                var point=floor.point(i);var next=floor.point(neighbour);
                var swept=new AABB(point.getX()+.2,point.getY(),point.getZ()+.2,point.getX()+.8,point.getY()+1.95,point.getZ()+.8)
                        .expandTowards(next.getX()-point.getX(),0,next.getZ()-point.getZ());
                if(level.noCollision(body,swept)&&!level.containsAnyLiquid(swept)
                        &&level.getEntities(body,swept,e->e.isAlive()&&e instanceof LivingEntity).isEmpty())floor.edges[i]|=1<<direction;
            }
            return floor;
        }
        BlockPos point(int index){return new BlockPos(minX+index%width,y,minZ+index/width);}
        int index(BlockPos point){
            int x=point.getX()-minX,z=point.getZ()-minZ;
            return point.getY()==y&&x>=0&&z>=0&&x<width&&z<depth?z*width+x:-1;
        }
        int neighbour(int index,int direction){
            int x=index%width+DX[direction],z=index/width+DZ[direction];
            return x<0||z<0||x>=width||z>=depth?-1:z*width+x;
        }
        List<BlockPos> route(Villager body,List<BlockPos> goals){
            int start=index(body.blockPosition());
            if(start<0||!clear[start]||Math.abs(body.getY()-y)>=.01)return List.of();
            return route(start,goals);
        }
        private List<BlockPos> route(int start,List<BlockPos> goals){
            if(start<0||start>=clear.length||!clear[start])return List.of();
            boolean[] goal=new boolean[clear.length];
            for(var point:goals){int at=index(point);if(at>=0&&clear[at])goal[at]=true;}
            int[] previous=new int[clear.length];Arrays.fill(previous,-2);previous[start]=-1;
            var queue=new ArrayDeque<Integer>();queue.add(start);
            while(!queue.isEmpty()){
                int current=queue.removeFirst();
                if(goal[current]){
                    var result=new ArrayList<BlockPos>();
                    for(int at=current;at>=0;at=previous[at])result.add(point(at));
                    Collections.reverse(result);return List.copyOf(result);
                }
                for(int direction=0;direction<4;direction++)if((edges[current]&(1<<direction))!=0){
                    int next=neighbour(current,direction);
                    if(previous[next]==-2){previous[next]=current;queue.addLast(next);}
                }
            }
            return List.of();
        }
        boolean remaining(List<BlockPos> route,int retired){
            for(int i=Math.max(0,retired);i<route.size();i++){
                int current=index(route.get(i));if(current<0||!clear[current])return false;
                if(i+1<route.size()){
                    int next=index(route.get(i+1));boolean linked=false;
                    for(int direction=0;direction<4;direction++)if((edges[current]&(1<<direction))!=0&&neighbour(current,direction)==next)linked=true;
                    if(!linked)return false;
                }
            }
            return true;
        }
    }
}
