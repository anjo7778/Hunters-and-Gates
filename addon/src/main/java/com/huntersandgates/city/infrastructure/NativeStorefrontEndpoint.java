package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.provider.CityGenerationProvider.Retail;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** A frozen observed ground floor, not a claim on upper floors, native
 * containers, shopkeepers or the rest of a connected building. Retail and
 * explicitly qualified nonretail building uses retain distinct typed evidence. */
public record NativeStorefrontEndpoint(String providerFingerprint,String lotId,String district,
        int chunkX,int chunkZ,int streetHint,SiteKey site,Retail retail,BlockPos door,Direction outward,
        String facadeFingerprint,NativeParkingEndpoint.Column inside,List<NativeParkingEndpoint.Column> connector,Workshop workshop,NativeBuildingUse use,PlazaAccess plaza) {
    public static final String POLICY="native_storefront_v1",BASE_POLICY="native_storefront_base_v1";
    public static final String WORKSHOP_POLICY="native_storefront_workshop_v1";
    public static final int MAX_STOREFRONTS=64,MAX_CONNECTOR=33;
    public static final String PLAZA_POLICY="native_storefront_plaza_v1",PLAZA_WORKSHOP_POLICY="native_storefront_workshop_plaza_v1";
    public static final String PLAZA_GROUND_POLICY="native_storefront_plaza_v2",PLAZA_GROUND_WORKSHOP_POLICY="native_storefront_workshop_plaza_v2";
    /** Exact original metadata identities, not public property or construction grants. */
    public record AccessLot(int x,int z,String id){
        public AccessLot{
            if(Math.abs((long)x)>124_999||Math.abs((long)z)>124_999||!text(id,256))
                throw new IllegalArgumentException("Invalid native pedestrian lot");
        }
        String canonical(){return x+"|"+z+"|"+id.length()+":"+id+"\n";}
    }
    /** At most two actually traversed native ConcreteLot plazas and one
     * original road. Every column still fits the unchanged 33-column bound. */
    public record PlazaAccess(int version,List<AccessLot> lots,AccessLot road){
        public PlazaAccess{
            if((version!=1&&version!=2)||lots==null||lots.isEmpty()||lots.size()>2||road==null||lots.stream().anyMatch(Objects::isNull))
                throw new IllegalArgumentException("Invalid bounded plaza access");
            lots=lots.stream().sorted(Comparator.comparingInt(AccessLot::x).thenComparingInt(AccessLot::z)).toList();
            var cells=new HashSet<String>();for(var lot:lots)if(!cells.add(lot.x()+":"+lot.z()))throw new IllegalArgumentException("Duplicate plaza lot");
            if(cells.contains(road.x()+":"+road.z()))throw new IllegalArgumentException("A plaza cannot substitute for the native road");
        }
        boolean contains(int x,int z){return lots.stream().anyMatch(l->l.x()==x&&l.z()==z);}
        String canonical(){var s=new StringBuilder("native_plaza_access_v"+version+"\n");lots.forEach(l->s.append(l.canonical()));return s.append("road\n").append(road.canonical()).toString();}
    }
    /** One observed physical block, never its inventory or production state. */
    public record Station(BlockPos position,String block,String physicalFingerprint){
        public Station{
            if(position==null||Math.abs((long)position.getX())>2_000_000||Math.abs((long)position.getZ())>2_000_000
                    ||position.getY()< -63||position.getY()>313||block==null||!Set.of("minecraft:crafting_table","minecraft:furnace",
                    "minecraft:anvil","minecraft:chipped_anvil","minecraft:damaged_anvil").contains(block)
                    ||!InfrastructurePlan.digest(physicalFingerprint))throw new IllegalArgumentException("Invalid native workshop station");
            position=position.immutable();
        }
        String canonical(){return position.asLong()+"|"+block+"|"+physicalFingerprint+"\n";}
    }
    /** An optional, explicitly commissioned classification. It cannot change
     * a lot's stable identity or turn a previously registered shop into a workshop. */
    public record Workshop(int version,Station crafting,Station furnace,Station anvil){
        public Workshop{
            if(version!=1||crafting==null||furnace==null||anvil==null
                    ||!crafting.block().equals("minecraft:crafting_table")||!furnace.block().equals("minecraft:furnace")
                    ||!Set.of("minecraft:anvil","minecraft:chipped_anvil","minecraft:damaged_anvil").contains(anvil.block())
                    ||new HashSet<>(List.of(crafting.position(),furnace.position(),anvil.position())).size()!=3)
                throw new IllegalArgumentException("A native workshop needs three distinct original stations");
        }
        public List<Station> stations(){return List.of(crafting,furnace,anvil);}
        String canonical(){return "native_workshop_stations_v1\n"+crafting.canonical()+furnace.canonical()+anvil.canonical();}
    }
    /** Legacy SHOP callers retain their exact identity and serialized form. */
    public NativeStorefrontEndpoint(String providerFingerprint,String lotId,String district,
            int chunkX,int chunkZ,int streetHint,SiteKey site,Retail retail,BlockPos door,Direction outward,
            String facadeFingerprint,NativeParkingEndpoint.Column inside,List<NativeParkingEndpoint.Column> connector){
        this(providerFingerprint,lotId,district,chunkX,chunkZ,streetHint,site,retail,door,outward,facadeFingerprint,inside,connector,null);
    }
    public NativeStorefrontEndpoint(String providerFingerprint,String lotId,String district,
            int chunkX,int chunkZ,int streetHint,SiteKey site,Retail retail,BlockPos door,Direction outward,
            String facadeFingerprint,NativeParkingEndpoint.Column inside,List<NativeParkingEndpoint.Column> connector,Workshop workshop){
        this(providerFingerprint,lotId,district,chunkX,chunkZ,streetHint,site,retail,door,outward,facadeFingerprint,inside,connector,workshop,null);
    }
    /** Existing direct-road callers retain their exact record and save bytes. */
    public NativeStorefrontEndpoint(String providerFingerprint,String lotId,String district,
            int chunkX,int chunkZ,int streetHint,SiteKey site,Retail retail,BlockPos door,Direction outward,
            String facadeFingerprint,NativeParkingEndpoint.Column inside,List<NativeParkingEndpoint.Column> connector,Workshop workshop,NativeBuildingUse use){
        this(providerFingerprint,lotId,district,chunkX,chunkZ,streetHint,site,retail,door,outward,facadeFingerprint,inside,connector,workshop,use,null);
    }
    public NativeStorefrontEndpoint {
        Objects.requireNonNull(site);Objects.requireNonNull(door);Objects.requireNonNull(outward);
        if(!InfrastructurePlan.digest(providerFingerprint)||!text(lotId,256)||!text(district,128)
                ||Math.abs((long)chunkX)>124_999||Math.abs((long)chunkZ)>124_999||streetHint< -64||streetHint>319
                ||!outward.getAxis().isHorizontal()||door.getY()< -63||door.getY()>313||door.getY()<streetHint+1||door.getY()>streetHint+8
                ||!InfrastructurePlan.digest(facadeFingerprint)||inside==null||connector==null
                ||connector.isEmpty()||connector.size()>MAX_CONNECTOR||(retail==null)!=(use!=null)||workshop!=null&&use!=null||plaza!=null&&use!=null)
            throw new IllegalArgumentException("Invalid bounded native storefront");
        door=door.immutable();connector=List.copyOf(connector);
        var box=new InfrastructurePlan.Footprint(chunkX*16,chunkZ*16,chunkX*16+15,chunkZ*16+15);
        var exterior=door.relative(outward);var interior=door.relative(outward.getOpposite());
        if(!box.contains(door.getX(),door.getZ())||!box.contains(interior.getX(),interior.getZ())
                ||inside.x()!=interior.getX()||inside.z()!=interior.getZ()||inside.surface16()!=door.getY()*16
                ||connector.getFirst().x()!=exterior.getX()||connector.getFirst().z()!=exterior.getZ()
                ||connector.getFirst().surface16()!=door.getY()*16)
            throw new IllegalArgumentException("Storefront doorway and standing columns disagree");
        if(plaza!=null){
            if(!lotId.endsWith("/lot/"+chunkX+"/"+chunkZ))throw new IllegalArgumentException("Plaza access needs its exact original native lot identity");
            String prefix=lotId.substring(0,lotId.lastIndexOf("/lot/")+5);
            var refs=new ArrayList<>(plaza.lots());refs.add(plaza.road());
            for(var ref:refs)if(!ref.id().equals(prefix+ref.x()+"/"+ref.z())||ref.x()==chunkX&&ref.z()==chunkZ)
                throw new IllegalArgumentException("Plaza access changed its original provider lot identities");
        }
        var traversed=new HashSet<String>();var seen=new HashSet<Long>();NativeParkingEndpoint.Column previous=null;
        for(var column:connector){
            if(!seen.add(column.key())||previous!=null&&(Math.abs(column.x()-previous.x())+Math.abs(column.z()-previous.z())!=1
                    ||Math.abs(column.surface16()-previous.surface16())>16))
                throw new IllegalArgumentException("Disconnected storefront pedestrian connector");
            int dx=Math.floorDiv(column.x(),16)-chunkX,dz=Math.floorDiv(column.z(),16)-chunkZ;
            if(plaza==null){
                if(Math.abs(dx)+Math.abs(dz)>1)throw new IllegalArgumentException("Storefront access leaves its immediate native lot boundary");
            }else if(dx!=0||dz!=0){
                int x=Math.floorDiv(column.x(),16),z=Math.floorDiv(column.z(),16);
                if(plaza.contains(x,z))traversed.add(x+":"+z);
                else if(x!=plaza.road().x()||z!=plaza.road().z()||!column.equals(connector.getLast()))
                    throw new IllegalArgumentException("Plaza connector traverses undeclared native land or an intermediate road");
            }
            previous=column;
        }
        var end=connector.getLast();
        if(plaza==null){
            if(Math.abs(Math.floorDiv(end.x(),16)-chunkX)+Math.abs(Math.floorDiv(end.z(),16)-chunkZ)!=1)
                throw new IllegalArgumentException("Storefront connector must reach an adjacent original road lot");
        }else if(traversed.size()!=plaza.lots().size()||Math.floorDiv(end.x(),16)!=plaza.road().x()||Math.floorDiv(end.z(),16)!=plaza.road().z())
            throw new IllegalArgumentException("Plaza access omitted a traversed lot or its original road endpoint");
        if(workshop!=null)for(var station:workshop.stations()){
            var at=station.position();
            if(!box.contains(at.getX(),at.getZ())||at.getY()!=door.getY()||at.equals(door)||at.equals(interior)
                    ||connector.stream().anyMatch(c->c.x()==at.getX()&&c.z()==at.getZ()))
                throw new IllegalArgumentException("Workshop stations must occupy the same original ground floor outside its walking columns");
        }
        if(use!=null)for(var fixture:use.fixtures()){
            var at=fixture.position();
            if(!box.contains(at.getX(),at.getZ())||at.getY()!=door.getY()||at.equals(door)||at.equals(interior)
                    ||connector.stream().anyMatch(c->c.x()==at.getX()&&c.z()==at.getZ()))
                throw new IllegalArgumentException("Native building fixtures must occupy the same original ground floor outside its walking columns");
        }
    }
    private static boolean text(String s,int max){return s!=null&&!s.isBlank()&&s.length()<=max&&s.chars().noneMatch(Character::isISOControl);}
    public InfrastructurePlan.Footprint footprint(){return new InfrastructurePlan.Footprint(chunkX*16,chunkZ*16,chunkX*16+15,chunkZ*16+15);}
    public BlockPos entrance(){return door.relative(outward);}
    public FacilityKind facilityKind(){return use!=null?use.facilityKind():workshop==null?FacilityKind.SHOP:FacilityKind.WORKSHOP;}
    public String policy(){return plaza!=null?(plaza.version()==1?(workshop==null?PLAZA_POLICY:PLAZA_WORKSHOP_POLICY):(workshop==null?PLAZA_GROUND_POLICY:PLAZA_GROUND_WORKSHOP_POLICY)):use!=null?use.policy():workshop==null?POLICY:WORKSHOP_POLICY;}
    public NativeStorefrontEndpoint withWorkshop(Workshop qualifier){
        return new NativeStorefrontEndpoint(providerFingerprint,lotId,district,chunkX,chunkZ,streetHint,site,retail,door,outward,
                facadeFingerprint,inside,connector,Objects.requireNonNull(qualifier),null,plaza);
    }
    /** Stable lot identity. Damage or a different entrance cannot mint a new business. */
    public String facilityId(){return (use==null?"native-storefront/":"native-building/")+InfrastructurePlan.hash(providerFingerprint+"\n"+lotId.length()+":"+lotId);}
    public String fingerprint(){return InfrastructurePlan.hash(canonical());}
    public String canonical(){
        var s=new StringBuilder(policy()).append('\n').append(providerFingerprint).append('\n');
        s.append(lotId.length()).append(':').append(lotId).append('\n').append(district.length()).append(':').append(district).append('\n');
        s.append(chunkX).append('|').append(chunkZ).append('|').append(streetHint).append('|').append(site.countryId()).append('|').append(site.cityId());
        if(use==null)s.append('|').append(retail.scale()).append('|').append(retail.trade());
        else s.append('|').append(use.nativeType());
        s.append('|').append(door.asLong()).append('|').append(outward).append('|').append(facadeFingerprint).append('\n');
        s.append(inside).append('\n');connector.forEach(c->s.append(c).append('\n'));
        if(workshop!=null)s.append(workshop.canonical());if(use!=null)s.append(use.canonical());if(plaza!=null)s.append(plaza.canonical());return s.toString();
    }
}
