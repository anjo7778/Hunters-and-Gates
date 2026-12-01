package com.huntersandgates.appearance;

import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class EyeAnchorTest {
    @TempDir Path directory;

    @Test void defaultPreservesTheOriginalHeadPosition(){
        assertEquals(2.0/16,EyeAnchor.DEFAULT.modelX(),1e-9);
        assertEquals(-3.5/16,EyeAnchor.DEFAULT.modelY(),1e-9);
        assertEquals(-4.04/16,EyeAnchor.DEFAULT.modelZ(),1e-9);
        assertEquals(EyeAnchor.DEFAULT,EyeAnchor.decode(EyeAnchor.DEFAULT.encode()));
    }
    @Test void normalizedFaceCoordinatesAreBoundedAndResolutionIndependent(){
        var left=new EyeAnchor(.25,.5,.8);
        var right=new EyeAnchor(.75,.5,1.2);
        assertEquals(-left.modelX(),right.modelX(),1e-9);
        assertEquals(left.modelY(),right.modelY(),1e-9);
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,0,1})
            assertThrows(IllegalArgumentException.class,()->new EyeAnchor(invalid,.5,1));
        assertThrows(IllegalArgumentException.class,()->new EyeAnchor(.5,.5,2));
    }
    @Test void localPlacementCanBeSavedResetAndCorruptDataFailsClosed()throws Exception{
        var path=directory.resolve("eye.txt");
        assertEquals(EyeAnchor.DEFAULT,EyeAnchorStore.load(path));
        var value=new EyeAnchor(.30,.61,.8);
        EyeAnchorStore.save(path,value);
        assertEquals(value,EyeAnchorStore.load(path));
        Files.writeString(path,"corrupt");
        assertEquals(EyeAnchor.DEFAULT,EyeAnchorStore.load(path));
        EyeAnchorStore.save(path,EyeAnchor.DEFAULT);
        assertEquals(EyeAnchor.DEFAULT,EyeAnchorStore.load(path));
    }
}
