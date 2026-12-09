package com.huntersandgates.transport.service;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** The original stopped body's checkpoint identity, carried inside its native
 * NBT. This codec owns no body, cargo, ticket, movement or recovery receipt.
 * Authorization still requires the independent original Food/Society owners. */
public final class RegionalVehicleCheckpoint {
    public static final String KEY="huntersgates_regional_vehicle_checkpoint";
    public static final String VEHICLE="huntersgates_vehicle",GENERATION="huntersgates_generation",
            TRIP="huntersgates_trip",ACCIDENT="huntersgates:road_accident";
    private static final String ORIGINAL_FRONT="huntersgates_original_front";
    private static final Set<String> FIELDS=Set.of("schema","vehicle","incident","generation","trip");
    private static final String[] COMPONENTS={"frame","wheels","engine"};
    public record Marker(UUID vehicle,UUID incident,long generation,UUID trip){
        public Marker{
            Objects.requireNonNull(vehicle);Objects.requireNonNull(incident);Objects.requireNonNull(trip);
            if(generation<1)throw new IllegalArgumentException("A native checkpoint requires its original generation");
        }
    }
    public enum Decision { REPLAY, RETAIN, REFUSE }

    public static CompoundTag encode(Marker marker){
        Objects.requireNonNull(marker);var tag=new CompoundTag();tag.putInt("schema",1);
        tag.putUUID("vehicle",marker.vehicle());tag.putUUID("incident",marker.incident());
        tag.putLong("generation",marker.generation());tag.putUUID("trip",marker.trip());return tag;
    }
    public static boolean marked(CompoundTag body){
        return body!=null&&body.getCompound("NeoForgeData").contains(KEY);
    }
    public static Optional<Marker> marker(CompoundTag body){
        if(body==null||!body.contains("NeoForgeData",Tag.TAG_COMPOUND))return Optional.empty();
        var data=body.getCompound("NeoForgeData");
        if(!data.contains(KEY,Tag.TAG_COMPOUND))return Optional.empty();
        var tag=data.getCompound(KEY);
        if(!tag.getAllKeys().equals(FIELDS)||!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=1
                ||!tag.hasUUID("vehicle")||!tag.hasUUID("incident")||!tag.hasUUID("trip")
                ||!tag.contains("generation",Tag.TAG_LONG)||tag.getLong("generation")<1)return Optional.empty();
        return Optional.of(new Marker(tag.getUUID("vehicle"),tag.getUUID("incident"),tag.getLong("generation"),tag.getUUID("trip")));
    }
    /** A complete observed, stopped native body. The original vehicle owner
     * separately authenticates its UUID, component registry and incident. */
    public static boolean complete(CompoundTag body,Marker marker){
        if(body==null||marker==null||body.toString().length()>131_072||body.contains("Passengers")
                ||!marker.equals(marker(body).orElse(null))||!identity(body,marker)||!pose(body)||!finite(body)
                ||!body.getCompound("NeoForgeData").hasUUID(ACCIDENT)
                ||!marker.incident().equals(body.getCompound("NeoForgeData").getUUID(ACCIDENT))
                ||!body.contains("horizontalSpeed",Tag.TAG_FLOAT)||!Float.isFinite(body.getFloat("horizontalSpeed"))
                ||Math.abs(body.getFloat("horizontalSpeed"))>.02f)return false;
        var motion=body.getList("Motion",Tag.TAG_DOUBLE);
        if(motion.getDouble(0)*motion.getDouble(0)+motion.getDouble(2)*motion.getDouble(2)>.0004)return false;
        for(String component:COMPONENTS)
            if(!body.contains(component,Tag.TAG_STRING)||body.getString(component).isBlank())return false;
        for(String attachment:new String[]{"frontAttachment","rearAttachment"})
            if(!body.contains(attachment,Tag.TAG_COMPOUND)||!body.getCompound(attachment).contains("type",Tag.TAG_STRING)
                    ||body.getCompound(attachment).getString("type").isBlank())return false;
        return true;
    }
    private static boolean identity(CompoundTag body,Marker marker){
        if(!body.hasUUID("UUID")||!body.contains("NeoForgeData",Tag.TAG_COMPOUND))return false;
        var data=body.getCompound("NeoForgeData");
        return data.hasUUID(VEHICLE)&&marker.vehicle().equals(data.getUUID(VEHICLE))
                &&data.contains(GENERATION,Tag.TAG_LONG)&&data.getLong(GENERATION)==marker.generation()
                &&(!data.contains(TRIP)||data.hasUUID(TRIP)&&marker.trip().equals(data.getUUID(TRIP)));
    }
    private static boolean pose(CompoundTag body){
        var position=body.getList("Pos",Tag.TAG_DOUBLE);var motion=body.getList("Motion",Tag.TAG_DOUBLE);
        var rotation=body.getList("Rotation",Tag.TAG_FLOAT);
        if(position.size()!=3||motion.size()!=3||rotation.size()!=2)return false;
        for(int i=0;i<3;i++)if(!Double.isFinite(position.getDouble(i))||!Double.isFinite(motion.getDouble(i))
                ||Math.abs(motion.getDouble(i))>10)return false;
        if(Math.abs(position.getDouble(0))>29_999_984||Math.abs(position.getDouble(2))>29_999_984
                ||Math.abs(position.getDouble(1))>20_000_000)return false;
        return Float.isFinite(rotation.getFloat(0))&&Float.isFinite(rotation.getFloat(1));
    }
    private static boolean finite(Tag tag){
        if(tag instanceof net.minecraft.nbt.DoubleTag value)return Double.isFinite(value.getAsDouble());
        if(tag instanceof net.minecraft.nbt.FloatTag value)return Float.isFinite(value.getAsFloat());
        if(tag instanceof CompoundTag compound){for(String key:compound.getAllKeys())if(!finite(compound.get(key)))return false;}
        else if(tag instanceof net.minecraft.nbt.ListTag list){for(Tag value:list)if(!finite(value))return false;}
        return true;
    }
    /** A later genuine entity save must not be rolled back to an earlier
     * Society snapshot. Only absence of the marker identifies an older copy;
     * malformed, foreign or differently versioned markers are conflicts. */
    public static Decision decide(CompoundTag incoming,CompoundTag saved){
        var marker=marker(saved).orElse(null);
        if(marker==null||!complete(saved,marker)||incoming==null||incoming.toString().length()>131_072
                ||incoming.contains("Passengers")||!identity(incoming,marker)||!pose(incoming)||!finite(incoming)
                ||!saved.getUUID("UUID").equals(incoming.getUUID("UUID")))return Decision.REFUSE;
        var data=incoming.getCompound("NeoForgeData");
        if(saved.getCompound("NeoForgeData").contains(TRIP)&&!data.hasUUID(TRIP))return Decision.REFUSE;
        if(data.contains(ACCIDENT)&&(!data.hasUUID(ACCIDENT)||!marker.incident().equals(data.getUUID(ACCIDENT))))return Decision.REFUSE;
        if(marked(incoming))return marker.equals(marker(incoming).orElse(null))&&data.hasUUID(ACCIDENT)
                ?Decision.RETAIN:Decision.REFUSE;
        // Automobile.load invokes onRemoved when an attachment TYPE changes.
        // All three interruption cuts preserve the same native components;
        // no upgrade normalization or inventory-changing replay is needed.
        for(String component:COMPONENTS)
            if(!Objects.equals(saved.get(component),incoming.get(component)))return Decision.REFUSE;
        if(!saved.getCompound("rearAttachment").equals(incoming.getCompound("rearAttachment"))
                ||!Objects.equals(saved.getCompound("frontAttachment").get("type"),incoming.getCompound("frontAttachment").get("type"))
                ||!Objects.equals(saved.getCompound("NeoForgeData").get(ORIGINAL_FRONT),data.get(ORIGINAL_FRONT)))return Decision.REFUSE;
        return Decision.REPLAY;
    }
    // Keep this pure NBT boundary independent of Automobility classes, so
    // ordinary codec/refusal tests do not require optional native mod loading.
    private RegionalVehicleCheckpoint(){}
}
