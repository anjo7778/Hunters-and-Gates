package com.huntersandgates.country;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.country.CountryGeography.*;
class GeographicCoastGeometryTest {
    private static List<Point> ring(double... values){var result=new java.util.ArrayList<Point>();for(int i=0;i<values.length;i+=2)result.add(new Point(values[i],values[i+1]));return result;}
    private static Region region(List<List<List<Point>>> polygons){return new Region("TST","Coastal fixture",new Point(.5,.5),polygons);}
    @Test void tinyInteriorIslandCannotHideBetweenWaterCorners(){
        var r=region(List.of(List.of(ring(4,4,6,4,6,6,4,6,4,4))));
        assertFalse(r.contains(0,0));assertFalse(r.contains(10,10));assertTrue(r.intersectsRectangle(0,0,10,10));
    }
    @Test void inlandHoleRemainsWaterButItsActualShorelineStillIntersects(){
        var r=region(List.of(List.of(ring(0,0,10,0,10,10,0,10,0,0),ring(3,3,7,3,7,7,3,7,3,3))));
        assertEquals(-1,r.componentContaining(5,5));assertFalse(r.intersectsRectangle(4,4,6,6));assertTrue(r.intersectsRectangle(2,4,4,6));
    }
    @Test void anUnrelatedIslandCannotSupplyTheSourceCityLandmass(){
        var r=region(List.of(List.of(ring(0,0,1,0,1,1,0,1,0,0)),List.of(ring(2,0,3,0,3,1,2,1,2,0))));
        int first=r.componentContaining(.5,.5),second=r.componentContaining(2.5,.5);assertNotEquals(first,second);
        for(String mode:List.of("legacy","mercator")){
            var p=new Projection(mode,30);int x=(int)Math.floor(p.x(2))-8,z=(int)Math.floor(p.z(.5));
            assertFalse(r.componentNearRectangle(first,p,x,z,x+3,z+3,64));assertTrue(r.componentNearRectangle(second,p,x,z,x+3,z+3,64));
        }
    }
    @Test void nativeProjectedCoastalAttachmentRetainsItsFiniteDistanceBound(){
        var r=region(List.of(List.of(ring(0,0,1,0,1,1,0,1,0,0))));var p=new Projection("mercator",30);
        int edge=(int)Math.ceil(p.x(1)),z=(int)Math.floor(p.z(.5));
        assertTrue(r.componentNearRectangle(0,p,edge+30,z,edge+33,z+3,64));
        assertFalse(r.componentNearRectangle(0,p,edge+100,z,edge+103,z+3,64));
        assertFalse(r.componentNearRectangle(-1,p,edge,z,edge+3,z+3,64));
    }
}
