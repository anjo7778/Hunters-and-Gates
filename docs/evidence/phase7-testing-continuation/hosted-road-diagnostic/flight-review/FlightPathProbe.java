import java.util.*;
import org.mtr.core.data.*;
import org.mtr.core.path.SidingPathFinder;
import org.mtr.core.tool.Angle;
import org.mtr.core.tool.Utilities;
import org.mtr.libraries.com.google.gson.*;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;

/** Static native pathfinding only: no Simulator, vehicle, server or clock. */
public final class FlightPathProbe {
    static Rail rail(Position a,Position b,boolean platform,int runwayDirection) {
        Angle heading=Angle.fromAngle((float)Math.toDegrees(Math.atan2(b.getZ()-a.getZ(),b.getX()-a.getX())));
        return Rail.newRail(a,heading,b,heading.getOpposite(),Rail.Shape.QUADRATIC,0,0,
                0,0,0,0,0,0,0,0,0,0,0,new ObjectArrayList<String>(),
                platform?40:runwayDirection<0?0:180,platform?40:runwayDirection>0?0:180,
                platform,false,!platform,!platform,true,TransportMode.AIRPLANE);
    }
    static ObjectArrayList<PathData> path(ClientData data,Platform from,Platform to,JsonObject row,String name) {
        var pending=new ObjectArrayList<SidingPathFinder<Station,Platform,Station,Platform>>();
        pending.add(new SidingPathFinder<>(data,from,to,0));var result=new ObjectArrayList<PathData>();
        boolean[] done={false},failed={false};int calls=0;
        while(calls++<128&&!done[0]&&!failed[0])SidingPathFinder.findPathTick(result,pending,384,()->done[0]=true,(a,b)->failed[0]=true);
        JsonObject status=new JsonObject();status.addProperty("done",done[0]);status.addProperty("failed",failed[0]);status.addProperty("sections",result.size());
        status.addProperty("pathfinder_calls",calls-1);row.add(name,status);return result;
    }
    static String key(PathData p){return p.getHexId(false);}
    static JsonArray pos(Position p){var a=new JsonArray();a.add(p.getX());a.add(p.getY());a.add(p.getZ());return a;}
    static JsonObject trial(int runwayDirection) {
        ClientData data=new ClientData();
        Position a1=new Position(-805,72,-80),a2=new Position(-837,72,-80),a3=new Position(-953,72,-80);
        Position b1=new Position(516,72,240),b2=new Position(548,72,240),b3=new Position(664,72,240);
        data.rails.add(rail(a1,a2,true,0));data.rails.add(rail(a2,a3,false,runwayDirection));
        data.rails.add(rail(b1,b2,true,0));data.rails.add(rail(b2,b3,false,runwayDirection));
        Platform a=new Platform(a1,a2,TransportMode.AIRPLANE,data),b=new Platform(b1,b2,TransportMode.AIRPLANE,data);
        data.platforms.add(a);data.platforms.add(b);data.sync();
        JsonObject row=new JsonObject();row.addProperty("runway_direction",runwayDirection);
        row.addProperty("native_inbound_ends",data.runwaysInbound.size());row.addProperty("native_outbound_ends",data.runwaysOutbound.size());
        var outbound=path(data,a,b,row,"outbound");var inbound=path(data,b,a,row,"inbound");
        var shared=new JsonArray();
        for(PathData out:outbound)for(PathData in:inbound)if(out.getOrderedPosition1().equals(in.getOrderedPosition1())&&out.getOrderedPosition2().equals(in.getOrderedPosition2())&&out.reversePositions!=in.reversePositions){
            var section=new JsonObject();section.add("ordered_position_1",pos(out.getOrderedPosition1()));section.add("ordered_position_2",pos(out.getOrderedPosition2()));
            section.addProperty("length",out.getRailLength());section.addProperty("out_reverse",out.reversePositions);section.addProperty("in_reverse",in.reversePositions);
            section.addProperty("in_ground_graph",data.railIdMap.containsKey(out.getRail().getHexId()));shared.add(section);
        }
        row.add("opposing_shared_sections",shared);return row;
    }
    public static void main(String[] args){
        JsonObject result=new JsonObject();result.addProperty("scope","Native static SidingPathFinder reconstruction from AirportGeometry and captured siding endpoints; no gameplay or clock");
        JsonArray trials=new JsonArray();for(int direction:new int[]{0,1,-1})trials.add(trial(direction));result.add("trials",trials);
        System.out.println(new GsonBuilder().setPrettyPrinting().create().toJson(result));
    }
}
