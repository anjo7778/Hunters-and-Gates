package com.huntersandgates.client.settings;

import com.huntersandgates.country.CountryModel.Relation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CountryPresentationTest {
    @Test void publicStandingsHighlightOnlyFirstThree(){
        for(int position=1;position<=3;position++)assertEquals(CivicStyle.WARNING,CountryPresentation.positionColor(position));
        assertEquals(CivicStyle.ACCENT,CountryPresentation.positionColor(4));
    }
    @Test void actualDiplomaticStatesHaveDistinctColors(){
        assertEquals(CivicStyle.GOOD,CountryPresentation.relationColor(Relation.COOPERATIVE));
        assertEquals(CivicStyle.WARNING,CountryPresentation.relationColor(Relation.CLOSED));
        assertEquals(CivicStyle.MUTED,CountryPresentation.relationColor(Relation.NEUTRAL));
        assertEquals("Independent",CountryPresentation.guild(""));
        assertEquals("Guild of Stars",CountryPresentation.guild("Guild of Stars"));
    }
    @Test void countryTabsAndSelectorFitCommonViewports(){
        for(int[] screen:new int[][]{{320,240},{480,270},{640,360},{960,540},{1920,1080}}){
            var layout=new CivicLayout(screen[0],screen[1],true,61);
            var tabs=new CivicTabs(layout.left,layout.width,5,80);
            int selector=tabs.bottom()+8,body=selector+24;
            assertTrue(selector>tabs.bottom());
            assertTrue(layout.bottom-body>=32);
            for(int i=0;i<5;i++)assertTrue(tabs.x(i)+tabs.width(i)<=layout.left+layout.width);
        }
    }
}
