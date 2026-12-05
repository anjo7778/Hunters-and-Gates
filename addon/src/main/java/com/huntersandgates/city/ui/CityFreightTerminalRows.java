package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.CityTerminalNetwork.Action;
import com.huntersandgates.city.ui.CityTerminalNetwork.Row;
import com.huntersandgates.citylife.CityLifeState.Parcel;
import com.huntersandgates.citylife.CityLifeState.ParcelStatus;
import com.huntersandgates.transport.service.TransportService.Quote;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.*;

/** Display the existing freight owners' quotes and saved custody; never advance a shipment. */
final class CityFreightTerminalRows {
    private static final int HISTORY_LIMIT=3;
    private CityFreightTerminalRows(){}

    record AcceptedFare(UUID recipient,long maximum){
        AcceptedFare{
            Objects.requireNonNull(recipient);
            if(maximum<0||maximum>TransportState.MAX_MONEY)throw new IllegalArgumentException("Invalid freight fare");
        }
    }

    static AcceptedFare acceptedFare(String value){
        String[] fields=value.split("\\|",-1);
        if(fields.length!=2)throw new IllegalArgumentException("Refresh the delivery fare");
        return new AcceptedFare(UUID.fromString(fields[0]),Long.parseLong(fields[1]));
    }

    static Row offer(String destination,String address,UUID recipient,Quote quote,boolean holdingItem){
        List<String> lines=new ArrayList<>();
        lines.add(clip(quote.available()?"Up to "+quote.fare()+" gold · "+quote.message():quote.message(),256));
        lines.add(holdingItem?"Send the entire stack currently held in your main hand.":"Hold an item stack before dispatching a delivery.");
        lines.add("Collect the original stack at the destination after arrival.");
        List<Action> actions=quote.available()&&holdingItem
                ?List.of(new Action("Send · up to "+quote.fare()+" gold","freight_send",destination,recipient+"|"+quote.fare())):List.of();
        return new Row(clip("Delivery to "+address,160),lines,actions);
    }

    static List<Parcel> visible(Collection<Parcel> parcels,UUID actor){
        var own=parcels.stream().filter(p->!p.guildOwned()&&(p.sender().equals(actor)||p.recipient().equals(actor))).toList();
        List<Parcel> result=new ArrayList<>(own.stream().filter(p->p.status()!=ParcelStatus.CLAIMED)
                .sorted(Comparator.comparingLong(Parcel::openedCycle).reversed().thenComparing(Parcel::id)).toList());
        result.addAll(own.stream().filter(p->p.status()==ParcelStatus.CLAIMED)
                .sorted(Comparator.comparingLong(Parcel::completedCycle).reversed().thenComparing(Parcel::id))
                .limit(HISTORY_LIMIT).toList());
        return List.copyOf(result);
    }

    static Row parcel(Parcel parcel,Trip trip,UUID actor,String originAddress,String destinationAddress,
                      String collectionAddress,boolean atCollection,boolean directions){
        List<Action> actions=new ArrayList<>();
        boolean own=!parcel.guildOwned()&&(parcel.sender().equals(actor)||parcel.recipient().equals(actor));
        boolean arrived=parcel.status()==ParcelStatus.READY||parcel.status()==ParcelStatus.RETURNED;
        UUID collector=parcel.status()==ParcelStatus.RETURNED?parcel.sender():parcel.recipient();
        boolean matching=trip!=null&&trip.id().equals(parcel.trip())&&trip.purpose()==Purpose.FREIGHT
                &&trip.actor().equals(new Actor(ActorKind.PLAYER,parcel.sender()))&&trip.cargo().equals(parcel.id().toString());
        if(own&&arrived&&!parcel.recovering()&&collector.equals(actor)){
            if(atCollection)actions.add(new Action("Collect parcel","freight_claim",parcel.id().toString(),""));
            else if(directions)actions.add(new Action("Collection directions","navigate",parcel.collectionFacility(),""));
        }
        if(own&&parcel.status()==ParcelStatus.IN_TRANSIT&&!parcel.recovering()&&parcel.sender().equals(actor)
                &&matching&&trip.status()==Status.WAITING&&trip.elapsed()==0&&trip.leg()==0&&!trip.materialized())
            actions.add(new Action("Cancel dispatch","freight_cancel",parcel.id().toString(),""));

        List<String> lines=new ArrayList<>();
        lines.add(clip("From "+originAddress+" → "+destinationAddress,256));
        if(parcel.status()==ParcelStatus.CLAIMED){
            // Ordinary cancellation does not retain its return location after
            // claim. Do not relabel the original destination as a proven pickup.
            lines.add("The original parcel has already been collected.");
        }else if(arrived){
            lines.add(clip("Collect at "+collectionAddress,256));
            lines.add(collector.equals(actor)?"Keep one inventory slot empty for the whole original stack."
                    :parcel.status()==ParcelStatus.RETURNED?"Returned cargo belongs to its original sender.":"Only the designated recipient can collect this parcel.");
        }else{
            lines.add(matching?clip("Paid "+trip.paid()+" gold · unused fare "+trip.refundable()+" · "+label(trip.status().name()),256)
                    :"The original delivery record is awaiting its transport status.");
            lines.add(parcel.recovering()?"Awaiting the original carrier's timed roadside recovery."
                    :"The original stack remains in delivery escrow until arrival or return.");
        }
        return new Row("Parcel · "+label(parcel.status().name())+" · "+parcel.id().toString().substring(0,8),lines,actions);
    }

    private static String label(String value){String text=value.toLowerCase(Locale.ROOT).replace('_',' ');return Character.toUpperCase(text.charAt(0))+text.substring(1);}
    private static String clip(String text,int limit){
        if(text.length()<=limit)return text;
        int end=limit-1;
        if(Character.isHighSurrogate(text.charAt(end-1)))end--;
        return text.substring(0,end)+"…";
    }
}
