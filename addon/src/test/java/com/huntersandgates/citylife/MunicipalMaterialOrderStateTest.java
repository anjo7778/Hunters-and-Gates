package com.huntersandgates.citylife;

import com.google.gson.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.service.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Finite owner/codec controls; physical source, movement and unloading are
 * qualified separately through actual native containers and vehicles. */
final class MunicipalMaterialOrderStateTest {
    private static final String FROM="f/0/0/workshop/0",TO="f/1/0/workshop/0",GARAGE="f/0/0/garage/0";
    private static CityLifeState fixture(){
        var s=new CityLifeState();s.bind("a".repeat(64));
        for(int country=0;country<2;country++){
            String source="f/"+country+"/0/workshop/0";
            assertTrue(s.registerFacility(source,"WORKSHOP",country,0,"Declared workshop"));
            s.municipalDistricts.put(source,new MunicipalDistrict(source));
        }
        assertTrue(s.registerFacility(GARAGE,"GARAGE",0,0,"Declared actual recovery terminal"));
        return s;
    }
    private static Parcel reserve(CityLifeState s){
        var order=new MunicipalPurchase(1,24,FROM);
        var p=new Parcel(UUID.randomUUID(),order.actor(),order.actor(),FROM,TO,"{id:\"minecraft:stone\",count:8}",1);
        p.municipal=order;p.trip=UUID.randomUUID();s.publicFunds.put(1,s.publicBalance(1)-24);s.parcels.put(p.id,p);return p;
    }
    private static CityLifeState exact(CityLifeState s){
        String bytes=CityLifeCodec.encode(s);var loaded=CityLifeCodec.decode(bytes);assertEquals(bytes,CityLifeCodec.encode(loaded));assertEquals(s.totalGold(),loaded.totalGold());return loaded;
    }
    @Test void originalPurchaseEscrowSurvivesEveryStoppedRecoveryAndClaimState(){
        var s=fixture();long gold=s.totalGold();int people=s.civilians.size();var p=reserve(s);String original=p.item;
        assertEquals(gold,s.totalGold());assertEquals(people,s.civilians.size());assertFalse(s.civilians.containsKey(p.sender));
        assertEquals(original,exact(s).parcel(p.id).item);UUID originalTrip=p.trip;
        p.status=ParcelStatus.RETURNED;p.completedCycle=2;p.recovery=new ParcelRecovery(UUID.randomUUID(),UUID.randomUUID(),1);p.returnFacility=GARAGE;
        p.municipal.stop=GARAGE;p.municipal.lastAttemptTick=200;
        var returned=exact(s).parcel(p.id);assertEquals(originalTrip,returned.trip());assertEquals(GARAGE,returned.transportOrigin());assertEquals(FROM,returned.origin());assertEquals(original,returned.item);
        p.trip=UUID.randomUUID();p.status=ParcelStatus.IN_TRANSIT;p.completedCycle=-1;p.recovery=null;p.returnFacility=null;
        assertEquals(GARAGE,exact(s).parcel(p.id).transportOrigin());assertEquals(gold,s.totalGold());
        p.status=ParcelStatus.READY;p.completedCycle=3;exact(s);
        s.business(FROM).cash+=p.municipal.escrow;s.business(FROM).totalSales+=p.municipal.escrow;
        p.municipal.escrow=0;p.item="";p.status=ParcelStatus.CLAIMED;
        var claimed=exact(s).parcel(p.id);assertEquals(0,claimed.municipal.escrow);assertEquals(24,claimed.municipal.price);
        assertEquals(gold,s.totalGold());assertEquals(people,s.civilians.size());
    }
    @Test void malformedMixedForeignDuplicateAndUnfundedOrdersCannotPublish(){
        var s=fixture();reserve(s);String valid=CityLifeCodec.encode(s);
        for(int mode=0;mode<10;mode++){
            var root=JsonParser.parseString(valid).getAsJsonObject();var p=root.getAsJsonArray("parcels").get(0).getAsJsonObject();var order=p.getAsJsonObject("municipal");
            switch(mode){
                case 0->order.addProperty("country",0);
                case 1->order.addProperty("escrow",23);
                case 2->p.addProperty("sender",UUID.randomUUID().toString());
                case 3->p.addProperty("recipient",UUID.randomUUID().toString());
                case 4->order.addProperty("stop",TO);
                case 5->order.addProperty("future_authority",true);
                case 6->p.addProperty("guildCrystalRank",1);
                case 7->p.addProperty("commerceLot",UUID.randomUUID().toString());
                case 8->{var duplicate=p.deepCopy();duplicate.addProperty("id",UUID.randomUUID().toString());duplicate.addProperty("trip",UUID.randomUUID().toString());root.getAsJsonArray("parcels").add(duplicate);}
                case 9->order.addProperty("price",0);
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),"mode="+mode);
        }
        assertEquals(1,JsonParser.parseString(CityLifeCodec.encode(new CityLifeState())).getAsJsonObject().get("schema").getAsInt());
    }
    @Test void publicMaterialFreightCannotAdvanceOrEarnFareFromElapsedTime(){
        var s=new TransportState();var actor=new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,2));
        var road=new TransportState.Route("materials/road",FROM,TO,TransportState.Mode.FREIGHT_ROAD,0,1151,7,2,1,TransportState.ServiceStatus.READY,"verified",List.of("cell/0/0"));
        s.register(road);var trip=s.book(UUID.randomUUID(),actor,TransportState.Purpose.FREIGHT,List.of(road),0,UUID.randomUUID().toString());
        long changes=s.changes();s.advanceOffscreen(trip.id(),10_000);
        assertSame(trip,s.trip(trip.id()));assertEquals(changes,s.changes());assertEquals(0,s.revenue(0));assertEquals(7,s.trip(trip.id()).refundable());
        assertFalse(s.canBook(actor,List.of(road),0));s.holdObserved(trip.id(),10_000);
        assertEquals(0,s.trip(trip.id()).elapsed());assertFalse(s.trip(trip.id()).terminal());
        var saved=TransportCodec.encode(s);assertEquals(saved,TransportCodec.encode(TransportCodec.decode(saved)));
    }
}
