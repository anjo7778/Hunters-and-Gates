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
    private static void verify(TabletGrid grid){
        for(int i=0;i<12;i++){
            assertTrue(grid.x(i)>=grid.left&&grid.x(i)+grid.tileWidth<=grid.left+grid.width);
            assertTrue(grid.y(i)>=grid.top&&grid.y(i)+grid.tileHeight<=grid.top+grid.height);
            for(int j=i+1;j<12;j++)assertTrue(grid.x(i)+grid.tileWidth<=grid.x(j)
                ||grid.x(j)+grid.tileWidth<=grid.x(i)
                ||grid.y(i)+grid.tileHeight<=grid.y(j)
                ||grid.y(j)+grid.tileHeight<=grid.y(i));
        }
    }
}
