package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Frozen native-generation reservations, append-only paid growth land and
 * bounded completion receipts; unknown saves retain their original bytes. */
public final class InfrastructureSavedData extends SavedData {
    public static final String NAME="huntersgates_infrastructure";
    private volatile InfrastructurePlan plan;
    private final Set<Long> completed;
    private final Set<String> developments=new HashSet<>();
    private final Map<String,Integer> growthSearch=new TreeMap<>();
    private final CompoundTag preserved;
    private final boolean unreadable;
    private final UUID nativeCommissioner;
    private boolean nativeCommitted;
    private InfrastructureSavedData(InfrastructurePlan plan,Set<Long> completed,CompoundTag preserved,boolean unreadable){this(plan,completed,preserved,unreadable,null,false);}
    private InfrastructureSavedData(InfrastructurePlan plan,Set<Long> completed,CompoundTag preserved,boolean unreadable,UUID commissioner,boolean committed){
        this.plan=plan;this.completed=new HashSet<>(completed);this.preserved=preserved;this.unreadable=unreadable;this.nativeCommissioner=commissioner;this.nativeCommitted=committed;
    }
    public static InfrastructureSavedData prepareNative(InfrastructurePlan plan,UUID commissioner){
        if(plan==null||!plan.nativePlan()||plan.nativeRoot()!=plan||commissioner==null)throw new IllegalArgumentException("Native commissioning requires its exact authorized root manifest");
        var value=new InfrastructureSavedData(plan,Set.of(),null,false,commissioner,false);value.setDirty();return value;
    }
    public Optional<UUID> nativeCommissioner(){return Optional.ofNullable(nativeCommissioner);}
    public boolean nativeCommitted(){return healthy()&&plan.nativePlan()&&nativeCommitted;}
    public void commitNative(){if(!healthy()||!plan.nativePlan()||nativeCommissioner==null)throw new IllegalStateException("No authorized native manifest");if(!nativeCommitted){nativeCommitted=true;setDirty();}}
    public static InfrastructureSavedData create(InfrastructurePlan plan){if(plan!=null&&plan.nativePlan())throw new IllegalArgumentException("Native plans require explicit commissioning");var value=new InfrastructureSavedData(Objects.requireNonNull(plan),Set.of(),null,false);value.setDirty();return value;}
    public static InfrastructureSavedData unreadableFile(){return new InfrastructureSavedData(null,Set.of(),null,true);}
    public boolean healthy(){return plan!=null&&preserved==null&&!unreadable;}
    public InfrastructurePlan plan(){if(!healthy())throw new IllegalStateException("Infrastructure is preserved but unavailable");return plan;}
    public boolean complete(int x,int z){return healthy()&&completed.contains(InfrastructurePlan.chunkKey(x,z));}
    public int completedChunks(){return completed.size();}
    public void markComplete(int x,int z){if(!healthy()||plan.nativePlan()||!plan.generationPlan().reservesChunk(x,z))throw new IllegalArgumentException("Completion outside saved generation reservations");if(completed.add(InfrastructurePlan.chunkKey(x,z)))setDirty();}
    /** Only InfrastructureServer's loaded native preflight may call this in
     * production. A reservation grants no completion, materials or property. */
    public void reserveGrowth(InfrastructurePlan.GrowthReservation reservation){
        if(!healthy()||plan.nativePlan())throw new IllegalStateException("Infrastructure is unavailable for growth");
        var next=plan.withGrowthReservation(reservation);plan=next;setDirty();
    }
    public int growthSearchCursor(SiteKey site,FacilityKind kind){return growthSearch.getOrDefault(searchKey(site,kind),0);}
    public void growthSearchCursor(SiteKey site,FacilityKind kind,int cursor){
        if(!healthy()||cursor<0||cursor>=InfrastructureGrowthPlanner.MAX_ANCHORS*InfrastructurePlan.MAX_CANDIDATES
                ||plan.repairSupplier(site).filter(InfrastructurePlan.Facility::municipalConstructionWorkshop).isEmpty())
            throw new IllegalArgumentException("Invalid growth search");
        String key=searchKey(site,kind);Integer previous=growthSearch.put(key,cursor);if(!Objects.equals(previous,cursor))setDirty();
    }
    private static String searchKey(SiteKey site,FacilityKind kind){
        if(kind!=FacilityKind.SHOP&&kind!=FacilityKind.HOUSE)throw new IllegalArgumentException("Invalid growth kind");
        return site.countryId()+"/"+site.cityId()+"/"+kind.name();
    }
    public boolean ready(String id){
        if(!landReady(id))return false;
        var facility=plan.facility(id).orElseThrow();
        return !facility.municipalDevelopmentLot()||developments.contains(id);
    }
    /** Ground/forecourt completion is construction access, never retail readiness. */
    public boolean landReady(String id){
        if(!healthy())return false;var f=plan.facility(id).orElse(null);if(f==null)return false;if(plan.nativePlan())return nativeCommitted;var b=f.footprint();
        // The runtime lot has no generated foundation. Its clear loaded land
        // is rechecked for each paid write; old chunk receipts cannot finish it.
        if(f.municipalExpansionLot())return plan.growthReservation(id).isPresent();
        for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)if(!complete(x,z))return false;return true;
    }
    public void markDevelopmentComplete(String id){
        if(!landReady(id)||!plan.facility(id).orElseThrow().municipalDevelopmentLot())
            throw new IllegalArgumentException("Development is outside its completed reservation");
        if(developments.add(id))setDirty();
    }
    public static InfrastructureSavedData load(CompoundTag tag,HolderLookup.Provider provider){
        try{
            int schema=integer(tag,"schema");
            if(schema==3||schema==4)return loadNative(tag);
            if(schema==1)exact(tag,"schema","seed","geometry","roads","fingerprint","facilities","omissions","coasts","completed");
            else if(schema==2){
                var keys=new HashSet<>(tag.getAllKeys());keys.remove("developments");keys.remove("growth");keys.remove("growth_fingerprint");keys.remove("growth_search");
                if(!keys.equals(Set.of("schema","seed","geometry","roads","fingerprint","facilities","omissions","coasts","islands","completed")))throw new IllegalArgumentException("Unknown infrastructure fields");
                if(tag.contains("growth")!=tag.contains("growth_fingerprint"))throw new IllegalArgumentException("Incomplete growth manifest");
            }
            else throw new IllegalArgumentException("Unknown infrastructure schema");
            long seed=longValue(tag,"seed");String geometry=string(tag,"geometry",64),road=string(tag,"roads",64),hash=string(tag,"fingerprint",64);
            List<InfrastructurePlan.Facility> facilities=new ArrayList<>();
            for(Tag entry:list(tag,"facilities",InfrastructurePlan.MAX_FACILITIES)){
                facilities.add(readFacility((CompoundTag)entry));
            }
            List<InfrastructurePlan.Omission> omissions=new ArrayList<>();
            for(Tag entry:list(tag,"omissions",InfrastructurePlan.MAX_FACILITIES)){
                CompoundTag o=(CompoundTag)entry;exact(o,"country","city","kind","reason");
                omissions.add(new InfrastructurePlan.Omission(new SiteKey(integer(o,"country"),integer(o,"city")),FacilityKind.valueOf(string(o,"kind",32)),string(o,"reason",32)));
            }
            List<CoastalSurvey.Site> coasts=new ArrayList<>();for(Tag entry:list(tag,"coasts",288)){
                CompoundTag c=(CompoundTag)entry;exact(c,"country","city","min_x","min_z","max_x","max_z","water_y","samples");
                List<com.huntersandgates.worldgen.CityTerrainSurvey.Sample> samples=new ArrayList<>();for(Tag value:list(c,"samples",9)){
                    CompoundTag s=(CompoundTag)value;exact(s,"x","z","floor","surface");samples.add(new com.huntersandgates.worldgen.CityTerrainSurvey.Sample(integer(s,"x"),integer(s,"z"),integer(s,"floor"),integer(s,"surface")));
                }
                coasts.add(new CoastalSurvey.Site(new SiteKey(integer(c,"country"),integer(c,"city")),new InfrastructurePlan.Footprint(integer(c,"min_x"),integer(c,"min_z"),integer(c,"max_x"),integer(c,"max_z")),integer(c,"water_y"),samples));
            }
            List<IslandSurvey.Site> islands=new ArrayList<>();if(schema==2)for(Tag entry:list(tag,"islands",IslandSurvey.MAX_SITES)){
                CompoundTag c=(CompoundTag)entry;exact(c,"country","city","min_x","min_z","max_x","max_z","water_y","samples");
                List<com.huntersandgates.worldgen.CityTerrainSurvey.Sample> samples=new ArrayList<>();for(Tag value:list(c,"samples",9)){
                    CompoundTag s=(CompoundTag)value;exact(s,"x","z","floor","surface");samples.add(new com.huntersandgates.worldgen.CityTerrainSurvey.Sample(integer(s,"x"),integer(s,"z"),integer(s,"floor"),integer(s,"surface")));
                }
                islands.add(new IslandSurvey.Site(new SiteKey(integer(c,"country"),integer(c,"city")),new InfrastructurePlan.Footprint(integer(c,"min_x"),integer(c,"min_z"),integer(c,"max_x"),integer(c,"max_z")),integer(c,"water_y"),samples));
            }
            InfrastructurePlan plan=InfrastructurePlan.restore(seed,geometry,road,facilities,omissions,coasts,islands,hash);
            if(tag.contains("growth")){
                var additions=new ArrayList<InfrastructurePlan.GrowthReservation>();
                for(Tag entry:list(tag,"growth",InfrastructurePlan.MAX_GROWTH_LOTS)){
                    var row=(CompoundTag)entry;exact(row,"facility","supplier","anchor","frontage_x","frontage_y","frontage_z","road","fingerprint");
                    if(!row.contains("facility",Tag.TAG_COMPOUND))throw new IllegalArgumentException("Invalid growth facility");
                    var reservation=new InfrastructurePlan.GrowthReservation(readFacility(row.getCompound("facility")),string(row,"supplier",96),string(row,"anchor",96),
                            new net.minecraft.core.BlockPos(integer(row,"frontage_x"),integer(row,"frontage_y"),integer(row,"frontage_z")),string(row,"road",64));
                    if(!reservation.fingerprint().equals(string(row,"fingerprint",64)))throw new IllegalArgumentException("Changed growth reservation");
                    additions.add(reservation);
                }
                if(additions.isEmpty())throw new IllegalArgumentException("Empty growth manifest");
                plan=plan.withGrowthReservations(additions);
                if(!plan.growthFingerprint().equals(string(tag,"growth_fingerprint",64)))throw new IllegalArgumentException("Changed growth manifest");
            }
            if(!tag.contains("completed",Tag.TAG_LONG_ARRAY))throw new IllegalArgumentException("Invalid completion array");
            long[] receipts=tag.getLongArray("completed");long maximum=facilities.stream().mapToLong(f->f.footprint().chunks()).sum();
            if(receipts.length>maximum)throw new IllegalArgumentException("Too many completion receipts");
            Set<Long> completed=new HashSet<>();for(long key:receipts)if(!plan.generationPlan().reservesChunk((int)key,(int)(key>>32))||!completed.add(key))throw new IllegalArgumentException("Invalid completion receipt");
            var saved=new InfrastructureSavedData(plan,completed,null,false);
            if(tag.contains("growth_search"))for(Tag value:list(tag,"growth_search",InfrastructurePlan.MAX_MUNICIPAL_SITES*2)){
                var row=(CompoundTag)value;exact(row,"country","city","kind","cursor");
                var site=new SiteKey(integer(row,"country"),integer(row,"city"));var kind=FacilityKind.valueOf(string(row,"kind",16));
                String key=searchKey(site,kind);if(saved.growthSearch.containsKey(key))throw new IllegalArgumentException("Duplicate growth search");
                saved.growthSearchCursor(site,kind,integer(row,"cursor"));
            }
            if(tag.contains("developments")){
                for(Tag value:list(tag,"developments",(int)plan.facilities().stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).count())){
                    var row=(CompoundTag)value;exact(row,"facility");String id=string(row,"facility",96);
                    if(!saved.landReady(id)||!plan.facility(id).orElseThrow().municipalDevelopmentLot()||!saved.developments.add(id))
                        throw new IllegalArgumentException("Invalid development completion");
                }
            }
            return saved;
        }catch(IllegalArgumentException|IllegalStateException malformed){return new InfrastructureSavedData(null,Set.of(),tag.copy(),false);}
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        if(unreadable)throw new IllegalStateException("Unreadable infrastructure file cannot be overwritten");
        if(preserved!=null)return preserved.copy();
        if(plan.nativePlan())return saveNative(tag);
        tag.putInt("schema",2);tag.putLong("seed",plan.seed());tag.putString("geometry",plan.geometryFingerprint());tag.putString("roads",plan.roadFingerprint());tag.putString("fingerprint",plan.fingerprint());
        ListTag facilities=new ListTag();for(var f:plan.generationPlan().facilities())facilities.add(writeFacility(f));tag.put("facilities",facilities);
        if(!plan.growthReservations().isEmpty()){
            var growth=new ListTag();for(var reservation:plan.growthReservations()){
                var row=new CompoundTag();row.put("facility",writeFacility(reservation.facility()));row.putString("supplier",reservation.supplier());row.putString("anchor",reservation.anchor());
                row.putInt("frontage_x",reservation.frontage().getX());row.putInt("frontage_y",reservation.frontage().getY());row.putInt("frontage_z",reservation.frontage().getZ());
                row.putString("road",reservation.roadFingerprint());row.putString("fingerprint",reservation.fingerprint());growth.add(row);
            }tag.put("growth",growth);tag.putString("growth_fingerprint",plan.growthFingerprint());
        }
        if(!growthSearch.isEmpty()){
            var rows=new ListTag();growthSearch.forEach((key,cursor)->{var parts=key.split("/");var row=new CompoundTag();
                row.putInt("country",Integer.parseInt(parts[0]));row.putInt("city",Integer.parseInt(parts[1]));row.putString("kind",parts[2]);row.putInt("cursor",cursor);rows.add(row);
            });tag.put("growth_search",rows);
        }
        ListTag omissions=new ListTag();for(var o:plan.omissions()){CompoundTag value=new CompoundTag();value.putInt("country",o.site().countryId());value.putInt("city",o.site().cityId());value.putString("kind",o.kind().name());value.putString("reason",o.reason());omissions.add(value);}tag.put("omissions",omissions);
        ListTag coasts=new ListTag();for(var coast:plan.coasts()){
            CompoundTag c=new CompoundTag();c.putInt("country",coast.city().countryId());c.putInt("city",coast.city().cityId());c.putInt("min_x",coast.footprint().minX());c.putInt("min_z",coast.footprint().minZ());c.putInt("max_x",coast.footprint().maxX());c.putInt("max_z",coast.footprint().maxZ());c.putInt("water_y",coast.waterY());
            ListTag samples=new ListTag();for(var sample:coast.samples()){CompoundTag s=new CompoundTag();s.putInt("x",sample.x());s.putInt("z",sample.z());s.putInt("floor",sample.oceanFloorHeight());s.putInt("surface",sample.surfaceHeight());samples.add(s);}c.put("samples",samples);coasts.add(c);
        }tag.put("coasts",coasts);
        ListTag islands=new ListTag();for(var island:plan.islands()){
            CompoundTag c=new CompoundTag();c.putInt("country",island.city().countryId());c.putInt("city",island.city().cityId());c.putInt("min_x",island.footprint().minX());c.putInt("min_z",island.footprint().minZ());c.putInt("max_x",island.footprint().maxX());c.putInt("max_z",island.footprint().maxZ());c.putInt("water_y",island.waterY());
            ListTag samples=new ListTag();for(var sample:island.samples()){CompoundTag s=new CompoundTag();s.putInt("x",sample.x());s.putInt("z",sample.z());s.putInt("floor",sample.oceanFloorHeight());s.putInt("surface",sample.surfaceHeight());samples.add(s);}c.put("samples",samples);islands.add(c);
        }tag.put("islands",islands);
        tag.putLongArray("completed",completed.stream().mapToLong(Long::longValue).sorted().toArray());
        if(!developments.isEmpty()){ListTag rows=new ListTag();for(String id:developments){var row=new CompoundTag();row.putString("facility",id);rows.add(row);}tag.put("developments",rows);}
        return tag;
    }
    private static InfrastructurePlan.Facility readFacility(CompoundTag f){
        exact(f,"id","country","city","kind","min_x","min_z","max_x","max_z","y","facing","template","rooms");
        List<InfrastructurePlan.Room> rooms=new ArrayList<>();
        for(Tag roomTag:list(f,"rooms",32)){
            CompoundTag r=(CompoundTag)roomTag;exact(r,"kind","min_x","min_y","min_z","max_x","max_y","max_z");
            rooms.add(new InfrastructurePlan.Room(string(r,"kind",48),integer(r,"min_x"),integer(r,"min_y"),integer(r,"min_z"),integer(r,"max_x"),integer(r,"max_y"),integer(r,"max_z")));
        }
        return new InfrastructurePlan.Facility(string(f,"id",96),new SiteKey(integer(f,"country"),integer(f,"city")),
                FacilityKind.valueOf(string(f,"kind",32)),new InfrastructurePlan.Footprint(integer(f,"min_x"),integer(f,"min_z"),integer(f,"max_x"),integer(f,"max_z")),
                integer(f,"y"),Direction.valueOf(string(f,"facing",8)),string(f,"template",48),rooms);
    }
    private static CompoundTag writeFacility(InfrastructurePlan.Facility f){
        CompoundTag value=new CompoundTag();value.putString("id",f.id());value.putInt("country",f.countryId());value.putInt("city",f.cityId());value.putString("kind",f.kind().name());
        value.putInt("min_x",f.footprint().minX());value.putInt("min_z",f.footprint().minZ());value.putInt("max_x",f.footprint().maxX());value.putInt("max_z",f.footprint().maxZ());value.putInt("y",f.groundY());value.putString("facing",f.facing().name());value.putString("template",f.templateId());
        ListTag rooms=new ListTag();for(var r:f.rooms()){
            CompoundTag room=new CompoundTag();room.putString("kind",r.kind());room.putInt("min_x",r.minX());room.putInt("min_y",r.minY());room.putInt("min_z",r.minZ());room.putInt("max_x",r.maxX());room.putInt("max_y",r.maxY());room.putInt("max_z",r.maxZ());rooms.add(room);
        }value.put("rooms",rooms);return value;
    }
    private static InfrastructureSavedData loadNative(CompoundTag tag){
        exact(tag,"schema","source","seed","geometry","fingerprint","binding","commissioner","committed","endpoints");
        boolean base=integer(tag,"schema")==4;
        if(!(base?NativeStorefrontEndpoint.BASE_POLICY:NativeParkingEndpoint.POLICY).equals(string(tag,"source",48))||!tag.contains("binding",Tag.TAG_COMPOUND)
                ||!tag.contains("committed",Tag.TAG_BYTE)||(tag.getByte("committed")!=0&&tag.getByte("committed")!=1))
            throw new IllegalArgumentException("Invalid native commissioning envelope");
        String actor=string(tag,"commissioner",36);UUID commissioner=UUID.fromString(actor);
        if(!commissioner.toString().equals(actor))throw new IllegalArgumentException("Invalid native commissioner");
        var endpoints=new ArrayList<NativeParkingEndpoint>();
        for(var value:list(tag,"endpoints",NativeParkingEndpoint.MAX_ENDPOINTS)){
            var e=(CompoundTag)value;exact(e,"provider","lot","district","chunk_x","chunk_z","hint","country","city","connector","berth");
            endpoints.add(new NativeParkingEndpoint(string(e,"provider",64),string(e,"lot",256),string(e,"district",128),
                    integer(e,"chunk_x"),integer(e,"chunk_z"),integer(e,"hint"),new SiteKey(integer(e,"country"),integer(e,"city")),
                    columns(e,"connector",NativeParkingEndpoint.MAX_CONNECTOR),columns(e,"berth",49)));
        }
        var binding=com.huntersandgates.worldgen.provider.CityProviderBinding.load(tag.getCompound("binding"));
        if(base&&!endpoints.isEmpty())throw new IllegalArgumentException("A storefront-only root cannot introduce parking");
        var plan=base?InfrastructurePlan.nativeStorefrontBase(longValue(tag,"seed"),string(tag,"geometry",64),binding)
                :InfrastructurePlan.restoreNative(longValue(tag,"seed"),string(tag,"geometry",64),binding,endpoints,string(tag,"fingerprint",64));
        if(!plan.fingerprint().equals(string(tag,"fingerprint",64)))throw new IllegalArgumentException("Native root identity changed");
        return new InfrastructureSavedData(plan,Set.of(),null,false,commissioner,tag.getBoolean("committed"));
    }
    private static List<NativeParkingEndpoint.Column> columns(CompoundTag tag,String key,int maximum){
        var result=new ArrayList<NativeParkingEndpoint.Column>();
        for(var value:list(tag,key,maximum)){
            var c=(CompoundTag)value;exact(c,"x","z","surface16","physical");
            result.add(new NativeParkingEndpoint.Column(integer(c,"x"),integer(c,"z"),integer(c,"surface16"),string(c,"physical",64)));
        }return List.copyOf(result);
    }
    private CompoundTag saveNative(CompoundTag tag){
        if(plan.nativeRoot()!=plan)throw new IllegalStateException("A storefront catalogue view cannot replace its frozen root checkpoint");
        tag.putInt("schema",plan.nativeStorefrontBase()?4:3);tag.putString("source",plan.nativeStorefrontBase()?NativeStorefrontEndpoint.BASE_POLICY:NativeParkingEndpoint.POLICY);tag.putLong("seed",plan.seed());
        tag.putString("geometry",plan.geometryFingerprint());tag.putString("fingerprint",plan.fingerprint());
        tag.put("binding",plan.nativeBinding().orElseThrow().save());tag.putString("commissioner",nativeCommissioner.toString());tag.putBoolean("committed",nativeCommitted);
        var endpoints=new ListTag();for(var facility:plan.facilities()){
            var e=facility.nativeEndpoint();var v=new CompoundTag();v.putString("provider",e.providerFingerprint());v.putString("lot",e.lotId());v.putString("district",e.district());
            v.putInt("chunk_x",e.chunkX());v.putInt("chunk_z",e.chunkZ());v.putInt("hint",e.streetHint());v.putInt("country",e.site().countryId());v.putInt("city",e.site().cityId());
            v.put("connector",columns(e.connector()));v.put("berth",columns(e.berthFootprint()));endpoints.add(v);
        }tag.put("endpoints",endpoints);return tag;
    }
    private static ListTag columns(List<NativeParkingEndpoint.Column> columns){
        var result=new ListTag();for(var c:columns){var v=new CompoundTag();v.putInt("x",c.x());v.putInt("z",c.z());v.putInt("surface16",c.surface16());v.putString("physical",c.physicalFingerprint());result.add(v);}return result;
    }
    static void exact(CompoundTag tag,String...keys){if(!tag.getAllKeys().equals(Set.of(keys)))throw new IllegalArgumentException("Unknown infrastructure fields");}
    static int integer(CompoundTag t,String k){if(!t.contains(k,Tag.TAG_INT))throw new IllegalArgumentException("Invalid "+k);return t.getInt(k);}
    static long longValue(CompoundTag t,String k){if(!t.contains(k,Tag.TAG_LONG))throw new IllegalArgumentException("Invalid "+k);return t.getLong(k);}
    static String string(CompoundTag t,String k,int max){if(!t.contains(k,Tag.TAG_STRING))throw new IllegalArgumentException("Invalid "+k);String value=t.getString(k);if(value.isEmpty()||value.length()>max)throw new IllegalArgumentException("Invalid "+k);return value;}
    static ListTag list(CompoundTag t,String k,int max){if(!t.contains(k,Tag.TAG_LIST))throw new IllegalArgumentException("Invalid "+k);var list=(ListTag)t.get(k);if(list==null||list.size()>max||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Invalid "+k);return list;}
}
