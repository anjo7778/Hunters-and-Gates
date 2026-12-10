package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalNaturalDepositLedgerTest {
    private static final String CENSUS="b".repeat(64);
    private static CityLifeState city(){var state=new CityLifeState();assertTrue(state.bind("a".repeat(64)));return state;}
    @Test void originalCellRetirementSurvivesTheOriginalOwnerCodecWithoutChangingMoney(){
        var state=city();String before=CityLifeCodec.encode(state);long gold=state.totalGold();
        assertFalse(before.contains("naturalDeposits"));
        assertTrue(state.naturalDeposits.retire(5,-7,CENSUS,32,31));
        var saved=CityLifeCodec.encode(state);var reopened=CityLifeCodec.decode(saved);
        assertEquals(saved,CityLifeCodec.encode(reopened));assertEquals(gold,reopened.totalGold());
        assertFalse(reopened.naturalDeposits.available(5,-7,CENSUS,32,31));
        assertFalse(reopened.naturalDeposits.retire(5,-7,CENSUS,32,31));
        assertTrue(reopened.naturalDeposits.available(5,-7,CENSUS,32,30));
        assertEquals(before,CityLifeCodec.encode(city()),"Old records gain no implicit resource authority");
    }
    @Test void aChangedCensusOrCellCountCannotRemintAnyOriginalChunk(){
        var ledger=new MunicipalNaturalDepositLedger();assertTrue(ledger.retire(1,2,CENSUS,32,0));
        assertFalse(ledger.available(1,2,"c".repeat(64),32,1));
        assertFalse(ledger.retire(1,2,CENSUS,31,1));
        assertEquals(1,ledger.size());assertTrue(ledger.available(1,2,CENSUS,32,1));
    }
    @Test void everyOriginalCellIsFiniteIncludingTheHighestMaskBit(){
        var ledger=new MunicipalNaturalDepositLedger();
        for(int index=0;index<32;index++)assertTrue(ledger.retire(-1,0,CENSUS,32,index));
        assertEquals(0xffffffffL,ledger.chunks().getFirst().retired());
        for(int index=0;index<32;index++)assertFalse(ledger.available(-1,0,CENSUS,32,index));
        assertThrows(IllegalArgumentException.class,()->ledger.retire(0,0,CENSUS,32,32));
        assertThrows(IllegalArgumentException.class,()->ledger.retire(0,0,CENSUS,0,0));
    }
    @Test void capacityCannotDiscardSpentHistoryToAuthorizeAnotherChunk(){
        var ledger=new MunicipalNaturalDepositLedger();
        for(int x=0;x<MunicipalNaturalDepositLedger.MAX_CHUNKS;x++)assertTrue(ledger.retire(x,0,CENSUS,1,0));
        assertFalse(ledger.retire(MunicipalNaturalDepositLedger.MAX_CHUNKS,0,CENSUS,1,0));
        assertFalse(ledger.retire(0,0,CENSUS,1,0));assertEquals(MunicipalNaturalDepositLedger.MAX_CHUNKS,ledger.size());
    }
    @Test void malformedOrDuplicateDepletionCannotBecomeAnEmptyFreshLedger(){
        var state=city();state.naturalDeposits.retire(5,-7,CENSUS,2,0);String original=CityLifeCodec.encode(state);
        for(String defect:new String[]{"schema","census","zero","outside_mask","duplicate","empty","unbound","coordinate"}){
            var root=JsonParser.parseString(original).getAsJsonObject();var extension=root.getAsJsonObject("naturalDeposits");
            var chunks=extension.getAsJsonArray("chunks");var row=chunks.get(0).getAsJsonObject();
            switch(defect){
                case "schema"->extension.addProperty("schema",2);
                case "census"->row.addProperty("census","bad");
                case "zero"->row.addProperty("retired",0);
                case "outside_mask"->row.addProperty("retired",4);
                case "duplicate"->chunks.add(row.deepCopy());
                case "empty"->chunks.remove(0);
                case "unbound"->root.addProperty("infrastructure","");
                case "coordinate"->row.addProperty("x",125001);
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),defect);
        }
    }
}
