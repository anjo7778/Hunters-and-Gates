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
    private static MunicipalNaturalDepositCensus stair(){
        var cells=new ArrayList<>(List.of(
                new MunicipalNaturalDepositCensus.Cell(3,67,2,"minecraft:stone"),
                new MunicipalNaturalDepositCensus.Cell(2,68,2,"minecraft:stone"),
                new MunicipalNaturalDepositCensus.Cell(4,68,2,"minecraft:iron_ore"),
                new MunicipalNaturalDepositCensus.Cell(4,69,2,"minecraft:stone"),
                new MunicipalNaturalDepositCensus.Cell(3,68,2,"minecraft:stone"),
                new MunicipalNaturalDepositCensus.Cell(3,69,2,"minecraft:dirt"),
                new MunicipalNaturalDepositCensus.Cell(3,70,2,"minecraft:dirt"),
                new MunicipalNaturalDepositCensus.Cell(3,71,2,"minecraft:stone")));
        cells.sort(java.util.Comparator.comparingInt(MunicipalNaturalDepositCensus.Cell::key));
        return MunicipalNaturalDepositCensus.stairQuarry(9,GEOMETRY,5,-7,cells,MunicipalNaturalDepositCensus.mask(cells.size()),
                new MunicipalNaturalDepositCensus.Position(4,68,2),List.of(new MunicipalNaturalDepositCensus.Position(2,69,2),new MunicipalNaturalDepositCensus.Position(3,68,2)));
    }
    @Test void stairRoutePreservesReadOnlyRoofsAndImmutableRetirement(){
        var original=stair();assertTrue(original.stairway());assertTrue(original.quarry());
        int mineable=0,roofs=0;
        for(var cell:original.cells()){if(original.mineable(cell))mineable++;else roofs++;}
        assertEquals(4,mineable);assertEquals(4,roofs);
        var retired=original.retire(0);assertEquals(original.fingerprint(),retired.fingerprint());
        assertEquals(original.access(),retired.access());assertEquals(original.target(),retired.target());
        assertEquals(retired.encode(),MunicipalNaturalDepositCensus.decode(retired.encode(),9,GEOMETRY,5,-7).orElseThrow().encode());
        assertThrows(UnsupportedOperationException.class,()->original.access().clear());
    }
    @Test void stairCannotInventAnEntranceSkipADeepStepOrRelabelRoofAuthority(){
        for(String defect:List.of("jump","direction","target","buried_mouth","outside","copper","width","depth","policy","extra")){
            var root=JsonParser.parseString(stair().encode()).getAsJsonObject();var route=root.getAsJsonArray("access");var cells=root.getAsJsonArray("cells");
            switch(defect){
                case "jump"->route.get(1).getAsJsonObject().addProperty("y",67);
                case "direction"->route.get(0).getAsJsonObject().addProperty("z",3);
                case "target"->root.getAsJsonObject("target").addProperty("x",5);
                case "buried_mouth"->{var cell=cells.get(cells.size()-1).getAsJsonObject();cell.addProperty("x",2);cell.addProperty("y",69);}
                case "outside"->cells.get(cells.size()-1).getAsJsonObject().addProperty("x",8);
                case "copper"->cells.get(cells.size()-1).getAsJsonObject().addProperty("block","minecraft:copper_ore");
                case "width"->route.get(1).getAsJsonObject().addProperty("x",4);
                case "depth"->{for(int i=0;i<5;i++)route.add(route.get(0).deepCopy());}
                case "policy"->root.addProperty("policy",MunicipalNaturalDepositCensus.QUARRY_POLICY);
                case "extra"->root.getAsJsonObject("target").addProperty("renewable",true);
            }
            assertTrue(MunicipalNaturalDepositCensus.decode(root.toString(),9,GEOMETRY,5,-7).isEmpty(),defect);
        }
    }

    @Test void stoneStairAccessCannotUpgradeOldOreWitnessesOrMineItsSupports(){
        var original=stair();String oldBytes=original.encode();var cells=new ArrayList<MunicipalNaturalDepositCensus.Cell>();
        for(var cell:original.cells())cells.add(cell.position().equals(original.target())
                ?new MunicipalNaturalDepositCensus.Cell(cell.x(),cell.y(),cell.z(),"minecraft:stone"):cell);
        var stone=MunicipalNaturalDepositCensus.stoneStairQuarry(9,GEOMETRY,5,-7,cells,MunicipalNaturalDepositCensus.mask(cells.size()),original.target(),original.access());
        assertTrue(stone.stairway());assertEquals(4,stone.cells().stream().filter(stone::mineable).count());
        assertEquals(4,JsonParser.parseString(stone.encode()).getAsJsonObject().get("schema").getAsInt());
        assertEquals(stone.encode(),MunicipalNaturalDepositCensus.decode(stone.encode(),9,GEOMETRY,5,-7).orElseThrow().encode());
        assertEquals(stone.fingerprint(),stone.retire(0).fingerprint());
        assertEquals(oldBytes,original.encode());assertEquals(oldBytes,MunicipalNaturalDepositCensus.decode(oldBytes,9,GEOMETRY,5,-7).orElseThrow().encode());
        assertThrows(IllegalArgumentException.class,()->MunicipalNaturalDepositCensus.stairQuarry(9,GEOMETRY,5,-7,cells,255,original.target(),original.access()));
        assertThrows(IllegalArgumentException.class,()->MunicipalNaturalDepositCensus.stoneStairQuarry(9,GEOMETRY,5,-7,original.cells(),255,original.target(),original.access()));
        var mixed=JsonParser.parseString(stone.encode()).getAsJsonObject();mixed.addProperty("policy",MunicipalNaturalDepositCensus.STAIR_POLICY);
        assertTrue(MunicipalNaturalDepositCensus.decode(mixed.toString(),9,GEOMETRY,5,-7).isEmpty());
    }

}
