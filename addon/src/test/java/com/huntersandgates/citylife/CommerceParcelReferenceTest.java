package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CommerceParcelReferenceTest {
    private static final String FROM="f/0/0/auction_house/0",TO="f/1/0/auction_house/0",GARAGE="f/0/0/parking/0";
    private static CityLifeState state(){
        var state=new CityLifeState();assertTrue(state.bind("a".repeat(64)));
        state.registerFacility(FROM,"AUCTION_HOUSE",0,0,"Original source market");
        state.registerFacility(TO,"AUCTION_HOUSE",1,0,"Original destination market");
        state.registerFacility(GARAGE,"PARKING",0,0,"Original recovery terminal");return state;
    }
    private static Parcel reference(CityLifeState state){
        var owner=UUID.randomUUID();var p=new Parcel(UUID.randomUUID(),owner,owner,FROM,TO,"",3,UUID.randomUUID());
        p.trip=UUID.randomUUID();state.parcels.put(p.id,p);return p;
    }
    @Test void exactNonOwningReferenceSurvivesArrivalAndOriginalIncidentRecovery(){
        var state=state();var p=reference(state);
        for(var phase:new ParcelStatus[]{ParcelStatus.IN_TRANSIT,ParcelStatus.READY}){
            p.status=phase;p.completedCycle=phase==ParcelStatus.IN_TRANSIT?-1:4;
            var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(p.id);
            assertTrue(loaded.commerceOwned());assertFalse(loaded.guildOwned());assertEquals("",loaded.item);
            assertEquals(p.commerceLot,loaded.commerceLot());assertEquals(p.trip,loaded.trip());
        }
        p.status=ParcelStatus.IN_TRANSIT;p.completedCycle=-1;p.recovery=new ParcelRecovery(UUID.randomUUID(),UUID.randomUUID(),7);
        assertTrue(CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(p.id).recovering());
        p.status=ParcelStatus.RETURNED;p.completedCycle=9;p.returnFacility=GARAGE;
        var returned=CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(p.id);
        assertEquals(GARAGE,returned.collectionFacility());assertEquals(p.recovery,returned.recovery());assertEquals("",returned.item);
        p.status=ParcelStatus.CLAIMED;
        assertEquals(p.commerceLot,CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(p.id).commerceLot());
    }
    @Test void copiedItemsForeignRecipientsLostReferencesAndDuplicateLiveCargoAreRejected(){
        var state=state();reference(state);String valid=CityLifeCodec.encode(state);
        for(String field:new String[]{"item","recipient","guildCrystalRank","commerceLot","future_cargo"}){
            var root=JsonParser.parseString(valid).getAsJsonObject();var row=root.getAsJsonArray("parcels").get(0).getAsJsonObject();
            switch(field){
                case "item" -> row.addProperty(field,"{id:duplicated_item}");
                case "recipient" -> row.addProperty(field,UUID.randomUUID().toString());
                case "guildCrystalRank" -> row.addProperty(field,1);
                case "commerceLot" -> row.remove(field);
                default -> row.addProperty(field,true);
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),field);
        }
        var duplicate=JsonParser.parseString(valid).getAsJsonObject();var rows=duplicate.getAsJsonArray("parcels");
        var clone=rows.get(0).deepCopy().getAsJsonObject();clone.addProperty("id",UUID.randomUUID().toString());clone.addProperty("trip",UUID.randomUUID().toString());rows.add(clone);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(duplicate.toString()));
        assertEquals(valid,CityLifeCodec.encode(state));
    }
    @Test void completedReceiptDoesNotPreventLaterFreightForTheSameOriginalLot(){
        var state=state();var first=reference(state);first.status=ParcelStatus.CLAIMED;first.completedCycle=5;
        var next=new Parcel(UUID.randomUUID(),first.sender,first.sender,FROM,TO,"",6,first.commerceLot);next.trip=UUID.randomUUID();
        state.parcels.put(next.id,next);
        assertEquals(2,CityLifeCodec.decode(CityLifeCodec.encode(state)).parcels().size());
    }
}
