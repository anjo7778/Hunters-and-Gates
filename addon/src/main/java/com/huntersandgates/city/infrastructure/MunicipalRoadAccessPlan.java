package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Derived temporary access wholly inside the original public road reserve.
 * This is permission geometry, never generated terrain or a construction
 * receipt. Native floor support, protection, occupancy, tool attendance and
 * retained excavated material must all be admitted separately. */
public final class MunicipalRoadAccessPlan {
    public static final int MAX_CELLS=32,MAX_DEPTH=4;
    public record Plan(MunicipalRoadWorkAuthority.Permit permit,Direction direction,
                       List<BlockPos> floors,List<BlockPos> excavation){
        public Plan{
            Objects.requireNonNull(permit);Objects.requireNonNull(direction);
            floors=floors.stream().map(BlockPos::immutable).toList();excavation=excavation.stream().map(BlockPos::immutable).toList();
            if(direction.getAxis()==Direction.Axis.Y||floors.size()<2||floors.size()>MAX_DEPTH+1
                    ||excavation.isEmpty()||excavation.size()>MAX_CELLS||new HashSet<>(excavation).size()!=excavation.size()
                    ||excavation.contains(permit.position()))throw new IllegalArgumentException("Invalid bounded road access geometry");
        }
        public String fingerprint(){
            String canonical=(floors.size()==permit.channel().depth()+1?"municipal-road-stair-v2\n":"municipal-road-stair-v1\n")+permit+"\n"+direction+"\n"+floors+"\n"+excavation;
            try{return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
            catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
        }
        public BlockPos entry(){return floors.getFirst().above();}
        public BlockPos workStance(){return floors.getLast().above();}
        public List<BlockPos> backfill(){var reversed=new ArrayList<>(excavation);Collections.reverse(reversed);return List.copyOf(reversed);}
    }
    private MunicipalRoadAccessPlan(){}
    public static List<Plan> candidates(MunicipalRoadWorkAuthority.Permit permit,InfrastructurePlan infrastructure,RoadConstructionPlan roads){
        return candidates(permit,infrastructure,roads,false);
    }
    /** Fresh work retains one extra descending step beside a missing target.
     * A worker which falls into the native fault has an ordinary one-block
     * climb out; the target itself is never an excavation or support claim. */
    public static List<Plan> repairCandidates(MunicipalRoadWorkAuthority.Permit permit,InfrastructurePlan infrastructure,RoadConstructionPlan roads){
        return candidates(permit,infrastructure,roads,true);
    }
    public static List<Plan> compatibleCandidates(MunicipalRoadWorkAuthority.Permit permit,InfrastructurePlan infrastructure,RoadConstructionPlan roads){
        var plans=new ArrayList<>(repairCandidates(permit,infrastructure,roads));plans.addAll(candidates(permit,infrastructure,roads));return List.copyOf(plans);
    }
    private static List<Plan> candidates(MunicipalRoadWorkAuthority.Permit permit,InfrastructurePlan infrastructure,RoadConstructionPlan roads,boolean escape){
        Objects.requireNonNull(permit);Objects.requireNonNull(infrastructure);Objects.requireNonNull(roads);
        if(!permit.infrastructure().equals(infrastructure.fingerprint())||!permit.roads().equals(roads.fingerprint()))return List.of();
        var column=roads.surface(permit.position().getX(),permit.position().getZ()).orElse(null);
        if(column==null||column.slab())return List.of();int depth=column.floorY()-permit.position().getY();
        if(depth!=permit.channel().depth()||depth<2||depth>MAX_DEPTH)return List.of();
        var source=infrastructure.facility(permit.source()).orElse(null);if(source==null)return List.of();
        var plans=new ArrayList<Plan>();
        for(var direction:Direction.Plane.HORIZONTAL){
            var floors=new ArrayList<BlockPos>();var excavation=new ArrayList<BlockPos>();boolean allowed=true;
            int entryDistance=depth+(escape?1:0);
            for(int distance=entryDistance;distance>=0;distance--){
                var cell=permit.position().relative(direction,distance);
                var surface=roads.surface(cell.getX(),cell.getZ()).orElse(null);
                if(surface==null||surface.slab()||surface.floorY()!=column.floorY()){allowed=false;break;}
                int floor=permit.position().getY()+distance-(escape?1:0);
                if(distance>0){
                    var support=new BlockPos(cell.getX(),floor,cell.getZ());
                    if(!permitted(infrastructure,roads,support)){allowed=false;break;}floors.add(support);
                }
                if(distance==entryDistance)continue;
                for(int y=column.floorY()+2;y>floor;y--){
                    var position=new BlockPos(cell.getX(),y,cell.getZ());
                    if(position.equals(permit.position()))continue;
                    if(!permitted(infrastructure,roads,position)){allowed=false;break;}excavation.add(position);
                }
                if(!allowed)break;
            }
            if(allowed&&excavation.size()<=MAX_CELLS)plans.add(new Plan(permit,direction,floors,excavation));
        }
        plans.sort(Comparator.comparingDouble((Plan plan)->plan.entry().distSqr(source.entrance())).thenComparingInt(plan->plan.direction().ordinal()));
        return List.copyOf(plans);
    }
    private static boolean permitted(InfrastructurePlan infrastructure,RoadConstructionPlan roads,BlockPos position){
        return roads.reserved(position.getX(),position.getY(),position.getZ())
                &&infrastructure.at(position.getX(),position.getY(),position.getZ()).isEmpty();
    }
}
