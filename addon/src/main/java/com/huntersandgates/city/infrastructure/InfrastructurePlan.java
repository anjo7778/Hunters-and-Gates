package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import com.huntersandgates.transport.service.NativeRoadNavigation;

/** Immutable site reservations. No world, chunk or mutable economic record is retained. */
public final class InfrastructurePlan {
    public static final int POLICY=1, MAX_FACILITIES=288*48, MAX_CANDIDATES=2048;
    public static final String TEMPLATE_POLICY="modern_furnished_v4";
    public static final String POWER_TEMPLATE_POLICY="modern_furnished_v4_power_pilot";
    public static final String DISTRICT_POWER_TEMPLATE_POLICY="modern_furnished_v4_district_power";
    public static final String DISTRICT_ESSENTIAL_POWER_TEMPLATE_POLICY="modern_furnished_v4_essential_power";
    public static final String OPERATING_UTILITY_TEMPLATE_POLICY="modern_furnished_v5_utilities";
    public static final String OPERATING_MATERIAL_REPAIR_TEMPLATE_POLICY="modern_furnished_v5_utilities_material_repair";
    public static final String OPERATING_STRUCTURAL_REPAIR_TEMPLATE_POLICY="modern_furnished_v5_utilities_structural_repair";
    public static final String OPERATING_DEVELOPMENT_TEMPLATE_POLICY="modern_furnished_v5_utilities_development";
    public static final String OPERATING_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v5_utility_supplier";
    public static final String OPERATING_PRIMARY_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v5_primary_supplier";
    public static final String UTILITY_TEMPLATE_POLICY="modern_furnished_v4_utility_pilot";
    public static final String MATERIAL_REPAIR_TEMPLATE_POLICY="modern_furnished_v4_material_repair";
    public static final String PROCUREMENT_TEMPLATE_POLICY="modern_furnished_v4_repair_procurement";
    public static final String DEVELOPMENT_TEMPLATE_POLICY="modern_furnished_v4_development";
    public static final String STRUCTURAL_REPAIR_TEMPLATE_POLICY="modern_furnished_v4_structural_repair";
    public static final String REPAIR_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v4_repair_supplier";
    public static final String ORE_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v4_ore_supplier";
    public static final String WATER_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v4_water_supplier";
    public static final String RAIN_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v4_rain_supplier";
    public static final String RESERVE_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v4_reserve_supplier";
    public record Footprint(int minX,int minZ,int maxX,int maxZ) {
        public Footprint {
            if(minX>maxX||minZ>maxZ||Math.abs((long)minX)>2_000_000||Math.abs((long)maxX)>2_000_000
                    ||Math.abs((long)minZ)>2_000_000||Math.abs((long)maxZ)>2_000_000
                    ||maxX-minX>=256||maxZ-minZ>=256)throw new IllegalArgumentException("Invalid facility footprint");
        }
        public int width(){return maxX-minX+1;}
        public int depth(){return maxZ-minZ+1;}
        public boolean contains(int x,int z){return x>=minX&&x<=maxX&&z>=minZ&&z<=maxZ;}
        public boolean intersects(Footprint other,int margin){return minX-margin<=other.maxX&&maxX+margin>=other.minX&&minZ-margin<=other.maxZ&&maxZ+margin>=other.minZ;}
        public boolean intersectsChunk(int x,int z){return minX<=x*16+15&&maxX>=x*16&&minZ<=z*16+15&&maxZ>=z*16;}
        public long chunks(){return (long)(Math.floorDiv(maxX,16)-Math.floorDiv(minX,16)+1)*(Math.floorDiv(maxZ,16)-Math.floorDiv(minZ,16)+1);}
    }
    public record Room(String kind,int minX,int minY,int minZ,int maxX,int maxY,int maxZ) {
        public Room {
            if(kind==null||!kind.matches("[a-z_]{1,48}")||minX>maxX||minY>maxY||minZ>maxZ)
                throw new IllegalArgumentException("Invalid facility room");
        }
        public AABB bounds(){return new AABB(minX,minY,minZ,maxX+1,maxY+1,maxZ+1);}
        public BlockPos center(){return new BlockPos((minX+maxX)/2,minY,(minZ+maxZ)/2);}
    }
    public record Facility(String id,SiteKey site,FacilityKind kind,Footprint footprint,int groundY,
                           Direction facing,String templateId,List<Room> rooms,NativeParkingEndpoint nativeEndpoint) {
        public Facility(String id,SiteKey site,FacilityKind kind,Footprint footprint,int groundY,Direction facing,String templateId,List<Room> rooms){
            this(id,site,kind,footprint,groundY,facing,templateId,rooms,null);
        }
        public Facility {
            Objects.requireNonNull(site);Objects.requireNonNull(kind);Objects.requireNonNull(footprint);Objects.requireNonNull(facing);
            boolean nativeValid=nativeEndpoint!=null&&kind==FacilityKind.PARKING&&Objects.equals(id,nativeEndpoint.facilityId())
                    &&site.equals(nativeEndpoint.site())&&footprint.equals(nativeEndpoint.footprint())
                    &&groundY==Math.floorDiv(nativeEndpoint.service().surface16(),16)-1
                    &&NativeParkingEndpoint.POLICY.equals(templateId)&&rooms!=null&&rooms.isEmpty();
            boolean legacyValid=nativeEndpoint==null&&!(
                id==null||!id.matches("f/[0-9]{1,2}/[0-9]/[a-z_]{1,32}/[0-9]{1,2}")
                    ||groundY<0||groundY>255||!facing.getAxis().isHorizontal()
                    ||!(TEMPLATE_POLICY.equals(templateId)
                        ||(POWER_TEMPLATE_POLICY.equals(templateId)||DISTRICT_POWER_TEMPLATE_POLICY.equals(templateId)||UTILITY_TEMPLATE_POLICY.equals(templateId)
                        ||MATERIAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||PROCUREMENT_TEMPLATE_POLICY.equals(templateId)
                        ||STRUCTURAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||DEVELOPMENT_TEMPLATE_POLICY.equals(templateId))
                        &&MunicipalPowerFixtures.supported(kind)&&footprint.width()==kind.width()&&footprint.depth()==kind.depth()
                        ||DISTRICT_ESSENTIAL_POWER_TEMPLATE_POLICY.equals(templateId)&&MunicipalPowerFixtures.expandedSupported(kind)
                        &&footprint.width()==kind.width()&&footprint.depth()==kind.depth()
                        ||OPERATING_UTILITY_TEMPLATE_POLICY.equals(templateId)&&MunicipalPowerFixtures.operatingSupported(kind)
                        &&footprint.width()==kind.width()&&footprint.depth()==kind.depth()
                        ||(OPERATING_MATERIAL_REPAIR_TEMPLATE_POLICY.equals(templateId)
                            ||OPERATING_STRUCTURAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||OPERATING_DEVELOPMENT_TEMPLATE_POLICY.equals(templateId))
                        &&MunicipalPowerFixtures.supported(kind)&&footprint.width()==kind.width()&&footprint.depth()==kind.depth()
                        ||(REPAIR_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||ORE_SUPPLIER_TEMPLATE_POLICY.equals(templateId)
                            ||WATER_SUPPLIER_TEMPLATE_POLICY.equals(templateId)
                            ||RAIN_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||RESERVE_SUPPLIER_TEMPLATE_POLICY.equals(templateId)
                            ||OPERATING_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||OPERATING_PRIMARY_SUPPLIER_TEMPLATE_POLICY.equals(templateId))&&kind==FacilityKind.WORKSHOP
                        &&footprint.width()==kind.width()&&footprint.depth()==kind.depth())
                    ||rooms==null||rooms.size()>32);
            if(!(nativeValid||legacyValid)||!facing.getAxis().isHorizontal()||rooms==null||rooms.size()>32)
                throw new IllegalArgumentException("Invalid facility identity or template");
            rooms=List.copyOf(rooms);
            for(Room room:rooms)if(!footprint.contains(room.minX,room.minZ)||!footprint.contains(room.maxX,room.maxZ)
                    ||room.minY<groundY-16||room.maxY>groundY+64)throw new IllegalArgumentException("Room escapes facility reservation");
        }
        public boolean municipalOperatingUtilities(){return OPERATING_UTILITY_TEMPLATE_POLICY.equals(templateId)
                ||OPERATING_MATERIAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||OPERATING_STRUCTURAL_REPAIR_TEMPLATE_POLICY.equals(templateId)
                ||OPERATING_DEVELOPMENT_TEMPLATE_POLICY.equals(templateId);}
        public boolean municipalEssentialPower(){return DISTRICT_ESSENTIAL_POWER_TEMPLATE_POLICY.equals(templateId)||municipalOperatingUtilities();}
        /** District membership is separate from the original four-endpoint repair cohort. */
        public boolean municipalDistrictPower(){return DISTRICT_POWER_TEMPLATE_POLICY.equals(templateId)
                ||DISTRICT_ESSENTIAL_POWER_TEMPLATE_POLICY.equals(templateId)||OPERATING_UTILITY_TEMPLATE_POLICY.equals(templateId);}
        public boolean municipalPowerPilot(){return POWER_TEMPLATE_POLICY.equals(templateId)||municipalDistrictPower()||municipalWaterPilot();}
        public boolean municipalWaterPilot(){return municipalOperatingUtilities()||UTILITY_TEMPLATE_POLICY.equals(templateId)||municipalMaterialRepairPilot();}
        public boolean municipalMaterialRepairPilot(){return MATERIAL_REPAIR_TEMPLATE_POLICY.equals(templateId)
                ||OPERATING_MATERIAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||municipalProcurementPilot();}
        public boolean municipalProcurementPilot(){return PROCUREMENT_TEMPLATE_POLICY.equals(templateId)||municipalStructuralRepairPilot();}
        public boolean municipalStructuralRepairPilot(){return STRUCTURAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||DEVELOPMENT_TEMPLATE_POLICY.equals(templateId)
                ||OPERATING_STRUCTURAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||OPERATING_DEVELOPMENT_TEMPLATE_POLICY.equals(templateId);}
        public boolean municipalDevelopmentLot(){return (DEVELOPMENT_TEMPLATE_POLICY.equals(templateId)||OPERATING_DEVELOPMENT_TEMPLATE_POLICY.equals(templateId))&&kind==FacilityKind.SHOP;}
        public boolean municipalRepairSupplier(){return REPAIR_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||municipalOreSupplier();}
        public boolean municipalOreSupplier(){return ORE_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||municipalWaterSupplier();}
        /** Shared collection capability does not change any frozen layout. */
        public boolean municipalWaterSupplier(){return municipalReservoirSupplier()||municipalRainSupplier();}
        public boolean municipalReservoirSupplier(){return WATER_SUPPLIER_TEMPLATE_POLICY.equals(templateId);}
        public boolean municipalRainSupplier(){return RAIN_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||municipalReserveSupplier();}
        public boolean municipalReserveSupplier(){return RESERVE_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||municipalOperatingSupplier();}
        public boolean municipalOperatingSupplier(){return OPERATING_SUPPLIER_TEMPLATE_POLICY.equals(templateId)
                ||OPERATING_PRIMARY_SUPPLIER_TEMPLATE_POLICY.equals(templateId);}
        public int countryId(){return site.countryId();}
        public int cityId(){return site.cityId();}
        public boolean nativeParking(){return nativeEndpoint!=null;}
        public Vec3 servicePosition(){return nativeParking()?new Vec3(nativeEndpoint.service().x()+.5,nativeEndpoint.service().y(),nativeEndpoint.service().z()+.5):Vec3.atBottomCenterOf(entrance());}
        public BlockPos entrance(){
            if(nativeParking())return BlockPos.containing(servicePosition());
            int x=(footprint.minX+footprint.maxX)/2,z=(footprint.minZ+footprint.maxZ)/2;
            if(kind==FacilityKind.ISLAND_ESTATE)return new BlockPos(footprint.minX+(footprint.width()-1)/2,groundY+1,footprint.minZ+6);
            return switch(facing){
                case NORTH -> new BlockPos(x,groundY+1,footprint.minZ);
                case SOUTH -> new BlockPos(x,groundY+1,footprint.maxZ);
                case WEST -> new BlockPos(footprint.minX,groundY+1,z);
                case EAST -> new BlockPos(footprint.maxX,groundY+1,z);
                default -> throw new IllegalStateException("Vertical entrance");
            };
        }
        public int privateFloorY(){return groundY+1+(kind==FacilityKind.PENTHOUSE?(kind.floors()-2)*5:0);}
        /** Ground-level public passage remains outside a residential deed. The
         * island's east path joins its public counter to the south ferry pier;
         * neither its house nor its helicopter apron is a public shortcut. */
        public boolean publicPassage(BlockPos position){
            if(nativeParking())return nativeEndpoint.connector().stream().anyMatch(c->c.x()==position.getX()&&c.z()==position.getZ()&&position.getY()>=Math.floorDiv(c.surface16(),16)&&position.getY()<=Math.floorDiv(c.surface16(),16)+2);
            if(kind==FacilityKind.PENTHOUSE)return position.getY()<privateFloorY();
            if(kind!=FacilityKind.ISLAND_ESTATE||position.getY()<groundY-1||position.getY()>groundY+4)return false;
            int x=position.getX()-footprint.minX,z=position.getZ()-footprint.minZ;
            return x>=29&&x<=53&&z>=6&&z<=7
                    ||x>=49&&x<=53&&z>=6&&z<=57
                    ||x>=29&&x<=53&&z>=56&&z<=57
                    ||x>=29&&x<=33&&z>=58&&z<=63;
        }
        public AABB usableBounds(){if(nativeParking())return new AABB(footprint.minX,minimumY(),footprint.minZ,footprint.maxX+1,maximumY()+1,footprint.maxZ+1);return new AABB(footprint.minX+1,privateFloorY(),footprint.minZ+1,footprint.maxX,groundY+Math.max(5,kind.floors()*5),footprint.maxZ);}
        /** Public-facing terminal stays accessible even when a private residence is locked. */
        public BlockPos terminal(){if(nativeParking())return entrance();return entrance().offset(facing.getAxis()==Direction.Axis.Z?3:0,0,facing.getAxis()==Direction.Axis.X?3:0);}
        public int minimumY(){if(nativeParking())return nativeEndpoint.connector().stream().mapToInt(c->Math.floorDiv(c.surface16(),16)-1).min().orElseThrow();return groundY-(kind.training()?12:kind==FacilityKind.ISLAND_ESTATE?5:4);}
        public int maximumY(){if(nativeParking())return nativeEndpoint.connector().stream().mapToInt(c->Math.floorDiv(c.surface16(),16)+2).max().orElseThrow();return groundY+(kind==FacilityKind.RAIL_STATION||kind==FacilityKind.RAIL_DEPOT||kind==FacilityKind.METRO_STATION?32:kind==FacilityKind.AIRPORT||kind==FacilityKind.HELIPAD||kind==FacilityKind.ISLAND_ESTATE?48:Math.max(12,kind.floors()*5+8));}
        public UUID identity(){return UUID.nameUUIDFromBytes(("huntersgates:"+id).getBytes(StandardCharsets.UTF_8));}
        public String address(){if(nativeParking())return "Public native parking at "+nativeEndpoint.chunkX()+", "+nativeEndpoint.chunkZ()+", district "+cityId();return (1+Math.floorMod(id.hashCode(),998))+" "+kind.label()+" Way, district "+cityId();}
    }
    public record Omission(SiteKey site,FacilityKind kind,String reason) {
        public Omission {Objects.requireNonNull(site);Objects.requireNonNull(kind);if(!Set.of("no_reserved_site","no_coastal_water","no_safe_access").contains(reason)||reason.equals("no_safe_access")&&kind!=FacilityKind.PORT)throw new IllegalArgumentException("Invalid omission");}
    }
    private final long seed;
    private final CityProviderBinding nativeBinding;
    private final String geometryFingerprint,roadFingerprint,fingerprint;
    private final List<Facility> facilities;
    private final List<Facility> powerFacilities;
    private final List<Facility> allPowerFacilities;
    private final Map<SiteKey,List<Facility>> powerGrids;
    private final Facility repairSupplier;
    private final Map<SiteKey,Facility> repairSuppliers;
    private final List<Omission> omissions;
    private final List<CoastalSurvey.Site> coasts;
    private final List<IslandSurvey.Site> islands;
    private final Map<String,Facility> byId;
    private final Map<Long,List<Facility>> byChunk;

    private InfrastructurePlan(long seed,String geometry,String road,List<Facility> facilities,List<Omission> omissions,List<CoastalSurvey.Site> coasts) {
        this(seed,geometry,road,facilities,omissions,coasts,List.of());
    }
    private InfrastructurePlan(long seed,String geometry,String road,List<Facility> facilities,List<Omission> omissions,List<CoastalSurvey.Site> coasts,List<IslandSurvey.Site> islands) {
        this(seed,geometry,road,facilities,omissions,coasts,islands,null);
    }
    private InfrastructurePlan(long seed,String geometry,String road,List<Facility> facilities,List<Omission> omissions,List<CoastalSurvey.Site> coasts,List<IslandSurvey.Site> islands,CityProviderBinding nativeBinding) {
        if(!digest(geometry)||(nativeBinding==null?!digest(road):!road.isEmpty())||facilities.size()>MAX_FACILITIES||omissions.size()>MAX_FACILITIES)throw new IllegalArgumentException("Invalid infrastructure plan");
        this.seed=seed;this.geometryFingerprint=geometry;this.roadFingerprint=road;this.nativeBinding=nativeBinding;
        if(nativeBinding==null&&facilities.stream().anyMatch(Facility::nativeParking))throw new IllegalArgumentException("Native evidence cannot enter a legacy template plan");
        if(nativeBinding!=null&&(nativeBinding.seed()!=seed||!nativeBinding.provider().equals("huntersgates:cityworld")
                ||!nativeBinding.dimension().equals("minecraft:overworld")||facilities.size()<2||facilities.size()>NativeParkingEndpoint.MAX_ENDPOINTS
                ||!omissions.isEmpty()||!coasts.isEmpty()||!islands.isEmpty()
                ||facilities.stream().anyMatch(f->!f.nativeParking()||!f.nativeEndpoint().providerFingerprint().equals(NativeRoadNavigation.providerFingerprint(nativeBinding)))))
            throw new IllegalArgumentException("Invalid frozen native parking manifest");
        this.facilities=List.copyOf(facilities);this.omissions=List.copyOf(omissions);
        this.coasts=List.copyOf(coasts);if(coasts.size()>288||coasts.stream().map(CoastalSurvey.Site::city).distinct().count()!=coasts.size())throw new IllegalArgumentException("Invalid bounded harbor sites");
        this.islands=List.copyOf(islands);if(islands.size()>IslandSurvey.MAX_SITES||islands.stream().map(s->s.city().countryId()).distinct().count()!=islands.size())throw new IllegalArgumentException("Invalid bounded island sites");
        var ids=new LinkedHashMap<String,Facility>();var chunks=new HashMap<Long,List<Facility>>();
        for(Facility facility:facilities){
            if(ids.putIfAbsent(facility.id,facility)!=null)throw new IllegalArgumentException("Duplicate facility");
            Footprint f=facility.footprint;
            for(int z=Math.floorDiv(f.minZ,16);z<=Math.floorDiv(f.maxZ,16);z++)for(int x=Math.floorDiv(f.minX,16);x<=Math.floorDiv(f.maxX,16);x++) {
                var list=chunks.computeIfAbsent(chunkKey(x,z),ignored->new ArrayList<>());
                for(Facility existing:list)if(existing.footprint.intersects(f,0))throw new IllegalArgumentException("Overlapping facilities");
                list.add(facility);
            }
        }
        allPowerFacilities=this.facilities.stream().filter(Facility::municipalPowerPilot).toList();
        powerFacilities=allPowerFacilities.stream().filter(f->!f.municipalDistrictPower()).toList();
        if(!allPowerFacilities.isEmpty()&&(powerFacilities.isEmpty()
                ?allPowerFacilities.stream().anyMatch(f->!f.municipalOperatingUtilities())
                :!validPrimaryPowerGroup(powerFacilities)))
            throw new IllegalArgumentException("Invalid primary municipal power group");
        var grids=new LinkedHashMap<SiteKey,List<Facility>>();
        for(var facility:allPowerFacilities)grids.computeIfAbsent(facility.site(),ignored->new ArrayList<>()).add(facility);
        if(grids.size()>288||grids.values().stream().anyMatch(group->!validPowerGroup(group)))
            throw new IllegalArgumentException("Invalid district municipal power group");
        grids.replaceAll((site,group)->List.copyOf(group));
        powerGrids=Map.copyOf(grids);
        var suppliers=this.facilities.stream().filter(f->f.municipalRepairSupplier()
                &&(!f.municipalOperatingSupplier()||OPERATING_PRIMARY_SUPPLIER_TEMPLATE_POLICY.equals(f.templateId()))).toList();
        boolean procurement=powerFacilities.stream().anyMatch(Facility::municipalProcurementPilot);
        if(suppliers.size()!=(procurement?1:0)||procurement&&!suppliers.getFirst().site().equals(powerFacilities.getFirst().site()))
            throw new IllegalArgumentException("Invalid municipal repair supplier reservation");
        repairSupplier=procurement?suppliers.getFirst():null;
        var supplySites=new LinkedHashMap<SiteKey,Facility>();
        if(repairSupplier!=null)supplySites.put(repairSupplier.site(),repairSupplier);
        for(var facility:this.facilities)if(facility.municipalOperatingSupplier()&&!facility.equals(repairSupplier)){
            var grid=powerGrids.get(facility.site());
            if(grid==null||grid.stream().noneMatch(f->f.kind()==FacilityKind.GOVERNMENT&&f.municipalOperatingUtilities())
                    ||supplySites.putIfAbsent(facility.site(),facility)!=null)
                throw new IllegalArgumentException("Invalid operating utility supplier reservation");
        }
        if(supplySites.size()>288)throw new IllegalArgumentException("Operating supplier bound exceeded");
        repairSuppliers=Map.copyOf(supplySites);
        byId=Map.copyOf(ids);var frozen=new HashMap<Long,List<Facility>>();chunks.forEach((k,v)->frozen.put(k,List.copyOf(v)));
        // Packed chunk keys collide along coordinate diagonals. Preserve the
        // private HashMap's bounded collision handling instead of rebuilding
        // MapN's linear probes. Both the map and each bucket remain frozen.
        byChunk=Collections.unmodifiableMap(frozen);
        fingerprint=hash(canonical());
    }
    public long seed(){return seed;}
    public boolean nativePlan(){return nativeBinding!=null;}
    public Optional<CityProviderBinding> nativeBinding(){return Optional.ofNullable(nativeBinding);}
    /** A complete frozen batch; this factory grants no public access or commissioning. */
    public static InfrastructurePlan nativeParking(long seed,String geography,CityProviderBinding binding,List<NativeParkingEndpoint> endpoints){
        Objects.requireNonNull(binding);Objects.requireNonNull(endpoints);
        var facilities=endpoints.stream().map(e->new Facility(e.facilityId(),e.site(),FacilityKind.PARKING,e.footprint(),
                Math.floorDiv(e.service().surface16(),16)-1,Direction.NORTH,NativeParkingEndpoint.POLICY,List.of(),e))
                .sorted(Comparator.comparing(Facility::id)).toList();
        return new InfrastructurePlan(seed,geography,"",facilities,List.of(),List.of(),List.of(),binding);
    }
    public static InfrastructurePlan restoreNative(long seed,String geography,CityProviderBinding binding,List<NativeParkingEndpoint> endpoints,String fingerprint){
        var result=nativeParking(seed,geography,binding,endpoints);
        if(!result.fingerprint().equals(fingerprint))throw new IllegalArgumentException("Native infrastructure identity changed");return result;
    }
    private void requireLegacy(){if(nativePlan())throw new IllegalStateException("Observed native endpoints are not template reservations");}
    public String fingerprint(){return fingerprint;}
    public String geometryFingerprint(){return geometryFingerprint;}
    public String roadFingerprint(){return roadFingerprint;}
    public List<Facility> facilities(){return facilities;}
    /** Original single cohort: procurement, repair and development retain only this group. */
    public List<Facility> powerFacilities(){return powerFacilities;}
    /** All saved physical power endpoints, including independent district groups. */
    public List<Facility> allPowerFacilities(){return allPowerFacilities;}
    public List<Facility> powerGridAt(SiteKey site){return powerGrids.getOrDefault(site,List.of());}
    private static boolean validPrimaryPowerGroup(List<Facility> group){
        return !group.isEmpty()&&validPowerMembership(group,false)
                &&group.stream().map(Facility::templateId).distinct().count()==1;
    }
    private static boolean validPowerGroup(List<Facility> group){
        if(group.stream().anyMatch(Facility::municipalOperatingUtilities)){
            if(!validOperatingMembership(group)||group.stream().anyMatch(f->!f.municipalOperatingUtilities()))return false;
            var source=group.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            // Only the existing first cohort can carry repair/development authority.
            // Its additional consumers share the operating policy without gaining it.
            return group.stream().allMatch(f->f.templateId().equals(source.templateId())
                    ||!MunicipalPowerFixtures.supported(f.kind())&&OPERATING_UTILITY_TEMPLATE_POLICY.equals(f.templateId()));
        }
        return !group.isEmpty()&&validPowerMembership(group,group.getFirst().municipalEssentialPower())
                &&group.stream().map(Facility::templateId).distinct().count()==1;
    }
    private static boolean validOperatingMembership(List<Facility> group){
        return group.size()>=2&&group.size()<=MunicipalPowerFixtures.OPERATING_ENDPOINTS
                &&group.stream().allMatch(f->MunicipalPowerFixtures.operatingSupported(f.kind()))
                &&group.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).count()==1
                &&group.stream().anyMatch(f->f.kind()!=FacilityKind.GOVERNMENT)
                &&group.stream().collect(java.util.stream.Collectors.groupingBy(Facility::kind,java.util.stream.Collectors.counting()))
                    .entrySet().stream().allMatch(entry->entry.getValue()<=(entry.getKey()==FacilityKind.HOUSE?2:1))
                &&group.stream().map(Facility::site).distinct().count()==1;
    }
    private static boolean validPowerMembership(List<Facility> group,boolean expanded){
        return group.size()>=2&&group.size()<=(expanded?MunicipalPowerFixtures.EXPANDED_ENDPOINTS:4)
                &&group.stream().allMatch(f->expanded?MunicipalPowerFixtures.expandedSupported(f.kind()):MunicipalPowerFixtures.supported(f.kind()))
                &&group.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).count()==1
                &&group.stream().anyMatch(f->MunicipalPowerFixtures.consumer(f.kind()))
                &&group.stream().map(Facility::kind).distinct().count()==group.size()
                &&group.stream().map(Facility::site).distinct().count()==1;
    }
    public List<Facility> waterFacilities(){return powerFacilities.stream().filter(Facility::municipalWaterPilot).toList();}
    public List<Facility> allWaterFacilities(){return allPowerFacilities.stream().filter(Facility::municipalWaterPilot).toList();}
    public List<Facility> waterGridAt(SiteKey site){return powerGridAt(site).stream().filter(Facility::municipalWaterPilot).toList();}
    public Optional<Facility> repairSupplier(){return Optional.ofNullable(repairSupplier);}
    /** Explicit local supplier only. The old primary supplier accessor retains
     * its original construction and reserve ownership. */
    public Optional<Facility> repairSupplierAt(SiteKey site){return Optional.ofNullable(repairSuppliers.get(site));}
    public List<Facility> repairSuppliers(){return repairSuppliers.values().stream().sorted(Comparator.comparing(Facility::id)).toList();}
    public List<Omission> omissions(){return omissions;}
    public List<CoastalSurvey.Site> coasts(){return coasts;}
    public List<IslandSurvey.Site> islands(){return islands;}
    /** Offshore properties are added only after the ordinary road grades have
     * been solved. Their own helicopter apron is the physical access route. */
    public InfrastructurePlan withIslands(List<IslandSurvey.Site> sites,List<SiteKey> rejected){
        requireLegacy();
        if(!islands.isEmpty()||facilities.stream().anyMatch(f->f.kind()==FacilityKind.ISLAND_ESTATE))throw new IllegalArgumentException("Island admission may only run once");
        var all=new ArrayList<>(facilities);var exclusions=new ArrayList<>(omissions);
        for(var site:sites){
            if(all.stream().anyMatch(f->f.footprint().intersects(site.footprint(),24)))throw new IllegalArgumentException("Island overlaps another completed reservation");
            var key=site.city();String id="f/"+key.countryId()+"/"+key.cityId()+"/island_estate/0";int grade=site.waterY()+1;
            all.add(new Facility(id,key,FacilityKind.ISLAND_ESTATE,site.footprint(),grade,Direction.NORTH,TEMPLATE_POLICY,rooms(FacilityKind.ISLAND_ESTATE,site.footprint(),grade)));
        }
        for(var site:rejected){
            if(sites.stream().anyMatch(s->s.city().countryId()==site.countryId())||exclusions.stream().anyMatch(o->o.site().equals(site)&&o.kind()==FacilityKind.ISLAND_ESTATE))throw new IllegalArgumentException("Conflicting island admission");
            exclusions.add(new Omission(site,FacilityKind.ISLAND_ESTATE,"no_coastal_water"));
        }
        all.sort(Comparator.comparing(Facility::id));return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,all,exclusions,coasts,sites);
    }
    /** Apply the complete, proven driveway grade assignment before this plan is
     * frozen. Positions and identities stay fixed; room floors follow their
     * own foundation. A waterfront may never be moved away from its water. */
    public InfrastructurePlan withGroundGrades(Map<String,Integer> grades){
        requireLegacy();
        if(!grades.keySet().equals(byId.keySet()))throw new IllegalArgumentException("Facility grade assignment lost a reservation");
        boolean changed=false;var adjusted=new ArrayList<Facility>();
        for(var f:facilities){
            int grade=grades.get(f.id());if((f.kind()==FacilityKind.PORT||f.kind()==FacilityKind.ISLAND_ESTATE)&&grade!=f.groundY())throw new IllegalArgumentException("A waterfront cannot leave its surveyed water grade");
            if(grade==f.groundY()){adjusted.add(f);continue;}
            changed=true;adjusted.add(new Facility(f.id(),f.site(),f.kind(),f.footprint(),grade,f.facing(),f.templateId(),rooms(f.kind(),f.footprint(),grade)));
        }
        return changed?new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,adjusted,omissions,coasts,islands):this;
    }
    /** Admission exclusions are frozen with the accepted layout, without resampling on reload. */
    public InfrastructurePlan withCoastalRejections(List<SiteKey> rejected){
        requireLegacy();
        if(rejected.isEmpty())return this;
        if(rejected.size()>288||new HashSet<>(rejected).size()!=rejected.size())throw new IllegalArgumentException("Invalid coastal rejection set");
        var all=new ArrayList<>(omissions);
        for(var site:rejected.stream().sorted(Comparator.comparingInt(SiteKey::countryId).thenComparingInt(SiteKey::cityId)).toList()){
            if(coasts.stream().anyMatch(c->c.city().equals(site))||all.stream().anyMatch(o->o.site().equals(site)&&o.kind()==FacilityKind.PORT&&o.reason().equals("no_safe_access")))throw new IllegalArgumentException("A harbor cannot be both accepted and rejected");
            all.add(new Omission(site,FacilityKind.PORT,"no_safe_access"));
        }
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,facilities,all,coasts,islands);
    }
    public Optional<Facility> facility(String id){return Optional.ofNullable(byId.get(id));}
    public List<Facility> bySite(SiteKey site){return facilities.stream().filter(f->f.site.equals(site)).toList();}
    public List<Facility> atChunk(int x,int z){return byChunk.getOrDefault(chunkKey(x,z),List.of());}
    public Optional<Facility> at(int x,int y,int z){return atChunk(Math.floorDiv(x,16),Math.floorDiv(z,16)).stream().filter(f->f.footprint.contains(x,z)&&y>=f.minimumY()&&y<=f.maximumY()).findFirst();}
    public boolean reservesChunk(int x,int z){return !atChunk(x,z).isEmpty();}
    public static long chunkKey(int x,int z){return ((long)z<<32)|(x&0xffffffffL);}

    public static InfrastructurePlan create(long seed,List<Country> countries,CitySitePlan cities,
                                             CityTerrainSurvey.Result terrain,RoadNetworkPlan roads) {
        return create(seed,countries,cities,terrain,roads,List.of());
    }
    public static InfrastructurePlan create(long seed,List<Country> countries,CitySitePlan cities,
                                             CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,List<CoastalSurvey.Site> coasts) {
        return create(seed,countries,cities,terrain,roads,coasts,true);
    }
    /** Fresh admission supplies the actual development-owner capability. The
     * pure layout stays deterministic; saved plans retain their own policy. */
    public static InfrastructurePlan create(long seed,List<Country> countries,CitySitePlan cities,
                                             CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,List<CoastalSurvey.Site> coasts,
                                             boolean developmentAvailable) {
        Objects.requireNonNull(terrain);Objects.requireNonNull(roads);
        if(seed!=terrain.seed()||!cities.fingerprint().equals(CitySitePlan.of(seed,countries).fingerprint()))throw new IllegalArgumentException("Infrastructure geography mismatch");
        List<Facility> placed=new ArrayList<>();List<Omission> omitted=new ArrayList<>();
        Map<Integer,Country> nations=new HashMap<>();for(Country c:countries)nations.put(c.id(),c);
        List<RoadSegment> roadSegments=new ArrayList<>();for(var edge:roads.edges())for(int i=1;i<edge.waypoints().size();i++)roadSegments.add(new RoadSegment(edge.waypoints().get(i-1),edge.waypoints().get(i)));
        var ordered=cities.sites().stream().sorted(Comparator.comparingInt(CitySitePlan.Site::countryId).thenComparingInt(CitySitePlan.Site::cityId)).toList();
        // An inhabited country still needs a national airport when raw terrain
        // rejects its logical capital. Choose its largest admitted city, with
        // stable city identity as the tie-breaker; never invent city admission.
        Map<Integer,Integer> airportHubs=new HashMap<>();
        for(var country:countries)ordered.stream().filter(s->s.countryId()==country.id()&&terrain.admitted(s.countryId(),s.cityId()))
                .sorted(Comparator.comparingInt(CitySitePlan.Site::radius).reversed().thenComparingInt(CitySitePlan.Site::cityId))
                .findFirst().ifPresent(s->airportHubs.put(country.id(),s.cityId()));
        for(var coast:coasts){
            var city=ordered.stream().filter(s->s.countryId()==coast.city().countryId()&&s.cityId()==coast.city().cityId()).findFirst().orElseThrow(()->new IllegalArgumentException("Harbor belongs to unknown city"));
            if(!terrain.admitted(city.countryId(),city.cityId()))throw new IllegalArgumentException("Harbor city was not admitted");
            var box=coast.footprint();var bounds=nations.get(city.countryId()).bounds();
            if(!bounds.contains(box.minX(),box.minZ())||!bounds.contains(box.maxX(),box.maxZ())||intersectsRoad(box,roads,16))throw new IllegalArgumentException("Harbor overlaps geographic reservations");
            Direction facing=Math.abs(box.minX()+32-city.centerX())>Math.abs(box.minZ()+16-city.centerZ())?(box.minX()+32>city.centerX()?Direction.WEST:Direction.EAST):(box.minZ()+16>city.centerZ()?Direction.NORTH:Direction.SOUTH);
            String id="f/"+city.countryId()+"/"+city.cityId()+"/port/0";
            placed.add(new Facility(id,coast.city(),FacilityKind.PORT,box,coast.waterY(),facing,TEMPLATE_POLICY,rooms(FacilityKind.PORT,box,coast.waterY())));
        }
        // Reserve each city's essential services before any city's optional annexes.
        // Otherwise a compact country's first capital can consume its last town's
        // hospital or station site while still finding room for luxury amenities.
        Set<FacilityKind> essential=EnumSet.of(FacilityKind.RAIL_STATION,FacilityKind.APARTMENT,FacilityKind.HOSPITAL,
                FacilityKind.BUS_TERMINAL,FacilityKind.TRAINING_CENTER,FacilityKind.ASSOCIATION,
                FacilityKind.SUPERMARKET,FacilityKind.POLICE,FacilityKind.FIRE_STATION);
        // The final pass reserves optional immersion annexes only after every
        // original essential and optional site has had its normal reservation.
        for(int pass=0;pass<3;pass++)for(var site:ordered){
            if(pass==2&&!Objects.equals(airportHubs.get(site.countryId()),site.cityId()))continue;
            var decision=terrain.decisions().stream().filter(d->d.countryId()==site.countryId()&&d.cityId()==site.cityId()).findFirst().orElseThrow();
            if(!decision.admitted())continue;
            SiteKey key=new SiteKey(site.countryId(),site.cityId());int grade=initialCityGrade(decision);
            // Each candidate is at most 704 blocks from this city center. Filter once
            // per city rather than rescanning every country's buildings/roads per lot.
            int left=site.centerX()-912,right=site.centerX()+912,top=site.centerZ()-912,bottom=site.centerZ()+912;
            List<Facility> nearby=new ArrayList<>(placed.stream().filter(f->f.footprint.minX<=right&&f.footprint.maxX>=left&&f.footprint.minZ<=bottom&&f.footprint.maxZ>=top).toList());
            List<CitySitePlan.Site> nearbyCities=cities.sites().stream().filter(c->c.minChunkX()*16<=right&&c.maxChunkX()*16+15>=left&&c.minChunkZ()*16<=bottom&&c.maxChunkZ()*16+15>=top).toList();
            List<RoadSegment> nearbyRoads=roadSegments.stream().filter(r->r.intersects(left,top,right,bottom,16)).toList();
            Map<String,List<Candidate>> candidateCache=new HashMap<>();
            List<FacilityKind> desired=pass==2?List.of(FacilityKind.MILITARY_BASE,FacilityKind.RESOURCE_DEPOT)
                    :desired(site.capital(),Objects.equals(airportHubs.get(site.countryId()),site.cityId()));
            Map<FacilityKind,Integer> count=new EnumMap<>(FacilityKind.class);
            for(FacilityKind kind:desired){
                int ordinal=count.merge(kind,1,Integer::sum)-1;
                if(pass<2&&essential.contains(kind)!=(pass==0))continue;
                Facility found=place(seed,site,nations.get(site.countryId()),key,grade,kind,ordinal,nearby,nearbyCities,nearbyRoads,candidateCache);
                if(found==null)omitted.add(new Omission(key,kind,"no_reserved_site"));else{placed.add(found);nearby.add(found);}
            }
        }
        placed.sort(Comparator.comparing(Facility::id));
        return new InfrastructurePlan(seed,cities.fingerprint(),roads.fingerprint(),enrollPowerPilot(placed,developmentAvailable),omitted,coasts);
    }
    /** Enroll only an existing, completely reserved civic/retail group. No
     * additional footprints, road claims or retrofit of restored plans. */
    static List<Facility> enrollPowerPilot(List<Facility> placed,boolean developmentAvailable){
        Set<SiteKey> retailSites=new HashSet<>();
        for(var f:placed)if(MunicipalPowerFixtures.consumer(f.kind()))retailSites.add(f.site());
        var source=placed.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT&&retailSites.contains(f.site()))
                .min(Comparator.comparingInt(Facility::countryId).thenComparingInt(Facility::cityId).thenComparing(Facility::id)).orElse(null);
        var sourceSite=source==null?null:source.site();
        var supplier=placed.stream().filter(f->f.site().equals(sourceSite)&&f.kind()==FacilityKind.WORKSHOP)
                .min(Comparator.comparing(Facility::id)).orElse(null);
        boolean development=developmentAvailable&&supplier!=null&&placed.stream().filter(f->f.site().equals(sourceSite))
                .map(Facility::kind).collect(java.util.stream.Collectors.toSet()).containsAll(Set.of(FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT));
        String utilityPolicy=supplier==null?OPERATING_MATERIAL_REPAIR_TEMPLATE_POLICY
                :development?OPERATING_DEVELOPMENT_TEMPLATE_POLICY:OPERATING_STRUCTURAL_REPAIR_TEMPLATE_POLICY;
        // The original layout reserves two houses and one of each other
        // supported kind. Stable identity selects that bounded set without
        // moving properties or silently turning extra reservations into loads.
        var candidates=new HashMap<SiteKey,List<Facility>>();
        for(var f:placed)if(MunicipalPowerFixtures.operatingSupported(f.kind()))
            candidates.computeIfAbsent(f.site(),ignored->new ArrayList<>()).add(f);
        Set<String> operatingIds=new HashSet<>();
        candidates.forEach((site,available)->{
            var counts=new EnumMap<FacilityKind,Integer>(FacilityKind.class);
            var group=available.stream().sorted(Comparator.comparing(Facility::id))
                    .filter(f->counts.merge(f.kind(),1,Integer::sum)<=(f.kind()==FacilityKind.HOUSE?2:1)).toList();
            if(validOperatingMembership(group))group.forEach(f->operatingIds.add(f.id()));
        });
        var operatingSites=placed.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT&&operatingIds.contains(f.id()))
                .map(Facility::site).collect(java.util.stream.Collectors.toSet());
        var localSuppliers=new HashMap<SiteKey,String>();
        for(var f:placed.stream().sorted(Comparator.comparing(Facility::id)).toList())
            if(f.kind()==FacilityKind.WORKSHOP&&operatingSites.contains(f.site())&&!f.site().equals(sourceSite))
                localSuppliers.putIfAbsent(f.site(),f.id());
        return placed.stream().map(f->{
            String policy=f.site().equals(sourceSite)&&MunicipalPowerFixtures.supported(f.kind())&&operatingIds.contains(f.id())?utilityPolicy
                    :f.equals(supplier)?OPERATING_PRIMARY_SUPPLIER_TEMPLATE_POLICY
                    :f.id().equals(localSuppliers.get(f.site()))?OPERATING_SUPPLIER_TEMPLATE_POLICY
                    :operatingIds.contains(f.id())?OPERATING_UTILITY_TEMPLATE_POLICY:null;
            return policy==null?f:new Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),policy,f.rooms());
        }).toList();
    }
    /** Reopening a frozen world retains its admitted template lineage. Every
     * identity, kind, footprint, height, orientation and room must still agree;
     * this never authorizes new land or silently migrates existing chunks. */
    public InfrastructurePlan withSavedTemplatePolicies(InfrastructurePlan saved){
        if(saved==null||seed!=saved.seed||!geometryFingerprint.equals(saved.geometryFingerprint)
                ||!roadFingerprint.equals(saved.roadFingerprint)||!omissions.equals(saved.omissions)
                ||!coasts.equals(saved.coasts)||!islands.equals(saved.islands)||facilities.size()!=saved.facilities.size())
            throw new IllegalArgumentException("Saved infrastructure geometry changed");
        var frozen=new ArrayList<Facility>();
        for(var f:facilities){
            var old=saved.facility(f.id()).orElseThrow(()->new IllegalArgumentException("Saved facility was lost"));
            var copied=new Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),old.templateId(),f.rooms());
            if(!copied.equals(old))throw new IllegalArgumentException("Saved facility geometry changed");
            frozen.add(copied);
        }
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,frozen,omissions,coasts,islands);
    }
    public static InfrastructurePlan restore(long seed,String geometry,String road,List<Facility> facilities,List<Omission> omissions,String expectedFingerprint) {
        return restore(seed,geometry,road,facilities,omissions,List.of(),expectedFingerprint);
    }
    public static InfrastructurePlan restore(long seed,String geometry,String road,List<Facility> facilities,List<Omission> omissions,List<CoastalSurvey.Site> coasts,String expectedFingerprint) {
        return restore(seed,geometry,road,facilities,omissions,coasts,List.of(),expectedFingerprint);
    }
    public static InfrastructurePlan restore(long seed,String geometry,String road,List<Facility> facilities,List<Omission> omissions,List<CoastalSurvey.Site> coasts,List<IslandSurvey.Site> islands,String expectedFingerprint) {
        var plan=new InfrastructurePlan(seed,geometry,road,facilities,omissions,coasts,islands);
        if(!plan.fingerprint.equals(expectedFingerprint))throw new IllegalArgumentException("Infrastructure identity changed");return plan;
    }
    public static int initialCityGrade(CityTerrainSurvey.Decision decision){
        int[] levels=decision.samples().stream().mapToInt(s->CityTerrainSurvey.nativeLevel(s.oceanFloorHeight())).sorted().toArray();
        if(levels.length!=9)throw new IllegalArgumentException("Facility requires admitted city survey");return 71+6*levels[4];
    }
    private static List<FacilityKind> desired(boolean capital,boolean airportHub){
        var base=new ArrayList<>(List.of(FacilityKind.RAIL_STATION,FacilityKind.BUS_TERMINAL,FacilityKind.APARTMENT,FacilityKind.HOUSE,
                FacilityKind.HOSPITAL,FacilityKind.ASSOCIATION,FacilityKind.TRAINING_CENTER,FacilityKind.SUPERMARKET,
                FacilityKind.SCHOOL,FacilityKind.POLICE,FacilityKind.FIRE_STATION,FacilityKind.GOVERNMENT,
                FacilityKind.GUILD_HQ,FacilityKind.WORKSHOP,FacilityKind.RESTAURANT,FacilityKind.SHOP,FacilityKind.HOTEL,
                FacilityKind.DEALERSHIP,FacilityKind.PARKING,FacilityKind.GARAGE,FacilityKind.HELIPAD,
                FacilityKind.FREIGHT_TERMINAL,FacilityKind.PARK,FacilityKind.BUS_STOP,FacilityKind.HOUSE,FacilityKind.CLINIC));
        if(capital)base.addAll(List.of(FacilityKind.AIRPORT,FacilityKind.RAIL_DEPOT,FacilityKind.METRO_STATION,FacilityKind.METRO_STATION,
                FacilityKind.UNIVERSITY,FacilityKind.PENTHOUSE,FacilityKind.MANSION,FacilityKind.HANGAR,FacilityKind.ACADEMY,
                FacilityKind.LABORATORY,FacilityKind.BANK,FacilityKind.CINEMA,FacilityKind.AUCTION_HOUSE,
                FacilityKind.INSURANCE,FacilityKind.NEWSROOM,FacilityKind.ARENA,FacilityKind.CONTAINMENT,FacilityKind.SERVICE_AREA));
        else if(airportHub)base.addAll(List.of(FacilityKind.AIRPORT,FacilityKind.RAIL_DEPOT,FacilityKind.HANGAR));
        return List.copyOf(base);
    }
    private record Candidate(int x,int z,long score){}
    private record RoadSegment(RoadNetworkPlan.Point a,RoadNetworkPlan.Point b){
        boolean intersects(int minX,int minZ,int maxX,int maxZ,int clearance){return minX-clearance<=Math.max(a.x(),b.x())&&maxX+clearance>=Math.min(a.x(),b.x())&&minZ-clearance<=Math.max(a.z(),b.z())&&maxZ+clearance>=Math.min(a.z(),b.z());}
    }
    private static Facility place(long seed,CitySitePlan.Site site,Country country,SiteKey key,int grade,FacilityKind kind,int ordinal,
                                  List<Facility> placed,List<CitySitePlan.Site> cities,List<RoadSegment> roads,Map<String,List<Candidate>> candidateCache){
        int width=kind.width(),depth=kind.depth();
        // At most 2,048 deterministic options; large facilities start outside the city core.
        int radius=kind==FacilityKind.AIRPORT?32:24;
        List<Candidate> candidates=candidateCache.computeIfAbsent(width+":"+depth+":"+radius,ignored->candidates(seed,site,width,depth,radius));
        int tried=0;
        for(Candidate candidate:candidates){
            if(tried++>=MAX_CANDIDATES)break;
            Footprint box=new Footprint(candidate.x,candidate.z,candidate.x+width-1,candidate.z+depth-1);
            if(box.minX<country.bounds().minX()+16||box.minZ<country.bounds().minZ()+16
                    ||box.maxX>=country.bounds().maxX()-16||box.maxZ>=country.bounds().maxZ()-16)continue;
            if(placed.stream().anyMatch(f->f.footprint.intersects(box,f.kind==FacilityKind.PORT?128:18)))continue;
            // Keep the original city buildings intact. The annex is reserved before native FEATURES.
            if(cities.stream().anyMatch(c->box.minX<=c.maxChunkX()*16+23&&box.maxX>=c.minChunkX()*16-8
                    &&box.minZ<=c.maxChunkZ()*16+23&&box.maxZ>=c.minChunkZ()*16-8))continue;
            if(roads.stream().anyMatch(r->r.intersects(box.minX,box.minZ,box.maxX,box.maxZ,16)))continue;
            Direction facing=Math.abs(box.minX+width/2-site.centerX())>Math.abs(box.minZ+depth/2-site.centerZ())
                    ?(box.minX+width/2>site.centerX()?Direction.WEST:Direction.EAST)
                    :(box.minZ+depth/2>site.centerZ()?Direction.NORTH:Direction.SOUTH);
            String id="f/"+key.countryId()+"/"+key.cityId()+"/"+kind.name().toLowerCase(Locale.ROOT)+"/"+ordinal;
            return new Facility(id,key,kind,box,grade,facing,TEMPLATE_POLICY,rooms(kind,box,grade));
        }
        return null;
    }
    private static List<Candidate> candidates(long seed,CitySitePlan.Site site,int width,int depth,int radius){
        List<Candidate> candidates=new ArrayList<>();int cx=Math.floorDiv(site.centerX(),16),cz=Math.floorDiv(site.centerZ(),16);
        for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++){
            int x=(cx+dx)*16,z=(cz+dz)*16;
            long distance=(long)(x+width/2-site.centerX())*(x+width/2-site.centerX())+(long)(z+depth/2-site.centerZ())*(z+depth/2-site.centerZ());
            long tie=Math.floorMod(CountryModel.mixed(seed,((long)x<<32)^z),256);
            candidates.add(new Candidate(x,z,distance*256+tie));
        }
        candidates.sort(Comparator.comparingLong(Candidate::score).thenComparingInt(Candidate::z).thenComparingInt(Candidate::x));return List.copyOf(candidates.subList(0,Math.min(MAX_CANDIDATES,candidates.size())));
    }
    public static boolean intersectsRoad(Footprint b,RoadNetworkPlan roads,int clearance){
        for(var edge:roads.edges())for(int i=1;i<edge.waypoints().size();i++){
            var a=edge.waypoints().get(i-1);var z=edge.waypoints().get(i);
            if(b.minX-clearance<=Math.max(a.x(),z.x())&&b.maxX+clearance>=Math.min(a.x(),z.x())
                    &&b.minZ-clearance<=Math.max(a.z(),z.z())&&b.maxZ+clearance>=Math.min(a.z(),z.z()))return true;
        }
        return false;
    }
    public static List<Room> rooms(FacilityKind kind,Footprint f,int y){
        List<Room> result=new ArrayList<>();
        if(kind==FacilityKind.ISLAND_ESTATE){
            result.add(new Room("reception",f.minX+29,y+1,f.minZ+6,f.minX+35,y+4,f.minZ+7));
            for(int floor=0;floor<2;floor++)result.add(new Room("residence",f.minX+17,y+floor*5+1,f.minZ+9,f.minX+46,y+floor*5+4,f.minZ+38));
            result.add(new Room("helipad",f.minX+20,y+1,f.minZ+43,f.minX+43,y+12,f.minZ+57));
            result.add(new Room("dock",f.minX+29,y,f.minZ+58,f.minX+33,y+4,f.minZ+63));return List.copyOf(result);
        }
        result.add(new Room("reception",f.minX+3,y+1,f.minZ+3,Math.min(f.minX+10,f.maxX-3),y+4,Math.min(f.minZ+10,f.maxZ-3)));
        if(kind.training()){
            result.add(new Room("combat_arena",f.minX+4,y-10,f.minZ+4,f.maxX-4,y-3,f.maxZ-4));
            String[] equipment={"gravity","reflex","endurance","precision","recovery","observation","simulation","research"};
            int cell=(f.width()-6)/4;
            for(int i=0;i<equipment.length;i++){int x=f.minX+3+(i%4)*cell,z=f.minZ+3+(i/4)*10;result.add(new Room(equipment[i],x,y+1,z,x+cell-2,y+4,z+6));}
        }else if(kind.residential()){
            // The luxury deed covers only the upper two floors. The tower's
            // ground lobby and connecting stairs remain shared building access.
            for(int floor=kind==FacilityKind.PENTHOUSE?kind.floors()-2:0;floor<Math.max(1,kind.floors());floor++){
                result.add(new Room("residence",f.minX+3,y+floor*5+1,f.minZ+3,f.maxX-3,y+floor*5+4,f.maxZ-3));
            }
        }else if(kind==FacilityKind.MILITARY_BASE){
            result.add(new Room("briefing",f.minX+4,y+1,f.minZ+12,f.minX+18,y+4,f.minZ+22));
            result.add(new Room("equipment_storage",f.minX+20,y+1,f.minZ+12,f.maxX-3,y+4,f.maxZ-3));
            result.add(new Room("barracks",f.minX+3,y+6,f.minZ+12,f.maxX-3,y+9,f.maxZ-3));
        }else if(kind==FacilityKind.RESOURCE_DEPOT){
            result.add(new Room("sorting",f.minX+4,y+1,f.minZ+12,f.minX+18,y+4,f.maxZ-3));
            result.add(new Room("dispatch",f.minX+20,y+1,f.minZ+12,f.maxX-3,y+4,f.maxZ-3));
        }else if(kind==FacilityKind.HOSPITAL||kind==FacilityKind.CLINIC)result.add(new Room("recovery",f.minX+3,y+1,f.minZ+12,f.maxX-3,y+4,f.maxZ-3));
        else if(kind==FacilityKind.RAIL_STATION||kind==FacilityKind.METRO_STATION)result.add(new Room("platform",f.minX+2,y+13,f.minZ+depthHalf(f),f.maxX-2,y+18,f.maxZ-2));
        else if(kind==FacilityKind.AIRPORT){
            result.add(new Room("terminal",f.minX+9,y+1,f.minZ+6,f.minX+71,y+4,f.minZ+31));
            result.add(new Room("departures",f.minX+15,y+6,f.minZ+6,f.minX+71,y+9,f.minZ+31));
            result.add(new Room("control_tower",f.maxX-22,y+13,f.minZ+9,f.maxX-16,y+16,f.minZ+15));
            result.add(new Room("runway",f.minX+16,y+1,f.minZ+48,f.maxX-16,y+24,f.maxZ-16));
        }
        return List.copyOf(result);
    }
    private static int depthHalf(Footprint f){return f.depth()/2;}
    private String canonical(){
        if(nativePlan()){
            var s=new StringBuilder("huntersgates:native_infrastructure:v1\n").append(seed).append('\n').append(geometryFingerprint).append('\n')
                    .append(NativeRoadNavigation.providerFingerprint(nativeBinding)).append('\n');
            for(var f:facilities)s.append(f.nativeEndpoint().canonical());return s.toString();
        }
        StringBuilder s=new StringBuilder("huntersgates:infrastructure:").append(POLICY).append('\n').append(seed).append('\n').append(geometryFingerprint).append('\n').append(roadFingerprint).append('\n');
        for(Facility f:facilities){s.append(f.id).append('|').append(f.site.countryId()).append('|').append(f.site.cityId()).append('|').append(f.kind).append('|').append(f.footprint).append('|').append(f.groundY).append('|').append(f.facing).append('|').append(f.templateId).append('\n');for(Room r:f.rooms)s.append(r).append('\n');}
        for(Omission o:omissions)s.append(o).append('\n');for(CoastalSurvey.Site coast:coasts)s.append(coast).append('\n');for(IslandSurvey.Site island:islands)s.append(island).append('\n');return s.toString();
    }
    public static String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}}
    public static boolean digest(String value){return value!=null&&value.matches("[0-9a-f]{64}");}
}
