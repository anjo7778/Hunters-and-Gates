package com.huntersandgates.transport.roads;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.service.RoadLaneGeometry;
import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import static com.huntersandgates.transport.roads.NativeStreetStrip.*;

/** Loaded-only physical evidence, not persistent route identity, access or commissioning.
 * CityWorld retains generation ownership; the existing transport owner may inspect its streets. */
public final class NativeProviderStreetObservation {
    public static final int MAX_LIVE_COLUMNS = 256;
    private static final ResourceLocation ASPHALT = ResourceLocation.fromNamespaceAndPath("roads","asphalt");
    private NativeProviderStreetObservation() {}
    public record Observation(CityProviderBinding provider, Point start, Point end, int halfWidth, Result evidence) {}

    public record CorridorObservation(CityProviderBinding provider, List<Point> corners,
                                      int halfWidth, NativeStreetCorridor.Result evidence) {
        public CorridorObservation { corners=List.copyOf(corners); }
        /** Uses the same lane geometry as native service vehicles. Snapshot heights are not
         * live clearance, endpoint admission, permission or a construction receipt. */
        public Optional<RoadLaneGeometry.ObservedPath> laneSampler(){
            return RoadLaneGeometry.observed(evidence,halfWidth);
        }
    }
    public record DiscoveryObservation(CityProviderBinding provider, int halfWidth,
                                       NativeStreetRouteFinder.Result result) {
        /** A complete measured route is still not an endpoint or service admission. */
        public Optional<CorridorObservation> corridor() {
            if (!result.found()) return Optional.empty();
            return Optional.of(new CorridorObservation(provider,
                    result.corners().stream().map(p -> new Point(p.x(),p.z())).toList(),
                    halfWidth,result.evidence()));
        }
    }
    private record BoundReader(CityProviderBinding binding, Reader reader) {}

    public static Optional<Observation> observe(ServerLevel level, Point start, Point end, int halfWidth) {
        return boundReader(level).map(bound -> new Observation(bound.binding(),start,end,halfWidth,
                NativeStreetStrip.inspect(new NativeStreetStrip.Point(start.x(),start.z()),
                        new NativeStreetStrip.Point(end.x(),end.z()),halfWidth,bound.reader())));
    }

    /** All segments share one provider identity and one request-local native lot cache.
     * The result is still transient evidence, never a commissioned path or ticket. */
    public static Optional<CorridorObservation> observeCorridor(ServerLevel level, List<Point> corners, int halfWidth) {
        var frozen=List.copyOf(corners);
        return boundReader(level).map(bound -> new CorridorObservation(bound.binding(),frozen,halfWidth,
                NativeStreetCorridor.inspect(frozen.stream().map(at->new NativeStreetStrip.Point(at.x(),at.z())).toList(),
                        halfWidth,bound.reader())));
    }

    /** Bounded route discovery over current loaded native road lots. The existing
     * transport owner must separately admit both real endpoints and retain its
     * own tickets, commissioning and live entity-collision checks. */
    public static Optional<DiscoveryObservation> discoverCorridor(ServerLevel level, Point start, Point end, int halfWidth) {
        return boundReader(level).map(bound -> new DiscoveryObservation(bound.binding(),halfWidth,
                NativeStreetRouteFinder.find(new NativeStreetStrip.Point(start.x(),start.z()),
                        new NativeStreetStrip.Point(end.x(),end.z()),halfWidth,bound.reader())));
    }

    /** One loaded-only live batch under the exact previously admitted provider.
     * Repeated coordinates retain input order but are inspected only once. An
     * empty batch checks provider identity only; it proves no road clearance. */
    public static Optional<List<Column>> observeColumns(ServerLevel level,CityProviderBinding expected,
                                                        List<NativeStreetStrip.Point> columns) {
        CountryServer.requireThread(level.getServer());
        if(expected==null||columns==null||columns.size()>MAX_LIVE_COLUMNS)return Optional.empty();
        for(var at:columns)if(at==null||Math.abs((long)at.x())>29_999_984||Math.abs((long)at.z())>29_999_984)
            return Optional.empty();
        var frozen=List.copyOf(columns);
        if(CityProviderServer.bindingFor(level).filter(expected::equals).isEmpty())return Optional.empty();
        try {
            var bound=boundReader(level).orElse(null);
            if(bound==null||!expected.equals(bound.binding()))return Optional.empty();
            Map<NativeStreetStrip.Point,Column> measured=new HashMap<>();
            var result=new ArrayList<Column>(frozen.size());
            for(var at:frozen)result.add(measured.computeIfAbsent(at,p->bound.reader().read(p.x(),p.z())));
            return Optional.of(List.copyOf(result));
        } catch(IllegalArgumentException|IllegalStateException unavailable) {
            // Provider/settings drift invalidates live use. Admission retains
            // its own strict save checks; this read-only query cannot adopt it.
            return Optional.empty();
        }
    }

    private static Optional<BoundReader> boundReader(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        var binding=CityProviderServer.bindingFor(level);
        var selected=CityProviderServer.publishedProvider(level);
        if(binding.isEmpty()||selected.isEmpty())return Optional.empty();
        var provider=selected.orElseThrow();var exact=binding.orElseThrow();
        if(!provider.supports(level))return Optional.empty();
        exact.requireSame(new CityProviderBinding(provider.id().toString(),provider.version(),level.getSeed(),
                level.dimension().location().toString(),provider.configurationHash(level)));
        var materials=provider.streetSurfaceMaterials(level);
        if(materials==null)return Optional.empty();
        Map<ChunkPos,Optional<CityGenerationProvider.Lot>> lots=new HashMap<>();
        Reader reader=(x,z)->{
            var pos=new ChunkPos(x>>4,z>>4);
            var chunk=level.getChunkSource().getChunkNow(pos.x,pos.z);
            if(chunk==null||chunk.getPersistedStatus().isBefore(ChunkStatus.FULL))return Column.unavailable(Reason.UNLOADED);
            var lot=lots.computeIfAbsent(pos,key->provider.peekLot(level,key)).orElse(null);
            if(lot==null||!pos.equals(lot.chunk()))return Column.unavailable(Reason.UNPLANNED);
            if(!lot.road())return Column.unavailable(Reason.NOT_ROAD);
            return inspectColumn(chunk,x,z,lot.streetLevel(),materials);
        };
        return Optional.of(new BoundReader(exact,reader));
    }

    /** A conservative asphalt-only column observation. No neighbor chunk requests, block edits,
     * route registration, construction attachment, permission or live entity checks. */
    public static Column inspectColumn(ChunkAccess chunk,int x,int z,int streetLevel) {
        return inspectColumn(chunk,x,z,streetLevel,
                state->ASPHALT.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock())));
    }

    /** A caller-selected material policy does not bypass any physical check.
     * Production callers obtain it from the exact admitted native provider and
     * apply it only inside that provider's already planned, loaded road lots. */
    public static Column inspectColumn(ChunkAccess chunk,int x,int z,int streetLevel,
                                       Predicate<BlockState> materials) {
        if(chunk==null||chunk.getPos().x!=(x>>4)||chunk.getPos().z!=(z>>4)
                ||chunk.getPersistedStatus().isBefore(ChunkStatus.FULL))return Column.unavailable(Reason.UNLOADED);
        if(materials==null||streetLevel< -64||streetLevel>319)return Column.unavailable(Reason.UNSUPPORTED);
        int lower=Math.max(chunk.getMinBuildHeight()+1,streetLevel-4),upper=Math.min(chunk.getMaxBuildHeight()-1,streetLevel+4);
        for(int y=upper;y>=lower;y--){
            var pos=new BlockPos(x,y,z);var state=chunk.getBlockState(pos);
            if(!materials.test(state))continue;
            if(!state.getFluidState().isEmpty()||state.hasBlockEntity())return Column.unavailable(Reason.UNSUPPORTED);
            var boxes=state.getCollisionShape(chunk,pos).toAabbs();
            if(boxes.size()!=1)return Column.unavailable(Reason.UNSUPPORTED);
            var box=boxes.getFirst();int layers=(int)Math.round(box.maxY*16);
            if(box.minX!=0||box.minY!=0||box.minZ!=0||box.maxX!=1||box.maxZ!=1
                    ||layers<1||layers>16||Math.abs(box.maxY-layers/16.0)>1e-7)return Column.unavailable(Reason.UNSUPPORTED);
            var below=pos.below();var support=chunk.getBlockState(below);
            if(!support.getFluidState().isEmpty()||!support.isCollisionShapeFullBlock(chunk,below))return Column.unavailable(Reason.UNSUPPORTED);
            if(y+RoadConstructionPlan.CLEARANCE>=chunk.getMaxBuildHeight())return Column.unavailable(Reason.UNSUPPORTED);
            for(int offset=1;offset<=RoadConstructionPlan.CLEARANCE;offset++){
                var above=chunk.getBlockState(pos.above(offset));
                if(!above.isAir()||!above.getFluidState().isEmpty())return Column.unavailable(Reason.OBSTRUCTED);
            }
            int surface=y*16+layers;
            if(surface< -1024||surface>5120)return Column.unavailable(Reason.UNSUPPORTED);
            return new Column(Reason.CLEAR,surface);
        }
        return Column.unavailable(Reason.NO_PAVEMENT);
    }
}
