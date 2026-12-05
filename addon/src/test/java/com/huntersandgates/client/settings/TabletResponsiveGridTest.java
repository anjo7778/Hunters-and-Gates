package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class TabletResponsiveGridTest {
    @Test void shortWideGridReflowsWithoutOverlaps(){
        var grid=new TabletGrid(28,65,424,63,false);
        assertEquals(6,grid.columns);
        assertEquals(2,grid.rows);
        assertTrue(grid.fits());
        verify(grid);
    }
    @Test void ordinaryAndDesktopLayoutsRetainFourColumns(){
        for(var grid:new TabletGrid[]{
            new TabletGrid(28,65,424,172,false),
            new TabletGrid(28,65,300,98,false),
            new TabletGrid(180,65,600,350,true)
        }){
            assertEquals(4,grid.columns);
            assertEquals(3,grid.rows);
            assertTrue(grid.fits());
            verify(grid);
        }
    }
    @Test void tournamentAppRemainsReachableAcrossSupportedGuiScales(){
        for(int count:new int[]{13,14})for(int w=320;w<=1920;w+=16)for(int h=240;h<=1080;h+=16){
            var layout=new CivicLayout(w,h,true,37,40);
            int reserved=TabletGrid.identityHeight(layout.wide,h);
            var grid=new TabletGrid(layout.bodyX+8,65+reserved,layout.bodyWidth-16,
                    layout.bottom-72-reserved,layout.wide,count);
            assertTrue(grid.fits(),count+" apps overflow at "+w+"x"+h);
            verify(grid);
        }
        var shortGrid=new TabletGrid(28,65,424,63,false,13);
        assertEquals(2,shortGrid.rows);
        assertTrue(shortGrid.fits());
        verify(shortGrid);
    }
    private static void verify(TabletGrid grid){
        for(int i=0;i<grid.count;i++){
            assertTrue(grid.x(i)>=grid.left&&grid.x(i)+grid.tileWidth<=grid.left+grid.width);
            assertTrue(grid.y(i)>=grid.top&&grid.y(i)+grid.tileHeight<=grid.top+grid.height);
            for(int j=i+1;j<grid.count;j++)assertTrue(grid.x(i)+grid.tileWidth<=grid.x(j)
                ||grid.x(j)+grid.tileWidth<=grid.x(i)
                ||grid.y(i)+grid.tileHeight<=grid.y(j)
                ||grid.y(j)+grid.tileHeight<=grid.y(i));
        }
    }
}
