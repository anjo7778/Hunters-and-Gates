package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.*;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.mtr.core.data.*;

/** Actual native graph admission, separate from physical train/boarding acceptance. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeTransportServiceComponentGameTests {
    private static RailInfrastructurePlan.Stop stop(int city,boolean depot){
        var kind=depot?FacilityKind.RAIL_DEPOT:FacilityKind.RAIL_STATION;
        int x=city*256+(depot?64:0);var box=new InfrastructurePlan.Footprint(x,0,x+kind.width()-1,kind.depth()-1);
        String id="f/0/"+city+"/"+kind.name().toLowerCase(Locale.ROOT)+"/0";
        var f=new InfrastructurePlan.Facility(id,new SiteKey(0,city),kind,box,71,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,box,71));
        var a=new Position(x,84,0);var b=new Position(x+24,84,0);
        return new RailInfrastructurePlan.Stop(id,f,a,b,MtrNativeAdapter.straight(a,b,TransportMode.TRAIN,!depot,depot),depot);
    }
    private static RailInfrastructurePlan.Link link(String id,RailInfrastructurePlan.Stop a,RailInfrastructurePlan.Stop b){return new RailInfrastructurePlan.Link(id,a.id(),b.id(),100,List.of());}
    private static RailInfrastructurePlan plan(List<RailInfrastructurePlan.Stop> stops,List<RailInfrastructurePlan.Link> links)throws Exception{
        var c=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);c.setAccessible(true);
        return (RailInfrastructurePlan)c.newInstance("a".repeat(64),stops,links,List.of(),Map.of());
    }
    private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void verifyConnectedComponents()throws Exception{
        var a=stop(0,false);var b=stop(1,false);var c=stop(2,false);var d=stop(3,false);var da=stop(0,true);var dc=stop(2,true);var orphan=stop(4,true);
        var ab=link("ab",a,b);var cd=link("cd",c,d);var disconnected=plan(List.of(a,b,c,d,da,dc,orphan),List.of(ab,cd,link("da",da,a),link("dc",dc,c)));
        require(NativeServiceSequencer.reachableServices(disconnected,da,List.of(ab,cd)).equals(List.of(ab)),"A depot must not receive another disconnected service in the same country");
        require(NativeServiceSequencer.reachableServices(disconnected,dc,List.of(ab,cd)).equals(List.of(cd)),"The second component retains its own actual depot assignment");
        require(NativeServiceSequencer.reachableServices(disconnected,orphan,List.of(ab,cd)).isEmpty(),"An orphan depot cannot invent a native passenger hub");
        boolean denied=false;try{NativeServiceSequencer.connection(disconnected,a.id(),c.id());}catch(IllegalArgumentException expected){denied=true;}
        require(denied,"Disconnected native hubs must still reject a fabricated connector");
        var bc=link("bc",b,c);var connected=plan(List.of(a,b,c,da),List.of(ab,bc,link("da",da,a)));
        require(NativeServiceSequencer.reachableServices(connected,da,List.of(bc,ab)).equals(List.of(bc,ab)),"Existing connected service order must remain unchanged");
        require(NativeServiceSequencer.connection(connected,a.id(),c.id()).equals(List.of(a.id(),b.id(),c.id())),"Native reversal still visits every intermediate actual platform");
    }
    @GameTest(template="empty",timeoutTicks=100,batch="huntersgates_native_transport_components")
    public static void disconnectedNativeFleetCannotInventRoutesBetweenCountryHubs(GameTestHelper helper)throws Exception{verifyConnectedComponents();helper.succeed();}
}
