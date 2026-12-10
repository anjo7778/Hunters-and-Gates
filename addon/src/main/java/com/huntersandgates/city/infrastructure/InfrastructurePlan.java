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
    public static final String UTILITY_TEMPLATE_POLICY="modern_furnished_v4_utility_pilot";
    public static final String MATERIAL_REPAIR_TEMPLATE_POLICY="modern_furnished_v4_material_repair";
    public static final String PROCUREMENT_TEMPLATE_POLICY="modern_furnished_v4_repair_procurement";
    public static final String DEVELOPMENT_TEMPLATE_POLICY="modern_furnished_v4_development";
    public static final String HOUSING_TEMPLATE_POLICY="modern_furnished_v5_housing_infill";
    public static final String COUNTRY_DISTRIBUTION_TEMPLATE_POLICY="modern_furnished_v13_country_road_conduits";
    public static final String COUNTRY_DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v13_country_conduits_supplier";
    public static final String DISTRIBUTION_TEMPLATE_POLICY="modern_furnished_v12_road_conduits";
    public static final String DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v12_conduits_supplier";
    public static final String SERVICES_TEMPLATE_POLICY="modern_furnished_v11_municipal_services";
    public static final String SERVICES_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v11_services_supplier";
    public static final String DISTRICT_TEMPLATE_POLICY="modern_furnished_v10_municipal_district";
    public static final String DISTRICT_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v10_district_supplier";
    public static final String STRUCTURAL_REPAIR_TEMPLATE_POLICY="modern_furnished_v4_structural_repair";
    public static final String REPAIR_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v4_repair_supplier";
    public static final String ORE_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v4_ore_supplier";
    public static final String WATER_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v4_water_supplier";
    public static final String RAIN_WATER_SUPPLIER_TEMPLATE_POLICY="modern_furnished_v4_rain_water_supplier";
    public static final String WORKSHOP_ASSET_TEMPLATE_POLICY="modern_furnished_v5_workshop_assets";
    public static final String WORKSHOP_AUTONOMY_TEMPLATE_POLICY="modern_furnished_v6_workshop_autonomy";
    public static final String STORAGE_RECOVERY_TEMPLATE_POLICY="modern_furnished_v7_storage_recovery";
    public static final String MATERIAL_PROCESSING_TEMPLATE_POLICY="modern_furnished_v8_material_processing";
    public static final String REGIONAL_FREIGHT_TEMPLATE_POLICY="modern_furnished_v9_regional_freight";
    public static final String FOOD_TEMPLATE_POLICY="modern_food_district_v2",FOOD_RETAIL_TEMPLATE_POLICY="modern_food_retail_v1";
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
                           Direction facing,String templateId,List<Room> rooms,NativeParkingEndpoint nativeEndpoint,NativeStorefrontEndpoint storefront) {
        public Facility(String id,SiteKey site,FacilityKind kind,Footprint footprint,int groundY,Direction facing,String templateId,List<Room> rooms,NativeParkingEndpoint nativeEndpoint){
            this(id,site,kind,footprint,groundY,facing,templateId,rooms,nativeEndpoint,null);
        }
        public Facility(String id,SiteKey site,FacilityKind kind,Footprint footprint,int groundY,Direction facing,String templateId,List<Room> rooms){
            this(id,site,kind,footprint,groundY,facing,templateId,rooms,null);
        }
        public Facility {
            Objects.requireNonNull(site);Objects.requireNonNull(kind);Objects.requireNonNull(footprint);Objects.requireNonNull(facing);
            boolean nativeValid=storefront==null&&nativeEndpoint!=null&&kind==FacilityKind.PARKING&&Objects.equals(id,nativeEndpoint.facilityId())
                    &&site.equals(nativeEndpoint.site())&&footprint.equals(nativeEndpoint.footprint())
                    &&groundY==Math.floorDiv(nativeEndpoint.service().surface16(),16)-1
                    &&NativeParkingEndpoint.POLICY.equals(templateId)&&rooms!=null&&rooms.isEmpty();
            boolean retailValid=nativeEndpoint==null&&storefront!=null&&kind==FacilityKind.SHOP&&Objects.equals(id,storefront.facilityId())
                    &&site.equals(storefront.site())&&footprint.equals(storefront.footprint())&&groundY==storefront.door().getY()-1
                    &&facing==storefront.outward()&&NativeStorefrontEndpoint.POLICY.equals(templateId)&&rooms!=null&&rooms.isEmpty();
            boolean legacyValid=storefront==null&&nativeEndpoint==null&&id!=null&&id.matches("f/[0-9]{1,2}/[0-9]/[a-z_]{1,32}/[0-9]{1,2}")
                    &&groundY>=0&&groundY<=255&&((TEMPLATE_POLICY.equals(templateId)&&kind!=FacilityKind.FOOD_DISTRICT)
                        ||(SERVICES_TEMPLATE_POLICY.equals(templateId)||SERVICES_SUPPLIER_TEMPLATE_POLICY.equals(templateId)
                            ||DISTRIBUTION_TEMPLATE_POLICY.equals(templateId)||DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||COUNTRY_DISTRIBUTION_TEMPLATE_POLICY.equals(templateId)||(COUNTRY_DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||MunicipalForestryYard.SUPPLIER_POLICY.equals(templateId)))
                        &&kind!=FacilityKind.FOOD_DISTRICT&&id.endsWith("/0")
                        &&(!(DISTRIBUTION_TEMPLATE_POLICY.equals(templateId)||DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||COUNTRY_DISTRIBUTION_TEMPLATE_POLICY.equals(templateId)||(COUNTRY_DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||MunicipalForestryYard.SUPPLIER_POLICY.equals(templateId)))
                            ||id.equals("f/"+site.countryId()+"/"+site.cityId()+"/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0"))
                        &&((SERVICES_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||(COUNTRY_DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||MunicipalForestryYard.SUPPLIER_POLICY.equals(templateId)))==(kind==FacilityKind.WORKSHOP))
                        &&(footprint.width()==kind.width()&&footprint.depth()==kind.depth()
                            ||kind==FacilityKind.PORT&&footprint.width()==kind.depth()&&footprint.depth()==kind.width())
                        ||FOOD_TEMPLATE_POLICY.equals(templateId)&&kind==FacilityKind.FOOD_DISTRICT&&footprint.width()==92&&footprint.depth()==114&&facing==Direction.NORTH&&rooms!=null&&rooms.isEmpty()
                        ||FOOD_RETAIL_TEMPLATE_POLICY.equals(templateId)&&kind==FacilityKind.SHOP&&footprint.width()==16&&footprint.depth()==16&&facing==Direction.WEST
                        ||(POWER_TEMPLATE_POLICY.equals(templateId)||UTILITY_TEMPLATE_POLICY.equals(templateId)
                        ||MATERIAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||PROCUREMENT_TEMPLATE_POLICY.equals(templateId)
                        ||STRUCTURAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||DEVELOPMENT_TEMPLATE_POLICY.equals(templateId))
                        &&MunicipalPowerFixtures.supported(kind)&&footprint.width()==kind.width()&&footprint.depth()==kind.depth()
                        ||(HOUSING_TEMPLATE_POLICY.equals(templateId)||DISTRICT_TEMPLATE_POLICY.equals(templateId))&&(MunicipalPowerFixtures.supported(kind)||kind==FacilityKind.HOUSE&&id.endsWith("/0"))
                        &&footprint.width()==kind.width()&&footprint.depth()==kind.depth()
                        ||(REPAIR_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||ORE_SUPPLIER_TEMPLATE_POLICY.equals(templateId)
                            ||WATER_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||RAIN_WATER_SUPPLIER_TEMPLATE_POLICY.equals(templateId)
                            ||WORKSHOP_ASSET_TEMPLATE_POLICY.equals(templateId)||WORKSHOP_AUTONOMY_TEMPLATE_POLICY.equals(templateId)
                            ||STORAGE_RECOVERY_TEMPLATE_POLICY.equals(templateId)||MATERIAL_PROCESSING_TEMPLATE_POLICY.equals(templateId)
                            ||REGIONAL_FREIGHT_TEMPLATE_POLICY.equals(templateId)||DISTRICT_SUPPLIER_TEMPLATE_POLICY.equals(templateId))&&kind==FacilityKind.WORKSHOP
                        &&footprint.width()==kind.width()&&footprint.depth()==kind.depth());
            if(!(nativeValid||retailValid||legacyValid)||!facing.getAxis().isHorizontal()||rooms==null||rooms.size()>32)
                throw new IllegalArgumentException("Invalid facility identity or template");
            rooms=List.copyOf(rooms);
            for(Room room:rooms)if(!footprint.contains(room.minX,room.minZ)||!footprint.contains(room.maxX,room.maxZ)
                    ||room.minY<groundY-16||room.maxY>groundY+64)throw new IllegalArgumentException("Room escapes facility reservation");
        }
        public boolean municipalForestry(){return MunicipalForestryYard.enabled(this);}
        public boolean municipalDistribution(){return DISTRIBUTION_TEMPLATE_POLICY.equals(templateId)||DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||COUNTRY_DISTRIBUTION_TEMPLATE_POLICY.equals(templateId)||(COUNTRY_DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||MunicipalForestryYard.SUPPLIER_POLICY.equals(templateId));}
        public boolean municipalCountryDistribution(){return COUNTRY_DISTRIBUTION_TEMPLATE_POLICY.equals(templateId)||(COUNTRY_DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||MunicipalForestryYard.SUPPLIER_POLICY.equals(templateId));}
        public boolean municipalServices(){return municipalDistribution()||SERVICES_TEMPLATE_POLICY.equals(templateId)||SERVICES_SUPPLIER_TEMPLATE_POLICY.equals(templateId);}
        public boolean municipalPowerPilot(){return municipalServices()||POWER_TEMPLATE_POLICY.equals(templateId)||municipalWaterPilot();}
        public boolean municipalWaterPilot(){return municipalServices()||UTILITY_TEMPLATE_POLICY.equals(templateId)||municipalMaterialRepairPilot();}
        public boolean municipalMaterialRepairPilot(){return MATERIAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||municipalProcurementPilot();}
        public boolean municipalProcurementPilot(){return PROCUREMENT_TEMPLATE_POLICY.equals(templateId)||municipalStructuralRepairPilot();}
        public boolean municipalStructuralRepairPilot(){return STRUCTURAL_REPAIR_TEMPLATE_POLICY.equals(templateId)||DEVELOPMENT_TEMPLATE_POLICY.equals(templateId)||municipalHousingPilot();}
        public boolean municipalHousingPilot(){return municipalServices()||HOUSING_TEMPLATE_POLICY.equals(templateId)||DISTRICT_TEMPLATE_POLICY.equals(templateId);}
        public boolean municipalHousingLot(){return municipalHousingPilot()&&kind==FacilityKind.HOUSE;}
        public boolean municipalDevelopmentLot(){return (DEVELOPMENT_TEMPLATE_POLICY.equals(templateId)||municipalHousingPilot())&&kind==FacilityKind.SHOP||municipalHousingLot();}
        public boolean municipalRepairSupplier(){return REPAIR_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||municipalOreSupplier();}
        public boolean municipalOreSupplier(){return ORE_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||municipalWaterSupplier();}
        public boolean municipalWaterSupplier(){return WATER_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||municipalRainWaterSupplier();}
        public boolean municipalRainWaterSupplier(){return RAIN_WATER_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||municipalWorkshopAssetRepair();}
        public boolean municipalDistrictSupplier(){return (COUNTRY_DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||MunicipalForestryYard.SUPPLIER_POLICY.equals(templateId))||DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||SERVICES_SUPPLIER_TEMPLATE_POLICY.equals(templateId)||DISTRICT_SUPPLIER_TEMPLATE_POLICY.equals(templateId);}
        public boolean municipalRegionalFreight(){return REGIONAL_FREIGHT_TEMPLATE_POLICY.equals(templateId)||municipalDistrictSupplier();}
        public boolean municipalMaterialProcessing(){return MATERIAL_PROCESSING_TEMPLATE_POLICY.equals(templateId)||municipalRegionalFreight();}
        public boolean municipalStorageRecovery(){return STORAGE_RECOVERY_TEMPLATE_POLICY.equals(templateId)||municipalMaterialProcessing();}
        public boolean municipalWorkshopAutonomy(){return WORKSHOP_AUTONOMY_TEMPLATE_POLICY.equals(templateId)||municipalStorageRecovery();}
        public boolean municipalWorkshopAssetRepair(){return WORKSHOP_ASSET_TEMPLATE_POLICY.equals(templateId)||municipalWorkshopAutonomy();}
        public int countryId(){return site.countryId();}
        public int cityId(){return site.cityId();}
        public boolean nativeParking(){return nativeEndpoint!=null;}
        public boolean foodDistrict(){return FOOD_TEMPLATE_POLICY.equals(templateId)&&kind==FacilityKind.FOOD_DISTRICT;}
        public boolean foodRetail(){return FOOD_RETAIL_TEMPLATE_POLICY.equals(templateId)&&kind==FacilityKind.SHOP;}
        /** Food's compound uses its paired retail service entrance. Its
         * internal premises are not a second mainland road address. */
        public boolean requiresRoadAccess(){return kind!=FacilityKind.ISLAND_ESTATE&&!foodDistrict();}
        public boolean nativeStorefront(){return storefront!=null;}
        public Vec3 servicePosition(){return nativeParking()?new Vec3(nativeEndpoint.service().x()+.5,nativeEndpoint.service().y(),nativeEndpoint.service().z()+.5):Vec3.atBottomCenterOf(entrance());}
        public BlockPos entrance(){
            if(nativeStorefront())return storefront.entrance();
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
            if(nativeStorefront())return storefront.connector().stream().anyMatch(c->c.x()==position.getX()&&c.z()==position.getZ()
                    &&position.getY()>=Math.floorDiv(c.surface16(),16)&&position.getY()<=Math.floorDiv(c.surface16(),16)+2);
            if(nativeParking())return nativeEndpoint.connector().stream().anyMatch(c->c.x()==position.getX()&&c.z()==position.getZ()&&position.getY()>=Math.floorDiv(c.surface16(),16)&&position.getY()<=Math.floorDiv(c.surface16(),16)+2);
            if(kind==FacilityKind.PENTHOUSE)return position.getY()<privateFloorY();
            if(kind!=FacilityKind.ISLAND_ESTATE||position.getY()<groundY-1||position.getY()>groundY+4)return false;
            int x=position.getX()-footprint.minX,z=position.getZ()-footprint.minZ;
            return x>=29&&x<=53&&z>=6&&z<=7
                    ||x>=49&&x<=53&&z>=6&&z<=57
                    ||x>=29&&x<=53&&z>=56&&z<=57
                    ||x>=29&&x<=33&&z>=58&&z<=63;
        }
        public AABB usableBounds(){if(nativeStorefront())return new AABB(footprint.minX,privateFloorY(),footprint.minZ,footprint.maxX+1,maximumY()+1,footprint.maxZ+1);if(nativeParking())return new AABB(footprint.minX,minimumY(),footprint.minZ,footprint.maxX+1,maximumY()+1,footprint.maxZ+1);return new AABB(footprint.minX+1,privateFloorY(),footprint.minZ+1,footprint.maxX,groundY+(municipalForestry()?24:Math.max(5,kind.floors()*5)),footprint.maxZ);}
        /** Public-facing terminal stays accessible even when a private residence is locked. */
        public BlockPos terminal(){if(nativeParking()||nativeStorefront())return entrance();return entrance().offset(facing.getAxis()==Direction.Axis.Z?3:0,0,facing.getAxis()==Direction.Axis.X?3:0);}
        public int minimumY(){if(nativeStorefront())return groundY;if(nativeParking())return nativeEndpoint.connector().stream().mapToInt(c->Math.floorDiv(c.surface16(),16)-1).min().orElseThrow();return groundY-(kind.training()?12:kind==FacilityKind.ISLAND_ESTATE?5:4);}
        public int maximumY(){if(municipalForestry())return groundY+24;if(nativeStorefront())return groundY+4;if(nativeParking())return nativeEndpoint.connector().stream().mapToInt(c->Math.floorDiv(c.surface16(),16)+2).max().orElseThrow();return groundY+(kind==FacilityKind.RAIL_STATION||kind==FacilityKind.RAIL_DEPOT||kind==FacilityKind.METRO_STATION?32:kind==FacilityKind.AIRPORT||kind==FacilityKind.HELIPAD||kind==FacilityKind.ISLAND_ESTATE?48:Math.max(12,kind.floors()*5+8));}
        public UUID identity(){return UUID.nameUUIDFromBytes(("huntersgates:"+id).getBytes(StandardCharsets.UTF_8));}
        public String address(){if(nativeStorefront())return storefront.retail().trade()+" storefront at "+storefront.chunkX()+", "+storefront.chunkZ()+", district "+cityId();if(nativeParking())return "Public native parking at "+nativeEndpoint.chunkX()+", "+nativeEndpoint.chunkZ()+", district "+cityId();return (1+Math.floorMod(id.hashCode(),998))+" "+kind.label()+" Way, district "+cityId();}
    }
    public record Omission(SiteKey site,FacilityKind kind,String reason) {
        public Omission {Objects.requireNonNull(site);Objects.requireNonNull(kind);if(!Set.of("no_reserved_site","no_coastal_water","no_safe_access").contains(reason)||reason.equals("no_safe_access")&&kind!=FacilityKind.PORT)throw new IllegalArgumentException("Invalid omission");}
    }
    private final long seed;
    private final CityProviderBinding nativeBinding;
    private final boolean nativeStorefrontBase;
    private final InfrastructurePlan nativeRoot;
    private final List<NativeStorefrontEndpoint> storefronts;
    private final String geometryFingerprint,roadFingerprint,fingerprint;
    private final List<Facility> facilities;
    private final List<Facility> powerFacilities;
    private final Facility repairSupplier;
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
        this(seed,geometry,road,facilities,omissions,coasts,islands,nativeBinding,false);
    }
    private InfrastructurePlan(long seed,String geometry,String road,List<Facility> facilities,List<Omission> omissions,List<CoastalSurvey.Site> coasts,List<IslandSurvey.Site> islands,CityProviderBinding nativeBinding,boolean storefrontBase) {
        this.nativeStorefrontBase=storefrontBase;this.nativeRoot=null;this.storefronts=List.of();
        if(!digest(geometry)||(nativeBinding==null?!digest(road):!road.isEmpty())||facilities.size()>MAX_FACILITIES||omissions.size()>MAX_FACILITIES)throw new IllegalArgumentException("Invalid infrastructure plan");
        this.seed=seed;this.geometryFingerprint=geometry;this.roadFingerprint=road;this.nativeBinding=nativeBinding;
        if(nativeBinding==null&&facilities.stream().anyMatch(f->f.nativeParking()||f.nativeStorefront()))throw new IllegalArgumentException("Native evidence cannot enter a legacy template plan");
        if(nativeBinding!=null&&(nativeBinding.seed()!=seed||!nativeBinding.provider().equals("huntersgates:cityworld")
                ||!nativeBinding.dimension().equals("minecraft:overworld")||(storefrontBase?!facilities.isEmpty():facilities.size()<2)||facilities.size()>NativeParkingEndpoint.MAX_ENDPOINTS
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
        FoodDistrictReservations.validate(this.facilities);
        powerFacilities=this.facilities.stream().filter(Facility::municipalPowerPilot).toList();
        boolean services=powerFacilities.stream().anyMatch(Facility::municipalServices);
        boolean distribution=powerFacilities.stream().anyMatch(Facility::municipalDistribution);
        if(distribution&&powerFacilities.stream().anyMatch(f->!f.municipalDistribution()))throw new IllegalArgumentException("Mixed physical municipal distribution policies");
        if(powerFacilities.stream().anyMatch(Facility::municipalCountryDistribution)&&powerFacilities.stream().anyMatch(f->f.municipalDistribution()&&!f.municipalCountryDistribution()))
            throw new IllegalArgumentException("Mixed original global/country physical policies");
        boolean districts=services||powerFacilities.stream().anyMatch(f->DISTRICT_TEMPLATE_POLICY.equals(f.templateId()));
        var groups=powerFacilities.stream().collect(java.util.stream.Collectors.groupingBy(Facility::site));
        if(districts&&(groups.size()>288||powerFacilities.stream().anyMatch(f->services?!f.municipalServices():!DISTRICT_TEMPLATE_POLICY.equals(f.templateId())))
                ||!districts&&groups.size()>1)throw new IllegalArgumentException("Mixed or oversized municipal district policies");
        for(var group:groups.values()){
            if(services){
                var kinds=group.stream().map(Facility::kind).collect(java.util.stream.Collectors.toSet());
                if(group.size()>FacilityKind.values().length-1||kinds.size()!=group.size()
                        ||!kinds.containsAll(Set.of(FacilityKind.GOVERNMENT,FacilityKind.WORKSHOP,FacilityKind.APARTMENT,
                            FacilityKind.HOUSE,FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT))
                        ||group.stream().anyMatch(f->!f.municipalServices()||!f.id().endsWith("/0")))
                    throw new IllegalArgumentException("Invalid municipal services group");
                continue;
            }
            boolean housing=group.stream().anyMatch(Facility::municipalHousingPilot);
            if(group.size()<2||group.size()>(housing?5:4)
                    ||housing&&(group.size()!=5||!group.stream().map(Facility::kind).collect(java.util.stream.Collectors.toSet())
                    .equals(Set.of(FacilityKind.GOVERNMENT,FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT,FacilityKind.HOUSE)))
                    ||group.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).count()!=1
                    ||group.stream().map(Facility::kind).distinct().count()!=group.size()
                    ||group.stream().map(Facility::templateId).distinct().count()!=1)
                throw new IllegalArgumentException("Invalid municipal power pilot group");
        }
        var suppliers=this.facilities.stream().filter(Facility::municipalRepairSupplier).toList();
        boolean procurement=powerFacilities.stream().anyMatch(Facility::municipalProcurementPilot);
        if(suppliers.size()!=(procurement?groups.size():0)||suppliers.stream().map(Facility::site).distinct().count()!=suppliers.size()
                ||procurement&&suppliers.stream().anyMatch(f->!groups.containsKey(f.site())||districts!=f.municipalDistrictSupplier()))
            throw new IllegalArgumentException("Invalid municipal repair supplier reservation");
        repairSupplier=procurement?suppliers.getFirst():null;
        byId=Map.copyOf(ids);var frozen=new HashMap<Long,List<Facility>>();chunks.forEach((k,v)->frozen.put(k,List.copyOf(v)));byChunk=Map.copyOf(frozen);
        fingerprint=hash(canonical());
    }
    /** Read-only catalogue view. The original infrastructure identity and frozen
     * parking manifest never change. Storefront authorization/content is bound
     * separately by NativeStorefrontSavedData, not smuggled into a new root. */
    private InfrastructurePlan(InfrastructurePlan base,List<NativeStorefrontEndpoint> retail){
        var root=base.nativeRoot();
        if(!root.nativePlan()||retail.size()>NativeStorefrontEndpoint.MAX_STOREFRONTS)throw new IllegalArgumentException("Invalid native storefront catalogue");
        seed=root.seed;nativeBinding=root.nativeBinding;nativeStorefrontBase=root.nativeStorefrontBase;nativeRoot=root;
        geometryFingerprint=root.geometryFingerprint;roadFingerprint=root.roadFingerprint;fingerprint=root.fingerprint;
        omissions=root.omissions;coasts=root.coasts;islands=root.islands;storefronts=List.copyOf(retail);
        powerFacilities=root.powerFacilities;repairSupplier=root.repairSupplier;
        var all=new ArrayList<>(root.facilities);var ids=new LinkedHashMap<String,Facility>();var chunks=new HashMap<Long,List<Facility>>();
        for(var e:retail){
            if(!e.providerFingerprint().equals(NativeRoadNavigation.providerFingerprint(nativeBinding)))throw new IllegalArgumentException("Foreign storefront provider");
            all.add(new Facility(e.facilityId(),e.site(),FacilityKind.SHOP,e.footprint(),e.door().getY()-1,e.outward(),NativeStorefrontEndpoint.POLICY,List.of(),null,e));
        }
        all.sort(Comparator.comparing(Facility::id));
        for(var f:all){
            if(ids.putIfAbsent(f.id(),f)!=null)throw new IllegalArgumentException("Duplicate native property");
            for(int z=Math.floorDiv(f.footprint.minZ,16);z<=Math.floorDiv(f.footprint.maxZ,16);z++)for(int x=Math.floorDiv(f.footprint.minX,16);x<=Math.floorDiv(f.footprint.maxX,16);x++){
                var list=chunks.computeIfAbsent(chunkKey(x,z),ignored->new ArrayList<>());
                if(list.stream().anyMatch(other->other.footprint.intersects(f.footprint,0)))throw new IllegalArgumentException("Overlapping native properties");list.add(f);
            }
        }
        facilities=List.copyOf(all);byId=Map.copyOf(ids);var frozen=new HashMap<Long,List<Facility>>();chunks.forEach((k,v)->frozen.put(k,List.copyOf(v)));byChunk=Map.copyOf(frozen);
    }
    public InfrastructurePlan nativeRoot(){return nativeRoot==null?this:nativeRoot;}
    public boolean nativeStorefrontBase(){return nativeStorefrontBase;}
    public List<NativeStorefrontEndpoint> storefronts(){return storefronts;}
    public InfrastructurePlan withStorefronts(List<NativeStorefrontEndpoint> retail){return retail.isEmpty()?nativeRoot():new InfrastructurePlan(this,retail);}
    public static InfrastructurePlan nativeStorefrontBase(long seed,String geography,CityProviderBinding binding){
        return new InfrastructurePlan(seed,geography,"",List.of(),List.of(),List.of(),List.of(),Objects.requireNonNull(binding),true);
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
    /** At most one explicitly versioned group in a new saved plan. */
    public List<Facility> powerFacilities(){return powerFacilities;}
    public List<Facility> powerFacilities(SiteKey site){return powerFacilities.stream().filter(f->f.site().equals(site)).toList();}
    public List<Facility> waterFacilities(){return powerFacilities.stream().filter(Facility::municipalWaterPilot).toList();}
    public Optional<Facility> repairSupplier(){return Optional.ofNullable(repairSupplier);}
    public List<Facility> repairSuppliers(){return facilities.stream().filter(Facility::municipalRepairSupplier).toList();}
    public Optional<Facility> repairSupplier(SiteKey site){return repairSuppliers().stream().filter(f->f.site().equals(site)).findFirst();}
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
        var resolved=new LinkedHashMap<>(grades);
        for(var f:facilities)if(f.foodDistrict()){
            var peer=FoodDistrictReservations.retailId(f.site());var grade=grades.get(peer);
            if(grade==null||grades.containsKey(f.id())&&!grades.get(f.id()).equals(grade))
                throw new IllegalArgumentException("Food district and retail must retain one admitted grade");
            resolved.put(f.id(),grade);
        }
        if(!resolved.keySet().equals(byId.keySet()))throw new IllegalArgumentException("Facility grade assignment lost a reservation");
        boolean changed=false;var adjusted=new ArrayList<Facility>();
        for(var f:facilities){
            int grade=resolved.get(f.id());if((f.kind()==FacilityKind.PORT||f.kind()==FacilityKind.ISLAND_ESTATE)&&grade!=f.groundY())throw new IllegalArgumentException("A waterfront cannot leave its surveyed water grade");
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

    public List<Facility> foodDistricts(){return facilities.stream().filter(Facility::foodDistrict).toList();}
    InfrastructurePlan appendFoodReservations(List<Facility> additions){
        requireLegacy();var all=new ArrayList<>(facilities);all.addAll(additions);
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,all,omissions,coasts,islands);
    }

    /** New authorized worlds may repair the original supplier's two production
     * assets. Existing planner overloads and saved template policies retain
     * their contracts; no land, native cell or inventory is added here. */
    public InfrastructurePlan withWorkshopAssetRepair(){
        var supplier=repairSupplier().filter(f->RAIN_WATER_SUPPLIER_TEMPLATE_POLICY.equals(f.templateId())).orElse(null);
        if(supplier==null)return this;
        var enrolled=facilities.stream().map(f->!f.equals(supplier)?f:new Facility(f.id(),f.site(),f.kind(),f.footprint(),
                f.groundY(),f.facing(),WORKSHOP_ASSET_TEMPLATE_POLICY,f.rooms())).toList();
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,enrolled,omissions,coasts,islands);
    }

    /** Fresh construction may make original missing hardware from finite native
     * inputs. Earlier asset policies retain their exact finished-item contract. */
    public InfrastructurePlan withWorkshopAutonomy(){
        var base=withWorkshopAssetRepair();
        var supplier=base.repairSupplier().filter(f->WORKSHOP_ASSET_TEMPLATE_POLICY.equals(f.templateId())).orElse(null);
        if(supplier==null)return base;
        var next=base.facilities.stream().map(f->!f.equals(supplier)?f:new Facility(f.id(),f.site(),f.kind(),f.footprint(),
                f.groundY(),f.facing(),WORKSHOP_AUTONOMY_TEMPLATE_POLICY,f.rooms())).toList();
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,next,omissions,coasts,islands);
    }
    /** Fresh-only public salvage capability; old supplier policies keep their
     * original destroyed-locker hold. Geometry and initial inventories stay exact. */
    public InfrastructurePlan withWorkshopStorageRecovery(){
        var base=withWorkshopAutonomy();
        var supplier=base.repairSupplier().filter(f->WORKSHOP_AUTONOMY_TEMPLATE_POLICY.equals(f.templateId())).orElse(null);
        if(supplier==null)return base;
        var enrolled=base.facilities.stream().map(f->!f.equals(supplier)?f:new Facility(f.id(),f.site(),f.kind(),f.footprint(),
                f.groundY(),f.facing(),STORAGE_RECOVERY_TEMPLATE_POLICY,f.rooms())).toList();
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,enrolled,omissions,coasts,islands);
    }

    /** Fresh-only finite native furnace processing. Old supplier lineages
     * retain their exact recipe and input-intake capabilities. */
    public InfrastructurePlan withMaterialProcessing(){
        var base=withWorkshopStorageRecovery();
        var supplier=base.repairSupplier().filter(f->STORAGE_RECOVERY_TEMPLATE_POLICY.equals(f.templateId())).orElse(null);
        if(supplier==null)return base;
        var enrolled=base.facilities.stream().map(f->!f.equals(supplier)?f:new Facility(f.id(),f.site(),f.kind(),f.footprint(),
                f.groundY(),f.facing(),MATERIAL_PROCESSING_TEMPLATE_POLICY,f.rooms())).toList();
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,enrolled,omissions,coasts,islands);
    }

    /** Fresh-only physical regional market custody. Reopening never upgrades
     * an older supplier or converts a partially elapsed abstract freight leg. */
    public InfrastructurePlan withRegionalFreight(){
        var base=withMaterialProcessing();
        var supplier=base.repairSupplier().filter(f->MATERIAL_PROCESSING_TEMPLATE_POLICY.equals(f.templateId())).orElse(null);
        if(supplier==null)return base;
        var enrolled=base.facilities.stream().map(f->!f.equals(supplier)?f:new Facility(f.id(),f.site(),f.kind(),f.footprint(),
                f.groundY(),f.facing(),REGIONAL_FREIGHT_TEMPLATE_POLICY,f.rooms())).toList();
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,enrolled,omissions,coasts,islands);
    }

    /** Fresh-only enrollment of complete already reserved city groups. Frozen
     * plans are restored verbatim; no footprint, road, account or stock is added. */
    public InfrastructurePlan withMunicipalDistricts(){
        requireLegacy();if(powerFacilities.stream().anyMatch(Facility::municipalServices))return this;var eligible=new HashSet<SiteKey>();
        var bySite=facilities.stream().collect(java.util.stream.Collectors.groupingBy(Facility::site));
        for(var entry:bySite.entrySet()){
            var kinds=entry.getValue().stream().filter(f->f.id().endsWith("/0")&&!f.foodDistrict())
                    .map(Facility::kind).collect(java.util.stream.Collectors.toSet());
            if(kinds.containsAll(Set.of(FacilityKind.GOVERNMENT,FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT,
                    FacilityKind.APARTMENT,FacilityKind.HOUSE,FacilityKind.WORKSHOP)))eligible.add(entry.getKey());
        }
        // Never leave an old pilot mixed with a different new district lineage.
        if(eligible.isEmpty()||powerFacilities.stream().anyMatch(f->!eligible.contains(f.site())))return this;
        var enrolled=facilities.stream().map(f->{
            if(!eligible.contains(f.site())||!f.id().endsWith("/0"))return f;
            String policy=f.kind()==FacilityKind.WORKSHOP?DISTRICT_SUPPLIER_TEMPLATE_POLICY
                    :MunicipalPowerFixtures.supported(f.kind())||f.kind()==FacilityKind.HOUSE?DISTRICT_TEMPLATE_POLICY:null;
            return policy==null?f:new Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),policy,f.rooms());
        }).toList();
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,enrolled,omissions,coasts,islands);
    }

    /** Fresh service capability. Original reservations, rooms and access stay
     * authoritative. Saved policy restoration never calls this selector. */
    public InfrastructurePlan withMunicipalServices(){
        if(powerFacilities.stream().anyMatch(Facility::municipalDistribution))return this;
        var base=withMunicipalDistricts();
        var sites=base.repairSuppliers().stream().filter(Facility::municipalDistrictSupplier)
                .map(Facility::site).collect(java.util.stream.Collectors.toSet());
        if(sites.isEmpty())return base;
        var enrolled=base.facilities.stream().map(f->{
            if(!sites.contains(f.site())||!f.id().endsWith("/0")||f.foodDistrict()||f.foodRetail()
                    ||f.nativeParking()||f.nativeStorefront())return f;
            String policy=f.kind()==FacilityKind.WORKSHOP?SERVICES_SUPPLIER_TEMPLATE_POLICY:SERVICES_TEMPLATE_POLICY;
            return new Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),policy,f.rooms());
        }).toList();
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,enrolled,omissions,coasts,islands);
    }

    /** Explicit candidate capability only. Normal fresh generation keeps its
     * prior policy until physical construction/observation qualification. */
    public InfrastructurePlan withMunicipalDistribution(){
        var base=withMunicipalServices();
        if(base.powerFacilities.stream().anyMatch(Facility::municipalDistribution))return base;
        var enrolled=base.facilities.stream().map(f->!f.municipalServices()?f:new Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),
                f.kind()==FacilityKind.WORKSHOP?DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY:DISTRIBUTION_TEMPLATE_POLICY,f.rooms())).toList();
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,enrolled,omissions,coasts,islands);
    }

    /** Explicit fresh candidate only; old physical plans retain v12 and its
     * original global index. Normal generation remains on its qualified policy. */
    public InfrastructurePlan withCountryMunicipalDistribution(){
        var base=withMunicipalDistribution();
        if(base.powerFacilities.stream().anyMatch(Facility::municipalCountryDistribution))return base;
        var enrolled=base.facilities.stream().map(f->!f.municipalDistribution()?f:new Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),
                f.kind()==FacilityKind.WORKSHOP?COUNTRY_DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY:COUNTRY_DISTRIBUTION_TEMPLATE_POLICY,f.rooms())).toList();
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,enrolled,omissions,coasts,islands);
    }

    /** Explicit fresh candidate only. No saved plan or ordinary generation
     * changes policy, footprint, transport endpoint or declared stock. */
    public InfrastructurePlan withMunicipalResourceYards(){
        var base=withCountryMunicipalDistribution();
        var enrolled=base.facilities.stream().map(f->!f.municipalDistrictSupplier()||f.municipalForestry()?f:
                new Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),
                    MunicipalForestryYard.SUPPLIER_POLICY,f.rooms())).toList();
        return new InfrastructurePlan(seed,geometryFingerprint,roadFingerprint,enrolled,omissions,coasts,islands);
    }

    /** Explicit fresh-only capability selection. Legacy planner overloads
     * retain their finite WATER supplier; reopening still restores the saved
     * policy verbatim. This never changes a reservation or an existing plan. */
    public static InfrastructurePlan createFresh(long seed,List<Country> countries,CitySitePlan cities,
                                                  CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,List<CoastalSurvey.Site> coasts,
                                                  boolean developmentAvailable,boolean rainAvailable){
        var plan=create(seed,countries,cities,terrain,roads,coasts,developmentAvailable);
        if(!developmentAvailable||!rainAvailable)return plan;
        var supplier=plan.repairSupplier().filter(f->WATER_SUPPLIER_TEMPLATE_POLICY.equals(f.templateId())).orElse(null);
        if(supplier==null)return plan;
        var facilities=plan.facilities.stream().map(f->!f.equals(supplier)?f:new Facility(f.id(),f.site(),f.kind(),f.footprint(),
                f.groundY(),f.facing(),RAIN_WATER_SUPPLIER_TEMPLATE_POLICY,f.rooms())).toList();
        return new InfrastructurePlan(plan.seed,plan.geometryFingerprint,plan.roadFingerprint,facilities,plan.omissions,plan.coasts,plan.islands);
    }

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
        return create(seed,countries,cities,terrain,roads,coasts,developmentAvailable,false);
    }
    /** Housing infill is a fresh-only capability with its own complete cohort.
     * Existing overloads and restored policies retain their original geometry and admission. */
    public static InfrastructurePlan create(long seed,List<Country> countries,CitySitePlan cities,
                                             CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,List<CoastalSurvey.Site> coasts,
                                             boolean developmentAvailable,boolean housingAvailable) {
        return create(seed,countries,cities,terrain,roads,coasts,developmentAvailable,housingAvailable,false);
    }
    public static InfrastructurePlan create(long seed,List<Country> countries,CitySitePlan cities,
                                             CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,List<CoastalSurvey.Site> coasts,
                                             boolean developmentAvailable,boolean housingAvailable,boolean rainAvailable) {
        return create(seed,countries,cities,terrain,roads,coasts,developmentAvailable,housingAvailable,rainAvailable,false);
    }
    /** New-world planner lineage. Spend the same finite candidate budget on
     * actual annex land outside the native core, including large capitals.
     * The saved owner records this lineage; old create overloads stay exact. */
    public static InfrastructurePlan createPerimeter(long seed,List<Country> countries,CitySitePlan cities,
                                             CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,List<CoastalSurvey.Site> coasts,
                                             boolean developmentAvailable,boolean housingAvailable,boolean rainAvailable) {
        return create(seed,countries,cities,terrain,roads,coasts,developmentAvailable,housingAvailable,rainAvailable,true);
    }
    private static InfrastructurePlan create(long seed,List<Country> countries,CitySitePlan cities,
                                             CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,List<CoastalSurvey.Site> coasts,
                                             boolean developmentAvailable,boolean housingAvailable,boolean rainAvailable,boolean perimeter) {
        if(housingAvailable&&!developmentAvailable)throw new IllegalArgumentException("Housing requires the original development owner");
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
            // Include the complete versioned search envelope in every overlap
            // query. Filtering an expanded search with the old 912-block box
            // would silently lose foreign facilities or neighbouring cities.
            int reach=perimeter?site.radius()+1024:912;
            int left=site.centerX()-reach,right=site.centerX()+reach,top=site.centerZ()-reach,bottom=site.centerZ()+reach;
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
                Facility found=place(seed,site,nations.get(site.countryId()),key,grade,kind,ordinal,nearby,nearbyCities,nearbyRoads,candidateCache,perimeter);
                if(found==null)omitted.add(new Omission(key,kind,"no_reserved_site"));else{placed.add(found);nearby.add(found);}
            }
        }
        placed.sort(Comparator.comparing(Facility::id));
        return new InfrastructurePlan(seed,cities.fingerprint(),roads.fingerprint(),enrollPowerPilot(placed,developmentAvailable,housingAvailable,rainAvailable),omitted,coasts);
    }
    /** Enroll only an existing, completely reserved civic/retail group. No
     * additional footprints, road claims or retrofit of restored plans. */
    static List<Facility> enrollPowerPilot(List<Facility> placed,boolean developmentAvailable){
        return enrollPowerPilot(placed,developmentAvailable,false,false);
    }
    static List<Facility> enrollPowerPilot(List<Facility> placed,boolean developmentAvailable,boolean housingAvailable,boolean rainAvailable){
        Set<SiteKey> retailSites=new HashSet<>();
        for(var f:placed)if(MunicipalPowerFixtures.consumer(f.kind()))retailSites.add(f.site());
        var source=placed.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT&&retailSites.contains(f.site()))
                .min(Comparator.comparingInt(Facility::countryId).thenComparingInt(Facility::cityId).thenComparing(Facility::id)).orElse(null);
        if(source==null)return List.copyOf(placed);
        var supplier=placed.stream().filter(f->f.site().equals(source.site())&&f.kind()==FacilityKind.WORKSHOP)
                .min(Comparator.comparing(Facility::id)).orElse(null);
        boolean development=developmentAvailable&&supplier!=null&&placed.stream().filter(f->f.site().equals(source.site()))
                .map(Facility::kind).collect(java.util.stream.Collectors.toSet()).containsAll(Set.of(FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT));
        var house=development&&housingAvailable&&placed.stream().anyMatch(f->f.site().equals(source.site())&&f.kind()==FacilityKind.APARTMENT)
                ?placed.stream().filter(f->f.site().equals(source.site())&&f.kind()==FacilityKind.HOUSE&&f.id().endsWith("/0"))
                .min(Comparator.comparing(Facility::id)).orElse(null):null;
        String utilityPolicy=supplier==null?MATERIAL_REPAIR_TEMPLATE_POLICY:house!=null?HOUSING_TEMPLATE_POLICY:development?DEVELOPMENT_TEMPLATE_POLICY:STRUCTURAL_REPAIR_TEMPLATE_POLICY;
        return placed.stream().map(f->{
            String policy=f.site().equals(source.site())&&(MunicipalPowerFixtures.supported(f.kind())||f.equals(house))?utilityPolicy
                    :f.equals(supplier)?(developmentAvailable&&rainAvailable?RAIN_WATER_SUPPLIER_TEMPLATE_POLICY:WATER_SUPPLIER_TEMPLATE_POLICY):null;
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
                                  List<Facility> placed,List<CitySitePlan.Site> cities,List<RoadSegment> roads,Map<String,List<Candidate>> candidateCache,boolean perimeter){
        int width=kind.width(),depth=kind.depth();
        // At most 2,048 deterministic options; large facilities start outside the city core.
        int radius=perimeter?Math.max(kind==FacilityKind.AIRPORT?32:24,Math.ceilDiv(site.radius()+512,16)):kind==FacilityKind.AIRPORT?32:24;
        List<Candidate> candidates=candidateCache.computeIfAbsent(width+":"+depth+":"+radius,ignored->candidates(seed,site,width,depth,radius,perimeter));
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
    private static List<Candidate> candidates(long seed,CitySitePlan.Site site,int width,int depth,int radius,boolean perimeter){
        List<Candidate> candidates=new ArrayList<>();int cx=Math.floorDiv(site.centerX(),16),cz=Math.floorDiv(site.centerZ(),16);
        for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++){
            int x=(cx+dx)*16,z=(cz+dz)*16;
            if(perimeter&&x<=site.maxChunkX()*16+23&&x+width-1>=site.minChunkX()*16-8
                    &&z<=site.maxChunkZ()*16+23&&z+depth-1>=site.minChunkZ()*16-8)continue;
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
        if(kind==FacilityKind.FOOD_DISTRICT)return List.of();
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
            if(nativeStorefrontBase)return NativeStorefrontEndpoint.BASE_POLICY+"\n"+seed+"\n"+geometryFingerprint+"\n"+NativeRoadNavigation.providerFingerprint(nativeBinding)+"\n";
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
