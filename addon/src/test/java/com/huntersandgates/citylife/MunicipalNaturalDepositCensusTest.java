package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic original-census codec controls, not native generation/mining evidence. */
final class MunicipalNaturalDepositCensusTest {
    private static final String GEOMETRY="a".repeat(64);
    private static MunicipalNaturalDepositCensus original(){return new MunicipalNaturalDepositCensus(9,GEOMETRY,5,-7,
            List.of(new MunicipalNaturalDepositCensus.Cell(2,70,2,"minecraft:stone"),
                    new MunicipalNaturalDepositCensus.Cell(2,71,4,"minecraft:iron_ore")),3);}
    @Test void mutableAvailabilityCannotRewriteTheOriginalGenerationWitness(){
        var original=original();var retired=original.retire(0);
        assertEquals(original.fingerprint(),retired.fingerprint());assertEquals(original.cells(),retired.cells());
        assertTrue(original.live(0));assertFalse(retired.live(0));assertTrue(retired.live(1));
        var loaded=MunicipalNaturalDepositCensus.decode(retired.encode(),9,GEOMETRY,5,-7).orElseThrow();
        assertEquals(retired.encode(),loaded.encode());assertFalse(loaded.live(0));
        var ledger=new MunicipalNaturalDepositLedger();assertTrue(ledger.retire(5,-7,original.fingerprint(),2,0));
        var stale=MunicipalNaturalDepositCensus.decode(original.encode(),9,GEOMETRY,5,-7).orElseThrow();
        assertTrue(stale.live(0));assertFalse(ledger.available(5,-7,stale.fingerprint(),2,0),"Older original chunk cannot revive a retired cell");
    }
    @Test void aCensusCannotBeMovedAcrossOriginalWorldGeometryOrChunks(){
        String raw=original().encode();
        assertTrue(MunicipalNaturalDepositCensus.decode(raw,10,GEOMETRY,5,-7).isEmpty());
        assertTrue(MunicipalNaturalDepositCensus.decode(raw,9,"b".repeat(64),5,-7).isEmpty());
        assertTrue(MunicipalNaturalDepositCensus.decode(raw,9,GEOMETRY,6,-7).isEmpty());
        assertTrue(MunicipalNaturalDepositCensus.decode(raw,9,GEOMETRY,5,-6).isEmpty());
    }
    @Test void initializedEmptyRemainsDistinctFromMissingOrMalformedProvenance(){
        var empty=new MunicipalNaturalDepositCensus(9,GEOMETRY,5,-7,List.of(),0);
        assertFalse(empty.encode().isEmpty());assertFalse(empty.live(0));
        assertTrue(MunicipalNaturalDepositCensus.decode(empty.encode(),9,GEOMETRY,5,-7).orElseThrow().cells().isEmpty());
        assertTrue(MunicipalNaturalDepositCensus.decode("",9,GEOMETRY,5,-7).isEmpty());
        assertTrue(MunicipalNaturalDepositCensus.decode("bad",9,GEOMETRY,5,-7).isEmpty());
    }
    @Test void corruptFutureOrExpandedRecordsCannotAuthorizeAnyCell(){
        for(String defect:new String[]{"schema","policy","boolean","decimal","string","extra","block","duplicate","mask","coordinate"}){
            var root=JsonParser.parseString(original().encode()).getAsJsonObject();var cells=root.getAsJsonArray("cells");
            switch(defect){
                case "schema"->root.addProperty("schema",2);
                case "policy"->root.addProperty("policy","future");
                case "boolean"->root.addProperty("chunkX",true);
                case "decimal"->root.addProperty("chunkX",5.0);
                case "string"->root.addProperty("chunkX","5");
                case "extra"->root.addProperty("extra",1);
                case "block"->cells.get(0).getAsJsonObject().addProperty("block","minecraft:diamond_ore");
                case "duplicate"->cells.add(cells.get(0).deepCopy());
                case "mask"->root.addProperty("live",4);
                case "coordinate"->cells.get(0).getAsJsonObject().addProperty("x",16);
            }
            assertTrue(MunicipalNaturalDepositCensus.decode(root.toString(),9,GEOMETRY,5,-7).isEmpty(),defect);
        }
    }
    @Test void prospectiveQuarryRetainsItsExactOriginalSoilAndResourceAuthorityAcrossRetirement(){
        var cells=List.of(new MunicipalNaturalDepositCensus.Cell(2,66,2,"minecraft:iron_ore"),
                new MunicipalNaturalDepositCensus.Cell(3,66,2,"minecraft:stone"),new MunicipalNaturalDepositCensus.Cell(2,67,2,"minecraft:dirt"));
        var quarry=MunicipalNaturalDepositCensus.quarry(9,GEOMETRY,5,-7,cells,7);assertTrue(quarry.quarry());
        var retired=quarry.retire(2);assertEquals(quarry.fingerprint(),retired.fingerprint());assertFalse(retired.live(2));
        assertEquals(retired.encode(),MunicipalNaturalDepositCensus.decode(retired.encode(),9,GEOMETRY,5,-7).orElseThrow().encode());
        assertThrows(IllegalArgumentException.class,()->new MunicipalNaturalDepositCensus(9,GEOMETRY,5,-7,cells,7));
        var relabeled=JsonParser.parseString(quarry.encode()).getAsJsonObject();relabeled.addProperty("schema",1);relabeled.addProperty("policy",MunicipalNaturalDepositCensus.POLICY);
        assertTrue(MunicipalNaturalDepositCensus.decode(relabeled.toString(),9,GEOMETRY,5,-7).isEmpty(),"Old witnesses may never gain natural soil authority");
    }
    @Test void quarryCannotAuthorizeABroaderOrDeeperFaceOrOnlyUnrelatedSoil(){
        var ore=new MunicipalNaturalDepositCensus.Cell(2,66,2,"minecraft:iron_ore");
        for(var extra:List.of(new MunicipalNaturalDepositCensus.Cell(4,66,2,"minecraft:stone"),
                new MunicipalNaturalDepositCensus.Cell(2,66,4,"minecraft:stone"),new MunicipalNaturalDepositCensus.Cell(2,74,2,"minecraft:dirt"))){
            var cells=new ArrayList<>(List.of(ore,extra));cells.sort(java.util.Comparator.comparingInt(MunicipalNaturalDepositCensus.Cell::key));
            assertThrows(IllegalArgumentException.class,()->MunicipalNaturalDepositCensus.quarry(9,GEOMETRY,5,-7,cells,3));
        }
        assertThrows(IllegalArgumentException.class,()->MunicipalNaturalDepositCensus.quarry(9,GEOMETRY,5,-7,List.of(new MunicipalNaturalDepositCensus.Cell(2,66,2,"minecraft:dirt")),1));
    }
    @Test void mutableCallerListsAndRepeatedPositionsCannotGrowAuthority(){
        var cells=new ArrayList<>(original().cells());var census=new MunicipalNaturalDepositCensus(9,GEOMETRY,5,-7,cells,3);
        cells.clear();assertEquals(2,census.cells().size());assertThrows(UnsupportedOperationException.class,()->census.cells().clear());
        var cell=original().cells().getFirst();
        assertThrows(IllegalArgumentException.class,()->new MunicipalNaturalDepositCensus(9,GEOMETRY,5,-7,List.of(cell,cell),3));
        assertThrows(IllegalArgumentException.class,()->new MunicipalNaturalDepositCensus.Cell(2,320,2,"minecraft:stone"));
        assertThrows(IllegalArgumentException.class,()->new MunicipalNaturalDepositCensus.Cell(2,70,2,null));
    }
}
