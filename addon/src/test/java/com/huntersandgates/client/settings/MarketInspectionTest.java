package com.huntersandgates.client.settings;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.client.settings.MarketInspectionData.*;

final class MarketInspectionTest {
    private static Entry entry(String id,String type,int count,int damage,int max,List<String> lines,boolean claimable){
        return new Entry(id,id,type,count,damage,max,lines,claimable);
    }
    private static final Entry A=entry("a","minecraft:diamond_sword",1,87,1561,
            List.of("Reserve 1000000000 Credits · funded bid 0","Closes on society day 42 · your auction"),false);
    private static final Entry B=entry("b","minecraft:diamond_sword",1,1,1561,
            List.of("Reserve 5 Credits · funded bid 10","Closes on society day 44"),false);
    private static final Entry C=entry("c","minecraft:stick",64,0,0,
            List.of("Your item is ready to collect with its saved components."),true);
    @Test void actualTermsAndConditionRemainDistinctFromFixedPrices(){
        var rows=new ArrayList<>(List.of(C,B,A));var d=MarketInspectionData.from(40,rows,"a");rows.clear();
        assertEquals(40,d.day());assertEquals(A,d.selected());assertEquals(List.of(B,C),d.alternatives());
        assertEquals(1474,A.remaining());assertEquals("1474 / 1561",A.condition());
        assertEquals("Not damageable",C.condition());assertNull(C.auction());
        assertEquals(new AuctionTerms(1000000000L,0,42,true),A.auction());
        assertEquals(new AuctionTerms(5,10,44,false),B.auction());
        assertTrue(d.comparisonNote(B).startsWith("Same item type and quantity"));
        assertTrue(d.comparisonNote(C).startsWith("Different item types"));
        assertThrows(IllegalArgumentException.class,()->d.comparisonNote(A));
        assertThrows(UnsupportedOperationException.class,()->d.alternatives().clear());
        var quantity=entry("d",A.itemId(),2,0,1561,A.lines(),false);
        assertTrue(MarketInspectionData.from(40,List.of(A,quantity),"a").comparisonNote(quantity).startsWith("Same item type, different quantities"));
    }
    @Test void unknownOrDuplicateRecordsNeverInventPricesOrComparisons(){
        assertThrows(IllegalArgumentException.class,()->MarketInspectionData.from(40,List.of(A,A,B),"a"));
        assertEquals(List.of(C),MarketInspectionData.from(40,List.of(A,B,B,C),"a").alternatives());
        assertTrue(MarketInspectionData.from(40,List.of(A),"a").alternatives().isEmpty());
        assertThrows(IllegalArgumentException.class,()->MarketInspectionData.from(40,List.of(B),"a"));
        for(var price:List.of("Reserve 0 Credits · funded bid 0","Reserve 5 Credits · funded bid 4",
                "Reserve 999999999999999999999 Credits · funded bid 0","not a price"))
            assertNull(entry("x","minecraft:stick",1,0,0,List.of(price,"Closes on society day 0"),false).auction());
        assertNull(entry("x","minecraft:stick",1,0,0,A.lines(),true).auction());
    }
    @Test void readingControlsRemainClearAtWideAndCompactScales(){
        var d=MarketInspectionData.from(40,List.of(A,B,C),"a");
        assertTrue(d.sideBySide(400,232));assertFalse(d.sideBySide(399,232));assertFalse(d.sideBySide(400,231));
        for(int w=120;w<=680;w+=4)for(int h=160;h<=1080;h+=17)for(boolean compare:new boolean[]{false,true}){
            int top=compare?(d.sideBySide(w,h)?132:88):64;
            for(int count:new int[]{0,1,2,12,32,128}){
                var first=new ReadingLayout(h,top,11,count,0);int seen=0;
                for(int page=0;page<first.pages;page++){
                    var r=new ReadingLayout(h,top,11,count,page);assertEquals(seen,r.first);
                    for(int i=r.first;i<r.end;i++){assertTrue(r.y(i)>=top&&r.y(i)+11<=r.footer);seen++;}
                }
                assertEquals(count,seen);
            }
        }
    }
}
