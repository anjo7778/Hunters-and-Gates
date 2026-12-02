package com.huntersandgates.society.commerce;

import java.util.*;
import java.util.function.BiPredicate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.RegionalFreightRouting.*;

class RegionalFreightRoutingTest {
    private static final List<Region> GRID=List.of(
            new Region(0,0,0,4096,4096,2048,2048),new Region(1,4096,0,8192,4096,6144,2048),
            new Region(2,0,4096,4096,8192,2048,6144),new Region(3,4096,4096,8192,8192,6144,6144));
    @Test void everyDirectedBorderPatternMatchesIndependentShortestPathOracle() {
        int[][] edges={{0,1},{1,0},{0,2},{2,0},{1,3},{3,1},{2,3},{3,2}};
        for(int mask=0;mask<256;mask++){
            final int bits=mask;
            BiPredicate<Integer,Integer> allowed=(a,b)->{
                for(int i=0;i<edges.length;i++)if(edges[i][0]==a&&edges[i][1]==b)return (bits&(1<<i))!=0;
                return false;
            };
            for(int a=0;a<4;a++)for(int b=0;b<4;b++)if(a!=b){
                int[] dist=new int[4];Arrays.fill(dist,-1);dist[b]=0;var q=new ArrayDeque<Integer>();q.add(b);
                while(!q.isEmpty()){
                    int here=q.remove();
                    for(int v=0;v<4;v++)if(dist[v]<0&&allowed.test(v,here)){dist[v]=dist[here]+1;q.add(v);}
                }
                var result=nextLeg(GRID,a,b,allowed);
                assertEquals(dist[a]>=0,result.isPresent());
                if(result.isPresent()){
                    int first=-1;
                    for(int v=0;v<4;v++)if(allowed.test(a,v)&&dist[v]>=0&&dist[v]==dist[a]-1){first=v;break;}
                    assertEquals(first,result.get().to());assertEquals(1,result.get().days());
                }
                var reverse=new ArrayList<>(GRID);Collections.reverse(reverse);
                assertEquals(result,nextLeg(reverse,a,b,allowed));
            }
        }
        assertFalse(GRID.get(0).adjacent(GRID.get(3)));
        assertThrows(IllegalArgumentException.class,()->nextLeg(List.of(GRID.getFirst(),GRID.getFirst()),0,1,(a,b)->true));
    }
    @Test void pausedAndRepeatedCyclesNeverCreditExtraTravel() {
        for(int mask=0;mask<4096;mask++){
            Transit t=new Transit(new Leg(0,1,5),0,0);int earned=0;
            for(int day=1;day<=12;day++){
                boolean permit=(mask&(1<<(day-1)))!=0;
                if(permit)earned=Math.min(5,earned+1);
                t=t.observe(day*10L,permit);
                assertEquals(earned,t.workedDays());assertSame(t,t.observe(day*10L,true));
            }
        }
    }
}
