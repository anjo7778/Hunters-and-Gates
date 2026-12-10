package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Immutable evidence for one explicitly commissioned native car park. A lot
 * is not a property until the infrastructure and CityLife owners commit it.
 * The pedestrian connector is measured separately from the vehicle berth. */
public record NativeParkingEndpoint(String providerFingerprint, String lotId, String district,
                                    int chunkX, int chunkZ, int streetHint, SiteKey site,
                                    List<Column> connector, List<Column> berthFootprint) {
    public static final String POLICY = "native_parking_endpoint_v1";
    public static final int MAX_CONNECTOR = 33, HALF_WIDTH = 3, MAX_ENDPOINTS = 16;

    /** Exact loaded shape/material receipt, including support and headroom. */
    public record Column(int x, int z, int surface16, String physicalFingerprint) {
        public Column {
            if (Math.abs((long)x)>2_000_000 || Math.abs((long)z)>2_000_000
                    || surface16 < -1008 || surface16 > 5088
                    || !InfrastructurePlan.digest(physicalFingerprint))
                throw new IllegalArgumentException("Invalid native endpoint column");
        }
        public double y() { return surface16 / 16.0; }
        public long key() { return InfrastructurePlan.chunkKey(x,z); }
    }

    public NativeParkingEndpoint {
        Objects.requireNonNull(site);
        if (!InfrastructurePlan.digest(providerFingerprint) || !text(lotId,256) || !text(district,128)
                || Math.abs((long)chunkX)>124_999 || Math.abs((long)chunkZ)>124_999
                || streetHint < -64 || streetHint >319 || connector==null || berthFootprint==null
                || connector.size()<2 || connector.size()>MAX_CONNECTOR || berthFootprint.size()!=49)
            throw new IllegalArgumentException("Invalid bounded native parking endpoint");
        connector=List.copyOf(connector);berthFootprint=List.copyOf(berthFootprint);
        var seen=new HashSet<Long>(); Column previous=null;
        for(var column:connector){
            if(!seen.add(column.key()))throw new IllegalArgumentException("Repeated pedestrian connector column");
            if(previous!=null && (Math.abs(column.x()-previous.x())+Math.abs(column.z()-previous.z())!=1
                    ||Math.abs(column.surface16()-previous.surface16())>8))
                throw new IllegalArgumentException("Disconnected or unwalkable native connector");
            previous=column;
        }
        var service=connector.getFirst();var berth=connector.getLast();
        if(Math.floorDiv(service.x(),16)!=chunkX||Math.floorDiv(service.z(),16)!=chunkZ
                ||Math.abs(Math.floorDiv(berth.x(),16)-chunkX)+Math.abs(Math.floorDiv(berth.z(),16)-chunkZ)!=1)
            throw new IllegalArgumentException("Service point must belong to the native parking lot and berth to an adjacent road lot");
        int index=0;
        for(int z=berth.z()-HALF_WIDTH;z<=berth.z()+HALF_WIDTH;z++)
            for(int x=berth.x()-HALF_WIDTH;x<=berth.x()+HALF_WIDTH;x++){
                var column=berthFootprint.get(index++);
                if(column.x()!=x||column.z()!=z||Math.abs(column.surface16()-berth.surface16())>8)
                    throw new IllegalArgumentException("Incomplete or uneven native road berth");
                if(x==berth.x()&&z==berth.z()&&column.surface16()!=berth.surface16())
                    throw new IllegalArgumentException("Pedestrian connector and road berth disagree");
            }
    }
    private static boolean text(String value,int max){return value!=null&&!value.isBlank()&&value.length()<=max
            &&value.chars().noneMatch(Character::isISOControl);}
    public Column service(){return connector.getFirst();}
    public Column berth(){return connector.getLast();}
    public InfrastructurePlan.Footprint footprint(){return new InfrastructurePlan.Footprint(chunkX*16,chunkZ*16,chunkX*16+15,chunkZ*16+15);}
    public String fingerprint(){return InfrastructurePlan.hash(canonical());}
    public String facilityId(){return "native-parking/"+fingerprint();}
    public String canonical(){
        var value=new StringBuilder(POLICY).append('\n').append(providerFingerprint).append('\n');
        append(value,lotId);append(value,district);
        value.append(chunkX).append('|').append(chunkZ).append('|').append(streetHint).append('|')
                .append(site.countryId()).append('|').append(site.cityId()).append('\n');
        value.append("pedestrian\n");for(var c:connector)column(value,c);
        value.append("berth\n");for(var c:berthFootprint)column(value,c);
        return value.toString();
    }
    private static void append(StringBuilder to,String value){to.append(value.length()).append(':').append(value).append('\n');}
    private static void column(StringBuilder to,Column c){to.append(c.x()).append('|').append(c.z()).append('|')
            .append(c.surface16()).append('|').append(c.physicalFingerprint()).append('\n');}
}
