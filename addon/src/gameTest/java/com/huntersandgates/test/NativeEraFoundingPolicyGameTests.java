package com.huntersandgates.test;

import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.generation.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native serialization/transaction fixtures; these do not claim fresh-world rendered roster acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeEraFoundingPolicyGameTests {
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void allFourFrozenPoliciesCommitAndPersistOnlyWithMatchingHistory(GameTestHelper helper) throws Exception {
        long seed = helper.getLevel().getSeed();
        for (var era : SocietyGenerationPlan.Era.values()) {
            var prepared = prepared(seed, era);
            var owner = new HunterSocietySavedData();
            var generation = (SocietyGenerationCarrier) (Object) owner;
            var historyOwner = (ChronicleCarrier) (Object) owner;
            helper.assertTrue(!prepared.install(owner)
                            && generation.hg$getGenerationSnapshot().status() == SocietyGenerationStorage.Status.ABSENT,
                    "Frozen era policy cannot install without matching authoritative chronology");
            var history = history(seed, prepared.settings());
            var wrong = WorldChronicle.newWorld(seed, prepared.settings().plan().seed(), 0,
                    era == SocietyGenerationPlan.Era.VETERAN ? WorldChronicle.Era.DEVELOPING : WorldChronicle.Era.VETERAN,
                    history.regions());
            helper.assertTrue(!prepared.installWithHistory(owner, wrong)
                            && generation.hg$getGenerationSnapshot().status() == SocietyGenerationStorage.Status.ABSENT
                            && historyOwner.hg$getChronicleSnapshot().status() == ChronicleStorage.Status.ABSENT,
                    "Mismatched era preflight leaves both native fields untouched");
            helper.assertTrue(prepared.installWithHistory(owner, history), "Matching policy and history install atomically");
            var saved = owner.save(new CompoundTag(), helper.getLevel().registryAccess());
            var loaded = load(saved, helper.getLevel().registryAccess());
            helper.assertTrue(((SocietyGenerationCarrier) (Object) loaded).hg$getGenerationSnapshot().settings()
                            .equals(prepared.settings())
                            && ((ChronicleCarrier) (Object) loaded).hg$getChronicleSnapshot().chronicle().initialEra().name().equals(era.name())
                            && !prepared.installWithHistory(loaded, history),
                    "Real native save/load retains exact frozen policy and forbids reroll");
            helper.assertTrue(saved.get(SocietyGenerationStorage.TAG_KEY).equals(
                            loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).get(SocietyGenerationStorage.TAG_KEY)),
                    "Native reload retains exact founding bytes");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void realRegisteredFounderNeedsExactCommittedIdentityAndDetachedHistoryCannotPublish(GameTestHelper helper) throws Exception {
        long seed = helper.getLevel().getSeed();
        var prepared = prepared(seed, SocietyGenerationPlan.Era.FIRST_AWAKENING);
        var owner = new HunterSocietySavedData();
        var history = history(seed, prepared.settings());
        helper.assertTrue(prepared.installWithHistory(owner, history), "Disposable native policy fixture initialized");
        UUID id = FoundingEliteIdentity.id(prepared.settings().plan(), 0);
        String name = prepared.independents().names().getFirst();
        var founder = new SocietyHunterProfile(id, null, name, "E", "Fighter");
        founder.createdCycle = 0;
        founder.canonical = false;
        owner.putHunterProfile(founder);
        helper.assertTrue(!NativeEraFoundingHistory.isFounder(owner, founder),
                "Registration before the founding cursor commits is not retained founding evidence");
        ((SocietyGenerationCarrier) (Object) owner).hg$commitIndependentSlot(0, founder);
        helper.assertTrue(NativeEraFoundingHistory.isFounder(owner, founder), "Actual registered and committed saved UUID is a founder");
        var sameName = new SocietyHunterProfile(new UUID(718, 21), null, name, "E", "Fighter");
        owner.putHunterProfile(sameName);
        helper.assertTrue(!NativeEraFoundingHistory.isFounder(owner, sameName), "Matching name cannot impersonate a saved founding UUID");
        var before = history.snapshot();
        NativeEraFoundingHistory.hunterEnrolled(helper.getLevel().getServer(), owner, founder);
        helper.assertTrue(before.equals(history.snapshot()), "A detached native test owner cannot publish into actual-world history");
        var loaded = load(owner.save(new CompoundTag(), helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        helper.assertTrue(NativeEraFoundingHistory.isFounder(loaded, loaded.getHunterProfile(id))
                        && !NativeEraFoundingHistory.isFounder(loaded, founder),
                "Founder identity reconstructs from saved native IDs while stale objects are refused");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void unknownPolicyIsPreservedWithoutUpgradingVersionOneOrErasingHistory(GameTestHelper helper) throws Exception {
        long seed = helper.getLevel().getSeed();
        var prepared = prepared(seed, SocietyGenerationPlan.Era.DEVELOPING);
        var owner = new HunterSocietySavedData();
        helper.assertTrue(prepared.installWithHistory(owner, history(seed, prepared.settings())), "Native transaction fixture initialized");
        var saved = owner.save(new CompoundTag(), helper.getLevel().registryAccess());
        var envelope = saved.getCompound(SocietyGenerationStorage.TAG_KEY);
        byte[] future = envelope.getByteArray("settings"); future[28] = 2;
        envelope.putByteArray("settings", future);
        var loaded = load(saved, helper.getLevel().registryAccess());
        helper.assertTrue(((SocietyGenerationCarrier) (Object) loaded).hg$getGenerationSnapshot().status()
                        == SocietyGenerationStorage.Status.QUARANTINED
                        && ((ChronicleCarrier) (Object) loaded).hg$getChronicleSnapshot().status() == ChronicleStorage.Status.CONFIGURED,
                "Unknown policy cannot replace settings or quarantine independent history data");
        helper.assertTrue(envelope.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())
                        .get(SocietyGenerationStorage.TAG_KEY)), "Unknown policy bytes remain recoverable unchanged");
        var old = new SocietyGenerationSettings(prepared.settings().plan(), true, true, true,
                SocietyGenerationSettings.EventIntensity.NORMAL, true);
        var oldOwner = new HunterSocietySavedData();
        helper.assertTrue(((SocietyGenerationCarrier) (Object) oldOwner).hg$initializeGeneration(old), "Version-one initialization retains its existing contract");
        var oldSaved = oldOwner.save(new CompoundTag(), helper.getLevel().registryAccess());
        var oldLoaded = load(oldSaved, helper.getLevel().registryAccess());
        helper.assertTrue(((SocietyGenerationCarrier) (Object) oldLoaded).hg$getGenerationSnapshot().settings().eraPolicy() == null
                        && oldSaved.get(SocietyGenerationStorage.TAG_KEY).equals(oldLoaded.save(new CompoundTag(),
                        helper.getLevel().registryAccess()).get(SocietyGenerationStorage.TAG_KEY)),
                "A valid version-one native save remains policy-free and byte-identical");
        helper.succeed();
    }

    private static NativeOriginalFoundingCoordinator.Prepared prepared(long worldSeed, SocietyGenerationPlan.Era era) {
        var settings = new SocietyGenerationDraft(SocietyGenerationPlan.Mode.ORIGINAL, 718L, era,
                SocietyGenerationPlan.Population.LARGE, true, true, true,
                SocietyGenerationSettings.EventIntensity.NORMAL, true).resolve(worldSeed);
        return NativeOriginalFoundingCoordinator.prepare(settings, worldSeed);
    }

    private static WorldChronicle history(long seed, SocietyGenerationSettings settings) {
        return WorldChronicle.newWorld(seed, settings.plan().seed(), 0,
                WorldChronicle.Era.valueOf(settings.plan().era().name()),
                List.of(CivicChronicleSource.countryRegion(seed, 0), CivicChronicleSource.countryRegion(seed, 1)));
    }

    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        var method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }
}
