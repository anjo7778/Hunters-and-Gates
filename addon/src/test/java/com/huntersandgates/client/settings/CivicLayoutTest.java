package com.huntersandgates.client.settings;

import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CivicLayoutTest {
    @Test void compactAndDesktopPanelsRemainWithinViewport() {
        for(int w=320;w<=1920;w+=8)for(int h=240;h<=1080;h+=8)
            for(int footer:new int[]{37,61,79}){
                var layout=new CivicLayout(w,h,true,footer);
                assertTrue(layout.left>=0 && layout.left+layout.width<=w);
                assertTrue(layout.bodyX>=layout.left && layout.bodyWidth>0);
                assertTrue(layout.bodyX+layout.bodyWidth<=layout.left+layout.width);
                assertEquals(h-footer,layout.bottom);
                if(layout.wide){
                    assertEquals(layout.bodyX+layout.bodyWidth+6,layout.detailX);
                    assertEquals(layout.left+layout.width,layout.detailX+layout.detailWidth);
                    assertTrue(layout.bodyX>=layout.left+layout.railWidth+6);
                }
            }
    }
    @Test void sourceArtworkIsAnActualDecodableTexture() throws IOException {
        try(var in=getClass().getResourceAsStream("/assets/huntersgates/textures/gui/civic_theme.png")){
            assertNotNull(in);
            var image=ImageIO.read(in);
            assertNotNull(image);
            assertEquals(128,image.getWidth());
            assertEquals(64,image.getHeight());
        }
    }
    @Test void originalDetailedAtlasAndTwelveTileGridRemainValid() throws IOException {
        try(var in=getClass().getResourceAsStream("/assets/huntersgates/textures/gui/civic_detail.png")){
            assertNotNull(in);
            var image=ImageIO.read(in);
            assertNotNull(image);assertEquals(192,image.getWidth());assertEquals(96,image.getHeight());
        }
        for(int w=320;w<=1920;w+=8)for(int h=240;h<=1080;h+=8){
            var l=new CivicLayout(w,h,true,37,40);
            int reserved=TabletGrid.identityHeight(l.wide,h);
            var grid=new TabletGrid(l.bodyX+8,65+reserved,l.bodyWidth-16,l.bottom-72-reserved,l.wide);
            assertEquals(!l.wide&&h>=260?26:0,reserved);
            assertTrue(grid.y(0)>=65+reserved);
            if(reserved>0)assertTrue(grid.y(0)>=87,"Identity strip overlaps apps");
            assertTrue(grid.fits(),"Tablet grid overflow at "+w+"x"+h);
            for(int i=0;i<12;i++)for(int j=i+1;j<12;j++)
                assertTrue(grid.x(i)+grid.tileWidth<=grid.x(j)||grid.x(j)+grid.tileWidth<=grid.x(i)
                        ||grid.y(i)+grid.tileHeight<=grid.y(j)||grid.y(j)+grid.tileHeight<=grid.y(i));
        }
    }
    @Test void higherResolutionPanoramaDecodes() throws IOException {
        try(var in=getClass().getResourceAsStream("/assets/huntersgates/textures/gui/civic_panorama.png")){
            assertNotNull(in);var image=ImageIO.read(in);assertNotNull(image);
            assertEquals(256,image.getWidth());assertEquals(64,image.getHeight());
        }
    }
    @Test void normalAutoScaleCanUseCompactAndScaleTwoCanUseDesktop() {
        assertFalse(new CivicLayout(480,270,true,79).wide);
        assertTrue(new CivicLayout(800,450,true,79).wide);
        assertFalse(new CivicLayout(800,450,false,61).wide);
    }
}
