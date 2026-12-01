package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SocietyDashboardTest {
    private static Row row(String id,String detail){
        return new Row(id,id,List.of(detail),List.of());
    }
    private static Snapshot snapshot(boolean healthy,Page page,List<Row> rows){
        return new Snapshot(page,0,rows.size(),1,32,healthy,true,"loaded","Ready",rows);
    }
    private static final Row SOCIETY=row("society","2734 native Hunter identities · 200 guilds");
    private static final Row LIFE=row("life","2734 biographies · 0 academy organizations");
    private static final Row CIVIL=row("civil","2734 registrations · 5 recorded cases");
    @Test void readsExactPublicProjectionWithoutAssumingZeroOrInventingValues(){
        assertEquals(new SocietyDashboard(2734,200,2734,0,2734,5),
                SocietyDashboard.from(snapshot(true,Page.OVERVIEW,List.of(SOCIETY,LIFE,CIVIL))));
    }
    @Test void hidesSummaryForIncompleteOrUnhealthyOrOtherPage(){
        assertNull(SocietyDashboard.from(null));
        assertNull(SocietyDashboard.from(snapshot(true,Page.OVERVIEW,List.of(SOCIETY,CIVIL))));
        assertNull(SocietyDashboard.from(snapshot(false,Page.OVERVIEW,List.of(SOCIETY,LIFE,CIVIL))));
        assertNull(SocietyDashboard.from(snapshot(true,Page.MARKET,List.of(SOCIETY,LIFE,CIVIL))));
    }
    @Test void malformedCountsFailClosed(){
        assertNull(SocietyDashboard.from(snapshot(true,Page.OVERVIEW,List.of(row("society","2147483648 native Hunter identities · 0 guilds"),LIFE,CIVIL))));
        assertNull(SocietyDashboard.from(snapshot(true,Page.OVERVIEW,List.of(SOCIETY,row("life","unknown"),CIVIL))));
        assertNull(SocietyDashboard.from(snapshot(true,Page.OVERVIEW,List.of(SOCIETY,LIFE,row("civil","1 registrations · -1 recorded cases")))));
    }
}
