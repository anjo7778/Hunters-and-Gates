package com.huntersandgates.test;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NpcGrowthProfile;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;

/** Exercises transformed native classes in the full pinned pack. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGrowthGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeRegistrationAndTrainingUseOneCharacter(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper)) {
            SocietyHunterProfile profile = fixture.profile();
            NativeGrowthCarrier carrier = carrier(profile);
            NativeGrowthState initial = carrier.hg$getGrowth();
            helper.assertTrue(initial != null && initial.hunterId().equals(profile.hunterId),
                    "Deferred native registration enrolls the existing character identity");

            fixture.data().putHunterProfile(profile);
            helper.assertTrue(initial.equals(carrier.hg$getGrowth()),
                    "Registering the same native character cannot reroll its growth state");

            carrier.hg$setGrowth(withGrowth(initial, NpcGrowthProfile.awaken(E, D, X)));
            long nativeXpBefore = profile.xp;
            int nativeLevelBefore = profile.level;
            profile.trainingSessions++;
            HunterProgressionRules.awardXp(profile, 20);
            NativeGrowthState trained = carrier.hg$getGrowth();
            helper.assertTrue(profile.level == nativeLevelBefore && profile.xp == nativeXpBefore + 21,
                    "The real native method awards its native mastery XP exactly once");
            helper.assertTrue(trained.growth().trainingProgress() == 4
                            && trained.trainingSessions() == profile.trainingSessions
                            && trained.sequence() == initial.sequence() + 1,
                    "The real award hook observes one completed training session");

            long nativeXpAfter = profile.xp;
            NativeSocietyGrowthBridge.onNativeAward(profile, 20);
            NativeSocietyGrowthBridge.onNativeAward(profile, 500);
            helper.assertTrue(trained.equals(carrier.hg$getGrowth()) && profile.xp == nativeXpAfter,
                    "Repeated observation of the same native outcome grants no extra progress or XP");

            profile.trainingSessions++;
            HunterProgressionRules.awardXp(profile, 20);
            helper.assertTrue(carrier.hg$getGrowth().growth().trainingProgress() == 8
                            && profile.xp == nativeXpAfter + 21,
                    "A second real session advances each owning progression system once");

            NativeGrowthState beforeReplacement = carrier.hg$getGrowth();
            SocietyHunterProfile replacement = new SocietyHunterProfile(
                    profile.hunterId, null, "Replacement native record", "A", "Mage");
            replacement.level = 50;
            replacement.potential = 99;
            replacement.awakeningPower = 9000;
            replacement.powerCeiling = 13000;
            replacement.trainingSessions = 12;
            replacement.raids = 3;
            replacement.wins = 1;
            fixture.data().putHunterProfile(replacement);
            helper.assertTrue(fixture.data().getHunterProfile(profile.hunterId) == replacement
                            && beforeReplacement.equals(carrier(replacement).hg$getGrowth()),
                    "Replacing the native record for an existing ID preserves its original growth baseline and checkpoint");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeRegistrationWaitsForCanonicalInitialization(GameTestHelper helper) {
        prepareNativeBridge(helper);
        var server = helper.getLevel().getServer();
        HunterSocietySavedData data = HunterSocietySavedData.get(server.overworld());
        SocietyHunterProfile profile = new SocietyHunterProfile(
                UUID.randomUUID(), null, "HG disposable canonical hunter", "E", "Fighter");
        try (Fixture fixture = new Fixture(data, profile)) {
            // The native canonical registry registers a shell before assigning
            // its final rank, potential and power model. Reproduce that order.
            data.putHunterProfile(profile);
            helper.assertTrue(carrier(profile).hg$getGrowth() == null
                            && carrier(profile).hg$getQuarantinedGrowth() == null,
                    "Putting an unfinished native profile neither freezes nor rejects its temporary baseline");
            profile.canonical = true;
            profile.rank = "S";
            profile.level = 100;
            profile.potential = 95;
            profile.awakeningPower = 250_000;
            profile.powerCeiling = 300_000;
            HunterProgressionRules.recalculatePower(profile);
            helper.assertTrue(profile.awakeningPower == 250_000 && carrier(profile).hg$getGrowth() == null,
                    "Native canonical initialization can finish before hidden growth is assigned");

            SocietyHunterProfile legacyLoaded = SocietyHunterProfile.load(profile.save());
            helper.assertTrue(carrier(legacyLoaded).hg$getGrowth() == null,
                    "Loading a legacy profile without an extension also waits for native initialization");

            NativeSocietyGrowthBridge.tick(server);
            NativeGrowthState enrolled = carrier(profile).hg$getGrowth();
            helper.assertTrue(enrolled != null && enrolled.baseAwakeningPower() == 250_000
                            && enrolled.basePowerCeiling() == 300_000
                            && enrolled.nativeMasteryPotential() == 95
                            && enrolled.growth().awakeningRank() == X
                            && enrolled.growth().potentialCeiling() == X
                            && profile.awakeningPower == 250_000,
                    "Deferred enrollment preserves the completed exceptional native baseline");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeInactiveOutcomesCannotBankGrowth(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper)) {
            SocietyHunterProfile profile = fixture.profile();
            NativeGrowthCarrier carrier = carrier(profile);
            carrier.hg$setGrowth(withGrowth(carrier.hg$getGrowth(), NpcGrowthProfile.awaken(E, D, X)));
            NpcGrowthProfile originalGrowth = carrier.hg$getGrowth().growth();
            for (HunterLifeStatus inactive : new HunterLifeStatus[]{HunterLifeStatus.DEAD, HunterLifeStatus.RETIRED}) {
                profile.status = inactive;
                profile.retirementRequested = false;
                profile.trainingSessions++;
                HunterProgressionRules.awardXp(profile, 20);
                NativeGrowthState consumed = carrier.hg$getGrowth();
                helper.assertTrue(consumed.growth().equals(originalGrowth)
                                && consumed.trainingSessions() == profile.trainingSessions,
                        "An inactive character consumes outcome checkpoints without earning growth");
                profile.status = HunterLifeStatus.ACTIVE;
                NativeSocietyGrowthBridge.onNativeAward(profile, 20);
                helper.assertTrue(consumed.equals(carrier.hg$getGrowth()),
                        "Reactivation cannot replay outcomes discarded while inactive");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativePresenceUsesStableProfileIdentity(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper)) {
            HunterEntity first = hunter(helper);
            HunterEntity replacement = hunter(helper);
            bind(first, fixture.profile().hunterId);
            bind(replacement, fixture.profile().hunterId);
            helper.assertTrue(!first.getUUID().equals(replacement.getUUID()),
                    "The two native incarnations have distinct entity UUIDs");
            var originalStatus = NativeSocietyGrowthBridge.publicStatus(first);
            var replacementStatus = NativeSocietyGrowthBridge.publicStatus(replacement);
            helper.assertTrue(originalStatus.isPresent() && originalStatus.equals(replacementStatus),
                    "Replacing an entity retains the registered status of its native character");

            HunterEntity unmanaged = hunter(helper);
            unmanaged.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID,
                    fixture.profile().hunterId.toString());
            helper.assertTrue(NativeSocietyGrowthBridge.publicStatus(unmanaged).isEmpty(),
                    "A profile tag alone does not authorize an unmanaged hunter");

            bind(replacement, UUID.randomUUID());
            helper.assertTrue(NativeSocietyGrowthBridge.publicStatus(replacement).isEmpty(),
                    "Unknown profile identifiers do not implicitly create a new character");
            replacement.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, "invalid-uuid");
            helper.assertTrue(NativeSocietyGrowthBridge.publicStatus(replacement).isEmpty(),
                    "Malformed profile identifiers are ignored");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeProfileRoundtripPreservesGrowthAndOutcomeCheckpoint(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper)) {
            SocietyHunterProfile profile = fixture.profile();
            NativeGrowthCarrier original = carrier(profile);
            original.hg$setGrowth(withGrowth(original.hg$getGrowth(), NpcGrowthProfile.awaken(E, D, X)));
            profile.trainingSessions++;
            HunterProgressionRules.awardXp(profile, 20);
            NativeGrowthState expected = original.hg$getGrowth();

            CompoundTag saved = profile.save();
            helper.assertTrue(saved.contains(NativeGrowthCodec.TAG_KEY, Tag.TAG_COMPOUND),
                    "The actual native serializer includes the private growth extension");
            SocietyHunterProfile loaded = SocietyHunterProfile.load(saved);
            helper.assertTrue(loaded.hunterId.equals(profile.hunterId)
                            && expected.equals(carrier(loaded).hg$getGrowth())
                            && loaded.trainingSessions == profile.trainingSessions
                            && loaded.xp == profile.xp,
                    "Native identity, mastery and extension checkpoint survive the same record roundtrip");

            NativeSocietyGrowthBridge.enroll(loaded);
            NativeSocietyGrowthBridge.onNativeAward(loaded, 20);
            helper.assertTrue(expected.equals(carrier(loaded).hg$getGrowth()) && loaded.xp == profile.xp,
                    "Restoring a native profile does not reroll it or replay its saved reward");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeSocietyDiskSaveKeepsGrowthInTheSameCharacterRecord(GameTestHelper helper) {
        Path directory = null;
        try (Fixture fixture = fixture(helper)) {
            SocietyHunterProfile profile = fixture.profile();
            NativeGrowthCarrier carrier = carrier(profile);
            carrier.hg$setGrowth(withGrowth(carrier.hg$getGrowth(), NpcGrowthProfile.awaken(E, D, X)));
            profile.trainingSessions++;
            HunterProgressionRules.awardXp(profile, 20);
            NativeGrowthState expected = carrier.hg$getGrowth();

            // A separate native SavedData object keeps this disk fixture small
            // and never saves or replaces the live world's society file.
            HunterSocietySavedData nativeData = new HunterSocietySavedData();
            nativeData.putHunterProfile(profile);
            directory = Files.createTempDirectory("hg-native-society-");
            String fileId = "native_society_fixture";
            var registries = helper.getLevel().registryAccess();
            var storage = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
            storage.set(fileId, nativeData);
            storage.save();
            IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(Files.isRegularFile(directory.resolve(fileId + ".dat")),
                    "Vanilla storage writes the actual native Hunter Society SavedData file");

            var reopened = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
            CompoundTag disk = reopened.readTagFromDisk(fileId, null,
                    SharedConstants.getCurrentVersion().getDataVersion().getVersion());
            var hunters = disk.getCompound("data").getList("hunters", Tag.TAG_COMPOUND);
            helper.assertTrue(hunters.size() == 1, "The native saver writes the isolated fixture character");
            // The native whole-society factory is private. Use its public
            // character loader on the record read by fresh vanilla storage.
            // This proves real disk persistence, not a complete server restart.
            SocietyHunterProfile restored = SocietyHunterProfile.load(hunters.getCompound(0));
            helper.assertTrue(restored.hunterId.equals(profile.hunterId)
                            && restored.trainingSessions == profile.trainingSessions
                            && restored.xp == profile.xp
                            && expected.equals(carrier(restored).hg$getGrowth()),
                    "Native progress and its private extension survive together in one disk record");
            NativeSocietyGrowthBridge.onNativeAward(restored, 20);
            helper.assertTrue(expected.equals(carrier(restored).hg$getGrowth()),
                    "Reloading the disk checkpoint cannot award the saved activity twice");
        } catch (IOException failure) {
            throw new IllegalStateException("Could not exercise native society disk storage", failure);
        } finally {
            if (directory != null) {
                IOUtilities.waitUntilIOWorkerComplete();
                try (var paths = Files.walk(directory)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
                } catch (IOException failure) {
                    throw new IllegalStateException("Could not clean native society disk fixture", failure);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeProfileQuarantinesInvalidExtensionWithoutLosingCharacter(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper)) {
            CompoundTag nativeSave = fixture.profile().save();
            CompoundTag future = nativeSave.getCompound(NativeGrowthCodec.TAG_KEY).copy();
            future.putInt("schema", 99);
            assertQuarantined(helper, nativeSave, future);
            assertQuarantined(helper, nativeSave, StringTag.valueOf("unrecognized native growth payload"));
            CompoundTag incomplete = new CompoundTag();
            incomplete.putInt("schema", 1);
            assertQuarantined(helper, nativeSave, incomplete);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void extendedStrengthUsesNativeNumericPowerAndSafeRank(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper)) {
            SocietyHunterProfile profile = fixture.profile();
            NativeGrowthCarrier carrier = carrier(profile);
            NativeGrowthState strong = withGrowth(carrier.hg$getGrowth(),
                    new NpcGrowthProfile(E, SS, SS, X, S, 0));
            carrier.hg$setGrowth(strong);
            profile.rank = "S";
            profile.level = 100;

            HunterProgressionRules.recalculatePower(profile);
            helper.assertTrue(profile.awakeningPower == strong.projectedAwakeningPower()
                            && profile.powerCeiling == strong.projectedPowerCeiling()
                            && profile.power > strong.basePowerCeiling()
                            && profile.power <= profile.powerCeiling,
                    "The native recalculation hook uses extended numeric strength within its saved cap");
            helper.assertTrue("S".equals(profile.rank) && HunterProgressionRules.rankScore(profile.rank) == 6,
                    "Extended strength never writes an unsupported native rank string");
            helper.assertTrue(carrier.hg$getGrowth().growth().currentRank() == SS
                            && carrier.hg$getGrowth().growth().potentialCeiling() == X,
                    "Native power projection preserves the private extended rank and absolute ceiling");
        }
        helper.succeed();
    }

    private static void assertQuarantined(GameTestHelper helper, CompoundTag nativeSave, Tag malformed) {
        CompoundTag input = nativeSave.copy();
        input.put(NativeGrowthCodec.TAG_KEY, malformed.copy());
        SocietyHunterProfile loaded = SocietyHunterProfile.load(input);
        NativeGrowthCarrier carrier = carrier(loaded);
        helper.assertTrue(loaded.hunterId.equals(nativeSave.getUUID("hunterId"))
                        && loaded.name.equals(nativeSave.getString("name"))
                        && carrier.hg$getGrowth() == null
                        && malformed.equals(carrier.hg$getQuarantinedGrowth()),
                "Invalid private data is quarantined without throwing away the native character");
        NativeSocietyGrowthBridge.enroll(loaded);
        loaded.trainingSessions++;
        HunterProgressionRules.awardXp(loaded, 20);
        helper.assertTrue(carrier.hg$getGrowth() == null
                        && malformed.equals(loaded.save().get(NativeGrowthCodec.TAG_KEY)),
                "Enrollment and native training preserve quarantined data instead of rerolling it");
    }

    private static NativeGrowthState withGrowth(NativeGrowthState source, NpcGrowthProfile growth) {
        return new NativeGrowthState(source.hunterId(), growth, source.curve(),
                source.baseAwakeningPower(), source.basePowerCeiling(), source.nativeMasteryPotential(),
                source.trainingSessions(), source.raids(), source.wins(), source.lastEvaluationCycle(),
                source.sequence());
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static HunterEntity hunter(GameTestHelper helper) {
        HunterEntity hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        helper.assertTrue(hunter != null, "The pinned native hunter entity type can be created");
        return hunter;
    }

    private static void bind(HunterEntity hunter, UUID profileId) {
        hunter.getPersistentData().putBoolean(HunterPresenceManager.TAG_MANAGED, true);
        hunter.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, profileId.toString());
    }

    private static Fixture fixture(GameTestHelper helper) {
        prepareNativeBridge(helper);
        HunterSocietySavedData data = HunterSocietySavedData.get(helper.getLevel().getServer().overworld());
        SocietyHunterProfile profile = new SocietyHunterProfile(
                UUID.randomUUID(), null, "HG disposable native hunter", "E", "Fighter");
        profile.level = 1;
        profile.potential = 50;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        helper.assertTrue(carrier(profile).hg$getGrowth() == null,
                "A native registration queues growth initialization until the next bridge tick");
        NativeSocietyGrowthBridge.tick(helper.getLevel().getServer());
        return new Fixture(data, profile);
    }

    private static void prepareNativeBridge(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        NpcGuildBootstrap.ensureNpcGuildsNow(server);
        HunterSocietySavedData data = HunterSocietySavedData.get(server.overworld());
        // Let the native public initialization path finish its own bounded
        // history replay. Normal fresh GameTest worlds need only one call.
        for (int cycles = 0; cycles < 366 && !data.isWorldAgeInitialized(); cycles++) {
            HunterSocietySimulation.tick(server);
        }
        helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                "The native population and existing-world history finish before new growth starts");
        // Reset only transient bridge work queues after bootstrap, so this
        // test's next registration is processed in one bounded tick.
        NativeSocietyGrowthBridge.start(server);
    }

    private record Fixture(HunterSocietySavedData data, SocietyHunterProfile profile) implements AutoCloseable {
        @Override
        public void close() {
            // The native API exposes the map's backed values collection. Remove
            // only this test's unique profile, leaving all native society state intact.
            SocietyHunterProfile current = data.getHunterProfile(profile.hunterId);
            if (current != null) data.allHunterProfiles().remove(current);
            data.setDirty();
        }
    }
}
