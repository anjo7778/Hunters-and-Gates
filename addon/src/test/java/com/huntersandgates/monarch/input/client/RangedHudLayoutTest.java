package com.huntersandgates.monarch.input.client;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class RangedHudLayoutTest {
    @Test void localDisplayDefaultsAreOptionalAndSeparateFromNativeVitals(){
        assertFalse(RangedHudLayout.DEFAULT.enabled());assertTrue(RangedHudLayout.DEFAULT.autoHide());
        assertEquals(RangedHudLayout.DEFAULT,RangedHudLayout.decode(RangedHudLayout.DEFAULT.encode()));
    }
    @Test void invalidNumbersNeverMoveDisplayOffScreenOrCreateUnboundedScale(){
        for(double invalid:new double[]{Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY,-1,2}){
            assertThrows(IllegalArgumentException.class,()->new RangedHudLayout(true,true,invalid,.4,1,.8));
            assertThrows(IllegalArgumentException.class,()->new RangedHudLayout(true,true,1,invalid,1,.8));
            assertThrows(IllegalArgumentException.class,()->new RangedHudLayout(true,true,1,.4,invalid,.8));
            assertThrows(IllegalArgumentException.class,()->new RangedHudLayout(true,true,1,.4,1,invalid));
        }
    }
    @Test void futureMalformedOrOversizedLocalRecordsAreRejected(){
        for(String invalid:new String[]{"2:true:true:1:0.4:1:0.8","1:yes:true:1:0.4:1:0.8","1:true:true:1:0.4:1:0.8:extra","x".repeat(193),"1:true:true:NaN:0.4:1:0.8"})
            assertThrows(IllegalArgumentException.class,()->RangedHudLayout.decode(invalid));
    }
    @Test void everyAllowedDisplayBoundaryRoundTrips(){
        for(double x:new double[]{0,1})for(double y:new double[]{0,1})for(double scale:new double[]{.65,1.5})for(double opacity:new double[]{.25,1}){
            var layout=new RangedHudLayout(true,false,x,y,scale,opacity);assertEquals(layout,RangedHudLayout.decode(layout.encode()));
        }
    }
    @Test void actualLocalSaveReopenRetainsOnlyDisplayChoices(@TempDir Path temporary)throws Exception{
        var file=temporary.resolve("config/layout.txt");var wanted=new RangedHudLayout(true,false,.63,.42,1.2,.55);wanted.save(file);
        assertEquals(wanted,RangedHudLayout.load(file));assertTrue(Files.size(file)<=192);
        try(var entries=Files.list(file.getParent())){assertEquals(1,entries.count(),"Atomic save must leave no temporary file");}
    }
    @Test void malformedExistingLocalFileIsPreservedOnRead(@TempDir Path temporary)throws Exception{
        var file=temporary.resolve("layout.txt");var bytes="future:unknown".getBytes(java.nio.charset.StandardCharsets.UTF_8);Files.write(file,bytes);
        assertEquals(RangedHudLayout.DEFAULT,RangedHudLayout.load(file));assertArrayEquals(bytes,Files.readAllBytes(file));
    }
    @Test void oversizedExistingLocalFileIsPreservedOnRead(@TempDir Path temporary)throws Exception{
        var file=temporary.resolve("layout.txt");var bytes=new byte[193];Files.write(file,bytes);
        assertEquals(RangedHudLayout.DEFAULT,RangedHudLayout.load(file));assertArrayEquals(bytes,Files.readAllBytes(file));
    }
}
