package com.huntersandgates.city.infrastructure;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Original physical receipt, catalogue and economic owner controls. These
 * explicit value fixtures do not claim to observe generated native blocks. */
class NativeWorkshopTest {
    private static final UUID OWNER=UUID.fromString("e462ef4b-c12d-4858-8904-6d201d646174");
    private static final String PHYSICAL="b".repeat(64);
    private static NativeStorefrontEndpoint.Station station(int chunk,int x,String block){
        return new NativeStorefrontEndpoint.Station(new BlockPos(chunk*16+x,70,7),block,PHYSICAL);
    }
    private static NativeStorefrontEndpoint.Workshop stations(int chunk){
        return new NativeStorefrontEndpoint.Workshop(1,station(chunk,4,"minecraft:crafting_table"),
                station(chunk,6,"minecraft:furnace"),station(chunk,8,"minecraft:anvil"));
    }
    private static NativeStorefrontEndpoint workshop(int chunk){return NativeStorefrontTest.endpoint(chunk).withWorkshop(stations(chunk));}
    private static NativeStorefrontSavedData registry(NativeStorefrontEndpoint... entries){
        var result=NativeStorefrontSavedData.create(NativeParkingEndpointTest.BINDING,NativeParkingEndpointTest.plan().fingerprint());
        for(var entry:entries)result.prepare(entry,OWNER);return result;
    }
    @Test void workshopUsesSameLotIdentityAndOriginalInfrastructureRoot(){
        var shop=NativeStorefrontTest.endpoint(3);var workshop=workshop(3);var root=NativeParkingEndpointTest.plan();
        assertEquals(shop.facilityId(),workshop.facilityId());assertNotEquals(shop.fingerprint(),workshop.fingerprint());
        var view=root.withStorefronts(List.of(workshop));var facility=view.facility(workshop.facilityId()).orElseThrow();
        assertEquals(FacilityKind.WORKSHOP,facility.kind());assertEquals(NativeStorefrontEndpoint.WORKSHOP_POLICY,facility.templateId());
        assertEquals(root.fingerprint(),view.fingerprint());assertSame(root,view.nativeRoot());assertEquals(shop.entrance(),facility.entrance());
        assertTrue(facility.nativeStorefront());assertEquals(69,facility.minimumY());assertEquals(73,facility.maximumY());
    }
    @Test void schemaOneShopReceiptAndFingerprintAreUnchangedByWorkshopSupport(){
        var endpoint=NativeStorefrontTest.endpoint(3);var data=registry(endpoint);var tag=data.save(new CompoundTag(),null);
        assertEquals(1,tag.getInt("schema"));assertFalse(tag.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).contains("workshop"));
        assertEquals(NativeStorefrontEndpoint.POLICY,endpoint.policy());assertEquals(FacilityKind.SHOP,endpoint.facilityKind());
        var oldCanonical=new StringBuilder("native_storefront_v1\n").append(endpoint.providerFingerprint()).append('\n')
                .append("14:native/lot/3/0\n19:native/district/0/0\n")
                .append("3|0|69|0|0|CORNER_SHOP|GREENGROCER|").append(endpoint.door().asLong()).append("|west|").append(PHYSICAL).append('\n')
                .append(endpoint.inside()).append('\n');endpoint.connector().forEach(c->oldCanonical.append(c).append('\n'));
        assertEquals(oldCanonical.toString(),endpoint.canonical());
        String oldManifest="native_storefront_manifest_v1\n"+data.infrastructure()+"\n"+endpoint.providerFingerprint()+"\n"+OWNER+"\n"+oldCanonical;
        assertEquals(InfrastructurePlan.hash(oldManifest),data.fingerprint());
        var read=NativeStorefrontSavedData.load(tag,null);assertTrue(read.healthy());assertEquals(tag,read.save(new CompoundTag(),null));
    }
    @Test void addingWorkshopUpgradesOnlyPhysicalRegistryAndKeepsOldShopEntryExact(){
        var shop=NativeStorefrontTest.endpoint(3);var data=registry(shop);data.commit(shop.facilityId());
        var before=data.save(new CompoundTag(),null);var prior=NativeStorefrontSavedData.load(before,null);
        var oldEntry=before.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).copy();
        data.prepare(workshop(4),OWNER);var prepared=data.save(new CompoundTag(),null);
        assertEquals(2,prepared.getInt("schema"));assertTrue(data.extendsReceipt(prior));assertFalse(prior.extendsReceipt(data));
        var oldAfter=prepared.getList("storefronts",Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast)
                .filter(t->t.getString("lot").equals(shop.lotId())).findFirst().orElseThrow();assertEquals(oldEntry,oldAfter);
        var read=NativeStorefrontSavedData.load(prepared,null);assertTrue(read.healthy());assertEquals(prepared,read.save(new CompoundTag(),null));
        assertEquals(stations(4),read.entry(workshop(4).facilityId()).endpoint().workshop());
        read.commit(workshop(4).facilityId());var committed=read.save(new CompoundTag(),null);
        var reopened=NativeStorefrontSavedData.load(committed,null);assertTrue(reopened.healthy());assertEquals(committed,reopened.save(new CompoundTag(),null));
        assertTrue(reopened.extendsReceipt(data));
    }
    @Test void existingShopCannotBeReclassifiedOrMintASecondWorkshopBusiness(){
        var shop=NativeStorefrontTest.endpoint(3);var data=registry(shop);var before=data.save(new CompoundTag(),null);
        assertThrows(IllegalArgumentException.class,()->data.prepare(workshop(3),OWNER));assertEquals(before,data.save(new CompoundTag(),null));
        var root=NativeParkingEndpointTest.plan();var city=new CityLifeState();NativeParkingCommissioning.register(city,root);
        NativeStorefrontRegistration.registerCity(city,root.withStorefronts(List.of(shop)).facility(shop.facilityId()).orElseThrow());
        String economic=CityLifeCodec.encode(city);
        assertThrows(IllegalStateException.class,()->NativeStorefrontRegistration.registerCity(city,root.withStorefronts(List.of(workshop(3))).facility(shop.facilityId()).orElseThrow()));
        assertEquals(economic,CityLifeCodec.encode(city));
        assertThrows(IllegalArgumentException.class,()->root.withStorefronts(List.of(shop,workshop(3))));
    }
    @Test void missingDuplicateWrongKindRemoteAndUpperFloorStationsCannotAuthorizeWorkshop(){
        var e=NativeStorefrontTest.endpoint(3);var stations=stations(3);
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint.Workshop(1,stations.crafting(),stations.furnace(),null));
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint.Workshop(2,stations.crafting(),stations.furnace(),stations.anvil()));
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint.Workshop(1,stations.furnace(),stations.crafting(),stations.anvil()));
        for(var position:List.of(stations.crafting().position().above(),new BlockPos(80,70,7),e.door(),e.door().relative(e.outward().getOpposite()))){
            var changed=new NativeStorefrontEndpoint.Station(position,"minecraft:crafting_table",PHYSICAL);
            assertThrows(IllegalArgumentException.class,()->e.withWorkshop(new NativeStorefrontEndpoint.Workshop(1,changed,stations.furnace(),stations.anvil())));
        }
        var duplicate=new NativeStorefrontEndpoint.Station(stations.crafting().position(),"minecraft:furnace",PHYSICAL);
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint.Workshop(1,stations.crafting(),duplicate,stations.anvil()));
    }
    @Test void corruptFutureAndDowngradedWorkshopReceiptsArePreservedVerbatim(){
        var original=registry(workshop(3)).save(new CompoundTag(),null);var cases=new ArrayList<CompoundTag>();
        var downgrade=original.copy();downgrade.putInt("schema",1);cases.add(downgrade);
        var future=original.copy();future.putInt("schema",3);cases.add(future);
        var missing=original.copy();missing.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).getCompound("workshop").remove("furnace");cases.add(missing);
        var version=original.copy();version.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).getCompound("workshop").putInt("version",2);cases.add(version);
        var material=original.copy();material.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).getCompound("workshop").getCompound("anvil").putString("physical","c".repeat(64));cases.add(material);
        var extra=original.copy();extra.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).getCompound("workshop").putInt("stock",64);cases.add(extra);
        for(var tag:cases){var read=NativeStorefrontSavedData.load(tag,null);assertFalse(read.healthy());assertEquals(tag,read.save(new CompoundTag(),null));}
    }
    @Test void workshopRegistrationUsesOnlyOriginalEngineerAccountsAndStockAcrossReplay(){
        var root=NativeParkingEndpointTest.plan();var e=workshop(3);var f=root.withStorefronts(List.of(e)).facility(e.facilityId()).orElseThrow();
        var city=new CityLifeState();NativeParkingCommissioning.register(city,root);long capital=city.initialCapital();
        NativeStorefrontRegistration.registerCity(city,f);assertEquals("WORKSHOP",city.property(f.id()).kind());
        assertEquals(CityLifeState.Job.ENGINEER,city.business(f.id()).job());assertEquals(capital,city.initialCapital());assertEquals(capital,city.totalGold());
        assertTrue(city.civilians().isEmpty());assertTrue(city.households().isEmpty());
        assertTrue(city.spendBusiness(CityLifeState.businessAccount(f.id()),37));String before=CityLifeCodec.encode(city);
        NativeStorefrontRegistration.registerCity(city,f);assertEquals(before,CityLifeCodec.encode(city));
        var reopened=CityLifeCodec.decode(before);NativeStorefrontRegistration.registerCity(reopened,f);
        NativeStorefrontRegistration.validateAdditions(reopened,root,List.of(e));assertEquals(before,CityLifeCodec.encode(reopened));
        assertThrows(IllegalStateException.class,()->NativeStorefrontRegistration.validateAdditions(reopened,root,List.of(NativeStorefrontTest.endpoint(3))));
    }
}
