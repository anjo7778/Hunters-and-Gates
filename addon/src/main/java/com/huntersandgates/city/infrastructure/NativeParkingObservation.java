package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.NativeProviderStreetObservation;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.transport.roads.NativeStreetStrip.Point;
import com.huntersandgates.transport.service.NativeRoadNavigation;
import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Loaded-only observations of the existing native parking/road owners. There
 * is no chunk request, terrain planning, generation write or economic mutation.
 * Each draft reads at most 256 unique physical columns, including its berth. */
public final class NativeParkingObservation {
    public static final int MAX_COLUMNS=256;
    private NativeParkingObservation(){}
    private record Bound(CityProviderBinding binding,CityGenerationProvider provider,
                         CityGenerationProvider.Lot parking,SiteKey site,
                         Predicate<BlockState> parkingMaterials,Predicate<BlockState> streetMaterials){}

    public static Optional<NativeParkingEndpoint> observe(ServerLevel level,Point service,Point berth){
        CountryServer.requireThread(level.getServer());
        if(!bounded(service)||!bounded(berth)||Math.abs(service.x()-berth.x())+Math.abs(service.z()-berth.z())>=NativeParkingEndpoint.MAX_CONNECTOR)
            return Optional.empty();
        try{
            var bound=bind(level,service,berth);if(bound==null)return Optional.empty();
            var reader=new PedestrianReader(level,bound,berth,MAX_COLUMNS-49);
            var start=reader.read(service);if(start==null)return Optional.empty();
            var queue=new ArrayDeque<Point>();var parents=new HashMap<Point,Point>();var depths=new HashMap<Point,Integer>();
            queue.add(service);depths.put(service,0);
            while(!queue.isEmpty()){
                Point at=queue.removeFirst();
                if(at.equals(berth)){
                    var reversed=new ArrayList<NativeParkingEndpoint.Column>();
                    for(Point p=at;p!=null;p=parents.get(p))reversed.add(reader.read(p));
                    Collections.reverse(reversed);return finish(level,bound,reversed,berth);
                }
                if(depths.get(at)+1>=NativeParkingEndpoint.MAX_CONNECTOR)continue;
                for(int[] d:new int[][]{{1,0},{0,1},{-1,0},{0,-1}}){
                    var next=new Point(at.x()+d[0],at.z()+d[1]);
                    if(depths.containsKey(next)||Math.abs(next.x()-berth.x())+Math.abs(next.z()-berth.z())
                            +depths.get(at)+1>=NativeParkingEndpoint.MAX_CONNECTOR)continue;
                    var column=reader.read(next);
                    if(reader.exhausted)return Optional.empty();
                    if(column==null||Math.abs(column.surface16()-reader.read(at).surface16())>8)continue;
                    parents.put(next,at);depths.put(next,depths.get(at)+1);queue.addLast(next);
                }
            }
        }catch(IllegalArgumentException|IllegalStateException unavailable){return Optional.empty();}
        return Optional.empty();
    }

    /** Re-observe the exact frozen connector. Never search for a replacement
     * entrance or silently move an existing public property after damage. */
    public static boolean matches(ServerLevel level,NativeParkingEndpoint endpoint){
        CountryServer.requireThread(level.getServer());
        if(endpoint==null)return false;
        var service=new Point(endpoint.service().x(),endpoint.service().z());var berth=new Point(endpoint.berth().x(),endpoint.berth().z());
        try{
            var bound=bind(level,service,berth);
            if(bound==null||!endpoint.providerFingerprint().equals(NativeRoadNavigation.providerFingerprint(bound.binding()))
                    ||!endpoint.lotId().equals(bound.parking().id())||!endpoint.district().equals(bound.parking().district())
                    ||endpoint.streetHint()!=bound.parking().streetLevel()||!endpoint.site().equals(bound.site()))return false;
            var reader=new PedestrianReader(level,bound,berth,NativeParkingEndpoint.MAX_CONNECTOR);
            var connector=new ArrayList<NativeParkingEndpoint.Column>();
            for(var saved:endpoint.connector()){
                var actual=reader.read(new Point(saved.x(),saved.z()));if(!saved.equals(actual))return false;connector.add(actual);
            }
            return finish(level,bound,connector,berth).filter(endpoint::equals).isPresent();
        }catch(IllegalArgumentException|IllegalStateException unavailable){return false;}
    }

    private static Bound bind(ServerLevel level,Point service,Point berth){
        var binding=CityProviderServer.bindingFor(level).orElse(null);var provider=CityProviderServer.publishedProvider(level).orElse(null);
        if(binding==null||provider==null||!binding.provider().equals("huntersgates:cityworld")
                ||NativeProviderStreetObservation.observeColumns(level,binding,List.of()).isEmpty())return null;
        var cp=new ChunkPos(service.x()>>4,service.z()>>4);var bp=new ChunkPos(berth.x()>>4,berth.z()>>4);
        if(Math.abs(cp.x-bp.x)+Math.abs(cp.z-bp.z)!=1||loaded(level,cp)==null||loaded(level,bp)==null)return null;
        var parking=provider.peekLot(level,cp).orElse(null);var road=provider.peekLot(level,bp).orElse(null);
        if(parking==null||!cp.equals(parking.chunk())||!provider.nativeParkingLot(parking)
                ||road==null||!bp.equals(road.chunk())||!road.road())return null;
        var countries=CountryServer.publishedCountries(level.getServer()).orElse(List.of());
        var country=countries.stream().filter(c->c.bounds().contains(cp.getMinBlockX(),cp.getMinBlockZ())
                &&c.bounds().contains(cp.getMaxBlockX(),cp.getMaxBlockZ())&&c.bounds().contains(berth.x(),berth.z())).findFirst().orElse(null);
        if(country==null)return null;
        var city=country.cities().stream().min(Comparator.comparingLong(c->{long dx=(long)c.x()-service.x(),dz=(long)c.z()-service.z();return dx*dx+dz*dz;})).orElseThrow();
        return new Bound(binding,provider,parking,new SiteKey(country.id(),city.id()),
                provider.nativeParkingAccessMaterials(level,true),provider.nativeParkingAccessMaterials(level,false));
    }

    private static final class PedestrianReader {
        final ServerLevel level;final Bound bound;final ChunkPos road;final int maximum;
        final Map<Point,Optional<NativeParkingEndpoint.Column>> columns=new HashMap<>();
        final Map<ChunkPos,Optional<CityGenerationProvider.Lot>> lots=new HashMap<>();boolean exhausted;
        PedestrianReader(ServerLevel level,Bound bound,Point berth,int maximum){this.level=level;this.bound=bound;this.road=new ChunkPos(berth.x()>>4,berth.z()>>4);this.maximum=maximum;}
        NativeParkingEndpoint.Column read(Point point){
            if(columns.containsKey(point))return columns.get(point).orElse(null);
            var cp=new ChunkPos(point.x()>>4,point.z()>>4);
            if(!bounded(point)||!cp.equals(bound.parking().chunk())&&!cp.equals(road))return null;
            if(columns.size()>=maximum){exhausted=true;return null;}
            var chunk=loaded(level,cp);NativeParkingEndpoint.Column result=null;
            if(chunk!=null&&level.getWorldBorder().isWithinBounds(new BlockPos(point.x(),bound.parking().streetLevel(),point.z()))){
                var lot=lots.computeIfAbsent(cp,p->bound.provider().peekLot(level,p)).orElse(null);
                boolean parking=cp.equals(bound.parking().chunk());
                if(lot!=null&&cp.equals(lot.chunk())&&(parking?bound.parking().equals(lot):lot.road())){
                    var material=parking?bound.parkingMaterials():bound.streetMaterials();
                    int surface=pedestrianSurface(chunk,point,lot.streetLevel(),material);
                    if(surface!=Integer.MIN_VALUE)result=new NativeParkingEndpoint.Column(point.x(),point.z(),surface,
                            physical(chunk,point,surface,2,lot));
                }
            }
            columns.put(point,Optional.ofNullable(result));return result;
        }
    }

    private static Optional<NativeParkingEndpoint> finish(ServerLevel level,Bound bound,List<NativeParkingEndpoint.Column> connector,Point berth){
        var points=new ArrayList<Point>(49);
        for(int z=berth.z()-3;z<=berth.z()+3;z++)for(int x=berth.x()-3;x<=berth.x()+3;x++)points.add(new Point(x,z));
        var observed=NativeProviderStreetObservation.observeColumns(level,bound.binding(),points).orElse(null);
        if(observed==null)return Optional.empty();
        var footprint=new ArrayList<NativeParkingEndpoint.Column>();var lots=new HashMap<ChunkPos,CityGenerationProvider.Lot>();
        for(int i=0;i<points.size();i++){
            var point=points.get(i);var column=observed.get(i);if(column.reason()!=NativeStreetStrip.Reason.CLEAR)return Optional.empty();
            var cp=new ChunkPos(point.x()>>4,point.z()>>4);var chunk=loaded(level,cp);
            var lot=lots.computeIfAbsent(cp,p->bound.provider().peekLot(level,p).orElse(null));
            if(chunk==null||lot==null||!lot.road())return Optional.empty();
            footprint.add(new NativeParkingEndpoint.Column(point.x(),point.z(),column.surface16(),physical(chunk,point,column.surface16(),7,lot)));
        }
        return Optional.of(new NativeParkingEndpoint(NativeRoadNavigation.providerFingerprint(bound.binding()),bound.parking().id(),
                bound.parking().district(),bound.parking().chunk().x,bound.parking().chunk().z,bound.parking().streetLevel(),bound.site(),connector,footprint));
    }

    /** The measured standing shape is one supported horizontal box with dry,
     * empty two-block headroom. Decorative cars, fences and inventories fail. */
    private static int pedestrianSurface(ChunkAccess chunk,Point point,int hint,Predicate<BlockState> material){
        if(material==null)return Integer.MIN_VALUE;
        for(int y=Math.min(chunk.getMaxBuildHeight()-3,hint+4);y>=Math.max(chunk.getMinBuildHeight()+1,hint-4);y--){
            var at=new BlockPos(point.x(),y,point.z());var state=chunk.getBlockState(at);if(!material.test(state))continue;
            if(!state.getFluidState().isEmpty()||state.hasBlockEntity())return Integer.MIN_VALUE;
            var boxes=state.getCollisionShape(chunk,at).toAabbs();if(boxes.size()!=1)return Integer.MIN_VALUE;
            var box=boxes.getFirst();int top=(int)Math.round(box.maxY*16);
            if(box.minX!=0||box.minY!=0||box.minZ!=0||box.maxX!=1||box.maxZ!=1||top<1||top>16||Math.abs(box.maxY-top/16.0)>1e-7)return Integer.MIN_VALUE;
            var below=at.below();var support=chunk.getBlockState(below);
            if(!support.getFluidState().isEmpty()||!support.isCollisionShapeFullBlock(chunk,below))return Integer.MIN_VALUE;
            for(int dy=1;dy<=2;dy++){var above=chunk.getBlockState(at.above(dy));if(!above.isAir()||!above.getFluidState().isEmpty())return Integer.MIN_VALUE;}
            return y*16+top;
        }return Integer.MIN_VALUE;
    }
    private static String physical(ChunkAccess chunk,Point point,int surface16,int headroom,CityGenerationProvider.Lot lot){
        int y=Math.floorDiv(surface16-1,16);
        var value=new StringBuilder("native_parking_column_v1\n").append(lot.id().length()).append(':').append(lot.id())
                .append('\n').append(lot.nativeType()).append('|').append(lot.streetLevel()).append('|').append(surface16).append('\n');
        for(int dy=-1;dy<=headroom;dy++){
            var state=chunk.getBlockState(new BlockPos(point.x(),y+dy,point.z()));value.append(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            state.getValues().entrySet().stream().sorted(Comparator.comparing(e->e.getKey().getName())).forEach(e->
                    value.append('|').append(e.getKey().getName()).append('=').append(property(e.getKey(),e.getValue())));
            value.append('\n');
        }return InfrastructurePlan.hash(value.toString());
    }
    @SuppressWarnings({"rawtypes","unchecked"}) private static String property(Property property,Comparable value){return property.getName(value);}
    private static ChunkAccess loaded(ServerLevel level,ChunkPos cp){var chunk=level.getChunkSource().getChunkNow(cp.x,cp.z);return chunk==null||chunk.getPersistedStatus().isBefore(ChunkStatus.FULL)?null:chunk;}
    private static boolean bounded(Point point){return point!=null&&Math.abs((long)point.x())<=1_999_984&&Math.abs((long)point.z())<=1_999_984;}
}
