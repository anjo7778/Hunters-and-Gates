package com.huntersandgates.test;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.NpcPowerProfiles;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import java.util.LinkedHashMap;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Actual attachment/entity acquisition routes; settings edits never reroll existing holders. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class PowerAcquisitionGameTests {
    private PowerAcquisitionGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void playerAcquisitionFiltersBeforeDrawingAndReplacementRefusalIsAtomic(GameTestHelper helper) {
        try (var policy = policyScope(helper); var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            var nativeClass = NativeHunterAccess.hunterClass(player);
            String nativeRank = NativeHunterAccess.rank(player);
            policy.only(null);
            helper.assertTrue(!PowerProfiles.ensureAwakening(player) && !player.hasData(PowerProfiles.FAMILY),
                    "An empty eligible pool leaves the newly awakened player unassigned");

            policy.only("lightning");
            helper.assertTrue(PowerProfiles.ensureAwakening(player)
                            && PowerProfiles.family(player).orElseThrow().equals(PowerFamily.LIGHTNING),
                    "The actual attachment path draws only from the world-eligible family");
            var learned = java.util.List.copyOf(NativeHunterAccess.learned(player));
            String equipped = NativeHunterAccess.equipped(player, 1);
            double mana = NativeHunterAccess.mana(player);
            fixture.state().Level = 27;
            fixture.state().Xp = 61;
            AbilityCooldowns.set(player, HuntersGates.ID, "arc_lightning", 160);
            policy.only(null);
            helper.assertTrue(!PowerProfiles.ensureAwakening(player)
                            && PowerProfiles.family(player).orElseThrow().equals(PowerFamily.LIGHTNING),
                    "Disabling future acquisition leaves an existing player's saved family intact");

            boolean refused = false;
            try { PowerProfiles.assignForTest(player, PowerFamily.SANS); }
            catch (IllegalStateException expected) { refused = true; }
            helper.assertTrue(refused
                            && PowerProfiles.family(player).orElseThrow().equals(PowerFamily.LIGHTNING)
                            && NativeHunterAccess.learned(player).equals(learned)
                            && NativeHunterAccess.equipped(player, 1).equals(equipped)
                            && AbilityCooldowns.remainingTicks(player, HuntersGates.ID, "arc_lightning") == 160,
                    "A policy refusal preserves the old family, native learned skills, slots and cooldown");
            helper.assertTrue(NativeHunterAccess.hunterClass(player).equals(nativeClass)
                            && NativeHunterAccess.rank(player).equals(nativeRank)
                            && fixture.state().Level == 27 && fixture.state().Xp == 61
                            && NativeHunterAccess.mana(player) == mana && !NativeHunterAccess.isSystemPlayer(player),
                    "Acquisition settings and refusals do not modify native progression, resources or the System");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void ledgerRecoversAnUnknownSavedFamilyWithoutRerolling(GameTestHelper helper) {
        try (var policy = policyScope(helper); var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            player.setData(PowerProfiles.FAMILY, "1:future_family");
            policy.only("lightning");
            helper.assertTrue(!PowerProfiles.ensureAwakening(player)
                            && "1:future_family".equals(player.getData(PowerProfiles.FAMILY))
                            && PowerProfiles.family(player).isEmpty(),
                    "An unknown existing identifier remains saved and inactive");
            helper.assertTrue(PowerPolicyServer.acquireInitial(player.server, PowerHolder.player(player.getUUID()))
                            .orElseThrow().equals("future_family"),
                    "The world ledger remembers existing raw ownership even when the catalog cannot execute it");
            player.removeData(PowerProfiles.FAMILY);
            helper.assertTrue(PowerProfiles.ensureAwakening(player)
                            && "1:future_family".equals(player.getData(PowerProfiles.FAMILY))
                            && NativeHunterAccess.learned(player).isEmpty(),
                    "A missing holder save recovers its ledger assignment instead of drawing an available replacement");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unmanagedHuntersUseNpcPolicyAndPreserveLegacyOwnership(GameTestHelper helper) {
        try (var policy = policyScope(helper)) {
            var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            var legacy = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            helper.assertTrue(hunter != null && legacy != null, "Native hunter type exists");
            policy.only(null);
            NpcPowerProfiles.ensure(hunter);
            helper.assertTrue(!hunter.getPersistentData().contains("huntersgates_family_v1")
                            && NpcPowerProfiles.potential(hunter).isPresent(),
                    "An empty NPC pool does not invent a power or couple innate potential to availability");
            var potential = NpcPowerProfiles.potential(hunter).orElseThrow();
            policy.only("lightning");
            NpcPowerProfiles.ensure(hunter);
            helper.assertTrue(NpcPowerProfiles.family(hunter).orElseThrow().equals(PowerFamily.LIGHTNING),
                    "The unmanaged entity route uses the same filtered NPC authority");
            policy.only(null);
            NpcPowerProfiles.ensure(hunter);
            legacy.getPersistentData().putString("huntersgates_family_v1", "sans");
            NpcPowerProfiles.ensure(legacy);
            helper.assertTrue(NpcPowerProfiles.family(hunter).orElseThrow().equals(PowerFamily.LIGHTNING)
                            && NpcPowerProfiles.potential(hunter).orElseThrow().equals(potential)
                            && NpcPowerProfiles.family(legacy).orElseThrow().equals(PowerFamily.SANS),
                    "Later settings preserve both ledger-era and legacy entity families and potential");
            helper.assertTrue(PowerPolicyServer.acquireInitial(helper.getLevel().getServer(),
                            PowerHolder.entityHunter(legacy.getUUID())).orElseThrow().equals("sans"),
                    "A legacy entity holding is imported even when new acquisition of that family is disabled");
            hunter.discard();
            legacy.discard();
        }
        helper.succeed();
    }

    static PolicyScope policyScope(GameTestHelper helper) {
        return new PolicyScope(helper.getLevel().getServer());
    }

    /** Synchronous scopes restore settings before another GameTest tick can observe them. */
    static final class PolicyScope implements AutoCloseable {
        private final MinecraftServer server;
        private final PowerPolicy original;

        private PolicyScope(MinecraftServer server) {
            this.server = server;
            this.original = PowerPolicyServer.policy(server);
        }

        void only(String enabledFamily) {
            var families = new LinkedHashMap<String, PowerPolicy.FamilyRule>();
            original.families().forEach((id, old) -> families.put(id, new PowerPolicy.FamilyRule(
                    id.equals(enabledFamily) ? PowerPolicy.Availability.SHARED : PowerPolicy.Availability.DISABLED,
                    PowerPolicy.Rarity.COMMON, 1, 1, true, false, old.npcMastery())));
            var pools = PowerPolicy.pools(1, 0, 0, 0, 0);
            var policy = new PowerPolicy(families, pools, pools, original.npcMastery(),
                    new PowerPolicy.PlayerStart(PowerPolicy.StartMode.RANDOM, PowerPolicy.Rarity.COMMON, ""));
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), policy);
            if (!PowerPolicyServer.policy(server).equals(policy)) throw new AssertionError("Test policy update was refused");
        }

        @Override public void close() {
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), original);
        }
    }
}
