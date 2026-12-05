package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.CityTerminalNetwork.Row;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TravelBorder;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityPassengerTicketRowsTest {
    private static final Actor PLAYER=new Actor(ActorKind.PLAYER,UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static Route route(String id,String from,String to,Mode mode,long fare) {
        return new Route(id,from,to,mode,0,100,fare,10,1,ServiceStatus.READY,"proof",List.of("cell/0/0"));
    }
    private static List<String> verbs(Row row) {return row.actions().stream().map(a->a.verb()).toList();}
    private static UUID vehicle(TransportState state,String model,String origin) {
        UUID id=UUID.randomUUID();
        state.registerVehicle(new Vehicle(id,new Actor(ActorKind.PUBLIC,new UUID(0,1)),model,origin,
                VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,0,true,Set.of(),0,100,""));
        return id;
    }

    @Test void savedTransferUsesItsCurrentDepartureAndDoesNotMoveMoney() {
        var s=new TransportState();var a=route("road/a","home","hub",Mode.TAXI,5);var b=route("mtr/b","hub","work",Mode.METRO,7);
        s.register(a);s.register(b);
        var ticket=s.book(UUID.randomUUID(),PLAYER,Purpose.PERSONAL,List.of(a,b),0,"");
        UUID vehicle=vehicle(s,"huntersgates:city_taxi","home");
        assertTrue(s.materialize(ticket.id(),vehicle,0));assertTrue(s.arrivePhysical(ticket.id(),vehicle,10));
        var transfer=s.trip(ticket.id());assertEquals(Status.TRANSFER,transfer.status());assertEquals(b.id(),transfer.currentRoute());
        long revision=s.changes();
        var remote=CityPassengerTicketRows.active(transfer,b,"home","Hub","Work","100, 78, 50",true,true,10,"");
        assertEquals(List.of("navigate","cancel_ticket"),verbs(remote));assertEquals("hub",remote.actions().getFirst().target());
        assertTrue(remote.title().contains("leg 2/2"));assertTrue(remote.lines().get(0).contains("Work (destination)"));
        assertTrue(remote.lines().get(1).contains("100, 78, 50"));
        var local=CityPassengerTicketRows.active(transfer,b,"hub","Hub","Work","100, 78, 50",true,false,10,"");
        assertEquals(List.of("board","cancel_ticket"),verbs(local));assertEquals(ticket.id().toString(),local.actions().getFirst().target());
        assertEquals(revision,s.changes());assertEquals(7,s.trip(ticket.id()).refundable());assertEquals(5,s.revenue(0));
        assertTrue(s.cancel(PLAYER,ticket.id(),10));assertEquals(7,s.refund(PLAYER));
        assertTrue(CityPassengerTicketRows.outcome(s.trip(ticket.id()),"Work").actions().isEmpty());
    }

    @Test void restoredTransferRendersTheOriginalTicketAndPreservesItsLedger() {
        var original=new TransportState();var a=route("road/a","home","hub",Mode.TAXI,5);var b=route("mtr/b","hub","work",Mode.METRO,7);
        original.register(a);original.register(b);
        var ticket=original.book(UUID.randomUUID(),PLAYER,Purpose.PERSONAL,List.of(a,b),0,"");
        UUID vehicle=vehicle(original,"huntersgates:city_taxi","home");
        assertTrue(original.materialize(ticket.id(),vehicle,0));assertTrue(original.arrivePhysical(ticket.id(),vehicle,10));
        var saved=TransportCodec.encode(original);
        var restored=TransportCodec.decode(saved);
        var transfer=restored.trip(ticket.id());
        assertEquals(original.trip(ticket.id()),transfer);
        assertEquals(ticket.id(),transfer.id());assertEquals(List.of(a.id(),b.id()),transfer.routes());
        assertEquals(Status.TRANSFER,transfer.status());assertEquals(1,transfer.leg());assertEquals(b.id(),transfer.currentRoute());
        assertEquals(12,transfer.paid());assertEquals(7,transfer.refundable());assertEquals(5,restored.revenue(0));
        assertEquals(0,restored.refund(PLAYER));
        var expected=CityPassengerTicketRows.active(original.trip(ticket.id()),b,"hub","Hub","Work","100, 78, 50",true,false,10,"");
        for(int read=0;read<3;read++) {
            var actual=CityPassengerTicketRows.active(transfer,restored.route(transfer.currentRoute()),"hub","Hub","Work","100, 78, 50",true,false,10,"");
            assertEquals(expected,actual);
            assertEquals(List.of("board","cancel_ticket"),verbs(actual));
            assertTrue(actual.actions().stream().allMatch(action->action.target().equals(ticket.id().toString())));
        }
        assertEquals(saved,TransportCodec.encode(restored),"Opening or refreshing a restored ticket must not change progress or money");
        assertTrue(restored.cancel(PLAYER,ticket.id(),10));assertEquals(7,restored.refund(PLAYER));
        assertEquals(5,restored.revenue(0));assertFalse(restored.cancel(PLAYER,ticket.id(),11));
    }

    @Test void unreadyOrMissingRouteNeverOffersNewBoarding() {
        var s=new TransportState();var a=route("road/a","home","work",Mode.BUS,5);s.register(a);
        var ticket=s.book(UUID.randomUUID(),PLAYER,Purpose.PERSONAL,List.of(a),0,"");
        s.closeRoad("cell/0/0",true);assertFalse(s.available(a));
        assertEquals(List.of("cancel_ticket"),verbs(CityPassengerTicketRows.active(ticket,a,"home","Home","Work","1, 64, 2",s.available(a),false,0,"")));
        assertEquals(List.of("cancel_ticket"),verbs(CityPassengerTicketRows.active(ticket,null,"home","","","",false,false,0,"")));
        assertEquals(List.of("cancel_ticket"),verbs(CityPassengerTicketRows.active(ticket,a,"other","Home","Work","1, 64, 2",true,false,0,"")));
    }

    @Test void unavailableBorderAdmissionShowsTheOwnersReasonWithoutChangingTheTicket() {
        var s=new TransportState();var route=route("road/a","home","work",Mode.BUS,5);s.register(route);
        var ticket=s.book(UUID.randomUUID(),PLAYER,Purpose.PERSONAL,List.of(route),0,"");
        var before=TransportCodec.encode(s);String reason=TravelBorder.denial();
        var row=CityPassengerTicketRows.active(ticket,route,"home","Home","Work","1, 64, 2",false,false,0,reason);
        assertEquals(List.of("cancel_ticket"),verbs(row));
        assertTrue(row.lines().get(2).startsWith(reason));
        assertEquals(before,TransportCodec.encode(s));
    }

    @Test void mismatchedRouteNeverOffersAnUnverifiedBoardingPointOrDirections() {
        var s=new TransportState();var booked=route("road/booked","home","work",Mode.BUS,5);
        var other=route("road/other","elsewhere","work",Mode.TAXI,7);s.register(booked);s.register(other);
        var ticket=s.book(UUID.randomUUID(),PLAYER,Purpose.PERSONAL,List.of(booked),0,"");
        var before=TransportCodec.encode(s);
        var row=CityPassengerTicketRows.active(ticket,other,"home","Elsewhere","Work","999, 64, 999",true,true,0,"");
        assertEquals(List.of("cancel_ticket"),verbs(row));
        assertTrue(row.lines().contains("Saved current route unavailable."));
        assertTrue(row.lines().stream().noneMatch(line->line.contains("999, 64, 999")));
        assertEquals(before,TransportCodec.encode(s));
    }

    @Test void materializedTicketDoesNotAdvertiseCancellationOrArrival() {
        var s=new TransportState();var a=route("road/a","home","work",Mode.BUS,5);s.register(a);
        var ticket=s.book(UUID.randomUUID(),PLAYER,Purpose.PERSONAL,List.of(a),0,"");
        UUID vehicle=vehicle(s,"huntersgates:city_bus","home");assertTrue(s.materialize(ticket.id(),vehicle,0));
        var active=CityPassengerTicketRows.active(s.trip(ticket.id()),a,"home","Home","Work","1, 64, 2",false,false,0,"");
        assertEquals(List.of("board"),verbs(active));assertTrue(active.lines().get(2).contains("arrival not yet recorded"));
        assertTrue(s.arrivePhysical(ticket.id(),vehicle,10));
        var completed=CityPassengerTicketRows.outcome(s.trip(ticket.id()),"Work");
        assertEquals("Recorded arrival",completed.title());assertTrue(completed.actions().isEmpty());
    }

    @Test void materializedPassengerIsNotDirectedBackToDepartureFromAnotherTerminal() {
        var s=new TransportState();var route=route("road/a","home","work",Mode.BUS,5);s.register(route);
        var ticket=s.book(UUID.randomUUID(),PLAYER,Purpose.PERSONAL,List.of(route),0,"");
        UUID vehicle=vehicle(s,"huntersgates:city_bus","home");assertTrue(s.materialize(ticket.id(),vehicle,0));
        var before=TransportCodec.encode(s);
        var row=CityPassengerTicketRows.active(s.trip(ticket.id()),route,"intermediate","Home","Work","1, 64, 2",true,true,1,"");
        assertTrue(row.actions().isEmpty());assertTrue(row.lines().getFirst().contains("Work (destination)"));
        assertTrue(row.lines().get(2).contains("arrival not yet recorded"));
        assertEquals(before,TransportCodec.encode(s));
    }

    @Test void detachedTicketRetainsItsFareAndRequiresBoardingAgain() {
        var s=new TransportState();var route=route("road/a","home","work",Mode.TAXI,5);s.register(route);
        var ticket=s.book(UUID.randomUUID(),PLAYER,Purpose.PERSONAL,List.of(route),0,"");
        UUID vehicle=vehicle(s,"huntersgates:city_taxi","home");assertTrue(s.materialize(ticket.id(),vehicle,0));
        s.physicalProgress(ticket.id(),4);assertTrue(s.dematerialize(ticket.id(),vehicle,4));
        var restored=TransportCodec.decode(TransportCodec.encode(s));
        var detached=restored.trip(ticket.id());assertEquals(Status.TRAVELLING,detached.status());
        assertFalse(detached.materialized());assertNull(detached.vehicle());assertFalse(detached.terminal());
        assertEquals(4,detached.elapsed());assertEquals(5,detached.paid());assertEquals(5,detached.refundable());
        var before=TransportCodec.encode(restored);
        var row=CityPassengerTicketRows.active(detached,restored.route(detached.currentRoute()),"home","Home","Work","1, 64, 2",true,false,4,"");
        assertEquals(List.of("board","cancel_ticket"),verbs(row));
        assertTrue(row.lines().get(2).contains("No vehicle attached; check boarding"));
        assertFalse(row.title().contains("arrival"));assertTrue(CityPassengerTicketRows.recent(restored,PLAYER).isEmpty());
        assertEquals(0,restored.revenue(0));assertEquals(0,restored.refund(PLAYER));
        assertEquals(before,TransportCodec.encode(restored));
    }

    @Test void futureDepartureRetainsTheBoardActionWhileShowingItsSavedCountdown() {
        var s=new TransportState();var route=new Route("road/a","home","work",Mode.BUS,0,100,5,10,10,ServiceStatus.READY,"proof",List.of("cell/0/0"));
        s.register(route);var ticket=s.book(UUID.randomUUID(),PLAYER,Purpose.PERSONAL,List.of(route),3,"");
        assertEquals(10,ticket.departureCycle());var before=TransportCodec.encode(s);
        var waiting=CityPassengerTicketRows.active(ticket,route,"home","Home","Work","1, 64, 2",true,false,4,"");
        assertEquals(List.of("board","cancel_ticket"),verbs(waiting));
        assertTrue(waiting.lines().get(2).contains("Eligible in 6 game seconds"));
        var eligible=CityPassengerTicketRows.active(ticket,route,"home","Home","Work","1, 64, 2",true,false,10,"");
        assertEquals(waiting.actions(),eligible.actions());assertFalse(eligible.lines().get(2).contains("Eligible in"));
        assertEquals(before,TransportCodec.encode(s));
    }

    @Test void recentOutcomesOnlyIncludeThisActorsTerminalPersonalTicketsInStableOrder() {
        var s=new TransportState();var route=route("road/history","home","work",Mode.BUS,5);s.register(route);
        cancelled(s,PLAYER,Purpose.PERSONAL,new UUID(0,40),10);
        var tiedLaterId=cancelled(s,PLAYER,Purpose.PERSONAL,new UUID(0,30),30);
        var tiedEarlierId=cancelled(s,PLAYER,Purpose.PERSONAL,new UUID(0,20),30);
        var arrival=s.book(new UUID(0,10),PLAYER,Purpose.PERSONAL,List.of(route),30,"");
        UUID vehicle=vehicle(s,"huntersgates:city_bus","home");assertTrue(s.materialize(arrival.id(),vehicle,30));
        assertTrue(s.arrivePhysical(arrival.id(),vehicle,40));
        cancelled(s,PLAYER,Purpose.FREIGHT,new UUID(0,50),50);
        cancelled(s,new Actor(ActorKind.PLAYER,new UUID(0,2)),Purpose.PERSONAL,new UUID(0,60),60);
        cancelled(s,new Actor(ActorKind.HUNTER,PLAYER.id()),Purpose.PERSONAL,new UUID(0,70),70);
        s.book(new UUID(0,80),PLAYER,Purpose.PERSONAL,List.of(route),80,"");
        var before=TransportCodec.encode(s);
        var recent=CityPassengerTicketRows.recent(s,PLAYER);
        assertEquals(List.of(arrival.id(),tiedEarlierId.id(),tiedLaterId.id()),recent.stream().map(Trip::id).toList());
        assertEquals("Recorded arrival",CityPassengerTicketRows.outcome(recent.getFirst(),"Work").title());
        assertEquals("Recorded cancellation",CityPassengerTicketRows.outcome(recent.get(1),"Work").title());
        assertEquals(before,TransportCodec.encode(s));
    }

    private static Trip cancelled(TransportState state,Actor actor,Purpose purpose,UUID id,long cycle) {
        var trip=state.book(id,actor,purpose,List.of(state.route("road/history")),cycle,purpose==Purpose.FREIGHT?"parcel":"");
        assertTrue(state.cancel(actor,trip.id(),cycle));return state.trip(id);
    }

    @Test void stalePageIsClampedBeforeQuotesAreGenerated() {
        assertEquals(0,CityPassengerTicketRows.pageStart(7,0));
        assertEquals(0,CityPassengerTicketRows.pageStart(-1,12));
        assertEquals(4,CityPassengerTicketRows.pageStart(25,5));
        assertEquals(6,CityPassengerTicketRows.pageStart(6,12));
        assertEquals(16383,CityPassengerTicketRows.pageStart(16384,20000));
    }
}
