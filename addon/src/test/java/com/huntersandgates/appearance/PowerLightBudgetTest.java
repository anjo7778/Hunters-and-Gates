package com.huntersandgates.appearance;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.appearance.PowerLightBudget.*;

class PowerLightBudgetTest {
    private final UUID id=new UUID(1,2);
    private final Point zero=new Point(0,0,0);
    @Test void beamSamplesStayInsideClippedGeometryAndBlackDoesNotEmit(){
        var lights=beam(id,zero,new Point(24,0,0),0xFF303D,.8f,VisualQuality.CINEMATIC);
        assertEquals(4,lights.size());
        assertTrue(lights.stream().allMatch(l->l.position().x()>0&&l.position().x()<24
                &&l.rgb()==0xFF303D&&l.valid()));
        assertTrue(beam(id,zero,new Point(24,0,0),0,1,VisualQuality.CINEMATIC).isEmpty());
        assertTrue(beam(id,zero,new Point(65,0,0),0xFF303D,1,VisualQuality.HIGH).isEmpty());
        assertTrue(beam(id,zero,new Point(Double.NaN,0,0),0xFF303D,1,VisualQuality.HIGH).isEmpty());
        assertEquals(2,beam(id,zero,new Point(24,0,0),0xFF303D,1,VisualQuality.BALANCED).size());
        assertTrue(beam(id,zero,new Point(24,0,0),0xFF303D,1,VisualQuality.LOW).isEmpty());
    }
    @Test void budgetIsDeterministicBoundedAndDeduplicated(){
        var all=new ArrayList<Light>();
        for(int i=0;i<30;i++)all.add(new Light(new Key(new UUID(1,i),0),new Point(i,0,0),0xFF0000,3,1,1));
        var priority=new Light(new Key(id,1),new Point(30,0,0),0x00FF00,3,1,3);
        all.add(priority);all.add(priority);
        all.add(new Light(new Key(id,2),new Point(100,0,0),0x00FF00,3,1,3));
        all.add(new Light(new Key(id,3),zero,0x00FF00,3,Float.NaN,3));
        var selected=select(all,zero,VisualQuality.BALANCED);
        assertEquals(4,selected.size());assertEquals(priority,selected.getFirst());
        assertEquals(1,selected.stream().filter(priority::equals).count());
        assertEquals(12,select(all,zero,VisualQuality.HIGH).size());
        assertEquals(24,select(all,zero,VisualQuality.CINEMATIC).size());
        assertTrue(select(all,zero,VisualQuality.LOW).isEmpty());
    }
}
