package com.huntersandgates.city.infrastructure;

import com.huntersandgates.citylife.*;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.NativeRoadNavigation;
import com.huntersandgates.worldgen.provider.CityGenerationProvider.Retail;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeStorefrontTest {
    private static final String PHYSICAL="b".repeat(64);
    static NativeStorefrontEndpoint endpoint(int chunk){
        int doorX=chunk*16+2;
        var columns=new ArrayList<NativeParkingEndpoint.Column>();
        for(int x=doorX-1;x>=chunk*16-1;x--)columns.add(new NativeParkingEndpoint.Column(x,8,1120,PHYSICAL));
        return new NativeStorefrontEndpoint(NativeRoadNavigation.providerFingerprint(NativeParkingEndpointTest.BINDING),
                "native/lot/"+chunk+"/0","native/district/0/0",chunk,0,69,new SiteKey(0,0),
                new Retail("CORNER_SHOP","GREENGROCER"),new BlockPos(doorX,70,8),Direction.WEST,PHYSICAL,
                new NativeParkingEndpoint.Column(doorX+1,8,1120,PHYSICAL),columns);
    }
    private static NativeStorefrontSavedData prepared(){
        var data=NativeStorefrontSavedData.create(NativeParkingEndpointTest.BINDING,NativeParkingEndpointTest.plan().fingerprint());
        data.prepare(endpoint(3),UUID.fromString("e462ef4b-c12d-4858-8904-6d201d646174"));return data;
    }
    @Test void catalogueKeepsOriginalParkingRootAndAddsOnlyGroundFloorRetail(){
        var root=NativeParkingEndpointTest.plan();var e=endpoint(3);var view=root.withStorefronts(List.of(e));var f=view.facility(e.facilityId()).orElseThrow();
        assertSame(root,view.nativeRoot());assertEquals(root.fingerprint(),view.fingerprint());assertEquals(2,root.facilities().size());assertEquals(3,view.facilities().size());
        assertEquals(FacilityKind.SHOP,f.kind());assertTrue(f.nativeStorefront());assertFalse(f.nativeParking());assertEquals(e.entrance(),f.terminal());
        assertEquals(69,f.minimumY());assertEquals(73,f.maximumY());assertTrue(f.publicPassage(e.entrance()));
        assertTrue(view.at(e.door().getX(),70,8).isPresent());assertTrue(view.at(e.door().getX(),80,8).isEmpty());
        assertThrows(IllegalArgumentException.class,()->InfrastructureSavedData.prepareNative(view,UUID.randomUUID()));
        var saved=InfrastructureSavedData.prepareNative(root,UUID.randomUUID()).save(new CompoundTag(),null);
        assertEquals(3,saved.getInt("schema"));assertEquals(2,saved.getList("endpoints",Tag.TAG_COMPOUND).size());
    }
    @Test void catalogueCannotContainDuplicateOverlappingOrForeignStorefronts(){
        var root=NativeParkingEndpointTest.plan();
        assertThrows(IllegalArgumentException.class,()->root.withStorefronts(List.of(endpoint(3),endpoint(3))));
        assertThrows(IllegalArgumentException.class,()->root.withStorefronts(List.of(endpoint(0))));
        var e=endpoint(3);
        var foreign=new NativeStorefrontEndpoint("a".repeat(64),e.lotId(),e.district(),e.chunkX(),e.chunkZ(),e.streetHint(),e.site(),e.retail(),e.door(),e.outward(),e.facadeFingerprint(),e.inside(),e.connector());
        assertThrows(IllegalArgumentException.class,()->root.withStorefronts(List.of(foreign)));
    }
    @Test void doorwayChangesCannotMintANewBusinessIdentity(){
        var e=endpoint(3);
        var changed=new NativeStorefrontEndpoint(e.providerFingerprint(),e.lotId(),e.district(),e.chunkX(),e.chunkZ(),e.streetHint(),e.site(),e.retail(),e.door(),e.outward(),"d".repeat(64),e.inside(),e.connector());
        assertEquals(e.facilityId(),changed.facilityId());assertNotEquals(e.fingerprint(),changed.fingerprint());
        var data=prepared();var before=data.save(new CompoundTag(),null);
        assertThrows(IllegalArgumentException.class,()->data.prepare(changed,UUID.randomUUID()));
        assertEquals(before,data.save(new CompoundTag(),null));
    }
    @Test void preparedAndCommittedReceiptsRoundTripWithoutEconomicData(){
        var data=prepared();var actor=data.entry(endpoint(3).facilityId()).commissioner();var tag=data.save(new CompoundTag(),null);
        assertFalse(tag.contains("cash"));var read=NativeStorefrontSavedData.load(tag,null);assertTrue(read.healthy());assertEquals(tag,read.save(new CompoundTag(),null));
        assertFalse(read.entry(endpoint(3).facilityId()).committed());read.commit(endpoint(3).facilityId());read.commit(endpoint(3).facilityId());
        assertTrue(read.entry(endpoint(3).facilityId()).committed());assertEquals(actor,read.entry(endpoint(3).facilityId()).commissioner());
        assertTrue(read.extendsReceipt(data));assertFalse(data.extendsReceipt(read));
        var hash=read.fingerprint();read.prepare(endpoint(4),actor);assertNotEquals(hash,read.fingerprint());assertTrue(read.extendsReceipt(data));
    }
    @Test void malformedAndFutureReceiptsArePreservedVerbatim(){
        var original=prepared().save(new CompoundTag(),null);var cases=new ArrayList<CompoundTag>();
        var future=original.copy();future.putInt("schema",2);cases.add(future);
        var unknown=original.copy();unknown.putBoolean("ready",true);cases.add(unknown);
        var foreign=original.copy();foreign.getCompound("binding").putString("configuration","d".repeat(64));cases.add(foreign);
        var tampered=original.copy();tampered.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).putString("facade","e".repeat(64));cases.add(tampered);
        var flag=original.copy();flag.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).putByte("committed",(byte)2);cases.add(flag);
        var duplicate=original.copy();var list=duplicate.getList("storefronts",Tag.TAG_COMPOUND);list.add(list.getCompound(0).copy());cases.add(duplicate);
        for(var tag:cases){var loaded=NativeStorefrontSavedData.load(tag,null);assertFalse(loaded.healthy());assertEquals(tag,loaded.save(new CompoundTag(),null));}
    }
    @Test void invalidStandingColumnsAndMissingRoadBoundaryCannotAuthorizeAStore(){
        var e=endpoint(3);var gap=new ArrayList<>(e.connector());gap.remove(1);
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint(e.providerFingerprint(),e.lotId(),e.district(),3,0,69,e.site(),e.retail(),e.door(),e.outward(),e.facadeFingerprint(),e.inside(),gap));
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint(e.providerFingerprint(),e.lotId(),e.district(),3,0,69,e.site(),e.retail(),e.door().above(9),e.outward(),e.facadeFingerprint(),e.inside(),e.connector()));
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint(e.providerFingerprint(),e.lotId(),e.district(),3,0,69,e.site(),e.retail(),e.door(),Direction.UP,e.facadeFingerprint(),e.inside(),e.connector()));
    }
    @Test void storefrontOnlyRootDoesNotRequireOrInventParking(){
        var root=InfrastructurePlan.nativeStorefrontBase(9,NativeParkingEndpointTest.GEOGRAPHY,NativeParkingEndpointTest.BINDING);
        var saved=InfrastructureSavedData.prepareNative(root,UUID.randomUUID());saved.commitNative();var tag=saved.save(new CompoundTag(),null);
        assertEquals(4,tag.getInt("schema"));assertTrue(root.facilities().isEmpty());assertTrue(root.nativeStorefrontBase());
        var read=InfrastructureSavedData.load(tag,null);assertTrue(read.healthy());assertTrue(read.nativeCommitted());assertEquals(root.fingerprint(),read.plan().fingerprint());
        var city=new CityLifeState();NativeParkingCommissioning.register(city,root);assertEquals(0,city.initialCapital());assertEquals(0,city.totalGold());
        var f=root.withStorefronts(List.of(endpoint(3))).facilities().getFirst();NativeStorefrontRegistration.registerCity(city,f);
        assertEquals(1_000_000,city.initialCapital());assertEquals(1_000_000,city.totalGold());assertEquals(1,city.businesses().size());
        assertEquals(1,CityLifeCodec.decode(CityLifeCodec.encode(city)).businesses().size());
    }
    @Test void aNativeOneBlockStepIsBoundedAndADoorAtTheRoadBoundaryNeedsNoInventedWalkway(){
        var e=endpoint(3);var step=new ArrayList<>(e.connector());var last=step.getLast();
        step.set(step.size()-1,new NativeParkingEndpoint.Column(last.x(),last.z(),last.surface16()-16,PHYSICAL));
        assertDoesNotThrow(()->new NativeStorefrontEndpoint(e.providerFingerprint(),e.lotId(),e.district(),3,0,69,e.site(),e.retail(),e.door(),e.outward(),e.facadeFingerprint(),e.inside(),step));
        step.set(step.size()-1,new NativeParkingEndpoint.Column(last.x(),last.z(),last.surface16()-17,PHYSICAL));
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint(e.providerFingerprint(),e.lotId(),e.district(),3,0,69,e.site(),e.retail(),e.door(),e.outward(),e.facadeFingerprint(),e.inside(),step));
        var door=new BlockPos(48,70,8);
        assertDoesNotThrow(()->new NativeStorefrontEndpoint(e.providerFingerprint(),e.lotId(),e.district(),3,0,69,e.site(),e.retail(),door,Direction.WEST,e.facadeFingerprint(),
                new NativeParkingEndpoint.Column(49,8,1120,PHYSICAL),List.of(new NativeParkingEndpoint.Column(47,8,1120,PHYSICAL))));
    }
    @Test void theOriginalOwnerRejectsAStorefrontDeedWithALostBusiness(){
        var root=NativeParkingEndpointTest.plan();var f=root.withStorefronts(List.of(endpoint(3))).facility(endpoint(3).facilityId()).orElseThrow();
        var city=new CityLifeState();NativeParkingCommissioning.register(city,root);NativeStorefrontRegistration.registerCity(city,f);
        var damaged=com.google.gson.JsonParser.parseString(CityLifeCodec.encode(city)).getAsJsonObject();
        damaged.getAsJsonArray("businesses").remove(0);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(damaged.toString()));
        assertNotNull(city.business(f.id()));
    }
    @Test void registrationReusesOriginalCitylifeBootstrapAndNeverRepopulatesStockOrAccounts(){
        var root=NativeParkingEndpointTest.plan();var view=root.withStorefronts(List.of(endpoint(3)));var f=view.facility(endpoint(3).facilityId()).orElseThrow();
        var city=new CityLifeState();NativeParkingCommissioning.register(city,root);long capital=city.initialCapital();
        NativeStorefrontRegistration.registerCity(city,f);assertEquals(3,city.properties().size());assertEquals(1,city.businesses().size());
        assertEquals(995_000,city.publicBalance(0));assertEquals(5_000,city.business(f.id()).cash());assertEquals(capital,city.initialCapital());assertEquals(capital,city.totalGold());
        assertTrue(city.bindFiniteFoodSupplier(f.id(),"warehouse:native"));String before=CityLifeCodec.encode(city);
        NativeStorefrontRegistration.registerCity(city,f);assertEquals(before,CityLifeCodec.encode(city));
        var reopened=CityLifeCodec.decode(before);NativeStorefrontRegistration.registerCity(reopened,f);assertEquals(before,CityLifeCodec.encode(reopened));
        NativeStorefrontRegistration.validateAdditions(reopened,root,List.of(endpoint(3)));
        assertThrows(IllegalStateException.class,()->NativeParkingCommissioning.requireRegistered(reopened,root),"Without the exact extra receipt, a parking-only restore cannot waive an economic property");
        assertThrows(IllegalStateException.class,()->NativeStorefrontRegistration.validateAdditions(reopened,root,List.of()));
    }
    @Test void exactNativeRetailIdCanUseExistingFiniteFoodManifestWithoutRelaxingOtherIds(){
        var position=new FoodEconomy.Position("minecraft:overworld",50,70,8);
        var manifest=new FoodEconomy.CitySupplyManifest(1,"warehouse:native",endpoint(3).facilityId(),"minecraft:bread",8,32,position);
        assertEquals(endpoint(3).facilityId(),manifest.destination());
        assertThrows(IllegalArgumentException.class,()->new FoodEconomy.CitySupplyManifest(1,"warehouse:native","native-storefront/anything","minecraft:bread",8,32,position));
        assertThrows(IllegalArgumentException.class,()->new FoodEconomy.CitySupplyManifest(1,"warehouse:native","native-parking/"+"a".repeat(64),"minecraft:bread",8,32,position));
    }
}
