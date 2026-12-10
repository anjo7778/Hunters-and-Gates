package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.StringTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native profile integration; omitted by the existing withoutSociety source boundary. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void shadowCandidacyCannotSubstituteDarknessForItsRestrictedNecromancyPrimary(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var original = PowerPolicyServer.policy(server);
        var data = HunterSocietySavedData.get(server.overworld());
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Shadow primary restriction fixture", "E", "Mage");
        var carrier = (NativeGrowthCarrier) (Object) profile;
        carrier.hg$setGrowth(NativeGrowthState.enroll(profile.hunterId, NpcGrowthProfile.HumanRank.E,
                100, 200, 50, 0, 0, 0, 0));
        carrier.hg$setPowers(NativePowerState.fresh(profile.hunterId, "darkness"));
        data.putHunterProfile(profile);
        try {
            var shadowOnly=com.huntersandgates.test.monarch.NativeSocietyMonarchQualificationFixture
                    .restrictOtherAdvancements(original,"shadow").withMonarchs(
                        new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,1_000_000));
            var blocked=new java.util.LinkedHashMap<>(shadowOnly.families());
            var rule=blocked.get("necromancy");
            blocked.put("necromancy",new PowerPolicy.FamilyRule(PowerPolicy.Availability.PLAYER_EXCLUSIVE,
                    rule.rarity(),rule.playerWeight(),rule.npcWeight(),false,false,rule.npcMastery()));
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),new PowerPolicy(blocked,
                    shadowOnly.playerPools(),shadowOnly.npcPools(),shadowOnly.npcMastery(),shadowOnly.playerStart(),shadowOnly.monarchs()));
            helper.assertTrue(!NativeSocietyMonarchAccess.observeCareer(server, profile) && carrier.hg$getMonarch() == null,
                    "Darkness support alone cannot relabel an ordinary Hunter as a Shadow candidate");
            var powers = carrier.hg$getPowers();
            carrier.hg$setPowers(new NativePowerState(powers.hunterId(), powers.familyId(), powers.globalReadyAt(), powers.readyAt(),
                    powers.earnedMastery(), powers.portfolio().acquire("necromancy")));
            PowerPolicyServer.observeExisting(server, com.huntersandgates.policy.PowerHolder.nativeHunter(profile.hunterId), "necromancy");
            helper.assertTrue(!NativeSocietyMonarchAccess.observeCareer(server,profile)&&carrier.hg$getMonarch()==null,
                    "An archived Necromancy holding cannot bypass current NPC advancement restrictions");
            var allowed=new java.util.LinkedHashMap<>(blocked);
            allowed.put("necromancy",new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,
                    rule.rarity(),rule.playerWeight(),rule.npcWeight(),true,false,rule.npcMastery()));
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),new PowerPolicy(allowed,
                    shadowOnly.playerPools(),shadowOnly.npcPools(),shadowOnly.npcMastery(),shadowOnly.playerStart(),shadowOnly.monarchs()));
            helper.assertTrue(NativeSocietyMonarchAccess.observeCareer(server, profile)
                            && carrier.hg$getMonarch().monarchId().equals("shadow"),
                    "Explicit native world opt-in enables class-based candidacy, never native player Shadow storage");
            var live = PowerPolicyServer.policy(server);
            var families = new java.util.LinkedHashMap<>(live.families());
            var primary = families.get("necromancy");
            families.put("necromancy", new PowerPolicy.FamilyRule(PowerPolicy.Availability.PLAYER_EXCLUSIVE, primary.rarity(),
                    primary.playerWeight(), primary.npcWeight(), primary.npcOptIn(), false, primary.npcMastery()));
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), new PowerPolicy(families,
                    live.playerPools(), live.npcPools(), live.npcMastery(), live.playerStart(), live.monarchs()));
            profile.trainingSessions = 12; profile.raids = 6; profile.wins = 5;
            NativeSocietyMonarchAccess.observeCareer(server, profile);
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), live);
            NativeSocietyMonarchAccess.observeCareer(server, profile);
            helper.assertTrue(carrier.hg$getMonarch().trainingEarned() == 0 && carrier.hg$getMonarch().raidsEarned() == 0
                            && carrier.hg$getMonarch().winsEarned() == 0 && NativeSocietyMonarchAccess.identity(server, profile).isEmpty(),
                    "An allowed supporting Darkness family cannot bank or replay career history while the primary is restricted");
        } finally {
            data.allHunterProfiles().remove(profile); data.setDirty();
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), original);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeMonarchAuthenticationDoesNotReloadAnUnpublishedSocietyOwner(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var data = HunterSocietySavedData.get(server.overworld());
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Loading ownership fixture", "E", "Mage");
        var carrier = (NativeGrowthCarrier) (Object) profile;
        carrier.hg$setGrowth(NativeGrowthState.enroll(profile.hunterId, NpcGrowthProfile.HumanRank.E,
                100, 200, 50, 0, 0, 0, 0).adoptBounded(0, 0, 0));
        carrier.hg$setMonarch(NativeMonarchState.candidate(profile.hunterId, "frost", 0, 0, 0));
        data.putHunterProfile(profile);
        var cache = ((com.huntersandgates.society.mixin.WorkshopDataStorageAccessor) (Object)
                server.overworld().getDataStorage()).huntersgates$cachedData();
        var keys = cache.entrySet().stream().filter(e -> e.getValue() == data).map(java.util.Map.Entry::getKey).toList();
        helper.assertTrue(keys.size() == 1 && PowerPolicyServer.healthy(server), "The real native save owner is loaded before the unpublished-owner fixture");
        try {
            keys.forEach(cache::remove);
            helper.assertTrue(NativeSocietyMonarchAccess.identity(server, profile).isEmpty()
                            && NativeSocietyMonarchAccess.candidate(server, profile).isEmpty()
                            && !NativeSocietyMonarchAccess.observeCareer(server, profile),
                    "An unpublished decoder object cannot authenticate or advance a saved character");
            NativeSocietyGrowthBridge.projectPower(profile);
            helper.assertTrue(keys.stream().noneMatch(cache::containsKey)
                            && cache.values().stream().noneMatch(v -> v instanceof HunterSocietySavedData),
                    "Native load-time power projection must never recursively open or replace the same SavedData");
        } finally {
            keys.forEach(key -> cache.put(key, data));
            data.allHunterProfiles().remove(profile); data.setDirty();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeProfileRoundtripPreservesCandidateAndQuarantinesForeignIdentity(GameTestHelper helper) {
        var id = UUID.randomUUID();
        var profile = new SocietyHunterProfile(id, null, "Monarch persistence fixture", "C", "Mage");
        var state = NativeMonarchState.candidate(id, "frost", 30, 20, 12).observe(42, 26, 17);
        ((NativeGrowthCarrier) (Object) profile).hg$setMonarch(state);
        profile.marketGold = 543;
        var saved = profile.save();
        var restored = SocietyHunterProfile.load(saved);
        helper.assertTrue(state.equals(((NativeGrowthCarrier) (Object) restored).hg$getMonarch())
                        && restored.marketGold == 543 && restored.hunterId.equals(id),
                "Real native profile serializer preserves candidate evidence alongside economy and identity");
        helper.assertTrue(NativeSocietyMonarchAccess.identity(helper.getLevel().getServer(), restored).isEmpty(),
                "An unregistered saved candidate is never authenticated as a Monarch");
        var foreign = NativeMonarchCodec.write(NativeMonarchState.candidate(UUID.randomUUID(), "frost", 0, 0, 0));
        for (var invalid : java.util.List.of(foreign, StringTag.valueOf("invalid"))) {
            var malformed = saved.copy(); malformed.put(NativeMonarchCodec.TAG_KEY, invalid.copy());
            var rejected = SocietyHunterProfile.load(malformed);
            helper.assertTrue(((NativeGrowthCarrier) (Object) rejected).hg$getMonarch() == null
                            && invalid.equals(rejected.save().get(NativeMonarchCodec.TAG_KEY)) && rejected.marketGold == 543,
                    "Foreign or malformed Monarch evidence is quarantined intact without discarding its native character");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void completedNativeCareerCreatesAnHonestPendingCandidateWithoutAFreeMonarchClaim(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var old = PowerPolicyServer.policy(server);
        var data = HunterSocietySavedData.get(server.overworld());
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Monarch activity fixture", "E", "Mage");
        var carrier = (NativeGrowthCarrier) (Object) profile;
        profile.potential = 50; profile.awakeningPower = 100; profile.powerCeiling = 200;
        profile.trainingSessions = 100; profile.raids = 100; profile.wins = 90;
        carrier.hg$setGrowth(NativeGrowthState.enroll(profile.hunterId, NpcGrowthProfile.HumanRank.E,
                100, 200, 50, 100, 100, 90, 0));
        carrier.hg$setPowers(NativePowerState.fresh(profile.hunterId, "ice"));
        data.putHunterProfile(profile);
        PowerPolicyServer.observeExisting(server, com.huntersandgates.policy.PowerHolder.nativeHunter(profile.hunterId), "ice");
        try {
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server),
                    com.huntersandgates.test.monarch.NativeSocietyMonarchQualificationFixture.restrictOtherAdvancements(old,"frost").withMonarchs(
                    new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 1_000_000)));
            helper.assertTrue(NativeSocietyMonarchAccess.observeCareer(server, profile)
                            && carrier.hg$getMonarch().winsEarned() == 0,
                    "Candidate enrollment checkpoints prior real native history without retrospective credit");
            var live = PowerPolicyServer.policy(server);
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), live.withMonarchs(MonarchRules.legacy()));
            profile.trainingSessions += 20; profile.raids += 10; profile.wins += 10;
            NativeSocietyMonarchAccess.observeCareer(server, profile);
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), live);
            NativeSocietyMonarchAccess.observeCareer(server, profile);
            helper.assertTrue(carrier.hg$getMonarch().trainingEarned() == 0 && carrier.hg$getMonarch().winsEarned() == 0,
                    "Turning progression off and back on cannot replay activities earned while paused");
            var restricted = new java.util.LinkedHashMap<>(live.families());
            var ice = restricted.get("ice");
            restricted.put("ice", new PowerPolicy.FamilyRule(PowerPolicy.Availability.PLAYER_EXCLUSIVE, ice.rarity(),
                    ice.playerWeight(), ice.npcWeight(), ice.npcOptIn(), false, ice.npcMastery()));
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), new PowerPolicy(restricted,
                    live.playerPools(), live.npcPools(), live.npcMastery(), live.playerStart(), live.monarchs()));
            profile.trainingSessions += 20; profile.raids += 10; profile.wins += 10;
            NativeSocietyMonarchAccess.observeCareer(server, profile);
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), live);
            profile.retirementRequested = true;
            profile.trainingSessions += 20; profile.raids += 10; profile.wins += 10;
            NativeSocietyMonarchAccess.observeCareer(server, profile);
            profile.retirementRequested = false;
            NativeSocietyMonarchAccess.observeCareer(server, profile);
            helper.assertTrue(carrier.hg$getMonarch().trainingEarned() == 0 && carrier.hg$getMonarch().winsEarned() == 0,
                    "Restricted powers and retirement consume checkpoints without banking candidate progress");
            profile.trainingSessions += 12; profile.raids += 6; profile.wins += 5;
            NativeSocietyMonarchAccess.observeCareer(server, profile);
            helper.assertTrue(carrier.hg$getMonarch().stage() == NativeMonarchState.Stage.TRIAL_COMPLETE
                            && NativeSocietyMonarchAccess.identity(server, profile).isEmpty(),
                    "Settled career counters complete candidacy but cannot replace native class mastery");
            var claim = MonarchNativeAccess.claimKey(MonarchRoster.byId("frost").orElseThrow()).orElseThrow();
            helper.assertTrue(!MonarchNativeAccess.holdsClaim(server, profile.hunterId, claim)
                            && NativeSocietyMonarchAccess.status(server, profile).contains("native class mastery"),
                    "The missing earned mastery is explained and does not fabricate native world ownership");
            var unchanged = carrier.hg$getMonarch();
            NativeSocietyMonarchAccess.observeCareer(server, profile);
            helper.assertTrue(unchanged.equals(carrier.hg$getMonarch()), "Repeated observations do not duplicate trial credit");
        } finally {
            data.allHunterProfiles().remove(profile); data.setDirty();
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), old);
        }
        helper.succeed();
    }
}
