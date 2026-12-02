package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.*;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.mtr.core.data.*;
import org.mtr.core.operation.DeleteDataRequest;

/** Native simulator dispatch proof. Natural-water admission and physical quay
 * construction are separately exercised by the coastal rendered gate. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportDispatchGameTests {
    @GameTest(template="empty",batch="huntersgates_native_ferry_dispatch",timeoutTicks=6500)
    public static void twoNativeFerryDepotsShareOneRouteAndEachReturnsWithoutOpposingTraffic(GameTestHelper helper)throws Exception{
        var fixture=new Fixture(helper);int[] ticks={0};boolean[] closed={false};Set<Long> departed=new HashSet<>(),returned=new HashSet<>(),identities=new HashSet<>();
        helper.onEachTick(()->{
            if(closed[0])return;
            try{
                ticks[0]++;var simulator=MtrNativeAdapter.simulator(fixture.level).orElseThrow();var fleet=MtrJourneyServer.fleet(simulator,fixture.plan);
                helper.assertTrue(fleet.values().stream().filter(Vehicle::getIsOnRoute).count()<=1,
                        "Native public ferry depots never place opposing boats on the same bidirectional route");
                if(RailInfrastructureServer.nativeReady(fixture.level)){
                    helper.assertTrue(fleet.size()==2,"Both real native ferry depots retain their finite vessel");
                    if(identities.isEmpty())identities.addAll(fleet.keySet());
                    helper.assertTrue(fleet.keySet().equals(identities),"Waiting and returning retain the same native ferry IDs");
                    for(var vehicle:fleet.values()){
                        if(vehicle.getIsOnRoute())departed.add(vehicle.getId());
                        else if(departed.contains(vehicle.getId())){
                            var siding=simulator.sidingIdMap.get(vehicle.vehicleExtraData.getSidingId());
                            var stop=fixture.plan.stops().stream().filter(s->s.depot()&&siding.containsPos(s.inside())&&siding.containsPos(s.entrance())).findFirst().orElseThrow();
                            var head=vehicle.getHeadPositionAndTiltAngle().position();
                            helper.assertTrue(head.x()>=Math.min(stop.inside().getX(),stop.entrance().getX())-2
                                            &&head.x()<=Math.max(stop.inside().getX(),stop.entrance().getX())+2&&Math.abs(head.z()-stop.inside().getZ())<2,
                                    "Each original ferry completes its actual native roundtrip before returning to its own siding");
                            returned.add(vehicle.getId());
                        }
                    }
                    if(returned.size()==2){
                        helper.assertTrue(fixture.level.getChunkSource().getChunkNow(Fixture.X>>4,Fixture.Z>>4)==null,
                                "Unobserved native ferry dispatch never loads remote world chunks");
                        closed[0]=true;fixture.close();helper.succeed();return;
                    }
                }
                if(ticks[0]>=6400)helper.fail("Native ferry dispatch did not complete: ready="+RailInfrastructureServer.status(fixture.level)+", departed="+departed.size()+", returned="+returned.size());
            }catch(Exception|Error failure){closed[0]=true;fixture.close();if(failure instanceof RuntimeException r)throw r;if(failure instanceof Error e)throw e;throw new AssertionError(failure);}
        });
    }
    private static final class Fixture implements AutoCloseable {
        static final int X=1_216_000,Z=1_216_000,Y=160;
        final NativeSocietyCityLifeGameTests.Fixture society;final ServerLevel level;final RailInfrastructurePlan plan;
        final Map<ServerLevel,Object> active;final Object previous;boolean closed;
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper)throws Exception{
            society=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=society.level;
            var a=facility(91,X);var b=facility(92,X+160);
            Position a1=new Position(X,Y,Z),a2=a1.offset(24,0,0),s1=a1.offset(-32,0,0),s2=a1.offset(-8,0,0);
            Position b1=a1.offset(160,0,0),b2=b1.offset(24,0,0),t1=b2.offset(32,0,0),t2=b2.offset(8,0,0);
            var sa=new RailInfrastructurePlan.Stop(a.id(),a,a1,a2,MtrNativeAdapter.straight(a1,a2,TransportMode.BOAT,true,false),false);
            var sb=new RailInfrastructurePlan.Stop(b.id(),b,b1,b2,MtrNativeAdapter.straight(b1,b2,TransportMode.BOAT,true,false),false);
            var da=new RailInfrastructurePlan.Stop("depot/"+a.id(),a,s1,s2,MtrNativeAdapter.straight(s1,s2,TransportMode.BOAT,false,true),true);
            var db=new RailInfrastructurePlan.Stop("depot/"+b.id(),b,t1,t2,MtrNativeAdapter.straight(t1,t2,TransportMode.BOAT,false,true),true);
            var tracks=new TreeMap<String,RailInfrastructurePlan.Track>();var put=RailInfrastructurePlan.class.getDeclaredMethod("put",Map.class,Rail.class);put.setAccessible(true);
            for(Rail rail:List.of(sa.track(),sb.track(),da.track(),db.track(),MtrNativeAdapter.straight(s2,a1,TransportMode.BOAT,false,false),
                    MtrNativeAdapter.straight(a2,b1,TransportMode.BOAT,false,false),MtrNativeAdapter.straight(b2,t2,TransportMode.BOAT,false,false)))put.invoke(null,tracks,rail);
            var link=new RailInfrastructurePlan.Link("mtr/native_ferry_dispatch",a.id(),b.id(),160,List.of());
            var constructor=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);constructor.setAccessible(true);
            plan=(RailInfrastructurePlan)constructor.newInstance("d".repeat(64),List.of(sa,sb,da,db),List.of(link),List.of(),tracks);
            var field=RailInfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);active=(Map<ServerLevel,Object>)field.get(null);
            Class<?> checkpoint=Class.forName(RailInfrastructureServer.class.getName()+"$Checkpoint");var cc=checkpoint.getDeclaredConstructor(String.class,boolean.class,CompoundTag.class);cc.setAccessible(true);
            Class<?> holder=Class.forName(RailInfrastructureServer.class.getName()+"$Active");var ac=holder.getDeclaredConstructor(RailInfrastructurePlan.class,checkpoint);ac.setAccessible(true);
            previous=active.put(level,ac.newInstance(plan,cc.newInstance(plan.fingerprint(),false,null)));
        }
        private static InfrastructurePlan.Facility facility(int index,int x){
            var box=new InfrastructurePlan.Footprint(x,Z,x+47,Z+47);
            return new InfrastructurePlan.Facility("f/0/0/port/"+index,new SiteKey(0,0),FacilityKind.PORT,box,Y-1,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,List.of());
        }
        public void close(){
            if(closed)return;closed=true;active.remove(level);MtrNpcPassengers.stopped(level);
            MtrNativeAdapter.simulator(level).ifPresent(simulator->{
                var remove=new DeleteDataRequest();
                for(var stop:plan.stops())if(stop.depot()){
                    long id=MtrNativeAdapter.stableId("depot/"+stop.id());var depot=simulator.depotIdMap.get(id);
                    if(depot!=null)for(long routeId:depot.getRouteIds())remove.addRouteId(routeId);remove.addDepotId(id);
                    simulator.sidings.stream().filter(s->s.containsPos(stop.inside())&&s.containsPos(stop.entrance())).forEach(s->remove.addSidingId(s.getId()));
                }else{remove.addStationId(MtrNativeAdapter.stableId("station/"+stop.id()));simulator.platforms.stream().filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).forEach(p->remove.addPlatformId(p.getId()));}
                plan.links().forEach(link->remove.addRouteId(MtrNativeAdapter.stableId("route/"+link.id())));plan.tracks().forEach(track->remove.addRailId(track.rail().getHexId()));remove.delete(simulator);
            });
            if(previous!=null)active.put(level,previous);society.close();
        }
    }
}
