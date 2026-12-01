package com.huntersandgates.test;

import com.huntersandgates.platform.NpcPowerProfiles;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativePowerMigration;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NpcGrowthProfile;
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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** World-policy scopes run synchronously in their own batch, apart from timed combat fixtures. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyKineticAcquisitionGameTests {
    private static final String BATCH = "huntersgates_kinetic_acquisition";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void kineticOnlyPoolRequiresAVerifiedManagedNativeBlockClass(GameTestHelper helper) {
        try (var policy = PowerAcquisitionGameTests.policyScope(helper)) {
            policy.only("kinetic");
            for (String nativeClass : new String[]{"Tanker", "Fighter", "Assassin", null, " \t"}) {
                try (var fixture = fresh(helper, nativeClass)) {
                    NativePowerStorage.ensure(fixture.hunter());
                    helper.assertTrue(NativePowerStorage.state(fixture.hunter()).orElseThrow()
                                    .familyId().equals("kinetic"),
                            "A native class with a real block producer can receive the only eligible power: " + nativeClass);
                    helper.assertTrue(PowerPolicyServer.acquireInitial(helper.getLevel().getServer(),
                                    PowerHolder.nativeHunter(fixture.profile().hunterId), ignored -> false)
                                    .orElseThrow().equals("kinetic"),
                            "A successful class-filtered acquisition records its ownership claim");
                }
            }
            for (String nativeClass : new String[]{"Mage", "Ranger", "Healer", "fighter", "Tanker "}) {
                try (var fixture = fresh(helper, nativeClass)) {
                    long revision = PowerPolicyServer.revision(helper.getLevel().getServer());
                    NativePowerStorage.ensure(fixture.hunter());
                    helper.assertTrue(NativePowerStorage.state(fixture.hunter()).isEmpty()
                                    && carrier(fixture.profile()).hg$getGrowth() != null,
                            "A class without a verified physical block stays unassigned without losing innate growth: " + nativeClass);
                    helper.assertTrue(PowerPolicyServer.acquireInitial(helper.getLevel().getServer(),
                                    PowerHolder.nativeHunter(fixture.profile().hunterId), ignored -> false).isEmpty()
                                    && PowerPolicyServer.revision(helper.getLevel().getServer()) == revision,
                            "A rejected class draw creates no hidden ownership claim or policy revision");
                }
            }
            var unmanaged = newHunter(helper);
            try {
                NpcPowerProfiles.ensure(unmanaged);
                helper.assertTrue(NpcPowerProfiles.family(unmanaged).isEmpty()
                                && !unmanaged.getPersistentData().contains("huntersgates_family_v1")
                                && NpcPowerProfiles.potential(unmanaged).isPresent(),
                        "An unmanaged hunter without the verified native block adapter cannot draw fresh Kinetic");
                helper.assertTrue(PowerPolicyServer.acquireInitial(helper.getLevel().getServer(),
                                PowerHolder.entityHunter(unmanaged.getUUID()), ignored -> false).isEmpty(),
                        "Rejected unmanaged acquisition also creates no ownership claim");
            } finally { unmanaged.discard(); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void pendingUnassignedMigrationUsesClassFilterWithoutLosingMetadata(GameTestHelper helper) {
        try (var policy = PowerAcquisitionGameTests.policyScope(helper)) {
            policy.only("kinetic");
            try (var fixture = fresh(helper, "Mage")) {
                var owner = carrier(fixture.profile());
                long deadline = helper.getLevel().getGameTime() + 160;
                owner.hg$setPendingPowers(NativePowerMigration.unassigned(fixture.profile().hunterId,
                        Map.of("kinetic_release", deadline), NpcGrowthProfile.HumanRank.A));
                NativePowerStorage.bindPending(fixture.profile());
                var pending = owner.hg$getPendingPowers();
                helper.assertTrue(owner.hg$getPowers() == null && pending != null && !pending.hasFamily()
                                && pending.previousPotential() == null
                                && pending.unassigned().readyAt().get("kinetic_release") == deadline
                                && owner.hg$getGrowth().growth().potentialCeiling() == NpcGrowthProfile.HumanRank.A,
                        "Blocked pending acquisition consumes inherited potential but preserves the unassigned form and deadlines");
                helper.assertTrue(PowerPolicyServer.acquireInitial(helper.getLevel().getServer(),
                                PowerHolder.nativeHunter(fixture.profile().hunterId), ignored -> false).isEmpty(),
                        "An unsupported pending native character cannot reserve Kinetic invisibly");
                NativePowerStorage.ensure(fixture.hunter());
                helper.assertTrue(pending.equals(owner.hg$getPendingPowers()) && owner.hg$getPowers() == null,
                        "The physical ensure route cannot bypass the pending acquisition's class filter");

                fixture.profile().hunterClass = "Fighter";
                NativePowerStorage.ensure(fixture.hunter());
                var assigned = NativePowerStorage.state(fixture.hunter()).orElseThrow();
                helper.assertTrue(assigned.familyId().equals("kinetic") && owner.hg$getPendingPowers() == null
                                && assigned.readyAt().get("kinetic_release") == deadline
                                && owner.hg$getGrowth().growth().potentialCeiling() == NpcGrowthProfile.HumanRank.A,
                        "Once the actual native class supports blocking, assignment completes without discarding prior metadata");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void unsupportedClassesKeepLegacyPendingAndRecoveredLedgerHoldings(GameTestHelper helper) {
        try (var policy = PowerAcquisitionGameTests.policyScope(helper)) {
            // Existing ownership is recovered before either availability or class filtering.
            policy.only(null);
            try (var fixture = fresh(helper, "Mage")) {
                fixture.hunter().getPersistentData().putString("huntersgates_family_v1", "kinetic");
                NativePowerStorage.ensure(fixture.hunter());
                helper.assertTrue(NativePowerStorage.state(fixture.hunter()).orElseThrow().familyId().equals("kinetic"),
                        "A native Mage's legacy Kinetic identity is preserved rather than rerolled");
            }
            try (var fixture = fresh(helper, "Ranger")) {
                var saved = new NativePowerState(fixture.profile().hunterId, "kinetic", 120,
                        Map.of("kinetic_release", 180L));
                carrier(fixture.profile()).hg$setPendingPowers(new NativePowerMigration(saved, null));
                NativePowerStorage.bindPending(fixture.profile());
                helper.assertTrue(saved.equals(carrier(fixture.profile()).hg$getPowers())
                                && carrier(fixture.profile()).hg$getPendingPowers() == null,
                        "A migration with an assigned family bypasses new-draw filters and preserves its deadlines");
            }
            try (var fixture = fresh(helper, "Healer")) {
                PowerPolicyServer.observeExisting(helper.getLevel().getServer(),
                        PowerHolder.nativeHunter(fixture.profile().hunterId), "kinetic");
                NativePowerStorage.ensure(fixture.hunter());
                helper.assertTrue(NativePowerStorage.state(fixture.hunter()).orElseThrow().familyId().equals("kinetic"),
                        "A missing native family save recovers an existing ledger claim before class filtering");
            }
            try (var fixture = fresh(helper, "Mage")) {
                long deadline = helper.getLevel().getGameTime() + 160;
                carrier(fixture.profile()).hg$setPendingPowers(NativePowerMigration.unassigned(
                        fixture.profile().hunterId, Map.of("kinetic_release", deadline), null));
                PowerPolicyServer.observeExisting(helper.getLevel().getServer(),
                        PowerHolder.nativeHunter(fixture.profile().hunterId), "kinetic");
                NativePowerStorage.bindPending(fixture.profile());
                var recovered = carrier(fixture.profile()).hg$getPowers();
                helper.assertTrue(recovered != null && recovered.familyId().equals("kinetic")
                                && recovered.readyAt().get("kinetic_release") == deadline,
                        "Unassigned migration also recovers committed ledger ownership before applying new-draw restrictions");
            }
            var legacy = newHunter(helper);
            var recovered = newHunter(helper);
            try {
                legacy.getPersistentData().putString("huntersgates_family_v1", "kinetic");
                NpcPowerProfiles.ensure(legacy);
                PowerPolicyServer.observeExisting(helper.getLevel().getServer(),
                        PowerHolder.entityHunter(recovered.getUUID()), "kinetic");
                NpcPowerProfiles.ensure(recovered);
                helper.assertTrue(NpcPowerProfiles.family(legacy).orElseThrow() == PowerFamily.KINETIC
                                && NpcPowerProfiles.family(recovered).orElseThrow() == PowerFamily.KINETIC,
                        "Unmanaged legacy and recovered assignments remain intact despite the restriction on fresh Kinetic draws");
            } finally {
                legacy.discard();
                recovered.discard();
            }
        }
        helper.succeed();
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static HunterEntity newHunter(GameTestHelper helper) {
        var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        helper.assertTrue(hunter != null, "The actual SLR hunter type exists");
        return hunter;
    }

    private static Fixture fresh(GameTestHelper helper, String nativeClass) {
        var server = helper.getLevel().getServer();
        NpcGuildBootstrap.ensureNpcGuildsNow(server);
        var data = HunterSocietySavedData.get(server.overworld());
        for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(server);
        helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                "Native initialization precedes acquisition fixtures");
        NativeSocietyGrowthBridge.start(server);
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HG Kinetic acquisition fixture", "E", "Fighter");
        profile.level = 1;
        profile.potential = 50;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        NativeSocietyGrowthBridge.tick(server);
        helper.assertTrue(carrier(profile).hg$getGrowth() != null && carrier(profile).hg$getPowers() == null
                        && carrier(profile).hg$getPendingPowers() == null,
                "Fresh native growth has no assigned or staged family before the explicit acquisition route");
        profile.hunterClass = nativeClass;
        var hunter = newHunter(helper);
        hunter.getPersistentData().putBoolean(HunterPresenceManager.TAG_MANAGED, true);
        hunter.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, profile.hunterId.toString());
        return new Fixture(data, profile, hunter);
    }

    private record Fixture(HunterSocietySavedData data, SocietyHunterProfile profile,
                           HunterEntity hunter) implements AutoCloseable {
        @Override public void close() {
            hunter.discard();
            var current = data.getHunterProfile(profile.hunterId);
            if (current != null) data.allHunterProfiles().remove(current);
            data.setDirty();
        }
    }
}
