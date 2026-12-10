package com.huntersandgates.citylife;
import com.google.gson.*;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Persistence/conservation/refusal controls only. These observations do
 * not prove real native growth, navigation, harvesting or disk restart. */
final class MunicipalForestryStateTest {
    private static final Position BED=new Position(40,72,50);
    private static final String SOURCE="f/1/0/workshop/0";
    private static RepairBlock log(Position p){return new RepairBlock(p,"minecraft:oak_log",Map.of("axis","y"));}
    private static RepairBlock leaf(Position p,int distance){return new RepairBlock(p,"minecraft:oak_leaves",Map.of("distance",""+distance,"persistent","false","waterlogged","false"));}
    private static MunicipalForestryState forest(){return new MunicipalForestryState("a".repeat(64),SOURCE,BED);}
    private static MunicipalForestryState.Output output(Position p,String item){return new MunicipalForestryState.Output(p,"minecraft:"+item,1);}
    private static CityLifeState owner(MunicipalForestryState forest){
        var state=new CityLifeState();state.bind("a".repeat(64));
        for(String kind:List.of("WORKSHOP","GOVERNMENT","HOSPITAL","APARTMENT"))assertTrue(state.registerFacility("f/1/0/"+kind.toLowerCase(Locale.ROOT)+"/0",kind,1,0,kind));
        var district=new MunicipalDistrict(SOURCE,true,true,true);district.forestry=forest;state.municipalDistricts.put(SOURCE,district);
        state.conduitNetwork=new MunicipalConduitState(MunicipalConduitState.COUNTRY_POLICY,"",Map.of());
        state.conduitNetwork.bind("b".repeat(64),MunicipalConduitState.COUNTRY_ID_SLOTS);state.conduitNetwork.bindCountry(1,"d".repeat(64),20);return state;
    }
    private static JsonObject savedForest(JsonObject root){return root.getAsJsonArray("districts").get(0).getAsJsonObject().getAsJsonObject("forestry");}
    @Test void coldMatchingBlocksAndFalsePlantingNeverBecomeAGeneration(){
        var f=forest();assertFalse(f.grown(Map.of(BED,log(BED))));assertFalse(f.planted(false));assertTrue(f.planted(true));
        assertFalse(f.grown(Map.of(new Position(40,73,50),log(new Position(40,73,50)))));assertEquals(0,f.generation);
        assertTrue(f.grown(Map.of(BED,log(BED))));assertFalse(f.grown(Map.of(BED,log(BED))));assertEquals(1,f.generation);
    }
    @Test void onlyExactActualNativeCellsCanYieldOneReservedLog(){
        var f=forest();f.planted(true);f.grown(Map.of(BED,log(BED)));var loot=List.of(output(BED,"oak_log"));
        assertFalse(f.harvested(BED,log(BED),false,loot));
        assertFalse(f.harvested(BED,new RepairBlock(BED,"minecraft:oak_log",Map.of("axis","x")),true,loot));
        assertTrue(f.harvested(BED,log(BED),true,loot));assertFalse(f.harvested(BED,log(BED),true,loot));
        assertEquals(1,f.pending.size());assertEquals(0,f.published.size());
    }
    @Test void acceptedNativeIdentityNeverReturnsToPendingMerelyBecauseItsEntityIsMissing(){
        var f=forest();f.planted(true);f.grown(Map.of(BED,log(BED)));f.harvested(BED,log(BED),true,List.of(output(BED,"oak_log")));
        UUID id=UUID.randomUUID();var exact=f.reservePublication(id);assertNull(f.reservePublication(UUID.randomUUID()));
        assertFalse(f.rejectedPublication(id,exact,false));assertFalse(f.collected(id,exact,false));assertFalse(f.planted(true));
        assertEquals(Map.of(id,exact),f.published);assertTrue(f.pending.isEmpty());
        assertTrue(f.collected(id,exact,true));assertEquals(MunicipalForestryState.Phase.UNSEEDED,f.phase);assertFalse(f.collected(id,exact,true));
    }
    @Test void deniedNativeJoinCanRestoreOnlyItsOwnOriginalLot(){
        var f=forest();f.planted(true);f.grown(Map.of(BED,log(BED)));f.harvested(BED,log(BED),true,List.of(output(BED,"oak_log")));
        UUID id=UUID.randomUUID();var exact=f.reservePublication(id);
        assertFalse(f.rejectedPublication(UUID.randomUUID(),exact,true));assertFalse(f.rejectedPublication(id,output(BED,"apple"),true));
        assertTrue(f.rejectedPublication(id,exact,true));assertFalse(f.rejectedPublication(id,exact,true));assertEquals(List.of(exact),f.pending);
    }
    @Test void naturalLeafDistanceUpdatesAndAcceptedLootKeepActualOriginsAndIdentities(){
        var f=forest();var p=new Position(41,74,50);f.planted(true);f.grown(Map.of(BED,log(BED),p,leaf(p,1)));
        assertTrue(f.leafUpdated(p,leaf(p,1),leaf(p,7)));assertFalse(f.leafUpdated(p,leaf(p,1),leaf(p,6)));
        UUID id=UUID.randomUUID();var actual=output(p,"oak_sapling");assertTrue(f.nativeDecayed(p,leaf(p,7),true,Map.of(id,actual)));
        assertTrue(f.pending.isEmpty());assertEquals(Map.of(id,actual),f.published);assertFalse(f.nativeDecayed(p,leaf(p,7),true,Map.of(UUID.randomUUID(),actual)));
    }
    @Test void unexpectedNativeLeafLootOrEscapingCellsCannotBecomeStock(){
        var f=forest();var p=new Position(41,74,50);f.planted(true);
        var outside=new Position(BED.x()+7,BED.y(),BED.z());assertFalse(f.grown(Map.of(BED,log(BED),outside,log(outside))));
        assertTrue(f.grown(Map.of(BED,log(BED),p,leaf(p,7))));
        assertFalse(f.decayed(p,leaf(p,7),true,List.of(output(p,"oak_log"))));
        assertFalse(f.decayed(p,leaf(p,7),true,List.of(new MunicipalForestryState.Output(p,"minecraft:oak_sapling",2))));
        assertFalse(f.decayed(p,leaf(p,7),true,List.of(output(BED,"oak_sapling"))));assertTrue(f.pending.isEmpty());
    }
    @Test void optionalOriginalOwnerRoundTripPreservesPendingPublishedTreesAndAllMoney(){
        var f=forest();var p=new Position(41,74,50);f.planted(true);f.grown(Map.of(BED,log(BED),p,leaf(p,7)));
        f.nativeDecayed(p,leaf(p,7),true,Map.of(UUID.randomUUID(),output(p,"oak_sapling")));f.harvested(BED,log(BED),true,List.of(output(BED,"oak_log")));
        var state=owner(f);long money=state.totalGold();String saved=CityLifeCodec.encode(state);var restored=CityLifeCodec.decode(saved);
        assertEquals(saved,CityLifeCodec.encode(restored));assertEquals(money,restored.totalGold());
        var back=restored.district(SOURCE).forestry;assertEquals(f.pending,back.pending);assertEquals(f.published,back.published);
        assertEquals(f.generation,back.generation);assertEquals(f.phase,back.phase);
    }
    @Test void anUnbuiltFreshReservationCanPersistOnlyItsOriginalUnrealizedCommissioningSeed(){
        var state=owner(null);String unbuilt="f/1/1/workshop/0";
        var district=new MunicipalDistrict(unbuilt,true,true,true);var f=new MunicipalForestryState(state.infrastructureFingerprint(),unbuilt,new Position(100,72,100));
        f.phase=MunicipalForestryState.Phase.GROWING;district.forestry=f;state.municipalDistricts.put(unbuilt,district);
        String saved=CityLifeCodec.encode(state);assertEquals(saved,CityLifeCodec.encode(CityLifeCodec.decode(saved)));
        // A real harvested generation cannot borrow an absent source owner.
        assertTrue(f.grown(Map.of(f.bed,log(f.bed))));
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
    }
    @Test void olderOwnersWithoutForestryRetainTheirExactEncoding(){
        var state=owner(null);String saved=CityLifeCodec.encode(state);assertFalse(saved.contains("forestry"));
        assertEquals(saved,CityLifeCodec.encode(CityLifeCodec.decode(saved)));
    }
    @Test void malformedDuplicateOrReboundReceiptsAreRejectedByOriginalSaveBoundary(){
        var f=forest();f.planted(true);f.grown(Map.of(BED,log(BED)));f.harvested(BED,log(BED),true,List.of(output(BED,"oak_log")));f.reservePublication(UUID.randomUUID());
        String saved=CityLifeCodec.encode(owner(f));
        for(String mutation:List.of("source","fingerprint","duplicate","unknown","phase","outside")){
            var root=JsonParser.parseString(saved).getAsJsonObject();var row=savedForest(root);
            switch(mutation){
                case "source"->row.addProperty("supplier","f/1/1/workshop/0");
                case "fingerprint"->row.addProperty("infrastructure","e".repeat(64));
                case "duplicate"->row.getAsJsonArray("published").add(row.getAsJsonArray("published").get(0).deepCopy());
                case "unknown"->row.addProperty("syntheticStock",9);
                case "phase"->row.addProperty("phase","GROWING");
                case "outside"->row.getAsJsonArray("published").get(0).getAsJsonObject().getAsJsonObject("output").getAsJsonObject("position").addProperty("x",BED.x()+7);
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),mutation);
        }
    }
}
