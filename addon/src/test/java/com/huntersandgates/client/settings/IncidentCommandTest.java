package com.huntersandgates.client.settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.client.settings.IncidentCommandData.*;

final class IncidentCommandTest {
    private static final Incident A=new Incident("a",new Site(-30_000_000,-30_000_000),
            List.of(new Site(-30_000_128,-30_000_128),new Site(30_000_256,30_000_256)));
    private static final Incident B=new Incident("b",new Site(30_000_000,30_000_000),List.of());
    private static final Incident C=new Incident("c",new Site(0,0),List.of(new Site(128,128)));
    private static final Incident D=new Incident("d",new Site(0,0),List.of(new Site(-128,-128)));
    @Test void snapshotUsesOnlyUniqueReceivedIncidents(){
        var source=new ArrayList<>(List.of(A,B,C,D));var data=IncidentCommandData.from(7,source);source.clear();
        assertEquals(7,data.day());assertEquals(List.of(A,B,C,D),data.incidents());
        assertEquals(0,data.indexOf("a"));assertEquals(-1,data.indexOf("unreported"));
        assertEquals(List.of(B),IncidentCommandData.from(7,List.of(A,B,A)).incidents());
        assertThrows(IllegalArgumentException.class,()->new IncidentCommandData(0,List.of(A,A)));
        assertThrows(IllegalArgumentException.class,()->IncidentCommandData.from(0,Collections.nCopies(21,A)));
        assertThrows(IllegalArgumentException.class,()->new Site(Long.MIN_VALUE,0));
        assertThrows(IllegalArgumentException.class,()->new Incident("x",new Site(30_000_001,0),List.of()));
        assertThrows(IllegalArgumentException.class,()->new Incident("x",new Site(0,0),Collections.nCopies(2,new Site(0,0))));
    }
    @Test void regionAndFocusOnlyPlotAuthorizedCoordinates(){
        var model=IncidentCommandData.from(7,List.of(A,B,C,D));
        for(int w=16;w<=680;w+=7)for(int h=16;h<=720;h+=11){
            for(int i=0;i<model.incidents().size();i++)for(boolean focus:new boolean[]{false,true}){
                var plot=model.fit(i,focus,w,h);
                assertEquals(focus?1:4,plot.origins().size());
                assertEquals(focus?model.incidents().get(i).witnesses().size():0,plot.witnesses().size());
                for(var origin:plot.origins())pixel(origin.pixel(),w,h);
                for(var marker:plot.witnesses())pixel(marker,w,h);
                if(focus)assertEquals(i,plot.origins().getFirst().index());
                else{
                    assertTrue(plot.origins().get(0).pixel().x()<=plot.origins().get(1).pixel().x());
                    assertTrue(plot.origins().get(0).pixel().y()<=plot.origins().get(1).pixel().y());
                    assertEquals(plot.origins().get(2).pixel(),plot.origins().get(3).pixel());
                }
            }
            var empty=IncidentCommandData.from(0,List.of()).fit(-1,false,w,h);
            assertTrue(empty.origins().isEmpty()&&empty.witnesses().isEmpty());
        }
    }
    private static void pixel(Pixel p,int w,int h){
        assertTrue(p.x()>=7&&p.x()<=w-7);assertTrue(p.y()>=7&&p.y()<=h-7);
    }
    @Test void mapAndReportDoNotOverlapFooter(){
        for(int h=160;h<=1080;h++){
            int map=IncidentCommandData.mapHeight(h);
            assertTrue(map==0||map>=32&&94+map==h-50);
            for(int count:new int[]{0,1,5,20,128}){
                var first=new ReadingLayout(h,84,11,count,0);int seen=0;
                for(int p=0;p<first.pages;p++){
                    var reading=new ReadingLayout(h,84,11,count,p);assertEquals(seen,reading.first);
                    for(int i=reading.first;i<reading.end;i++){
                        assertTrue(reading.y(i)>=84&&reading.y(i)+11<=reading.footer);seen++;
                    }
                }
                assertEquals(count,seen);
            }
        }
    }
}
