package com.huntersandgates.test;

import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerOwnership;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicySavedData;
import com.huntersandgates.policy.PowerPolicyServer;

import com.mojang.authlib.GameProfile;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native NBT and server-authority boundaries, available with and without Hunter Society. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class PowerPolicyPersistenceGameTests {
    private PowerPolicyPersistenceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void worldLedgerAndPolicySurviveNbtReloadWithoutReleasingConflicts(GameTestHelper helper) {
        var original = new PowerPolicySavedData(PowerPolicy.defaults(), true);
        var player = PowerHolder.player(new UUID(101, 7));
        var presence = PowerHolder.entityHunter(new UUID(102, 8));
        var nativeHunter = PowerHolder.nativeHunter(new UUID(103, 9));
        mutate(original, "observe", player, "sans");
        mutate(original, "observe", presence, "sans");
        mutate(original, "observe", presence, "retired_family");
        mutate(original, "transfer", presence, nativeHunter, "sans");
        var rules = new LinkedHashMap<>(original.policy().families());
        var old = rules.get("sans");
        rules.put("sans", new PowerPolicy.FamilyRule(PowerPolicy.Availability.UNIQUE, old.rarity(),
                old.playerWeight(), 1, true, true,
                new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.RESTRICTED, PowerMastery.ADVANCED)));
        mutate(original, "changePolicy", new PowerPolicy(rules, original.policy().playerPools(), original.policy().npcPools(),
                original.policy().npcMastery(), original.policy().playerStart()));
        var tag = original.save(new CompoundTag(), helper.getLevel().registryAccess());
        var restored = PowerPolicySavedData.load(tag, helper.getLevel().registryAccess());
        helper.assertTrue(restored.healthy() && restored.legacyUniqueBlocked()
                        && restored.policy().equals(original.policy()) && restored.revision() == original.revision(),
                "Policy, upgrade guard and monotonic revision survive native serialization");
        helper.assertTrue(holdings(restored).snapshot().equals(holdings(original).snapshot())
                        && holdings(restored).holderCount("sans") == 2
                        && !holdings(restored).uniqueAvailable(player, "sans")
                        && !holdings(restored).hasHolder(presence),
                "Offline typed ownership and conflicting legacy holders survive without choosing a winner");
        helper.assertTrue(!restored.isDirty(), "An unchanged load must not rewrite saved ownership");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void futureSchemaAndMalformedHoldingsPreserveTheOriginalTag(GameTestHelper helper) {
        var valid = new PowerPolicySavedData(PowerPolicy.defaults(), false);
        mutate(valid, "observe", PowerHolder.player(new UUID(201, 1)), "sans");
        var tag = valid.save(new CompoundTag(), helper.getLevel().registryAccess());
        var future = tag.copy();
        future.putInt("schema", tag.getInt("schema") + 1);
        future.putString("future_private_field", "must survive quarantine");
        assertQuarantined(helper, future);
        var duplicate = tag.copy();
        var entries = (ListTag) duplicate.get("holdings");
        entries.add(entries.get(0).copy());
        assertQuarantined(helper, duplicate);
        var badType = tag.copy();
        badType.putInt("revision", 7);
        assertQuarantined(helper, badType);
        var badPolicy = tag.copy();
        badPolicy.putString("policy_json", "{broken");
        assertQuarantined(helper, badPolicy);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void catalogGrowthPreservesSettingsAndOverflowQuarantinesWithoutStartupFailure(GameTestHelper helper) {
        var defaults = PowerPolicy.defaults();
        var custom = new PowerPolicy.FamilyRule(PowerPolicy.Availability.DISABLED, PowerPolicy.Rarity.EPIC, 9, 0, false, false, null);
        var older = new PowerPolicy(Map.of("sans", custom, "retired_family", custom), defaults.playerPools(),
                defaults.npcPools(), defaults.npcMastery(), defaults.playerStart());
        var saved = new PowerPolicySavedData(older, true).save(new CompoundTag(), helper.getLevel().registryAccess());
        var merged = PowerPolicySavedData.load(saved, helper.getLevel().registryAccess());
        helper.assertTrue(merged.healthy() && merged.isDirty() && merged.revision() == 1
                        && merged.policy().families().size() == 75
                        && merged.policy().family("sans").equals(custom)
                        && merged.policy().family("retired_family").equals(custom),
                "Catalog additions receive defaults without replacing configured or retired families");
        var full = new LinkedHashMap<String, PowerPolicy.FamilyRule>();
        for (int i = 0; i < PowerPolicy.MAX_FAMILIES; i++) full.put("retired_" + i, custom);
        var exhausted = new PowerPolicy(full, defaults.playerPools(), defaults.npcPools(), defaults.npcMastery(), defaults.playerStart());
        assertQuarantined(helper, new PowerPolicySavedData(exhausted, true).save(new CompoundTag(), helper.getLevel().registryAccess()));
        saved.putLong("revision", Long.MAX_VALUE);
        assertQuarantined(helper, saved);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void revisionExhaustionCannotPartiallyMutateOwnership(GameTestHelper helper) {
        var initial = new PowerPolicySavedData(PowerPolicy.defaults(), false);
        var holder = PowerHolder.player(new UUID(301, 3));
        mutate(initial, "observe", holder, "sans");
        var saved = initial.save(new CompoundTag(), helper.getLevel().registryAccess());
        saved.putLong("revision", Long.MAX_VALUE);
        var restored = PowerPolicySavedData.load(saved, helper.getLevel().registryAccess());
        helper.assertTrue(restored.healthy(), "A complete exhausted policy remains readable");
        boolean rejected = false;
        try { mutate(restored, "replace", holder, "lightning"); }
        catch (IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected && restored.revision() == Long.MAX_VALUE
                        && holdings(restored).soleFamily(holder).orElseThrow().equals("sans")
                        && restored.save(new CompoundTag(), helper.getLevel().registryAccess()).equals(saved),
                "Revision exhaustion rejects writes before changing family or saved data");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "huntersgates_policy_authority")
    public static void staleAndUnauthorizedEditsCannotOverwriteCommittedWorldSettings(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var original = PowerPolicyServer.policy(server);
        try {
            long start = PowerPolicyServer.revision(server);
            var pools = new java.util.EnumMap<PowerPolicy.Rarity, Integer>(PowerPolicy.Rarity.class);
            pools.putAll(original.playerPools());
            pools.put(PowerPolicy.Rarity.COMMON, original.playerPools().get(PowerPolicy.Rarity.COMMON) == 17 ? 18 : 17);
            var next = new PowerPolicy(original.families(), pools, original.npcPools(), original.npcMastery(), original.playerStart());
            var applied = PowerPolicyServer.update(server, start, next);
            helper.assertTrue(applied.status().equals("applied") && PowerPolicyServer.revision(server) == start + 1,
                    "One authoritative edit commits one revision");
            var stale = PowerPolicyServer.update(server, start, original);
            helper.assertTrue(stale.status().equals("conflict") && PowerPolicyServer.policy(server).equals(next),
                    "A stale editor cannot replace a newer policy");
            var stranger = new ServerPlayer(server, helper.getLevel(), new GameProfile(UUID.randomUUID(), "HG_Visitor"), ClientInformation.createDefault());
            var denied = PowerPolicyServer.apply(stranger, PowerPolicyServer.revision(server), original);
            helper.assertTrue(denied.status().equals("denied") && !denied.snapshot().canEdit()
                            && PowerPolicyServer.policy(server).equals(next),
                    "A player without the singleplayer owner's identity cannot edit settings");
            var unknown = new LinkedHashMap<>(next.families());
            unknown.put("invented_by_client", next.family("sans"));
            var invalid = PowerPolicyServer.update(server, PowerPolicyServer.revision(server),
                    new PowerPolicy(unknown, pools, next.npcPools(), next.npcMastery(), next.playerStart()));
            helper.assertTrue(invalid.status().equals("invalid") && PowerPolicyServer.policy(server).equals(next)
                            && PowerPolicyServer.revision(server) == start + 1,
                    "An unknown client family is rejected without partial commit");
        } finally {
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), original);
        }
        helper.succeed();
    }

    private static void assertQuarantined(GameTestHelper helper, CompoundTag original) {
        var quarantined = PowerPolicySavedData.load(original, helper.getLevel().registryAccess());
        boolean rejected = false;
        try { mutate(quarantined, "observe", PowerHolder.player(UUID.randomUUID()), "lightning"); }
        catch (IllegalStateException expected) { rejected = true; }
        helper.assertTrue(!quarantined.healthy() && !quarantined.isDirty() && rejected
                        && quarantined.save(new CompoundTag(), helper.getLevel().registryAccess()).equals(original),
                "Unreadable/future/overflow data stays preserved and cannot accept a replacement grant");
    }

    private static PowerOwnership holdings(PowerPolicySavedData data) {
        return (PowerOwnership) mutate(data, "ownership");
    }

    /** Inspect package-local persistence mutations without a production test API or split mod package. */
    private static Object mutate(PowerPolicySavedData data, String methodName, Object... args) {
        try {
            Class<?>[] types = java.util.Arrays.stream(args).map(Object::getClass).toArray(Class<?>[]::new);
            var method = PowerPolicySavedData.class.getDeclaredMethod(methodName, types);
            method.setAccessible(true);
            return method.invoke(data, args);
        } catch (java.lang.reflect.InvocationTargetException failure) {
            if (failure.getCause() instanceof RuntimeException expected) throw expected;
            throw new IllegalStateException(failure.getCause());
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(failure);
        }
    }

}
