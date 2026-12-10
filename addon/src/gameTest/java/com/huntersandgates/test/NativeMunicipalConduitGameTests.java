package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.*;

/** Original native ProtoChunk construction components, not commissioned
 * source/meter connections, generated network operation or restart acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMunicipalConduitGameTests {
    record Fixture(InfrastructurePlan infrastructure,RoadConstructionPlan roads,MunicipalConduitGeometry geometry,ChunkPos chunk,RoadNetworkPlan graph,CitySitePlan cities,CountryState countries,CityTerrainSurvey.Result terrain){}
    @GameTest(template="empty",batch="huntersgates_municipal_conduit",timeoutTicks=240)
    public static void nativeConduitsWriteOnlyOriginalOwnChunkRoadCellsAndNeverRetrofit(GameTestHelper h){
        var f=fixture();var chunk=RoadFurnitureGameTests.chunk(h.getLevel(),f.chunk());
        RoadConstruction.build(chunk,f.roads());chunk.setData(RoadConstructionServer.CHUNK_PROOF,f.roads().fingerprint());
        var expected=f.geometry().cellsInChunk(f.chunk().x,f.chunk().z);long before=hash(chunk);
        var built=MunicipalConduitConstruction.build(chunk,f.geometry());
        h.assertTrue(built.electricityCells()>0&&built.waterCells()>0&&built.writes()>0&&built.writes()<=MunicipalConduitConstruction.MAX_WRITES,"Both actual finite native conduit channels were authored");
        for(var cell:expected)h.assertTrue(chunk.getBlockState(cell.position()).equals(MunicipalConduitConstruction.block(cell.channel())),"Every native cell matches its exact saved route/channel coordinate");
        var mask=new HashSet<BlockPos>();for(var cell:expected)mask.add(cell.position());
        var original=RoadFurnitureGameTests.chunk(h.getLevel(),f.chunk());RoadConstruction.build(original,f.roads());
        for(int x=f.chunk().getMinBlockX();x<=f.chunk().getMaxBlockX();x++)for(int z=f.chunk().getMinBlockZ();z<=f.chunk().getMaxBlockZ();z++)for(int y=-64;y<128;y++){
            var pos=new BlockPos(x,y,z);if(!mask.contains(pos))h.assertTrue(chunk.getBlockState(pos).equals(original.getBlockState(pos)),"The native conduit writer changes no other road or terrain block");
        }
        h.assertTrue(before!=hash(chunk)&&MunicipalConduitConstruction.build(chunk,f.geometry()).writes()==0,"Repeated same-feature input is content-idempotent without inventing a second construction");
        long saved=hash(chunk);chunk.setPersistedStatus(ChunkStatus.FEATURES);
        refuse(h,()->MunicipalConduitConstruction.build(chunk,f.geometry()));h.assertTrue(hash(chunk)==saved,"Already generated chunks cannot acquire utility pipes by retrofit");
        var noRoadProof=RoadFurnitureGameTests.chunk(h.getLevel(),f.chunk());long untouched=hash(noRoadProof);
        refuse(h,()->MunicipalConduitConstruction.build(noRoadProof,f.geometry()));h.assertTrue(hash(noRoadProof)==untouched,"Missing original road construction proof denies every write");
        h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_municipal_conduit",timeoutTicks=240)
    public static void nativeConduitPreflightPreservesActualChestBeforeAnyWrite(GameTestHelper h){
        var f=fixture();var chunk=RoadFurnitureGameTests.chunk(h.getLevel(),f.chunk());
        RoadConstruction.build(chunk,f.roads());chunk.setData(RoadConstructionServer.CHUNK_PROOF,f.roads().fingerprint());
        var pos=f.geometry().cellsInChunk(f.chunk().x,f.chunk().z).getLast().position();
        var state=Blocks.CHEST.defaultBlockState();chunk.setBlockState(pos,state,false);var chest=new ChestBlockEntity(pos,state);
        chest.setItem(0,new ItemStack(Items.DIAMOND,3));chunk.setBlockEntity(chest);long before=hash(chunk);
        refuse(h,()->MunicipalConduitConstruction.build(chunk,f.geometry()));
        h.assertTrue(hash(chunk)==before&&chunk.getBlockEntity(pos)==chest&&chest.getItem(0).is(Items.DIAMOND)&&chest.getItem(0).getCount()==3,
                "The original native container, exact inventory and all other own-chunk cells survive complete preflight denial");
        h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_municipal_conduit",timeoutTicks=240)
    public static void nativeConduitExceptionalWriteRestoresOriginalUnpublishedChunk(GameTestHelper h){
        var f=fixture();var level=h.getLevel();var chunk=new FaultChunk(f.chunk(),level);
        chunk.setPersistedStatus(ChunkStatus.CARVERS);
        for(int x=f.chunk().getMinBlockX();x<=f.chunk().getMaxBlockX();x++)for(int z=f.chunk().getMinBlockZ();z<=f.chunk().getMaxBlockZ();z++)chunk.setBlockState(new BlockPos(x,70,z),Blocks.STONE.defaultBlockState(),false);
        RoadConstruction.build(chunk,f.roads());chunk.setData(RoadConstructionServer.CHUNK_PROOF,f.roads().fingerprint());
        var cells=f.geometry().cellsInChunk(f.chunk().x,f.chunk().z);chunk.fail=cells.get(cells.size()/2).position();long before=hash(chunk);
        refuse(h,()->MunicipalConduitConstruction.build(chunk,f.geometry()));
        h.assertTrue(chunk.injected&&hash(chunk)==before,"An exception after an actual native block mutation restores every attempted conduit cell before the failed own chunk is published");
        h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_municipal_conduit_ports",timeoutTicks=240)
    public static void nativeFixtureConduitPortsTouchExactlyTheOriginallyAuthoredSourceAndMeterBlocks(GameTestHelper h){
        var f=fixture();int checked=0;
        for(var facility:f.infrastructure().facilities())if(facility.municipalServices()){
            var branches=MunicipalFacilityConduits.create(f.infrastructure(),f.roads(),facility.id());
            for(var branch:branches.branches()){
                var port=branch.port();var original=ModernFacilityTemplates.block(facility,port.getX(),port.getY(),port.getZ());
                h.assertTrue(original!=null&&(branch.channel()==MunicipalConduitGeometry.Channel.ELECTRICITY?original.is(Blocks.COPPER_BLOCK):original.is(Blocks.IRON_BLOCK)||original.is(Blocks.IRON_BARS)),
                        "Every proposed source/meter branch actually touches its original native authored handoff block");
                h.assertTrue(branch.cells().getFirst().equals(port.below()),"The finite branch joins that exact native hardware by a block face");checked++;
            }
        }
        h.assertTrue(checked>100,"Original complete city groups expose actual additional primary facility ports and all individual source modules");h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_municipal_physical_generation",timeoutTicks=600)
    public static void originalNativeRoadThenFacilityWritersKeepBothCompletePhysicalClinicAndPlantConnections(GameTestHelper h){
        var original=fixture();var infrastructure=original.infrastructure().withMunicipalDistribution();
        var layout=new MunicipalConduitNetworkLayout(infrastructure,original.roads(),original.graph(),original.cities());
        var clinic=infrastructure.facilities().stream().filter(f->f.municipalDistribution()&&f.kind()==FacilityKind.HOSPITAL
                &&layout.connectedReservation(f.id())).findFirst().orElseThrow();
        var government=infrastructure.facility(layout.source(clinic.id()).orElseThrow()).orElseThrow();
        var required=new TreeSet<Integer>();
        for(var channel:MunicipalConduitGeometry.Channel.values()){
            required.addAll(layout.connection(clinic.id(),channel));
            int modules=channel==MunicipalConduitGeometry.Channel.ELECTRICITY?MunicipalPowerFixtures.feeds(government):MunicipalWaterFixtures.cisterns(government);
            for(int module=0;module<modules;module++)required.addAll(layout.sourceModule(government.id(),channel,module));
        }
        var chunks=new TreeMap<Long,List<MunicipalConduitNetworkLayout.Fragment>>();
        for(int index:required){var fragment=layout.fragments().get(index);chunks.computeIfAbsent(fragment.chunk(),ignored->new ArrayList<>()).add(fragment);}
        int checked=0,power=0,water=0;
        for(var entry:chunks.entrySet()){
            var coordinate=new ChunkPos((int)(entry.getKey()>>32),(int)(long)entry.getKey());
            var chunk=RoadFurnitureGameTests.chunk(h.getLevel(),coordinate);
            // Explicit original terrain fixture supports even the native training basement.
            for(int x=coordinate.getMinBlockX();x<=coordinate.getMaxBlockX();x++)for(int z=coordinate.getMinBlockZ();z<=coordinate.getMaxBlockZ();z++)
                chunk.setBlockState(new BlockPos(x,0,z),Blocks.STONE.defaultBlockState(),false);
            RoadConstruction.build(chunk,original.roads());chunk.setData(RoadConstructionServer.CHUNK_PROOF,original.roads().fingerprint());
            MunicipalConduitConstruction.build(chunk,layout.geometry());
            InfrastructureGeneration.build(chunk,infrastructure);
            for(var fragment:entry.getValue()){
                h.assertTrue(MunicipalConduitInspection.read(chunk,layout,fragment)==fragment.mask(),"Every current original native fragment independently certifies its exact authored channels");
                var sample=fragment.cells().getFirst();var before=chunk.getBlockState(sample.position());
                chunk.setBlockState(sample.position(),Blocks.AIR.defaultBlockState(),false);
                h.assertTrue(MunicipalConduitInspection.read(chunk,layout,fragment)==(fragment.mask()&~MunicipalConduitNetworkLayout.bit(sample.channel())),"A genuine native conduit loss revokes only its affected channel");
                chunk.setBlockState(sample.position(),before,false);
                h.assertTrue(MunicipalConduitInspection.read(chunk,layout,fragment)==fragment.mask(),"Restoring the exact original block restores actual inspected continuity");
                chunk.setData(RoadConstructionServer.CHUNK_PROOF,"foreign");chunk.setData(InfrastructureServer.CHUNK_PROOF,"foreign");
                h.assertTrue(MunicipalConduitInspection.read(chunk,layout,fragment)==-1,"Correct material with foreign native construction ownership remains unknown");
                chunk.setData(RoadConstructionServer.CHUNK_PROOF,original.roads().fingerprint());chunk.setData(InfrastructureServer.CHUNK_PROOF,infrastructure.fingerprint());
            }
            for(var fragment:entry.getValue())for(var cell:fragment.cells()){
                if((cell.authority()&MunicipalConduitNetworkLayout.ROAD)!=0)h.assertTrue(chunk.hasData(RoadConstructionServer.CHUNK_PROOF)
                        &&original.roads().fingerprint().equals(chunk.getData(RoadConstructionServer.CHUNK_PROOF)),"Actual original road ownership survives the native authoring sequence");
                if((cell.authority()&MunicipalConduitNetworkLayout.FACILITY)!=0)h.assertTrue(chunk.hasData(InfrastructureServer.CHUNK_PROOF)
                        &&infrastructure.fingerprint().equals(chunk.getData(InfrastructureServer.CHUNK_PROOF)),"Every internal source/clinic branch has its actual original facility construction proof");
                var wanted=MunicipalConduitConstruction.block(cell.channel());
                h.assertTrue(chunk.getBlockState(cell.position()).equals(wanted),"The exact road-then-facility production writer sequence retains the entire face-connected native network cell "+cell.position()+" expected="+wanted+" actual="+chunk.getBlockState(cell.position()));
                checked++;if(cell.channel()==MunicipalConduitGeometry.Channel.ELECTRICITY)power++;else water++;
            }
        }
        h.assertTrue(chunks.size()>2&&checked>100&&power>0&&water>0,"Both original source-module and clinic networks traverse actual native chunk seams");
        h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_municipal_physical_operation",timeoutTicks=600)
    public static void nativePhysicalClinicAvailabilityRequiresItsActualRoadAndEachOriginalPlantBranch(GameTestHelper h)throws Exception{
        physicalOperation(h,false);h.succeed();
    }
    record PhysicalSnapshot(NativeSocietyCityLifeGameTests.Fixture owner,InfrastructureSavedData infrastructure,
            RoadConstructionSavedData roads,RoadConstructionPlan roadPlan,RoadNetworkPlan graph,CitySitePlan cities,
            CountryState countries,CityTerrainSurvey.Result terrain,Set<Long> chunks,String clinic,String government){}
    static PhysicalSnapshot physicalOperation(GameTestHelper h,boolean retainForNativeStop)throws Exception{return physicalOperation(h,retainForNativeStop,null);}
    static PhysicalSnapshot physicalOperation(GameTestHelper h,boolean retainForNativeStop,java.util.function.Consumer<PhysicalSnapshot> observer)throws Exception{return physicalOperation(h,retainForNativeStop,observer,false);}
    static PhysicalSnapshot physicalOperation(GameTestHelper h,boolean retainForNativeStop,java.util.function.Consumer<PhysicalSnapshot> observer,boolean retainForNativePickup)throws Exception{return physicalOperation(h,retainForNativeStop,observer,retainForNativePickup,false,0);}
    static PhysicalSnapshot physicalOperation(GameTestHelper h,boolean retainForNativeStop,java.util.function.Consumer<PhysicalSnapshot> observer,boolean retainForNativePickup,boolean partitioned,int selectedCountry)throws Exception{
        // Declared loaded operating component. Native writers independently
        // author every sampled cell before endpoint state is installed here.
        // This is not natural world generation or a process-restart claim.
        var owner=new NativeSocietyCityLifeGameTests.Fixture(h,false);boolean retained=false;
        try{
            var base=fixture(partitioned);var infrastructure=base.infrastructure().withMunicipalDistribution();
            if(partitioned)infrastructure=infrastructure.withCountryMunicipalDistribution();
            var layout=new MunicipalConduitNetworkLayout(infrastructure,base.roads(),base.graph(),base.cities());
            var clinic=infrastructure.facilities().stream().filter(f->f.countryId()==selectedCountry&&f.kind()==FacilityKind.HOSPITAL&&layout.connectedReservation(f.id())).findFirst().orElseThrow();
            var government=infrastructure.facility(layout.source(clinic.id()).orElseThrow()).orElseThrow();
            var checkpoint=InfrastructureSavedData.create(infrastructure);owner.active.put(owner.level,checkpoint);owner.state.bind(infrastructure.fingerprint());
            var initialize=CityLifeState.class.getDeclaredMethod("initializeDistricts",InfrastructurePlan.class);initialize.setAccessible(true);
            h.assertTrue(Boolean.TRUE.equals(initialize.invoke(owner.state,infrastructure)),"Only the original physical capability initializes its existing Society owner");
            var needed=new TreeSet<Integer>();
            for(var channel:MunicipalConduitGeometry.Channel.values()){
                needed.addAll(layout.connection(clinic.id(),channel));
                int modules=channel==MunicipalConduitGeometry.Channel.ELECTRICITY?MunicipalPowerFixtures.feeds(government):MunicipalWaterFixtures.cisterns(government);
                for(int module=0;module<modules;module++)needed.addAll(layout.sourceModule(government.id(),channel,module));
            }
            var chunks=new TreeSet<Long>();for(int index:needed)chunks.add(layout.fragments().get(index).chunk());
            for(var facility:List.of(government,clinic)){
                owner.state.registerFacility(facility.id(),facility.kind().name(),facility.countryId(),facility.cityId(),facility.address());
                for(int x=facility.footprint().minX()>>4;x<=facility.footprint().maxX()>>4;x++)for(int z=facility.footprint().minZ()>>4;z<=facility.footprint().maxZ()>>4;z++)chunks.add(MunicipalConduitNetworkLayout.chunkKey(x,z));
            }
            for(long key:chunks){
                var coordinate=new ChunkPos((int)(key>>32),(int)key);var nativeChunk=RoadFurnitureGameTests.chunk(owner.level,coordinate);
                for(int x=coordinate.getMinBlockX();x<=coordinate.getMaxBlockX();x++)for(int z=coordinate.getMinBlockZ();z<=coordinate.getMaxBlockZ();z++)nativeChunk.setBlockState(new BlockPos(x,0,z),Blocks.STONE.defaultBlockState(),false);
                RoadConstruction.build(nativeChunk,base.roads());nativeChunk.setData(RoadConstructionServer.CHUNK_PROOF,base.roads().fingerprint());
                MunicipalConduitConstruction.build(nativeChunk,layout.geometry());InfrastructureGeneration.build(nativeChunk,infrastructure);
                var loaded=owner.level.getChunk(coordinate.x,coordinate.z);
                for(var fragment:layout.chunks().getOrDefault(key,List.of()))if(needed.contains(fragment.index()))for(var cell:fragment.cells()){
                    var actual=nativeChunk.getBlockState(cell.position());
                    h.assertTrue(actual.equals(MunicipalConduitConstruction.block(cell.channel())),"Initial native operating cells come from the original production writer sequence");
                    owner.level.setBlock(cell.position(),actual,2);
                }
                for(var facility:List.of(government,clinic)){
                    for(var cell:MunicipalPowerFixtures.cells(facility))if(new ChunkPos(cell.position()).equals(coordinate))owner.level.setBlock(cell.position(),nativeChunk.getBlockState(cell.position()),2);
                    for(var cell:MunicipalWaterFixtures.cells(facility))if(new ChunkPos(cell.position()).equals(coordinate))owner.level.setBlock(cell.position(),nativeChunk.getBlockState(cell.position()),2);
                }
                loaded.setData(RoadConstructionServer.CHUNK_PROOF,nativeChunk.getData(RoadConstructionServer.CHUNK_PROOF));
                if(nativeChunk.hasData(InfrastructureServer.CHUNK_PROOF)){loaded.setData(InfrastructureServer.CHUNK_PROOF,nativeChunk.getData(InfrastructureServer.CHUNK_PROOF));checkpoint.markComplete(coordinate.x,coordinate.z);}
            }
            h.assertTrue(MunicipalDistributionServer.layoutFor(owner.level).isEmpty(),"This disposable component has no previous physical network to replace");
            MunicipalDistributionServer.initialize(owner.level,infrastructure,base.roads(),base.graph(),base.cities());
            // Establish all actual facts of these originally selected loaded
            // chunks before the strict whole-owner restart witness is captured.
            for(long key:chunks)MunicipalDistributionServer.observeLoadedChunk(owner.level,owner.level.getChunkSource().getChunkNow((int)(key>>32),(int)key));
            try{
                long gold=owner.state.totalGold();int loaded=owner.level.getChunkSource().getLoadedChunksCount();
                var power=MunicipalPowerService.reading(owner.level.getServer(),clinic.id());var water=MunicipalWaterService.reading(owner.level.getServer(),clinic.id());
                h.assertTrue(power.available()&&power.capacity()==62&&water.available()&&water.capacity()==72,"The actual original loaded plant and complete native clinic connection grant bounded physical capacity: power="+power+", water="+water);
                for(var channel:MunicipalConduitGeometry.Channel.values()){
                    var end=layout.geometry().corridor(clinic.id(),channel).orElseThrow().getLast();var original=owner.level.getBlockState(end);
                    owner.level.setBlock(end,Blocks.AIR.defaultBlockState(),2);
                    h.assertTrue(channel==MunicipalConduitGeometry.Channel.ELECTRICITY
                                    ?!MunicipalPowerService.reading(owner.level.getServer(),clinic.id()).available()&&MunicipalWaterService.reading(owner.level.getServer(),clinic.id()).available()
                                    :!MunicipalWaterService.reading(owner.level.getServer(),clinic.id()).available()&&MunicipalPowerService.reading(owner.level.getServer(),clinic.id()).available(),
                            "Actual original road conduit destruction revokes only the damaged municipal service");
                    owner.level.setBlock(end,original,2);
                    h.assertTrue(MunicipalPowerService.reading(owner.level.getServer(),clinic.id()).available()&&MunicipalWaterService.reading(owner.level.getServer(),clinic.id()).available(),"Restoring that exact native road block restores the original service");
                    var branches=MunicipalFacilityConduits.create(infrastructure,base.roads(),government.id()).branches().stream().filter(b->b.channel()==channel).toList();
                    var unique=branches.getFirst().cells().stream().filter(cell->branches.stream().filter(b->b.cells().contains(cell)).count()==1).findFirst().orElseThrow();
                    var before=owner.level.getBlockState(unique);owner.level.setBlock(unique,Blocks.AIR.defaultBlockState(),2);
                    h.assertTrue(channel==MunicipalConduitGeometry.Channel.ELECTRICITY
                                    ?MunicipalPowerService.reading(owner.level.getServer(),clinic.id()).capacity()==60&&MunicipalWaterService.reading(owner.level.getServer(),clinic.id()).capacity()==72
                                    :MunicipalWaterService.reading(owner.level.getServer(),clinic.id()).capacity()==69&&MunicipalPowerService.reading(owner.level.getServer(),clinic.id()).capacity()==62,
                            "An actual unique source branch removes exactly its original individual feeder or three-level cistern capacity");
                    owner.level.setBlock(unique,before,2);
                }
                h.assertTrue(MunicipalPowerService.reading(owner.level.getServer(),clinic.id()).capacity()==62&&MunicipalWaterService.reading(owner.level.getServer(),clinic.id()).capacity()==72,"Both native source capacities recover from original blocks");
                String bytes=CityLifeCodec.encode(owner.state);h.assertTrue(bytes.equals(CityLifeCodec.encode(CityLifeCodec.decode(bytes))),"The complete original physical owner and individually observed cisterns round-trip exactly");
                h.assertTrue(owner.state.totalGold()==gold&&owner.level.getChunkSource().getLoadedChunksCount()==loaded,"Physical service decisions and failures neither settle money nor force any additional native chunk");
                var savedRoads=RoadConstructionSavedData.create(base.roads());
                for(long key:chunks){var chunk=new ChunkPos((int)(key>>32),(int)key);if(base.roads().reservesChunk(chunk.x,chunk.z))savedRoads.markComplete(chunk.x,chunk.z,base.roads());}
                var snapshot=new PhysicalSnapshot(owner,checkpoint,savedRoads,base.roads(),base.graph(),base.cities(),base.countries(),base.terrain(),Set.copyOf(chunks),clinic.id(),government.id());
                if(observer!=null)observer.accept(snapshot);
                if(retainForNativeStop){
                    owner.level.getDataStorage().set(InfrastructureSavedData.NAME,checkpoint);
                    owner.level.getDataStorage().set(RoadConstructionSavedData.NAME,savedRoads);
                }
                retained=retainForNativeStop||retainForNativePickup;return snapshot;
            }finally{if(!retained)MunicipalDistributionServer.clear(owner.level);}
        }finally{if(!retained)owner.close();}
    }
    @GameTest(template="empty",batch="huntersgates_municipal_country_physical_operation",timeoutTicks=600)
    public static void nativeCountryPartitionedContinuityKeepsGlobalProofAndActualSecondCountryIds(GameTestHelper h)throws Exception{
        physicalOperation(h,false,snapshot->{
            var json=com.google.gson.JsonParser.parseString(CityLifeCodec.encode(snapshot.owner().state)).getAsJsonObject();
            h.assertTrue(json.get("schema").getAsInt()==5&&json.getAsJsonObject("conduitNetwork").get("policy").getAsString().equals("road_conduits_country_v1"),"The explicit new physical capability owns a separate closed original save policy");
            var observations=json.getAsJsonObject("conduitNetwork").getAsJsonArray("observations");
            h.assertTrue(observations.asList().stream().anyMatch(raw->raw.getAsJsonObject().get("fragment").getAsInt()>=65536),"Actual second-country native cells retain their distinct sparse original IDs");
            h.assertTrue(snapshot.clinic().startsWith("f/1/")&&snapshot.government().startsWith("f/1/"),"This real source/consumer component belongs to the second original country");
            try{
                var level=snapshot.owner().level;var layout=MunicipalDistributionServer.layoutFor(level,snapshot.clinic()).orElseThrow();
                var query=MunicipalDistributionServer.class.getDeclaredMethod("roadWorkPermit",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,BlockPos.class);query.setAccessible(true);
                MunicipalRoadWorkAuthority.Permit permit=null;
                search:for(var fragment:layout.fragments())for(var cell:fragment.cells()){
                    @SuppressWarnings("unchecked") var found=(java.util.Optional<MunicipalRoadWorkAuthority.Permit>)query.invoke(null,level,snapshot.owner().state,cell.position());
                    if(found.isPresent()){permit=found.get();break search;}
                }
                h.assertTrue(permit!=null&&permit.country()==1&&permit.fragment()>=65536,"Actual loaded second-country road cells admit only their original exact work authority");
                var position=permit.position();var chunk=level.getChunkSource().getChunkNow(position.getX()>>4,position.getZ()>>4);
                var proof=chunk.getData(RoadConstructionServer.CHUNK_PROOF);var original=level.getBlockState(position);
                try{
                    chunk.setData(RoadConstructionServer.CHUNK_PROOF,"f".repeat(64));
                    h.assertTrue(((java.util.Optional<?>)query.invoke(null,level,snapshot.owner().state,position)).isEmpty(),"A foreign actual native road proof cannot authorize maintenance");
                }finally{chunk.setData(RoadConstructionServer.CHUNK_PROOF,proof);}
                try{
                    level.setBlock(position,Blocks.AIR.defaultBlockState(),2);
                    h.assertTrue(((java.util.Optional<?>)query.invoke(null,level,snapshot.owner().state,position)).isEmpty(),"Missing cells cannot invent a new pre-damage original work authority");
                }finally{level.setBlock(position,original,2);}
            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        },false,true,1);h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_municipal_native_access_snapshot",timeoutTicks=600)
    public static void nativeRoadAccessSnapshotsActualCoverAndRejectsChangedSavedGeometry(GameTestHelper h)throws Exception{
        physicalOperation(h,false,snapshot->{
            try{
                var level=snapshot.owner().level;var state=snapshot.owner().state;
                var infrastructure=InfrastructureServer.planFor(level).orElseThrow();
                var layout=MunicipalDistributionServer.layoutFor(level,snapshot.clinic()).orElseThrow();
                // This new declared component authors the original road cover
                // with the original native writers before taking any snapshot.
                // It does not qualify natural generation or a worker journey.
                for(long key:snapshot.chunks()){
                    var coordinate=new net.minecraft.world.level.ChunkPos((int)(key>>32),(int)key);
                    var original=RoadFurnitureGameTests.chunk(level,coordinate);
                    RoadConstruction.build(original,snapshot.roadPlan());
                    original.setData(RoadConstructionServer.CHUNK_PROOF,snapshot.roadPlan().fingerprint());
                    MunicipalConduitConstruction.build(original,layout.geometry());
                    // Copy this declared initial component's original writer
                    // output. Never invoke generation on a FULL native chunk.
                    for(int x=coordinate.getMinBlockX();x<=coordinate.getMaxBlockX();x++)for(int z=coordinate.getMinBlockZ();z<=coordinate.getMaxBlockZ();z++){
                        var surface=snapshot.roadPlan().surface(x,z).orElse(null);if(surface==null)continue;
                        for(int y=surface.floorY()-4;y<=surface.floorY()+2;y++){
                            var position=new BlockPos(x,y,z);
                            if(infrastructure.at(x,y,z).isEmpty())level.setBlock(position,original.getBlockState(position),2);
                        }
                    }
                }
                var type=Class.forName("com.huntersandgates.citylife.MunicipalRoadAccess");
                var capture=type.getDeclaredMethod("capture",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,MunicipalRoadWorkAuthority.Permit.class);capture.setAccessible(true);
                var query=MunicipalDistributionServer.class.getDeclaredMethod("roadWorkPermit",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,BlockPos.class);query.setAccessible(true);
                MunicipalRoadWorkAuthority.Permit permit=null;Object access=null;
                search:for(var fragment:layout.fragments())for(var cell:fragment.cells()){
                    @SuppressWarnings("unchecked") var found=(java.util.Optional<MunicipalRoadWorkAuthority.Permit>)query.invoke(null,level,state,cell.position());
                    if(found.isEmpty())continue;var retained=capture.invoke(null,level,state,found.get());
                    if(retained!=null){permit=found.get();access=retained;break search;}
                }
                h.assertTrue(permit!=null&&access!=null,"Actual original loaded road columns admit a bounded native pre-damage cover snapshot");
                var siteMethod=type.getDeclaredMethod("site",MunicipalRoadWorkAuthority.Permit.class);siteMethod.setAccessible(true);
                var record=type.getDeclaredMethod("record",BlockPos.class,net.minecraft.world.level.block.state.BlockState.class);record.setAccessible(true);
                var site=(CityLifeState.ConduitRepairSite)siteMethod.invoke(null,permit);
                var block=(CityLifeState.RepairBlock)record.invoke(null,permit.position(),level.getBlockState(permit.position()));
                var constructor=CityLifeState.RepairJob.class.getDeclaredConstructor(java.util.UUID.class,String.class,java.util.List.class,long.class,CityLifeState.RepairWork.class,CityLifeState.ConduitRepairSite.class);constructor.setAccessible(true);
                var job=(CityLifeState.RepairJob)constructor.newInstance(java.util.UUID.randomUUID(),permit.source(),java.util.List.of(block),3L,CityLifeState.RepairWork.ROAD_CONDUIT_RESTORE,site);
                var field=CityLifeState.RepairJob.class.getDeclaredField("roadAccess");field.setAccessible(true);field.set(job,access);
                var jobs=CityLifeState.class.getDeclaredField("repairs");jobs.setAccessible(true);
                @SuppressWarnings("unchecked") var originals=(java.util.Map<java.util.UUID,CityLifeState.RepairJob>)jobs.get(state);originals.put(job.id(),job);
                String saved=CityLifeCodec.encode(state);var loaded=CityLifeCodec.decode(saved);var cold=loaded.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
                var geometry=type.getDeclaredMethod("geometry",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);geometry.setAccessible(true);
                h.assertTrue(geometry.invoke(null,level,loaded,cold)!=null&&saved.equals(CityLifeCodec.encode(loaded)),"The exact saved cover and geometry rebind without creating native material or a tool");
                var json=com.google.gson.JsonParser.parseString(saved).getAsJsonObject();
                for(var value:json.getAsJsonArray("repairs"))if(value.getAsJsonObject().get("id").getAsString().equals(job.id().toString()))
                    value.getAsJsonObject().getAsJsonObject("roadAccess").addProperty("plan","f".repeat(64));
                var changed=CityLifeCodec.decode(json.toString());var foreign=changed.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
                h.assertTrue(geometry.invoke(null,level,changed,foreign)==null,"A well-formed foreign saved access digest grants no excavation authority");
                // This component declares completed progress to test current
                // physical closure only; it makes no worker completion claim.
                var accessType=access.getClass();
                var partsField=accessType.getDeclaredField("parts");partsField.setAccessible(true);
                var parts=(java.util.List<?>)partsField.get(access);
                var excavation=accessType.getDeclaredField("excavation");excavation.setAccessible(true);excavation.setInt(access,parts.size());
                var backfill=accessType.getDeclaredField("backfill");backfill.setAccessible(true);backfill.setInt(access,parts.size());
                var placed=accessType.getDeclaredField("placed");placed.setAccessible(true);placed.setBoolean(access,true);
                var work=Class.forName("com.huntersandgates.citylife.MunicipalRoadWork");
                var safe=work.getDeclaredMethod("surfaceRestored",net.minecraft.server.level.ServerLevel.class,accessType);safe.setAccessible(true);
                h.assertTrue(Boolean.TRUE.equals(safe.invoke(null,level,access)),"An actually intact original cover proves physical completion for this isolated closure component");
                var first=parts.stream().filter(part->{try{var material=part.getClass().getDeclaredMethod("material");material.setAccessible(true);return (Boolean)material.invoke(part);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}).findFirst().orElseThrow();
                var before=first.getClass().getDeclaredMethod("before");before.setAccessible(true);
                var original=(CityLifeState.RepairBlock)before.invoke(first);var point=original.position();var cover=new BlockPos(point.x(),point.y(),point.z());
                var nativeBefore=level.getBlockState(cover);
                h.assertTrue(level.setBlock(cover,Blocks.AIR.defaultBlockState(),2)&&level.getBlockState(cover).isAir(),"The component creates one real newly missing cover after recorded backfill");
                h.assertTrue(Boolean.FALSE.equals(safe.invoke(null,level,access)),"Historical backfill progress cannot prove a newly missing native surface safe");
                var refresh=work.getDeclaredMethod("refreshBackfill",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);refresh.setAccessible(true);
                refresh.invoke(null,level,state,job);
                h.assertTrue(backfill.getInt(access)<parts.size(),"Actual missing completed cover reopens finite backfill instead of retiring the original job");
                var harvested=accessType.getDeclaredField("harvested");harvested.setAccessible(true);
                h.assertTrue(harvested.getLong(access)==0,"A second missing cover cannot claim another native excavation output");
                backfill.setInt(access,parts.size()); // Restore this isolated closure control's declared progress.

                var drive=work.getDeclaredMethod("mayDrive",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,net.minecraft.world.phys.Vec3.class,net.minecraft.world.phys.Vec3.class,java.util.List.class);drive.setAccessible(true);
                var origin=net.minecraft.world.phys.Vec3.atCenterOf(cover).add(-10,0,0);
                h.assertTrue(Boolean.FALSE.equals(drive.invoke(null,level,state,origin,new net.minecraft.world.phys.Vec3(1,0,0),null)),"Original native vehicle braking remains held by the newly missing physical cover");
                h.assertTrue(level.setBlock(cover,nativeBefore,2)&&Boolean.TRUE.equals(safe.invoke(null,level,access)),"Only actual native surface restoration reestablishes the physical completion proof");

            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        },false,true,1);h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_municipal_physical_item_repair",timeoutTicks=600)
    public static void nativePhysicalConduitRepairConsumesOnlyItsOriginalNativeDrop(GameTestHelper h)throws Exception{
        var snapshot=physicalOperation(h,false,null,true);var actor=TestHunters.unawakened(h);boolean[] closed={false};var ownForced=new HashSet<Long>();
        Runnable cleanup=()->{if(closed[0])return;closed[0]=true;try{actor.close();}finally{for(long key:ownForced)snapshot.owner().level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);MunicipalDistributionServer.clear(snapshot.owner().level);snapshot.owner().close();}};
        h.testInfo.addListener(new GameTestListener(){public void testStructureLoaded(GameTestInfo info){}public void testPassed(GameTestInfo info,GameTestRunner runner){cleanup.run();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){cleanup.run();}public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){cleanup.run();}});
        try{
            var level=snapshot.owner().level;var layout=MunicipalDistributionServer.layoutFor(level).orElseThrow();
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            var pos=layout.geometry().corridor(snapshot.clinic(),MunicipalConduitGeometry.Channel.ELECTRICITY).orElseThrow().stream()
                    .filter(p->plan.at(p.getX(),p.getY(),p.getZ()).isEmpty()&&!level.getBlockState(p.below(2)).isAir()).findFirst().orElseThrow();
            // A declared loaded item API component, not natural player travel.
            // Retain only its actual item chunk; never tick an item manually.
            var itemChunk=new ChunkPos(pos);long itemKey=itemChunk.toLong();
            if(!level.getForcedChunks().contains(itemKey)){level.setChunkForced(itemChunk.x,itemChunk.z,true);ownForced.add(itemKey);}
            var original=level.getBlockState(pos);h.assertTrue(original.is(Blocks.COPPER_BLOCK),"The original public corridor owns one exact native copper conduit cell");
            actor.observeNativePresences();actor.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);actor.player.setPos(pos.getX()+.5,pos.getY()+2,pos.getZ()+.5);
            actor.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(!actor.player.isCreative()&&CityLifeService.mayUse(actor.player,pos,true),"The original native permission owner admits this public road cell for the survival actor");
            var area=new net.minecraft.world.phys.AABB(pos).inflate(4);
            var earlier=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area,net.minecraft.world.entity.Entity::isAlive).stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
            boolean destroyed=actor.player.gameMode.destroyBlock(pos); h.assertTrue(destroyed&&level.getBlockState(pos).isAir(),"Original survival destruction removes the actual public conduit: result="+destroyed+", block="+level.getBlockState(pos)+", gameMode="+actor.player.gameMode.getGameModeForPlayer()+", mayUse="+CityLifeService.mayUse(actor.player,pos,true)+", position="+actor.player.position()+", target="+pos);
            var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area,item->item.isAlive()&&!earlier.contains(item.getUUID())&&item.getItem().is(Items.COPPER_BLOCK));
            h.assertTrue(drops.size()==1&&drops.getFirst().getItem().getCount()==1,"Native loot owns exactly the original single copper item");
            var drop=drops.getFirst();h.assertTrue(drop.hasPickUpDelay(),"The original native pickup delay remains in force");
            h.assertTrue(!MunicipalPowerService.reading(level.getServer(),snapshot.clinic()).available()&&MunicipalWaterService.reading(level.getServer(),snapshot.clinic()).available(),"Actual native destruction removes only the affected electricity service");
            long began=level.getGameTime();
            h.runAfterDelay(580,()->{if(!closed[0])h.fail("Original finite item component did not finish: worldTicks="+(level.getGameTime()-began)+", dropTicks="+drop.tickCount+", delayed="+drop.hasPickUpDelay()+", alive="+drop.isAlive()+", drop="+drop.position()+", actor="+actor.player.position()+", nativeLookup="+(level.getEntity(drop.getUUID())==drop)+", frozen="+level.tickRateManager().isEntityFrozen(drop)+", entityTicking="+level.isPositionEntityTicking(drop.blockPosition())+", distanceTicking="+level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(drop.chunkPosition().toLong()));});
            h.onEachTick(()->{
                if(closed[0]||drop.hasPickUpDelay())return;
                try{
                    h.assertTrue(drop.isAlive()&&drop.tickCount>=10&&level.getGameTime()>=began+10&&drop.getItem().is(Items.COPPER_BLOCK)&&drop.getItem().getCount()==1,
                            "Ordinary native entity ticks expire the original pickup delay without changing its clock, physics or stack");
                    // A pickup/placement API component, not a traveled player journey.
                    drop.playerTouch(actor.player);int copper=0,slot=-1;
                    for(int i=0;i<actor.player.getInventory().items.size();i++)if(actor.player.getInventory().items.get(i).is(Items.COPPER_BLOCK)){copper+=actor.player.getInventory().items.get(i).getCount();slot=i;}
                    h.assertTrue(copper==1&&(drop.isRemoved()||drop.getItem().isEmpty())&&slot>=0&&slot<9,"One actual native pickup transfers the original drop without copying it");
                    actor.player.getInventory().selected=slot;var face=java.util.Arrays.stream(Direction.values()).filter(d->!level.getBlockState(pos.relative(d)).isAir()).findFirst().orElseThrow();var neighbor=pos.relative(face);
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(neighbor),face.getOpposite(),neighbor,false);
                    actor.player.gameMode.useItemOn(actor.player,level,actor.player.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND,hit);
                    int remaining=0;for(var stack:actor.player.getInventory().items)if(stack.is(Items.COPPER_BLOCK))remaining+=stack.getCount();
                    h.assertTrue(level.getBlockState(pos).equals(original)&&remaining==0&&(drop.isRemoved()||drop.getItem().isEmpty()),"Original native item use consumes precisely the recovered copper item to restore its original conduit cell");
                    h.assertTrue(MunicipalPowerService.reading(level.getServer(),snapshot.clinic()).available()&&MunicipalWaterService.reading(level.getServer(),snapshot.clinic()).available(),"Actual finite-item repair restores the original physical supply");
                    cleanup.run();h.succeed();
                }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
            });
        }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
    }
    @GameTest(template="empty",batch="huntersgates_municipal_physical_growth_admission",timeoutTicks=600)
    public static void nativePhysicalDevelopmentAdmissionCannotReserveFromBrokenRoadsOrIsolatedSourceModules(GameTestHelper h)throws Exception{
        var snapshot=physicalOperation(h,false,null,true);var level=snapshot.owner().level;var state=snapshot.owner().state;
        try{
            var plan=InfrastructureServer.planFor(level).orElseThrow();var clinic=plan.facility(snapshot.clinic()).orElseThrow();
            var source=plan.facility(snapshot.government()).orElseThrow();var layout=MunicipalDistributionServer.layoutFor(level).orElseThrow();
            // Exercise the original common prospective allocation owner against
            // an actual connected clinic. This is admission, not a new build.
            var reserve=CityDevelopment.class.getDeclaredMethod("spareUtilities",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,InfrastructurePlan.Facility.class);reserve.setAccessible(true);
            h.assertTrue(Boolean.TRUE.equals(reserve.invoke(null,level,state,plan,clinic)),"Actual intact source/road/meter capacity can admit its exact original prospective consumer");
            long funds=state.totalGold();int loaded=level.getChunkSource().getLoadedChunksCount();
            for(var channel:MunicipalConduitGeometry.Channel.values()){
                var branches=MunicipalFacilityConduits.create(plan,snapshot.roadPlan(),source.id()).branches().stream().filter(b->b.channel()==channel).toList();
                var original=new LinkedHashMap<BlockPos,BlockState>();
                for(var branch:branches){
                    var cell=branch.cells().stream().filter(p->branches.stream().filter(b->b.cells().contains(p)).count()==1).findFirst().orElseThrow();
                    original.put(cell,level.getBlockState(cell));level.setBlock(cell,Blocks.AIR.defaultBlockState(),2);
                }
                h.assertTrue(MunicipalPowerService.reading(level.getServer(),source.id()).capacity()==(channel==MunicipalConduitGeometry.Channel.ELECTRICITY?0:62)
                        &&MunicipalWaterService.reading(level.getServer(),source.id()).capacity()==(channel==MunicipalConduitGeometry.Channel.WATER?0:72),"Original hardware cannot provide usable capacity through physically isolated individual source branches");
                h.assertTrue(!Boolean.TRUE.equals(reserve.invoke(null,level,state,plan,clinic)),"A development reservation cannot spend intact endpoint ratings from a disconnected physical source");
                for(var entry:original.entrySet())level.setBlock(entry.getKey(),entry.getValue(),2);
                h.assertTrue(Boolean.TRUE.equals(reserve.invoke(null,level,state,plan,clinic)),"Actual restored source branches recover the original admission");
                var road=layout.geometry().corridor(clinic.id(),channel).orElseThrow().getLast();var before=level.getBlockState(road);level.setBlock(road,Blocks.AIR.defaultBlockState(),2);
                h.assertTrue(!Boolean.TRUE.equals(reserve.invoke(null,level,state,plan,clinic)),"An intact meter cannot reserve utility service through its actually broken original road connection");
                level.setBlock(road,before,2);h.assertTrue(Boolean.TRUE.equals(reserve.invoke(null,level,state,plan,clinic)),"The exact native road repair restores prospective admission");
            }
            h.assertTrue(state.totalGold()==funds&&level.getChunkSource().getLoadedChunksCount()==loaded,"Prospective decisions neither settle funds nor force missing chunks");
            h.succeed();
        }finally{MunicipalDistributionServer.clear(level);snapshot.owner().close();}
    }
    private static final class FaultChunk extends ProtoChunk{
        BlockPos fail;boolean injected;
        FaultChunk(ChunkPos pos,net.minecraft.server.level.ServerLevel level){super(pos,UpgradeData.EMPTY,level,level.registryAccess().registryOrThrow(Registries.BIOME),null);}
        @Override public BlockState setBlockState(BlockPos pos,BlockState state,boolean moved){
            var previous=super.setBlockState(pos,state,moved);
            if(fail!=null&&fail.equals(pos)&&(state.is(Blocks.COPPER_BLOCK)||state.is(Blocks.IRON_BLOCK))){fail=null;injected=true;throw new IllegalStateException("Declared component-only exception after native mutation");}
            return previous;
        }
    }
    static Fixture fixture(){return fixture(false);}
    static Fixture fixture(boolean perimeter){
        long seed=223;var countries=new CountryState(seed,perimeter?new CountryConfig(2,4096,0,1_300_000,1_300_000,CountryConfig.SettlementLayout.LARGE_CITIES):new CountryConfig(2,1024,0,1_300_000,1_300_000));
        var terrain=CityTerrainSurvey.survey(seed,countries.countries(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var graph=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var infrastructure=(perimeter?InfrastructurePlan.createPerimeter(seed,terrain.countries(),cities,terrain,graph,List.of(),true,true,true)
                :InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,graph,List.of(),true,true,true)).withMunicipalServices();
        var access=RoadAccessPlanner.create(graph,List.of(),infrastructure,terrain.countries(),terrain);
        var roads=RoadConstructionPlan.create(graph,cities,terrain,access,List.of(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var routes=MunicipalDistributionRoutes.create(infrastructure,roads,graph,cities);var geometry=new MunicipalConduitGeometry(routes,roads);
        var start=geometry.corridor(routes.routes().getFirst().destination(),MunicipalConduitGeometry.Channel.ELECTRICITY).orElseThrow().getFirst();
        return new Fixture(infrastructure,roads,geometry,new ChunkPos(start),graph,cities,countries,terrain);
    }
    private static void refuse(GameTestHelper h,Runnable action){boolean denied=false;try{action.run();}catch(IllegalStateException expected){denied=true;}h.assertTrue(denied,"The native unsafe construction must fail explicitly");}
    private static long hash(ProtoChunk chunk){
        long hash=0xcbf29ce484222325L;var pos=new BlockPos.MutableBlockPos();
        for(int y=-64;y<128;y++)for(int z=chunk.getPos().getMinBlockZ();z<=chunk.getPos().getMaxBlockZ();z++)for(int x=chunk.getPos().getMinBlockX();x<=chunk.getPos().getMaxBlockX();x++){
            pos.set(x,y,z);hash^=Block.getId(chunk.getBlockState(pos));hash*=0x100000001b3L;
        }
        return hash;
    }
}
