package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalFreightDispatchOrderTest {
    @Test void continuouslyEligibleDestinationsRotateAcrossSaveReload(){
        var state=new CityLifeState();state.bind("a".repeat(64));
        var attempts=new ArrayList<Integer>();
        for(int i=0;i<9;i++){
            state.municipalFreightCursor=MunicipalFreightDispatchOrder.next(
                    state.municipalFreightCursor,3,index->{attempts.add(index);return true;});
            state=CityLifeCodec.decode(CityLifeCodec.encode(state));
        }
        assertEquals(List.of(0,1,2,0,1,2,0,1,2),attempts);
        assertEquals(0,state.municipalFreightCursor);
    }

    @Test void blockedDestinationsAreSkippedAndOnlyOneBookingCanSucceed(){
        var attempts=new ArrayList<Integer>();
        int next=MunicipalFreightDispatchOrder.next(1,4,index->{attempts.add(index);return index==3;});
        assertEquals(List.of(1,2,3),attempts);
        assertEquals(0,next);
        attempts.clear();
        assertEquals(2,MunicipalFreightDispatchOrder.next(2,4,index->{attempts.add(index);return false;}));
        assertEquals(List.of(2,3,0,1),attempts);
        attempts.clear();
        assertEquals(0,MunicipalFreightDispatchOrder.next(0,0,index->{fail("No destination exists");return true;}));
        assertTrue(attempts.isEmpty());
        assertEquals(2,MunicipalFreightDispatchOrder.next(7,3,index->true));
        assertEquals(0,MunicipalFreightDispatchOrder.next(0,1,index->true));
    }

    @Test void absentCursorPreservesLegacySaveAndInvalidValuesAreRejected(){
        var state=new CityLifeState();state.bind("b".repeat(64));
        String legacy=CityLifeCodec.encode(state);
        var root=JsonParser.parseString(legacy).getAsJsonObject();
        assertFalse(root.has("municipalFreightCursor"));
        assertEquals(legacy,CityLifeCodec.encode(CityLifeCodec.decode(legacy)));
        state.municipalFreightCursor=CityLifeState.MAX_DEVELOPMENT_SITES-1;
        assertEquals(state.municipalFreightCursor,CityLifeCodec.decode(CityLifeCodec.encode(state)).municipalFreightCursor);
        for(int invalid:new int[]{-1,CityLifeState.MAX_DEVELOPMENT_SITES}){
            var changed=root.deepCopy();changed.addProperty("municipalFreightCursor",invalid);
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(changed.toString()));
        }
    }
}
