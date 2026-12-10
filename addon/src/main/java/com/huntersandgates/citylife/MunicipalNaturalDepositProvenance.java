package com.huntersandgates.citylife;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.mojang.serialization.Codec;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Observe only completed original native FEATURES. Never requests a chunk,
 * places a block, initializes an economic owner or retrofits a loaded world. */
public final class MunicipalNaturalDepositProvenance {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> CENSUS=ATTACHMENTS.register("municipal_natural_deposit_census",
            ()->AttachmentType.builder(()->"").serialize(Codec.STRING).build());
    private MunicipalNaturalDepositProvenance(){}
    public static boolean captures(ServerLevel level){
        return level!=null&&level.dimension().equals(Level.OVERWORLD)&&ModList.get().isLoaded("hunter_society")
                &&WorldCityServer.usesNativeProvider(level)&&RoadConstructionServer.planFor(level).isPresent()
                &&InfrastructureServer.planFor(level).filter(p->!p.nativePlan()).isPresent();
    }
    /** The same immutable original reservation owners used by native building
     * protection. Unknown/incomplete owners deny extraction/capture. */
    static boolean wilderness(ServerLevel level,int x,int z){
        if(!captures(level)||WorldCityServer.cityFactor(level,x,z)>0)return false;
        return FullScope.wilderness(level,x,z);
    }
    private static final class FullScope {
        private static boolean wilderness(ServerLevel level,int x,int z){
            var roads=RoadConstructionServer.planFor(level).orElse(null);var facilities=InfrastructureServer.planFor(level).orElse(null);
            var rail=com.huntersandgates.transport.service.RailInfrastructureServer.planFor(level).orElse(null);
            return roads!=null&&facilities!=null&&rail!=null&&!roads.reservesChunk(x,z)&&!facilities.reservesChunk(x,z)&&!rail.reservesChunk(x,z);
        }
    }
    public static void observeFeatures(ServerLevel level,ChunkAccess chunk){
        var cp=chunk.getPos();
        if(!wilderness(level,cp.x,cp.z)||chunk.hasData(CENSUS)&&!chunk.getData(CENSUS).isEmpty())return;
        var geometry=WorldCityServer.planFor(level).orElseThrow().fingerprint();
        var candidates=new ArrayList<MunicipalNaturalDepositCensus.Cell>();
        var depths=new HashMap<Integer,Integer>();
        // At most28 local columns and224 actual cells. No neighbor lookup,
        // generation request, scan expansion or fabricated ore placement.
        for(int x=2;x<=14;x+=4)for(int z=1;z<15;z+=2){
            int top=Math.min(319,chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z));
            for(int depth=0;depth<8;depth++){
                int y=top-depth;if(y< -64)break;
                var at=new BlockPos(cp.getMinBlockX()+x,y,cp.getMinBlockZ()+z);var state=chunk.getBlockState(at);
                var id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                if(state.getFluidState().isEmpty()&&MunicipalNaturalDepositCensus.BLOCKS.contains(id)){
                    var cell=new MunicipalNaturalDepositCensus.Cell(x,y,z,id);candidates.add(cell);depths.put(cell.key(),depth);
                }
            }
        }
        candidates.sort(Comparator.comparingInt((MunicipalNaturalDepositCensus.Cell c)->c.block().endsWith("_ore")?0:1)
                .thenComparingInt(c->depths.get(c.key())).thenComparingInt(MunicipalNaturalDepositCensus.Cell::key));
        var selected=candidates.stream().limit(MunicipalNaturalDepositLedger.MAX_CELLS)
                .sorted(Comparator.comparingInt(MunicipalNaturalDepositCensus.Cell::key)).toList();
        var census=new MunicipalNaturalDepositCensus(level.getSeed(),geometry,cp.x,cp.z,selected,MunicipalNaturalDepositCensus.mask(selected.size()));
        // Keep the original224 discovery block reads. New prospective
        // access uses at most32 additional actual block reads (<=256total),
        // one original ore-or-stone target and at most24 cheap same-chunk heightmap
        // nominations. It never retries another block-capture corridor.
        var target=candidates.stream().filter(c->c.block().endsWith("iron_ore")||c.block().endsWith("coal_ore"))
                .min(Comparator.comparingInt((MunicipalNaturalDepositCensus.Cell c)->c.block().endsWith("iron_ore")?0:1)
                        .thenComparingInt(c->depths.get(c.key())).thenComparingInt(MunicipalNaturalDepositCensus.Cell::key))
                .orElseGet(()->candidates.stream().filter(c->c.block().equals("minecraft:stone"))
                        .min(Comparator.comparingInt((MunicipalNaturalDepositCensus.Cell c)->depths.get(c.key()))
                                .thenComparingInt(MunicipalNaturalDepositCensus.Cell::key)).orElse(null));
        if(target!=null){var stair=stairAccess(level,chunk,geometry,target);if(stair.isPresent())census=stair.get();}
        chunk.setData(CENSUS,census.encode());chunk.setUnsaved(true);
    }
    private static Optional<MunicipalNaturalDepositCensus> stairAccess(ServerLevel level,ChunkAccess chunk,String geometry,
                                                                      MunicipalNaturalDepositCensus.Cell resource){
        var cp=chunk.getPos();List<MunicipalNaturalDepositCensus.Position> access=null;
        // The nearest real same-chunk mouth wins. These24heightmap lookups
        // are immutable terrain metadata, not new world/chunk observations.
        for(int depth=0;depth<=5&&access==null;depth++)for(var direction:List.of(net.minecraft.core.Direction.NORTH,
                net.minecraft.core.Direction.EAST,net.minecraft.core.Direction.SOUTH,net.minecraft.core.Direction.WEST)){
            int x=resource.x()-direction.getStepX()*(depth+1),z=resource.z()-direction.getStepZ()*(depth+1),y=resource.y()+depth;
            if(x<1||x>14||z<1||z>14||y< -63||y>316)continue;
            if(chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z)+1!=y)continue;
            var route=new ArrayList<MunicipalNaturalDepositCensus.Position>();
            for(int n=0;n<=depth;n++)route.add(new MunicipalNaturalDepositCensus.Position(x+direction.getStepX()*n,y-n,z+direction.getStepZ()*n));
            access=List.copyOf(route);break;
        }
        if(access==null)return Optional.empty();
        var cells=new ArrayList<MunicipalNaturalDepositCensus.Cell>();var seen=new HashSet<Integer>();
        for(int n=0;n<access.size();n++){
            var node=access.get(n);var floor=new BlockPos(cp.getMinBlockX()+node.x(),node.y()-1,cp.getMinBlockZ()+node.z());
            var support=chunk.getBlockState(floor);var id=BuiltInRegistries.BLOCK.getKey(support.getBlock()).toString();
            if(!support.getFluidState().isEmpty()||support.hasBlockEntity()
                    ||!MunicipalNaturalDepositCensus.BLOCKS.contains(id)&&!MunicipalNaturalDepositCensus.SOILS.contains(id)
                    ||!support.isCollisionShapeFullBlock(chunk,floor))return Optional.empty();
            if(!captureStairCell(support,new MunicipalNaturalDepositCensus.Position(node.x(),node.y()-1,node.z()),cells,seen))return Optional.empty();
            for(var point:List.of(node.above().above().above(),node.above().above(),node.above(),node)){
                var at=new BlockPos(cp.getMinBlockX()+point.x(),point.y(),cp.getMinBlockZ()+point.z());var state=chunk.getBlockState(at);
                if(n==0&&point.y()<=node.y()+2&&!state.isAir())return Optional.empty();
                if(!captureStairCell(state,point,cells,seen))return Optional.empty();
            }
        }
        // Every support, route ceiling and this resource cap are immutable original
        // overhead authority for the existing safety guard, never planned
        // clearance or mineable output. Six nodes*five reads+twoore/cap
        // reads is at most32, retaining the original extra32read ceiling.
        for(var point:List.of(resource.position(),resource.position().above())){
            var state=chunk.getBlockState(new BlockPos(cp.getMinBlockX()+point.x(),point.y(),cp.getMinBlockZ()+point.z()));
            if(!captureStairCell(state,point,cells,seen))return Optional.empty();
        }
        if(cells.stream().noneMatch(c->c.equals(resource)))return Optional.empty();
        cells.sort(Comparator.comparingInt(MunicipalNaturalDepositCensus.Cell::key));
        long live=MunicipalNaturalDepositCensus.mask(cells.size());
        return Optional.of(resource.block().equals("minecraft:stone")
                ?MunicipalNaturalDepositCensus.stoneStairQuarry(level.getSeed(),geometry,cp.x,cp.z,cells,live,resource.position(),access)
                :MunicipalNaturalDepositCensus.stairQuarry(level.getSeed(),geometry,cp.x,cp.z,cells,live,resource.position(),access));
    }
    private static boolean captureStairCell(BlockState state,MunicipalNaturalDepositCensus.Position point,
                                            List<MunicipalNaturalDepositCensus.Cell> cells,Set<Integer> seen){
        if(state.isAir())return true;
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if(!state.getFluidState().isEmpty()||state.hasBlockEntity()||id.endsWith("copper_ore")
                ||!MunicipalNaturalDepositCensus.BLOCKS.contains(id)&&!MunicipalNaturalDepositCensus.SOILS.contains(id))return false;
        var cell=new MunicipalNaturalDepositCensus.Cell(point.x(),point.y(),point.z(),id);
        if(seen.add(cell.key()))cells.add(cell);return cells.size()<=MunicipalNaturalDepositLedger.MAX_CELLS;
    }
    static Optional<MunicipalNaturalDepositCensus> original(ServerLevel level,ChunkAccess chunk){
        if(level==null||chunk==null||!chunk.hasData(CENSUS))return Optional.empty();
        var geometry=WorldCityServer.planFor(level).orElse(null);if(geometry==null)return Optional.empty();
        var cp=chunk.getPos();return MunicipalNaturalDepositCensus.decode(chunk.getData(CENSUS),level.getSeed(),geometry.fingerprint(),cp.x,cp.z);
    }
    /** Detached immutable read-only diagnostics. These values confer no
     * extraction authority; the original chunk and city owner are rechecked
     * internally by every managed extraction. Never loads a chunk or owner. */
    public record ObservedCell(int x,int y,int z,String block){}
    public record Observation(int x,int z,String raw,String fingerprint,List<ObservedCell> cells,long liveMask){
        public Observation{cells=List.copyOf(cells);}
        public boolean live(int index){return index>=0&&index<cells.size()&&(liveMask&(1L<<index))!=0;}
    }
    public static Optional<Observation> observeExisting(ServerLevel level,ChunkAccess chunk){
        return original(level,chunk).map(value->{
            long mask=0;for(int i=0;i<value.cells().size();i++)if(value.live(i))mask|=1L<<i;
            return new Observation(value.x(),value.z(),value.encode(),value.fingerprint(),value.cells().stream()
                    .map(c->new ObservedCell(c.x(),c.y(),c.z(),c.block())).toList(),mask);
        });
    }
    public static boolean unreservedWilderness(ServerLevel level,int x,int z){return wilderness(level,x,z);}
    /** Observe an exact bit already held by a live or independently decoded
     * original city. Capacity refusal or a mismatched census is not retirement. */
    public static boolean retiredIn(CityLifeState city,Observation original,int index){
        if(city==null||original==null||index<0||index>=original.cells().size())return false;
        return city.naturalDeposits.chunks().stream().anyMatch(c->c.x()==original.x()&&c.z()==original.z()
                &&c.census().equals(original.fingerprint())&&c.cells()==original.cells().size()&&(c.retired()&(1L<<index))!=0);
    }
    /** Mutation only retires an original witness. Failure may conservatively
     * retire a cell; it never credits stock, tool wear, wages or another owner. */
    public static void beforeMutation(ServerLevel level,ChunkAccess chunk,BlockPos at,BlockState previous,BlockState next){
        if(!level.getServer().isSameThread()||previous.equals(next)||!chunk.hasData(CENSUS))return;
        var census=original(level,chunk).orElse(null);if(census==null)return;
        String block=BuiltInRegistries.BLOCK.getKey(previous.getBlock()).toString();
        for(int i=0;i<census.cells().size();i++){
            var cell=census.cells().get(i);
            if(census.live(i)&&cell.x()==(at.getX()&15)&&cell.z()==(at.getZ()&15)&&cell.y()==at.getY()&&cell.block().equals(block)){
                chunk.setData(CENSUS,census.retire(i).encode());chunk.setUnsaved(true);
                if(ModList.get().isLoaded("hunter_society"))NativeOwner.retire(level,census,i);
                return;
            }
        }
    }
    private static final class NativeOwner {
        private static void retire(ServerLevel level,MunicipalNaturalDepositCensus census,int index){
            var state=com.huntersandgates.society.SocietyServices.publishedCityState(level.getServer()).orElse(null);
            var plan=InfrastructureServer.planFor(level).orElse(null);
            if(state==null||plan==null||!state.infrastructureFingerprint().equals(plan.fingerprint()))return;
            // External native mutations have no regional credit to settle.
            // The chunk witness is already retired; preserve the original
            // combined domain budget before appending an optional witness.
            try{if(CityLifeCodec.encode(state).getBytes(java.nio.charset.StandardCharsets.UTF_8).length>CityLifeCodec.MAX_BYTES-1024)return;}
            catch(IllegalStateException unavailable){return;}
            if(state.naturalDeposits.retire(census.x(),census.z(),census.fingerprint(),census.cells().size(),index)){
                state.changed();com.huntersandgates.society.SocietyServices.changed(level.getServer());
            }
        }
    }
}
