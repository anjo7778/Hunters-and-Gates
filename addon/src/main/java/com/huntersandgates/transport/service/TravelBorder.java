package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.phone.PhoneCredentialService;
import net.minecraft.server.level.ServerPlayer;

/** Passenger admission only, never a movement barrier or forced dismount. */
public final class TravelBorder {
    private TravelBorder(){}
    public static boolean crosses(ServerPlayer player,TransportState.Route route){
        if(route==null)return false;
        var plan=InfrastructureServer.planFor(player.server.overworld()).orElse(null);
        var from=plan==null?null:plan.facility(route.origin()).orElse(null);
        var to=plan==null?null:plan.facility(route.destination()).orElse(null);
        return from!=null&&to!=null&&from.countryId()!=to.countryId();
    }
    public static boolean permits(ServerPlayer player,TransportState state,TransportState.Route route){
        if(state==null||route==null)return false;
        // Preserve the established permissive world policy when checks are off.
        if(!state.passportChecks()&&state.options().internationalTravel())return true;
        var plan=InfrastructureServer.planFor(player.server.overworld()).orElse(null);
        var from=plan==null?null:plan.facility(route.origin()).orElse(null);
        var to=plan==null?null:plan.facility(route.destination()).orElse(null);
        if(from==null||to==null)return false;
        if(from.countryId()==to.countryId())return true;
        return TransportState.borderAdmission(state.options().internationalTravel(),state.passportChecks(),
                from.countryId(),to.countryId(),!state.passportChecks()||PhoneCredentialService.carriesPassport(player));
    }
    public static boolean permitsNewBoarding(ServerPlayer player,TransportState state,TransportState.Trip trip){
        return trip!=null&&(trip.purpose()!=TransportState.Purpose.PERSONAL||permits(player,state,state.route(trip.currentRoute())));
    }
    public static String denial(){return "International service unavailable or valid personal passport required. Issue one in ID; unused ticket fares may be cancelled.";}
}
