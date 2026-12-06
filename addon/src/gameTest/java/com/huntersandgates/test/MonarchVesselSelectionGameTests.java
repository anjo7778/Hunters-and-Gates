package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.*;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;

/** Native selection/claim fixture; supplied quest/mastery history is not a complete trial playthrough. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchVesselSelectionGameTests {
    @GameTest(template = "empty", batch = "monarch_player_frost_lifecycle", timeoutTicks = 60)
    public static void playerFrostManifestationRetiresOnlyItsOwnResistanceAfterClearAndIdentityLoss(GameTestHelper helper) {
        new FrostManifestationTrial(helper).start();
    }

    private static final class FrostManifestationTrial {
        final GameTestHelper helper;
        TestHunters fixture;
        com.huntersandgates.test.monarch.MonarchQualificationFixture.Scope qualification;
        PvpBatchFixture.Registration registration;
        boolean closed;
        FrostManifestationTrial(GameTestHelper helper) { this.helper = helper; }
        void start() {
            registration = PvpBatchFixture.observe(helper, false, this::close);
            try {
                fixture = TestHunters.awakened(helper);
                var player = fixture.player;
                fixture.state().Intelligence = 100;
                com.huntersandgates.power.PowerProfiles.assignForTest(player,
                        com.huntersandgates.power.PowerFamily.fromId("ice").orElseThrow());
                earnMaster(helper, player, "ice");
                qualification = com.huntersandgates.test.monarch.MonarchQualificationFixture.prepare(player, MonarchTechniques.FROST_MANIFESTATION);
                com.huntersandgates.power.PowerProfiles.ensureAwakening(player);
                cast();
                helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE),
                        "A real native paid Frost manifestation contributes its own resistance");
                com.huntersandgates.power.PowerCombat.clear(player);
                helper.assertTrue(!player.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE),
                        "Premature player cleanup removes this manifestation's resistance immediately");
                var foreign = new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 600, 1);
                player.addEffect(foreign);
                cast();
                com.huntersandgates.power.PowerCombat.clear(player);
                helper.assertTrue(player.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE) == foreign
                                && foreign.getDuration() == 600 && foreign.getAmplifier() == 1,
                        "The Monarch form neither replaces nor removes an existing foreign resistance contribution");
                player.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
                cast();
                fixture.state().JOB = 0; fixture.state().vesselIdentity = ""; fixture.state().vesselType = "";
                helper.assertTrue(!com.huntersandgates.platform.PowerEvolution.canUse(player,
                                com.huntersandgates.platform.PowerCatalog.get().abilities().get(MonarchTechniques.FROST_MANIFESTATION)),
                        "Revoking the native Vessel invalidates the exact running Monarch lease");
                helper.runAfterDelay(2, () -> {
                    try {
                        helper.assertTrue(!player.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)
                                        && com.huntersandgates.platform.PowerRuntime.activeCount(player) == 0
                                        && player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)
                                            .getModifier(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates", MonarchTechniques.FROST_MANIFESTATION)) == null,
                                "Actual server lifecycle removes owned resistance, attributes and runtime state after identity loss");
                        close(); helper.succeed();
                    } catch (Throwable failure) { close(); throw failure; }
                });
            } catch (Throwable failure) { close(); throw failure; }
        }
        void cast() {
            var player = fixture.player;
            String id = MonarchTechniques.FROST_MANIFESTATION;
            net.solocraft.api.AbilityCooldowns.clear(player, "huntersgates", id);
            fixture.state().Mana = net.solocraft.api.HunterMana.maximum(player); fixture.state().MP = fixture.state().Mana;
            double before = net.solocraft.api.HunterMana.current(player);
            net.solocraft.api.skill.HunterAbilityRegistry.cast(player, com.huntersandgates.power.PowerAbilities.byId(id).name());
            helper.assertTrue(net.solocraft.api.HunterMana.current(player) < before
                            && net.solocraft.api.AbilityCooldowns.isOnCooldown(player, "huntersgates", id)
                            && com.huntersandgates.platform.PowerRuntime.activeCount(player) == 1,
                    "Each explicit fixture cast uses the actual native registry, resource charge and cooldown");
        }
        void close() {
            if (closed) return;
            closed = true;
            try { PvpBatchFixture.cleanupAll(() -> { if (qualification != null) qualification.close(); },
                    () -> { if (fixture != null) fixture.close(); }); }
            finally { if (registration != null) registration.close(); }
        }
    }

    @GameTest(template = "empty", batch = "monarch_native_selection", timeoutTicks = 60)
    public static void ironBodySelectionRequiresEarnedMasteryAndTheOriginalNativeClaim(GameTestHelper helper) {
        selectionRequiresEarnedMasteryAndNativeClaim(helper, "iron_body", "super_strength");
    }

    @GameTest(template = "empty", batch = "monarch_native_selection", timeoutTicks = 60)
    public static void plagueSelectionRequiresEarnedMasteryAndTheOriginalNativeClaim(GameTestHelper helper) {
        selectionRequiresEarnedMasteryAndNativeClaim(helper, "plague", "poison");
    }

    @GameTest(template = "empty", batch = "monarch_native_selection", timeoutTicks = 60)
    public static void creationSelectionRequiresEarnedMasteryAndTheOriginalNativeClaim(GameTestHelper helper) {
        selectionRequiresEarnedMasteryAndNativeClaim(helper, "creation", "creation");
    }

    @GameTest(template = "empty", batch = "monarch_native_selection", timeoutTicks = 60)
    public static void voidSelectionRequiresEarnedMasteryAndTheOriginalNativeClaim(GameTestHelper helper) {
        selectionRequiresEarnedMasteryAndNativeClaim(helper, "void", "dimensional_manipulation");
    }

    private static void selectionRequiresEarnedMasteryAndNativeClaim(GameTestHelper helper, String monarch, String family) {
        var server = helper.getLevel().getServer();
        var old = PowerPolicyServer.policy(server);
        var reservedBy = UUID.randomUUID();
        var claims = VesselClaimSavedData.get(server.overworld());
        String identity = MonarchRoster.byId(monarch).orElseThrow().nativeVesselId(), key = "vessel:" + identity;
        var vessel = VesselRegistry.byId(net.minecraft.resources.ResourceLocation.parse(identity)).orElseThrow();
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            try {
                PowerPolicyServer.update(server, PowerPolicyServer.revision(server), old.withMonarchs(
                        new MonarchRules(MonarchRules.Mode.UNIQUE, false, 1_000)));
                helper.assertTrue(MonarchVessels.contributed(identity) && !vessel.hasLegacyJobId(),
                        "The Monarch is registered with the actual contributed native Vessel API");
                fixture.state().Player = true; fixture.state().Level = 100; fixture.state().prevLevel = 100;
                fixture.state().jobtimer = JobChangeQuestManager.STATE_SELECTION;
                fixture.state().jobadvpoint = JobChangeQuestManager.requiredPoints(player);
                PowerProgression.acquireAndSelect(player, family);
                int originalClaims = claims.count(key);
                helper.assertTrue(!VesselRegistry.assign(player, vessel), "Direct native assignment cannot mint a protected Monarch");
                JobChangeQuestManager.selectVessel(player, "monarch", identity);
                helper.assertTrue(fixture.state().JOB == 0 && claims.count(key) == originalClaims,
                        "Native quest eligibility alone cannot substitute for earned family Master mastery");
                earnMaster(helper, player, family);
                helper.assertTrue(MonarchVessels.ready(player, identity), "The exact earned native selection state is admitted");
                fixture.state().Player = false;
                helper.assertTrue(!MonarchVessels.ready(player, identity), "Master family progression never manufactures the native System");
                fixture.state().Player = true; fixture.state().Level = 99;
                helper.assertTrue(!MonarchVessels.ready(player, identity), "The actual native level requirement remains enforced");
                fixture.state().Level = 100;
                helper.assertTrue(!VesselRegistry.assign(player, vessel),
                        "Even earned mastery cannot bypass the one-use native selection scope");
                player.getPersistentData().putBoolean("slr_command_vessel_selection_authorized", true);
                JobChangeQuestManager.selectVessel(player, "monarch", identity);
                player.getPersistentData().remove("slr_command_vessel_selection_authorized");
                JobChangeQuestManager.selectVessel(player, "ruler", identity);
                helper.assertTrue(fixture.state().JOB == 0 && claims.count(key) == originalClaims,
                        "Operator-opened and wrong-category selection cannot mint a protected Monarch");
                claims.tryClaim("ruler:thomas_andre", player.getUUID(), 0);
                JobChangeQuestManager.selectVessel(player, "monarch", identity);
                helper.assertTrue(fixture.state().JOB == 0 && MonarchNativeAccess.holdsClaim(server, player.getUUID(), "ruler:thomas_andre"),
                        "New selection cannot move an unrelated existing native claim");
                claims.release(player.getUUID());
                claims.tryClaim(key, reservedBy, 0);
                helper.assertTrue(MonarchNativeAccess.holdsClaim(server, reservedBy, key),
                        "Read-only membership resolves the actual native claim owner");
                JobChangeQuestManager.selectVessel(player, "monarch", identity);
                helper.assertTrue(fixture.state().JOB == 0 && !MonarchNativeAccess.holdsClaim(server, player.getUUID(), key),
                        "An occupied native unique slot rejects the genuine earned request without replacing its owner");
                claims.release(reservedBy);
                double level = fixture.state().Level, mana = fixture.state().MP;
                String skills = fixture.state().abilities;
                JobChangeQuestManager.selectVessel(player, "monarch", identity);
                helper.assertTrue(VesselRegistry.of(player).orElse(null) == vessel
                                && fixture.state().JOB == VesselRegistry.CUSTOM_VESSEL_LEGACY_MIRROR
                                && JobChangeQuestManager.isFinished(player) && !JobChangeQuestManager.isSelectionPending(player)
                                && MonarchNativeAccess.holdsClaim(server, player.getUUID(), key),
                        "Original native selection commits the contributed identity, unique claim and native quest finish");
                helper.assertTrue(fixture.state().Level == level && fixture.state().MP == mana
                                && java.util.Objects.equals(skills, fixture.state().abilities),
                        "Ascension grants no free levels, mana refill, unrelated native skills or System");
                JobChangeQuestManager.selectVessel(player, "monarch", identity);
                helper.assertTrue(claims.count(key) == originalClaims + 1
                                && MonarchNativeAccess.identity(player).orElseThrow().equals(monarch),
                        "Duplicate selection leaves the same single authentic native holder");
            } finally { claims.release(player.getUUID()); }
        } finally {
            claims.release(reservedBy);
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), old);
        }
        helper.succeed();
    }

    private static void earnMaster(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player, String family) {
        var challenges = PowerMasteryCatalog.challenges(family);
        long tick = 100;
        for (var challenge : challenges) {
            if (challenge.unlocks().ordinal() > PowerMastery.MASTER.ordinal()) continue;
            for (int outcome = 0; outcome < challenge.outcomes(); outcome++) {
                tick += Math.max(1, challenge.minimumInterval());
                helper.assertTrue(PowerProgression.observe(player, family, challenges, new MasteryEvidence(
                        UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), challenge.abilities().iterator().next(),
                        challenge.kinds().iterator().next(), tick, 10, true, false, false, challenge.tactics())),
                        "Explicit fixture history passes each actual authored mastery challenge without skipping stages");
            }
        }
        helper.assertTrue(PowerProgression.earned(player, family) == PowerMastery.MASTER,
                "The fixture contains the production Master certificate");
    }
}
