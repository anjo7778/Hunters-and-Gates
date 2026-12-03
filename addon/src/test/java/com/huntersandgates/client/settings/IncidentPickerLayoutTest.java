package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class IncidentPickerLayoutTest {
    @Test void allBoundedRostersFitAndEveryCandidateIsReachable(){
        for(int h=190;h<=1080;h++)for(int count=0;count<=12;count++){
            var base=new IncidentPickerLayout(h,count,0);
            assertTrue(base.rowsPerPage>=1&&base.rowsPerPage<=8);
            int covered=0;
            for(int page=0;page<base.pages;page++){
                var layout=new IncidentPickerLayout(h,count,page);
                assertEquals(covered,layout.first);
                for(int i=layout.first;i<layout.end;i++){
                    assertTrue(layout.y(i)>=IncidentPickerLayout.TOP);
                    assertTrue(layout.y(i)+IncidentPickerLayout.ROW_HEIGHT<=h-IncidentPickerLayout.FOOTER_RESERVE);
                    assertEquals(page,layout.pageFor(i));
                }
                covered=layout.end;
            }
            assertEquals(count,covered);
            assertEquals(0,new IncidentPickerLayout(h,count,-20).page);
            assertEquals(base.pages-1,new IncidentPickerLayout(h,count,100).page);
        }
    }
    @Test void compactAndEmptyPagesNeverInventOrOverlapRows(){
        var compact=new IncidentPickerLayout(190,12,0);
        assertEquals(2,compact.rowsPerPage);
        assertEquals(6,compact.pages);
        assertThrows(IllegalArgumentException.class,()->compact.y(2));
        assertThrows(IllegalArgumentException.class,()->compact.pageFor(12));
        var empty=new IncidentPickerLayout(190,0,10);
        assertEquals(1,empty.pages);assertEquals(0,empty.first);assertEquals(0,empty.end);
        assertThrows(IllegalArgumentException.class,()->empty.y(0));
        assertThrows(IllegalArgumentException.class,()->new IncidentPickerLayout(189,1,0));
        assertThrows(IllegalArgumentException.class,()->new IncidentPickerLayout(190,13,0));
    }
}
