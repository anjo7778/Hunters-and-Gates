package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.provider.CityGenerationProvider.Retail;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** A frozen observed ground-floor storefront, not a claim on upper floors,
 * native containers, shopkeepers, or the rest of a connected building. */
public record NativeStorefrontEndpoint(String providerFingerprint,String lotId,String district,
        int chunkX,int chunkZ,int streetHint,SiteKey site,Retail retail,BlockPos door,Direction outward,
        String facadeFingerprint,NativeParkingEndpoint.Column inside,List<NativeParkingEndpoint.Column> connector) {
    public static final String POLICY="native_storefront_v1",BASE_POLICY="native_storefront_base_v1";
    public static final int MAX_STOREFRONTS=64,MAX_CONNECTOR=33;
    public NativeStorefrontEndpoint {
        Objects.requireNonNull(site);Objects.requireNonNull(retail);Objects.requireNonNull(door);Objects.requireNonNull(outward);
        if(!InfrastructurePlan.digest(providerFingerprint)||!text(lotId,256)||!text(district,128)
                ||Math.abs((long)chunkX)>124_999||Math.abs((long)chunkZ)>124_999||streetHint< -64||streetHint>319
                ||!outward.getAxis().isHorizontal()||door.getY()< -63||door.getY()>313||door.getY()<streetHint+1||door.getY()>streetHint+8
                ||!InfrastructurePlan.digest(facadeFingerprint)||inside==null||connector==null
                ||connector.isEmpty()||connector.size()>MAX_CONNECTOR)
            throw new IllegalArgumentException("Invalid bounded native storefront");
        door=door.immutable();connector=List.copyOf(connector);
        var box=new InfrastructurePlan.Footprint(chunkX*16,chunkZ*16,chunkX*16+15,chunkZ*16+15);
        var exterior=door.relative(outward);var interior=door.relative(outward.getOpposite());
        if(!box.contains(door.getX(),door.getZ())||!box.contains(interior.getX(),interior.getZ())
                ||inside.x()!=interior.getX()||inside.z()!=interior.getZ()||inside.surface16()!=door.getY()*16
                ||connector.getFirst().x()!=exterior.getX()||connector.getFirst().z()!=exterior.getZ()
                ||connector.getFirst().surface16()!=door.getY()*16)
            throw new IllegalArgumentException("Storefront doorway and standing columns disagree");
        var seen=new HashSet<Long>();NativeParkingEndpoint.Column previous=null;
        for(var column:connector){
            if(!seen.add(column.key())||previous!=null&&(Math.abs(column.x()-previous.x())+Math.abs(column.z()-previous.z())!=1
                    ||Math.abs(column.surface16()-previous.surface16())>16))
                throw new IllegalArgumentException("Disconnected storefront pedestrian connector");
            int dx=Math.floorDiv(column.x(),16)-chunkX,dz=Math.floorDiv(column.z(),16)-chunkZ;
            if(Math.abs(dx)+Math.abs(dz)>1)throw new IllegalArgumentException("Storefront access leaves its immediate native lot boundary");
            previous=column;
        }
        var end=connector.getLast();
        if(Math.abs(Math.floorDiv(end.x(),16)-chunkX)+Math.abs(Math.floorDiv(end.z(),16)-chunkZ)!=1)
            throw new IllegalArgumentException("Storefront connector must reach an adjacent original road lot");
    }
    private static boolean text(String s,int max){return s!=null&&!s.isBlank()&&s.length()<=max&&s.chars().noneMatch(Character::isISOControl);}
    public InfrastructurePlan.Footprint footprint(){return new InfrastructurePlan.Footprint(chunkX*16,chunkZ*16,chunkX*16+15,chunkZ*16+15);}
    public BlockPos entrance(){return door.relative(outward);}
    /** Stable lot identity. Damage or a different entrance cannot mint a new business. */
    public String facilityId(){return "native-storefront/"+InfrastructurePlan.hash(providerFingerprint+"\n"+lotId.length()+":"+lotId);}
    public String fingerprint(){return InfrastructurePlan.hash(canonical());}
    public String canonical(){
        var s=new StringBuilder(POLICY).append('\n').append(providerFingerprint).append('\n');
        s.append(lotId.length()).append(':').append(lotId).append('\n').append(district.length()).append(':').append(district).append('\n');
        s.append(chunkX).append('|').append(chunkZ).append('|').append(streetHint).append('|').append(site.countryId()).append('|').append(site.cityId())
                .append('|').append(retail.scale()).append('|').append(retail.trade()).append('|').append(door.asLong()).append('|').append(outward).append('|').append(facadeFingerprint).append('\n');
        s.append(inside).append('\n');connector.forEach(c->s.append(c).append('\n'));return s.toString();
    }
}
