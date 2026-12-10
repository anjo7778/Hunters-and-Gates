package com.huntersandgates.city.infrastructure;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic value/save controls only. Native block admission is separate. */
class NativePlazaAccessTest {
    private static NativeStorefrontEndpoint.AccessLot lot(int x){return new NativeStorefrontEndpoint.AccessLot(x,0,"native/lot/"+x+"/0");}
    private static NativeStorefrontEndpoint.PlazaAccess access(){return new NativeStorefrontEndpoint.PlazaAccess(1,List.of(lot(2)),lot(1));}
    private static NativeStorefrontEndpoint endpoint(NativeStorefrontEndpoint.PlazaAccess access,int last){
        var e=NativeStorefrontTest.endpoint(3);var columns=new ArrayList<NativeParkingEndpoint.Column>();
        for(int x=e.door().getX()-1;x>=last;x--)columns.add(new NativeParkingEndpoint.Column(x,8,1120,"b".repeat(64)));
        return new NativeStorefrontEndpoint(e.providerFingerprint(),e.lotId(),e.district(),3,0,69,e.site(),e.retail(),e.door(),e.outward(),e.facadeFingerprint(),e.inside(),columns,null,null,access);
    }
    private static NativeStorefrontEndpoint workshop(){
        var stations=new ArrayList<NativeStorefrontEndpoint.Station>();
        int x=54;for(var block:List.of("minecraft:crafting_table","minecraft:furnace","minecraft:anvil")){
            stations.add(new NativeStorefrontEndpoint.Station(new BlockPos(x,70,11),block,"b".repeat(64)));x+=3;
        }
        return endpoint(access(),31).withWorkshop(new NativeStorefrontEndpoint.Workshop(1,stations.get(0),stations.get(1),stations.get(2)));
    }
    @Test void directRoadPolicyCannotAcceptAnUnlabelledPlazaOrAcquireAnotherBusiness(){
        assertThrows(IllegalArgumentException.class,()->endpoint(null,31));
        var direct=NativeStorefrontTest.endpoint(3);var plaza=workshop();
        assertEquals(direct.facilityId(),plaza.facilityId());assertNotEquals(direct.fingerprint(),plaza.fingerprint());
        assertEquals(NativeStorefrontEndpoint.PLAZA_WORKSHOP_POLICY,plaza.policy());
        var data=NativeStorefrontSavedData.create(NativeParkingEndpointTest.BINDING,NativeParkingEndpointTest.plan().fingerprint());
        data.prepare(direct,UUID.randomUUID());var before=data.save(new CompoundTag(),null);
        assertThrows(IllegalArgumentException.class,()->data.prepare(plaza,UUID.randomUUID()));assertEquals(before,data.save(new CompoundTag(),null));
    }
    @Test void originalLotIdentityTraversalAndConnectorLimitsAreMandatory(){
        var e=endpoint(access(),31);assertEquals(19,e.connector().size());assertEquals(access(),e.plaza());
        assertThrows(IllegalArgumentException.class,()->endpoint(new NativeStorefrontEndpoint.PlazaAccess(1,List.of(lot(2)),lot(0)),31));
        assertThrows(IllegalArgumentException.class,()->endpoint(new NativeStorefrontEndpoint.PlazaAccess(1,List.of(lot(2),lot(4)),lot(1)),31));
        assertThrows(IllegalArgumentException.class,()->endpoint(new NativeStorefrontEndpoint.PlazaAccess(1,List.of(lot(4)),lot(1)),31));
        assertThrows(IllegalArgumentException.class,()->endpoint(new NativeStorefrontEndpoint.PlazaAccess(1,List.of(new NativeStorefrontEndpoint.AccessLot(2,0,"foreign/lot/2/0")),lot(1)),31));
        assertThrows(IllegalArgumentException.class,()->endpoint(new NativeStorefrontEndpoint.PlazaAccess(1,List.of(lot(1),lot(2)),lot(0)),15));
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint.PlazaAccess(3,List.of(lot(2)),lot(1)));
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint.PlazaAccess(1,List.of(lot(2),lot(2)),lot(1)));
        assertThrows(IllegalArgumentException.class,()->new NativeStorefrontEndpoint.PlazaAccess(1,List.of(lot(2)),lot(2)));
    }
    @Test void separateSchemaRoundTripsExactAccessAndPreservesTheOriginalShopEntry(){
        var data=NativeStorefrontSavedData.create(NativeParkingEndpointTest.BINDING,NativeParkingEndpointTest.plan().fingerprint());
        var owner=UUID.randomUUID();var old=NativeStorefrontTest.endpoint(4);data.prepare(old,owner);data.commit(old.facilityId());
        var before=data.save(new CompoundTag(),null);var oldEntry=before.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).copy();
        var plaza=workshop();data.prepare(plaza,owner);data.commit(plaza.facilityId());var saved=data.save(new CompoundTag(),null);
        assertEquals(4,saved.getInt("schema"));var read=NativeStorefrontSavedData.load(saved,null);assertTrue(read.healthy());
        assertEquals(saved,read.save(new CompoundTag(),null));assertEquals(plaza,read.entry(plaza.facilityId()).endpoint());
        assertTrue(read.extendsReceipt(NativeStorefrontSavedData.load(before,null)));
        var retained=saved.getList("storefronts",Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast).filter(t->t.getString("lot").equals(old.lotId())).findFirst().orElseThrow();
        assertEquals(oldEntry,retained);assertFalse(saved.contains("cash"));assertFalse(saved.contains("workers"));
        var changed=saved.copy();changed.putInt("schema",3);var malformed=NativeStorefrontSavedData.load(changed,null);
        assertFalse(malformed.healthy());assertEquals(changed,malformed.save(new CompoundTag(),null));
    }
    @Test void coveredSoilVersionRoundTripsWithoutUpgradingAnyOriginalEntry(){
        var old=workshop();var original=access();
        var access=new NativeStorefrontEndpoint.PlazaAccess(2,original.lots(),original.road());
        var current=endpoint(access,31).withWorkshop(old.workshop());
        assertEquals(old.facilityId(),current.facilityId());assertNotEquals(old.fingerprint(),current.fingerprint());
        assertEquals(NativeStorefrontEndpoint.PLAZA_GROUND_WORKSHOP_POLICY,current.policy());
        var data=NativeStorefrontSavedData.create(NativeParkingEndpointTest.BINDING,NativeParkingEndpointTest.plan().fingerprint());
        var actor=UUID.randomUUID();data.prepare(old,actor);var before=data.save(new CompoundTag(),null);
        assertThrows(IllegalArgumentException.class,()->data.prepare(current,actor));assertEquals(before,data.save(new CompoundTag(),null));
        var fresh=NativeStorefrontSavedData.create(NativeParkingEndpointTest.BINDING,NativeParkingEndpointTest.plan().fingerprint());
        fresh.prepare(current,actor);fresh.commit(current.facilityId());var saved=fresh.save(new CompoundTag(),null);
        assertEquals(4,saved.getInt("schema"));var restored=NativeStorefrontSavedData.load(saved,null);
        assertTrue(restored.healthy());assertEquals(saved,restored.save(new CompoundTag(),null));
        assertEquals(current,restored.entry(current.facilityId()).endpoint());
    }
    @Test void malformedAccessCannotBeLoadedOrSilentlyDiscarded(){
        var data=NativeStorefrontSavedData.create(NativeParkingEndpointTest.BINDING,NativeParkingEndpointTest.plan().fingerprint());
        data.prepare(workshop(),UUID.randomUUID());var original=data.save(new CompoundTag(),null);
        for(String defect:List.of("unknown","version","missing_road","foreign_id","unlisted_lot","duplicate","road_is_plaza")){
            var changed=original.copy();var access=changed.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).getCompound("plaza");
            switch(defect){
                case "unknown"->access.putBoolean("approved",true);
                case "version"->access.putInt("version",3);
                case "missing_road"->access.remove("road");
                case "foreign_id"->access.getCompound("road").putString("id","foreign/lot/1/0");
                case "unlisted_lot"->access.getList("lots",Tag.TAG_COMPOUND).getCompound(0).putInt("x",4);
                case "duplicate"->{var lots=access.getList("lots",Tag.TAG_COMPOUND);lots.add(lots.getCompound(0).copy());}
                case "road_is_plaza"->access.put("road",access.getList("lots",Tag.TAG_COMPOUND).getCompound(0).copy());
            }
            var read=NativeStorefrontSavedData.load(changed,null);assertFalse(read.healthy(),defect);assertEquals(changed,read.save(new CompoundTag(),null),defect);
        }
    }
}
