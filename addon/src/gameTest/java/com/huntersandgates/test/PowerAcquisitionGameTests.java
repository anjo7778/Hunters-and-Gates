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

/** Native classes replace random family acquisition; legacy holdings remain archival and intact. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class PowerAcquisitionGameTests {
    private PowerAcquisitionGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeClassIgnoresRetiredDrawPoolsAndReplacementRefusalIsAtomic(GameTestHelper helper) {
        try (var policy = policyScope(helper); var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            var nativeClass = NativeHunterAccess.hunterClass(player);
            String nativeRank = NativeHunterAccess.rank(player);
            policy.only(null);
            helper.assertTrue(PowerProfiles.ensureAwakening(player) && !player.hasData(PowerProfiles.FAMILY),
                    "The native class kit does not depend on retired random-family pools");

            policy.only("lightning");
            helper.assertTrue(!PowerProfiles.ensureAwakening(player)&&!player.hasData(PowerProfiles.FAMILY)
                            &&com.huntersandgates.classes.HunterClassAccess.role(player).orElseThrow()
                                ==com.huntersandgates.classes.HunterRole.FIGHTER,
                    "Editing a retired pool neither rerolls the native class nor grants an independent family");
            var learned = java.util.List.copyOf(NativeHunterAccess.learned(player));
            String equipped = NativeHunterAccess.equipped(player, 1);
            double mana = NativeHunterAccess.mana(player);
            fixture.state().Level = 27;
            fixture.state().Xp = 61;
            AbilityCooldowns.set(player, HuntersGates.ID, "super_strength_1", 160);
            policy.only(null);
            helper.assertTrue(!PowerProfiles.ensureAwakening(player)
                            && !player.hasData(PowerProfiles.FAMILY),
                    "Disabling a retired pool preserves the native class kit");

            boolean refused = false;
            try { PowerProfiles.assignForTest(player, PowerFamily.SANS); }
            catch (IllegalStateException expected) { refused = true; }
            helper.assertTrue(refused
                            && !player.hasData(PowerProfiles.FAMILY)
                            && NativeHunterAccess.learned(player).equals(learned)
                            && NativeHunterAccess.equipped(player, 1).equals(equipped)
                            && AbilityCooldowns.remainingTicks(player, HuntersGates.ID, "super_strength_1") == 160,
                    "Retired acquisition refusal preserves native learned skills, slots and cooldown");
            helper.assertTrue(NativeHunterAccess.hunterClass(player).equals(nativeClass)
                            && NativeHunterAccess.rank(player).equals(nativeRank)
                            && fixture.state().Level == 27 && fixture.state().Xp == 61
                            && NativeHunterAccess.mana(player) == mana && !NativeHunterAccess.isSystemPlayer(player),
                    "Acquisition settings and refusals do not modify native progression, resources or the System");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unknownLegacyFamilyRemainsArchivedWithoutReactivatingOrRerolling(GameTestHelper helper) {
        try (var policy = policyScope(helper); var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            player.setData(PowerProfiles.FAMILY, "1:future_family");
            PowerPolicyServer.observeExisting(player.server,PowerHolder.player(player.getUUID()),"future_family");
            policy.only("lightning");
            helper.assertTrue(PowerProfiles.ensureAwakening(player)
                            && "1:future_family".equals(player.getData(PowerProfiles.FAMILY))
                            &&com.huntersandgates.classes.HunterClassAccess.role(player).isPresent(),
                    "Unknown legacy data remains saved while only the actual native class grants skills");
            helper.assertTrue(PowerPolicyServer.acquireInitial(player.server, PowerHolder.player(player.getUUID()))
                            .isEmpty()&&PowerPolicyServer.ownedFamilies(player.server,PowerHolder.player(player.getUUID())).contains("future_family"),
                    "The old ledger retains raw history without authorizing new independent acquisition");
            player.removeData(PowerProfiles.FAMILY);
            helper.assertTrue(!PowerProfiles.ensureAwakening(player)&&!player.hasData(PowerProfiles.FAMILY)
                            && !NativeHunterAccess.learned(player).isEmpty(),
                    "Reconciliation does not recreate a retired family selection from its archived ledger");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unmanagedHuntersUseSyncedNativeClassAndPreserveLegacyData(GameTestHelper helper) {
        try (var policy = policyScope(helper)) {
            var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            var legacy = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            helper.assertTrue(hunter != null && legacy != null, "Native hunter type exists");
            hunter.getEntityData().set(HunterEntity.DATA_HunterClass,"Tanker");
            legacy.getEntityData().set(HunterEntity.DATA_HunterClass,"Mage");
            policy.only(null);
            NpcPowerProfiles.ensure(hunter);
            helper.assertTrue(!hunter.getPersistentData().contains("huntersgates_family_v1")
                            && NpcPowerProfiles.potential(hunter).isPresent(),
                    "An empty NPC pool does not invent a power or couple innate potential to availability");
            var potential = NpcPowerProfiles.potential(hunter).orElseThrow();
            policy.only("lightning");
            NpcPowerProfiles.ensure(hunter);
            helper.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(hunter).orElseThrow()
                            ==com.huntersandgates.classes.HunterRole.TANKER,
                    "The unmanaged entity reads its real synced native class rather than a retired draw pool");
            policy.only(null);
            NpcPowerProfiles.ensure(hunter);
            legacy.getPersistentData().putString("huntersgates_family_v1", "sans");
            NpcPowerProfiles.ensure(legacy);
            helper.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(hunter).orElseThrow()
                                ==com.huntersandgates.classes.HunterRole.TANKER
                            && NpcPowerProfiles.potential(hunter).orElseThrow().equals(potential)
                            &&com.huntersandgates.classes.HunterClassAccess.role(legacy).orElseThrow()
                                ==com.huntersandgates.classes.HunterRole.MAGE
                            &&"sans".equals(legacy.getPersistentData().getString("huntersgates_family_v1"))
                            &&!com.huntersandgates.power.PowerCombat.canUseAbility(legacy,"bone_barrage"),
                    "Native class, immutable potential and archived legacy data survive; the old tag cannot authorize a cast");
            helper.assertTrue(PowerPolicyServer.acquireInitial(helper.getLevel().getServer(),
                            PowerHolder.entityHunter(legacy.getUUID())).isEmpty(),
                    "Legacy NPC tags never authorize a new superhero-family acquisition");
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
