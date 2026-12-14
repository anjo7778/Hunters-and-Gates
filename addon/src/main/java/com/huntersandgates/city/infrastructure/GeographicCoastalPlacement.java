package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryGeography;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.worldgen.CitySitePlan;
import java.util.*;

/** Fresh geographic land-site proposals only. Real water, terrain, roads and
 * commissioned infrastructure remain with their existing admission owners. */
public final class GeographicCoastalPlacement {
    public static final String POLICY="geographic_coastal_regional_site_v3";
    private static final int MAX_SHORE_POINTS=64,MAX_PROPOSALS=256,MAX_DISTANCE=16_384;
    private static final int[][] DIRECTIONS={{0,-1},{1,0},{0,1},{-1,0},{-1,-1},{1,1},{1,-1},{-1,1}};
    private GeographicCoastalPlacement(){}
    private record Point(int x,int z){}

    /** Preserve capital, identities, sizes, all other cities and the exact country
     * polygon. A landlocked or too-small region keeps its original valid layout. */
    public static CountryModel.Country propose(long seed,CountryModel.Country original){
        return propose(seed,original,false);
    }

    public static CountryModel.Country propose(long seed,CountryModel.Country original,boolean reserveCapital){
        var reference=original.geography();
        if(reference==null||original.cities().size()<2)return original;
        var target=original.cities().getLast();
        if(hasCandidate(seed,original,target.id()))return original;
        var projection=reference.projection();var points=new HashSet<Point>();
        for(var polygon:reference.region().polygons()){
            var shell=polygon.getFirst();
            for(int i=1;i<shell.size();i++){
                var a=shell.get(i-1);var b=shell.get(i);
                add(points,projection,a.longitude(),a.latitude());
                double delta=b.longitude()-a.longitude();
                if(delta>180)delta-=360;else if(delta< -180)delta+=360;
                double longitude=a.longitude()+delta*.5;
                if(longitude>180)longitude-=360;else if(longitude< -180)longitude+=360;
                add(points,projection,longitude,(a.latitude()+b.latitude())*.5);
            }
        }
        var ordered=points.stream().filter(p->distance(p.x(),p.z(),target.x(),target.z())<=MAX_DISTANCE)
                .sorted(Comparator.comparingDouble((Point p)->distance(p.x(),p.z(),target.x(),target.z()))
                        .thenComparingInt(Point::x).thenComparingInt(Point::z)).limit(MAX_SHORE_POINTS).toList();
        var seen=new HashSet<Point>();int proposals=0;
        for(var coast:ordered)for(var direction:DIRECTIONS){
            if(++proposals>MAX_PROPOSALS)return original;
            // Put the complete city on land and leave its original harbor search
            // outside the protected core. Native depth/clearance is still unproven.
            int reach=target.radius()+256;
            int x=Math.floorDiv(coast.x()-direction[0]*reach,16)*16+8;
            int z=Math.floorDiv(coast.z()-direction[1]*reach,16)*16+8;
            if(!seen.add(new Point(x,z))||distance(x,z,target.x(),target.z())>MAX_DISTANCE)continue;
            if(reserveCapital){
                var capital=original.cities().getFirst();
                int clearance=2*capital.radius()+target.radius();
                if(Math.abs((long)x-capital.x())<=clearance && Math.abs((long)z-capital.z())<=clearance)continue;
            }
            if(!original.containsFootprint(x,z,target.radius()))continue;
            CountryModel.Country proposed;
            try{proposed=original.withSite(new CountryModel.City(target.id(),target.name(),x,z,target.radius(),false));}
            catch(IllegalArgumentException overlaps){continue;}
            if(hasCandidate(seed,proposed,target.id()))return proposed;
        }
        return original;
    }
    private static void add(Set<Point> points,CountryGeography.Projection projection,double longitude,double latitude){
        double x=projection.x(longitude),z=projection.z(latitude);
        if(projection.supports(x,z))points.add(new Point((int)Math.floor(x),(int)Math.floor(z)));
    }
    private static double distance(int x,int z,int otherX,int otherZ){return Math.hypot((double)x-otherX,(double)z-otherZ);}
    static boolean hasCandidate(long seed,CountryModel.Country country,int city){
        var site=CitySitePlan.of(seed,List.of(country)).sites().stream().filter(s->s.cityId()==city).findFirst().orElseThrow();
        return CoastalSurvey.candidates(site,true).stream().anyMatch(box->GeographicCoastAdmission.allows(country,site,box));
    }
}
