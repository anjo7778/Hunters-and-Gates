package com.huntersandgates.food;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.FiniteGoodsSupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.economy.FoodFiniteGoodsSource;
import com.huntersandgates.food.economy.RegionalShipment;
import com.huntersandgates.food.economy.RegionalShipment.CargoPhase;
import com.huntersandgates.transport.service.BusinessFreightManifest;
import com.huntersandgates.transport.service.RegionalVehicleCheckpoint;
import com.huntersandgates.transport.service.TransportState;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;

/** Read-only regional recovery authority over independently decoded original
 * owners. This helper owns no state and links no optional native vehicle
 * classes; physical observation and publication stay with the native owner. */
final class RegionalRecoveryCheckpoint {
    private RegionalRecoveryCheckpoint(){}

    /** Original-owner authority shared with the rejection controls. Callers
     * supply independently decoded primary owners, never replacement live
     * state. Native-body shape and marker validation remain in their original
     * vehicle helper, and physical publication remains in the native owner. */
    static Optional<CompoundTag> recoveryBodyCheckpoint(FoodEconomy food,CityLifeState city,TransportState transport,
            FoodEconomy savedFood,CityLifeState savedCity,TransportState savedTransport,
            UUID vehicleId,UUID entityId,long generation){
        try{
            if(food==null||city==null||transport==null||savedFood==null||savedCity==null||savedTransport==null
                    ||vehicleId==null||entityId==null||generation<1)return Optional.empty();
            var vehicle=transport.vehicle(vehicleId);
            if(vehicle==null||!vehicle.equals(savedTransport.vehicle(vehicleId))||!entityId.equals(vehicle.entityId())
                    ||vehicle.owner().kind()!=TransportState.ActorKind.PUBLIC||vehicle.renter()!=null
                    ||!vehicle.model().startsWith("huntersgates:")
                    ||vehicle.status()!=TransportState.VehicleStatus.TRAVELLING&&vehicle.status()!=TransportState.VehicleStatus.PARKED)
                return Optional.empty();
            var snapshot=TagParser.parseTag(vehicle.nativeData());
            var marker=RegionalVehicleCheckpoint.marker(snapshot).orElse(null);
            if(marker==null||!marker.vehicle().equals(vehicleId)||marker.generation()!=generation
                    ||!snapshot.hasUUID("UUID")||!snapshot.getUUID("UUID").equals(entityId)
                    ||!RegionalVehicleCheckpoint.complete(snapshot,marker))return Optional.empty();
            var shipment=checkpointCargo(food,city,transport,savedFood,savedCity,savedTransport,vehicleId);
            var carrier=shipment==null?null:shipment.carrier();
            if(carrier==null||!carrier.trip().equals(marker.trip()))return Optional.empty();
            var incident=city.incident(marker.incident());var savedIncident=savedCity.incident(marker.incident());
            if(incident==null||savedIncident==null||incident.kind()!=CityLifeState.IncidentKind.ROAD_ACCIDENT
                    ||savedIncident.kind()!=incident.kind()||incident.country()!=savedIncident.country()||incident.city()!=savedIncident.city()
                    ||!incident.position().equals(savedIncident.position())||!incident.source().equals("native-vehicle:"+vehicleId)
                    ||!incident.source().equals(savedIncident.source())||incident.nativeResolved()||savedIncident.nativeResolved()
                    ||incident.status()==CityLifeState.IncidentStatus.CLOSED||savedIncident.status()==CityLifeState.IncidentStatus.CLOSED)
                return Optional.empty();
            var ticket=transport.trip(carrier.trip());
            if(ticket==null||!ticket.equals(savedTransport.trip(ticket.id()))||!matches(shipment,ticket)
                    ||!vehicle.garage().equals(ticket.origin()))return Optional.empty();
            var bodyData=snapshot.getCompound("NeoForgeData");
            boolean materialized=!ticket.terminal()&&ticket.materialized()&&vehicleId.equals(ticket.vehicle())
                    &&ticket.id().equals(vehicle.trip())&&vehicle.status()==TransportState.VehicleStatus.TRAVELLING
                    &&bodyData.hasUUID(RegionalVehicleCheckpoint.TRIP)&&ticket.id().equals(bodyData.getUUID(RegionalVehicleCheckpoint.TRIP))
                    &&transport.passengers(vehicleId).equals(List.of(ticket))&&savedTransport.passengers(vehicleId).equals(List.of(ticket));
            boolean cancelled=ticket.status()==TransportState.Status.CANCELLED&&!ticket.materialized()&&ticket.vehicle()==null
                    &&vehicle.trip()==null&&vehicle.status()==TransportState.VehicleStatus.PARKED
                    &&!bodyData.contains(RegionalVehicleCheckpoint.TRIP)
                    &&transport.passengers(vehicleId).isEmpty()&&savedTransport.passengers(vehicleId).isEmpty();
            if(shipment.phase()==CargoPhase.RECOVERY){
                var exact=new RegionalShipment.Recovery(ticket.id(),ticket.cargo(),ticket.origin(),ticket.destination(),
                        vehicleId,marker.incident(),generation,"");
                if(!exact.equals(shipment.recovery())||!materialized&&!cancelled)return Optional.empty();
            }else if(!Set.of(CargoPhase.CARRIER,CargoPhase.AT_DESTINATION).contains(shipment.phase())||!materialized)
                return Optional.empty();
            return Optional.of(snapshot.copy());
        }catch(Exception|LinkageError unavailable){return Optional.empty();}
    }

    static boolean mayClearUnrecordedRecoveryCheckpoint(FoodEconomy food,CityLifeState city,TransportState transport,
            FoodEconomy savedFood,CityLifeState savedCity,TransportState savedTransport,UUID vehicleId,
            RegionalVehicleCheckpoint.Marker marker){
        try{
            if(food==null||city==null||transport==null||savedFood==null||savedCity==null||savedTransport==null
                    ||vehicleId==null||marker==null||!marker.vehicle().equals(vehicleId)||marker.generation()<1)return false;
            var vehicle=transport.vehicle(vehicleId);
            if(vehicle==null||!vehicle.equals(savedTransport.vehicle(vehicleId))
                    ||vehicle.owner().kind()!=TransportState.ActorKind.PUBLIC||vehicle.renter()!=null
                    ||vehicle.status()!=TransportState.VehicleStatus.TRAVELLING||!vehicle.model().startsWith("huntersgates:")
                    ||city.incident(marker.incident())!=null||savedCity.incident(marker.incident())!=null)return false;
            var shipment=checkpointCargo(food,city,transport,savedFood,savedCity,savedTransport,vehicleId);
            var carrier=shipment==null?null:shipment.carrier();
            if(carrier==null||!carrier.trip().equals(marker.trip())
                    ||!Set.of(CargoPhase.CARRIER,CargoPhase.AT_DESTINATION).contains(shipment.phase()))return false;
            // A replacement can still retain its completed predecessor's
            // recovery identity. It cannot clear a marker for that identity.
            if(shipment.recovery()!=null&&shipment.recovery().incident().equals(marker.incident()))return false;
            var ticket=transport.trip(carrier.trip());
            if(ticket==null||!ticket.equals(savedTransport.trip(ticket.id()))||!matches(shipment,ticket)
                    ||ticket.terminal()||!ticket.materialized()||!vehicleId.equals(ticket.vehicle())
                    ||!ticket.id().equals(vehicle.trip())||!vehicle.garage().equals(ticket.origin())
                    ||!transport.passengers(vehicleId).equals(List.of(ticket))||!savedTransport.passengers(vehicleId).equals(List.of(ticket)))return false;
            var snapshot=TagParser.parseTag(vehicle.nativeData());var data=snapshot.getCompound("NeoForgeData");
            return snapshot.hasUUID("UUID")&&snapshot.getUUID("UUID").equals(vehicle.entityId())
                    &&!data.contains(RegionalVehicleCheckpoint.KEY)
                    &&!data.contains(RegionalVehicleCheckpoint.ACCIDENT)
                    &&data.hasUUID(RegionalVehicleCheckpoint.VEHICLE)&&vehicleId.equals(data.getUUID(RegionalVehicleCheckpoint.VEHICLE))
                    &&data.hasUUID(RegionalVehicleCheckpoint.TRIP)&&ticket.id().equals(data.getUUID(RegionalVehicleCheckpoint.TRIP))
                    &&data.contains(RegionalVehicleCheckpoint.GENERATION,Tag.TAG_LONG)&&data.getLong(RegionalVehicleCheckpoint.GENERATION)==marker.generation();
        }catch(Exception|LinkageError unavailable){return false;}
    }

    private static RegionalShipment checkpointCargo(FoodEconomy food,CityLifeState city,TransportState transport,
            FoodEconomy savedFood,CityLifeState savedCity,TransportState savedTransport,UUID vehicle){
        var attachments=recoveryAttachments(food,transport,vehicle);var retained=recoveryAttachments(savedFood,savedTransport,vehicle);
        if(attachments.size()!=1||retained.size()!=1||!attachments.getFirst().equals(retained.getFirst()))return null;
        var shipment=attachments.getFirst();
        return shipment.route().infrastructure().equals(city.infrastructureFingerprint())
                &&city.infrastructureFingerprint().equals(savedCity.infrastructureFingerprint())
                &&food.regionalRoutes().contains(shipment.route())&&savedFood.regionalRoutes().contains(shipment.route())
                &&food.citySupplyEvidence(shipment.manifest())==CitySupplyRecovery.Source.RESERVED
                &&savedFood.citySupplyEvidence(shipment.manifest())==CitySupplyRecovery.Source.RESERVED
                &&received(city,shipment.manifest())==CitySupplyRecovery.Receiver.NOT_APPLIED
                &&received(savedCity,shipment.manifest())==CitySupplyRecovery.Receiver.NOT_APPLIED?shipment:null;
    }

    static CitySupplyRecovery.Receiver received(CityLifeState city,FoodEconomy.CitySupplyManifest manifest){
        return FoodEconomy.cityFood(manifest.commodity())?CitySupplyCoordinator.receiverEvidence(city,CitySupplyCoordinator.receipt(manifest))
                :FiniteGoodsSupplyCoordinator.receiverEvidence(city,FoodFiniteGoodsSource.receipt(manifest));
    }

    static boolean matches(RegionalShipment s,TransportState.Trip trip){
        var carrier=s==null?null:s.carrier();var cargo=carrier==null?null:BusinessFreightManifest.parse(carrier.cargo());
        return cargo!=null&&cargo.matches(trip)&&carrier.origin().equals(trip.origin())&&carrier.destination().equals(trip.destination());
    }

    static List<RegionalShipment> recoveryAttachments(FoodEconomy food,TransportState transport,UUID vehicle){
        return food.regionalShipments().stream().filter(s->{
            if(s.recovery()!=null&&s.recovery().vehicle().equals(vehicle))return true;
            var trip=s.carrier()==null||transport==null?null:transport.trip(s.carrier().trip());
            return trip!=null&&vehicle.equals(trip.vehicle());
        }).toList();
    }
}
