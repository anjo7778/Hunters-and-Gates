package com.huntersandgates.test;

import com.huntersandgates.transport.service.MtrNativeAdapter;
import com.huntersandgates.transport.service.NativePlatformArrival;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.mtr.MTR;
import org.mtr.core.data.*;
import org.mtr.core.operation.*;
import org.mtr.core.serializer.JsonReader;
import org.mtr.core.servlet.OperationProcessor;
import org.mtr.core.tool.Utilities;
import org.mtr.libraries.com.google.gson.JsonObject;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;

/** A real native A-B-A circuit with one finite automatic vehicle. The native
 * engine builds every path and performs every stop/reversal/depot return.
 * Synthetic remote rails isolate terminal semantics; this is not coastal-world
 * or rendered boarding evidence. No native clock, vehicle, doors or route are
 * changed after ordinary registration and path generation. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportTerminalArrivalGameTests {
    private static final String BATCH = "huntersgates_native_terminal_arrival";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=7000)
    public static void nativeFerryRecognizesItsFirstFinalPlatformBeforeReturningToItsSiding(GameTestHelper helper) {
        run(helper,TransportMode.BOAT,1_280_000);
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=7000)
    public static void nativeTrainRecognizesItsFirstFinalPlatformBeforeReturningToItsSiding(GameTestHelper helper) {
        run(helper,TransportMode.TRAIN,1_281_000);
    }

    private static void run(GameTestHelper helper,TransportMode mode,int x) {
        var level=helper.getLevel();var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
        int y=160,z=1_280_000;
        Position s1=new Position(x,y,z),s2=s1.offset(32,0,0),a1=s1.offset(64,0,0),a2=a1.offset(32,0,0),
                b1=s1.offset(256,0,0),b2=b1.offset(32,0,0);
        ClientData data=new ClientData();UpdateDataRequest tracks=new UpdateDataRequest(data);
        for(Rail rail:List.of(MtrNativeAdapter.straight(s1,s2,mode,false,true),
                MtrNativeAdapter.straight(s2,a1,mode,false,false),MtrNativeAdapter.straight(a1,a2,mode,true,false),
                MtrNativeAdapter.straight(a2,b1,mode,false,false),MtrNativeAdapter.straight(b1,b2,mode,true,false)))tracks.addRail(rail);
        String key="proof/final_platform/"+mode;long depotId=MtrNativeAdapter.stableId("depot/"+key);
        Platform[] first={null},last={null};boolean[] configured={false},outbound={false},farStop={false},finalStop={false},movingControl={false};
        int[] ticks={0},finalTick={-1};long[] vehicleId={0},departure={-1};
        MTR.sendMessageC2S(OperationProcessor.UPDATE_DATA,level.getServer(),level,tracks,response->{
            first[0]=simulator.platforms.stream().filter(p->p.containsPos(a1)&&p.containsPos(a2)).findFirst().orElseThrow();
            last[0]=simulator.platforms.stream().filter(p->p.containsPos(b1)&&p.containsPos(b2)).findFirst().orElseThrow();
            var existing=simulator.sidings.stream().filter(s->s.containsPos(s1)&&s.containsPos(s2)).findFirst().orElseThrow();
            var siding=new Siding(new JsonReader(Utilities.getJsonObjectFromData(existing)),data);
            siding.setVehicleCars(ObjectArrayList.of(MtrNativeAdapter.car(mode)));siding.setMaxVehicles(1);siding.setUnlimitedVehicles(false);siding.setIsManual(false);
            var a=new Platform(new JsonReader(Utilities.getJsonObjectFromData(first[0])),data);
            var b=new Platform(new JsonReader(Utilities.getJsonObjectFromData(last[0])),data);a.setDwellTime(10000);b.setDwellTime(10000);
            var route=new Route(MtrNativeAdapter.identity(key+"/route",mode),data);
            route.setName("Native finite terminal proof "+mode);
            for(long id:new long[]{a.getId(),b.getId(),a.getId()})route.getRoutePlatforms().add(new RoutePlatformData(id));
            var depot=new Depot(MtrNativeAdapter.identity("depot/"+key,mode),data);
            depot.setName("Native finite terminal depot "+mode);depot.setCorners(s1.offset(-3,-3,-3),s2.offset(3,3,3));
            depot.getRouteIds().add(route.getId());depot.setUseRealTime(false);depot.setRepeatInfinitely(false);
            for(int hour=0;hour<24;hour++)depot.setFrequency(hour,12);
            var request=new UpdateDataRequest(data).addPlatform(a).addPlatform(b).addSiding(siding).addRoute(route).addDepot(depot);
            MTR.sendMessageC2S(OperationProcessor.UPDATE_DATA,level.getServer(),level,request,updated->{
                var generate=new DepotOperationByIds();generate.addDepotId(depotId);
                MTR.sendMessageC2S(OperationProcessor.GENERATE_BY_DEPOT_IDS,level.getServer(),level,generate,null,null);configured[0]=true;
            },UpdateDataResponse.class);
        },UpdateDataResponse.class);
        helper.onEachTick(()->{
            ticks[0]++;var depot=simulator.depotIdMap.get(depotId);
            if(!configured[0]||depot==null||!depot.getLastGeneratedStatus().toString().equals("SUCCESSFUL"))return;
            var fleet=new ArrayList<Vehicle>();for(var siding:depot.savedRails)siding.iterateVehicles(fleet::add);
            helper.assertTrue(fleet.size()<=1,"The finite native circuit may never replace or duplicate its vehicle");
            if(fleet.isEmpty())return;
            Vehicle vehicle=fleet.getFirst();var extra=vehicle.vehicleExtraData;
            if(vehicleId[0]==0)vehicleId[0]=vehicle.getId();
            helper.assertTrue(vehicle.getId()==vehicleId[0],"The complete circuit retains its original native identity");
            if(vehicle.isMoving()){
                helper.assertFalse(NativePlatformArrival.matches(vehicle,first[0])||NativePlatformArrival.matches(vehicle,last[0]),
                        "A moving native vehicle cannot authorize platform arrival");movingControl[0]=true;
            }
            if(!outbound[0]&&vehicle.getIsOnRoute()&&!vehicle.isMoving()&&extra.getThisPlatformId()==first[0].getId()&&extra.getDoorMultiplier()>0){
                helper.assertTrue(NativePlatformArrival.matches(vehicle,first[0]),"Normal initial native platform metadata remains accepted");
                helper.assertFalse(NativePlatformArrival.matches(vehicle,last[0]),"Another actual platform cannot authorize arrival");
                outbound[0]=true;departure[0]=vehicle.getDepartureIndex();
            }
            if(outbound[0]&&!farStop[0]&&extra.getThisPlatformId()==last[0].getId()&&extra.getDoorMultiplier()>0){
                helper.assertTrue(NativePlatformArrival.matches(vehicle,last[0]),"Normal intermediate native platform metadata remains accepted");
                helper.assertFalse(NativePlatformArrival.matches(vehicle,first[0]),"The original platform is not the far platform");farStop[0]=true;
            }
            if(farStop[0]&&!finalStop[0]&&!vehicle.isMoving()&&extra.getThisPlatformId()==0&&extra.getDoorMultiplier()>0){
                helper.assertTrue(vehicle.getIsOnRoute()&&vehicle.getDepartureIndex()==departure[0],"Final alighting belongs to the first actual circuit");
                helper.assertTrue(extra.getNextPlatformId()==0&&extra.getPreviousPlatformId()==first[0].getId(),
                        "Pinned native finite-route metadata retains only the original previous platform at its final stop");
                var facts=Map.of("mode",mode.toString(),"tick",ticks[0],"vehicle",Long.toString(vehicle.getId()),
                        "destination",Long.toString(first[0].getId()),"stop_index",extra.getStopIndex(),"stopping_point",extra.getStoppingPoint(),
                        "native_path",extra.immutablePath.stream().map(p->Map.of("saved_rail",Long.toString(p.getSavedRailBaseId()),
                                "start",p.getStartDistance(),"end",p.getEndDistance(),"dwell",p.getDwellTime(),"stop_index",p.getStopIndex())).toList());
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FINAL_PLATFORM {}",new com.google.gson.Gson().toJson(facts));
                helper.assertTrue(NativePlatformArrival.matches(vehicle,first[0]),"The first real final open-door stop must alight its booked platform before the vehicle returns to its siding");
                helper.assertFalse(NativePlatformArrival.matches(vehicle,last[0]),"The final stop never substitutes another real platform");
                rejectDetachedInconsistencies(helper,vehicle,first[0],last[0]);
                finalStop[0]=true;finalTick[0]=ticks[0];
            }
            if(farStop[0]&&!vehicle.getIsOnRoute()){
                helper.assertTrue(finalStop[0]&&finalTick[0]<ticks[0],"The terminal stop must be recognized before the first native depot return");
                helper.assertFalse(NativePlatformArrival.matches(vehicle,first[0])||NativePlatformArrival.matches(vehicle,last[0]),
                        "An off-route native vehicle at its siding never counts as platform arrival");
                helper.assertTrue(movingControl[0],"The actual circuit must exercise moving rejection");
                helper.assertTrue(level.getChunkSource().getChunkNow(x>>4,z>>4)==null,"Native terminal inspection never loads a remote Minecraft chunk");
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FINAL_PLATFORM_RETURN mode={} vehicle={} first_final_tick={} depot_tick={}",mode,vehicleId[0],finalTick[0],ticks[0]);
                helper.succeed();
            }
        });
    }

    /** Negative policy controls use detached copies of the just-observed native
     * final stop. They never alter the original vehicle, route, clock or fleet.
     * The unmodified copy must pass first so missing native copy state cannot
     * make these rejection checks vacuous. */
    private static void rejectDetachedInconsistencies(GameTestHelper helper,Vehicle original,Platform target,Platform other) {
        Consumer<JsonObject> unchanged=json->{};
        helper.assertTrue(NativePlatformArrival.matches(detached(original,unchanged,unchanged,0),target),
                "An unmodified detached copy retains the actual final native stop");
        int current=Utilities.getIndexFromConditionalList(original.vehicleExtraData.immutablePath,original.vehicleExtraData.getStoppingPoint());
        var mutations=new LinkedHashMap<String,Consumer<JsonObject>>();
        mutations.put("closed doors",json->json.addProperty("doorTarget",false));
        mutations.put("conflicting current platform",json->json.addProperty("thisPlatformId",other.getId()));
        mutations.put("non-final next platform",json->json.addProperty("nextPlatformId",other.getId()));
        mutations.put("non-final current route",json->json.addProperty("thisRouteId",1));
        mutations.put("non-final next route",json->json.addProperty("nextRouteId",1));
        mutations.put("wrong previous platform",json->json.addProperty("previousPlatformId",other.getId()));
        mutations.put("stopping point between native endpoints",json->json.addProperty("stoppingPoint",original.vehicleExtraData.getStoppingPoint()+0.25));
        mutations.put("wrong completed native platform",json->json.getAsJsonArray("path").get(current-1).getAsJsonObject().addProperty("savedRailBaseId",other.getId()));
        mutations.put("no completed platform dwell",json->json.getAsJsonArray("path").get(current-1).getAsJsonObject().addProperty("dwellTime",0));
        mutations.put("wrong completed platform endpoint",json->json.getAsJsonArray("path").get(current-1).getAsJsonObject()
                .add("startPosition",json.getAsJsonArray("path").get(0).getAsJsonObject().get("startPosition").deepCopy()));
        mutations.put("wrong completed stop index",json->json.getAsJsonArray("path").get(current-1).getAsJsonObject().addProperty("stopIndex",0));
        mutations.put("gap after completed platform",json->json.getAsJsonArray("path").get(current).getAsJsonObject()
                .addProperty("startDistance",original.vehicleExtraData.getStoppingPoint()+0.25));
        for(var mutation:mutations.entrySet())helper.assertFalse(NativePlatformArrival.matches(detached(original,mutation.getValue(),unchanged,0),target),
                "Final alighting must reject "+mutation.getKey());
        helper.assertFalse(NativePlatformArrival.matches(detached(original,unchanged,json->json.addProperty("speed",0.001),0),target),
                "Moving native state cannot authorize final alighting even with copied open doors");
        helper.assertFalse(NativePlatformArrival.matches(detached(original,unchanged,json->json.addProperty("railProgress",0),0),target),
                "Off-route native state cannot authorize final alighting even with stale copied metadata");
        helper.assertFalse(NativePlatformArrival.matches(detached(original,unchanged,unchanged,1),target),
                "The live native stop index must agree with the exact outgoing path section");
        helper.assertTrue(NativePlatformArrival.matches(original,target),"Detached rejection controls leave the real original final stop unchanged");
        com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FINAL_PLATFORM_REJECTIONS vehicle={} controls={}",original.getId(),mutations.size()+3);
    }

    private static Vehicle detached(Vehicle original,Consumer<JsonObject> extraMutation,Consumer<JsonObject> movementMutation,int stopIndexOffset) {
        var extraJson=Utilities.getJsonObjectFromData(original.vehicleExtraData);extraMutation.accept(extraJson);
        var extra=new VehicleExtraData(new JsonReader(extraJson));
        // MTR deliberately omits this transient display-cache cursor from its
        // serializer. Copy its observed value only on this detached test object.
        try{var cursor=VehicleExtraData.class.getDeclaredField("stopIndex");cursor.setAccessible(true);
            cursor.setInt(extra,original.vehicleExtraData.getStopIndex()+stopIndexOffset);
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot copy the pinned native stop cursor for rejection controls",error);}
        var movement=Utilities.getJsonObjectFromData(original);movementMutation.accept(movement);
        return new Vehicle(extra,null,new JsonReader(movement),new ClientData());
    }
}
