package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SocietyDetailTest {
    @Test void unpublishedRegistrationHasNoFabricatedCounters(){
        var d=new Dossier("B",true,"Country","ACTIVE","Registered Hunter",4,3,2);
        assertEquals(4,d.raids());
        assertNull(d.presenceEntityId());
        var entityId=java.util.UUID.fromString("00000000-0000-0000-0000-000000000123");
        assertEquals(entityId,new Dossier("B",true,"Country","ACTIVE","Registered Hunter",4,3,2,entityId).presenceEntityId());
        assertFalse(new Dossier("E",false,"","","",0,0,0).registered());
        assertThrows(IllegalArgumentException.class,()->new Dossier("E",false,"Secret","","",0,0,0));
        assertThrows(IllegalArgumentException.class,()->new Dossier("E",false,"","","",1,0,0));
        assertThrows(IllegalArgumentException.class,()->new Dossier("E",true,"Country","ACTIVE","Title",-1,0,0));
        assertThrows(IllegalArgumentException.class,()->new Dossier("E",false,"","","",0,0,0,entityId));
    }
    @Test void portraitAndMetricsLeaveEveryTextPageAboveNavigation(){
        assertTrue(new DossierLayout(304,164,12).ready);
        assertFalse(new DossierLayout(199,164,12).ready);
        for(int width=200;width<=680;width+=17)for(int height=150;height<=720;height+=13)for(int pitch:new int[]{11,12,14}){
            var layout=new DossierLayout(width,height,pitch);
            if(!layout.ready)continue;
            assertTrue(DossierLayout.PORTRAIT_X+layout.portraitWidth<layout.metricsX);
            assertTrue(layout.metricsX+layout.metricsWidth<=width-8);
            assertTrue(DossierLayout.PORTRAIT_Y+DossierLayout.PORTRAIT_HEIGHT<=DossierLayout.TEXT_TOP);
            assertTrue(60+40<=DossierLayout.TEXT_TOP);
            for(int count:new int[]{0,1,17,128}){
                var first=new ReadingLayout(height,DossierLayout.TEXT_TOP,pitch,count,0);int seen=0;
                for(int page=0;page<first.pages;page++){
                    var reading=new ReadingLayout(height,DossierLayout.TEXT_TOP,pitch,count,page);
                    for(int i=reading.first;i<reading.end;i++){
                        assertTrue(reading.y(i)>=DossierLayout.PORTRAIT_Y+DossierLayout.PORTRAIT_HEIGHT);
                        assertTrue(reading.y(i)+pitch<=height-32);seen++;
                    }
                }
                assertEquals(count,seen);
            }
        }
    }
    @Test void mapUsesOnlyUniqueBoundedWitnesses(){
        var regions=new ArrayList<>(List.of(new WitnessRegion(-1,0),new WitnessRegion(1,0),new WitnessRegion(0,-1),new WitnessRegion(0,1)));
        var crisis=new Crisis(CrisisPhase.DISASTER,4,128,128,4,3,2,5,regions);
        regions.clear();assertEquals(4,crisis.markers().size());
        assertThrows(IllegalArgumentException.class,()->new Crisis(CrisisPhase.DISASTER,7,0,0,0,0,0,0,List.of()));
        assertThrows(IllegalArgumentException.class,()->new Crisis(CrisisPhase.DISASTER,4,0,0,1,0,0,0,List.of()));
        assertThrows(IllegalArgumentException.class,()->new Crisis(CrisisPhase.DISASTER,4,0,0,2,0,0,0,List.of(new WitnessRegion(0,0),new WitnessRegion(0,0))));
        for(var report:List.of(crisis,new Crisis(CrisisPhase.BREACH,1,0,0,0,0,0,0,List.of()),
                new Crisis(CrisisPhase.DISASTER,6,-30000000,30000000,2,0,0,0,
                        List.of(new WitnessRegion(-117188,-117188),new WitnessRegion(117188,117188))))){
            for(int w=16;w<=1000;w+=17)for(int h=16;h<=600;h+=13){
                var plot=IncidentMapLayout.fit(report,w,h);
                assertEquals(report.markers().size(),plot.witnesses().size());
                var points=new ArrayList<>(plot.witnesses());points.add(plot.origin());
                for(var p:points)assertTrue(p.x()>=6&&p.x()<=w-6&&p.y()>=6&&p.y()<=h-6);
                if(report==crisis){
                    assertTrue(plot.witnesses().get(0).x()<=plot.witnesses().get(1).x());
                    assertTrue(plot.witnesses().get(2).y()<=plot.witnesses().get(3).y());
                }
            }
        }
    }
}
