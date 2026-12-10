package com.huntersandgates.transport.service;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

class RailChunkSamplesTest {
    record Sample(double x,double y,double z) {}
    private static boolean reserved(List<Sample> samples,int x,int y,int z,int radius,int below,int above){
        return samples.stream().anyMatch(p->Math.abs(p.x-x-.5)<=radius&&Math.abs(p.z-z-.5)<=radius&&y>=Math.floor(p.y)-below&&y<=Math.ceil(p.y)+above);
    }
    @Test void localQueriesMatchFullNativeSamplePredicateAcrossChunkEdges(){
        var samples=new ArrayList<Sample>();var random=new Random(214899);
        for(int i=0;i<80;i++)samples.add(new Sample(random.nextDouble()*160-80,random.nextDouble()*12,random.nextDouble()*160-80));
        samples.addAll(List.of(new Sample(-16.01,2,-.01),new Sample(16,5,32),new Sample(-32,0,-16)));
        for(int radius:new int[]{10,19}){
            int below=radius==10?272:4,above=radius==10?7:18;
            var index=RailChunkSamples.index(samples,radius,Sample::x,Sample::z);
            for(int z=-40;z<=40;z++)for(int x=-40;x<=40;x++){
                var local=index.getOrDefault(RailChunkSamples.key(x>>4,z>>4),List.of());
                for(int y:new int[]{-280,-270,-5,0,8,20,32})assertEquals(reserved(samples,x,y,z,radius,below,above),reserved(local,x,y,z,radius,below,above),x+","+y+","+z+" radius "+radius);
                assertEquals(samples.stream().filter(local::contains).toList(),local,"Original sample order and duplicates remain");
            }
        }
    }
    @Test void packedCoordinateHashCollisionsKeepBoundedLocalSamples(){
        var samples=new ArrayList<Sample>();for(int i=-4096;i<4096;i++)samples.add(new Sample(i,3,i));
        var index=RailChunkSamples.index(samples,19,Sample::x,Sample::z);
        assertEquals(Long.hashCode(RailChunkSamples.key(12,12)),Long.hashCode(RailChunkSamples.key(-251,-251)));
        assertTrue(index.values().stream().mapToInt(List::size).max().orElseThrow()<=56);
        for(int i=-250;i<=250;i++)assertTrue(reserved(index.getOrDefault(RailChunkSamples.key(i,i),List.of()),i*16,3,i*16,19,4,18));
        assertFalse(index.containsKey(RailChunkSamples.key(10000,10000)));
    }
    @Test void indexAndSampleListsAreIndependentImmutableSnapshots(){
        var point=new Sample(-.5,2,-.5);var input=new ArrayList<>(List.of(point,point));var index=RailChunkSamples.index(input,10,Sample::x,Sample::z);input.clear();
        assertEquals(List.of(point,point),index.get(RailChunkSamples.key(0,0)));
        assertThrows(UnsupportedOperationException.class,()->index.clear());
        assertThrows(UnsupportedOperationException.class,()->index.get(RailChunkSamples.key(0,0)).clear());
    }
}
