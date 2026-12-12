package com.huntersandgates.families.sans.ranged;

import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class RangedTraceWindowTest {
    record Cell(int x,int y,int z){}
    @Test void everyCrossingPreservesFullScanOrderAndCoverage(){
        var cursor=new RangedTraceWindow();
        for(int radius:new int[]{1,2,3})for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++){
            var old=new LinkedHashSet<Cell>();var actual=new ArrayList<Cell>();
            for(int step=0;step<3;step++){
                int x=-17+dx*step,y=98+dy*step,z=15+dz*step;
                for(int i=-radius;i<=radius;i++)for(int j=-radius;j<=radius;j++)for(int k=-radius;k<=radius;k++)
                    old.add(new Cell(x+i,y+j,z+k));
                cursor.start(radius,dx,dy,dz,step==0);
                while(cursor.next()){
                    assertTrue(actual.size()<old.size());
                    actual.add(new Cell(x+cursor.x(),y+cursor.y(),z+cursor.z()));
                }
                assertEquals(List.copyOf(old),actual);
            }
        }
    }
    @Test void rejectUnsupportedSteps(){
        var cursor=new RangedTraceWindow();
        assertThrows(IllegalArgumentException.class,()->cursor.start(2,2,0,0,false));
        assertThrows(IllegalArgumentException.class,()->cursor.start(3,0,-2,0,false));
        assertThrows(IllegalArgumentException.class,()->cursor.start(3,0,0,Integer.MIN_VALUE,false));
        assertThrows(IllegalArgumentException.class,()->cursor.start(4,0,0,0,true));
    }
}
