package com.huntersandgates.city.infrastructure;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Explicit value fixtures test exact original receipt and owner contracts.
 * They are not substitutes for observing native homes, civic blocks or workers. */
class NativeBuildingUseTest {
    private static final UUID OWNER=UUID.fromString("e462ef4b-c12d-4858-8904-6d201d646174");
    private static final String PHYSICAL="b".repeat(64);
    private static NativeBuildingUse.Fixture fixture(int chunk,int x,int z,String block){
        return new NativeBuildingUse.Fixture(new BlockPos(chunk*16+x,70,z),block,PHYSICAL);
    }
    private static NativeBuildingUse.Home homeUse(int chunk){
        return new NativeBuildingUse.Home(1,"",List.of(
                new NativeBuildingUse.Bed(fixture(chunk,5,5,"minecraft:red_bed"),fixture(chunk,4,5,"minecraft:red_bed"),Direction.EAST),
                new NativeBuildingUse.Bed(fixture(chunk,5,10,"minecraft:blue_bed"),fixture(chunk,4,10,"minecraft:blue_bed"),Direction.EAST)));
    }
    private static NativeBuildingUse.Police policeUse(int chunk){return new NativeBuildingUse.Police(1,"City hall",
            fixture(chunk,4,5,"minecraft:lectern"),fixture(chunk,8,5,"minecraft:bell"));}
    private static NativeStorefrontEndpoint endpoint(int chunk,NativeBuildingUse use){
        var e=NativeStorefrontTest.endpoint(chunk);
        return new NativeStorefrontEndpoint(e.providerFingerprint(),e.lotId(),e.district(),chunk,0,e.streetHint(),e.site(),null,e.door(),e.outward(),e.facadeFingerprint(),e.inside(),e.connector(),null,use);
    }
    private static NativeStorefrontEndpoint home(int chunk){return endpoint(chunk,homeUse(chunk));}
    private static NativeStorefrontEndpoint police(int chunk){return endpoint(chunk,policeUse(chunk));}
    private static NativeStorefrontSavedData registry(NativeStorefrontEndpoint... endpoints){
        var registry=NativeStorefrontSavedData.create(NativeParkingEndpointTest.BINDING,NativeParkingEndpointTest.plan().fingerprint());
        for(var endpoint:endpoints)registry.prepare(endpoint,OWNER);return registry;
    }
    @Test void nonretailUsesKeepActualTypeSeparateFromRetailAndPreserveOriginalRoot(){
        var home=home(5);var police=police(6);var root=NativeParkingEndpointTest.plan();var view=root.withStorefronts(List.of(home,police));
        assertNull(home.retail());assertNull(police.retail());assertNull(home.workshop());assertEquals("HouseLot",home.use().nativeType());assertEquals("GovernmentBuildingLot",police.use().nativeType());
        assertTrue(home.facilityId().matches("native-building/[a-f0-9]{64}"));assertEquals(root.fingerprint(),view.fingerprint());assertSame(root,view.nativeRoot());
        assertEquals(FacilityKind.HOUSE,view.facility(home.facilityId()).orElseThrow().kind());assertEquals(FacilityKind.POLICE,view.facility(police.facilityId()).orElseThrow().kind());
        assertEquals("native_home_v1",home.policy());assertEquals("native_police_v1",police.policy());
        var retail=NativeStorefrontTest.endpoint(5);
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint(retail.providerFingerprint(),retail.lotId(),retail.district(),5,0,69,retail.site(),retail.retail(),retail.door(),retail.outward(),PHYSICAL,retail.inside(),retail.connector(),null,homeUse(5)),"A native home cannot claim retail classification");
    }
    @Test void mixedSchemaThreePreservesExistingShopAndWorkshopRowsExactly(){
        var shop=NativeStorefrontTest.endpoint(3);var base=NativeStorefrontTest.endpoint(4);
        var workshop=base.withWorkshop(new NativeStorefrontEndpoint.Workshop(1,
                new NativeStorefrontEndpoint.Station(new BlockPos(68,70,5),"minecraft:crafting_table",PHYSICAL),
                new NativeStorefrontEndpoint.Station(new BlockPos(70,70,5),"minecraft:furnace",PHYSICAL),
                new NativeStorefrontEndpoint.Station(new BlockPos(72,70,5),"minecraft:anvil",PHYSICAL)));
        var data=registry(shop,workshop);data.commit(shop.facilityId());data.commit(workshop.facilityId());
        var before=data.save(new CompoundTag(),null);assertEquals(2,before.getInt("schema"));var old=NativeStorefrontSavedData.load(before,null);
        data.prepare(home(5),OWNER);data.prepare(police(6),OWNER);var after=data.save(new CompoundTag(),null);assertEquals(3,after.getInt("schema"));
        for(var prior:before.getList("storefronts",Tag.TAG_COMPOUND))assertTrue(after.getList("storefronts",Tag.TAG_COMPOUND).contains(prior));
        assertTrue(data.extendsReceipt(old));assertFalse(old.extendsReceipt(data));
        var reopened=NativeStorefrontSavedData.load(after,null);assertTrue(reopened.healthy());assertEquals(after,reopened.save(new CompoundTag(),null));
        assertEquals(home(5),reopened.entry(home(5).facilityId()).endpoint());assertEquals(police(6),reopened.entry(police(6).facilityId()).endpoint());
        for(var raw:after.getList("storefronts",Tag.TAG_COMPOUND)){var row=(CompoundTag)raw;if(row.contains("use")){assertFalse(row.contains("scale"));assertFalse(row.contains("trade"));}}
    }
    @Test void houseAndPoliceBootstrapUseOnlyOriginalHouseholdTreasuryAndBusinesses(){
        var root=NativeParkingEndpointTest.plan();var home=home(5);var police=police(6);var view=root.withStorefronts(List.of(home,police));
        var city=new CityLifeState();NativeParkingCommissioning.register(city,root);long capital=city.initialCapital();
        NativeStorefrontRegistration.registerCity(city,view.facility(home.facilityId()).orElseThrow());
        assertTrue(city.nativeHomeFounded(home.facilityId()));assertEquals(1,city.households().size());assertEquals(2,city.civilians().size());assertTrue(city.businesses().isEmpty());
        assertEquals(999_600,city.publicBalance(0));assertEquals(400,city.civilians().stream().mapToLong(CityLifeState.Civilian::gold).sum());
        NativeStorefrontRegistration.registerCity(city,view.facility(police.facilityId()).orElseThrow());
        assertEquals(CityLifeState.Job.POLICE,city.business(police.facilityId()).job());assertEquals(5_000,city.business(police.facilityId()).cash());
        assertEquals(994_600,city.publicBalance(0));assertEquals(capital,city.totalGold());assertEquals(capital,city.initialCapital());
        assertFalse(city.mayBindFiniteFoodSupplier(home.facilityId(),"warehouse:native"));
        String before=CityLifeCodec.encode(city);NativeStorefrontRegistration.registerCity(city,view.facility(home.facilityId()).orElseThrow());NativeStorefrontRegistration.registerCity(city,view.facility(police.facilityId()).orElseThrow());
        assertEquals(before,CityLifeCodec.encode(city));var restored=CityLifeCodec.decode(before);
        NativeStorefrontRegistration.validateAdditions(restored,root,List.of(home,police));assertEquals(before,CityLifeCodec.encode(restored));
    }
    @Test void nativeRestoreRejectsPlaceholderReceiverHouseAndRetainsTheOriginalTypedHousehold(){
        var root=NativeParkingEndpointTest.plan();var shop=NativeStorefrontTest.endpoint(4);var home=home(5);
        var invalid=new CityLifeState();NativeParkingCommissioning.register(invalid,root);
        NativeStorefrontRegistration.registerCity(invalid,root.withStorefronts(List.of(shop)).facility(shop.facilityId()).orElseThrow());
        assertTrue(invalid.registerFacility("regional-acceptance/declared-house/1","HOUSE",0,0,"Declared receiver household"));
        String before=CityLifeCodec.encode(invalid);
        assertThrows(IllegalStateException.class,()->NativeStorefrontRegistration.validateAdditions(invalid,root,List.of(shop)));
        assertEquals(before,CityLifeCodec.encode(invalid),"Strict restore rejection must preserve the original invalid owners");
        var city=new CityLifeState();NativeParkingCommissioning.register(city,root);
        var view=root.withStorefronts(List.of(shop,home));
        NativeStorefrontRegistration.registerCity(city,view.facility(shop.facilityId()).orElseThrow());
        NativeStorefrontRegistration.registerCity(city,view.facility(home.facilityId()).orElseThrow());
        assertTrue(city.nativeHomeFounded(home.facilityId()));assertEquals(2,city.civilians().size());assertEquals(1,city.households().size());
        assertEquals(1_000_000,city.totalGold());assertEquals(city.initialCapital(),city.totalGold());
        String original=CityLifeCodec.encode(city);var reopened=CityLifeCodec.decode(original);
        assertDoesNotThrow(()->NativeStorefrontRegistration.validateAdditions(reopened,root,List.of(shop,home)));
        assertEquals(original,CityLifeCodec.encode(reopened),"Actual typed native residence reopens without refounding or replacing its original family");
    }
    @Test void oneBedPartialBedsOverlapAndWrongFloorCannotAuthorizeTwoResidents(){
        var home=homeUse(5);var first=home.beds().getFirst();
        assertThrows(IllegalArgumentException.class,()->new NativeBuildingUse.Home(1,"",List.of(first)));
        assertThrows(IllegalArgumentException.class,()->new NativeBuildingUse.Home(1,"",List.of(first,first)));
        assertThrows(IllegalArgumentException.class,()->new NativeBuildingUse.Bed(first.head(),first.foot(),Direction.NORTH));
        assertThrows(IllegalArgumentException.class,()->new NativeBuildingUse.Bed(first.head(),fixture(5,4,5,"minecraft:blue_bed"),Direction.EAST));
        var upstairs=new NativeBuildingUse.Bed(new NativeBuildingUse.Fixture(first.head().position().above(),first.head().block(),PHYSICAL),
                new NativeBuildingUse.Fixture(first.foot().position().above(),first.foot().block(),PHYSICAL),first.facing());
        assertThrows(IllegalArgumentException.class,()->endpoint(5,new NativeBuildingUse.Home(1,"",List.of(upstairs,home.beds().getLast()))));
        assertThrows(IllegalArgumentException.class,()->endpoint(6,home));
        assertThrows(IllegalArgumentException.class,()->new NativeBuildingUse.Fixture(new BlockPos(80,70,8),"minecraft:chest",PHYSICAL));
    }
    @Test void schoolsAndMissingOrWrongCivicFixturesCannotAuthorizePoliceUse(){
        var police=policeUse(6);
        assertThrows(IllegalArgumentException.class,()->new NativeBuildingUse.Police(1,"School",police.lectern(),police.bell()));
        assertThrows(IllegalArgumentException.class,()->new NativeBuildingUse.Police(1,"Police station",police.lectern(),police.bell()));
        assertThrows(IllegalArgumentException.class,()->new NativeBuildingUse.Police(1,"Courthouse",police.lectern(),null));
        assertThrows(IllegalArgumentException.class,()->new NativeBuildingUse.Police(1,"City hall",police.bell(),police.lectern()));
        assertDoesNotThrow(()->new NativeBuildingUse.Police(1,"Courthouse",police.lectern(),police.bell()));
    }
    @Test void changedUseBedOrOriginalNativeMetadataCannotReplaceExistingOwner(){
        var home=home(5);var data=registry(home);data.commit(home.facilityId());var before=data.save(new CompoundTag(),null);
        assertEquals(home.facilityId(),police(5).facilityId());assertThrows(IllegalArgumentException.class,()->data.prepare(police(5),OWNER));
        var renamed=new NativeBuildingUse.Home(1,"changed original interior",homeUse(5).beds());
        assertThrows(IllegalArgumentException.class,()->data.prepare(endpoint(5,renamed),OWNER));assertEquals(before,data.save(new CompoundTag(),null));
        assertThrows(IllegalArgumentException.class,()->data.prepare(NativeStorefrontTest.endpoint(5),OWNER),"Another namespace cannot evade original native chunk ownership");
        var root=NativeParkingEndpointTest.plan();var city=new CityLifeState();NativeParkingCommissioning.register(city,root);
        NativeStorefrontRegistration.registerCity(city,root.withStorefronts(List.of(home)).facility(home.facilityId()).orElseThrow());String economic=CityLifeCodec.encode(city);
        assertThrows(IllegalStateException.class,()->NativeStorefrontRegistration.registerCity(city,root.withStorefronts(List.of(police(5))).facility(home.facilityId()).orElseThrow()));
        assertEquals(economic,CityLifeCodec.encode(city));
    }
    @Test void corruptedDowngradedOrInventedNativeUseReceiptsArePreservedVerbatim(){
        var original=registry(home(5)).save(new CompoundTag(),null);var cases=new ArrayList<CompoundTag>();
        var downgrade=original.copy();downgrade.putInt("schema",2);cases.add(downgrade);
        var future=original.copy();future.putInt("schema",4);cases.add(future);
        var unknown=original.copy();use(unknown).putInt("residents",20);cases.add(unknown);
        var wrongClass=original.copy();use(wrongClass).putString("native_type","StoreBuildingLot");cases.add(wrongClass);
        var incomplete=original.copy();use(incomplete).getList("beds",Tag.TAG_COMPOUND).getCompound(0).remove("head");cases.add(incomplete);
        var tampered=original.copy();use(tampered).getList("beds",Tag.TAG_COMPOUND).getCompound(0).getCompound("foot").putString("physical","c".repeat(64));cases.add(tampered);
        var retail=original.copy();retail.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).putString("trade","GROCER");cases.add(retail);
        for(var tag:cases){var read=NativeStorefrontSavedData.load(tag,null);assertFalse(read.healthy());assertEquals(tag,read.save(new CompoundTag(),null));}
    }
    private static CompoundTag use(CompoundTag owner){return owner.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).getCompound("use");}
}
