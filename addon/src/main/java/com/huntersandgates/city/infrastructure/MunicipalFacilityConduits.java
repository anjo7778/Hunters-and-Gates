package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.*;
import net.minecraft.core.BlockPos;

/** Interior source/meter handoffs for a future versioned network. Geometry
 * authorizes no world write, capacity, material grant or legacy retrofit. */
public final class MunicipalFacilityConduits {
    public static final int MAX_HORIZONTAL_VISITS=192*96+1,MAX_CELLS=32768;
    public record Branch(MunicipalConduitGeometry.Channel channel,int module,BlockPos port,List<BlockPos> cells){
        public Branch{
            Objects.requireNonNull(channel);port=port.immutable();cells=List.copyOf(cells);
            if(module<0||module>=MunicipalPowerFixtures.SERVICE_FEEDS||cells.isEmpty()||cells.size()>MAX_CELLS)
                throw new IllegalArgumentException("Invalid municipal fixture branch");
            BlockPos previous=port;
            for(var cell:cells){if(distance(previous,cell)!=1)throw new IllegalArgumentException("Fixture branch must share native block faces");previous=cell;}
        }
    }
    public record Plan(String infrastructure,String roads,String facility,List<Branch> branches,List<MunicipalConduitGeometry.Cell> cells){
        public Plan{branches=List.copyOf(branches);cells=List.copyOf(cells);}
    }
    private MunicipalFacilityConduits(){}
    private record LayoutKey(FacilityKind kind,int width,int depth,net.minecraft.core.Direction facing){}
    private static final java.util.concurrent.ConcurrentHashMap<LayoutKey,byte[]> TEMPLATE=new java.util.concurrent.ConcurrentHashMap<>();
    /** Pure saved-template cells. Only the new physical capability authors
     * them; older versions retain their exact original floor/basement output. */
    public static MunicipalConduitGeometry.Channel templateChannel(InfrastructurePlan.Facility f,int x,int y,int z){
        if(!f.municipalDistribution()||!f.footprint().contains(x,z)||y<f.groundY()-4||y>f.groundY())return null;
        int width=f.footprint().width(),depth=f.footprint().depth();
        var mask=TEMPLATE.computeIfAbsent(new LayoutKey(f.kind(),width,depth,f.facing()),ignored->{
            var data=new byte[Math.multiplyExact(width*depth,5)];
            for(var cell:compute(f).cells())if(f.footprint().contains(cell.position().getX(),cell.position().getZ())){
                int index=(cell.position().getY()-f.groundY()+4)*width*depth+(cell.position().getZ()-f.footprint().minZ())*width+cell.position().getX()-f.footprint().minX();
                byte value=(byte)(cell.channel()==MunicipalConduitGeometry.Channel.ELECTRICITY?1:2);
                if(data[index]!=0&&data[index]!=value)throw new IllegalArgumentException("Physical template conduit collision");data[index]=value;
            }
            return data;
        });
        int value=mask[(y-f.groundY()+4)*width*depth+(z-f.footprint().minZ())*width+x-f.footprint().minX()];
        return value==0?null:value==1?MunicipalConduitGeometry.Channel.ELECTRICITY:MunicipalConduitGeometry.Channel.WATER;
    }

    public static Plan create(InfrastructurePlan infrastructure,RoadConstructionPlan roads,String facility){
        Objects.requireNonNull(infrastructure);Objects.requireNonNull(roads);
        if(!infrastructure.roadFingerprint().equals(roads.snapshot().graph())||!infrastructure.geometryFingerprint().equals(roads.snapshot().geometry()))
            throw new IllegalArgumentException("Municipal fixture connections require exact original infrastructure and roads");
        var f=infrastructure.facility(facility).orElseThrow(()->new IllegalArgumentException("Unknown original municipal facility"));
        if(!f.municipalServices())return new Plan(infrastructure.fingerprint(),roads.fingerprint(),facility,List.of(),List.of());
        var entrance=new Point(f.entrance().getX(),f.entrance().getZ());
        var access=roads.snapshot().access().stream().filter(a->a.id().equals(f.id())).findFirst().orElse(null);
        if(access==null||!access.city().equals(f.site())||!access.entrance().equals(entrance)||access.groundY()!=f.groundY()
                ||roads.surface(entrance.x(),entrance.z()).map(c->c.floorY()!=f.groundY()).orElse(true))
            throw new IllegalArgumentException("Municipal fixture connection lacks its exact original road handoff and grade");
        var layout=compute(f);
        for(var cell:layout.cells())if(!f.footprint().contains(cell.position().getX(),cell.position().getZ())
                &&!roads.reserved(cell.position().getX(),cell.position().getY(),cell.position().getZ()))throw new IllegalArgumentException("Fixture handoff escaped original road reservation");
        return new Plan(infrastructure.fingerprint(),roads.fingerprint(),facility,layout.branches(),layout.cells());
    }
    private record Layout(List<Branch> branches,List<MunicipalConduitGeometry.Cell> cells){}
    private static Layout compute(InfrastructurePlan.Facility f){
        var entrance=new Point(f.entrance().getX(),f.entrance().getZ());
        var foundationOpenings=new HashSet<Long>();
        if(f.kind().training())for(int x=5;x<=6;x++)for(int z=4;z<=14;z++)foundationOpenings.add(key(f.footprint().minX()+x,f.footprint().minZ()+z));
        var waterRisers=new HashSet<Long>();for(var port:MunicipalWaterFixtures.connectionPorts(f))waterRisers.add(key(port.getX(),port.getZ()));
        var branches=new ArrayList<Branch>();var cells=new LinkedHashMap<BlockPos,MunicipalConduitGeometry.Channel>();
        for(var channel:MunicipalConduitGeometry.Channel.values()){
            var ports=channel==MunicipalConduitGeometry.Channel.ELECTRICITY?MunicipalPowerFixtures.connectionPorts(f):MunicipalWaterFixtures.connectionPorts(f);
            for(int module=0;module<ports.size();module++){
                var port=ports.get(module);int layer=f.groundY()-(channel==MunicipalConduitGeometry.Channel.ELECTRICITY?1:2);
                var path=new ArrayList<BlockPos>();
                for(int y=port.getY()-1;y>=layer;y--)path.add(new BlockPos(port.getX(),y,port.getZ()));
                var blocked=new HashSet<Long>(foundationOpenings);
                if(channel==MunicipalConduitGeometry.Channel.ELECTRICITY)blocked.addAll(waterRisers);else blocked.add(key(entrance.x(),entrance.z()));
                var outside=new Point(entrance.x()+f.facing().getStepX(),entrance.z()+f.facing().getStepZ());
                var goal=channel==MunicipalConduitGeometry.Channel.ELECTRICITY?entrance:new Point(entrance.x()+f.facing().getClockWise().getStepX(),entrance.z()+f.facing().getClockWise().getStepZ());
                var exit=new Point(goal.x()+f.facing().getStepX(),goal.z()+f.facing().getStepZ());
                var horizontal=path(f,new Point(port.getX(),port.getZ()),goal,blocked);
                for(int i=1;i<horizontal.size();i++)path.add(new BlockPos(horizontal.get(i).x(),layer,horizontal.get(i).z()));
                path.add(new BlockPos(exit.x(),layer,exit.z()));
                for(int y=layer-1;y>=f.groundY()-channel.depth();y--)path.add(new BlockPos(exit.x(),y,exit.z()));
                if(!exit.equals(outside))path.add(new BlockPos(outside.x(),f.groundY()-channel.depth(),outside.z()));
                path.add(new BlockPos(entrance.x(),f.groundY()-channel.depth(),entrance.z()));
                var branch=new Branch(channel,module,port,path);branches.add(branch);
                for(var cell:path){
                    boolean interior=f.footprint().contains(cell.getX(),cell.getZ())&&cell.getY()>=f.minimumY()&&cell.getY()<=f.groundY();
                    boolean socket=(cell.getX()==outside.x()&&cell.getZ()==outside.z()||cell.getX()==exit.x()&&cell.getZ()==exit.z())&&cell.getY()>=f.groundY()-4&&cell.getY()<=f.groundY();
                    if(!interior&&!socket)throw new IllegalArgumentException("Fixture conduit escaped original facility and exact road handoff");
                    var old=cells.putIfAbsent(cell.immutable(),channel);
                    if(old!=null&&old!=channel)throw new IllegalArgumentException("Interior water riser crosses an electrical conduit at "+cell+" in "+f.id());
                    if(cells.size()>MAX_CELLS)throw new IllegalArgumentException("Fixture conduit exceeded its finite cell bound");
                }
            }
        }
        return new Layout(branches,cells.entrySet().stream().map(e->new MunicipalConduitGeometry.Cell(e.getKey(),e.getValue())).toList());
    }
    private static List<Point> path(InfrastructurePlan.Facility f,Point start,Point goal,Set<Long> blocked){
        var queue=new ArrayDeque<Point>();var parent=new HashMap<Long,Point>();queue.add(start);parent.put(key(start.x(),start.z()),start);
        if(blocked.contains(key(start.x(),start.z()))||blocked.contains(key(goal.x(),goal.z())))throw new IllegalArgumentException("Fixture handoff is obstructed by another service riser");
        int[][] directions={{0,-1},{1,0},{0,1},{-1,0}};
        while(!queue.isEmpty()&&!parent.containsKey(key(goal.x(),goal.z()))){
            var current=queue.remove();
            for(var direction:directions){
                int x=current.x()+direction[0],z=current.z()+direction[1];long key=key(x,z);
                if(parent.containsKey(key)||blocked.contains(key)||!f.footprint().contains(x,z)&&(x!=goal.x()||z!=goal.z()))continue;
                if(parent.size()>=MAX_HORIZONTAL_VISITS)throw new IllegalArgumentException("Fixture route exceeded its finite original footprint search");
                var next=new Point(x,z);parent.put(key,current);queue.add(next);
            }
        }
        if(!parent.containsKey(key(goal.x(),goal.z())))throw new IllegalArgumentException("No service-separated connection inside original facility");
        var result=new ArrayList<Point>();var cursor=goal;
        while(true){result.add(cursor);if(cursor.equals(start))break;cursor=parent.get(key(cursor.x(),cursor.z()));}
        Collections.reverse(result);return List.copyOf(result);
    }
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private static long distance(BlockPos a,BlockPos b){return Math.abs((long)a.getX()-b.getX())+Math.abs((long)a.getY()-b.getY())+Math.abs((long)a.getZ()-b.getZ());}
}
