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
        // The original224-cell discovery remains unchanged. One extra
        // original2x2x8 face (at most32 block reads,256 total) witnesses the
        // overburden needed for real finite excavation. This prospective
        // capture owns no loot and never rewrites an initialized old census.
        var target=candidates.stream().filter(c->c.block().endsWith("iron_ore")||c.block().endsWith("coal_ore"))
                .min(Comparator.comparingInt((MunicipalNaturalDepositCensus.Cell c)->c.block().endsWith("iron_ore")?0:c.block().endsWith("coal_ore")?1:2)
                        .thenComparingInt(c->depths.get(c.key())).thenComparingInt(MunicipalNaturalDepositCensus.Cell::key)).orElse(null);
        if(target!=null){
            int left=Math.clamp(target.x(),1,13),front=Math.clamp(target.z(),1,13),top=target.y();
            for(int x=left;x<=left+1;x++)for(int z=front;z<=front+1;z++)top=Math.max(top,Math.min(319,chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z)));
            if(top-target.y()<=7){
                var face=new ArrayList<MunicipalNaturalDepositCensus.Cell>();boolean allowed=true;
                for(int y=target.y();y<=top;y++)for(int z=front;z<=front+1;z++)for(int x=left;x<=left+1;x++){
                    var state=chunk.getBlockState(new BlockPos(cp.getMinBlockX()+x,y,cp.getMinBlockZ()+z));
                    if(state.isAir())continue;
                    var id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                    if(!state.getFluidState().isEmpty()||state.hasBlockEntity()
                            ||!MunicipalNaturalDepositCensus.BLOCKS.contains(id)&&!MunicipalNaturalDepositCensus.SOILS.contains(id))allowed=false;
                    else face.add(new MunicipalNaturalDepositCensus.Cell(x,y,z,id));
                }
                if(allowed&&face.stream().anyMatch(c->c.equals(target))){
                    face.sort(Comparator.comparingInt(MunicipalNaturalDepositCensus.Cell::key));
                    census=MunicipalNaturalDepositCensus.quarry(level.getSeed(),geometry,cp.x,cp.z,face,MunicipalNaturalDepositCensus.mask(face.size()));
                }
            }
        }
        chunk.setData(CENSUS,census.encode());chunk.setUnsaved(true);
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
