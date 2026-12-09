package com.huntersandgates.transport.service;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Pure original-NBT controls; they do not claim a native join, independent
 * owner authorization, physical collision, tow, or observed arrival. */
final class RegionalVehicleCheckpointTest {
    private static final UUID VEHICLE=new UUID(0,1),ENTITY=new UUID(0,2),INCIDENT=new UUID(0,3),TRIP=new UUID(0,4);
    private static final RegionalVehicleCheckpoint.Marker MARKER=new RegionalVehicleCheckpoint.Marker(VEHICLE,INCIDENT,3,TRIP);
    private static CompoundTag body(boolean marked){
        var body=new CompoundTag();body.putUUID("UUID",ENTITY);
        body.put("Pos",doubles(9.25,70,-17.5));body.put("Motion",doubles(0,0,0));
        var rotation=new ListTag();rotation.add(FloatTag.valueOf(90));rotation.add(FloatTag.valueOf(0));body.put("Rotation",rotation);
        body.putFloat("horizontalSpeed",0);body.putString("frame","automobility:van");
        body.putString("wheels","automobility:standard");body.putString("engine","automobility:standard");
        var rear=new CompoundTag();rear.putString("type","automobility:none");body.put("rearAttachment",rear);
        var front=new CompoundTag();front.putString("type","huntersgates:city_driver");front.putInt("city_driver_schema",1);body.put("frontAttachment",front);
        var data=new CompoundTag();data.putUUID(RegionalVehicleCheckpoint.VEHICLE,VEHICLE);
        data.putLong(RegionalVehicleCheckpoint.GENERATION,3);data.putUUID(RegionalVehicleCheckpoint.TRIP,TRIP);
        data.putUUID(RegionalVehicleCheckpoint.ACCIDENT,INCIDENT);
        if(marked)data.put(RegionalVehicleCheckpoint.KEY,RegionalVehicleCheckpoint.encode(MARKER));
        body.put("NeoForgeData",data);return body;
    }
    private static ListTag doubles(double... values){var list=new ListTag();for(double value:values)list.add(DoubleTag.valueOf(value));return list;}
    @Test void exactOriginalMarkerAndStoppedPoseSurviveNativeNbtRoundTrip()throws Exception{
        var original=body(true);var copy=TagParser.parseTag(original.toString());
        assertEquals(original,copy);assertEquals(MARKER,RegionalVehicleCheckpoint.marker(copy).orElseThrow());
        assertTrue(RegionalVehicleCheckpoint.complete(copy,MARKER));
        assertEquals(RegionalVehicleCheckpoint.Decision.RETAIN,RegionalVehicleCheckpoint.decide(copy,original));
    }
    @Test void onlyAbsentMarkerMayReplayEarlierPhysicalPosition(){
        var saved=body(true);var incoming=body(false);incoming.put("Pos",doubles(-32.5,69,8.25));
        incoming.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.ACCIDENT);
        var before=incoming.copy();assertEquals(RegionalVehicleCheckpoint.Decision.REPLAY,RegionalVehicleCheckpoint.decide(incoming,saved));
        assertEquals(before,incoming);assertEquals(doubles(9.25,70,-17.5),saved.get("Pos"));
    }
    @Test void matchingMarkerKeepsLaterActualPositionAndNativeState(){
        var saved=body(true);var later=body(true);later.put("Pos",doubles(10.5,69,-18));later.putFloat("horizontalSpeed",.1f);
        later.getCompound("rearAttachment").putInt("originalInventoryRevision",7);var before=later.copy();
        assertEquals(RegionalVehicleCheckpoint.Decision.RETAIN,RegionalVehicleCheckpoint.decide(later,saved));assertEquals(before,later);
    }
    @Test void wrongIncidentGenerationTripVersionOrMarkerTypeNeverCountsAsOlder(){
        var saved=body(true);
        List<Consumer<CompoundTag>> changes=List.of(
                b->b.getCompound("NeoForgeData").getCompound(RegionalVehicleCheckpoint.KEY).putUUID("incident",new UUID(0,5)),
                b->b.getCompound("NeoForgeData").getCompound(RegionalVehicleCheckpoint.KEY).putLong("generation",4),
                b->b.getCompound("NeoForgeData").getCompound(RegionalVehicleCheckpoint.KEY).putUUID("trip",new UUID(0,5)),
                b->b.getCompound("NeoForgeData").getCompound(RegionalVehicleCheckpoint.KEY).putInt("schema",2),
                b->b.getCompound("NeoForgeData").getCompound(RegionalVehicleCheckpoint.KEY).putBoolean("completed",true),
                b->b.getCompound("NeoForgeData").putString(RegionalVehicleCheckpoint.KEY,"unknown"));
        for(var change:changes){var incoming=body(true);change.accept(incoming);var before=incoming.copy();
            assertEquals(RegionalVehicleCheckpoint.Decision.REFUSE,RegionalVehicleCheckpoint.decide(incoming,saved));assertEquals(before,incoming);}
    }
    @Test void fullOriginalIdentityIsRequiredEvenForAValidMarker(){
        for(String key:List.of("UUID",RegionalVehicleCheckpoint.VEHICLE,RegionalVehicleCheckpoint.GENERATION,RegionalVehicleCheckpoint.TRIP)){
            var incoming=body(true);
            if(key.equals("UUID"))incoming.putUUID(key,new UUID(0,9));
            else if(key.equals(RegionalVehicleCheckpoint.GENERATION))incoming.getCompound("NeoForgeData").putLong(key,4);
            else incoming.getCompound("NeoForgeData").putUUID(key,new UUID(0,9));
            assertEquals(RegionalVehicleCheckpoint.Decision.REFUSE,RegionalVehicleCheckpoint.decide(incoming,body(true)));
        }
    }
    @Test void replayNeverChangesAttachmentTypesOrNativeRearInventory(){
        List<Consumer<CompoundTag>> changes=List.of(b->b.putString("frame","automobility:truck"),
                b->b.getCompound("rearAttachment").putString("type","automobility:chest"),
                b->b.getCompound("rearAttachment").put("Items",new ListTag()),
                b->b.getCompound("frontAttachment").putString("type","automobility:plow"),
                b->b.getCompound("NeoForgeData").put("huntersgates_original_front",new CompoundTag()));
        for(var change:changes){var incoming=body(false);change.accept(incoming);
            assertEquals(RegionalVehicleCheckpoint.Decision.REFUSE,RegionalVehicleCheckpoint.decide(incoming,body(true)));}
    }
    @Test void missingNonfiniteMovingOrPassengerSnapshotsAreNotComplete(){
        List<Consumer<CompoundTag>> changes=List.of(b->b.remove("UUID"),b->b.remove("Pos"),
                b->b.put("Pos",doubles(Double.NaN,70,8)),b->b.put("Motion",doubles(0,Double.POSITIVE_INFINITY,0)),
                b->b.put("Pos",doubles(31_000_000,70,8)),b->b.putFloat("horizontalSpeed",.03f),
                b->b.put("Motion",doubles(.03,0,0)),b->b.put("Passengers",new ListTag()),
                b->b.putFloat("verticalSpeed",Float.NaN),b->b.putFloat("boostSpeed",Float.POSITIVE_INFINITY),
                b->b.getCompound("frontAttachment").remove("type"),
                b->b.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.ACCIDENT));
        for(var change:changes){var saved=body(true);change.accept(saved);assertFalse(RegionalVehicleCheckpoint.complete(saved,MARKER));
            assertEquals(RegionalVehicleCheckpoint.Decision.REFUSE,RegionalVehicleCheckpoint.decide(body(false),saved));}
    }
    @Test void cancelledSnapshotMayDetachOnlyItsExactOriginalTrip(){
        var saved=body(true);saved.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.TRIP);
        assertTrue(RegionalVehicleCheckpoint.complete(saved,MARKER));
        assertEquals(RegionalVehicleCheckpoint.Decision.REPLAY,RegionalVehicleCheckpoint.decide(body(false),saved));
        assertEquals(RegionalVehicleCheckpoint.Decision.RETAIN,RegionalVehicleCheckpoint.decide(body(true),saved));
        var foreign=body(false);foreign.getCompound("NeoForgeData").putUUID(RegionalVehicleCheckpoint.TRIP,new UUID(0,9));
        assertEquals(RegionalVehicleCheckpoint.Decision.REFUSE,RegionalVehicleCheckpoint.decide(foreign,saved));
    }
    @Test void aMaterializedCheckpointNeverAcceptsMissingIncomingTripEvenWithMatchingMarker(){
        for(boolean marked:List.of(false,true)){
            var incoming=body(marked);incoming.getCompound("NeoForgeData").remove(RegionalVehicleCheckpoint.TRIP);
            assertEquals(RegionalVehicleCheckpoint.Decision.REFUSE,RegionalVehicleCheckpoint.decide(incoming,body(true)));
        }
    }
}
