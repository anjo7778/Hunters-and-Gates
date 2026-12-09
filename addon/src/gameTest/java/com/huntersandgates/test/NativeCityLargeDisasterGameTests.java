package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityReconstruction;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Original pre-damage claims and strict owner persistence under a larger
 * actual native explosion. This does not certify material replenishment,
 * an ordinary crew's full reconstruction journey or a process restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeCityLargeDisasterGameTests {
    @GameTest(template="empty",batch="huntersgates_native_large_disaster",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+162)
    public static void largeNativeExplosionsRetainAllDestroyedPublicCellsInOriginalBoundedJobs(GameTestHelper helper)throws Exception{
        var scene=new BlastScene(helper);
        NativeFixtureReadiness.run(helper,"large_native_disaster",()->NativeFixtureReadiness.ready(scene.f.level,scene.chunks,81),
                160,scene::step,scene::close,()->"pulses="+scene.pulse+"/chunks="+scene.chunks.size());
    }
    private static final class BlastScene implements AutoCloseable {
        final GameTestHelper helper;final NativeSocietyCityLifeGameTests.Fixture f;
        final Set<Long> chunks=new HashSet<>(),ownedTickets=new HashSet<>();
        final Map<CityLifeState.Position,String> original=new HashMap<>();
        final List<BlockPos> cells=new ArrayList<>();int pulse;long money;boolean authored,closed;
        BlastScene(GameTestHelper helper)throws Exception{
            this.helper=helper;f=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            try{
                var box=f.workshop.footprint();
                for(int x=box.minX()>>4;x<=box.maxX()>>4;x++)for(int z=box.minZ()>>4;z<=box.maxZ()>>4;z++){
                    long key=ChunkPos.asLong(x,z);chunks.add(key);
                    if(!f.level.getForcedChunks().contains(key)){f.level.setChunkForced(x,z,true);ownedTickets.add(key);}
                }
            }catch(RuntimeException|Error failure){close();throw failure;}
        }
        void step(){
            var box=f.workshop.footprint();int y=f.workshop.groundY()+1;
            if(!authored){
                for(int x=box.minX();x<=box.maxX();x++)for(int z=box.minZ();z<=box.maxZ();z++){
                    var p=new BlockPos(x,y,z);f.level.setBlock(p,Blocks.GLASS.defaultBlockState(),2);this.cells.add(p);
                }
                for(int x=box.minX();x<=box.maxX();x++)for(int z=box.minZ();z<=box.maxZ();z++)
                    for(int height=f.workshop.minimumY();height<=f.workshop.maximumY();height++){
                        var p=new BlockPos(x,height,z);var state=f.level.getBlockState(p);
                        if(!state.isAir()&&state.getFluidState().isEmpty()&&!state.hasBlockEntity())
                            original.put(new CityLifeState.Position(x,height,z),BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
                    }
                helper.assertTrue(this.cells.size()==1024&&f.state.repairs().isEmpty(),"Declared public glass scene has no previous repair claims");
                money=f.state.totalGold();authored=true;
            }
            if(pulse<4){
                // Four actual pulses on successive native ticks form the
                // larger disaster. Do not change native explosion policy,
                // mutation budgets, the job codec or any existing deadline.
                int[][] centers={{8,8},{24,8},{8,24},{24,24}};var at=centers[pulse++];
                f.level.explode(null,box.minX()+at[0],y+.5,box.minZ()+at[1],18,Level.ExplosionInteraction.BLOCK);return;
            }
            var missing=this.cells.stream().filter(p->f.level.getBlockState(p).isAir()).toList();
            helper.assertTrue(missing.size()>512,"Real native blasts must destroy more than the old observation bound: "+missing.size());
            var positions=new HashSet<CityLifeState.Position>();int records=0;
            for(var job:f.state.repairs()){
                helper.assertTrue(job.facility().equals(f.workshop.id())&&job.blocks().size()<=128&&job.cursor()==0&&job.restored()==0,
                        "Large damage retains original bounded unpaid jobs, not a synthetic completion receipt");
                for(var block:job.blocks()){
                    helper.assertTrue(block.block().equals(original.get(block.position()))&&positions.add(block.position()),"The actual pre-damage public block is recorded once per position");records++;
                }
            }
            helper.assertTrue(records>512&&missing.stream().allMatch(p->positions.contains(new CityLifeState.Position(p.getX(),p.getY(),p.getZ())))
                    &&f.state.totalGold()==money,"Every actually destroyed declared cell has its pre-damage claim without payment or stock fabrication");
            var encoded=CityLifeCodec.encode(f.state);var decoded=CityLifeCodec.decode(encoded);
            helper.assertTrue(CityLifeCodec.encode(decoded).equals(encoded),"The original strict owner codec preserves all larger-disaster jobs unchanged");
            int count=f.state.repairs().size();CityReconstruction.observe(f.level,missing);
            helper.assertTrue(f.state.repairs().size()==count&&CityLifeCodec.encode(f.state).equals(encoded),"A repeated observation of the real crater cannot duplicate claims or money");
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_LARGE_DISASTER pulses={} destroyed_glass={} original_records={} jobs={}",pulse,missing.size(),records,count);
            close();helper.succeed();
        }
        @Override public void close(){if(closed)return;closed=true;
            for(long key:ownedTickets)f.level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);f.close();}
    }

    @GameTest(template="empty",batch="huntersgates_native_large_disaster_adapter",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+162)
    public static void largeObservationAdapterPreservesHistoricalLimitAndJournalExclusion(GameTestHelper helper)throws Exception{
        var scene=new BlastScene(helper);
        NativeFixtureReadiness.run(helper,"large_observation_adapter",()->NativeFixtureReadiness.ready(scene.f.level,scene.chunks,81),160,()->{
            var input=new ArrayList<BlockPos>();var box=scene.f.workshop.footprint();
            for(int x=box.minX();x<=box.maxX();x++)for(int z=box.minZ();z<=box.maxZ();z++)input.add(new BlockPos(x,81,z));
            var before=List.copyOf(input);var claimed=input.getFirst();
            var historical=com.huntersandgates.destruction.DestructionCityBridge.legacyObservationCandidates(scene.f.level,input,claimed::equals);
            var current=com.huntersandgates.destruction.DestructionCityBridge.legacyObservationCandidates(scene.f.level,input,claimed::equals,CityReconstruction.MAX_OBSERVATION_POSITIONS);
            helper.assertTrue(historical.size()==511&&current.size()==1023&&!historical.contains(claimed)&&!current.contains(claimed)
                    &&input.equals(before),"The original 512-position contract remains exact; larger observation still excludes journal claims without changing the native explosion list");
            boolean rejected=false;try{com.huntersandgates.destruction.DestructionCityBridge.legacyObservationCandidates(scene.f.level,input,p->false,65_537);}
            catch(IllegalArgumentException expected){rejected=true;}
            helper.assertTrue(rejected,"An unbounded observation cannot bypass the explicit admission limit");
            scene.close();helper.succeed();
        },scene::close,()->"chunks="+scene.chunks.size());
    }

    @GameTest(template="empty",batch="huntersgates_native_large_disaster_slots",timeoutTicks=160)
    public static void largeObservationReservesOriginalJobSlotsAcrossInterleavedFacilities(GameTestHelper helper)throws Exception{
        try(var f=new NativeSocietyCityLifeGameTests.Fixture(helper,true)){
            var a=new ArrayList<BlockPos>();var b=new ArrayList<BlockPos>();
            for(int x=f.workshop.footprint().minX();x<=f.workshop.footprint().maxX();x++)
                for(int z=f.workshop.footprint().minZ();z<=f.workshop.footprint().maxZ();z++){
                    var p=new BlockPos(x,f.workshop.groundY()+1,z);f.level.setBlock(p,Blocks.GLASS.defaultBlockState(),2);a.add(p);
                }
            for(int i=0;i<10;i++){
                var p=new BlockPos(f.hospital.footprint().minX()+i,f.hospital.groundY()+1,f.hospital.footprint().minZ()+2);
                f.level.setBlock(p,Blocks.GLASS.defaultBlockState(),2);b.add(p);
            }
            for(int i=0;i<254;i++)CityReconstruction.observe(f.level,List.of(a.get(i)));
            helper.assertTrue(f.state.repairs().size()==254,"The declared backlog uses original single-cell public claims");
            var input=new ArrayList<BlockPos>(a.subList(254,382));input.add(b.getFirst());
            input.addAll(a.subList(382,a.size()));input.addAll(b.subList(1,b.size()));input.addAll(input.subList(0,32));
            CityReconstruction.observe(f.level,input);
            helper.assertTrue(f.state.repairs().size()==256&&f.state.repairs().stream().mapToInt(j->j.blocks().size()).sum()==254+128+10,
                    "Two remaining original slots retain one full workshop batch and the interleaved hospital batch, without overcommit or duplicate positions");
            var encoded=CityLifeCodec.encode(f.state);
            helper.assertTrue(CityLifeCodec.encode(CityLifeCodec.decode(encoded)).equals(encoded),"A full original job registry remains strict and restart-decodable");
        }
        helper.succeed();
    }
}
