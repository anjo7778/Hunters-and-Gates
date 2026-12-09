package com.huntersandgates.transport.service;

import com.huntersandgates.transport.roads.NativeStreetCorridor;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Original recovery receipt/codec, with explicit pure pavement observations.
 * Native pickup, loaded-only provider reads and funded response are separate
 * runtime requirements; a decoded receipt cannot manufacture those proofs. */
final class VehicleRecoveryReceiptTest {
    private static final String PROVIDER="a".repeat(64),DESTINATION="native-parking/"+"b".repeat(64);
    private static RoadVehicleRoute.Path path(int width){
        var evidence=NativeStreetCorridor.inspect(List.of(new NativeStreetStrip.Point(0,0),new NativeStreetStrip.Point(40,0)),width,
                (x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,64*16));
        return RoadVehicleRoute.observed(PROVIDER,evidence,width).orElseThrow();
    }
    private static VehicleRecoveryReceipt.Job nativeJob(UUID incident){
        var path=path(3);
        return new VehicleRecoveryReceipt.Job(new UUID(0,1),path.sourceFingerprint(),DESTINATION,0,42,14,3,100,2,path.references(),incident,true);
    }
    @Test void nativeIncidentReceiptRoundTripsExactSourceSurfaceAndOriginalGeneration(){
        var job=nativeJob(new UUID(0,3));var encoded=VehicleRecoveryReceipt.encode(job);
        assertEquals(4,encoded.getInt("schema"));assertEquals(job,VehicleRecoveryReceipt.decode(encoded));
        var descriptor=RoadVehicleRoute.nativeReference(job.references()).orElseThrow();
        assertEquals(PROVIDER,descriptor.providerFingerprint());assertEquals("native-"+job.road(),descriptor.fingerprint());
        assertEquals(2,VehicleRecoveryReceipt.decode(encoded.copy()).generation());
        assertEquals(3,VehicleRecoveryReceipt.decode(encoded.copy()).elapsed());
        assertEquals(14,VehicleRecoveryReceipt.decode(encoded.copy()).duration());
        assertEquals(encoded,VehicleRecoveryReceipt.encode(VehicleRecoveryReceipt.decode(encoded.copy())));
    }
    @Test void existingConstructedRoadReceiptSchemasRemainExact(){
        for(UUID incident:new UUID[]{null,new UUID(0,3)}){
            var job=new VehicleRecoveryReceipt.Job(new UUID(0,1),"c".repeat(64),"f/0/0/parking/0",0,42,14,0,100,2,
                    List.of("cell/0/0","point/0/0/0","point/1/40/0"),incident,false);
            var encoded=VehicleRecoveryReceipt.encode(job);assertEquals(incident==null?1:2,encoded.getInt("schema"));
            assertEquals(job,VehicleRecoveryReceipt.decode(encoded));
        }
        var personal=nativeJob(null);assertEquals(3,VehicleRecoveryReceipt.encode(personal).getInt("schema"));
        assertEquals(personal,VehicleRecoveryReceipt.decode(VehicleRecoveryReceipt.encode(personal)));
    }
    @Test void backendDowngradeUnknownVersionAndChangedSurfaceCannotReuseNativeReceipt(){
        var original=VehicleRecoveryReceipt.encode(nativeJob(new UUID(0,3)));
        var downgraded=original.copy();downgraded.putInt("schema",2);
        assertThrows(IllegalArgumentException.class,()->VehicleRecoveryReceipt.decode(downgraded));
        var unknown=original.copy();unknown.putInt("schema",5);
        assertThrows(IllegalArgumentException.class,()->VehicleRecoveryReceipt.decode(unknown));
        var changed=original.copy();changed.putString("road","d".repeat(64));
        assertThrows(IllegalArgumentException.class,()->VehicleRecoveryReceipt.decode(changed));
        var missing=original.copy();missing.remove("incident");
        assertThrows(IllegalArgumentException.class,()->VehicleRecoveryReceipt.decode(missing));
        var foreign=original.copy();foreign.putBoolean("completed",true);
        assertThrows(IllegalArgumentException.class,()->VehicleRecoveryReceipt.decode(foreign));
        var broken=original.copy();broken.getList("references",Tag.TAG_STRING).removeLast();
        assertThrows(IllegalArgumentException.class,()->VehicleRecoveryReceipt.decode(broken));
    }
    private static TransportState.Vehicle recoveryVehicle(VehicleRecoveryReceipt.Job job,TransportState.VehicleStatus status,int attachment){
        var body=new CompoundTag();body.putInt("declaredAttachment",attachment);
        body.put("HuntersGatesRecovery",VehicleRecoveryReceipt.encode(job));
        return new TransportState.Vehicle(job.vehicle(),new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,8)),
                "huntersgates:freight_truck",job.destination(),status,new UUID(0,9),null,null,-1,0,true,Set.of(),42,90,body.toString());
    }
    private static VehicleRecoveryReceipt.Job progress(VehicleRecoveryReceipt.Job job,long elapsed,long last,long paid,UUID incident){
        return new VehicleRecoveryReceipt.Job(job.vehicle(),job.road(),job.destination(),job.country(),paid,job.duration(),
                elapsed,last,job.generation(),job.references(),incident,job.nativeRoad());
    }
    @Test void onlyEarlierProgressOfTheExactFundedTowMayBeCheckpointedBeforeFoodHandoff(){
        var pending=nativeJob(new UUID(0,3));var complete=progress(pending,pending.duration(),120,pending.paid(),pending.incident());
        var live=recoveryVehicle(complete,TransportState.VehicleStatus.STORED,7);
        var saved=recoveryVehicle(pending,TransportState.VehicleStatus.RECOVERING,7);
        assertTrue(VehicleRecoveryReceipt.canCheckpointCompletion(live,saved,pending.incident(),pending.generation()));
        assertFalse(VehicleRecoveryReceipt.canCheckpointCompletion(live,null,pending.incident(),pending.generation()));
        assertFalse(VehicleRecoveryReceipt.canCheckpointCompletion(live,live,pending.incident(),pending.generation()));
        assertFalse(VehicleRecoveryReceipt.canCheckpointCompletion(live,recoveryVehicle(pending,TransportState.VehicleStatus.PARKED,7),pending.incident(),pending.generation()));
        assertFalse(VehicleRecoveryReceipt.canCheckpointCompletion(live,recoveryVehicle(pending,TransportState.VehicleStatus.RECOVERING,8),pending.incident(),pending.generation()));
        assertFalse(VehicleRecoveryReceipt.canCheckpointCompletion(live,saved,new UUID(0,4),pending.generation()));
        assertFalse(VehicleRecoveryReceipt.canCheckpointCompletion(live,saved,pending.incident(),pending.generation()+1));
        for(var conflict:List.of(progress(pending,3,100,43,pending.incident()),
                progress(pending,3,100,42,new UUID(0,4)),progress(pending,3,120,42,pending.incident()),
                progress(pending,14,100,42,pending.incident()))){
            assertFalse(VehicleRecoveryReceipt.canCheckpointCompletion(live,recoveryVehicle(conflict,TransportState.VehicleStatus.RECOVERING,7),
                    pending.incident(),pending.generation()));
        }
        assertFalse(VehicleRecoveryReceipt.canCheckpointCompletion(recoveryVehicle(pending,TransportState.VehicleStatus.STORED,7),
                saved,pending.incident(),pending.generation()));
    }
    @Test void narrowOrUnmeasuredNativeRoutesCannotAuthorizeSavedRecovery(){
        var narrow=path(2);
        assertThrows(IllegalArgumentException.class,()->new VehicleRecoveryReceipt.Job(new UUID(0,1),narrow.sourceFingerprint(),DESTINATION,
                0,42,14,0,100,2,narrow.references(),new UUID(0,3),true));
        assertThrows(IllegalArgumentException.class,()->new VehicleRecoveryReceipt.Job(new UUID(0,1),"c".repeat(64),DESTINATION,
                0,42,14,0,100,2,List.of("cell/0/0","point/0/0/0","point/1/40/0"),new UUID(0,3),true));
        var original=nativeJob(new UUID(0,3));
        assertThrows(IllegalArgumentException.class,()->new VehicleRecoveryReceipt.Job(original.vehicle(),original.road(),DESTINATION,
                0,42,14,15,100,2,original.references(),original.incident(),true));
    }
}
