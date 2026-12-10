package com.huntersandgates.citylife;

import java.util.LinkedHashMap;
import java.util.List;

/** Depletion witnesses inside the original CityLife owner. This is not an
 * inventory, job, resource generator, currency account or placement permit.
 * A prospective original chunk census identifies at most32 actual cells;
 * a retired cell cannot revive when an older chunk is loaded again. */
final class MunicipalNaturalDepositLedger {
    static final int MAX_CHUNKS=4096,MAX_CELLS=32,MAX_CHUNK_COORDINATE=125_000;
    record Chunk(int x,int z,String census,int cells,long retired){
        Chunk {
            if(Math.abs((long)x)>MAX_CHUNK_COORDINATE||Math.abs((long)z)>MAX_CHUNK_COORDINATE
                    ||census==null||!census.matches("[0-9a-f]{64}")||cells<1||cells>MAX_CELLS
                    ||retired<1||(retired&~mask(cells))!=0)
                throw new IllegalArgumentException("Invalid original natural-deposit depletion witness");
        }
    }
    private final LinkedHashMap<Long,Chunk> chunks=new LinkedHashMap<>();
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private static long mask(int cells){return (1L<<cells)-1;}
    private static long bit(int cells,int index){
        if(cells<1||cells>MAX_CELLS||index<0||index>=cells)
            throw new IllegalArgumentException("Invalid original natural-deposit cell");
        return 1L<<index;
    }
    private static Chunk proposed(int x,int z,String census,int cells,int index){
        return new Chunk(x,z,census,cells,bit(cells,index));
    }
    boolean available(int x,int z,String census,int cells,int index){
        var next=proposed(x,z,census,cells,index);var old=chunks.get(key(x,z));
        return old==null?chunks.size()<MAX_CHUNKS:old.census().equals(census)&&old.cells()==cells
                &&(old.retired()&next.retired())==0;
    }
    boolean retire(int x,int z,String census,int cells,int index){
        if(!available(x,z,census,cells,index))return false;
        var next=proposed(x,z,census,cells,index);var old=chunks.get(key(x,z));
        chunks.put(key(x,z),old==null?next:new Chunk(x,z,census,cells,old.retired()|next.retired()));
        return true;
    }
    List<Chunk> chunks(){return List.copyOf(chunks.values());}
    int size(){return chunks.size();}
    void restore(Chunk chunk){
        if(chunk==null||chunks.size()>=MAX_CHUNKS||chunks.putIfAbsent(key(chunk.x(),chunk.z()),chunk)!=null)
            throw new IllegalArgumentException("Duplicate or excessive original natural-deposit witnesses");
    }
}
