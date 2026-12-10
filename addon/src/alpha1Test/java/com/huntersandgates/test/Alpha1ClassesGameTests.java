package com.huntersandgates.test;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.JudgmentTrialProgress;
import com.huntersandgates.families.sans.JudgmentTrialStore;
import com.huntersandgates.families.sans.JudgmentVesselClaim;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.release.Alpha1Profile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.ShadowMonarchManager;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;
import net.solocraft.util.VesselProgressionManager;

/** Alpha 1 admission and compatibility components, never a survival progression receipt.
 * Prepared quest history and historical identities are explicit disposable fixture inputs.
 * Ordinary six-class cast/slot/resource tests remain in the original native inventory. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class Alpha1ClassesGameTests {
    private Alpha1ClassesGameTests() {}

    private static void requireProfile(GameTestHelper helper) {
        helper.assertTrue(Alpha1Profile.enabled(), "This suite requires the real Alpha 1 release profile; it must not skip under legacy");
        helper.assertTrue(Alpha1Profile.permitsNewAdvancement("shadow")
                        && !Alpha1Profile.permitsNewAdvancement("judgment")
                        && !Alpha1Profile.permitsNewAdvancement("unregistered_job"),
                "Only the retained native player Shadow route is admitted");
        helper.assertTrue(MonarchNativeAccess.claimOwnerAvailable(helper.getLevel().getServer()),
                "The actual native claim owner and its read-only adapter must be loaded");
    }

    @GameTest(template = "empty", batch = "alpha1_classes", timeoutTicks = 60)
    public static void ordinaryNativeClassCannotSubstituteForSystemAndTheFirstJobTrial(GameTestHelper helper) {
        requireProfile(helper);
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            helper.assertTrue(HunterClassAccess.role(player).isPresent() && !NativeHunterAccess.isSystemPlayer(player)
                            && !JobChangeQuestManager.isSelectionPending(player) && VesselRegistry.of(player).isEmpty(),
                    "Controlled native class assignment supplies neither System nor completed native Job Change history");
            var before = Snapshot.capture(fixture);
            helper.assertTrue(MonarchNativeAccess.requestSelection(player).isPresent(),
                    "The ordinary survival request cannot open unearned native selection");
            JobChangeQuestManager.selectVessel(player, "ruler", "ashborn");
            before.assertUnchanged(helper, fixture, "Actual native first-job selection without earned eligibility");
            helper.assertTrue(VesselRegistry.of(player).isEmpty() && HunterAdvancements.definition(player).isEmpty(),
                    "No native identity or advanced class kit appears after refusal");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "alpha1_classes", timeoutTicks = 80)
    public static void everyDeferredVesselRejectsSelectionAndBothLowerNativeAssignmentApis(GameTestHelper helper) {
        requireProfile(helper);
        int deferred = 0;
        try (var fixture = TestHunters.awakened(helper)) {
            prepareSelection(fixture, 100);
            preserveUnknownLegacy(fixture);
            for (var vessel : VesselRegistry.all()) {
                if (HunterAdvancements.permitsNewVessel(vessel)) continue;
                deferred++;
                var player = fixture.player;
                var before = Snapshot.capture(fixture);
                String identity = VesselRegistry.storedIdentity(vessel);
                helper.assertTrue(MonarchNativeAccess.selectionDenial(player, vessel.kind().legacyType(), identity).isPresent(),
                        "Prepared native quest history cannot open a deferred release route: " + vessel.id());
                JobChangeQuestManager.selectVessel(player, vessel.kind().legacyType(), identity);
                before.assertUnchanged(helper, fixture, "Native selector for " + vessel.id());
                helper.assertTrue(!VesselRegistry.assign(player, vessel),
                        "The lower native registry cannot mint a deferred identity: " + vessel.id());
                before.assertUnchanged(helper, fixture, "Native registry assignment for " + vessel.id());
                if (vessel.hasLegacyJobId()) {
                    var definition = VesselManager.definitionForJob(vessel.legacyJobId());
                    helper.assertTrue(VesselManager.assignPlayer(player, definition, true, true) == VesselManager.AssignmentResult.INVALID,
                            "Legacy native assignment is denied before claiming or applying its identity: " + vessel.id());
                    before.assertUnchanged(helper, fixture, "Legacy native assignment for " + vessel.id());
                }
            }
            helper.assertTrue(deferred >= 8, "All eight deferred roster jobs and any additional native jobs must be exercised");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "alpha1_classes", timeoutTicks = 100)
    public static void historicalDeferredNativeIdentitiesSurviveActualSaveLoadAndNativeReconciliation(GameTestHelper helper) {
        requireProfile(helper);
        int restoredJobs = 0;
        for (var vessel : VesselRegistry.all()) {
            if (HunterAdvancements.permitsNewVessel(vessel)) continue;
            try (var original = TestHunters.awakened(helper);
                    var restored = TestHunters.reopenIdentity(helper, original.player.getGameProfile())) {
                var claims = VesselClaimSavedData.get(helper.getLevel().getServer().overworld());
                UUID owner = original.player.getUUID();
                try {
                    // Historical saved capability and ledger are inputs, not an acquisition through Alpha 1.
                    var state = original.state();
                    state.Player = true;
                    state.Level = 100;
                    state.prevLevel = state.Level;
                    state.Xp = 37;
                    state.golds = 113;
                    state.MP = 17;
                    state.JOB = vessel.hasLegacyJobId() ? vessel.legacyJobId() : VesselRegistry.CUSTOM_VESSEL_LEGACY_MIRROR;
                    state.vesselType = vessel.kind().legacyType();
                    state.vesselIdentity = VesselRegistry.storedIdentity(vessel);
                    state.finished_quests = "job_change,";
                    state.jobtimer = JobChangeQuestManager.STATE_IDLE;
                    original.player.getInventory().setItem(7, new ItemStack(Items.BREAD, 3));
                    preserveUnknownLegacy(original);
                    helper.assertTrue(claims.tryClaim(claimKey(vessel), owner, 0), "Install only this fixture's declared historical native claim");
                    prepareHistoricalEntitlements(helper, original, vessel);
                    var saved = Snapshot.capture(original);
                    restored.player.load(original.player.saveWithoutId(new CompoundTag()));
                    saved.assertUnchanged(helper, restored, "Actual historical player NBT restoration for " + vessel.id());
                    helper.assertTrue(restored.player.getUUID().equals(owner)
                                    && VesselRegistry.of(restored.player).filter(v -> v.id().equals(vessel.id())).isPresent(),
                            "Actual player NBT restore retains the historical native identity: " + vessel.id());
                    var before = Snapshot.capture(restored);
                    helper.assertTrue(HunterAdvancements.permitsAssignment(restored.player, vessel),
                            "The release policy permits recovery of the same persisted earned identity: " + vessel.id());
                    VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(restored.player));
                    VesselManager.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(restored.player, false));
                    before.assertUnchanged(helper, restored, "Native historical identity reconciliation for " + vessel.id());
                    helper.assertTrue(MonarchNativeAccess.holdsClaim(restored.player.server, owner, claimKey(vessel)),
                            "The original native claim remains owned after login and respawn: " + vessel.id());
                    MonarchRoster.byVesselId(vessel.id().toString()).ifPresent(job -> helper.assertTrue(
                            HunterAdvancements.definition(restored.player).filter(earned -> earned.id().equals(job.id())).isPresent(),
                            "Deferring new acquisition never revokes the existing authenticated class advancement: " + job.id()));
                    if (vessel.hasLegacyJobId()) {
                        helper.assertTrue(VesselManager.assignPlayer(restored.player,
                                        VesselManager.definitionForJob(vessel.legacyJobId()), false, false) == VesselManager.AssignmentResult.SUCCESS,
                                "The native same-job recovery API remains available for its historical owner");
                        before.assertUnchanged(helper, restored, "Same native legacy identity repair for " + vessel.id());
                    }
                    restoredJobs++;
                } finally {
                    claims.release(owner);
                }
            }
        }
        helper.assertTrue(restoredJobs >= 8, "Historical compatibility covers every deferred registered roster job");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "alpha1_first_job", timeoutTicks = 80)
    public static void preparedLevelFortyShadowSelectionUsesTheNativeClaimAndKeepsNativeProgression(GameTestHelper helper) {
        requireProfile(helper);
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            var claims = VesselClaimSavedData.get(player.server.overworld());
            try {
                int nativeLevel = player.server.overworld().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL);
                helper.assertTrue(nativeLevel == 40 && JobChangeQuestManager.requiredPoints(player) == 50,
                        "The pinned native first Job Change defaults remain unchanged in this qualification world");
                prepareSelection(fixture, nativeLevel);
                preserveUnknownLegacy(fixture);
                double xp = fixture.state().Xp, gold = fixture.state().golds, mana = fixture.state().MP;
                var originalLegacy = fixture.player.getData(PowerProfiles.PROGRESSION).copy();
                var shadow = MonarchRoster.byId("shadow").orElseThrow();
                String key = MonarchNativeAccess.claimKey(shadow).orElseThrow();
                helper.assertTrue(!MonarchNativeAccess.hasAnyClaim(player.server, player.getUUID()),
                        "The controlled first-job selector begins without a native claim");
                JobChangeQuestManager.selectVessel(player, "ruler", "ashborn");
                helper.assertTrue(MonarchNativeAccess.identity(player).filter("shadow"::equals).isPresent()
                                && MonarchNativeAccess.holdsClaim(player.server, player.getUUID(), key)
                                && JobChangeQuestManager.isShadowPresentation(player),
                        "Actual native selection owns the Shadow identity, unique claim and original pending presentation");
                helper.assertTrue(HunterAdvancements.definition(player).filter(job -> job.id().equals("shadow")).isPresent(),
                        "The class adapter recognizes the earned level 40 native Shadow job without an invented level 100 gate");
                var portfolio = HunterAdvancements.portfolio(player).orElseThrow();
                helper.assertTrue(portfolio.families().keySet().equals(shadow.supportedFamilies())
                                && portfolio.families().values().stream().allMatch(progress -> progress.earned() == PowerMastery.INTERMEDIATE),
                        "Research projects the actual native level 40 band; first Job Change does not grant Master or Transcendent");
                PowerProfiles.ensureAwakening(player);
                helper.assertTrue(fixture.state().Level == nativeLevel && fixture.state().Xp == xp
                                && fixture.state().golds == gold && fixture.state().MP == mana
                                && fixture.state().Player && originalLegacy.equals(player.getData(PowerProfiles.PROGRESSION))
                                && "1:future_family".equals(player.getData(PowerProfiles.FAMILY)),
                        "Selection and reconciliation grant no free level, XP, gold, refill or rewritten legacy research");
                var selected = Snapshot.capture(fixture);
                JobChangeQuestManager.selectVessel(player, "ruler", "ashborn");
                selected.assertUnchanged(helper, fixture, "Duplicate native Shadow request");
                claims.release(player.getUUID());
                helper.assertTrue(HunterAdvancements.definition(player).isEmpty(),
                        "A stored Shadow identity without its actual native claim never authorizes the addon class kit");
            } finally {
                claims.release(player.getUUID());
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "alpha1_classes", timeoutTicks = 60)
    public static void deferredJudgmentControlsRejectNewEntryWithoutErasingSavedTrialOrRecovery(GameTestHelper helper) throws CommandSyntaxException {
        requireProfile(helper);
        try (var fixture = TestHunters.awakened(helper)) {
            prepareSelection(fixture, 100);
            var player = fixture.player;
            @SuppressWarnings("unchecked")
            var attachment = (AttachmentType<String>) NeoForgeRegistries.ATTACHMENT_TYPES.get(
                    ResourceLocation.fromNamespaceAndPath("huntersgates", "sans_judgment_trial"));
            helper.assertTrue(attachment != null, "The original durable Judgment checkpoint is still registered");
            var trial = new JudgmentTrialProgress(player.getUUID(), 0, JudgmentTrialProgress.Trial.JOB_CHANGE, UUID.randomUUID(), 1);
            player.setData(attachment, trial.encode());
            var source = player.createCommandSourceStack().withPermission(0);
            var dispatcher = player.server.getCommands().getDispatcher();
            var before = Snapshot.capture(fixture);
            for (String control : List.of("enter", "practice", "claim")) {
                var node = dispatcher.findNode(List.of("hunterjudgment", control));
                helper.assertTrue(node != null && !node.canUse(source), "Deferred new Judgment control is unavailable: " + control);
            }
            for (String recovery : List.of("leave", "abandon")) {
                var node = dispatcher.findNode(List.of("hunterjudgment", recovery));
                helper.assertTrue(node != null && node.canUse(source), "The existing trial recovery control remains available: " + recovery);
            }
            try {
                dispatcher.execute("hunterjudgment enter job", source);
                throw new AssertionError("The ordinary deferred entry command unexpectedly executed");
            } catch (CommandSyntaxException expectedRefusal) {
                // Exercise the real player command tree; node visibility alone is not admission evidence.
            }
            helper.assertTrue(!JudgmentVesselClaim.ready(player) && trial.equals(JudgmentTrialStore.read(player).orElseThrow())
                            && trial.encode().equals(player.getData(attachment)),
                    "A complete native selection fixture cannot claim Judgment; its exact historical trial remains intact");
            before.assertUnchanged(helper, fixture, "Deferred Judgment entry command");
        }
        helper.succeed();
    }

    /** Deliberately supplied native eligibility, not a completed Igris/Cartenon playthrough. */
    private static void prepareSelection(TestHunters fixture, int level) {
        var state = fixture.state();
        state.Player = true;
        state.Level = level;
        state.prevLevel = level;
        state.jobtimer = JobChangeQuestManager.STATE_SELECTION;
        state.jobadvpoint = JobChangeQuestManager.requiredPoints(fixture.player);
        state.finished_quests = "";
        fixture.player.getPersistentData().remove("slr_command_vessel_selection_authorized");
        fixture.player.getPersistentData().getCompound("PlayerPersisted").remove("slr_job_change_selection_open_after");
    }

    private static void preserveUnknownLegacy(TestHunters fixture) {
        var legacy = new CompoundTag();
        legacy.putInt("future_schema", 211);
        legacy.putString("owner_note", "retain exactly");
        fixture.player.setData(PowerProfiles.FAMILY, "1:future_family");
        fixture.player.setData(PowerProfiles.PROGRESSION, legacy);
    }

    private static String claimKey(Vessel vessel) {
        return vessel.hasLegacyJobId() ? VesselManager.definitionForJob(vessel.legacyJobId()).key() : "vessel:" + vessel.id();
    }

    /** Legacy native assignment reconciles the earned kit before saving an initialized character.
     * The declared identity above needs that original owner before its save/preservation baseline;
     * an empty Plist is not a fully initialized level-100 historical Vessel. */
    private static void prepareHistoricalEntitlements(GameTestHelper helper, TestHunters fixture, Vessel vessel) {
        String ordinarySkill = PowerAbilities.byId("super_strength_1").name();
        NativeHunterAccess.learn(fixture.player, ordinarySkill);
        helper.assertTrue(NativeHunterAccess.hasLearned(fixture.player, ordinarySkill)
                        && NativeHunterAccess.equip(fixture.player, ordinarySkill, 16),
                "Declared historical save carries a real learned and equipped ordinary Fighter skill");
        var learnedBefore = List.copyOf(NativeHunterAccess.learned(fixture.player));
        var player = fixture.player;
        int experienceLevel = player.experienceLevel, totalExperience = player.totalExperience;
        float experienceProgress = player.experienceProgress, health = player.getHealth();
        int food = player.getFoodData().getFoodLevel();
        float saturation = player.getFoodData().getSaturationLevel();
        initializeHistoricalShadowRoster(helper, fixture, vessel);
        var declared = Snapshot.capture(fixture);

        VesselProgressionManager.reconcileEntitlements(fixture.player);
        helper.assertTrue(NativeHunterAccess.learned(fixture.player).containsAll(learnedBefore)
                        && ordinarySkill.equals(NativeHunterAccess.equipped(fixture.player, 16)),
                "Native entitlement initialization retains every prior learned skill and its occupied slot: " + vessel.id());
        if (vessel.id().equals(VesselRegistry.id("christopher_reed"))) {
            var beforeObservation = Snapshot.capture(fixture);
            var earned = VesselProgressionManager.unlockedSkills(fixture.player, vessel.legacyJobId());
            helper.assertTrue(earned.equals(List.of("Fire Charge", "Meteor Rain", "Fireflies"))
                            && NativeHunterAccess.learned(fixture.player).containsAll(earned),
                    "The original native level-100 Christopher Reed kit is present before saving");
            beforeObservation.assertUnchanged(helper, fixture, "Native Christopher Reed unlocked-skill observation");
        }

        // Only this explicit pre-save entitlement setup may populate the native skill list
        // and its own sync marker. Every other original field must already be unchanged.
        var initializedState = declared.nativeState.copy();
        initializedState.putString("Plist", fixture.state().Plist);
        var initializedPersistent = declared.persistent.copy();
        initializedPersistent.putInt("sololeveling:last_synced_job_skills", (int) fixture.state().JOB);
        new Snapshot(initializedState, initializedPersistent, declared.claims, declared.inventory,
                declared.familyPresent, declared.family, declared.progressionPresent, declared.progression)
                .assertUnchanged(helper, fixture, "Native historical entitlement initialization for " + vessel.id());
        helper.assertTrue(player.experienceLevel == experienceLevel && player.totalExperience == totalExperience
                        && player.experienceProgress == experienceProgress && player.getHealth() == health
                        && player.getFoodData().getFoodLevel() == food && player.getFoodData().getSaturationLevel() == saturation,
                "Native entitlement initialization preserves vanilla XP, health and food without refills: " + vessel.id());

        var canonical = Snapshot.capture(fixture);
        VesselProgressionManager.reconcileEntitlements(fixture.player);
        canonical.assertUnchanged(helper, fixture, "Repeated native historical entitlement reconciliation for " + vessel.id());
    }

    /** JobSkillManager checks Grand Marshal ownership for every server-side player.
     * Its native owner lazily initializes this empty roster even for non-Shadow jobs.
     * Initialize it before the entitlement baseline, without assigning any identity,
     * roster entry or authority and without exempting the compound from comparison. */
    private static void initializeHistoricalShadowRoster(GameTestHelper helper, TestHunters fixture, Vessel vessel) {
        String key = "sololeveling_shadow_monarch";
        var before = Snapshot.capture(fixture);
        helper.assertTrue(!before.persistent.contains(key),
                "This declared historical fixture starts without a Shadow roster to replace: " + vessel.id());
        helper.assertTrue(ShadowMonarchManager.shadowLevelCap(fixture.player) == 40,
                "The original native level-100 roster cap is derived without granting shadow progression");
        helper.assertTrue(!ShadowMonarchManager.hasAssignedGrandMarshal(fixture.player),
                "Native empty-roster initialization grants no Grand Marshal authority: " + vessel.id());

        var expectedRoster = new CompoundTag();
        expectedRoster.put("shadows", new ListTag());
        expectedRoster.put("formations", new ListTag());
        expectedRoster.putInt("rank_schema", 3);
        expectedRoster.putInt("shadow_level_cap", 40);
        var initializedPersistent = before.persistent.copy();
        initializedPersistent.put(key, expectedRoster);
        new Snapshot(before.nativeState, initializedPersistent, before.claims, before.inventory,
                before.familyPresent, before.family, before.progressionPresent, before.progression)
                .assertUnchanged(helper, fixture, "Native empty historical Shadow roster initialization for " + vessel.id());
    }

    private record Snapshot(CompoundTag nativeState, CompoundTag persistent, CompoundTag claims,
            ListTag inventory, boolean familyPresent, String family, boolean progressionPresent, CompoundTag progression) {
        static Snapshot capture(TestHunters fixture) {
            var player = fixture.player;
            return new Snapshot(fixture.state().serializeNBT(player.registryAccess()).copy(), player.getPersistentData().copy(),
                    VesselClaimSavedData.get(player.server.overworld()).save(new CompoundTag(), player.registryAccess()).copy(),
                    player.getInventory().save(new ListTag()), player.hasData(PowerProfiles.FAMILY),
                    player.hasData(PowerProfiles.FAMILY) ? player.getData(PowerProfiles.FAMILY) : "",
                    player.hasData(PowerProfiles.PROGRESSION),
                    player.hasData(PowerProfiles.PROGRESSION) ? player.getData(PowerProfiles.PROGRESSION).copy() : new CompoundTag());
        }
        void assertUnchanged(GameTestHelper helper, TestHunters fixture, String operation) {
            var actual = capture(fixture);
            NativeStateAssertions.exactCompound(helper, nativeState, actual.nativeState, operation + " native capability");
            NativeStateAssertions.exactCompound(helper, persistent, actual.persistent, operation + " native persistence");
            NativeStateAssertions.exactCompound(helper, claims, actual.claims, operation + " complete claim ledger");
            helper.assertTrue(inventory.equals(actual.inventory), operation + " preserves every inventory item and native component");
            helper.assertTrue(familyPresent == actual.familyPresent && family.equals(actual.family),
                    operation + " preserves the exact legacy family and attachment presence");
            helper.assertTrue(progressionPresent == actual.progressionPresent,
                    operation + " preserves the legacy progression attachment presence");
            NativeStateAssertions.exactCompound(helper, progression, actual.progression, operation + " legacy progression");
        }
    }
}
