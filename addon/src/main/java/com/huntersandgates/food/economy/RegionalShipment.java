package com.huntersandgates.food.economy;

import com.huntersandgates.transport.service.BusinessFreightManifest;
import java.util.Objects;
import java.util.UUID;

/** Custody references attached to one original Food shipment. The terminal
 * record is retained until the original transport ticket has been durably
 * retired; it holds no second cargo balance or invoice. */
public record RegionalShipment(FoodEconomy.CitySupplyManifest manifest, RegionalSupplyRoute route,
        UUID driver, UUID receiver, CargoPhase phase, DriverLeg driverLeg, Recovery recovery, Carrier carrier) {
    public enum CargoPhase { TO_ORIGIN, AT_ORIGIN, LOADING, CARRIER, AT_DESTINATION, WITH_RECEIVER, DELIVERED,
        RECOVERY, RELOADING, AT_RETURN_TERMINAL, WITH_RETURN_DRIVER, RETURNED }
    public enum DriverLeg { TO_TRANSFER, TO_TERMINAL, AT_TERMINAL, RETURN_TRANSFER, RETURN_DOCK, HOME }
    public record Carrier(UUID trip,String cargo,String origin,String destination){
        public Carrier {
            Objects.requireNonNull(trip);
            var identity=BusinessFreightManifest.parse(cargo);
            if(!RegionalSupplyRoute.parking(origin)||!RegionalSupplyRoute.parking(destination)||origin.equals(destination)
                    ||identity==null||!trip.equals(identity.tripId()))
                throw new IllegalArgumentException("Invalid regional carrier identity");
        }
    }
    public record Recovery(UUID previousTrip,String previousCargo,String previousOrigin,String previousDestination,
            UUID vehicle,UUID incident,long generation,String terminal){
        public Recovery {
            new Carrier(previousTrip,previousCargo,previousOrigin,previousDestination);
            Objects.requireNonNull(vehicle);Objects.requireNonNull(incident);
            if(generation<1||terminal==null||!terminal.isEmpty()&&!RegionalSupplyRoute.parking(terminal))
                throw new IllegalArgumentException("Invalid original road recovery custody");
        }
        public Carrier predecessor(){return new Carrier(previousTrip,previousCargo,previousOrigin,previousDestination);}
        public Recovery at(String parking){return new Recovery(previousTrip,previousCargo,previousOrigin,previousDestination,vehicle,incident,generation,parking);}
    }
    public RegionalShipment {
        Objects.requireNonNull(manifest);Objects.requireNonNull(route);Objects.requireNonNull(driver);
        Objects.requireNonNull(receiver);Objects.requireNonNull(phase);Objects.requireNonNull(driverLeg);
        if(driver.equals(receiver)||!route.accepts(manifest))throw new IllegalArgumentException("Invalid original regional custody");
        if((phase==CargoPhase.LOADING||phase==CargoPhase.CARRIER||phase==CargoPhase.AT_DESTINATION||phase==CargoPhase.WITH_RECEIVER
                ||phase==CargoPhase.DELIVERED||phase==CargoPhase.RECOVERY||phase==CargoPhase.RELOADING)&&carrier==null)
            throw new IllegalArgumentException("Missing original carrier");
        if(phase==CargoPhase.RECOVERY&&recovery==null)throw new IllegalArgumentException("Missing recovery custody");
        if(phase==CargoPhase.RELOADING&&(recovery==null||recovery.terminal().isEmpty()))
            throw new IllegalArgumentException("Replacement loading requires the observed recovery terminal");
        if(phase==CargoPhase.AT_RETURN_TERMINAL&&(recovery==null||recovery.terminal().isEmpty()||carrier==null))
            throw new IllegalArgumentException("Missing observed return terminal custody");
        if(phase==CargoPhase.TO_ORIGIN&&driverLeg!=DriverLeg.TO_TRANSFER&&driverLeg!=DriverLeg.TO_TERMINAL
                ||(phase==CargoPhase.AT_ORIGIN||phase==CargoPhase.LOADING)&&driverLeg!=DriverLeg.AT_TERMINAL
                ||phase!=CargoPhase.TO_ORIGIN&&driverLeg.ordinal()<DriverLeg.AT_TERMINAL.ordinal()
                ||phase==CargoPhase.WITH_RETURN_DRIVER&&driverLeg.ordinal()<DriverLeg.RETURN_TRANSFER.ordinal())
            throw new IllegalArgumentException("Original driver leg disagrees with cargo custody");
        if(carrier!=null&&(!carrier.destination().equals(route.destinationParking())
                ||!owns(manifest,carrier)))
            throw new IllegalArgumentException("Carrier belongs to another shipment");
        if(recovery!=null&&(!recovery.previousDestination().equals(route.destinationParking())
                ||!owns(manifest,recovery.predecessor())||carrier==null))
            throw new IllegalArgumentException("Recovery belongs to another shipment");
        if((phase==CargoPhase.TO_ORIGIN||phase==CargoPhase.AT_ORIGIN)&&(carrier!=null||recovery!=null))
            throw new IllegalArgumentException("Premature carrier custody");
        if(phase==CargoPhase.LOADING&&recovery!=null)
            throw new IllegalArgumentException("Original loading cannot replace recovery custody");
        if(carrier!=null){
            if(recovery==null){
                var expected=BusinessFreightManifest.from(manifest,carrier.origin(),carrier.destination());
                if(!carrier.origin().equals(route.originParking())||!expected.cargo().equals(carrier.cargo()))
                    throw new IllegalArgumentException("Carrier digest does not bind the original manifest and terminals");
            }else if(carrier.equals(recovery.predecessor())){
                boolean deliveredByTow=recovery.terminal().equals(route.destinationParking())
                        &&(phase==CargoPhase.AT_DESTINATION||phase==CargoPhase.WITH_RECEIVER||phase==CargoPhase.DELIVERED);
                if(!deliveredByTow&&phase!=CargoPhase.RECOVERY&&phase!=CargoPhase.AT_RETURN_TERMINAL
                        &&phase!=CargoPhase.WITH_RETURN_DRIVER&&phase!=CargoPhase.RETURNED)
                    throw new IllegalArgumentException("A failed predecessor cannot resume as its own replacement");
            }else{
                if(recovery.terminal().isEmpty()||!carrier.origin().equals(recovery.terminal()))
                    throw new IllegalArgumentException("Replacement requires the observed recovery terminal");
                var expected=BusinessFreightManifest.fromRecovery(manifest,recovery.previousTrip(),recovery.previousCargo(),
                        recovery.previousOrigin(),recovery.previousDestination(),recovery.vehicle(),recovery.incident(),
                        recovery.generation(),recovery.terminal(),route.destinationParking());
                if(!expected.cargo().equals(carrier.cargo()))
                    throw new IllegalArgumentException("Replacement digest does not bind the exact prior custody");
            }
        }
        if(phase==CargoPhase.RETURNED&&driverLeg!=DriverLeg.HOME)
            throw new IllegalArgumentException("Return requires the original source dock");
    }
    private static boolean owns(FoodEconomy.CitySupplyManifest manifest,Carrier carrier){
        var actual=BusinessFreightManifest.parse(carrier.cargo());
        return actual!=null&&actual.sequence()==manifest.sequence()
                &&actual.payer().equals(BusinessFreightManifest.from(manifest,carrier.origin(),carrier.destination()).payer());
    }
    public boolean ready(){return phase==CargoPhase.DELIVERED&&driverLeg==DriverLeg.HOME;}
    public RegionalShipment with(CargoPhase cargo,DriverLeg leg,Recovery recover,Carrier transport){
        return new RegionalShipment(manifest,route,driver,receiver,cargo,leg,recover,transport);
    }
}
