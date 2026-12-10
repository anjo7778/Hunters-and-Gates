package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.huntersandgates.cityprovider.CityWorldTellusLifecycle;
import com.huntersandgates.cityprovider.mixin.TellusRefinementStampAccess;
import com.mojang.serialization.JsonOps;
import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Bootstrap/scope checks only. Actual deferred terrain and protected bytes need separate native proof. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTellusLifecycleGameTests {
    private NativeTellusLifecycleGameTests(){}
    private static ChunkGenerator decode(GameTestHelper h,boolean wrapper){
        try(var in=h.getLevel().getServer().getResourceManager().getResource(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates","worldgen/world_preset/modern_civilization.json")).orElseThrow(()->new IllegalStateException("Missing actual native preset")).open()) {
            var root=JsonParser.parseString(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var generator=root.getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld").getAsJsonObject("generator");
            return ChunkGenerator.CODEC.parse(h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE),wrapper?generator:generator.getAsJsonObject("terrain_delegate")).getOrThrow();
        }catch(java.io.IOException failure){throw new IllegalStateException(failure);}
    }
    @GameTest(template="formation_arena",timeoutTicks=100)
    public static void nativeTellusOwnerRejectsUnboundWrapper(GameTestHelper h){
        var generator=decode(h,true);h.assertTrue(generator instanceof CityWorldChunkGenerator,"Use the real decoded native wrapper");
        int loaded=h.getLevel().getChunkSource().getLoadedChunksCount();
        h.assertTrue(CityWorldTellusLifecycle.nativeOwner(h.getLevel(),generator)==generator,"An unbound/foreign world cannot acquire terrain callback ownership");
        h.assertTrue(h.getLevel().getChunkSource().getLoadedChunksCount()==loaded,"Rejected owner lookup cannot generate chunks");h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=100)
    public static void nativeTellusDirectOwnerStaysOriginal(GameTestHelper h){
        var generator=decode(h,false);h.assertTrue(generator instanceof EarthChunkGenerator,"Use the original actual Tellus generator");
        h.assertTrue(CityWorldTellusLifecycle.nativeOwner(h.getLevel(),generator)==generator,"Ordinary native ownership remains unchanged");
        h.assertTrue(!CityWorldTellusLifecycle.protectedChunk(h.getLevel(),(EarthChunkGenerator)generator,new net.minecraft.world.level.ChunkPos(h.getLevel().getSharedSpawnPos())),"HG cannot claim another world's native chunk");h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=100)
    public static void pinnedNativeRefinementTokenMixinLinks(GameTestHelper h){
        try{
            var type=Class.forName("com.yucareux.tellus.worldgen.EarthChunkGenerator$PreparedTerrainRefinement",false,EarthChunkGenerator.class.getClassLoader());
            h.assertTrue(TellusRefinementStampAccess.class.isAssignableFrom(type),"The actual pinned private native token must link its required typed invoker");h.succeed();
        }catch(ClassNotFoundException failure){throw new IllegalStateException(failure);}
    }
}
