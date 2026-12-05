package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.CityTerminalNetwork.Action;
import com.huntersandgates.city.ui.CityTerminalNetwork.Row;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.Vehicle;
import java.util.ArrayList;
import java.util.List;

/** Display original owner quotes and rental records; the caller supplies admission and return eligibility. */
final class CityVehicleTerminalRows {
    private CityVehicleTerminalRows(){}

    static Row aircraftSecurity(Vehicle vehicle,long repairQuote){
        boolean quoted=repairQuote>0&&repairQuote<=TransportState.MAX_MONEY;
        List<Action> actions=new ArrayList<>();
        actions.add(new Action(vehicle.locked()?"Unlock":"Lock","vehicle_lock",vehicle.id().toString(),Boolean.toString(!vehicle.locked())));
        if(quoted)actions.add(new Action("Repair · "+repairQuote+" gold","aircraft_repair",vehicle.id().toString(),Long.toString(repairQuote)));
        String payer=switch(vehicle.owner().kind()){
            case GUILD -> "Repairs charge the registered guild treasury.";
            case PLAYER -> "Repairs charge the registered personal owner's gold.";
            default -> "Repairs charge the registered owner account.";
        };
        String repair=quoted?"Quoted repair: "+repairQuote+" gold."
                :repairQuote==0?"The aircraft is already in full native health.":"Aircraft repair is unavailable here.";
        return new Row("Aircraft security and repair",List.of(
                vehicle.locked()?"Locked for the owner, guild crew and named keys":"Unlocked for public use",repair,payer),actions);
    }

    static Row rental(Vehicle vehicle,String storageAddress,long cycle,boolean mayReturn){
        return new Row(clip("Rental · "+vehicle.model(),160),List.of(
                "Paid through society day "+vehicle.rentalUntil()+(cycle>vehicle.rentalUntil()?" · Expired":""),
                clip("Storage: "+storageAddress,256),"Empty all cargo before returning this rental."),
                mayReturn?List.of(new Action("Return rental","vehicle_return",vehicle.id().toString(),"")):List.of());
    }

    private static String clip(String text,int limit){
        if(text.length()<=limit)return text;
        int end=limit-1;
        if(Character.isHighSurrogate(text.charAt(end-1)))end--;
        return text.substring(0,end)+"…";
    }
}
