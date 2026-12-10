package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeMonarchState;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativeSocietyMonarchAccess;
import com.huntersandgates.society.NpcGrowthProfile;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.util.VesselClaimSavedData;

/** Profile restriction components with explicitly historical native NPC state.
 * They do not qualify any new NPC Monarch or replace the natural Society playthrough. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class Alpha1SocietyAdvancementGameTests {
    private Alpha1SocietyAdvancementGameTests() {}

    private static void requireProfile(GameTestHelper helper) {
        helper.assertTrue(Alpha1Profile.enabled() && ModList.get().isLoaded("hunter_society"),
                "The actual Alpha 1 profile and mandatory Society provider are required; this suite must not skip");
        for (var job : MonarchRoster.definitions()) helper.assertTrue(!Alpha1Profile.permitsNewNpcAdvancement(job.id()),
                "Native player Shadow admission never admits new addon NPC Monarch acquisitions: " + job.id());
    }

    @GameTest(template = "empty", batch = "alpha1_society_advancement", timeoutTicks = 100)
    public static void everyNewNpcMonarchStaysDeferredEvenWhenExistingWorldRulesAllowTheJob(GameTestHelper helper) {
        requireProfile(helper);
        var server = helper.getLevel().getServer();
        var previous = PowerPolicyServer.policy(server);
        var saved = HunterSocietySavedData.get(server.overworld());
        var claims = VesselClaimSavedData.get(server.overworld());
        try {
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), permissiveHistoricalRules(previous));
            for (var job : MonarchRoster.definitions()) {
                var profile = historicalProfile(job.id());
                var carrier = (NativeGrowthCarrier) (Object) profile;
                saved.putHunterProfile(profile);
                try {
                    var nativeBefore = profile.save().copy();
                    var claimsBefore = claims.save(new CompoundTag(), server.registryAccess()).copy();
                    helper.assertTrue(!NativeSocietyMonarchAccess.observeCareer(server, profile)
                                    && carrier.hg$getMonarch() == null,
                            "An eligible class with explicit world opt-in does not start deferred NPC candidacy: " + job.id());
                    helper.assertTrue(nativeBefore.equals(profile.save())
                                    && claimsBefore.equals(claims.save(new CompoundTag(), server.registryAccess())),
                            "Refusing new candidacy preserves the native character and all world claims");
                    // An older completed career trial remains a trial, not an Alpha 1 job grant.
                    var completed = historicalJobState(profile.hunterId, job.id(), NativeMonarchState.Stage.TRIAL_COMPLETE);
                    carrier.hg$setMonarch(completed);
                    var completedBefore = profile.save().copy();
                    helper.assertTrue(NativeSocietyMonarchAccess.ascensionBlocker(server, profile, completed).contains("later release"),
                            "The actual native ascension boundary explains the deferred route: " + job.id());
                    NativeSocietyMonarchAccess.observeCareer(server, profile);
                    helper.assertTrue(completedBefore.equals(profile.save())
                                    && completed.equals(carrier.hg$getMonarch())
                                    && NativeSocietyMonarchAccess.identity(server, profile).isEmpty()
                                    && claimsBefore.equals(claims.save(new CompoundTag(), server.registryAccess())),
                            "Completed historical trial data cannot become a new sovereign or claim: " + job.id());
                } finally {
                    claims.release(profile.hunterId);
                    saved.allHunterProfiles().remove(profile);
                    saved.setDirty();
                }
            }
        } finally {
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), previous);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(previous), "The exact original native world rules are restored");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "alpha1_society_advancement", timeoutTicks = 100)
    public static void historicalNpcSovereigntyRepairsOnlyItsOwnClaimAndRetainsCanonicalIdentity(GameTestHelper helper) {
        requireProfile(helper);
        var server = helper.getLevel().getServer();
        var previous = PowerPolicyServer.policy(server);
        var saved = HunterSocietySavedData.get(server.overworld());
        var claims = VesselClaimSavedData.get(server.overworld());
        try {
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), permissiveHistoricalRules(previous));
            for (String job : List.of("shadow", "frost", "iron_body")) {
                var original = historicalProfile(job);
                var sovereign = historicalJobState(original.hunterId, job, NativeMonarchState.Stage.SOVEREIGN);
                ((NativeGrowthCarrier) (Object) original).hg$setMonarch(sovereign);
                var encoded = original.save().copy();
                var profile = SocietyHunterProfile.load(encoded);
                var carrier = (NativeGrowthCarrier) (Object) profile;
                saved.putHunterProfile(profile);
                try {
                    String key = MonarchNativeAccess.claimKey(MonarchRoster.byId(job).orElseThrow()).orElseThrow();
                    assertSameProfile(helper, encoded, profile.save(),
                            "Native historical profile decode preserves every normalized saved field: " + job);
                    helper.assertTrue(sovereign.equals(carrier.hg$getMonarch()) && profile.marketGold == 543
                                    && NativeSocietyMonarchAccess.identity(server, profile).isEmpty(),
                            "Actual native profile decode retains historical sovereignty, resources and records without inventing its missing claim");
                    String blocker = NativeSocietyMonarchAccess.ascensionBlocker(server, profile, sovereign);
                    helper.assertTrue(blocker.isEmpty(), "Historical same-job recovery retains original native qualification: " + job + ": " + blocker);
                    helper.assertTrue(NativeSocietyMonarchAccess.observeCareer(server, profile)
                                    && MonarchNativeAccess.holdsClaim(server, profile.hunterId, key)
                                    && NativeSocietyMonarchAccess.identity(server, profile).filter(job::equals).isPresent(),
                            "An interrupted historical save may repair its own missing native claim under existing limits: " + job);
                    assertSameProfile(helper, encoded, profile.save(),
                            "Claim repair does not rewrite native resources, class, career or retained sovereign records: " + job);
                    helper.assertTrue(sovereign.equals(carrier.hg$getMonarch()), "Claim repair retains the exact historical sovereign state: " + job);
                    var repairedLedger = claims.save(new CompoundTag(), server.registryAccess()).copy();
                    helper.assertTrue(!NativeSocietyMonarchAccess.observeCareer(server, profile)
                                    && repairedLedger.equals(claims.save(new CompoundTag(), server.registryAccess())),
                            "Duplicate recovery never duplicates or moves native claims");
                    profile.canonical = true;
                    var canonical = profile.save().copy();
                    NativeSocietyMonarchAccess.observeCareer(server, profile);
                    helper.assertTrue(canonical.equals(profile.save())
                                    && NativeSocietyMonarchAccess.identity(server, profile).filter(job::equals).isPresent(),
                            "Pausing future progression for a canonical character never silently erases its existing identity");
                } finally {
                    claims.release(profile.hunterId);
                    saved.allHunterProfiles().remove(profile);
                    saved.setDirty();
                }
            }
        } finally {
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), previous);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(previous), "The exact original native world rules are restored");
        }
        helper.succeed();
    }

    /** Declared historical class/mastery/career, not autonomous progression evidence. */
    private static SocietyHunterProfile historicalProfile(String job) {
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Alpha 1 historical NPC", "E", "Mage");
        profile.level = 100;
        profile.potential = 100;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        profile.trainingSessions = NativeMonarchState.REQUIRED_TRAINING;
        profile.raids = NativeMonarchState.REQUIRED_RAIDS;
        profile.wins = NativeMonarchState.REQUIRED_WINS;
        profile.marketGold = 543;
        // Native load clamps ambition to [1, 100]. A real historical profile
        // must start inside that range before exact save/reopen comparisons.
        profile.ambition = 50;
        var carrier = (NativeGrowthCarrier) (Object) profile;
        carrier.hg$setGrowth(NativeGrowthState.enroll(profile.hunterId, NpcGrowthProfile.HumanRank.E,
                100, 200, 100, profile.trainingSessions, profile.raids, profile.wins, 0));
        carrier.hg$setPowers(NativePowerState.fresh(profile.hunterId, MonarchRoster.byId(job).orElseThrow().npcFamilyId()));
        // The pinned native loader recalculates derived power and economics.
        // Establish the same valid native projection before taking the saved
        // fixture snapshot, rather than treating an uninitialized cache as earned data.
        HunterProgressionRules.recalculatePower(profile);
        return profile;
    }

    private static void assertSameProfile(GameTestHelper helper, CompoundTag before, CompoundTag after, String reason) {
        var keys = new java.util.TreeSet<>(before.getAllKeys());
        keys.addAll(after.getAllKeys());
        var changed = keys.stream().filter(key -> !java.util.Objects.equals(before.get(key), after.get(key))).limit(24).toList();
        helper.assertTrue(before.equals(after), reason + "; changed keys=" + changed);
    }

    private static NativeMonarchState historicalJobState(UUID owner, String job, NativeMonarchState.Stage stage) {
        var retainers = job.equals("shadow") ? List.of(new NativeMonarchState.Retainer(UUID.randomUUID(),
                "minecraft:husk", "Historical retainer", NativeMonarchState.RetainerKind.GUARD, 1)) : List.<NativeMonarchState.Retainer>of();
        return new NativeMonarchState(owner, job, stage, NativeMonarchState.REQUIRED_TRAINING,
                NativeMonarchState.REQUIRED_RAIDS, NativeMonarchState.REQUIRED_WINS, NativeMonarchState.REQUIRED_TRAINING,
                NativeMonarchState.REQUIRED_RAIDS, NativeMonarchState.REQUIRED_WINS, 1, retainers, List.of());
    }

    private static PowerPolicy permissiveHistoricalRules(PowerPolicy original) {
        var families = new LinkedHashMap<>(original.families());
        for (var job : MonarchRoster.definitions()) {
            var old = families.get(job.npcFamilyId());
            families.put(job.npcFamilyId(), new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, old.rarity(),
                    old.playerWeight(), old.npcWeight(), true, false,
                    new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.MASTER)));
        }
        return new PowerPolicy(families, original.playerPools(), original.npcPools(), original.npcMastery(),
                original.playerStart(), new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 1_000_000));
    }
}
