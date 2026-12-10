package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import com.huntersandgates.city.infrastructure.ModernTerrainBaseline;
import java.lang.reflect.Proxy;
import java.util.EnumSet;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.BulkSectionAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Isolated guard regression using real native chunks and heightmaps.
 * The reflected scope is test-only and does not simulate a generation session,
 * dependency execution, physical world generation or chunk-order acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ModernFeatureReadBoundsGameTests {
    @GameTest(template="empty",timeoutTicks=200)
    @SuppressWarnings("unchecked")
    public static void nativeFeatureBoundsFollowChunkReceiversAndPreserveLocalHeightmapAccess(GameTestHelper helper)throws Exception{
        ServerLevel level=helper.getLevel();int loaded=level.getChunkSource().getLoadedChunksCount();
        ChunkPos origin=new ChunkPos(23_456,-34_567),adjacent=new ChunkPos(origin.x+1,origin.z-1),far=new ChunkPos(origin.x+2,origin.z);
        ProtoChunk center=proto(level,origin),near=proto(level,adjacent),remote=proto(level,far);
        BlockPos local=new BlockPos(3,80,5),pretendsOrigin=origin.getBlockAt(3,80,5);
        center.setBlockState(pretendsOrigin,Blocks.STONE.defaultBlockState(),false);
        center.setBlockState(pretendsOrigin.above(),Blocks.WATER.defaultBlockState(),false);
        near.setBlockState(adjacent.getBlockAt(3,80,5),Blocks.GOLD_BLOCK.defaultBlockState(),false);
        remote.setBlockState(far.getBlockAt(3,80,5),Blocks.DIAMOND_BLOCK.defaultBlockState(),false);
        CompoundTag nbt=new CompoundTag();nbt.putString("id","minecraft:chest");nbt.putInt("x",pretendsOrigin.getX());
        nbt.putInt("y",pretendsOrigin.getY());nbt.putInt("z",pretendsOrigin.getZ());nbt.putInt("guard_test_marker",42);
        center.setBlockEntityNbt(nbt);
        LevelChunk liveCenter=new LevelChunk(level,origin),liveNear=new LevelChunk(level,adjacent),liveRemote=new LevelChunk(level,far);
        var field=ModernFeatureCoordinator.class.getDeclaredField("NATIVE_SCOPE");field.setAccessible(true);
        ThreadLocal<Object> scopes=(ThreadLocal<Object>)field.get(null);
        helper.assertTrue(scopes.get()==null,"The isolated guard regression must not replace a real active decorator scope");
        var constructor=ModernFeatureCoordinator.ReadScope.class.getDeclaredConstructor(ModernFeatureCoordinator.class,ChunkPos.class);
        constructor.setAccessible(true);
        try{
            // A null owner deliberately supplies no level/session lifecycle. The
            // guard reads only its origin; cleanup removes this context directly.
            Object originScope=constructor.newInstance(null,origin);scopes.set(originScope);
            helper.assertTrue(center.getBlockState(local).is(Blocks.STONE)
                            &&center.getFluidState(local.above()).is(Fluids.WATER),
                    "Native ProtoChunk block/fluid getters accept local x/z on their real distant receiver");
            Heightmap.primeHeightmaps(center,EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG));
            helper.assertTrue(center.getHeight(Heightmap.Types.WORLD_SURFACE_WG,3,5)==81,
                    "The real native heightmap priming loop can read local coordinates far from world origin");
            center.setBlockState(local.above(),Blocks.AIR.defaultBlockState(),false);
            center.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG)
                    .update(3,81,5,Blocks.AIR.defaultBlockState());
            helper.assertTrue(center.getHeight(Heightmap.Types.WORLD_SURFACE_WG,3,5)==80
                            &&center.getBlockEntityNbt(pretendsOrigin).getInt("guard_test_marker")==42,
                    "Native heightmap update scans and stored block-entity NBT retain the actual receiver's data");
            center.setBlockState(local,Blocks.QUARTZ_BLOCK.defaultBlockState(),false);
            helper.assertTrue(center.getBlockState(pretendsOrigin).is(Blocks.QUARTZ_BLOCK)
                            &&near.getBlockState(local).is(Blocks.GOLD_BLOCK),
                    "A local write affects the exact native receiver and diagonal adjacent receivers remain allowed");
            near.setBlockState(local,Blocks.IRON_BLOCK.defaultBlockState(),false);
            helper.assertTrue(near.getBlockState(adjacent.getBlockAt(3,80,5)).is(Blocks.IRON_BLOCK),
                    "The admitted radius includes actual adjacent native writes");
            assertRemoteRejected(helper,remote,pretendsOrigin);
            helper.assertTrue(liveCenter.getBlockState(local).isAir()&&liveNear.getFluidState(3,80,5).isEmpty(),
                    "Actual LevelChunk direct getters also use receiver bounds for local coordinates");
            Heightmap.primeHeightmaps(liveCenter,EnumSet.of(Heightmap.Types.WORLD_SURFACE));
            helper.assertTrue(liveCenter.getHeight(Heightmap.Types.WORLD_SURFACE,3,5)==level.getMinBuildHeight()-1,
                    "An empty actual LevelChunk heightmap primes normally in the guarded scope");
            assertRemoteRejected(helper,liveRemote,pretendsOrigin);
            rejected(helper,()->liveRemote.getFluidState(3,80,5),"The LevelChunk integer fluid getter must reject its actual far receiver");
            // This actual native section cache receives only the detached
            // chunks above; its provider never requests a world chunk.
            try(var bulk=new BulkSectionAccess(detached(level,Map.of(origin.toLong(),center,adjacent.toLong(),near,far.toLong(),remote)))){
                var section=bulk.getSection(pretendsOrigin);
                helper.assertTrue(section!=null&&bulk.getBlockState(pretendsOrigin).is(Blocks.QUARTZ_BLOCK),
                        "Native BulkSectionAccess admits real local section reads");
                section.setBlockState(3,80&15,5,Blocks.EMERALD_BLOCK.defaultBlockState(),false);
                helper.assertTrue(center.getBlockState(local).is(Blocks.EMERALD_BLOCK)
                                &&bulk.getSection(adjacent.getBlockAt(3,80,5))!=null,
                        "The real section cache permits in-scope writes and adjacent terrain");
                rejected(helper,()->bulk.getSection(far.getBlockAt(3,80,5)),
                        "An uncached far receiver without its original snapshot cannot expose a mutable bulk section");
                try{
                    scopes.set(constructor.newInstance(null,far));
                    helper.assertTrue(bulk.getSection(far.getBlockAt(3,80,5))!=null,
                            "The native bulk cache records that same section when its actual origin permits it");
                }finally{scopes.set(originScope);}
                rejected(helper,()->bulk.getBlockState(far.getBlockAt(3,80,5)),
                        "A prior cached native section cannot bypass a later origin's read boundary");
                rejected(helper,()->bulk.getSection(far.getBlockAt(3,80,5)).setBlockState(3,80&15,5,Blocks.AIR.defaultBlockState(),false),
                        "Cached bulk section writes remain guarded before exposing mutable terrain");
            }
            helper.assertTrue(remote.getSections()[remote.getSectionIndex(80)].getBiomes().get(0,0,0)!=null,
                    "Immutable native biome section reads remain available outside the mutable terrain radius");
            var region=new WorldGenRegion(level,StaticCache2D.create(origin.x,origin.z,1,(x,z)->null),
                    ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES),center);
            helper.assertTrue(!region.setBlock(far.getBlockAt(3,80,5),Blocks.AIR.defaultBlockState(),2,512),
                    "Native WorldGenRegion preserves its rejected distant write result without requesting a chunk or throwing");
        }finally{scopes.remove();}
        helper.assertTrue(scopes.get()==null&&remote.getBlockState(pretendsOrigin).is(Blocks.DIAMOND_BLOCK),
                "The guard scope is removed and rejected writes did not mutate the distant native chunk");
        helper.assertTrue(level.getChunkSource().getLoadedChunksCount()==loaded,
                "Detached guard checks never request or retain any world chunk");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    @SuppressWarnings("unchecked")
    public static void nativeFeatureOuterReadsKeepOriginalCarversAfterMutationAndAttachmentReload(GameTestHelper helper)throws Exception{
        ServerLevel level=helper.getLevel();int loaded=level.getChunkSource().getLoadedChunksCount();
        ChunkPos origin=new ChunkPos(25_456,-36_567),far=new ChunkPos(origin.x+2,origin.z),edge=new ChunkPos(origin.x+8,origin.z-8),outside=new ChunkPos(origin.x+9,origin.z);
        ProtoChunk original=proto(level,far),boundary=proto(level,edge),outOfApron=proto(level,outside);
        BlockPos local=new BlockPos(3,80,5),position=far.getBlockAt(3,80,5),chestPosition=far.getBlockAt(6,82,7);
        original.setBlockState(position,Blocks.DIAMOND_BLOCK.defaultBlockState(),false);
        original.setBlockState(position.above(),Blocks.WATER.defaultBlockState(),false);
        original.setBlockState(chestPosition,Blocks.CHEST.defaultBlockState(),false);
        BlockPos stairPosition=far.getBlockAt(9,85,10);
        var originalStair=Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.EAST)
                .setValue(BlockStateProperties.HALF,Half.TOP).setValue(BlockStateProperties.STAIRS_SHAPE,StairsShape.INNER_LEFT)
                .setValue(BlockStateProperties.WATERLOGGED,true);
        original.setBlockState(stairPosition,originalStair,false);
        var chest=new ChestBlockEntity(chestPosition,Blocks.CHEST.defaultBlockState());
        chest.setItem(0,new ItemStack(Items.DIAMOND,3));chest.getPersistentData().putString("guard_origin","actual_native_carvers");
        CompoundTag originalNbt=chest.saveWithFullMetadata(level.registryAccess());original.setBlockEntityNbt(originalNbt.copy());
        boundary.setBlockState(edge.getBlockAt(3,80,5),Blocks.EMERALD_BLOCK.defaultBlockState(),false);
        outOfApron.setBlockState(outside.getBlockAt(3,80,5),Blocks.REDSTONE_BLOCK.defaultBlockState(),false);
        helper.assertTrue(ModernTerrainBaseline.capture(original,level.registryAccess())
                        &&ModernTerrainBaseline.capture(boundary)&&ModernTerrainBaseline.capture(outOfApron),
                "The original CARVERS snapshots are captured once from actual native palettes and native chest NBT");
        var baseline=ModernTerrainBaseline.required(original);
        com.mojang.logging.LogUtils.getLogger().info("[phase4-original-carvers] isolated_native_fixture sections={} block_entities={} block_entity_nbt_size_estimate={} attachment_nbt_size_estimate={} measurement=native_Tag_sizeInBytes_not_heap",
                baseline.sectionCount(),baseline.blockEntityCount(),baseline.blockEntityNbtBytes(),baseline.encodedNbtBytes());
        helper.assertTrue(baseline.sectionCount()==level.getSectionsCount()&&baseline.blockEntityCount()==1
                        &&baseline.blockEntityNbt(chestPosition).equals(originalNbt),
                "The actual original snapshot preserves native section identity, height envelope and exact block-entity NBT");
        original.setBlockState(position,Blocks.GOLD_BLOCK.defaultBlockState(),false);
        original.setBlockState(position.above(),Blocks.LAVA.defaultBlockState(),false);
        original.setBlockState(position.above(2),Blocks.STONE.defaultBlockState(),false);
        CompoundTag changedNbt=originalNbt.copy();changedNbt.putString("later_native_change","must_not_replace_original");original.setBlockEntityNbt(changedNbt);
        original.setPersistedStatus(ChunkStatus.FEATURES);
        helper.assertTrue(!ModernTerrainBaseline.capture(original,level.registryAccess()),
                "A later decorated native chunk reuses its captured original instead of recapturing current terrain");
        CompoundTag saved=original.writeAttachmentsToNBT(level.registryAccess());
        helper.assertTrue(saved!=null&&saved.contains("huntersgates:modern_carvers_baseline"),
                "The native NeoForge attachment writer persists the original terrain on the actual chunk");
        // Native attachment and codec callers own their returned mutable NBT.
        // Corrupt both nested palette data and the original chest inventory in
        // those results; neither may poison a later save or immutable read.
        CompoundTag escaped=original.writeAttachmentsToNBT(level.registryAccess());
        var escapedBaseline=escaped.getCompound("huntersgates:modern_carvers_baseline");
        escapedBaseline.putInt("x",far.x+1);
        escapedBaseline.getList("sections",10).getCompound(original.getSectionIndex(80)).getList("palette",10)
                .getCompound(0).putString("Name","minecraft:air");
        escapedBaseline.getList("block_entities",10).getCompound(0).putString("id","minecraft:furnace");
        CompoundTag escapedCodec=(CompoundTag)ModernTerrainBaseline.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,baseline).getOrThrow();
        escapedCodec.getList("sections",10).clear();escapedCodec.getList("block_entities",10).clear();
        helper.assertTrue(saved.equals(original.writeAttachmentsToNBT(level.registryAccess()))
                        &&saved.getCompound("huntersgates:modern_carvers_baseline").equals(
                                ModernTerrainBaseline.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,baseline).getOrThrow())
                        &&baseline.blockState(position).is(Blocks.DIAMOND_BLOCK)
                        &&baseline.blockEntityNbt(chestPosition).equals(originalNbt),
                "Mutating returned native attachment and codec trees cannot alter future serialization or original terrain/NBT");
        ProtoChunk reopened=proto(level,far);
        reopened.setBlockState(position,Blocks.IRON_BLOCK.defaultBlockState(),false);
        reopened.setBlockState(position.above(),Blocks.LAVA.defaultBlockState(),false);
        reopened.setBlockState(position.above(3),Blocks.COBBLESTONE.defaultBlockState(),false);
        reopened.setBlockState(chestPosition,Blocks.CHEST.defaultBlockState(),false);reopened.setBlockEntityNbt(changedNbt.copy());
        reopened.setPersistedStatus(ChunkStatus.FEATURES);reopened.readAttachmentsFromNBT(level.registryAccess(),saved.copy());
        helper.assertTrue(ModernTerrainBaseline.required(reopened)!=baseline&&!ModernTerrainBaseline.capture(reopened,level.registryAccess())
                        &&saved.equals(reopened.writeAttachmentsToNBT(level.registryAccess())),
                "Native attachment read creates an independent saved snapshot and losslessly writes it again without recapture");
        LevelChunk liveReopened=new LevelChunk(level,far);liveReopened.readAttachmentsFromNBT(level.registryAccess(),saved.copy());
        var field=ModernFeatureCoordinator.class.getDeclaredField("NATIVE_SCOPE");field.setAccessible(true);
        ThreadLocal<Object> scopes=(ThreadLocal<Object>)field.get(null);
        var constructor=ModernFeatureCoordinator.ReadScope.class.getDeclaredConstructor(ModernFeatureCoordinator.class,ChunkPos.class);constructor.setAccessible(true);
        helper.assertTrue(scopes.get()==null,"The isolated snapshot regression must not replace an active native decoration");
        try{
            Object originScope=constructor.newInstance(null,origin);scopes.set(originScope);
            for(ChunkAccess remote:java.util.List.of(original,reopened,liveReopened,new ImposterProtoChunk(liveReopened,true))){
                helper.assertTrue(remote.getBlockState(local).is(Blocks.DIAMOND_BLOCK)
                                &&remote.getBlockState(origin.getBlockAt(3,80,5)).is(Blocks.DIAMOND_BLOCK)
                                &&remote.getFluidState(local.above()).is(Fluids.WATER)
                                &&remote.getHeight(Heightmap.Types.WORLD_SURFACE_WG,3,5)==81
                                &&remote.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,3,5)==80,
                        "Each real far native receiver reads original block, fluid and height data despite current terrain or misleading x/z");
                helper.assertTrue(remote.getBlockState(stairPosition).equals(originalStair)
                                &&remote.getFluidState(stairPosition).is(Fluids.WATER),
                        "Native palette save/reload preserves original facing, stair half, shape and waterlogged state exactly");
                CompoundTag read=remote.getBlockEntityNbt(chestPosition);
                helper.assertTrue(read.equals(originalNbt),"Both native chunk kinds expose exact original saved block-entity NBT");
                read.putString("caller_mutation","isolated");
                helper.assertTrue(remote.getBlockEntityNbt(chestPosition).equals(originalNbt),
                        "Caller changes to returned NBT cannot change the saved original snapshot");
                rejected(helper,()->remote.setBlockState(position,Blocks.AIR.defaultBlockState(),false),
                        "Original far read access never grants a native mutable block write");
            }
            helper.assertTrue(liveReopened.getFluidState(3,81,5).is(Fluids.WATER),
                    "The real LevelChunk integer fluid getter reads the original receiver snapshot too");
            var readOnlyWrapper=new ImposterProtoChunk(liveReopened,false);
            helper.assertTrue(readOnlyWrapper.getBlockState(local).is(Blocks.DIAMOND_BLOCK)
                            &&readOnlyWrapper.setBlockState(position,Blocks.AIR.defaultBlockState(),false)==null,
                    "A native read-only full-chunk wrapper reads the stored baseline and preserves its native no-op write");
            helper.assertTrue(boundary.getBlockState(local).is(Blocks.EMERALD_BLOCK),
                    "An actual captured native chunk at the diagonal radius-eight apron remains readable");
            rejected(helper,()->outOfApron.getBlockState(local),
                    "Even a valid snapshot cannot permit a read beyond the original native radius-eight apron");
            try(var bulk=new BulkSectionAccess(detached(level,Map.of(far.toLong(),reopened)))){
                // Prime the original native mutable cache while this receiver
                // is genuinely local, then switch back to the tested origin.
                try{scopes.set(constructor.newInstance(null,far));
                    helper.assertTrue(bulk.getBlockState(position).is(Blocks.IRON_BLOCK),
                            "The native bulk cache initially holds actual current mutable terrain under its legitimate local scope");
                }finally{scopes.set(originScope);}
                var frozen=bulk.getSection(position);
                helper.assertTrue(frozen!=null&&frozen.getBlockState(3,0,5).is(Blocks.DIAMOND_BLOCK)
                                &&bulk.getBlockState(position).is(Blocks.DIAMOND_BLOCK)
                                &&bulk.getSection(position)==frozen,
                        "A prior native mutable section cache cannot bypass the immutable far-read replacement");
                immutable(helper,()->frozen.setBlockState(3,0,5,Blocks.AIR.defaultBlockState(),false),
                        "Far native section writes reject mutation");
                immutable(helper,()->frozen.setBlockState(3,0,5,Blocks.AIR.defaultBlockState()),
                        "Both native section write overloads reject mutation");
                immutable(helper,frozen::getStates,"A far native section cannot expose its mutable palette");
                helper.assertTrue(frozen.getBiomes().get(0,0,0)!=null,
                        "The read-only native section still supplies its permitted immutable biome palette");
            }
        }finally{scopes.remove();}
        helper.assertTrue(original.getBlockState(position).is(Blocks.GOLD_BLOCK)
                        &&reopened.getBlockState(position).is(Blocks.IRON_BLOCK)
                        &&reopened.getFluidState(position.above()).is(Fluids.LAVA)
                        &&reopened.getHeight(Heightmap.Types.WORLD_SURFACE_WG,3,5)==83
                        &&reopened.getBlockEntityNbt(chestPosition).equals(changedNbt),
                "Removing the isolated scope restores the real later terrain; all rejected writes and returned NBT changes left it intact");
        helper.assertTrue(level.getChunkSource().getLoadedChunksCount()==loaded,
                "Snapshot reads and the registered native attachment roundtrip never load, ticket or retain a world chunk");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void nativeFeatureBaselineRejectsMissingMismatchedAndCorruptSavedOriginals(GameTestHelper helper){
        var level=helper.getLevel();var position=new ChunkPos(27_456,-38_567);var chunk=proto(level,position);
        chunk.setBlockState(position.getBlockAt(4,80,6),Blocks.STONE.defaultBlockState(),false);
        chunk.setBlockState(position.getBlockAt(5,80,6),Blocks.OAK_STAIRS.defaultBlockState(),false);
        helper.assertTrue(ModernTerrainBaseline.capture(chunk),"A real original CARVERS chunk captures its native baseline");
        CompoundTag saved=chunk.writeAttachmentsToNBT(level.registryAccess());
        var moved=proto(level,new ChunkPos(position.x+1,position.z));moved.readAttachmentsFromNBT(level.registryAccess(),saved.copy());
        baselineRejected(helper,()->ModernTerrainBaseline.required(moved),"A saved original belongs to its exact native chunk identity");
        baselineRejected(helper,()->ModernTerrainBaseline.capture(moved),"A mismatched saved original cannot be silently replaced");
        var advanced=proto(level,position);advanced.setPersistedStatus(ChunkStatus.FEATURES);
        baselineRejected(helper,()->ModernTerrainBaseline.capture(advanced),"Later decorated native terrain cannot fabricate a missing original CARVERS view");
        CompoundTag corrupt=saved.copy();corrupt.getCompound("huntersgates:modern_carvers_baseline").putInt("schema",ModernTerrainBaseline.SCHEMA+1);
        var invalid=proto(level,position);invalid.readAttachmentsFromNBT(level.registryAccess(),corrupt.copy());
        helper.assertTrue(invalid.hasData(ModernTerrainBaseline.BASELINE)
                        &&corrupt.equals(invalid.writeAttachmentsToNBT(level.registryAccess())),
                "The real native attachment loader retains corrupt payloads exactly instead of dropping their evidence");
        baselineRejected(helper,()->ModernTerrainBaseline.required(invalid),"A corrupt original cannot be used for distant feature reads");
        baselineRejected(helper,()->ModernTerrainBaseline.capture(invalid),"A corrupt retained original cannot be recaptured from current terrain");
        for(String violation:java.util.List.of("unknown_field","unknown_property","missing_property","invalid_property")){
            CompoundTag malformed=saved.copy();
            CompoundTag state=nativePaletteState(malformed,chunk.getSectionIndex(80),"minecraft:oak_stairs");
            switch(violation){
                case "unknown_field"->state.putString("invented_state_field","rejected");
                case "unknown_property"->state.getCompound("Properties").putString("invented_property","rejected");
                case "missing_property"->state.getCompound("Properties").remove("facing");
                case "invalid_property"->state.getCompound("Properties").putString("facing","not_a_native_direction");
                default->throw new AssertionError(violation);
            }
            var rejected=proto(level,position);rejected.readAttachmentsFromNBT(level.registryAccess(),malformed.copy());
            helper.assertTrue(rejected.hasData(ModernTerrainBaseline.BASELINE)
                            &&malformed.equals(rejected.writeAttachmentsToNBT(level.registryAccess())),
                    "Malformed native palette "+violation+" remains saved exactly rather than being defaulted or dropped");
            baselineRejected(helper,()->ModernTerrainBaseline.required(rejected),
                    "Malformed native palette "+violation+" cannot be read as a valid original snapshot");
            baselineRejected(helper,()->ModernTerrainBaseline.capture(rejected),
                    "Malformed native palette "+violation+" cannot be replaced from current native terrain");
        }
        helper.succeed();
    }
    private static CompoundTag nativePaletteState(CompoundTag saved,int section,String id){
        var palette=saved.getCompound("huntersgates:modern_carvers_baseline").getList("sections",10).getCompound(section).getList("palette",10);
        for(var raw:palette){var state=(CompoundTag)raw;if(id.equals(state.getString("Name")))return state;}
        throw new AssertionError("The actual native saved palette contains no "+id);
    }
    private static ProtoChunk proto(ServerLevel level,ChunkPos position){
        var chunk=new ProtoChunk(position,UpgradeData.EMPTY,level,level.registryAccess().registryOrThrow(Registries.BIOME),null);
        chunk.setPersistedStatus(ChunkStatus.CARVERS);return chunk;
    }
    private static LevelAccessor detached(ServerLevel level,Map<Long,ChunkAccess> chunks){
        return (LevelAccessor)Proxy.newProxyInstance(LevelAccessor.class.getClassLoader(),new Class[]{LevelAccessor.class},
                (proxy,method,args)->switch(method.getName()){
                    case "getSectionIndex"->level.getSectionIndex((int)args[0]);
                    case "getSectionsCount"->level.getSectionsCount();
                    case "getChunk"->{
                        ChunkAccess chunk=chunks.get(ChunkPos.asLong((int)args[0],(int)args[1]));
                        if(chunk==null)throw new AssertionError("The isolated native bulk fixture requested an undeclared chunk");
                        yield chunk;
                    }
                    case "toString"->"Detached native chunk provider for bounded section-guard checks";
                    default->throw new UnsupportedOperationException(method.toString());
                });
    }
    private static void assertRemoteRejected(GameTestHelper helper,ChunkAccess far,BlockPos pretendsOrigin){
        rejected(helper,()->far.getBlockState(pretendsOrigin),"A direct block read cannot disguise the actual far receiver");
        rejected(helper,()->far.getFluidState(pretendsOrigin),"A direct fluid read cannot disguise the actual far receiver");
        rejected(helper,()->far.getHeight(Heightmap.Types.WORLD_SURFACE_WG,3,5),"A direct height read cannot disguise the actual far receiver");
        rejected(helper,()->far.getBlockEntity(pretendsOrigin),"A direct block-entity read cannot disguise the actual far receiver");
        rejected(helper,()->far.getBlockEntityNbt(pretendsOrigin),"A direct block-entity NBT read cannot disguise the actual far receiver");
        rejected(helper,()->far.setBlockState(pretendsOrigin,Blocks.AIR.defaultBlockState(),false),"A direct block write cannot disguise the actual far receiver");
    }
    private static void rejected(GameTestHelper helper,Runnable action,String message){
        boolean rejected=false;
        try{action.run();}catch(IllegalStateException expected){
            if(expected.getMessage()==null||!(expected.getMessage().startsWith("Native modern FEATURES ")
                    ||expected.getMessage().startsWith("Missing original CARVERS terrain")))throw expected;
            rejected=true;
        }
        helper.assertTrue(rejected,message);
    }
    private static void immutable(GameTestHelper helper,Runnable action,String message){
        boolean rejected=false;try{action.run();}catch(UnsupportedOperationException expected){
            if(!"Original CARVERS terrain is read-only".equals(expected.getMessage()))throw expected;rejected=true;
        }helper.assertTrue(rejected,message);
    }
    private static void baselineRejected(GameTestHelper helper,Runnable action,String message){
        boolean rejected=false;try{action.run();}catch(IllegalStateException expected){
            if(expected.getMessage()==null||!expected.getMessage().startsWith("Original CARVERS "))throw expected;rejected=true;
        }helper.assertTrue(rejected,message);
    }
}
