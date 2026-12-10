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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Loaded-only, read-only native retail admission. At most 2,048 door cells
 * and 16 bounded 256-column searches are inspected. Workshop qualification
 * adds one 256-column ground-floor search per candidate doorway. No planning, chunk
 * requests, block writes, container reads, entity changes or economic grants. */
public final class NativeStorefrontObservation {
    private NativeStorefrontObservation(){}
    private record Bound(CityProviderBinding binding,CityGenerationProvider provider,
                         CityGenerationProvider.Lot lot,Country country,SiteKey site){}

    public static Optional<NativeStorefrontEndpoint> observe(ServerLevel level,int chunkX,int chunkZ){
        return observe(level,chunkX,chunkZ,FacilityKind.SHOP);
    }
    /** Explicit opt-in classification of an already equipped original store
     * lot. The ordinary retail observer never silently converts a SHOP. */
    public static Optional<NativeStorefrontEndpoint> observeWorkshop(ServerLevel level,int chunkX,int chunkZ){
        return observe(level,chunkX,chunkZ,FacilityKind.WORKSHOP);
    }
    public static Optional<NativeStorefrontEndpoint> observeHome(ServerLevel level,int chunkX,int chunkZ){return observe(level,chunkX,chunkZ,FacilityKind.HOUSE);}
    public static Optional<NativeStorefrontEndpoint> observePolice(ServerLevel level,int chunkX,int chunkZ){return observe(level,chunkX,chunkZ,FacilityKind.POLICE);}
    private static Optional<NativeStorefrontEndpoint> observe(ServerLevel level,int chunkX,int chunkZ,FacilityKind kind){
        CountryServer.requireThread(level.getServer());
        try{
            var b=bind(level,chunkX,chunkZ,kind);if(b==null)return Optional.empty();
            var chunk=loaded(level,chunkX,chunkZ);int attempts=0;
            // A direct-road shop keeps its original observer and byte receipts.
            // Only four known nonroad neighbors may select the distinct plaza policy.
            boolean plaza=kind==FacilityKind.WORKSHOP&&plazaOnly(b,level);
            int minY=Math.max(level.getMinBuildHeight()+1,b.lot.streetLevel()+1),maxY=Math.min(level.getMaxBuildHeight()-6,minY+7);
            for(int y=minY;y<=maxY;y++)for(int z=chunkZ*16;z<chunkZ*16+16;z++)for(int x=chunkX*16;x<chunkX*16+16;x++){
                var at=new BlockPos(x,y,z);var state=chunk.getBlockState(at);
                if(!(state.getBlock() instanceof DoorBlock)||state.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER)continue;
                for(var outward:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                    if(outward.getAxis()!=state.getValue(DoorBlock.FACING).getAxis())continue;
                    if(++attempts>16)return Optional.empty();
                    if(!door(level,at,outward)||!roofedInside(level,at,outward))continue;
                    var reader=new Reader(level,b,256,y,plaza,null);
                    var start=at.relative(outward);var inside=reader.read(at.relative(outward.getOpposite()).getX(),at.relative(outward.getOpposite()).getZ());
                    var first=reader.read(start.getX(),start.getZ());
                    if(inside==null||first==null||inside.surface16()!=y*16||first.surface16()!=y*16)continue;
                    if(plaza){
                        var columns=plazaColumns(reader,new Point(start.getX(),start.getZ()));
                        if(columns==null)continue;
                        var access=plazaReceipt(reader,columns);if(access==null)continue;
                        var endpoint=endpoint(level,b,at,outward,inside,columns,null,access);
                        var qualifier=workshop(level,b,endpoint,null);
                        if(qualifier!=null)return Optional.of(endpoint.withWorkshop(qualifier));
                        continue;
                    }
                    var from=new Point(start.getX(),start.getZ());var queue=new ArrayDeque<Point>();var parents=new LinkedHashMap<Point,Point>();var depths=new HashMap<Point,Integer>();
                    queue.add(from);depths.put(from,0);
                    while(!queue.isEmpty()){
                        var point=queue.removeFirst();
                        if((point.x()>>4)!=chunkX||(point.z()>>4)!=chunkZ){
                            var columns=new ArrayList<NativeParkingEndpoint.Column>();
                            for(var cursor=point;cursor!=null;cursor=parents.get(cursor))columns.add(reader.read(cursor.x(),cursor.z()));
                            Collections.reverse(columns);
                            if(kind==FacilityKind.HOUSE||kind==FacilityKind.POLICE){
                                var use=buildingUse(level,b,at,inside,kind,null);
                                if(use!=null)return Optional.of(endpoint(level,b,at,outward,inside,columns,use));
                                break;
                            }
                            var endpoint=endpoint(level,b,at,outward,inside,columns,null);
                            if(kind==FacilityKind.SHOP)return Optional.of(endpoint);
                            var qualifier=workshop(level,b,endpoint,null);
                            if(qualifier!=null)return Optional.of(endpoint.withWorkshop(qualifier));
                            break; // this doorway has no reachable complete set of stations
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
            var b=bind(level,saved.chunkX(),saved.chunkZ(),saved.facilityKind());
            if(b==null||!door(level,saved.door(),saved.outward())||!roofedInside(level,saved.door(),saved.outward()))return false;
            var reader=new Reader(level,b,NativeStorefrontEndpoint.MAX_CONNECTOR+1,saved.door().getY(),saved.plaza()!=null,saved.plaza());
            var inside=reader.read(saved.inside().x(),saved.inside().z());if(!saved.inside().equals(inside))return false;
            var columns=new ArrayList<NativeParkingEndpoint.Column>();
            for(var column:saved.connector()){
                if(!column.equals(reader.read(column.x(),column.z())))return false;columns.add(column);
            }
            NativeBuildingUse use=null;
            if(saved.use()!=null){use=buildingUse(level,b,saved.door(),inside,saved.facilityKind(),saved.use());if(use==null)return false;}
            var observed=endpoint(level,b,saved.door(),saved.outward(),inside,columns,use,saved.plaza());
            if(saved.workshop()!=null){
                var qualifier=workshop(level,b,observed,saved.workshop());if(qualifier==null)return false;
                observed=observed.withWorkshop(qualifier);
            }
            return saved.equals(observed);
        }catch(IllegalArgumentException|IllegalStateException unavailable){return false;}
    }
    private static Bound bind(ServerLevel level,int x,int z,FacilityKind kind){
        if(Math.abs((long)x)>124_999||Math.abs((long)z)>124_999||loaded(level,x,z)==null)return null;
        var binding=CityProviderServer.bindingFor(level).orElse(null);var provider=CityProviderServer.publishedProvider(level).orElse(null);
        if(binding==null||provider==null||!binding.provider().equals("huntersgates:cityworld")
                ||NativeProviderStreetObservation.observeColumns(level,binding,List.of()).isEmpty())return null;
        var cp=new ChunkPos(x,z);var lot=provider.peekLot(level,cp).orElse(null);
        if(lot==null||!cp.equals(lot.chunk())||!(switch(kind){
            case SHOP,WORKSHOP->provider.nativeStorefrontLot(lot)&&lot.retail().isPresent();
            case HOUSE->provider.nativeHomeLot(lot)&&lot.retail().isEmpty();
            case POLICE->provider.nativeGovernmentLot(lot)&&lot.retail().isEmpty();
            default->false;
        }))return null;
        var country=CountryServer.publishedCountries(level.getServer()).orElse(List.of()).stream()
                .filter(c->c.bounds().contains(cp.getMinBlockX(),cp.getMinBlockZ())&&c.bounds().contains(cp.getMaxBlockX(),cp.getMaxBlockZ())).findFirst().orElse(null);
        if(country==null)return null;
        var city=country.cities().stream().min(Comparator.comparingLong(c->{long dx=(long)c.x()-cp.getMiddleBlockX(),dz=(long)c.z()-cp.getMiddleBlockZ();return dx*dx+dz*dz;})).orElseThrow();
        return new Bound(binding,provider,lot,country,new SiteKey(country.id(),city.id()));
    }
    private static NativeStorefrontEndpoint endpoint(ServerLevel level,Bound b,BlockPos door,Direction outward,
            NativeParkingEndpoint.Column inside,List<NativeParkingEndpoint.Column> columns,NativeBuildingUse use){
        return endpoint(level,b,door,outward,inside,columns,use,null);
    }
    private static NativeStorefrontEndpoint endpoint(ServerLevel level,Bound b,BlockPos door,Direction outward,
            NativeParkingEndpoint.Column inside,List<NativeParkingEndpoint.Column> columns,NativeBuildingUse use,NativeStorefrontEndpoint.PlazaAccess plaza){
        var lot=b.lot;var last=columns.getLast();var road=b.provider.peekLot(level,new ChunkPos(last.x()>>4,last.z()>>4)).orElse(null);
        if(road==null||!road.road())throw new IllegalArgumentException("Storefront access does not reach native road metadata");
        if(use!=null&&(!use.nativeType().equals(lot.nativeType())||!use.interior().equals(lot.interior())))throw new IllegalArgumentException("Native building use changed its original metadata");
        return new NativeStorefrontEndpoint(NativeRoadNavigation.providerFingerprint(b.binding),lot.id(),lot.district(),
                lot.chunk().x,lot.chunk().z,lot.streetLevel(),b.site,use==null?lot.retail().orElseThrow():null,door,outward,facade(level,door,outward),inside,columns,null,use,plaza);
    }
    private static boolean plazaOnly(Bound b,ServerLevel level){
        for(var d:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
            var cp=new ChunkPos(b.lot.chunk().x+d.getStepX(),b.lot.chunk().z+d.getStepZ());
            var neighbor=b.provider.peekLot(level,cp).orElse(null);
            if(neighbor==null||neighbor.road())return false;
        }
        return true;
    }
    private record AccessNode(Point point,int depth,int remaining){}
    /** One unchanged 256-column search. Native road-box distance only orders
     * hypotheses; every successful step is still read from a loaded full chunk. */
    private static List<NativeParkingEndpoint.Column> plazaColumns(Reader reader,Point start){
        var roads=new ArrayList<ChunkPos>();var origin=reader.b.lot.chunk();
        for(int z=origin.z-3;z<=origin.z+3;z++)for(int x=origin.x-3;x<=origin.x+3;x++){
            var cp=new ChunkPos(x,z);if(loaded(reader.level,x,z)==null)continue;
            var lot=reader.lot(cp);if(lot!=null&&lot.road())roads.add(cp);
        }
        if(roads.isEmpty())return null;
        java.util.function.ToIntFunction<Point> lower=p->{int best=Integer.MAX_VALUE;for(var road:roads){
            int dx=Math.max(0,Math.max(road.getMinBlockX()-p.x(),p.x()-road.getMaxBlockX()));
            int dz=Math.max(0,Math.max(road.getMinBlockZ()-p.z(),p.z()-road.getMaxBlockZ()));best=Math.min(best,dx+dz);
        }return best;};
        var queue=new PriorityQueue<AccessNode>(Comparator.comparingInt((AccessNode n)->n.depth()+n.remaining())
                .thenComparingInt(AccessNode::remaining).thenComparingInt(n->n.point().x()).thenComparingInt(n->n.point().z()));
        var parents=new HashMap<Point,Point>();var depths=new HashMap<Point,Integer>();var expanded=new HashSet<Point>();
        depths.put(start,0);queue.add(new AccessNode(start,0,lower.applyAsInt(start)));
        while(!queue.isEmpty()&&!reader.exhausted){
            var node=queue.remove();var point=node.point();
            if(node.depth()!=depths.get(point)||!expanded.add(point))continue;
            var lot=reader.lot(new ChunkPos(point.x()>>4,point.z()>>4));
            if(lot!=null&&lot.road()){
                var columns=new ArrayList<NativeParkingEndpoint.Column>();
                for(var cursor=point;cursor!=null;cursor=parents.get(cursor))columns.add(reader.read(cursor.x(),cursor.z()));
                Collections.reverse(columns);return columns;
            }
            for(var d:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                var next=new Point(point.x()+d.getStepX(),point.z()+d.getStepZ());int depth=node.depth()+1,remaining=lower.applyAsInt(next);
                if(depth+remaining>=NativeStorefrontEndpoint.MAX_CONNECTOR||depth>=depths.getOrDefault(next,Integer.MAX_VALUE))continue;
                var column=reader.read(next.x(),next.z());if(reader.exhausted)break;
                if(column==null||Math.abs(column.surface16()-reader.read(point.x(),point.z()).surface16())>16)continue;
                depths.put(next,depth);parents.put(next,point);queue.add(new AccessNode(next,depth,remaining));
            }
        }
        return null;
    }
    private static NativeStorefrontEndpoint.PlazaAccess plazaReceipt(Reader reader,List<NativeParkingEndpoint.Column> columns){
        var lots=new LinkedHashMap<ChunkPos,NativeStorefrontEndpoint.AccessLot>();var end=columns.getLast();
        var road=reader.lot(new ChunkPos(end.x()>>4,end.z()>>4));if(road==null||!road.road())return null;
        for(var column:columns){
            var cp=new ChunkPos(column.x()>>4,column.z()>>4);if(cp.equals(reader.b.lot.chunk())||cp.equals(road.chunk()))continue;
            var lot=reader.lot(cp);if(lot==null||!reader.b.provider.nativePlazaLot(lot))return null;
            lots.putIfAbsent(cp,new NativeStorefrontEndpoint.AccessLot(cp.x,cp.z,lot.id()));
        }
        if(lots.isEmpty()||lots.size()>2)return null;
        return new NativeStorefrontEndpoint.PlazaAccess(reader.plazaVersion,List.copyOf(lots.values()),new NativeStorefrontEndpoint.AccessLot(road.chunk().x,road.chunk().z,road.id()));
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
        return roofed(level,door.relative(outward.getOpposite()));
    }
    private static boolean roofed(ServerLevel level,BlockPos feet){
        for(int dy=2;dy<=8;dy++)if(fullDry(level,feet.above(dy)))return true;
        return false;
    }
    /** Same-floor accessibility is observed through the original interior,
     * without reading furnace contents or accepting remote/upper-floor blocks.
     * A saved qualifier keeps its exact three stations even if more are added. */
    private static NativeStorefrontEndpoint.Workshop workshop(ServerLevel level,Bound b,NativeStorefrontEndpoint endpoint,
            NativeStorefrontEndpoint.Workshop expected){
        var reader=new Reader(level,b,256,endpoint.door().getY());var floor=endpoint.footprint();
        var start=new Point(endpoint.inside().x(),endpoint.inside().z());
        var queue=new ArrayDeque<Point>();var seen=new HashSet<Point>();
        var found=new NativeStorefrontEndpoint.Station[3];
        queue.add(start);seen.add(start);
        while(!queue.isEmpty()){
            var point=queue.removeFirst();
            for(var direction:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                var next=new Point(point.x()+direction.getStepX(),point.z()+direction.getStepZ());
                if(!floor.contains(next.x(),next.z()))continue;
                var at=new BlockPos(next.x(),endpoint.door().getY(),next.z());
                var station=station(level,at);
                if(station!=null){
                    int index=station.block().equals("minecraft:crafting_table")?0:station.block().equals("minecraft:furnace")?1:2;
                    if(found[index]==null&&(expected==null||station.equals(expected.stations().get(index))))found[index]=station;
                    continue;
                }
                if(seen.contains(next))continue;
                var column=reader.read(next.x(),next.z());
                if(column==null||column.surface16()!=endpoint.door().getY()*16||!roofed(level,at))continue;
                seen.add(next);queue.addLast(next);
            }
            if(found[0]!=null&&found[1]!=null&&found[2]!=null)
                return new NativeStorefrontEndpoint.Workshop(1,found[0],found[1],found[2]);
        }
        return null;
    }
    private static NativeStorefrontEndpoint.Station station(ServerLevel level,BlockPos at){
        var chunk=loaded(level,at.getX()>>4,at.getZ()>>4);if(chunk==null)return null;
        var state=chunk.getBlockState(at);
        if(!(state.is(Blocks.CRAFTING_TABLE)||state.is(Blocks.FURNACE)||state.is(Blocks.ANVIL)
                ||state.is(Blocks.CHIPPED_ANVIL)||state.is(Blocks.DAMAGED_ANVIL))
                ||!state.getFluidState().isEmpty()||!fullDry(level,at.below())||!chunk.getBlockState(at.above()).isAir()||!roofed(level,at))return null;
        var physical=new StringBuilder("native_workshop_station_v1\n").append(at.asLong()).append('\n');
        append(physical,chunk.getBlockState(at.below()));
        // Furnace activity does not change its physical identity. No block
        // entity, inventory, recipe, fuel, elapsed timer or output is adopted.
        append(physical,state.is(Blocks.FURNACE)?state.setValue(BlockStateProperties.LIT,false):state);
        append(physical,chunk.getBlockState(at.above()));
        return new NativeStorefrontEndpoint.Station(at,BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),InfrastructurePlan.hash(physical.toString()));
    }
    private static NativeBuildingUse buildingUse(ServerLevel level,Bound b,BlockPos door,NativeParkingEndpoint.Column inside,
            FacilityKind kind,NativeBuildingUse expected){
        var reader=new Reader(level,b,256,door.getY());var cp=b.lot.chunk();
        var floor=new InfrastructurePlan.Footprint(cp.getMinBlockX(),cp.getMinBlockZ(),cp.getMaxBlockX(),cp.getMaxBlockZ());
        var queue=new ArrayDeque<Point>();var seen=new HashSet<Point>();var start=new Point(inside.x(),inside.z());queue.add(start);seen.add(start);
        var beds=new LinkedHashSet<NativeBuildingUse.Bed>();NativeBuildingUse.Fixture lectern=null,bell=null;
        while(!queue.isEmpty()){
            var point=queue.removeFirst();
            for(var direction:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                var next=new Point(point.x()+direction.getStepX(),point.z()+direction.getStepZ());if(!floor.contains(next.x(),next.z()))continue;
                var at=new BlockPos(next.x(),door.getY(),next.z());
                if(kind==FacilityKind.HOUSE){
                    var bed=bed(level,at,floor);
                    if(bed!=null){if(expected==null||expected instanceof NativeBuildingUse.Home home&&home.beds().contains(bed))beds.add(bed);continue;}
                }else{
                    var fixture=civicFixture(level,at);
                    if(fixture!=null){
                        var police=expected instanceof NativeBuildingUse.Police p?p:null;
                        if(fixture.block().equals("minecraft:lectern")&&lectern==null&&(police==null||police.lectern().equals(fixture)))lectern=fixture;
                        if(fixture.block().equals("minecraft:bell")&&bell==null&&(police==null||police.bell().equals(fixture)))bell=fixture;
                        continue;
                    }
                }
                if(seen.contains(next))continue;var column=reader.read(next.x(),next.z());
                if(column==null||column.surface16()!=door.getY()*16||!roofed(level,at))continue;seen.add(next);queue.addLast(next);
            }
            if(kind==FacilityKind.HOUSE&&beds.size()>=2)return new NativeBuildingUse.Home(1,b.lot.interior(),beds.stream().limit(2).toList());
            if(kind==FacilityKind.POLICE&&lectern!=null&&bell!=null)return new NativeBuildingUse.Police(1,b.lot.interior(),lectern,bell);
        }
        return null;
    }
    private static NativeBuildingUse.Bed bed(ServerLevel level,BlockPos at,InfrastructurePlan.Footprint floor){
        var chunk=loaded(level,at.getX()>>4,at.getZ()>>4);if(chunk==null)return null;var state=chunk.getBlockState(at);
        if(!(state.getBlock() instanceof BedBlock)||!NativeBuildingUse.bedBlock(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()))return null;
        var facing=state.getValue(BedBlock.FACING);var head=state.getValue(BedBlock.PART)==BedPart.HEAD?at:at.relative(facing);var foot=head.relative(facing.getOpposite());
        if(!floor.contains(head.getX(),head.getZ())||!floor.contains(foot.getX(),foot.getZ()))return null;
        var h=chunk.getBlockState(head);var f=chunk.getBlockState(foot);
        if(!h.is(state.getBlock())||!f.is(state.getBlock())||h.getValue(BedBlock.PART)!=BedPart.HEAD||f.getValue(BedBlock.PART)!=BedPart.FOOT
                ||h.getValue(BedBlock.FACING)!=facing||f.getValue(BedBlock.FACING)!=facing||!fixtureSupport(level,head)||!fixtureSupport(level,foot))return null;
        return new NativeBuildingUse.Bed(fixture(level,head,h.setValue(BedBlock.OCCUPIED,false)),fixture(level,foot,f.setValue(BedBlock.OCCUPIED,false)),facing);
    }
    private static NativeBuildingUse.Fixture civicFixture(ServerLevel level,BlockPos at){
        var chunk=loaded(level,at.getX()>>4,at.getZ()>>4);if(chunk==null)return null;var state=chunk.getBlockState(at);
        if(!(state.is(Blocks.LECTERN)||state.is(Blocks.BELL))||!fixtureSupport(level,at))return null;
        if(state.is(Blocks.LECTERN))state=state.setValue(LecternBlock.HAS_BOOK,false);
        if(state.hasProperty(BlockStateProperties.POWERED))state=state.setValue(BlockStateProperties.POWERED,false);
        return fixture(level,at,state);
    }
    private static boolean fixtureSupport(ServerLevel level,BlockPos at){
        var chunk=loaded(level,at.getX()>>4,at.getZ()>>4);return chunk!=null&&chunk.getBlockState(at).getFluidState().isEmpty()
                &&fullDry(level,at.below())&&chunk.getBlockState(at.above()).isAir()&&roofed(level,at);
    }
    private static NativeBuildingUse.Fixture fixture(ServerLevel level,BlockPos at,BlockState stable){
        var chunk=loaded(level,at.getX()>>4,at.getZ()>>4);if(chunk==null)throw new IllegalStateException("Original native fixture unloaded");
        var physical=new StringBuilder("native_building_fixture_v1\n").append(at.asLong()).append('\n');
        append(physical,chunk.getBlockState(at.below()));append(physical,stable);append(physical,chunk.getBlockState(at.above()));
        return new NativeBuildingUse.Fixture(at,BuiltInRegistries.BLOCK.getKey(stable.getBlock()).toString(),InfrastructurePlan.hash(physical.toString()));
    }
    private static boolean fullDry(ServerLevel level,BlockPos at){
        var chunk=loaded(level,at.getX()>>4,at.getZ()>>4);if(chunk==null)return false;
        var state=chunk.getBlockState(at);return !state.hasBlockEntity()&&state.getFluidState().isEmpty()&&state.isCollisionShapeFullBlock(chunk,at);
    }
    private static final class Reader{
        final ServerLevel level;final Bound b;final int maximum,feetY;boolean exhausted;
        final java.util.function.Predicate<BlockState> streetMaterials,plazaMaterials;
        final boolean plaza;final int plazaVersion;final NativeStorefrontEndpoint.PlazaAccess expected;
        final Map<ChunkPos,Optional<CityGenerationProvider.Lot>> metadata=new HashMap<>();
        final Map<Point,Optional<NativeParkingEndpoint.Column>> cache=new HashMap<>();
        Reader(ServerLevel level,Bound b,int maximum,int feetY){this(level,b,maximum,feetY,false,null);}
        Reader(ServerLevel level,Bound b,int maximum,int feetY,boolean plaza,NativeStorefrontEndpoint.PlazaAccess expected){
            this.level=level;this.b=b;this.maximum=maximum;this.feetY=feetY;this.plaza=plaza;this.expected=expected;
            // An existing entry retains its original version; registration
            // replay must never silently upgrade its physical receipt.
            plazaVersion=!plaza?0:expected!=null?expected.version():InfrastructureServer.planFor(level).stream()
                    .flatMap(plan->plan.facilities().stream()).filter(f->f.nativeStorefront()&&f.storefront().lotId().equals(b.lot.id())
                        &&f.storefront().plaza()!=null).mapToInt(f->f.storefront().plaza().version()).findFirst().orElse(2);
            streetMaterials=b.provider.nativeParkingAccessMaterials(level,false);plazaMaterials=plaza?b.provider.nativePlazaAccessMaterials(level):state->false;
        }
        CityGenerationProvider.Lot lot(ChunkPos cp){return metadata.computeIfAbsent(cp,c->b.provider.peekLot(level,c)).orElse(null);}
        boolean plazaLot(CityGenerationProvider.Lot lot){
            if(!plaza||!b.provider.nativePlazaLot(lot))return false;
            if(expected!=null&&expected.lots().stream().noneMatch(ref->ref.x()==lot.chunk().x&&ref.z()==lot.chunk().z&&ref.id().equals(lot.id())))return false;
            // No registered building, private plot or commissioned endpoint is
            // converted into a public connector by its paving or lot label.
            return InfrastructureServer.planFor(level).stream().flatMap(plan->plan.facilities().stream())
                    .noneMatch(f->f.footprint().intersects(new InfrastructurePlan.Footprint(lot.chunk().getMinBlockX(),lot.chunk().getMinBlockZ(),lot.chunk().getMaxBlockX(),lot.chunk().getMaxBlockZ()),0));
        }
        NativeParkingEndpoint.Column read(int x,int z){
            var point=new Point(x,z);if(cache.containsKey(point))return cache.get(point).orElse(null);
            if(cache.size()>=maximum){exhausted=true;return null;}
            NativeParkingEndpoint.Column result=null;var cp=new ChunkPos(x>>4,z>>4);
            var chunk=loaded(level,cp.x,cp.z);
            if(chunk!=null&&b.country.bounds().contains(x,z)&&level.getWorldBorder().isWithinBounds(new BlockPos(x,b.lot.streetLevel(),z))
                    &&Math.abs(cp.x-b.lot.chunk().x)+Math.abs(cp.z-b.lot.chunk().z)<=(plaza?3:1)){
                var lot=lot(cp);
                boolean road=lot!=null&&lot.road()&&(expected==null||expected.road().x()==cp.x&&expected.road().z()==cp.z&&expected.road().id().equals(lot.id()));
                if(lot!=null&&cp.equals(lot.chunk())&&(cp.equals(b.lot.chunk())?lot.equals(b.lot):road||plazaLot(lot))){
                    result=pedestrianColumn(chunk,x,z,feetY,lot.id(),state->cp.equals(b.lot.chunk())||(lot.road()?streetMaterials:plazaMaterials).test(state),
                            plazaVersion==2&&!cp.equals(b.lot.chunk()));
                }
            }
            cache.put(point,Optional.ofNullable(result));return result;
        }
    }
    /** Physical subroutine only. Reader retains every loaded native identity,
     * country, material and column-count gate before admitting a column. */
    static NativeParkingEndpoint.Column pedestrianColumn(BlockGetter chunk,int x,int z,int feetY,String lotId,
            java.util.function.Predicate<BlockState> material){
        return pedestrianColumn(chunk,x,z,feetY,lotId,material,false);
    }
    static NativeParkingEndpoint.Column pedestrianColumn(BlockGetter chunk,int x,int z,int feetY,String lotId,
            java.util.function.Predicate<BlockState> material,boolean coveredSoil){
        NativeParkingEndpoint.Column result=null;
        // Preserve both original flat scans, choices, break behavior and
        // receipt bytes before considering any newly supported stair shape.
        for(int pass=0;pass<2&&result==null;pass++){
            int firstY=pass==0?feetY-1:feetY,lastY=pass==0?feetY-4:feetY;
            for(int y=Math.min(chunk.getMaxBuildHeight()-3,firstY);y>=Math.max(chunk.getMinBuildHeight()+1,lastY);y--){
                var at=new BlockPos(x,y,z);var state=chunk.getBlockState(at);
                if(state.isAir())continue;
                if(state.hasBlockEntity()||!state.getFluidState().isEmpty())break;
                if(!material.test(state))continue;
                var boxes=state.getCollisionShape(chunk,at).toAabbs();if(boxes.size()!=1)continue;var shape=boxes.getFirst();
                int top=(int)Math.round(shape.maxY*16);
                if(shape.minX!=0||shape.minY!=0||shape.minZ!=0||shape.maxX!=1||shape.maxZ!=1||top<1||top>16||Math.abs(shape.maxY-top/16.0)>1e-7)continue;
                // A complete native floor over a basement is valid
                // pedestrian support; do not demand two solid layers.
                var feet=chunk.getBlockState(at.above());
                // Only a single vanilla snow layer with genuinely empty native
                // collision may share the original full-height floor cell.
                // Keep head clearance, floor material and all other geometry gates.
                boolean harmlessSnow=top==16&&feet.is(Blocks.SNOW)
                        &&feet.getValue(SnowLayerBlock.LAYERS)==1&&!feet.hasBlockEntity()
                        &&feet.getFluidState().isEmpty()&&feet.getCollisionShape(chunk,at.above()).isEmpty();
                if((!feet.isAir()&&!harmlessSnow)||!chunk.getBlockState(at.above(2)).isAir())continue;
                var s=new StringBuilder("native_storefront_column_v1\n").append(lotId).append('\n');
                // A transient collision-free snow layer is equivalent to ordinary
                // air here, so snowfall or melting cannot revoke the same premises.
                for(int dy=-1;dy<=2;dy++){
                    var sample=dy==1&&harmlessSnow?Blocks.AIR.defaultBlockState():chunk.getBlockState(at.above(dy));
                    // Version two public paving only: covered native grass
                    // naturally becomes dirt beneath an unchanged dry slab.
                    // This non-support layer supplies no standing clearance;
                    // every slab/material/fluid/head/geometry gate stays exact.
                    if(coveredSoil&&dy==-1&&state.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
                            &&(sample.is(Blocks.GRASS_BLOCK)||sample.is(Blocks.DIRT)))sample=Blocks.DIRT.defaultBlockState();
                    append(s,sample);
                }
                result=new NativeParkingEndpoint.Column(x,z,y*16+top,InfrastructurePlan.hash(s.toString()));break;
            }
        }
        if(result!=null)return result;
        for(int pass=0;pass<2;pass++){
            int firstY=pass==0?feetY-1:feetY,lastY=pass==0?feetY-4:feetY;
            for(int y=Math.min(chunk.getMaxBuildHeight()-3,firstY);y>=Math.max(chunk.getMinBuildHeight()+1,lastY);y--){
                var at=new BlockPos(x,y,z);var state=chunk.getBlockState(at);
                if(state.isAir())continue;
                if(state.hasBlockEntity()||!state.getFluidState().isEmpty())break;
                if(!material.test(state))continue;
                var surface=NativePedestrianSupport.straightStairSurface16(chunk,at);if(surface.isEmpty())continue;
                var s=new StringBuilder("native_storefront_stair_column_v1\n").append(lotId).append('\n');
                for(int dy=-1;dy<=2;dy++)append(s,chunk.getBlockState(at.above(dy)));
                return new NativeParkingEndpoint.Column(x,z,surface.getAsInt(),InfrastructurePlan.hash(s.toString()));
            }
        }
        return null;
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
