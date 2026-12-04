package com.huntersandgates.client.settings;

import java.util.ArrayList;
import java.util.List;

/** A coordinate schematic of typed incidents in one authorized directory page. */
record IncidentCommandData(long day,List<Incident> incidents){
    static final int MAX_INCIDENTS=20, MAX_WITNESSES=64;
    record Site(long x,long z){
        Site {
            if(x < -30_000_256L || x > 30_000_256L || z < -30_000_256L || z > 30_000_256L)
                throw new IllegalArgumentException("Invalid reported location");
        }
    }
    record Incident(String id,Site origin,List<Site> witnesses){
        Incident {
            if(id==null||id.isBlank()||id.length()>128||origin==null
                    ||origin.x() < -30_000_000L || origin.x() > 30_000_000L
                    ||origin.z() < -30_000_000L || origin.z() > 30_000_000L)
                throw new IllegalArgumentException("Invalid reported incident");
            witnesses=List.copyOf(witnesses);
            if(witnesses.size()>MAX_WITNESSES||witnesses.stream().distinct().count()!=witnesses.size())
                throw new IllegalArgumentException("Invalid witnessed locations");
        }
    }
    record Pixel(int x,int y){}
    record Origin(int index,Pixel pixel){}
    record Plot(List<Origin> origins,List<Pixel> witnesses){
        Plot {origins=List.copyOf(origins);witnesses=List.copyOf(witnesses);}
    }
    IncidentCommandData {
        if(day<0)throw new IllegalArgumentException("Invalid snapshot day");
        incidents=List.copyOf(incidents);
        if(incidents.size()>MAX_INCIDENTS||incidents.stream().map(Incident::id).distinct().count()!=incidents.size())
            throw new IllegalArgumentException("Invalid incident page");
    }
    static IncidentCommandData from(long day,List<Incident> source){
        if(source.size()>MAX_INCIDENTS)throw new IllegalArgumentException("Too many projected incidents");
        var unique=source.stream().filter(i->source.stream().filter(other->other.id().equals(i.id())).count()==1).toList();
        return new IncidentCommandData(day,unique);
    }
    int indexOf(String id){
        for(int i=0;i<incidents.size();i++)if(incidents.get(i).id().equals(id))return i;
        return -1;
    }
    static int mapHeight(int height){return height>=176?height-144:0;}
    Plot fit(int selected,boolean focused,int width,int height){
        if(width<16||height<16)throw new IllegalArgumentException("Map too small");
        if(incidents.isEmpty()){
            if(selected!=-1)throw new IllegalArgumentException("No selected incident");
            return new Plot(List.of(),List.of());
        }
        if(selected<0||selected>=incidents.size())throw new IllegalArgumentException("Unknown selected incident");
        var visible=focused?List.of(selected):java.util.stream.IntStream.range(0,incidents.size()).boxed().toList();
        var witnesses=focused?incidents.get(selected).witnesses():List.<Site>of();
        var locations=new ArrayList<Site>();
        for(int index:visible)locations.add(incidents.get(index).origin());
        locations.addAll(witnesses);
        long minX=locations.stream().mapToLong(Site::x).min().orElseThrow(),maxX=locations.stream().mapToLong(Site::x).max().orElseThrow();
        long minZ=locations.stream().mapToLong(Site::z).min().orElseThrow(),maxZ=locations.stream().mapToLong(Site::z).max().orElseThrow();
        double cx=(minX+maxX)/2d,cz=(minZ+maxZ)/2d;
        double scale=Math.min((width-14)/Math.max(512d,maxX-minX),(height-14)/Math.max(512d,maxZ-minZ));
        var origins=new ArrayList<Origin>();
        for(int index:visible)origins.add(new Origin(index,point(incidents.get(index).origin(),cx,cz,scale,width,height)));
        var markers=witnesses.stream().map(s->point(s,cx,cz,scale,width,height)).toList();
        return new Plot(origins,markers);
    }
    private static Pixel point(Site site,double cx,double cz,double scale,int width,int height){
        return new Pixel((int)Math.round(width/2d+(site.x()-cx)*scale),(int)Math.round(height/2d+(site.z()-cz)*scale));
    }
}
