package com.huntersandgates.client.settings;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.client.settings.SocietyOverviewData.*;

final class SocietyOverviewTest {
    private static Entry row(String id,String line){return new Entry(id,id,List.of(line));}
    private static final Entry SOCIETY=row("society","12 native Hunter identities · 3 guilds"),
            LIFE=row("life","7 biographies · 4 academy organizations"),
            CIVIC=row("civil","8 registrations · 1 recorded cases"),
            WORK=row("work","Life backlog: 0 · Association backlog: 2"),
            CAPACITY=row("registry-capacity","5 additional native identities await registry capacity.");
    @Test void usesStableSourceRecordsAndExactPublicCounts(){
        var fake=row("random-guild","999 native Hunter identities · 999 guilds");
        var rows=new ArrayList<>(List.of(fake,CIVIC,CAPACITY,WORK,LIFE,SOCIETY));
        var d=SocietyOverviewData.from(42,rows);rows.clear();
        assertEquals(42,d.day());assertEquals(List.of(SOCIETY,LIFE,CIVIC),d.summaries());
        assertEquals(List.of(WORK,CAPACITY),d.notices());assertTrue(d.hasCoreRecords());
        assertEquals(List.of(12,3,7,4,8,1),d.metrics().stream().map(Metric::value).toList());
        assertFalse(d.includes("random-guild"));
        assertThrows(UnsupportedOperationException.class,()->d.notices().clear());
    }
    @Test void missingOrAmbiguousRecordsDoNotInventCountsOrNotices(){
        var partial=SocietyOverviewData.from(42,List.of(SOCIETY,WORK));
        assertFalse(partial.hasCoreRecords());assertEquals(2,partial.metrics().size());assertEquals(List.of(WORK),partial.notices());
        assertFalse(partial.showMetricGrid(680,680));
        var duplicate=SocietyOverviewData.from(42,List.of(SOCIETY,SOCIETY,LIFE,CIVIC,WORK));
        assertFalse(duplicate.includes("society"));assertEquals(4,duplicate.metrics().size());
        assertFalse(duplicate.hasCoreRecords());
        var malformed=SocietyOverviewData.from(42,List.of(row("society","9999999999999999 native Hunter identities · 3 guilds"),LIFE,CIVIC,WORK));
        assertTrue(malformed.hasCoreRecords());assertEquals(4,malformed.metrics().size());
        var empty=SocietyOverviewData.from(0,List.of());
        assertTrue(empty.summaries().isEmpty());assertTrue(empty.notices().isEmpty());assertFalse(empty.hasCoreRecords());
    }
    @Test void bothDashboardLayoutsLeaveSpaceForPageControls(){
        var d=SocietyOverviewData.from(42,List.of(SOCIETY,LIFE,CIVIC,WORK));
        assertTrue(d.showMetricGrid(360,232));assertFalse(d.showMetricGrid(359,232));assertFalse(d.showMetricGrid(360,231));
        for(int w=120;w<=680;w+=4)for(int h=160;h<=1080;h+=17)for(boolean notices:new boolean[]{false,true}){
            int top=!notices&&d.showMetricGrid(w,h)?146:64;
            for(int count:new int[]{0,1,2,12,32,128}){
                var first=new ReadingLayout(h,top,11,count,0);int seen=0;
                for(int page=0;page<first.pages;page++){
                    var reading=new ReadingLayout(h,top,11,count,page);assertEquals(seen,reading.first);
                    for(int i=reading.first;i<reading.end;i++){
                        assertTrue(reading.y(i)>=top&&reading.y(i)+11<=reading.footer);seen++;
                    }
                }
                assertEquals(count,seen);
            }
        }
    }
}
