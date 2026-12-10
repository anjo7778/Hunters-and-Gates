package com.huntersandgates.test;

import com.huntersandgates.platform.NpcPowerProfiles;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.society.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.A;

/** Real transformed native serializers and profile replacement, independent of a rendered client. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPowerStorageGameTests {
    @GameTest(template="empty",batch="class_storage_fresh_native",timeoutTicks=40)
    public static void freshNativeClassStorageNeverCreatesIndependentProgressionOrClaims(GameTestHelper helper){
        try(var fixture=fixture(helper)){
            fixture.profile().level=85;
            var holder=com.huntersandgates.policy.PowerHolder.nativeHunter(fixture.profile().hunterId);
            var before=com.huntersandgates.policy.PowerPolicyServer.ownedFamilies(helper.getLevel().getServer(),holder);
            var hunter=hunter(helper,fixture.profile());
            NativePowerStorage.ensure(hunter);
            var initial=carrier(fixture.profile()).hg$getPowers();
            helper.assertTrue(initial!=null&&initial.familyId().equals("reinforcement")
                            &&initial.earnedMastery()==PowerMastery.MASTER&&initial.portfolio().families().isEmpty(),
                    "Fresh class storage mirrors native progress without an independent family portfolio");
            NativeSocietyPowerBridge.portfolio(hunter);NativePowerStorage.ensure(hunter);
            helper.assertTrue(NativeSocietyPowerBridge.mastery(hunter).isPresent()
                            &&NativeSocietyPowerBridge.effectiveMastery(hunter,"reinforcement").isPresent()
                            &&NativeSocietyPowerBridge.effectiveMastery(hunter,"fire").isEmpty(),
                    "Ordinary native class decisions can read their actual native level/cap without inventing a family portfolio or off-class mastery");
            NativePowerStorage.observeExistingHoldings(helper.getLevel().getServer());
            helper.assertTrue(initial.equals(carrier(fixture.profile()).hg$getPowers())
                            &&before.equals(com.huntersandgates.policy.PowerPolicyServer.ownedFamilies(helper.getLevel().getServer(),holder)),
                    "Repeated reads, ensure and bootstrap do not start family mastery or claims");
            var restored=SocietyHunterProfile.load(fixture.profile().save());
            helper.assertTrue(initial.equals(carrier(restored).hg$getPowers())&&restored.hunterClass.equals("Fighter")
                            &&restored.level==85,"Actual native serializer preserves the class cache and native progress exactly");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void pendingMetadataWaitsForANativeClassRatherThanAnIndependentNpcDraw(GameTestHelper helper) {
        try (var policy = PowerAcquisitionGameTests.policyScope(helper); var fixture = fixture(helper)) {
            policy.only(null);
            carrier(fixture.profile()).hg$setGrowth(null);
            fixture.profile().level = 85;
            fixture.profile().hunterClass="Unassessed";
            var oldPresence = hunter(helper, fixture.profile());
            oldPresence.getPersistentData().putString("huntersgates_hidden_potential_v1", "A");
            AbilityCooldowns.set(oldPresence, "huntersgates", "gaster_blaster", 160);
            invokeNativePresence("discardManaged", new Class<?>[]{ServerLevel.class, HunterEntity.class},
                    helper.getLevel(), oldPresence);
            var pending = carrier(fixture.profile()).hg$getPendingPowers();
            helper.assertTrue(pending != null && !pending.hasFamily() && pending.previousPotential() == A,
                    "Native discard retains metadata while the saved Hunter has no recognized native class");
            long deadline = pending.unassigned().readyAt().get("gaster_blaster");
            var loaded = SocietyHunterProfile.load(fixture.profile().save());
            fixture.data().putHunterProfile(loaded);
            NativeSocietyGrowthBridge.enroll(loaded);
            var awaitingFamily = carrier(loaded).hg$getPendingPowers();
            helper.assertTrue(awaitingFamily != null && !awaitingFamily.hasFamily()
                            && awaitingFamily.previousPotential() == null
                            && carrier(loaded).hg$getGrowth().growth().potentialCeiling() == A
                            && carrier(loaded).hg$getPowers() == null,
                    "Enrollment consumes inherited potential before earned outcomes while native class binding remains unavailable");

            var reloaded = SocietyHunterProfile.load(loaded.save());
            fixture.data().putHunterProfile(reloaded);
            helper.assertTrue(awaitingFamily.equals(carrier(reloaded).hg$getPendingPowers()),
                    "Another native save preserves the unassigned form after inherited potential was consumed");
            policy.only("lightning");
            helper.assertTrue(!NativePowerStorage.bindPending(reloaded)
                            &&awaitingFamily.equals(carrier(reloaded).hg$getPendingPowers()),
                    "An old family draw pool cannot supply a missing native class or alter its pending metadata");
            var claims=com.huntersandgates.policy.PowerPolicyServer.ownedFamilies(helper.getLevel().getServer(),
                    com.huntersandgates.policy.PowerHolder.nativeHunter(reloaded.hunterId));
            reloaded.hunterClass="Fighter";
            helper.assertTrue(NativePowerStorage.bindPending(reloaded),
                    "An actual saved native class allows its cooldown compatibility state to bind");
            var bound = carrier(reloaded).hg$getPowers();
            helper.assertTrue(bound.familyId().equals("reinforcement")
                            && bound.readyAt().get("gaster_blaster") == deadline
                            && bound.earnedMastery() == PowerMastery.fromNativeLevel(reloaded.level)
                            && bound.portfolio().families().isEmpty()
                            && carrier(reloaded).hg$getPendingPowers() == null
                            && carrier(reloaded).hg$getGrowth().growth().potentialCeiling() == A
                            &&claims.equals(com.huntersandgates.policy.PowerPolicyServer.ownedFamilies(helper.getLevel().getServer(),
                                com.huntersandgates.policy.PowerHolder.nativeHunter(reloaded.hunterId))),
                    "Native class binding retains deadlines/potential, mirrors the native level and creates no independent family claim");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void schemaOneLoadsWithoutRerollAndMasteryCheckpointUpgradesOnEnsure(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            fixture.profile().level = 61;
            var oldState = new NativePowerState(fixture.profile().hunterId, "sans", 500,
                    Map.of("gaster_blaster", 900L));
            var encoded = NativePowerCodec.write(oldState);
            encoded.putInt("schema", 1);
            encoded.remove("earned_mastery");
            var saved = fixture.profile().save();
            saved.put(NativePowerCodec.TAG_KEY, encoded);
            var loaded = SocietyHunterProfile.load(saved);
            helper.assertTrue(carrier(loaded).hg$getPowers().equals(oldState),
                    "The published schema-one assignment and deadlines decode unchanged with an initial mastery checkpoint");
            var oldPending = NativePowerCodec.writeMigration(new NativePowerMigration(oldState, A));
            oldPending.putInt("schema", 1);
            oldPending.put("powers", encoded.copy());
            var pendingSave = saved.copy();
            pendingSave.put(NativePowerCodec.TAG_KEY, oldPending);
            var pendingProfile = SocietyHunterProfile.load(pendingSave);
            helper.assertTrue(new NativePowerMigration(oldState, A).equals(carrier(pendingProfile).hg$getPendingPowers())
                            && carrier(pendingProfile).hg$getPowers() == null,
                    "Published schema-one pending migrations also retain identity, potential and deadlines before binding");
            fixture.data().putHunterProfile(loaded);
            NativePowerStorage.ensure(hunter(helper, loaded));
            var upgraded = carrier(loaded).hg$getPowers();
            helper.assertTrue(upgraded.familyId().equals("sans") && upgraded.globalReadyAt() == 500
                            && upgraded.readyAt().equals(oldState.readyAt())
                            && upgraded.earnedMastery() == PowerMastery.EXPERT,
                    "Explicit ensure observes native earned level without replacing family or cooldowns");
            var roundtrip = SocietyHunterProfile.load(loaded.save());
            helper.assertTrue(upgraded.equals(carrier(roundtrip).hg$getPowers())
                            && loaded.save().getCompound(NativePowerCodec.TAG_KEY).getInt("schema") == 3
                            && loaded.save().getCompound(NativePowerCodec.TAG_KEY).contains("portfolio",10),
                    "The legacy checkpoint and portfolio field are saved in schema three by the real native serializer");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void resourceCommitsCannotReplaceFamilyOrEraseEarnedMastery(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            fixture.profile().level = 81;
            var hunter = hunter(helper, fixture.profile());
            hunter.getPersistentData().putString("huntersgates_family_v1", "sans");
            NativePowerStorage.ensure(hunter);
            var initial = NativePowerStorage.state(hunter).orElseThrow();
            for (var forbidden : new NativePowerState[]{
                    new NativePowerState(initial.hunterId(), "lightning", 0, Map.of(), initial.earnedMastery()),
                    new NativePowerState(initial.hunterId(), "sans", 0, Map.of(), PowerMastery.BEGINNER)}) {
                boolean refused = false;
                try { NativePowerStorage.setState(hunter, forbidden); }
                catch (IllegalStateException expected) { refused = true; }
                helper.assertTrue(refused && NativePowerStorage.state(hunter).orElseThrow().equals(initial),
                        "A resource commit cannot bypass acquisition or erase earned progression");
            }
            long now = helper.getLevel().getServer().overworld().getGameTime();
            var next = initial.afterCast("gaster_blaster", now, 160, 20);
            NativePowerStorage.setState(hunter, next);
            helper.assertTrue(next.equals(NativePowerStorage.state(hunter).orElseThrow())
                            && next.earnedMastery() == PowerMastery.MASTER,
                    "An ordinary same-family resource commit preserves mastery and its deadlines");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeSaveAndDiscardStageLegacyUntilOffscreenEnrollment(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            carrier(fixture.profile()).hg$setGrowth(null);
            var oldPresence = hunter(helper, fixture.profile());
            oldPresence.getPersistentData().putString("huntersgates_family_v1", "sans");
            oldPresence.getPersistentData().putString("huntersgates_hidden_potential_v1", "A");
            AbilityCooldowns.set(oldPresence, "huntersgates", "gaster_blaster", 160);
            invokeNativePresence("savePhysicalState",
                    new Class<?>[]{SocietyHunterProfile.class, HunterEntity.class, long.class},
                    fixture.profile(), oldPresence, helper.getLevel().getGameTime());
            var pending = carrier(fixture.profile()).hg$getPendingPowers();
            helper.assertTrue(pending != null && pending.powers().familyId().equals("sans")
                            && carrier(fixture.profile()).hg$getGrowth() == null
                            && NativePowerStorage.state(oldPresence).isEmpty()
                            && !NativePowerStorage.eligible(oldPresence),
                    "Native physical-state capture preserves legacy identity without enrolling growth or enabling powers");
            invokeNativePresence("discardManaged", new Class<?>[]{ServerLevel.class, HunterEntity.class},
                    helper.getLevel(), oldPresence);
            helper.assertTrue(oldPresence.isRemoved(), "The actual native discard path ran");

            var loaded = SocietyHunterProfile.load(fixture.profile().save());
            helper.assertTrue(pending.equals(carrier(loaded).hg$getPendingPowers())
                            && carrier(loaded).hg$getGrowth() == null && carrier(loaded).hg$getPowers() == null,
                    "A save and reload before growth enrollment preserves the pending assignment and converted deadline");
            // A native replacement carrying another identity must inherit the staged record.
            carrier(loaded).hg$setPendingPowers(null);
            carrier(loaded).hg$setPowers(new NativePowerState(loaded.hunterId, "lightning", 0, Map.of()));
            fixture.data().putHunterProfile(loaded);
            helper.assertTrue(pending.equals(carrier(loaded).hg$getPendingPowers())
                            && carrier(loaded).hg$getPowers() == null,
                    "Same-character replacement preserves staged identity before any replacement presence exists");

            NativeSocietyGrowthBridge.enroll(loaded);
            helper.assertTrue(pending.powers().equals(carrier(loaded).hg$getPowers())
                            && carrier(loaded).hg$getGrowth().growth().potentialCeiling() == A
                            && carrier(loaded).hg$getPendingPowers() == null,
                    "Normal offscreen enrollment consumes the pending identity before earned growth can start");
            var savedPower = loaded.save().getCompound(NativePowerCodec.TAG_KEY);
            helper.assertTrue(!savedPower.contains("migration") && !savedPower.contains("previous_potential")
                            && NativePowerCodec.read(savedPower).equals(pending.powers()),
                    "Binding removes temporary potential and saves only the stable character power state");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void directDiscardPreservesMissingFamilyMetadataBeforeReplacementTags(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            carrier(fixture.profile()).hg$setGrowth(null);
            var oldPresence = hunter(helper, fixture.profile());
            oldPresence.getPersistentData().putString("huntersgates_hidden_potential_v1", "A");
            AbilityCooldowns.set(oldPresence, "huntersgates", "gaster_blaster", 160);
            invokeNativePresence("discardManaged", new Class<?>[]{ServerLevel.class, HunterEntity.class},
                    helper.getLevel(), oldPresence);
            var pending = carrier(fixture.profile()).hg$getPendingPowers();
            helper.assertTrue(pending != null && !pending.hasFamily()
                            && pending.unassigned().readyAt().containsKey("gaster_blaster"),
                    "Direct native discard preserves unassigned metadata without bypassing acquisition policy");
            var replacement = hunter(helper, fixture.profile());
            replacement.getPersistentData().putString("huntersgates_family_v1", "sans");
            replacement.getPersistentData().putString("huntersgates_hidden_potential_v1", "X");
            AbilityCooldowns.set(replacement, "huntersgates", "gaster_blaster", 9999);
            NativePowerStorage.ensure(replacement);
            helper.assertTrue(pending.equals(carrier(fixture.profile()).hg$getPendingPowers())
                            && carrier(fixture.profile()).hg$getGrowth() == null,
                    "Replacement tags cannot change or restart an already captured migration");
            NativeSocietyGrowthBridge.enroll(fixture.profile());
            var bound = NativePowerStorage.state(replacement).orElseThrow();
            helper.assertTrue(!bound.familyId().equals("sans")
                            && bound.readyAt().equals(pending.unassigned().readyAt())
                            && carrier(fixture.profile()).hg$getGrowth().growth().potentialCeiling() == A,
                    "Binding follows the native class and retains the original ceiling and absolute deadline");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unknownStagedFamilyRemainsArchivedWithoutReplacingTheNativeClass(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var pending = new NativePowerMigration(new NativePowerState(fixture.profile().hunterId,
                    "future_family", 0, Map.of("future_ability", 1200L)), A);
            var saved = fixture.profile().save();
            saved.put(NativePowerCodec.TAG_KEY, NativePowerCodec.writeMigration(pending));
            var loaded = SocietyHunterProfile.load(saved);
            fixture.data().putHunterProfile(loaded);
            helper.assertTrue(NativePowerStorage.bindPending(loaded), "Saved pending state can bind after growth exists");
            var replacement = hunter(helper, loaded);
            replacement.getPersistentData().putString("huntersgates_family_v1", "sans");
            NativePowerStorage.ensure(replacement);
            helper.assertTrue(pending.powers().equals(NativePowerStorage.state(replacement).orElseThrow())
                            &&com.huntersandgates.classes.HunterClassAccess.role(replacement).orElseThrow()
                                ==com.huntersandgates.classes.HunterRole.FIGHTER
                            &&NpcPowerProfiles.family(replacement).orElseThrow().id().equals("reinforcement")
                            &&!com.huntersandgates.power.PowerCombat.canUseAbility(replacement,"bone_barrage"),
                    "Unknown staged bytes stay archived; the authenticated native class owns the active kit and old presence tags grant nothing");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void legacyFamilyPotentialAndNativeCooldownMigrateOnlyOnce(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var hunter = hunter(helper, fixture.profile());
            hunter.getPersistentData().putString("huntersgates_family_v1", "sans");
            hunter.getPersistentData().putString("huntersgates_hidden_potential_v1", "A");
            AbilityCooldowns.set(hunter, "huntersgates", "gaster_blaster", 160);
            NativePowerStorage.ensure(hunter);
            var bound = NativePowerStorage.state(hunter).orElseThrow();
            long now = helper.getLevel().getServer().overworld().getGameTime();
            helper.assertTrue(bound.familyId().equals("sans") && bound.hunterId().equals(fixture.profile().hunterId)
                            && !bound.ready("gaster_blaster", now),
                    "A published entity assignment and real native cooldown migrate to stable character storage");
            helper.assertTrue(carrier(fixture.profile()).hg$getGrowth().growth().potentialCeiling() == A,
                    "The old hidden ceiling is preserved before earned growth begins");

            var replacement = hunter(helper, fixture.profile());
            replacement.getPersistentData().putString("huntersgates_family_v1", "lightning");
            replacement.getPersistentData().putString("huntersgates_hidden_potential_v1", "X");
            NativePowerStorage.ensure(replacement);
            helper.assertTrue(!hunter.getUUID().equals(replacement.getUUID())
                            && NativePowerStorage.state(replacement).orElseThrow().equals(bound)
                            && NpcPowerProfiles.family(replacement).orElseThrow().id().equals("reinforcement")
                            &&!com.huntersandgates.power.PowerCombat.canUseAbility(replacement,"bone_barrage")
                            && NpcPowerProfiles.potential(replacement).orElseThrow().ceiling().name().equals("A"),
                    "A different presence cannot replace archived history, cooldown or hidden ceiling; native class controls active skills");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeRoundtripAndReplacementKeepPowerStateWithFatigue(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var hunter = hunter(helper, fixture.profile());
            hunter.getPersistentData().putString("huntersgates_family_v1", "sans");
            NativePowerStorage.ensure(hunter);
            var expected = new NativePowerState(fixture.profile().hunterId, "sans", 1000,
                    Map.of("gaster_blaster", 1200L));
            NativePowerStorage.setState(hunter, expected);
            fixture.profile().combatFatigue = 27;
            var saved = fixture.profile().save();
            helper.assertTrue(saved.contains(NativePowerCodec.TAG_KEY, Tag.TAG_COMPOUND),
                    "Native character serialization includes the extension");
            var loaded = SocietyHunterProfile.load(saved);
            helper.assertTrue(expected.equals(carrier(loaded).hg$getPowers()) && loaded.combatFatigue == 27,
                    "Native fatigue and all private cast deadlines survive the same profile record");

            var replacement = new SocietyHunterProfile(fixture.profile().hunterId, null, "Replacement", "S", "Mage");
            carrier(replacement).hg$setPowers(new NativePowerState(replacement.hunterId, "lightning", 0, Map.of()));
            fixture.data().putHunterProfile(replacement);
            helper.assertTrue(expected.equals(carrier(replacement).hg$getPowers()),
                    "Native replacement cannot reroll family or clear cast deadlines");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void futureAndMalformedPowersPreserveNativeGrowthAndOriginalTag(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var nativeSave = fixture.profile().save();
            var future = new CompoundTag();
            future.putInt("schema", NativePowerCodec.SCHEMA + 1);
            future.putString("future_data", "preserve");
            var pending = NativePowerCodec.writeMigration(new NativePowerMigration(
                    new NativePowerState(fixture.profile().hunterId, "sans", 0, Map.of()), A));
            var futurePending = pending.copy();
            futurePending.putInt("schema", NativePowerCodec.SCHEMA + 1);
            var invalidPotential = pending.copy();
            invalidPotential.putInt("previous_potential", 3);
            var invalidKind = pending.copy();
            invalidKind.putString("migration", "future_migration");
            var mixedForms = pending.copy();
            mixedForms.putString("family", "lightning");
            var foreignIdentity = NativePowerCodec.writeMigration(new NativePowerMigration(
                    new NativePowerState(UUID.randomUUID(), "sans", 0, Map.of()), A));
            for (Tag malformed : new Tag[]{future, StringTag.valueOf("wrong type"),
                    futurePending, invalidPotential, invalidKind, mixedForms, foreignIdentity}) {
                var input = nativeSave.copy();
                input.put(NativePowerCodec.TAG_KEY, malformed.copy());
                var loaded = SocietyHunterProfile.load(input);
                helper.assertTrue(loaded.hunterId.equals(fixture.profile().hunterId)
                                && carrier(loaded).hg$getGrowth() != null
                                && carrier(loaded).hg$getPowers() == null
                                && carrier(loaded).hg$getPendingPowers() == null
                                && malformed.equals(loaded.save().get(NativePowerCodec.TAG_KEY)),
                        "Power quarantine preserves the native character, independent growth and original encoded data");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void invalidLegacyAssignmentCannotSilentlyReroll(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var hunter = hunter(helper, fixture.profile());
            hunter.getPersistentData().putInt("huntersgates_family_v1", 3);
            var originalGrowth = carrier(fixture.profile()).hg$getGrowth();
            carrier(fixture.profile()).hg$setGrowth(null);
            invokeNativePresence("discardManaged", new Class<?>[]{ServerLevel.class, HunterEntity.class},
                    helper.getLevel(), hunter);
            var originalTag = carrier(fixture.profile()).hg$getQuarantinedPowers().copy();
            helper.assertTrue(carrier(fixture.profile()).hg$getGrowth() == null
                            && carrier(fixture.profile()).hg$getPendingPowers() == null
                            && ((CompoundTag) originalTag).getInt("huntersgates_family_v1") == 3,
                    "Malformed legacy data is preserved before native discard without early growth enrollment");
            carrier(fixture.profile()).hg$setGrowth(originalGrowth);
            hunter.getPersistentData().remove("huntersgates_family_v1");
            NativePowerStorage.ensure(hunter);
            helper.assertTrue(NativePowerStorage.state(hunter).isEmpty()
                            && originalGrowth.equals(carrier(fixture.profile()).hg$getGrowth())
                            && originalTag.equals(fixture.profile().save().get(NativePowerCodec.TAG_KEY)),
                    "Malformed old family state is preserved and blocks enrollment instead of becoming a fresh draw");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void uninitializedAndUnknownProfilesCannotGainPowerState(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var hunter = hunter(helper, fixture.profile());
            var growth = carrier(fixture.profile()).hg$getGrowth();
            carrier(fixture.profile()).hg$setGrowth(null);
            NativePowerStorage.ensure(hunter);
            helper.assertTrue(NativePowerStorage.state(hunter).isEmpty(),
                    "Power enrollment waits for initialized character growth");
            carrier(fixture.profile()).hg$setGrowth(growth);
            hunter.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, UUID.randomUUID().toString());
            NativePowerStorage.ensure(hunter);
            helper.assertTrue(NativePowerStorage.state(hunter).isEmpty() && !NativePowerStorage.eligible(hunter),
                    "Unknown native character references cannot create power state");
        }
        helper.succeed();
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    /** Exercise only this fixture's actual native path; never reconcile/reset the shared test server. */
    private static void invokeNativePresence(String method, Class<?>[] parameters, Object... arguments) {
        try {
            var nativeMethod = HunterPresenceManager.class.getDeclaredMethod(method, parameters);
            nativeMethod.setAccessible(true);
            nativeMethod.invoke(null, arguments);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Could not exercise native presence " + method, failure);
        }
    }

    private static HunterEntity hunter(GameTestHelper helper, SocietyHunterProfile profile) {
        var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        helper.assertTrue(hunter != null, "Native hunter type exists");
        hunter.getPersistentData().putBoolean(HunterPresenceManager.TAG_MANAGED, true);
        hunter.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, profile.hunterId.toString());
        return hunter;
    }

    private static Fixture fixture(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        NpcGuildBootstrap.ensureNpcGuildsNow(server);
        var data = HunterSocietySavedData.get(server.overworld());
        for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(server);
        helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(), "Native society initialized");
        NativeSocietyGrowthBridge.start(server);
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HG power storage fixture", "E", "Fighter");
        profile.level = 1;
        profile.potential = 50;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        NativeSocietyGrowthBridge.tick(server);
        helper.assertTrue(carrier(profile).hg$getGrowth() != null, "Native growth initialized");
        return new Fixture(data, profile);
    }

    private record Fixture(HunterSocietySavedData data, SocietyHunterProfile profile) implements AutoCloseable {
        @Override public void close() {
            var current = data.getHunterProfile(profile.hunterId);
            if (current != null) data.allHunterProfiles().remove(current);
            data.setDirty();
        }
    }
}
