package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.CityTerminalNetwork.Action;
import com.huntersandgates.city.ui.CityTerminalNetwork.Row;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.Actor;
import com.huntersandgates.transport.service.TransportState.Purpose;
import com.huntersandgates.transport.service.TransportState.Route;
import com.huntersandgates.transport.service.TransportState.Status;
import com.huntersandgates.transport.service.TransportState.Trip;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Read-only presentation of the original transport owner's saved passenger ticket. */
final class CityPassengerTicketRows {
    private CityPassengerTicketRows() {}

    static Row active(Trip trip, Route route, String terminal, String from, String to,
                      String boarding, boolean departureAvailable, boolean roadDirections, long now,String unavailableReason) {
        String title="Your ticket · "+label(trip.status().name())+" · leg "+(trip.leg()+1)+"/"+trip.routes().size();
        String fare="Paid "+trip.paid()+" gold · unused "+trip.refundable()+" gold";
        List<Action> actions=new ArrayList<>();
        if(route==null||!route.id().equals(trip.currentRoute())) {
            if(!trip.materialized())actions.add(cancel(trip));
            return new Row(title,List.of("Saved current route unavailable.","Refresh; no boarding point can be verified.",fare),actions);
        }
        boolean here=terminal.equals(route.origin());
        boolean open=departureAvailable&&trip.status()!=Status.DISRUPTED;
        if(here&&(open||trip.materialized()))actions.add(new Action("Board service","board",trip.id().toString(),""));
        else if(!here&&!trip.materialized()&&roadDirections)actions.add(new Action("Directions to departure","navigate",route.origin(),""));
        if(!trip.materialized())actions.add(cancel(trip));
        String next="Next: "+to+(trip.leg()+1==trip.routes().size()?" (destination)":" (transfer)");
        String point="Board: "+from+(boarding.isBlank()?"":" · "+boarding);
        String timing=trip.materialized()?"Vehicle assigned; arrival not yet recorded"
                :!open?(unavailableReason.isBlank()?"Departure unavailable; refresh":unavailableReason)
                :trip.departureCycle()>now?"Eligible in "+(trip.departureCycle()-now)+" game seconds"
                :trip.status()==Status.TRAVELLING?"No vehicle attached; check boarding":"Check boarding at departure";
        return new Row(title+" · "+label(route.mode().name()),List.of(next,point,timing+" · "+fare),actions);
    }

    static Row outcome(Trip trip,String destination) {
        String result=trip.status()==Status.ARRIVED?"Recorded arrival":"Recorded cancellation";
        return new Row(result,List.of("Destination: "+destination,"Original fare "+trip.paid()+" gold",
                trip.status()==Status.ARRIVED?"Journey completed.":"Unused fare refunds use the original account."),List.of());
    }

    static List<Trip> recent(TransportState state,Actor player) {
        return state.trips().stream().filter(t->t.actor().equals(player)&&t.purpose()==Purpose.PERSONAL&&t.terminal())
                .sorted(Comparator.comparingLong(Trip::completedCycle).reversed().thenComparing(Trip::id)).limit(3).toList();
    }

    // Clamp before creating quote placeholders. The network has the same total bound.
    static int pageStart(int requested,int total) {
        return Math.min(Math.max(0,requested),Math.max(0,Math.min(16384,total)-1));
    }

    private static Action cancel(Trip trip) {return new Action("Cancel ticket","cancel_ticket",trip.id().toString(),"");}
    private static String label(String value) {
        String s=value.toLowerCase(Locale.ROOT).replace('_',' ');
        return Character.toUpperCase(s.charAt(0))+s.substring(1);
    }
}
