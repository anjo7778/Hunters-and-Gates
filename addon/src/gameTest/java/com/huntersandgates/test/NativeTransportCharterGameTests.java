package com.huntersandgates.test;

import com.huntersandgates.transport.service.PrivateAirService;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Saved reservation and authentication controls. Native flight movement and
 * rendered door boarding have separate acceptance fixtures. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportCharterGameTests {
    private NativeTransportCharterGameTests(){}
    @GameTest(template="empty",timeoutTicks=100)
    public static void savedExclusiveFlightRejectsForeignPaidPassengersAndWrongAircraft(GameTestHelper helper){
        exercise(helper,ServiceStatus.READY);
    }
    @GameTest(template="empty",timeoutTicks=100)
    public static void provisionedNativeCharterRetainsOriginalPublicServiceAndExclusiveCustody(GameTestHelper helper){
        exercise(helper,ServiceStatus.PROVISIONED);
    }
    private static void exercise(GameTestHelper helper,ServiceStatus status){
        var state=new TransportState();UUID customer=UUID.randomUUID(),guest=UUID.randomUUID(),stranger=UUID.randomUUID();
        UUID ticket=UUID.randomUUID();long nativeId=87654321;
        var direct=route(status==ServiceStatus.PROVISIONED?"mtr/direct/0":"mtr/direct",25,status);
        var charter=route("charter/"+nativeId+"/"+ticket,500,status);
        state.register(direct);state.register(charter);
        helper.assertTrue(state.itinerary(direct.origin(),direct.destination(),0,500,Set.of(Mode.FLIGHT),
                TransportState::publicPassengerRoute,3).equals(List.of(direct)),
                "The registered public itinerary excludes exclusive charter service IDs");
        helper.assertTrue(!TransportState.publicPassengerRoute(charter),"A charter cannot become public itinerary stock");
        var booked=state.book(ticket,new Actor(ActorKind.PLAYER,customer),Purpose.PERSONAL,List.of(charter),0,"");
        var invited=state.book(UUID.randomUUID(),new Actor(ActorKind.PLAYER,guest),Purpose.PERSONAL,List.of(direct),0,"");
        var foreign=state.book(UUID.randomUUID(),new Actor(ActorKind.PLAYER,stranger),Purpose.PERSONAL,List.of(direct),0,"");
        UUID registration=PrivateAirService.recordId(helper.getLevel(),nativeId);
        state.registerVehicle(new Vehicle(registration,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"mtr:airplane_airbus_a320",direct.origin(),
                VehicleStatus.TRAVELLING,registration,null,customer,Long.MAX_VALUE,0,true,Set.of(guest),0,100,"mtr/123/"+nativeId));
        helper.assertTrue(PrivateAirService.guestChangeAllowed(state,customer,ticket,registration,guest,false)
                &&!PrivateAirService.guestChangeAllowed(state,customer,ticket,registration,guest,true)
                &&PrivateAirService.guestChangeAllowed(state,customer,ticket,registration,stranger,true)
                &&!PrivateAirService.guestChangeAllowed(state,stranger,ticket,registration,guest,false)
                &&!PrivateAirService.guestChangeAllowed(state,customer,UUID.randomUUID(),registration,guest,false),
                "An explicit named guest change requires the exact pending charter and correct old membership");
        helper.assertTrue(PrivateAirService.mayBoard(state,booked,nativeId,customer),"The paid charter customer cannot board its exact native aircraft");
        helper.assertTrue(PrivateAirService.mayBoard(state,invited,nativeId,guest),"An invited passenger with a matching paid flight ticket cannot board");
        helper.assertTrue(!PrivateAirService.mayBoard(state,foreign,nativeId,stranger),"A paid public ticket bypassed an exclusive aircraft reservation");
        helper.assertTrue(!PrivateAirService.mayBoard(state,booked,nativeId+1,customer),"A charter ticket boarded a different native fleet ID");
        var nativeNbt=TransportCodec.encode(state);var restored=TransportCodec.decode(nativeNbt);
        helper.assertTrue(nativeNbt.equals(TransportCodec.encode(restored)),"Exact native NBT changed the charter route, renter or named guests");
        helper.assertTrue(!PrivateAirService.mayBoard(restored,restored.trip(foreign.id()),nativeId,stranger)
                &&PrivateAirService.mayBoard(restored,restored.trip(booked.id()),nativeId,customer),"Reload lost the exclusive native passenger boundary");
        helper.assertTrue(restored.cancel(booked.actor(),booked.id(),1)&&restored.refund(booked.actor())==500,"An unused charter did not retain its exact native-wallet refund entitlement");
        helper.assertTrue(PrivateAirService.mayBoard(restored,restored.trip(foreign.id()),nativeId,stranger),"A cancelled charter kept blocking the scheduled public aircraft");
        helper.assertTrue(!PrivateAirService.mayBoard(restored,restored.trip(booked.id()),nativeId,customer),"A cancelled charter still authenticated a passenger");
        helper.assertTrue(!PrivateAirService.guestChangeAllowed(restored,customer,ticket,registration,stranger,true),
                "A cancelled charter cannot grant new boarding permissions");
        helper.assertTrue(state.route(direct.id())==direct&&restored.route(direct.id()).status()==status
                &&restored.route(charter.id()).status()==status,
                "Public classification, native save and exclusive custody preserve both original service statuses");
        helper.succeed();
    }
    private static Route route(String id,long fare,ServiceStatus status){return new Route(id,"f/0/0/airport/0","f/1/1/airport/0",Mode.FLIGHT,0,
            1500,fare,45,1,status,"native-aircraft-fixture",List.of("mtr/direct"));}
}
