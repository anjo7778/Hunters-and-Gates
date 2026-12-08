package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.NativeProviderStreetObservation;
import com.huntersandgates.transport.roads.NativeStreetStrip.Point;
import com.huntersandgates.transport.service.NativeRoadNavigation;
import com.huntersandgates.worldgen.provider.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Loaded-only, read-only native retail admission. At most 2,048 door cells
 * and 16 bounded 256-column searches are inspected. No planning, chunk
 * requests, block writes, container reads, entity changes or economic grants. */
public final class NativeStorefrontObservation {
    private NativeStorefrontObservation(){}
    private record Bound(CityProviderBinding binding,CityGenerationProvider provider,
                         CityGenerationProvider.Lot lot,Country country,SiteKey site){}

    public static Optional<NativeStorefrontEndpoint> observe(ServerLevel level,int chunkX,int chunkZ){
        CountryServer.requireThread(level.getServer());
        try{
            var b=bind(level,chunkX,chunkZ);if(b==null)return Optional.empty();
            var chunk=loaded(level,chunkX,chunkZ);int attempts=0;
            int minY=Math.max(level.getMinBuildHeight()+1,b.lot.streetLevel()+1),maxY=Math.min(level.getMaxBuildHeight()-6,minY+7);
            for(int y=minY;y<=maxY;y++)for(int z=chunkZ*16;z<chunkZ*16+16;z++)for(int x=chunkX*16;x<chunkX*16+16;x++){
                var at=new BlockPos(x,y,z);var state=chunk.getBlockState(at);
                if(!(state.getBlock() instanceof DoorBlock)||state.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER)continue;
                for(var outward:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                    if(outward.getAxis()!=state.getValue(DoorBlock.FACING).getAxis())continue;
                    if(++attempts>16)return Optional.empty();
                    if(!door(level,at,outward)||!roofedInside(level,at,outward))continue;
                    var reader=new Reader(level,b,256,y);
                    var start=at.relative(outward);var inside=reader.read(at.relative(outward.getOpposite()).getX(),at.relative(outward.getOpposite()).getZ());
                    var first=reader.read(start.getX(),start.getZ());
                    if(inside==null||first==null||inside.surface16()!=y*16||first.surface16()!=y*16)continue;
                    var from=new Point(start.getX(),start.getZ());var queue=new ArrayDeque<Point>();var parents=new LinkedHashMap<Point,Point>();var depths=new HashMap<Point,Integer>();
                    queue.add(from);depths.put(from,0);
                    while(!queue.isEmpty()){
                        var point=queue.removeFirst();
                        if((point.x()>>4)!=chunkX||(point.z()>>4)!=chunkZ){
                            var columns=new ArrayList<NativeParkingEndpoint.Column>();
                            for(var cursor=point;cursor!=null;cursor=parents.get(cursor))columns.add(reader.read(cursor.x(),cursor.z()));
                            Collections.reverse(columns);
                            return Optional.of(endpoint(level,b,at,outward,inside,columns));
                        }
                        if(depths.get(point)+1>=NativeStorefrontEndpoint.MAX_CONNECTOR)continue;
                        for(var direction:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                            var next=new Point(point.x()+direction.getStepX(),point.z()+direction.getStepZ());
                            if(depths.containsKey(next))continue;
                            var column=reader.read(next.x(),next.z());
                            if(reader.exhausted)break;
                            if(column==null||Math.abs(column.surface16()-reader.read(point.x(),point.z()).surface16())>16)continue;
                            parents.put(next,point);depths.put(next,depths.get(point)+1);queue.addLast(next);
                        }
                        if(reader.exhausted)break;
                    }
                }
            }
        }catch(IllegalArgumentException|IllegalStateException unavailable){return Optional.empty();}
        return Optional.empty();
    }
    public static boolean matches(ServerLevel level,NativeStorefrontEndpoint saved){
        CountryServer.requireThread(level.getServer());if(saved==null)return false;
        try{
            var b=bind(level,saved.chunkX(),saved.chunkZ());
            if(b==null||!door(level,saved.door(),saved.outward())||!roofedInside(level,saved.door(),saved.outward()))return false;
            var reader=new Reader(level,b,NativeStorefrontEndpoint.MAX_CONNECTOR+1,saved.door().getY());
            var inside=reader.read(saved.inside().x(),saved.inside().z());if(!saved.inside().equals(inside))return false;
            var columns=new ArrayList<NativeParkingEndpoint.Column>();
            for(var column:saved.connector()){
                if(!column.equals(reader.read(column.x(),column.z())))return false;columns.add(column);
            }
            return saved.equals(endpoint(level,b,saved.door(),saved.outward(),inside,columns));
        }catch(IllegalArgumentException|IllegalStateException unavailable){return false;}
    }
    private static Bound bind(ServerLevel level,int x,int z){
        if(Math.abs((long)x)>124_999||Math.abs((long)z)>124_999||loaded(level,x,z)==null)return null;
        var binding=CityProviderServer.bindingFor(level).orElse(null);var provider=CityProviderServer.publishedProvider(level).orElse(null);
        if(binding==null||provider==null||!binding.provider().equals("huntersgates:cityworld")
                ||NativeProviderStreetObservation.observeColumns(level,binding,List.of()).isEmpty())return null;
        var cp=new ChunkPos(x,z);var lot=provider.peekLot(level,cp).orElse(null);
        if(lot==null||!cp.equals(lot.chunk())||!provider.nativeStorefrontLot(lot)||lot.retail().isEmpty())return null;
        var country=CountryServer.publishedCountries(level.getServer()).orElse(List.of()).stream()
                .filter(c->c.bounds().contains(cp.getMinBlockX(),cp.getMinBlockZ())&&c.bounds().contains(cp.getMaxBlockX(),cp.getMaxBlockZ())).findFirst().orElse(null);
        if(country==null)return null;
        var city=country.cities().stream().min(Comparator.comparingLong(c->{long dx=(long)c.x()-cp.getMiddleBlockX(),dz=(long)c.z()-cp.getMiddleBlockZ();return dx*dx+dz*dz;})).orElseThrow();
        return new Bound(binding,provider,lot,country,new SiteKey(country.id(),city.id()));
    }
    private static NativeStorefrontEndpoint endpoint(ServerLevel level,Bound b,BlockPos door,Direction outward,
            NativeParkingEndpoint.Column inside,List<NativeParkingEndpoint.Column> columns){
        var lot=b.lot;var last=columns.getLast();var road=b.provider.peekLot(level,new ChunkPos(last.x()>>4,last.z()>>4)).orElse(null);
        if(road==null||!road.road())throw new IllegalArgumentException("Storefront access does not reach native road metadata");
        return new NativeStorefrontEndpoint(NativeRoadNavigation.providerFingerprint(b.binding),lot.id(),lot.district(),
                lot.chunk().x,lot.chunk().z,lot.streetLevel(),b.site,lot.retail().orElseThrow(),door,outward,facade(level,door,outward),inside,columns);
    }
    private static boolean door(ServerLevel level,BlockPos pos,Direction outward){
        var chunk=loaded(level,pos.getX()>>4,pos.getZ()>>4);if(chunk==null)return false;
        var lower=chunk.getBlockState(pos);var upper=chunk.getBlockState(pos.above());
        if(!(lower.getBlock() instanceof DoorBlock door)||!door.type().canOpenByHand()||!upper.is(lower.getBlock())
                ||lower.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER||upper.getValue(DoorBlock.HALF)!=DoubleBlockHalf.UPPER
                ||lower.getValue(DoorBlock.FACING).getAxis()!=outward.getAxis()
                ||lower.getValue(DoorBlock.FACING)!=upper.getValue(DoorBlock.FACING)
                ||lower.getValue(DoorBlock.HINGE)!=upper.getValue(DoorBlock.HINGE))return false;
        var inside=pos.relative(outward.getOpposite());
        if((inside.getX()>>4)!=(pos.getX()>>4)||(inside.getZ()>>4)!=(pos.getZ()>>4))return false;
        for(int side:new int[]{-1,1})for(int dy=0;dy<=2;dy++){
            var at=pos.relative(outward.getClockWise(),side).above(dy);
            if(!fullDry(level,at))return false;
        }
        return fullDry(level,pos.below())&&fullDry(level,pos.above(2));
    }
    private static boolean roofedInside(ServerLevel level,BlockPos door,Direction outward){
        var inside=door.relative(outward.getOpposite());
        for(int dy=2;dy<=8;dy++)if(fullDry(level,inside.above(dy)))return true;
        return false;
    }
    private static boolean fullDry(ServerLevel level,BlockPos at){
        var chunk=loaded(level,at.getX()>>4,at.getZ()>>4);if(chunk==null)return false;
        var state=chunk.getBlockState(at);return !state.hasBlockEntity()&&state.getFluidState().isEmpty()&&state.isCollisionShapeFullBlock(chunk,at);
    }
    private static final class Reader{
        final ServerLevel level;final Bound b;final int maximum,feetY;boolean exhausted;
        final java.util.function.Predicate<BlockState> streetMaterials;
        final Map<Point,Optional<NativeParkingEndpoint.Column>> cache=new HashMap<>();
        Reader(ServerLevel level,Bound b,int maximum,int feetY){this.level=level;this.b=b;this.maximum=maximum;this.feetY=feetY;streetMaterials=b.provider.nativeParkingAccessMaterials(level,false);}
        NativeParkingEndpoint.Column read(int x,int z){
            var point=new Point(x,z);if(cache.containsKey(point))return cache.get(point).orElse(null);
            if(cache.size()>=maximum){exhausted=true;return null;}
            NativeParkingEndpoint.Column result=null;var cp=new ChunkPos(x>>4,z>>4);
            var chunk=loaded(level,cp.x,cp.z);
            if(chunk!=null&&b.country.bounds().contains(x,z)&&level.getWorldBorder().isWithinBounds(new BlockPos(x,b.lot.streetLevel(),z))
                    &&Math.abs(cp.x-b.lot.chunk().x)+Math.abs(cp.z-b.lot.chunk().z)<=1){
                var lot=b.provider.peekLot(level,cp).orElse(null);
                if(lot!=null&&cp.equals(lot.chunk())&&(cp.equals(b.lot.chunk())?lot.equals(b.lot):lot.road())){
                    for(int y=Math.min(level.getMaxBuildHeight()-3,feetY-1);y>=Math.max(level.getMinBuildHeight()+1,feetY-4);y--){
                        var at=new BlockPos(x,y,z);var state=chunk.getBlockState(at);
                        if(state.isAir())continue;
                        if(state.hasBlockEntity()||!state.getFluidState().isEmpty())break;
                        if(!cp.equals(b.lot.chunk())&&!streetMaterials.test(state))continue;
                        var boxes=state.getCollisionShape(chunk,at).toAabbs();if(boxes.size()!=1)continue;var shape=boxes.getFirst();
                        int top=(int)Math.round(shape.maxY*16);
                        if(shape.minX!=0||shape.minY!=0||shape.minZ!=0||shape.maxX!=1||shape.maxZ!=1||top<1||top>16||Math.abs(shape.maxY-top/16.0)>1e-7)continue;
                        // A complete native floor over a basement is valid
                        // pedestrian support; do not demand two solid layers.
                        if(!chunk.getBlockState(at.above()).isAir()||!chunk.getBlockState(at.above(2)).isAir())continue;
                        var s=new StringBuilder("native_storefront_column_v1\n").append(lot.id()).append('\n');
                        for(int dy=-1;dy<=2;dy++)append(s,chunk.getBlockState(at.above(dy)));
                        result=new NativeParkingEndpoint.Column(x,z,y*16+top,InfrastructurePlan.hash(s.toString()));break;
                    }
                }
            }
            cache.put(point,Optional.ofNullable(result));return result;
        }
    }
    private static String facade(ServerLevel level,BlockPos door,Direction outward){
        var s=new StringBuilder("native_storefront_facade_v1\n");
        for(int lateral=-1;lateral<=1;lateral++)for(int dy=-1;dy<=2;dy++){
            var at=door.relative(outward.getClockWise(),lateral).above(dy);var chunk=loaded(level,at.getX()>>4,at.getZ()>>4);
            if(chunk==null)throw new IllegalStateException("Unloaded native storefront facade");append(s,chunk.getBlockState(at));
        }return InfrastructurePlan.hash(s.toString());
    }
    private static void append(StringBuilder s,BlockState state){
        if(state.getBlock() instanceof DoorBlock)state=state.setValue(DoorBlock.OPEN,false).setValue(DoorBlock.POWERED,false);
        s.append(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        state.getValues().entrySet().stream().sorted(Comparator.comparing(e->e.getKey().getName()))
                .forEach(e->s.append('|').append(e.getKey().getName()).append('=').append(property(e.getKey(),e.getValue())));s.append('\n');
    }
    @SuppressWarnings({"rawtypes","unchecked"}) private static String property(Property p,Comparable v){return p.getName(v);}
    private static LevelChunk loaded(ServerLevel level,int x,int z){var c=level.getChunkSource().getChunkNow(x,z);return c==null||c.getPersistedStatus().isBefore(ChunkStatus.FULL)?null:c;}
}
