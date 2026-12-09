package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Frozen reservations and bounded completion receipts; unknown saves retain their original bytes. */
public final class InfrastructureSavedData extends SavedData {
    public static final String NAME="huntersgates_infrastructure";
    private final InfrastructurePlan plan;
    private final Set<Long> completed;
    private final CompoundTag preserved;
    private final boolean unreadable;
    private final boolean fullWaterFootprints;
    private InfrastructureSavedData(InfrastructurePlan plan,Set<Long> completed,CompoundTag preserved,boolean unreadable,boolean fullWaterFootprints){this.plan=plan;this.completed=new HashSet<>(completed);this.preserved=preserved;this.unreadable=unreadable;this.fullWaterFootprints=fullWaterFootprints;}
    public static InfrastructureSavedData create(InfrastructurePlan plan){return create(plan,false);}
    public static InfrastructureSavedData create(InfrastructurePlan plan,boolean fullWaterFootprints){
        Objects.requireNonNull(plan);
        if(fullWaterFootprints&&(plan.coasts().stream().anyMatch(s->s.fullWater()==null)||plan.islands().stream().anyMatch(s->s.fullWater()==null)))
            throw new IllegalArgumentException("Complete native water evidence is required for every admitted reservation");
        if(!fullWaterFootprints&&(plan.coasts().stream().anyMatch(s->s.fullWater()!=null)||plan.islands().stream().anyMatch(s->s.fullWater()!=null)))
            throw new IllegalArgumentException("Legacy infrastructure cannot carry an unrecorded full-water policy");
        var value=new InfrastructureSavedData(plan,Set.of(),null,false,fullWaterFootprints);value.setDirty();return value;
    }
    public boolean fullWaterFootprints(){return healthy()&&fullWaterFootprints;}
    public static InfrastructureSavedData unreadableFile(){return new InfrastructureSavedData(null,Set.of(),null,true,false);}
    public boolean healthy(){return plan!=null&&preserved==null&&!unreadable;}
    public InfrastructurePlan plan(){if(!healthy())throw new IllegalStateException("Infrastructure is preserved but unavailable");return plan;}
    public boolean complete(int x,int z){return healthy()&&completed.contains(InfrastructurePlan.chunkKey(x,z));}
    public int completedChunks(){return completed.size();}
    public void markComplete(int x,int z){if(!healthy()||!plan.reservesChunk(x,z))throw new IllegalArgumentException("Completion outside saved reservations");if(completed.add(InfrastructurePlan.chunkKey(x,z)))setDirty();}
    public boolean ready(String id){
        if(!healthy())return false;var f=plan.facility(id).orElse(null);if(f==null)return false;var b=f.footprint();
        for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)if(!complete(x,z))return false;return true;
    }
    public static InfrastructureSavedData load(CompoundTag tag,HolderLookup.Provider provider){
        try{
            int schema=integer(tag,"schema");
            if(schema==1)exact(tag,"schema","seed","geometry","roads","fingerprint","facilities","omissions","coasts","completed");
            else if(schema==2)exact(tag,"schema","seed","geometry","roads","fingerprint","facilities","omissions","coasts","islands","completed");
            else if(schema==3){
                exact(tag,"schema","seed","geometry","roads","fingerprint","facilities","omissions","coasts","islands","completed","water_policy");
                if(!FullWaterFootprint.POLICY.equals(string(tag,"water_policy",64)))throw new IllegalArgumentException("Unknown complete native water policy");
            }else throw new IllegalArgumentException("Unknown infrastructure schema");
            long seed=longValue(tag,"seed");String geometry=string(tag,"geometry",64),road=string(tag,"roads",64),hash=string(tag,"fingerprint",64);
            List<InfrastructurePlan.Facility> facilities=new ArrayList<>();
            for(Tag entry:list(tag,"facilities",InfrastructurePlan.MAX_FACILITIES)){
                CompoundTag f=(CompoundTag)entry;exact(f,"id","country","city","kind","min_x","min_z","max_x","max_z","y","facing","template","rooms");
                List<InfrastructurePlan.Room> rooms=new ArrayList<>();
                for(Tag roomTag:list(f,"rooms",32)){
                    CompoundTag r=(CompoundTag)roomTag;exact(r,"kind","min_x","min_y","min_z","max_x","max_y","max_z");
                    rooms.add(new InfrastructurePlan.Room(string(r,"kind",48),integer(r,"min_x"),integer(r,"min_y"),integer(r,"min_z"),integer(r,"max_x"),integer(r,"max_y"),integer(r,"max_z")));
                }
                facilities.add(new InfrastructurePlan.Facility(string(f,"id",96),new SiteKey(integer(f,"country"),integer(f,"city")),
                        FacilityKind.valueOf(string(f,"kind",32)),new InfrastructurePlan.Footprint(integer(f,"min_x"),integer(f,"min_z"),integer(f,"max_x"),integer(f,"max_z")),
                        integer(f,"y"),Direction.valueOf(string(f,"facing",8)),string(f,"template",48),rooms));
            }
            List<InfrastructurePlan.Omission> omissions=new ArrayList<>();
            for(Tag entry:list(tag,"omissions",InfrastructurePlan.MAX_FACILITIES)){
                CompoundTag o=(CompoundTag)entry;exact(o,"country","city","kind","reason");
                omissions.add(new InfrastructurePlan.Omission(new SiteKey(integer(o,"country"),integer(o,"city")),FacilityKind.valueOf(string(o,"kind",32)),string(o,"reason",32)));
            }
            List<CoastalSurvey.Site> coasts=new ArrayList<>();for(Tag entry:list(tag,"coasts",288)){
                CompoundTag c=(CompoundTag)entry;if(schema==3)exact(c,"country","city","min_x","min_z","max_x","max_z","water_y","samples","full_water");else exact(c,"country","city","min_x","min_z","max_x","max_z","water_y","samples");
                List<com.huntersandgates.worldgen.CityTerrainSurvey.Sample> samples=new ArrayList<>();for(Tag value:list(c,"samples",9)){
                    CompoundTag s=(CompoundTag)value;exact(s,"x","z","floor","surface");samples.add(new com.huntersandgates.worldgen.CityTerrainSurvey.Sample(integer(s,"x"),integer(s,"z"),integer(s,"floor"),integer(s,"surface")));
                }
                coasts.add(new CoastalSurvey.Site(new SiteKey(integer(c,"country"),integer(c,"city")),new InfrastructurePlan.Footprint(integer(c,"min_x"),integer(c,"min_z"),integer(c,"max_x"),integer(c,"max_z")),integer(c,"water_y"),samples,schema==3?readWater(c):null));
            }
            List<IslandSurvey.Site> islands=new ArrayList<>();if(schema>=2)for(Tag entry:list(tag,"islands",IslandSurvey.MAX_SITES)){
                CompoundTag c=(CompoundTag)entry;if(schema==3)exact(c,"country","city","min_x","min_z","max_x","max_z","water_y","samples","full_water");else exact(c,"country","city","min_x","min_z","max_x","max_z","water_y","samples");
                List<com.huntersandgates.worldgen.CityTerrainSurvey.Sample> samples=new ArrayList<>();for(Tag value:list(c,"samples",9)){
                    CompoundTag s=(CompoundTag)value;exact(s,"x","z","floor","surface");samples.add(new com.huntersandgates.worldgen.CityTerrainSurvey.Sample(integer(s,"x"),integer(s,"z"),integer(s,"floor"),integer(s,"surface")));
                }
                islands.add(new IslandSurvey.Site(new SiteKey(integer(c,"country"),integer(c,"city")),new InfrastructurePlan.Footprint(integer(c,"min_x"),integer(c,"min_z"),integer(c,"max_x"),integer(c,"max_z")),integer(c,"water_y"),samples,schema==3?readWater(c):null));
            }
            InfrastructurePlan plan=InfrastructurePlan.restore(seed,geometry,road,facilities,omissions,coasts,islands,hash);
            if(!tag.contains("completed",Tag.TAG_LONG_ARRAY))throw new IllegalArgumentException("Invalid completion array");
            long[] receipts=tag.getLongArray("completed");long maximum=facilities.stream().mapToLong(f->f.footprint().chunks()).sum();
            if(receipts.length>maximum)throw new IllegalArgumentException("Too many completion receipts");
            Set<Long> completed=new HashSet<>();for(long key:receipts)if(!plan.reservesChunk((int)key,(int)(key>>32))||!completed.add(key))throw new IllegalArgumentException("Invalid completion receipt");
            return new InfrastructureSavedData(plan,completed,null,false,schema==3);
        }catch(IllegalArgumentException|IllegalStateException malformed){return new InfrastructureSavedData(null,Set.of(),tag.copy(),false,false);}
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        if(unreadable)throw new IllegalStateException("Unreadable infrastructure file cannot be overwritten");
        if(preserved!=null)return preserved.copy();
        tag.putInt("schema",fullWaterFootprints?3:2);if(fullWaterFootprints)tag.putString("water_policy",FullWaterFootprint.POLICY);tag.putLong("seed",plan.seed());tag.putString("geometry",plan.geometryFingerprint());tag.putString("roads",plan.roadFingerprint());tag.putString("fingerprint",plan.fingerprint());
        ListTag facilities=new ListTag();for(var f:plan.facilities()){
            CompoundTag value=new CompoundTag();value.putString("id",f.id());value.putInt("country",f.countryId());value.putInt("city",f.cityId());value.putString("kind",f.kind().name());
            value.putInt("min_x",f.footprint().minX());value.putInt("min_z",f.footprint().minZ());value.putInt("max_x",f.footprint().maxX());value.putInt("max_z",f.footprint().maxZ());value.putInt("y",f.groundY());value.putString("facing",f.facing().name());value.putString("template",f.templateId());
            ListTag rooms=new ListTag();for(var r:f.rooms()){
                CompoundTag room=new CompoundTag();room.putString("kind",r.kind());room.putInt("min_x",r.minX());room.putInt("min_y",r.minY());room.putInt("min_z",r.minZ());room.putInt("max_x",r.maxX());room.putInt("max_y",r.maxY());room.putInt("max_z",r.maxZ());rooms.add(room);
            }value.put("rooms",rooms);facilities.add(value);
        }tag.put("facilities",facilities);
        ListTag omissions=new ListTag();for(var o:plan.omissions()){CompoundTag value=new CompoundTag();value.putInt("country",o.site().countryId());value.putInt("city",o.site().cityId());value.putString("kind",o.kind().name());value.putString("reason",o.reason());omissions.add(value);}tag.put("omissions",omissions);
        ListTag coasts=new ListTag();for(var coast:plan.coasts()){
            CompoundTag c=new CompoundTag();c.putInt("country",coast.city().countryId());c.putInt("city",coast.city().cityId());c.putInt("min_x",coast.footprint().minX());c.putInt("min_z",coast.footprint().minZ());c.putInt("max_x",coast.footprint().maxX());c.putInt("max_z",coast.footprint().maxZ());c.putInt("water_y",coast.waterY());
            ListTag samples=new ListTag();for(var sample:coast.samples()){CompoundTag s=new CompoundTag();s.putInt("x",sample.x());s.putInt("z",sample.z());s.putInt("floor",sample.oceanFloorHeight());s.putInt("surface",sample.surfaceHeight());samples.add(s);}c.put("samples",samples);if(fullWaterFootprints)c.put("full_water",writeWater(coast.fullWater()));coasts.add(c);
        }tag.put("coasts",coasts);
        ListTag islands=new ListTag();for(var island:plan.islands()){
            CompoundTag c=new CompoundTag();c.putInt("country",island.city().countryId());c.putInt("city",island.city().cityId());c.putInt("min_x",island.footprint().minX());c.putInt("min_z",island.footprint().minZ());c.putInt("max_x",island.footprint().maxX());c.putInt("max_z",island.footprint().maxZ());c.putInt("water_y",island.waterY());
            ListTag samples=new ListTag();for(var sample:island.samples()){CompoundTag s=new CompoundTag();s.putInt("x",sample.x());s.putInt("z",sample.z());s.putInt("floor",sample.oceanFloorHeight());s.putInt("surface",sample.surfaceHeight());samples.add(s);}c.put("samples",samples);if(fullWaterFootprints)c.put("full_water",writeWater(island.fullWater()));islands.add(c);
        }tag.put("islands",islands);
        tag.putLongArray("completed",completed.stream().mapToLong(Long::longValue).sorted().toArray());return tag;
    }
    private static FullWaterFootprint.Proof readWater(CompoundTag owner){
        if(!owner.contains("full_water",Tag.TAG_COMPOUND))throw new IllegalArgumentException("Missing complete native water evidence");
        CompoundTag value=owner.getCompound("full_water");exact(value,"policy","width","depth","water_y","minimum_depth","clearance","columns","sha256");
        return new FullWaterFootprint.Proof(string(value,"policy",64),integer(value,"width"),integer(value,"depth"),integer(value,"water_y"),
                integer(value,"minimum_depth"),integer(value,"clearance"),integer(value,"columns"),string(value,"sha256",64));
    }
    private static CompoundTag writeWater(FullWaterFootprint.Proof proof){
        Objects.requireNonNull(proof,"Original complete water evidence is missing");CompoundTag value=new CompoundTag();
        value.putString("policy",proof.policy());value.putInt("width",proof.width());value.putInt("depth",proof.depth());value.putInt("water_y",proof.waterY());
        value.putInt("minimum_depth",proof.minimumWaterDepth());value.putInt("clearance",proof.clearance());value.putInt("columns",proof.columns());value.putString("sha256",proof.sha256());return value;
    }
    static void exact(CompoundTag tag,String...keys){if(!tag.getAllKeys().equals(Set.of(keys)))throw new IllegalArgumentException("Unknown infrastructure fields");}
    static int integer(CompoundTag t,String k){if(!t.contains(k,Tag.TAG_INT))throw new IllegalArgumentException("Invalid "+k);return t.getInt(k);}
    static long longValue(CompoundTag t,String k){if(!t.contains(k,Tag.TAG_LONG))throw new IllegalArgumentException("Invalid "+k);return t.getLong(k);}
    static String string(CompoundTag t,String k,int max){if(!t.contains(k,Tag.TAG_STRING))throw new IllegalArgumentException("Invalid "+k);String value=t.getString(k);if(value.isEmpty()||value.length()>max)throw new IllegalArgumentException("Invalid "+k);return value;}
    static ListTag list(CompoundTag t,String k,int max){if(!t.contains(k,Tag.TAG_LIST))throw new IllegalArgumentException("Invalid "+k);var list=(ListTag)t.get(k);if(list==null||list.size()>max||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Invalid "+k);return list;}
}
