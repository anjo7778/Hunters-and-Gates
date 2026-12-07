package com.huntersandgates.society;

import com.huntersandgates.society.network.SocietyDirectory.*;
import com.huntersandgates.society.network.SocietyView.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SocietyDirectoryTest {
    private static Row row(String id,String title){return new Row(id,title,List.of("Public detail"),List.of());}
    @Test void exactSourceSectionsBeforePagination(){
        var directory=new Projection(Page.SERVICES);
        directory.section(Section.PROVIDERS);
        for(int i=0;i<45;i++)directory.add(row("provider"+i,"Your contract named Insurance "+i));
        var insurance=row("insurance","Hunter insurance");directory.section(Section.INSURANCE).add(insurance);
        var contract=row("contract","A completed order with a misleading title");directory.section(Section.CONTRACTS).add(contract);
        assertEquals(List.of(insurance),directory.matching(new Selection(Section.INSURANCE,"")));
        assertEquals(List.of(contract),directory.matching(new Selection(Section.CONTRACTS,"")));
        assertEquals(45,directory.matching(new Selection(Section.PROVIDERS,"insurance")).size());
        assertEquals(47,directory.rows().size());
        assertTrue(Section.parse(Page.SERVICES,"auctions").isEmpty());
        assertThrows(IllegalArgumentException.class,()->directory.matching(new Selection(Section.AUCTIONS,"")));
    }
    @Test void onlyAnActualOfferBypassesSectionAndTextSearch(){
        var directory=new Projection(Page.SERVICES);
        directory.section(Section.ORDERS).add(row("order","Work order"));
        var quote=new Row("quote","Actual offer",List.of("350 Credits"),List.of(new Action("accept_offer","Accept service","Confirm")));
        directory.pinQuote(quote);
        assertEquals(List.of(quote),directory.matching(new Selection(Section.CONTRACTS,"nothing matches")));
        assertEquals(quote,directory.rows().getFirst());
        assertThrows(IllegalArgumentException.class,()->directory.pinQuote(row("fake","Service offer")));
    }
    @Test void unicodeCaseNormalizationDoesNotRejectBoundedInput(){
        String query="\u0130".repeat(128);
        assertDoesNotThrow(()->new Selection(Section.ALL,query));
        assertThrows(IllegalArgumentException.class,()->new Selection(Section.ALL,"x".repeat(129)));
    }
    @Test void everyPageHasAValidatedSectionList(){
        for(Page page:Page.values()){
            var list=Section.forPage(page);assertTrue(list.size()>1);
            assertEquals(Section.ALL,list.getFirst());
            for(var section:list)assertEquals(section,Section.parse(page,section.key()).orElseThrow());
        }
    }
}
