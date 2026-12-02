package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.CityGenerationDomains;
import com.huntersandgates.worldgen.CityGenerationQuarantineSavedData;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.NewWorldCityHandoff;
import com.huntersandgates.worldgen.WorldCitySavedData;
import com.huntersandgates.worldgen.WorldCityServer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Native codec and cache-rejoin checks with no optional runtime types or real chunk requests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CityGenerationQuarantineGameTests {
    private static final String BATCH = "huntersgates_lostcities_isolation";
    private CityGenerationQuarantineGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void compressedQuarantinePreservesFirstFailureWithoutRepeatedGrowth(GameTestHelper helper) throws Exception {
        var saved = CityGenerationQuarantineSavedData.create();
        saved.requireUsable();
        helper.assertTrue(saved.healthy() && !saved.isDirty(), "An empty quarantine is clean until a real failure is recorded");
        saved.add("a".repeat(64), "first writer changed blocks before native FEATURES completed");
        helper.assertTrue(saved.isDirty(), "The first failed writer must mark its quarantine for the next native save");
        CompoundTag original = saved.save(new CompoundTag(), helper.getLevel().registryAccess());
        var restored = CityGenerationQuarantineSavedData.load(compressed(original), helper.getLevel().registryAccess());
        expectRejected(helper, restored::requireUsable, "Compressed rejoin must reject the retained native generation failure");
        restored.add("a".repeat(64), "later cancellation must not replace the first cause");
        helper.assertTrue(restored.healthy() && !restored.isDirty() && restored.failures().size() == 1
                        && original.equals(restored.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Repeating the same failed domain neither replaces its first reason nor dirties or grows saved data");
        restored.add("b".repeat(64), "x".repeat(2048));
        helper.assertTrue(restored.failures().get("b".repeat(64)).length() == CityGenerationQuarantineSavedData.MAX_REASON_LENGTH
                        && restored.failures().get("a".repeat(64)).equals(saved.failures().get("a".repeat(64))),
                "Diagnostic reasons are bounded without losing the earlier domain failure");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void malformedAndFutureQuarantineRemainExactAndCannotBeCleared(GameTestHelper helper) throws Exception {
        var saved = CityGenerationQuarantineSavedData.create();
        saved.add("a".repeat(64), "first failure"); saved.add("b".repeat(64), "second failure");
        CompoundTag valid = saved.save(new CompoundTag(), helper.getLevel().registryAccess());
        List<Consumer<CompoundTag>> corruptions = new ArrayList<>(List.of(
                tag -> tag.putInt("schema", 2), tag -> tag.putString("schema", "1"),
                tag -> tag.putString("policy", "future-generation-policy"), tag -> tag.remove("failures"),
                tag -> tag.putString("unknown", "preserve-original"), tag -> tag.putString("failures", "not-a-list"),
                tag -> tag.getList("failures", Tag.TAG_COMPOUND).getCompound(0).putString("id", "A".repeat(64)),
                tag -> tag.getList("failures", Tag.TAG_COMPOUND).getCompound(0).remove("reason"),
                tag -> tag.getList("failures", Tag.TAG_COMPOUND).getCompound(0).putString("reason", " "),
                tag -> tag.getList("failures", Tag.TAG_COMPOUND).getCompound(0).putString("reason", "x".repeat(513)),
                tag -> tag.getList("failures", Tag.TAG_COMPOUND).getCompound(0).putInt("reason", 1),
                tag -> tag.getList("failures", Tag.TAG_COMPOUND).getCompound(0).putBoolean("extra", true),
                tag -> tag.getList("failures", Tag.TAG_COMPOUND).getCompound(1).putString("id", "a".repeat(64)),
                tag -> tag.getList("failures", Tag.TAG_COMPOUND).getCompound(0).putString("id", "c".repeat(64))));
        corruptions.add(tag -> {
            ListTag wrong = new ListTag(); wrong.add(StringTag.valueOf("wrong entry type")); tag.put("failures", wrong);
        });
        corruptions.add(tag -> {
            ListTag excess = new ListTag();
            for (int i = 0; i <= CityGenerationDomains.MAX_DOMAINS; i++) {
                CompoundTag entry = new CompoundTag(); entry.putString("id", String.format("%064x", i));
                entry.putString("reason", "bounded failure"); excess.add(entry);
            }
            tag.put("failures", excess);
        });
        for (var corruption : corruptions) {
            CompoundTag damaged = valid.copy(); corruption.accept(damaged);
            var restored = CityGenerationQuarantineSavedData.load(compressed(damaged), helper.getLevel().registryAccess());
            expectRejected(helper, restored::requireUsable, "Malformed or future quarantine must block native generation");
            expectRejected(helper, () -> restored.add("d".repeat(64), "new failure"),
                    "A later failure cannot replace or repair unknown existing quarantine data");
            helper.assertTrue(!restored.healthy() && !restored.isDirty()
                            && damaged.equals(restored.save(new CompoundTag(), helper.getLevel().registryAccess())),
                    "Unknown fields, types and values remain byte-value-equivalent through native compressed NBT");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void quarantineBoundsDoNotDiscardAnEarlierFailure(GameTestHelper helper) {
        var saved = CityGenerationQuarantineSavedData.create();
        for (int i = 0; i < CityGenerationDomains.MAX_DOMAINS; i++) saved.add(String.format("%064x", i), "first reason " + i);
        saved.setDirty(false);
        saved.add(String.format("%064x", 0), "later reason");
        expectRejected(helper, () -> saved.add(String.format("%064x", CityGenerationDomains.MAX_DOMAINS), "overflow"),
                "A failure list cannot grow past the reviewed 288-domain bound");
        expectRejected(helper, () -> saved.add("invalid", "invalid identity"), "Only canonical SHA-256 domain identities are accepted");
        helper.assertTrue(saved.failures().size() == CityGenerationDomains.MAX_DOMAINS && !saved.isDirty()
                        && saved.failures().get(String.format("%064x", 0)).equals("first reason 0"),
                "Overflow and repeated callbacks do not alter retained failures or their dirty state");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void firstWriterStillAtCarversIsBlockedAfterCompressedRejoin(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel().getServer().overworld();
        try (CacheFixture fixture = new CacheFixture(level)) {
            var clean = CityGenerationQuarantineSavedData.create(); fixture.storage.put(CityGenerationQuarantineSavedData.NAME, clean);
            CityGenerationQuarantineSavedData.requireUsable(level);
            helper.assertTrue(!clean.isDirty(), "Checking a usable quarantine cannot schedule a save");
            var coordinate = new CityGenerationDomains.Coordinate(101_500, -101_500);
            var domain = new CityGenerationDomains.Domain("e".repeat(64), List.of(coordinate), List.of(coordinate), List.of(coordinate), List.of(coordinate));
            ProtoChunk partial = new ProtoChunk(new ChunkPos(coordinate.x(), coordinate.z()), UpgradeData.EMPTY, level,
                    level.registryAccess().registryOrThrow(Registries.BIOME), null);
            partial.setPersistedStatus(ChunkStatus.CARVERS);
            partial.setBlockState(new BlockPos(coordinate.x() * 16, 70, coordinate.z() * 16), Blocks.STONE_BRICKS.defaultBlockState(), false);
            CityGenerationQuarantineSavedData.record(level, domain, "first native writer failed after changing a CARVERS chunk");
            helper.assertTrue(partial.getPersistedStatus() == ChunkStatus.CARVERS && clean.isDirty(),
                    "Failure provenance exists before cleanup even when native status never advanced to FEATURES");
            CompoundTag encoded = clean.save(new CompoundTag(), level.registryAccess());
            var restored = CityGenerationQuarantineSavedData.load(compressed(encoded), level.registryAccess());
            fixture.storage.put(CityGenerationQuarantineSavedData.NAME, restored);
            expectRejected(helper, () -> CityGenerationQuarantineSavedData.requireUsable(level),
                    "Reloading an entirely CARVERS prefix cannot silently authorize fresh generation over partial writes");
            CityGenerationQuarantineSavedData.record(level, domain, "repeated failure callback");
            helper.assertTrue(!restored.isDirty() && restored.failures().size() == 1
                            && encoded.equals(restored.save(new CompoundTag(), level.registryAccess())),
                    "The static world-owned recording API also preserves the first failure exactly");
            CompoundTag unknown = encoded.copy(); unknown.putInt("schema", 99);
            var invalid = CityGenerationQuarantineSavedData.load(compressed(unknown), level.registryAccess());
            fixture.storage.put(CityGenerationQuarantineSavedData.NAME, invalid);
            expectRejected(helper, () -> CityGenerationQuarantineSavedData.requireUsable(level), "Unknown rejoin state is fail-closed");
            expectRejected(helper, () -> CityGenerationQuarantineSavedData.record(level, domain, "do not overwrite"),
                    "Static recording cannot replace a malformed or future world record");
            helper.assertTrue(!invalid.isDirty() && unknown.equals(invalid.save(new CompoundTag(), level.registryAccess())),
                    "Rejected world activation preserves original saved bytes and never marks them for repair");
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void savedCoordinatedQuarantineRejectsActivationBeforeOptionalRuntimeOrCountryLookup(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel().getServer().overworld();
        MinecraftServer server = level.getServer();
        Map<ServerLevel, Object> plans = (Map<ServerLevel, Object>) field(WorldCityServer.class, "PLANS").get(null);
        Map<ServerLevel, String> notices = (Map<ServerLevel, String>) field(WorldCityServer.class, "NOTICES").get(null);
        Map<MinecraftServer, Object> countries = (Map<MinecraftServer, Object>) field(CountryServer.class, "ACTIVE").get(null);
        Set<MinecraftServer> newGeography = (Set<MinecraftServer>) field(CountryServer.class, "NEW_GEOGRAPHY").get(null);
        AtomicReference<Object> handoff = (AtomicReference<Object>) field(NewWorldCityHandoff.class, "PENDING").get(null);
        boolean hadPlan = plans.containsKey(level), hadNotice = notices.containsKey(level), hadCountry = countries.containsKey(server);
        boolean wasNew = newGeography.contains(server);
        Object previousPlan = plans.get(level), previousCountry = countries.get(server), previousHandoff = handoff.get();
        String previousNotice = notices.get(level);
        try (CacheFixture fixture = new CacheFixture(level)) {
            boolean hadCheckpoint = fixture.storage.containsKey(WorldCitySavedData.NAME);
            boolean hadCountryData = fixture.storage.containsKey(CountrySavedData.NAME);
            SavedData previousCheckpoint = fixture.storage.get(WorldCitySavedData.NAME);
            SavedData previousCountryData = fixture.storage.get(CountrySavedData.NAME);
            try {
                var generated = CountryModel.generate(level.getSeed(), new CountryConfig(1, 1024, 1));
                var terrain = CityTerrainSurvey.survey(level.getSeed(), generated, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
                var plan = CitySitePlan.of(level.getSeed(), terrain.countries());
                var checkpoint = WorldCitySavedData.createCoordinatedSurvey(plan, terrain);
                checkpoint = WorldCitySavedData.load(compressed(checkpoint.save(new CompoundTag(), level.registryAccess())), level.registryAccess());
                var failed = CityGenerationQuarantineSavedData.create();
                failed.add(CityGenerationDomains.create(plan, terrain).getFirst().id(), "first writer changed native blocks before failure");
                failed = CityGenerationQuarantineSavedData.load(compressed(failed.save(new CompoundTag(), level.registryAccess())), level.registryAccess());
                fixture.storage.put(WorldCitySavedData.NAME, checkpoint);
                fixture.storage.put(CityGenerationQuarantineSavedData.NAME, failed);
                // A country lookup would repopulate ACTIVE. Removing only this
                // cached publication makes that unwanted fallback observable.
                countries.remove(server); newGeography.add(server);
                IllegalStateException rejected = null;
                try { WorldCityServer.loaded(new LevelEvent.Load(level)); }
                catch (IllegalStateException expected) { rejected = expected; }
                helper.assertTrue(rejected != null && rejected.getMessage().contains("prior native city generation failure"),
                        "Saved schema-3 quarantine must abort level activation even when Lost Cities is absent");
                helper.assertTrue(!countries.containsKey(server) && !plans.containsKey(level) && !notices.containsKey(level),
                        "Quarantine rejection precedes country/profile fallback and cannot publish or silently pause a new plan");
                helper.assertTrue(!newGeography.contains(server) && !checkpoint.isDirty() && !failed.isDirty()
                                && fixture.storage.get(WorldCitySavedData.NAME) == checkpoint
                                && fixture.storage.get(CityGenerationQuarantineSavedData.NAME) == failed,
                        "The activation attempt preserves both saved checkpoints without rewriting them");
            } finally {
                restore(fixture.storage, WorldCitySavedData.NAME, hadCheckpoint, previousCheckpoint);
                restore(fixture.storage, CountrySavedData.NAME, hadCountryData, previousCountryData);
                restore(plans, level, hadPlan, previousPlan); restore(notices, level, hadNotice, previousNotice);
                restore(countries, server, hadCountry, previousCountry);
                if (wasNew) newGeography.add(server); else newGeography.remove(server);
                handoff.set(previousHandoff);
            }
        }
        helper.succeed();
    }

    /** Restore only the exact cache entry; no server chunks, tickets or real saved-data files are touched. */
    private static final class CacheFixture implements AutoCloseable {
        final Map<String, SavedData> storage;
        final boolean hadKey;
        final SavedData previous;
        @SuppressWarnings("unchecked") CacheFixture(ServerLevel level) throws ReflectiveOperationException {
            Field cache = DimensionDataStorage.class.getDeclaredField("cache"); cache.setAccessible(true);
            storage = (Map<String, SavedData>) cache.get(level.getDataStorage());
            hadKey = storage.containsKey(CityGenerationQuarantineSavedData.NAME);
            previous = storage.get(CityGenerationQuarantineSavedData.NAME);
        }
        @Override public void close() {
            if (hadKey) storage.put(CityGenerationQuarantineSavedData.NAME, previous);
            else storage.remove(CityGenerationQuarantineSavedData.NAME);
        }
    }
    private static CompoundTag compressed(CompoundTag input) throws Exception {
        var bytes = new ByteArrayOutputStream(); NbtIo.writeCompressed(input, bytes);
        return NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
    }
    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field result = owner.getDeclaredField(name); result.setAccessible(true); return result;
    }
    private static <K, V> void restore(Map<K, V> map, K key, boolean existed, V previous) {
        if (existed) map.put(key, previous); else map.remove(key);
    }
    private static void expectRejected(GameTestHelper helper, Runnable action, String message) {
        boolean rejected = false;
        try { action.run(); } catch (IllegalArgumentException | IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected, message);
    }
}
