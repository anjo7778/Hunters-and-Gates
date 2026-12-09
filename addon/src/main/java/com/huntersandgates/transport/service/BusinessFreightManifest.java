package com.huntersandgates.transport.service;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.FoodEconomy;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/** Immutable reference to the original Food cargo; never an item container.
 * Structural validation is also performed when the original trip is restored.
 * Native admission must separately authenticate both original saved owners,
 * the exact endpoint mapping and the actual first-mile handoff. */
public record BusinessFreightManifest(long sequence, UUID payer, String digest) {
    public static final String PREFIX = "food_freight_v1/";

    public BusinessFreightManifest {
        Objects.requireNonNull(payer); Objects.requireNonNull(digest);
        if (sequence < 1 || !digest.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("Invalid original Food freight identity");
    }

    public String cargo() { return PREFIX + sequence + "/" + payer + "/" + digest; }
    public UUID tripId() {
        return UUID.nameUUIDFromBytes(("huntersgates:transport:" + cargo()).getBytes(StandardCharsets.UTF_8));
    }
    public TransportState.Actor actor() { return new TransportState.Actor(TransportState.ActorKind.BUSINESS, payer); }

    public static BusinessFreightManifest parse(String cargo) {
        if (cargo == null || !cargo.startsWith(PREFIX) || cargo.length() > 160) return null;
        try {
            String[] parts = cargo.substring(PREFIX.length()).split("/", -1);
            if (parts.length != 3) return null;
            var manifest = new BusinessFreightManifest(Long.parseLong(parts[0]), UUID.fromString(parts[1]), parts[2]);
            return manifest.cargo().equals(cargo) ? manifest : null;
        } catch (IllegalArgumentException malformed) { return null; }
    }

    public static BusinessFreightManifest from(FoodEconomy.CitySupplyManifest source, String originParking, String destinationParking) {
        Objects.requireNonNull(source);
        TransportState.identifier(originParking); TransportState.identifier(destinationParking);
        if (originParking.equals(destinationParking)) throw new IllegalArgumentException("Freight requires distinct original terminals");
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeUTF(PREFIX); out.writeLong(source.sequence());
                out.writeUTF(source.source()); out.writeUTF(source.destination()); out.writeUTF(source.commodity());
                out.writeInt(source.quantity()); out.writeLong(source.payment());
                out.writeUTF(source.position().dimension()); out.writeInt(source.position().x());
                out.writeInt(source.position().y()); out.writeInt(source.position().z());
                out.writeUTF(originParking); out.writeUTF(destinationParking);
            }
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()));
            return new BusinessFreightManifest(source.sequence(), CityLifeState.businessAccount(source.destination()), digest);
        } catch (IOException | NoSuchAlgorithmException impossible) { throw new IllegalStateException("Cannot bind original Food freight", impossible); }
    }

    /** A new paid native run of the same finite cargo after the exact stopped
     * carrier completed original incident recovery. This binds the cancelled
     * predecessor, not an arbitrary replacement trip or a fresh source debit.
     * The caller must independently prove the native tow and saved custody. */
    public static BusinessFreightManifest fromRecovery(FoodEconomy.CitySupplyManifest source,TransportState.Trip previous,
            UUID vehicle,UUID incident,long generation,String recoveryParking,String destinationParking){
        if(previous==null||previous.status()!=TransportState.Status.CANCELLED||previous.materialized()
                ||previous.vehicle()!=null||previous.refundable()!=0)
            throw new IllegalArgumentException("Invalid original freight recovery predecessor");
        return fromRecovery(source,previous.id(),previous.cargo(),previous.origin(),previous.destination(),
                vehicle,incident,generation,recoveryParking,destinationParking);
    }
    /** Reconstruct from the retained original Food recovery receipt after the
     * Society save has atomically replaced the predecessor ticket. */
    public static BusinessFreightManifest fromRecovery(FoodEconomy.CitySupplyManifest source,UUID previousTrip,String previousCargo,
            String previousOrigin,String previousDestination,UUID vehicle,UUID incident,long generation,
            String recoveryParking,String destinationParking){
        Objects.requireNonNull(source);Objects.requireNonNull(vehicle);Objects.requireNonNull(incident);
        TransportState.identifier(previousOrigin);TransportState.identifier(previousDestination);
        TransportState.identifier(recoveryParking);TransportState.identifier(destinationParking);
        var prior=parse(previousCargo);
        if(prior==null||!prior.tripId().equals(previousTrip)||generation<1||prior.sequence()!=source.sequence()
                ||!prior.payer().equals(CityLifeState.businessAccount(source.destination()))
                ||previousOrigin.equals(previousDestination)||!destinationParking.equals(previousDestination)
                ||recoveryParking.equals(destinationParking))throw new IllegalArgumentException("Invalid original freight recovery receipt");
        try{
            var bytes=new ByteArrayOutputStream();
            try(var out=new DataOutputStream(bytes)){
                out.writeUTF("food_freight_recovery_v1/");
                out.writeUTF(from(source,recoveryParking,destinationParking).cargo());
                out.writeUTF(previousTrip.toString());out.writeUTF(previousCargo);
                out.writeUTF(previousOrigin);out.writeUTF(previousDestination);
                out.writeUTF(vehicle.toString());out.writeUTF(incident.toString());out.writeLong(generation);
            }
            return new BusinessFreightManifest(source.sequence(),prior.payer(),
                    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray())));
        }catch(IOException|NoSuchAlgorithmException impossible){throw new IllegalStateException("Cannot bind original freight recovery",impossible);}
    }

    public boolean matches(TransportState.Trip trip) {
        return trip != null && tripId().equals(trip.id()) && actor().equals(trip.actor())
                && trip.purpose() == TransportState.Purpose.FREIGHT && trip.routes().size() == 1
                && !trip.origin().equals(trip.destination()) && cargo().equals(trip.cargo());
    }
}
