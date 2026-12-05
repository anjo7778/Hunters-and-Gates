package com.huntersandgates.city.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.city.ui.CityTerminalNetwork.Row;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityLifeState.Parcel;
import com.huntersandgates.citylife.CityLifeState.ParcelStatus;
import com.huntersandgates.transport.service.TransportService.Quote;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityFreightTerminalRowsTest {
    private static final UUID SENDER=new UUID(0,1),RECIPIENT=new UUID(0,2),OTHER=new UUID(0,3),STRANGER=new UUID(0,4);
    private static final String ORIGIN="f/0/0/freight_terminal/0",DESTINATION="f/0/1/freight_terminal/0";
    private static final String RECOVERY="f/0/0/parking/0",DEPOT="f/0/0/resource_depot/0";

    @Test void emittedRecipientAndFareRoundTripExactlyIncludingZeroAndTheMaximum() {
        for(long fare:List.of(0L,73L,TransportState.MAX_MONEY)) {
            var row=CityFreightTerminalRows.offer(DESTINATION,"Destination depot",RECIPIENT,quote(true,fare,"Direct service"),true);
            assertEquals(1,row.actions().size());var action=row.actions().getFirst();
            assertEquals("freight_send",action.verb());assertEquals(DESTINATION,action.target());
            assertEquals(RECIPIENT+"|"+fare,action.value());
            var accepted=CityFreightTerminalRows.acceptedFare(action.value());
            assertEquals(RECIPIENT,accepted.recipient());assertEquals(fare,accepted.maximum());
            assertTrue(action.label().contains(fare+" gold"));assertWireBounds(row);
        }
    }

    @Test void malformedRecipientsFieldsAndOutOfRangeFaresCannotBecomeAcceptance() {
        for(String value:List.of("",RECIPIENT.toString(),RECIPIENT+"|", "|1", "not-a-uuid|1",
                RECIPIENT+"|1|2",RECIPIENT+"| 1",RECIPIENT+"|1.5",RECIPIENT+"|not-a-fare",
                RECIPIENT+"|-1",RECIPIENT+"|"+(TransportState.MAX_MONEY+1),RECIPIENT+"|9223372036854775808"))
            assertThrows(IllegalArgumentException.class,()->CityFreightTerminalRows.acceptedFare(value),value);
        assertThrows(IllegalArgumentException.class,()->new CityFreightTerminalRows.AcceptedFare(RECIPIENT,-1));
        assertThrows(IllegalArgumentException.class,()->new CityFreightTerminalRows.AcceptedFare(RECIPIENT,TransportState.MAX_MONEY+1));
    }

    @Test void offersExplainWholeStackCustodyAndKeepUnavailableOrEmptyHandsWithinWireBounds() {
        var available=CityFreightTerminalRows.offer(DESTINATION,"Destination depot",RECIPIENT,quote(true,42,"Direct service"),true);
        assertTrue(available.lines().stream().anyMatch(line->line.contains("Up to 42 gold")&&line.contains("Direct service")));
        assertTrue(available.lines().stream().anyMatch(line->line.contains("entire stack")&&line.contains("main hand")));
        assertTrue(available.lines().stream().anyMatch(line->line.contains("original stack")&&line.contains("arrival")));
        var empty=CityFreightTerminalRows.offer(DESTINATION,"Destination depot",RECIPIENT,quote(true,42,"Direct service"),false);
        assertTrue(empty.actions().isEmpty());assertTrue(empty.lines().stream().anyMatch(line->line.contains("Hold an item stack")));
        var unavailable=CityFreightTerminalRows.offer(DESTINATION,"Destination depot",RECIPIENT,quote(false,0,"No verified freight route."),true);
        assertTrue(unavailable.actions().isEmpty());assertTrue(unavailable.lines().contains("No verified freight route."));

        String address="名".repeat(146)+"🗺"+" long address".repeat(20);
        String prefix="Up to 42 gold · ";
        String message="店".repeat(254-prefix.length())+"🧾"+" original route message".repeat(20);
        var clipped=CityFreightTerminalRows.offer(DESTINATION,address,RECIPIENT,quote(true,42,message),true);
        assertEquals(RECIPIENT+"|42",clipped.actions().getFirst().value());
        assertTrue(clipped.title().endsWith("…"));assertTrue(clipped.lines().getFirst().endsWith("…"));
        for(var row:List.of(available,empty,unavailable,clipped))assertWireBounds(row);
    }

    @Test void onlyTheSenderCanCancelAnUnmaterializedUnstartedWaitingDispatch() {
        var state=saved(parcel(10,SENDER,RECIPIENT,ParcelStatus.IN_TRANSIT,3,-1));var parcel=state.parcel(new UUID(0,10));
        String before=CityLifeCodec.encode(state);var waiting=trip(parcel,Status.WAITING,0,0,false);
        var row=project(parcel,waiting,SENDER,true,true);
        assertEquals(List.of("freight_cancel"),verbs(row));assertEquals(parcel.id().toString(),row.actions().getFirst().target());
        assertTrue(row.lines().stream().anyMatch(line->line.contains("Paid 17 gold")&&line.contains("unused fare 17")));
        assertTrue(project(parcel,waiting,RECIPIENT,true,true).actions().isEmpty());
        assertTrue(project(parcel,waiting,OTHER,true,true).actions().isEmpty());
        for(var changed:List.of(trip(parcel,Status.WAITING,0,0,true),trip(parcel,Status.WAITING,1,0,false),
                trip(parcel,Status.WAITING,0,1,false),trip(parcel,Status.TRAVELLING,1,0,false),
                trip(parcel,Status.TRANSFER,0,1,false)))
            assertTrue(project(parcel,changed,SENDER,true,true).actions().isEmpty(),"Attached or progressed cargo must not advertise cancellation");
        assertEquals(before,CityLifeCodec.encode(state));
    }

    @Test void readyCargoOffersLocalCollectionOrDirectionsOnlyToItsRecipient() {
        var state=saved(parcel(11,SENDER,RECIPIENT,ParcelStatus.READY,3,8));var parcel=state.parcel(new UUID(0,11));
        String before=CityLifeCodec.encode(state);
        var local=project(parcel,null,RECIPIENT,true,true);
        assertEquals(List.of("freight_claim"),verbs(local));assertEquals(parcel.id().toString(),local.actions().getFirst().target());
        var remote=project(parcel,null,RECIPIENT,false,true);
        assertEquals(List.of("navigate"),verbs(remote));assertEquals(parcel.collectionFacility(),remote.actions().getFirst().target());
        assertEquals(DESTINATION,remote.actions().getFirst().target());
        assertTrue(project(parcel,null,RECIPIENT,false,false).actions().isEmpty());
        assertTrue(project(parcel,null,SENDER,true,true).actions().isEmpty());
        assertTrue(project(parcel,null,OTHER,true,true).actions().isEmpty());
        var longAddresses=CityFreightTerminalRows.parcel(parcel,null,RECIPIENT,"名".repeat(249)+"🗺 beyond the row", "Destination depot",
                "店".repeat(243)+"🧾 beyond the row",true,true);
        assertWireBounds(longAddresses);assertEquals(local.actions(),longAddresses.actions());
        assertEquals(before,CityLifeCodec.encode(state));
    }

    @Test void returnedCargoBelongsToItsSenderAtTheActualSavedReturnFacility() {
        var ordinary=parcel(12,SENDER,RECIPIENT,ParcelStatus.RETURNED,3,8);
        var recovered=recovery(parcel(13,SENDER,RECIPIENT,ParcelStatus.RETURNED,3,9),RECOVERY);
        var state=saved(ordinary,recovered);String before=CityLifeCodec.encode(state);
        for(var parcel:state.parcels()) {
            String collection=parcel.id().equals(new UUID(0,12))?ORIGIN:RECOVERY;
            assertEquals(collection,parcel.collectionFacility());assertFalse(parcel.recovering());
            var local=project(parcel,null,SENDER,true,true);
            assertEquals(List.of("freight_claim"),verbs(local));assertEquals(parcel.id().toString(),local.actions().getFirst().target());
            var remote=project(parcel,null,SENDER,false,true);
            assertEquals(List.of("navigate"),verbs(remote));assertEquals(collection,remote.actions().getFirst().target());
            var recipient=project(parcel,null,RECIPIENT,true,true);
            assertTrue(recipient.actions().isEmpty());assertTrue(recipient.lines().stream().anyMatch(line->line.contains("original sender")));
        }
        assertEquals(before,CityLifeCodec.encode(state));
    }

    @Test void recoveryAndMismatchedTransportCannotAdvertiseCancellationOrCollection() {
        var state=saved(recovery(parcel(14,SENDER,RECIPIENT,ParcelStatus.IN_TRANSIT,3,-1),null),
                parcel(15,SENDER,RECIPIENT,ParcelStatus.IN_TRANSIT,3,-1));String before=CityLifeCodec.encode(state);
        var interrupted=state.parcel(new UUID(0,14));
        var waiting=project(interrupted,trip(interrupted,Status.WAITING,0,0,false),SENDER,true,true);
        assertTrue(interrupted.recovering());assertTrue(waiting.actions().isEmpty());
        assertTrue(waiting.lines().stream().anyMatch(line->line.contains("roadside recovery")));
        var parcel=state.parcel(new UUID(0,15));var original=trip(parcel,Status.WAITING,0,0,false);
        assertTrue(project(parcel,null,SENDER,true,true).actions().isEmpty());
        for(var mismatch:List.of(identity(original,new UUID(0,99),original.actor(),Purpose.FREIGHT,original.cargo()),
                identity(original,original.id(),new Actor(ActorKind.PLAYER,OTHER),Purpose.FREIGHT,original.cargo()),
                identity(original,original.id(),new Actor(ActorKind.GUILD,SENDER),Purpose.FREIGHT,original.cargo()),
                identity(original,original.id(),original.actor(),Purpose.PERSONAL,original.cargo()),
                identity(original,original.id(),original.actor(),Purpose.FREIGHT,new UUID(0,99).toString()))) {
            var row=project(parcel,mismatch,SENDER,true,true);
            assertTrue(row.actions().isEmpty());assertTrue(row.lines().stream().anyMatch(line->line.contains("awaiting its transport status")));
        }
        assertEquals(before,CityLifeCodec.encode(state));
    }

    @Test void claimedHistoryDoesNotInventWhereAnOrdinaryReturnedParcelWasCollected() {
        var returned=saved(parcel(16,SENDER,RECIPIENT,ParcelStatus.RETURNED,3,8));
        assertEquals(ORIGIN,returned.parcel(new UUID(0,16)).collectionFacility());
        // The existing claim owner clears the stack and changes status; it retains no ordinary-return provenance.
        var encoded=JsonParser.parseString(CityLifeCodec.encode(returned)).getAsJsonObject();
        var claim=encoded.getAsJsonArray("parcels").get(0).getAsJsonObject();
        claim.addProperty("status",ParcelStatus.CLAIMED.name());claim.addProperty("item","");claim.addProperty("completedCycle",9);
        var state=CityLifeCodec.decode(encoded.toString());var parcel=state.parcel(new UUID(0,16));
        assertEquals(DESTINATION,parcel.collectionFacility());String before=CityLifeCodec.encode(state);
        for(UUID actor:List.of(SENDER,RECIPIENT)) {
            var row=project(parcel,null,actor,true,true);
            assertTrue(row.actions().isEmpty());assertTrue(row.lines().stream().anyMatch(line->line.contains("already been collected")));
            assertTrue(row.lines().stream().noneMatch(line->line.startsWith("Collected at ")),
                    "The original destination must not become an invented historical pickup location");
            assertWireBounds(row);
        }
        assertEquals(before,CityLifeCodec.encode(state));
    }

    @Test void visibleParcelsExcludeGuildsAndOtherActorsAndKeepThreeRecentOutcomesInStableOrder() {
        var guildActive=parcel(3,SENDER,SENDER,ParcelStatus.IN_TRANSIT,99,-1);
        guildActive.addProperty("destination",DEPOT);guildActive.addProperty("guildCrystalRank",3);
        var guildClaimed=parcel(4,SENDER,SENDER,ParcelStatus.CLAIMED,99,100);
        guildClaimed.addProperty("destination",DEPOT);guildClaimed.addProperty("guildCrystalRank",3);
        var state=saved(parcel(50,SENDER,RECIPIENT,ParcelStatus.IN_TRANSIT,20,-1),
                parcel(40,OTHER,SENDER,ParcelStatus.READY,20,25),parcel(30,SENDER,RECIPIENT,ParcelStatus.RETURNED,10,15),
                parcel(9,SENDER,RECIPIENT,ParcelStatus.CLAIMED,1,10),parcel(20,OTHER,SENDER,ParcelStatus.CLAIMED,1,30),
                parcel(10,SENDER,RECIPIENT,ParcelStatus.CLAIMED,1,30),parcel(7,SENDER,RECIPIENT,ParcelStatus.CLAIMED,1,40),
                parcel(1,OTHER,STRANGER,ParcelStatus.IN_TRANSIT,99,-1),parcel(2,OTHER,STRANGER,ParcelStatus.CLAIMED,99,100),
                guildActive,guildClaimed);
        String before=CityLifeCodec.encode(state);
        var expected=List.of(new UUID(0,40),new UUID(0,50),new UUID(0,30),new UUID(0,7),new UUID(0,10),new UUID(0,20));
        var reversed=new ArrayList<>(state.parcels());Collections.reverse(reversed);
        for(var input:List.of(state.parcels(),reversed))
            assertEquals(expected,CityFreightTerminalRows.visible(input,SENDER).stream().map(Parcel::id).toList());
        assertTrue(CityFreightTerminalRows.visible(state.parcels(),new UUID(0,1000)).isEmpty());
        for(var parcel:state.parcels())if(parcel.guildOwned())assertTrue(project(parcel,null,SENDER,true,true).actions().isEmpty());
        assertEquals(before,CityLifeCodec.encode(state));
    }

    private static Quote quote(boolean available,long fare,String message) {
        return new Quote(available,message,fare,0,10,List.of());
    }

    private static JsonObject parcel(long id,UUID sender,UUID recipient,ParcelStatus status,long opened,long completed) {
        var row=new JsonObject();row.addProperty("id",new UUID(0,id).toString());
        row.addProperty("sender",sender.toString());row.addProperty("recipient",recipient.toString());
        row.addProperty("origin",ORIGIN);row.addProperty("destination",DESTINATION);row.addProperty("openedCycle",opened);
        row.addProperty("trip",new UUID(1,id).toString());row.addProperty("item",status==ParcelStatus.CLAIMED?"":"{id:\"minecraft:stone\",count:12}");
        row.addProperty("status",status.name());row.addProperty("completedCycle",completed);return row;
    }

    private static JsonObject recovery(JsonObject row,String destination) {
        var recovery=new JsonObject();recovery.addProperty("vehicle",new UUID(2,1).toString());
        recovery.addProperty("incident",new UUID(2,2).toString());recovery.addProperty("generation",1);row.add("recovery",recovery);
        if(destination!=null)row.addProperty("returnFacility",destination);return row;
    }

    private static CityLifeState saved(JsonObject... parcels) {
        var state=new CityLifeState();assertTrue(state.bind("a".repeat(64)));
        assertTrue(state.registerFacility(ORIGIN,"FREIGHT_TERMINAL",0,0,"Origin depot"));
        assertTrue(state.registerFacility(DESTINATION,"FREIGHT_TERMINAL",0,1,"Destination depot"));
        assertTrue(state.registerFacility(RECOVERY,"PARKING",0,0,"Actual recovery terminal"));
        assertTrue(state.registerFacility(DEPOT,"RESOURCE_DEPOT",0,0,"Guild resource depot"));
        var root=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        for(var parcel:parcels)root.getAsJsonArray("parcels").add(parcel);
        return CityLifeCodec.decode(root.toString());
    }

    private static Trip trip(Parcel parcel,Status status,long elapsed,int leg,boolean materialized) {
        return new Trip(parcel.trip(),new Actor(ActorKind.PLAYER,parcel.sender()),Purpose.FREIGHT,parcel.origin(),parcel.destination(),
                List.of("freight/first","freight/second"),leg,status,parcel.openedCycle(),parcel.openedCycle(),
                parcel.openedCycle()+elapsed,elapsed,17,17,materialized?new UUID(2,10):null,parcel.id().toString(),materialized,-1);
    }

    private static Trip identity(Trip original,UUID id,Actor actor,Purpose purpose,String cargo) {
        return new Trip(id,actor,purpose,original.origin(),original.destination(),original.routes(),original.leg(),original.status(),
                original.createdCycle(),original.departureCycle(),original.lastCycle(),original.elapsed(),original.paid(),
                original.refundable(),original.vehicle(),cargo,original.materialized(),original.completedCycle());
    }

    private static Row project(Parcel parcel,Trip trip,UUID actor,boolean atCollection,boolean directions) {
        return CityFreightTerminalRows.parcel(parcel,trip,actor,"Origin depot","Destination depot",
                parcel.collectionFacility().equals(RECOVERY)?"Actual recovery terminal":parcel.collectionFacility().equals(ORIGIN)?"Origin depot":"Destination depot",
                atCollection,directions);
    }

    private static List<String> verbs(Row row){return row.actions().stream().map(action->action.verb()).toList();}

    private static void assertWireBounds(Row row) {
        assertText(row.title(),160);assertTrue(row.lines().size()<=3);assertTrue(row.actions().size()<=3);
        row.lines().forEach(line->assertText(line,256));
        for(var action:row.actions()) {
            assertText(action.label(),48);assertText(action.verb(),32);assertText(action.target(),192);assertText(action.value(),192);
        }
    }

    private static void assertText(String text,int limit) {
        assertTrue(text.length()<=limit,"Terminal text exceeds its wire limit");
        for(int index=0;index<text.length();index++) {
            char character=text.charAt(index);
            if(Character.isHighSurrogate(character)) {
                assertTrue(index+1<text.length()&&Character.isLowSurrogate(text.charAt(index+1)),"Clipping split a surrogate pair");index++;
            }else assertFalse(Character.isLowSurrogate(character),"Text contains an orphaned surrogate");
        }
    }
}
