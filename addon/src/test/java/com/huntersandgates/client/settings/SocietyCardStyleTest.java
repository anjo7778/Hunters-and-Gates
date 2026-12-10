package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SocietyCardStyleTest {
    @Test void projectedRankRemainsTextAndNameIsNotAltered(){
        var r=new Row("hunter","[S] Name [A]",List.of("Career"),List.of());
        var card=SocietyCardStyle.from(Page.HUNTERS,r);
        assertEquals("S",card.rank());
        assertEquals("Name [A]",card.title());
        assertEquals("[S] Name [A]",r.title());
        assertEquals(List.of("Career"),r.lines());
        assertEquals("",SocietyCardStyle.from(Page.MARKET,r).rank());
    }
    @Test void everyPageHasDistinctDirectoryIdentity(){
        var r=new Row("record","Record",List.of("Details"),List.of());
        assertEquals(Page.values().length,java.util.Arrays.stream(Page.values()).map(p->SocietyCardStyle.from(p,r).category()).distinct().count());
        assertEquals(Page.values().length,java.util.Arrays.stream(Page.values()).map(p->SocietyCardStyle.from(p,r).icon()).distinct().count());
    }
    @Test void actualOfferActionOverridesPageAndNotJustUserTitle(){
        var r=new Row("offer","Service offer · 350 Credits",List.of("Actual quote"),List.of(new Action("accept_offer","Accept service","Review quote")));
        for(Page page:Page.values())assertEquals("SERVICE QUOTE",SocietyCardStyle.from(page,r).category());
        assertEquals("MARKET LISTING",SocietyCardStyle.from(Page.MARKET,new Row("item",r.title(),List.of(),List.of())).category());
    }
    @Test void fixedPriceRowsRemainDistinctFromAuctionsAndWarehouse(){
        var fixed=new Row("lot","Original sword ×1",List.of("Fixed price · 100 gold total"),List.of());
        var sale=new Row("fixed-listing","List held item at fixed price",List.of("Sword"),List.of());
        var auction=new Row("auction","Sword",List.of("Reserve 100 gold · funded bid 0"),List.of());
        var claim=new Row("claimed","Warehouse · Sword",List.of("Ready"),List.of(new Action("lot_claim","Collect item","")));
        assertEquals("FIXED PRICE",SocietyCardStyle.from(Page.MARKET,fixed).category());
        assertEquals("FIXED PRICE",SocietyCardStyle.from(Page.MARKET,sale).category());
        assertEquals("MARKET LISTING",SocietyCardStyle.from(Page.MARKET,auction).category());
        assertEquals("WAREHOUSE",SocietyCardStyle.from(Page.MARKET,claim).category());
        assertEquals("Original sword ×1",SocietyCardStyle.from(Page.MARKET,fixed).title());
    }
    @Test void malformedRankAndOtherTitlesStayIntact(){
        for(String title:List.of("[S] ","[S?] Hunter","Hunter","[A]")){
            var card=SocietyCardStyle.from(Page.HUNTERS,new Row("record",title,List.of(),List.of()));
            assertEquals(title,card.title());
            assertEquals("",card.rank());
        }
    }
}
