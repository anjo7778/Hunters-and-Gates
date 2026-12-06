package com.huntersandgates.city.infrastructure;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.NativeRoadNavigation;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Value/schema and original economic-owner controls; actual native blocks and
 * paid journeys belong to the separate process-level provider proof. */
class NativeParkingEndpointTest {
    static final CityProviderBinding BINDING=new CityProviderBinding("huntersgates:cityworld","pinned-test",9,"minecraft:overworld","c".repeat(64));
    static final String GEOGRAPHY="a".repeat(64),PHYSICAL="b".repeat(64);
    static NativeParkingEndpoint endpoint(int chunkZ){
        int z=chunkZ*16+8;var connector=new ArrayList<NativeParkingEndpoint.Column>();
        for(int x=0;x>=-8;x--)connector.add(new NativeParkingEndpoint.Column(x,z,1120,PHYSICAL));
        var berth=new ArrayList<NativeParkingEndpoint.Column>();
        for(int dz=z-3;dz<=z+3;dz++)for(int x=-11;x<=-5;x++)berth.add(new NativeParkingEndpoint.Column(x,dz,1120,PHYSICAL));
        return new NativeParkingEndpoint(NativeRoadNavigation.providerFingerprint(BINDING),"native/lot/0/"+chunkZ,"native/district/0/0",0,chunkZ,69,new SiteKey(0,0),connector,berth);
    }
    static InfrastructurePlan plan(){return InfrastructurePlan.nativeParking(9,GEOGRAPHY,BINDING,List.of(endpoint(0),endpoint(3)));}
    @Test void exactManifestSeparatesPedestriansAndVehicleBerth(){
        var e=endpoint(0);var f=plan().facility(e.facilityId()).orElseThrow();
        assertEquals(FacilityKind.PARKING,f.kind());assertTrue(f.nativeParking());assertTrue(f.rooms().isEmpty());
        assertEquals(0,f.entrance().getX());assertEquals(-8,e.berth().x());assertEquals(70,f.servicePosition().y);
        assertEquals(f.entrance(),f.terminal());assertEquals(NativeParkingEndpoint.POLICY,f.templateId());
        assertEquals("",plan().roadFingerprint());assertEquals(Optional.of(BINDING),plan().nativeBinding());
    }
    @Test void manifestOrderIsCanonicalAndFrozen(){
        assertEquals(plan().fingerprint(),InfrastructurePlan.nativeParking(9,GEOGRAPHY,BINDING,List.of(endpoint(3),endpoint(0))).fingerprint());
        assertThrows(UnsupportedOperationException.class,()->endpoint(0).connector().clear());
        assertThrows(IllegalArgumentException.class,()->InfrastructurePlan.nativeParking(9,GEOGRAPHY,BINDING,List.of(endpoint(0),endpoint(0))));
        assertThrows(IllegalArgumentException.class,()->InfrastructurePlan.nativeParking(9,GEOGRAPHY,BINDING,List.of(endpoint(0))));
        assertThrows(IllegalStateException.class,()->plan().withGroundGrades(Map.of()));
        assertThrows(IllegalStateException.class,()->plan().withCoastalRejections(List.of()));
        assertThrows(IllegalStateException.class,()->plan().withIslands(List.of(),List.of()));
    }
    @Test void eachMaterialReceiptAndPoliticalSourceAffectsIdentity(){
        var original=endpoint(0);var changed=new ArrayList<>(original.connector());var c=changed.getFirst();
        changed.set(0,new NativeParkingEndpoint.Column(c.x(),c.z(),c.surface16(),"d".repeat(64)));
        var other=new NativeParkingEndpoint(original.providerFingerprint(),original.lotId(),original.district(),0,0,69,original.site(),changed,original.berthFootprint());
        assertNotEquals(original.fingerprint(),other.fingerprint());assertNotEquals(original.facilityId(),other.facilityId());
        assertNotEquals(plan().fingerprint(),InfrastructurePlan.nativeParking(9,"d".repeat(64),BINDING,List.of(original,endpoint(3))).fingerprint());
        var foreign=new CityProviderBinding(BINDING.provider(),BINDING.version(),9,BINDING.dimension(),"e".repeat(64));
        assertThrows(IllegalArgumentException.class,()->InfrastructurePlan.nativeParking(9,GEOGRAPHY,foreign,List.of(original,endpoint(3))));
    }
    @Test void incompleteDisconnectedSteepOrForeignEvidenceCannotBecomeEndpoint(){
        var e=endpoint(0);var shortBerth=e.berthFootprint().subList(0,48);
        assertThrows(IllegalArgumentException.class,()->new NativeParkingEndpoint(e.providerFingerprint(),e.lotId(),e.district(),0,0,69,e.site(),e.connector(),shortBerth));
        var gap=new ArrayList<>(e.connector());gap.remove(3);
        assertThrows(IllegalArgumentException.class,()->new NativeParkingEndpoint(e.providerFingerprint(),e.lotId(),e.district(),0,0,69,e.site(),gap,e.berthFootprint()));
        var steep=new ArrayList<>(e.connector());var c=steep.get(1);steep.set(1,new NativeParkingEndpoint.Column(c.x(),c.z(),1136,PHYSICAL));
        assertThrows(IllegalArgumentException.class,()->new NativeParkingEndpoint(e.providerFingerprint(),e.lotId(),e.district(),0,0,69,e.site(),steep,e.berthFootprint()));
        assertThrows(IllegalArgumentException.class,()->new NativeParkingEndpoint(e.providerFingerprint(),e.lotId(),e.district(),1,0,69,e.site(),e.connector(),e.berthFootprint()));
        assertThrows(IllegalArgumentException.class,()->new NativeParkingEndpoint.Column(2_000_001,0,1120,PHYSICAL));
    }
    @Test void preparedAndCommittedSchemaPreserveTypedSourceWithoutLegacyCompletion(){
        UUID owner=UUID.fromString("e462ef4b-c12d-4858-8904-6d201d646174");var saved=InfrastructureSavedData.prepareNative(plan(),owner);
        var prepared=saved.save(new CompoundTag(),null);assertEquals(3,prepared.getInt("schema"));assertFalse(prepared.contains("completed"));
        var restored=InfrastructureSavedData.load(prepared,null);assertTrue(restored.healthy());assertFalse(restored.nativeCommitted());
        assertEquals(Optional.of(owner),restored.nativeCommissioner());assertEquals(plan().fingerprint(),restored.plan().fingerprint());
        assertFalse(restored.ready(endpoint(0).facilityId()));assertEquals(0,restored.completedChunks());
        assertThrows(IllegalArgumentException.class,()->restored.markComplete(0,0));
        assertThrows(IllegalArgumentException.class,()->InfrastructureSavedData.create(plan()));
        restored.commitNative();restored.commitNative();var committed=InfrastructureSavedData.load(restored.save(new CompoundTag(),null),null);
        assertTrue(committed.nativeCommitted());assertTrue(committed.ready(endpoint(0).facilityId()));assertEquals(0,committed.completedChunks());
    }
    @Test void unknownTamperedAndForeignNativeSavesArePreservedVerbatim(){
        var original=InfrastructureSavedData.prepareNative(plan(),UUID.randomUUID()).save(new CompoundTag(),null);
        var cases=new ArrayList<CompoundTag>();
        var future=original.copy();future.putInt("schema",4);cases.add(future);
        var extra=original.copy();extra.putBoolean("complete",true);cases.add(extra);
        var foreign=original.copy();foreign.getCompound("binding").putString("configuration","d".repeat(64));cases.add(foreign);
        var material=original.copy();((ListTag)((ListTag)material.get("endpoints")).getCompound(0).get("connector")).getCompound(0).putString("physical","d".repeat(64));cases.add(material);
        var truncated=original.copy();truncated.put("endpoints",new ListTag());cases.add(truncated);
        for(var tag:cases){var loaded=InfrastructureSavedData.load(tag,null);assertFalse(loaded.healthy());assertEquals(tag,loaded.save(new CompoundTag(),null));}
    }
    @Test void originalEconomicBootstrapRunsExactlyOnceAcrossAuthorizedRecovery(){
        var city=new CityLifeState();NativeParkingCommissioning.register(city,plan());
        assertEquals(2,city.properties().size());assertEquals(1_000_000,city.publicBalance(0));assertEquals(1_000_000,city.initialCapital());
        assertTrue(city.businesses().isEmpty());assertTrue(city.civilians().isEmpty());assertTrue(city.households().isEmpty());
        String before=CityLifeCodec.encode(city);NativeParkingCommissioning.register(city,plan());assertEquals(before,CityLifeCodec.encode(city));
        var reopened=CityLifeCodec.decode(before);NativeParkingCommissioning.register(reopened,plan());assertEquals(before,CityLifeCodec.encode(reopened));
        NativeParkingCommissioning.requireRegistered(reopened,plan());
        assertThrows(IllegalStateException.class,()->NativeParkingCommissioning.requireRegistered(new CityLifeState(),plan()));
    }
    @Test void partialAuthorizedRegistrationResumesWithoutReplacingAnOwner(){
        var city=new CityLifeState();city.bind(plan().fingerprint());var first=plan().facilities().getFirst();
        city.registerFacility(first.id(),first.kind().name(),first.countryId(),first.cityId(),first.address());
        NativeParkingCommissioning.register(city,plan());assertEquals(1_000_000,city.initialCapital());assertEquals(2,city.properties().size());
        var foreign=new CityLifeState();foreign.bind("f".repeat(64));String before=CityLifeCodec.encode(foreign);
        assertThrows(IllegalStateException.class,()->NativeParkingCommissioning.register(foreign,plan()));assertEquals(before,CityLifeCodec.encode(foreign));
    }
    @Test void legacyConstructorCanonicalAndSchemaTwoStayUnchanged(){
        var facility=new InfrastructurePlan.Facility("f/0/0/parking/0",new SiteKey(0,0),FacilityKind.PARKING,
                new InfrastructurePlan.Footprint(0,0,31,31),69,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,List.of());
        String canonical="huntersgates:infrastructure:1\n9\n"+GEOGRAPHY+"\n"+"e".repeat(64)+"\n"
                +"f/0/0/parking/0|0|0|PARKING|Footprint[minX=0, minZ=0, maxX=31, maxZ=31]|69|north|modern_furnished_v4\n";
        assertEquals("dbdc3ea89581cb4f02032151d816e8d3111b450caa5eaefd63a45650dbdcb4ae",InfrastructurePlan.hash(canonical),"Golden from the unchanged original 60f1a4d compiled owner");
        var legacy=InfrastructurePlan.restore(9,GEOGRAPHY,"e".repeat(64),List.of(facility),List.of(),InfrastructurePlan.hash(canonical));
        assertFalse(legacy.nativePlan());assertFalse(facility.nativeParking());assertEquals(15,facility.entrance().getX());assertEquals(0,facility.entrance().getZ());
        var saved=InfrastructureSavedData.create(legacy);saved.markComplete(0,0);var tag=saved.save(new CompoundTag(),null);
        assertEquals(2,tag.getInt("schema"));assertFalse(tag.contains("source"));assertFalse(tag.contains("binding"));
        var roundtrip=InfrastructureSavedData.load(tag,null);assertTrue(roundtrip.healthy());assertEquals(tag,roundtrip.save(new CompoundTag(),null));
        tag.putInt("schema",1);tag.remove("islands");assertTrue(InfrastructureSavedData.load(tag,null).healthy());
        assertThrows(IllegalArgumentException.class,()->InfrastructurePlan.restore(9,GEOGRAPHY,"e".repeat(64),plan().facilities(),List.of(),plan().fingerprint()));
    }
}
