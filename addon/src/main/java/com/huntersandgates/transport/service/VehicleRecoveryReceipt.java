package com.huntersandgates.transport.service;

import java.util.*;
import net.minecraft.nbt.*;

/** Pure typed receipt embedded in the original vehicle's nativeData. Loading
 * an existing checkpoint does not require initializing a native automobile or
 * the recovery service. This type owns no vehicle, payment, cargo or clock. */
final class VehicleRecoveryReceipt {
    private VehicleRecoveryReceipt(){}
    record Job(UUID vehicle, String road, String destination, int country, long paid, long duration,
               long elapsed, long last, long generation, List<String> references, UUID incident,boolean nativeRoad) {
        Job {
            references = List.copyOf(references);
            if (vehicle == null || road == null || !road.matches("[0-9a-f]{64}") || destination == null || destination.length() > 128
                    || country < 0 || country > 31 || paid < 1 || paid > TransportState.MAX_MONEY || duration < 1 || duration > 3600
                    || elapsed < 0 || elapsed > duration || last < 0 || generation < 1 || references.isEmpty() || references.size() > 512
                    || references.stream().anyMatch(s -> s == null || s.length() > 128)) throw new IllegalArgumentException("Invalid saved roadside recovery");
            var nativeRoute=RoadVehicleRoute.nativeReference(references).orElse(null);
            if(nativeRoad&&(nativeRoute==null||nativeRoute.halfWidth()<3||!("native-"+road).equals(nativeRoute.fingerprint()))
                    ||!nativeRoad&&references.stream().anyMatch(ref->ref.startsWith("native-road/")||ref.startsWith("native-surface/")))
                throw new IllegalArgumentException("Invalid saved recovery road owner");
        }
    }
    /** Read-only permission to persist one already observed completed tow
     * over its own earlier funded progress. No conflicting body, route, fee,
     * registration or completed receipt may be replaced. */
    static boolean canCheckpointCompletion(TransportState.Vehicle live,TransportState.Vehicle saved,UUID incident,long generation){
        if(live==null||saved==null||incident==null||generation<1
                ||live.status()!=TransportState.VehicleStatus.STORED
                ||saved.status()!=TransportState.VehicleStatus.RECOVERING
                ||live.trip()!=null||saved.trip()!=null
                ||live.owner().kind()!=TransportState.ActorKind.PUBLIC)return false;
        try{
            // The tow advance changes only status and its embedded progress.
            var sameRegistration=new TransportState.Vehicle(live.id(),live.owner(),live.model(),live.garage(),saved.status(),
                    live.entityId(),live.trip(),live.renter(),live.rentalUntil(),live.purchasePrice(),
                    live.locked(),live.keys(),live.odometer(),live.condition(),saved.nativeData());
            if(!sameRegistration.equals(saved))return false;
            var completeBody=TagParser.parseTag(live.nativeData());var priorBody=TagParser.parseTag(saved.nativeData());
            var complete=decode(completeBody.getCompound("HuntersGatesRecovery"));
            var prior=decode(priorBody.getCompound("HuntersGatesRecovery"));
            if(!live.id().equals(complete.vehicle())||!incident.equals(complete.incident())
                    ||generation!=complete.generation()||complete.elapsed()!=complete.duration()
                    ||!complete.destination().equals(live.garage())
                    ||prior.elapsed()>=prior.duration()||prior.last()>=complete.last())return false;
            if(!prior.equals(new Job(complete.vehicle(),complete.road(),complete.destination(),complete.country(),
                    complete.paid(),complete.duration(),prior.elapsed(),prior.last(),complete.generation(),
                    complete.references(),complete.incident(),complete.nativeRoad())))return false;
            completeBody.remove("HuntersGatesRecovery");priorBody.remove("HuntersGatesRecovery");
            return completeBody.equals(priorBody);
        }catch(Exception malformed){return false;}
    }
    static CompoundTag encode(Job job) {
        var tag = new CompoundTag(); tag.putInt("schema", (job.nativeRoad()?3:1)+(job.incident()==null?0:1)); tag.putUUID("vehicle", job.vehicle()); tag.putString("road", job.road());
        tag.putString("destination", job.destination()); tag.putInt("country", job.country()); tag.putLong("paid", job.paid());
        tag.putLong("duration", job.duration()); tag.putLong("elapsed", job.elapsed()); tag.putLong("last", job.last()); tag.putLong("generation", job.generation());
        if (job.incident() != null) tag.putUUID("incident", job.incident());
        var references = new ListTag(); job.references().forEach(s -> references.add(StringTag.valueOf(s))); tag.put("references", references); return tag;
    }
    static Job decode(CompoundTag tag) {
        var keys = new HashSet<>(Set.of("schema", "vehicle", "road", "destination", "country", "paid", "duration", "elapsed", "last", "generation", "references"));
        int schema = tag.getInt("schema");boolean incident=schema==2||schema==4;if(incident)keys.add("incident");
        if (!tag.getAllKeys().equals(keys)
                || !tag.contains("schema", Tag.TAG_INT) || schema<1||schema>4||incident&&!tag.hasUUID("incident")
                || !tag.hasUUID("vehicle") || !tag.contains("country", Tag.TAG_INT)
                || !tag.contains("road", Tag.TAG_STRING) || !tag.contains("destination", Tag.TAG_STRING) || !tag.contains("references", Tag.TAG_LIST)) throw new IllegalArgumentException("Unknown recovery policy");
        for (String key : List.of("paid", "duration", "elapsed", "last", "generation")) if (!tag.contains(key, Tag.TAG_LONG)) throw new IllegalArgumentException("Invalid recovery clock or payment");
        var raw = (ListTag) tag.get("references"); if (raw == null || raw.size() > 512 || raw.getElementType() != Tag.TAG_STRING) throw new IllegalArgumentException("Invalid recovery route");
        var references = new ArrayList<String>(); for (Tag item : raw) references.add(item.getAsString());
        return new Job(tag.getUUID("vehicle"), tag.getString("road"), tag.getString("destination"), tag.getInt("country"), tag.getLong("paid"), tag.getLong("duration"),
                tag.getLong("elapsed"), tag.getLong("last"), tag.getLong("generation"), references, incident ? tag.getUUID("incident") : null,schema>=3);
    }
}
