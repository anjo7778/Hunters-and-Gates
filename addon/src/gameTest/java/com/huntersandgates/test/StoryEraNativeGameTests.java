package com.huntersandgates.test;

import com.huntersandgates.story.NativeStoryBridge;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Explicit persisted-existing-world context fixtures on the real native Society save.
 * These tests prove the adapter and native serialization seam, not original-world
 * roster founding, owner UI authorization, era maturity or a fresh-world playthrough.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class StoryEraNativeGameTests {
    private StoryEraNativeGameTests() {}

    @GameTest(template = "empty", batch = "story_era_existing_context", timeoutTicks = 80)
    public static void persistedExistingFirstAwakeningContextReachesStoryAdapter(GameTestHelper helper) throws Exception {
        verify(helper, "FIRST_AWAKENING");
    }

    @GameTest(template = "empty", batch = "story_era_existing_context", timeoutTicks = 80)
    public static void persistedExistingDevelopingContextReachesStoryAdapter(GameTestHelper helper) throws Exception {
        verify(helper, "DEVELOPING");
    }

    @GameTest(template = "empty", batch = "story_era_existing_context", timeoutTicks = 80)
    public static void persistedExistingEstablishedContextReachesStoryAdapter(GameTestHelper helper) throws Exception {
        verify(helper, "ESTABLISHED");
    }

    @GameTest(template = "empty", batch = "story_era_existing_context", timeoutTicks = 80)
    public static void persistedExistingVeteranContextReachesStoryAdapter(GameTestHelper helper) throws Exception {
        verify(helper, "VETERAN");
    }

    private static void verify(GameTestHelper helper, String era) throws Exception {
        try (var fixture = TestHunters.awakened(helper)) {
            if (ModList.get().isLoaded("hunter_society")) {
                NativeOwner.verify(helper, fixture.player, era);
            } else {
                helper.assertTrue(NativeStoryBridge.observe(fixture.player).eraId().isEmpty(),
                        "The absent-Society profile has no invented era and resolves no native Society owner");
            }
        }
        helper.succeed();
    }

    /** Optional native provider is linked only inside its supported profile. */
    private static final class NativeOwner {
        private static void verify(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player,
                                   String eraId) throws Exception {
            var owner = com.huntersandgates.society.SocietyServices.nativeData(player.server);
            var carrier = (com.huntersandgates.history.ChronicleCarrier) (Object) owner;
            var original = carrier.hg$getChronicleSnapshot();
            boolean wasDirty = owner.isDirty();
            var countryData = com.huntersandgates.country.CountryServer.data(player.server);
            helper.assertTrue(countryData.healthy(), "Actual country owner must provide valid context regions");
            var countries = countryData.state();
            var regions = java.util.stream.IntStream.range(0, countries.config().countryCount())
                    .mapToObj(id -> com.huntersandgates.history.CivicChronicleSource.countryRegion(countries.seed(), id)).toList();
            var era = com.huntersandgates.history.WorldChronicle.Era.valueOf(eraId);
            var history = com.huntersandgates.history.WorldChronicle.existingWorld(
                    countries.seed(), Math.max(0, owner.getSimulationCycle()), era, regions, countries.revision());
            try {
                // Deliberate native-history fixture setup. This is not a user activation path.
                carrier.hg$setChronicleSnapshot(com.huntersandgates.history.ChronicleStorage.Snapshot.configured(history));
                helper.assertTrue(history.migrated() && history.snapshot().events().isEmpty(),
                        "An existing-world context cannot invent pre-world people or events");
                helper.assertTrue(com.huntersandgates.history.NativeChronicleRuntime.configured(player.server)
                                .orElseThrow().initialEra() == era,
                        "The real world history owner exposes the selected existing-world baseline");
                CompoundTag before = owner.save(new CompoundTag(), helper.getLevel().registryAccess());
                var observed = NativeStoryBridge.observe(player);
                helper.assertTrue(observed.eraId().orElseThrow().equals(eraId),
                        "The actual optional Story adapter reads the native owner's initial era");
                helper.assertTrue(before.equals(owner.save(new CompoundTag(), helper.getLevel().registryAccess())),
                        "Reading a configured era does not mutate the native Society save");

                var load = com.nexshey.huntersociety.data.HunterSocietySavedData.class.getDeclaredMethod(
                        "load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
                load.setAccessible(true);
                Object restored = load.invoke(null, before.copy(), helper.getLevel().registryAccess());
                var reopened = ((com.huntersandgates.history.ChronicleCarrier) restored).hg$getChronicleSnapshot();
                helper.assertTrue(reopened.status() == com.huntersandgates.history.ChronicleStorage.Status.CONFIGURED
                                && reopened.chronicle().snapshot().equals(history.snapshot()),
                        "The configured context survives the real native save/load codec without rerolling");
                // Publish the genuinely deserialized record on the same disposable world owner
                // so the production adapter must use its normal configured(server) seam again.
                carrier.hg$setChronicleSnapshot(reopened);
                CompoundTag afterLoad = owner.save(new CompoundTag(), helper.getLevel().registryAccess());
                helper.assertTrue(NativeStoryBridge.observe(player).eraId().orElseThrow().equals(eraId)
                                && com.huntersandgates.history.NativeChronicleRuntime.configured(player.server)
                                .orElseThrow().initialEra() == era,
                        "The adapter reads the same authoritative era after native serialization");
                helper.assertTrue(afterLoad.equals(owner.save(new CompoundTag(), helper.getLevel().registryAccess()))
                                && !NativeStoryBridge.observe(player).systemPlayer(),
                        "Era observation creates no native mutation or System access");
            } finally {
                carrier.hg$setChronicleSnapshot(original);
                owner.setDirty(wasDirty);
            }
        }
    }
}
