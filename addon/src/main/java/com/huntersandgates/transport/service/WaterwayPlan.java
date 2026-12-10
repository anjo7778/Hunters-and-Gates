package com.huntersandgates.transport.service;

import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.country.CountryServer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.core.data.TransportMode;
import org.mtr.core.serializer.JsonReader;
import org.mtr.core.tool.Angle;
import org.mtr.core.tool.Utilities;

/** Frozen native water-column proof. The survey never requests, loads or mutates a chunk. */
public final class WaterwayPlan {
    public static final String POLICY="native_water_corridor_v4_native_docks";
    public static final int PLATFORM_HALF_LENGTH=8, PIER_HALF_WIDTH=2, PIER_LENGTH=6;
    public static final int MAX_COLUMNS=32768, MAX_LINKS=576, MAX_SPAN=8192, MAX_CANDIDATES=256;
    public record Probe(int x,int z,int waterY,boolean navigable){
        public Probe {if(Math.abs((long)x)>29_999_984||Math.abs((long)z)>29_999_984||waterY<63||waterY>128)throw new IllegalArgumentException("Invalid water proof coordinate");}
    }
    public record Connection(String from,String to,long distance,List<Rail> rails){
        public Connection {rails=List.copyOf(rails);if(from.equals(to)||from.length()>128||to.length()>128||distance<1||distance>MAX_SPAN*3L||rails.isEmpty()||rails.size()>8)throw new IllegalArgumentException("Invalid frozen water connection");}
    }
    public record Dock(InfrastructurePlan.Facility facility,Position sidingStart,Position sidingEnd,Position platformStart,Position platformEnd,Angle forward){
        public List<Rail> rails(){return List.of(MtrNativeAdapter.straight(sidingStart,sidingEnd,TransportMode.BOAT,false,true),MtrNativeAdapter.straight(sidingEnd,platformStart,TransportMode.BOAT,false,false),MtrNativeAdapter.straight(platformStart,platformEnd,TransportMode.BOAT,true,false));}
        public BlockPos boarding(){var outward=facility.facing().getOpposite();return new BlockPos((int)((platformStart.getX()+platformEnd.getX())/2)-outward.getStepX()*3,(int)platformStart.getY()+1,(int)((platformStart.getZ()+platformEnd.getZ())/2)-outward.getStepZ()*3);}
    }
    @FunctionalInterface public interface Sampler {boolean navigable(int x,int z,int waterY);}
    private final String facilities,fingerprint;
    private final List<Connection> connections;
    private final List<String> exclusions;
    private final List<Probe> probes;
    private WaterwayPlan(String facilities,List<Connection> connections,List<String> exclusions,List<Probe> probes){
        if(!facilities.matches("[0-9a-f]{64}")||connections.size()>MAX_LINKS||exclusions.size()>2048||probes.size()>MAX_COLUMNS)throw new IllegalArgumentException("Invalid water survey envelope");
        this.facilities=facilities;this.connections=List.copyOf(connections);this.exclusions=List.copyOf(exclusions);this.probes=List.copyOf(probes);
        Set<String> links=new HashSet<>();
        for(var c:connections){if(!links.add(c.from+">"+c.to))throw new IllegalArgumentException("Duplicate water route");for(var rail:c.rails)if(!rail.isValid()||rail.getTransportMode()!=TransportMode.BOAT||rail.isPlatform()||rail.isSiding()||rail.railMath.getLength()>MAX_SPAN)throw new IllegalArgumentException("Unreviewed frozen boat curve");}
        Set<Long> coordinates=new HashSet<>();for(var p:probes)if(!coordinates.add(BlockPos.asLong(p.x,p.waterY,p.z)))throw new IllegalArgumentException("Duplicate native water column");
        StringBuilder canonical=new StringBuilder(POLICY).append(facilities).append(exclusions).append(probes);
        for(var c:connections){canonical.append(c.from).append(c.to).append(c.distance);c.rails.forEach(r->canonical.append(Utilities.getJsonObjectFromData(r)));}
        try{fingerprint=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));}catch(Exception impossible){throw new AssertionError(impossible);}
    }
    public String fingerprint(){return fingerprint;}
    public List<Connection> connections(){return connections;}
    public List<String> exclusions(){return exclusions;}
    public List<Probe> probes(){return probes;}
    public static WaterwayPlan empty(InfrastructurePlan facilities){return new WaterwayPlan(facilities.fingerprint(),List.of(),List.of(),List.of());}
    public static Dock dock(InfrastructurePlan.Facility f){
        if(!ferryFacility(f))throw new IllegalArgumentException("A boat dock requires a real admitted harbor or surveyed island estate");
        var b=f.footprint();Direction outward=f.facing().getOpposite();int x=(b.minX()+b.maxX()+1)/2,z=(b.minZ()+b.maxZ()+1)/2;
        switch(outward){case NORTH->z=b.minZ()-8;case SOUTH->z=b.maxZ()+9;case WEST->x=b.minX()-8;case EAST->x=b.maxX()+9;default->throw new IllegalArgumentException("Horizontal harbor required");}
        Direction tangent=outward.getAxis()==Direction.Axis.Z?Direction.EAST:Direction.SOUTH;
        Position center=new Position(x,waterLevel(f),z),a=center.offset(-tangent.getStepX()*(long)PLATFORM_HALF_LENGTH,0,-tangent.getStepZ()*(long)PLATFORM_HALF_LENGTH),end=center.offset(tangent.getStepX()*(long)PLATFORM_HALF_LENGTH,0,tangent.getStepZ()*(long)PLATFORM_HALF_LENGTH);
        return new Dock(f,a.offset(-tangent.getStepX()*20L,0,-tangent.getStepZ()*20L),a.offset(-tangent.getStepX()*4L,0,-tangent.getStepZ()*4L),a,end,MtrNativeAdapter.heading(a,end));
    }
    public static boolean ferryFacility(InfrastructurePlan.Facility f){return f.kind()==FacilityKind.PORT||f.kind()==FacilityKind.ISLAND_ESTATE;}
    public static int waterLevel(InfrastructurePlan.Facility f){return f.kind()==FacilityKind.ISLAND_ESTATE?f.groundY()-1:f.groundY();}
    public static WaterwayPlan survey(InfrastructurePlan facilities,Sampler sampler){
        var ports=facilities.facilities().stream().filter(WaterwayPlan::ferryFacility).sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).toList();
        Map<Long,Probe> samples=new LinkedHashMap<>();List<String> exclusions=new ArrayList<>();Map<String,Dock> docks=new TreeMap<>();
        for(var port:ports){var dock=dock(port);boolean wet=true;for(var rail:dock.rails())if(!clear(rail,facilities,samples,sampler)){wet=false;break;}if(wet)docks.put(port.id(),dock);else exclusions.add(port.id()+":dock_water_or_clearance_rejected");}
        record Pair(Dock a,Dock b,long distance) {}
        Map<String,Pair> pairs=new TreeMap<>();
        for(var a:docks.values())docks.values().stream().filter(b->b!=a&&a.platformEnd.getY()==b.platformEnd.getY()&&a.platformEnd.manhattanDistance(b.platformEnd)<=MAX_SPAN)
                .sorted(Comparator.comparingLong(b->a.platformEnd.manhattanDistance(b.platformEnd))).limit(2).forEach(b->{var first=a.facility.id().compareTo(b.facility.id())<0?a:b;var last=first==a?b:a;pairs.putIfAbsent(first.facility.id()+">"+last.facility.id(),new Pair(first,last,first.platformEnd.manhattanDistance(last.platformEnd)));});
        List<Connection> accepted=new ArrayList<>();int attempted=0;
        for(var pair:pairs.values().stream().sorted(Comparator.comparingLong(Pair::distance)).toList()){
            if(++attempted>MAX_CANDIDATES||samples.size()>=MAX_COLUMNS){exclusions.add(pair.a.facility.id()+">"+pair.b.facility.id()+":water_survey_budget");continue;}
            List<Rail> chosen=null;double length=0;
            // Nearby harbor/island stops often share a narrow inlet. Preserve
            // native turning radii and full hull-volume water proof while trying
            // compact approaches before wider offshore detours.
            for(int bend:new int[]{0,16,-16,32,-32,48,-48,64,-64,96,-96,128,-128,256,-256,512,-512}){
                List<Rail> candidate=curves(pair.a,pair.b,bend);if(candidate.isEmpty())continue;
                boolean valid=true;for(var rail:candidate)if(!clear(rail,facilities,samples,sampler)){valid=false;break;}
                if(valid){chosen=candidate;length=candidate.stream().mapToDouble(r->r.railMath.getLength()).sum();break;}
                if(samples.size()>=MAX_COLUMNS)break;
            }
            if(chosen!=null)accepted.add(new Connection(pair.a.facility.id(),pair.b.facility.id(),Math.max(1,Math.round(length)),chosen));
            else exclusions.add(pair.a.facility.id()+">"+pair.b.facility.id()+":no_proved_navigable_water_corridor");
        }
        Set<String> served=new HashSet<>();accepted.forEach(c->{served.add(c.from);served.add(c.to);});
        for(var p:ports)if(!served.contains(p.id()))exclusions.add(p.id()+":no_connected_ferry_service");
        return new WaterwayPlan(facilities.fingerprint(),accepted,exclusions,new ArrayList<>(samples.values()));
    }
    private static List<Rail> curves(Dock a,Dock b,int bend){
        try{
            if(bend==0){var rail=MtrNativeAdapter.rail(a.platformEnd,a.forward,b.platformEnd,b.forward,TransportMode.BOAT,false,false,false);return admissible(rail)?List.of(rail):List.of();}
            long dx=b.platformEnd.getX()-a.platformEnd.getX(),dz=b.platformEnd.getZ()-a.platformEnd.getZ();double distance=Math.max(1,Math.hypot(dx,dz));
            var middle=new Position((a.platformEnd.getX()+b.platformEnd.getX())/2+Math.round(-dz*bend/distance),a.platformEnd.getY(),(a.platformEnd.getZ()+b.platformEnd.getZ())/2+Math.round(dx*bend/distance));
            Angle tangent=MtrNativeAdapter.heading(a.platformEnd,b.platformEnd);
            var first=MtrNativeAdapter.rail(a.platformEnd,a.forward,middle,tangent.getOpposite(),TransportMode.BOAT,false,false,false);
            var second=MtrNativeAdapter.rail(middle,tangent,b.platformEnd,b.forward,TransportMode.BOAT,false,false,false);
            return admissible(first)&&admissible(second)?List.of(first,second):List.of();
        }catch(IllegalArgumentException rejected){return List.of();}
    }
    private static boolean admissible(Rail rail){var radii=rail.railMath.getHorizontalRadii();return rail.railMath.getLength()<=MAX_SPAN&&(radii.leftDouble()==0||radii.leftDouble()>=8)&&(radii.rightDouble()==0||radii.rightDouble()>=8);}
    private static boolean clear(Rail rail,InfrastructurePlan facilities,Map<Long,Probe> samples,Sampler sampler){
        double length=rail.railMath.getLength();int water=(int)Math.round(rail.railMath.getPosition(0,false).y());
        for(double along=0;along<=length+.5;along+=.5){var p=rail.railMath.getPosition(Math.min(along,length),false);
            for(int z=(int)Math.floor(p.z()-3);z<=(int)Math.floor(p.z()+3);z++)for(int x=(int)Math.floor(p.x()-3);x<=(int)Math.floor(p.x()+3);x++){
                if(Math.hypot(x+.5-p.x(),z+.5-p.z())>3.25)continue;
                for(var f:facilities.atChunk(x>>4,z>>4))if(f.footprint().contains(x,z))return false;
                long key=BlockPos.asLong(x,water,z);Probe probe=samples.get(key);
                if(probe==null){if(samples.size()>=MAX_COLUMNS)return false;probe=new Probe(x,z,water,sampler.navigable(x,z,water));samples.put(key,probe);}
                if(!probe.navigable)return false;
            }
        }return true;
    }
    public static WaterwayPlan initialize(ServerLevel level,InfrastructurePlan facilities,boolean freshAuthorized){
        CountryServer.requireThread(level.getServer());var factory=new SavedData.Factory<Saved>(Saved::unreadable,Saved::load,null);Saved saved=level.getDataStorage().get(factory,Saved.NAME);
        boolean file=SaveCheckpointGuard.mayHaveCheckpoint(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"),Saved.NAME);
        if(saved!=null){if(saved.preserved!=null||!saved.plan.facilities.equals(facilities.fingerprint()))throw new IllegalStateException("Frozen water survey changed or is unreadable; preserve the world");return saved.plan;}
        if(file||!freshAuthorized)throw new IllegalStateException("Existing world has no readable frozen water survey");
        var source=level.getChunkSource();
        final com.huntersandgates.worldgen.provider.CityPlanningIntegration.ColumnSource columns;
        if(source.getGenerator().getClass()==net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator.class){
            var generator=source.getGenerator();var random=source.randomState();
            var height=net.minecraft.world.level.LevelHeightAccessor.create(level.getMinBuildHeight(),level.getHeight());
            columns=(x,z)->generator.getBaseColumn(x,z,height,random);
        }else{
            columns=com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).flatMap(p->p.planning(level))
                    .filter(p->p.fullInfrastructure(level)).flatMap(p->p.captureRawColumns(level))
                    .orElseThrow(()->new IllegalArgumentException("Water admission requires reviewed raw native block columns"));
        }
        var road=com.huntersandgates.transport.roads.RoadConstructionServer.planFor(level).orElse(null);
        Sampler sampler=(x,z,y)->{
            if(road!=null&&road.surface(x,z).isPresent())return false;
            var column=columns.column(x,z);
            for(int below=1;below<=4;below++)if(!column.getBlock(y-below).getFluidState().is(FluidTags.WATER))return false;
            for(int up=0;up<=6;up++)if(!column.getBlock(y+up).isAir())return false;
            return true;
        };
        var plan=survey(facilities,sampler);saved=new Saved(plan,null);saved.setDirty();level.getDataStorage().set(Saved.NAME,saved);return plan;
    }
    /** Existing primary validation only, never a new survey or saved owner. */
    public static boolean compatibleCheckpoint(CompoundTag tag,String facilities){
        if(!tag.contains("schema",Tag.TAG_INT))return false;
        var saved=Saved.load(tag,null);return saved.preserved==null&&saved.plan.facilities.equals(facilities);
    }
    private static final class Saved extends SavedData {
        static final String NAME="huntersgates_waterway_survey";
        final WaterwayPlan plan;final CompoundTag preserved;
        Saved(WaterwayPlan plan,CompoundTag preserved){this.plan=plan;this.preserved=preserved;}
        static Saved unreadable(){return new Saved(null,new CompoundTag());}
        static Saved load(CompoundTag tag,HolderLookup.Provider provider){try{
            if(!tag.getAllKeys().equals(Set.of("schema","policy","facilities","fingerprint","connections","exclusions","probes"))||tag.getInt("schema")!=1||!tag.getString("policy").equals(POLICY))throw new IllegalArgumentException("Unknown water checkpoint");
            List<Connection> links=new ArrayList<>();var rawLinks=tag.getList("connections",Tag.TAG_COMPOUND);if(rawLinks.size()>MAX_LINKS)throw new IllegalArgumentException("Water link budget");
            for(Tag raw:rawLinks){
                var item=(CompoundTag)raw;if(!item.getAllKeys().equals(Set.of("from","to","distance","rails")))throw new IllegalArgumentException("Unknown water link");
                List<Rail> rails=new ArrayList<>();var texts=item.getList("rails",Tag.TAG_STRING);if(texts.size()>8)throw new IllegalArgumentException("Water curve budget");
                for(Tag text:texts){if(text.getAsString().length()>32768)throw new IllegalArgumentException("Water curve envelope");rails.add(new Rail(new JsonReader(Utilities.parseJson(text.getAsString()))));}
                links.add(new Connection(item.getString("from"),item.getString("to"),item.getLong("distance"),rails));
            }
            var values=tag.getIntArray("probes");if(values.length%4!=0||values.length>MAX_COLUMNS*4)throw new IllegalArgumentException("Water probe budget");
            List<Probe> probes=new ArrayList<>();
            for(int i=0;i<values.length;i+=4){if(values[i+3]!=0&&values[i+3]!=1)throw new IllegalArgumentException("Water probe flag");probes.add(new Probe(values[i],values[i+1],values[i+2],values[i+3]==1));}
            List<String> exclusions=new ArrayList<>();for(Tag value:tag.getList("exclusions",Tag.TAG_STRING)){String text=value.getAsString();if(text.length()>512)throw new IllegalArgumentException("Water exclusion bound");exclusions.add(text);}
            var plan=new WaterwayPlan(tag.getString("facilities"),links,exclusions,probes);if(!plan.fingerprint.equals(tag.getString("fingerprint")))throw new IllegalArgumentException("Water proof hash changed");
            return new Saved(plan,null);
        }catch(Exception invalid){return new Saved(null,tag.copy());}}
        public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
            if(preserved!=null)return preserved.copy();tag.putInt("schema",1);tag.putString("policy",POLICY);tag.putString("facilities",plan.facilities);tag.putString("fingerprint",plan.fingerprint);
            ListTag links=new ListTag();
            for(var c:plan.connections){CompoundTag item=new CompoundTag();item.putString("from",c.from);item.putString("to",c.to);item.putLong("distance",c.distance);ListTag rails=new ListTag();c.rails.forEach(r->rails.add(StringTag.valueOf(Utilities.getJsonObjectFromData(r).toString())));item.put("rails",rails);links.add(item);}tag.put("connections",links);
            ListTag exclusions=new ListTag();plan.exclusions.forEach(s->exclusions.add(StringTag.valueOf(s)));tag.put("exclusions",exclusions);
            int[] values=new int[plan.probes.size()*4];for(int i=0;i<plan.probes.size();i++){var p=plan.probes.get(i);values[i*4]=p.x;values[i*4+1]=p.z;values[i*4+2]=p.waterY;values[i*4+3]=p.navigable?1:0;}tag.putIntArray("probes",values);return tag;
        }
    }
}
