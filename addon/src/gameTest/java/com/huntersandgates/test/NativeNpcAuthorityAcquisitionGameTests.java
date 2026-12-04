package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.ArtifactContent;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.NativeAuthorityDiscovery;
import com.huntersandgates.equipment.ExceptionalCrystalLedger;
import com.huntersandgates.evolution.divine.DivineProgression;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicySavedData;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerMasteryCatalog;
import com.huntersandgates.progression.PowerPortfolio;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.commerce.NpcAuthorityEscrow;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.Portal12Entity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/**
 * Genuine original native source and pickup traversal. A controlled previously
 * mastered Gravity family is a disclosed prerequisite; no discovery, fragment,
 * pickup, attunement or Authority grant is fabricated. Later trial earning has
 * separate behavioral coverage and is deliberately still pending in this case.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeNpcAuthorityAcquisitionGameTests {
    public static final String PROPERTY = "huntersgates.npcAuthorityAcquisition";
    public static final String TEST = "huntersgates:npc_authority_native_acquisition";
    private static final String BATCH = "huntersgates_npc_authority_native_acquisition";
    private static final Path EVIDENCE = Path.of("npc-authority-acquisition-evidence.json");

    @GameTestGenerator public static Collection<TestFunction> actualNpcAuthorityAcquisition() {
        return Boolean.getBoolean(PROPERTY) ? List.of(new TestFunction(BATCH, TEST, "huntersgates:empty", 16_000, 0, true,
                NativeNpcAuthorityAcquisitionGameTests::run)) : List.of();
    }
    @BeforeBatch(batch=BATCH) public static void prepareCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch=BATCH) public static void restoreCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }
    private static void run(GameTestHelper helper) {
        Fixture[] current = {null}; boolean[] closed = {false}; long started = System.nanoTime();
        Runnable close = () -> { if (!closed[0]) { closed[0] = true; if (current[0] != null) current[0].close(); } };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                helper.assertTrue(System.nanoTime()-started < TimeUnit.SECONDS.toNanos(300),
                        "Native Authority discovery stays within its finite original-source journey: " + (current[0] == null ? "capital" : current[0].status()));
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper); current[0].prepare();
                } else if (current[0].tick()) { close.run(); helper.succeed(); }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native Authority source traversal failed", failure);
            }
        });
    }

    static final class Fixture extends NativeSocietyNpcAegisAcquisitionGameTests.Fixture {
        final boolean previousPartial, previousDivine;
        DivineProgression divineMilestones;
        boolean divineRoundTrip, divineReplayDenied;
        Consumer<LivingDropsEvent> fragmentObserver;
        ItemEntity fragmentDrop;
        ItemStack originalFragment;
        AuthorityLedger.Fragment discovered;
        Lot fragmentLot;
        int authorityPhase;
        boolean controlsDone, copiedFragmentDenied, missingFragmentRosterDenied, pickupObserved, returnObserved, replayDenied, archiveRoundTrip;

        Fixture(GameTestHelper helper) {
            super(helper); previousPartial = EvolutionPolicyServer.npcPartialAuthorityEnabled(server);
            previousDivine = EvolutionPolicyServer.npcDivineEnabled(server);
        }
        @Override String runProperty() { return PROPERTY; }
        @Override String runDirectory() { return "gametest-npc-authority-acquisition"; }
        @Override Path evidenceFile() { return EVIDENCE; }
        @Override void beforeEntry() {
            super.beforeEntry();
            setPartial(true); setDivine(true);
            // Disclosed prerequisite only. Hold addon casts so the inherited
            // original native melee and altar-window proof remains unchanged.
            Set<String> completed = PowerMasteryCatalog.challenges("gravity").stream().map(c -> c.id()).collect(Collectors.toSet());
            for (var profile : profiles) {
                NativeSocietyGrowthBridge.enroll(profile);
                helper.assertTrue(PowerPolicyServer.tryAcquireAdditional(server, PowerHolder.nativeHunter(profile.hunterId), "gravity").isEmpty(),
                        "Controlled pre-existing family obeys the actual shared world acquisition policy");
                var portfolio = PowerPortfolio.EMPTY.acquire("gravity").progress("gravity",
                        new FamilyProgress(PowerMastery.TRANSCENDENT, completed, Map.of(), Set.of()));
                var carrier = (NativeGrowthCarrier) (Object) profile;
                helper.assertTrue(carrier.hg$getGrowth() != null, "The native profile owns its ordinary growth record");
                carrier.hg$setPowers(new NativePowerState(profile.hunterId, "gravity", Long.MAX_VALUE, Map.of(), PowerMastery.TRANSCENDENT, portfolio));
                helper.assertTrue(PowerPolicyServer.authorityGrant(server, new AuthorityLedger.Key(PowerHolder.nativeHunter(profile.hunterId), "gravity")).isEmpty(),
                        "Controlled Transcendent mastery creates no Authority or fragment receipt");
                helper.assertTrue(ExceptionalCrystalLedger.get(server).divineProgress(profile.hunterId).equals(DivineProgression.EMPTY),
                        "Controlled mastery alone grants no divine qualification");
            }
            civic.data.setDirty();
        }
        @Override void observe() {
            super.observe();
            fragmentObserver = event -> {
                if (event.getEntity() != boss || event.getSource().getEntity() != raidBody) return;
                var found = event.getDrops().stream().filter(drop -> drop.getItem().is(ArtifactContent.AUTHORITY_FRAGMENT.get())).toList();
                helper.assertTrue(found.size() == 1 && fragmentDrop == null, "Only the real native boss drop pipeline issues this fragment once");
                fragmentDrop = found.getFirst(); originalFragment = fragmentDrop.getItem().copy();
                discovered = NativeAuthorityDiscovery.fragment(server, originalFragment);
                helper.assertTrue(discovered != null && discovered.custody() == AuthorityLedger.Custody.GROUND
                                && discovered.originalDrop().equals(fragmentDrop.getUUID()) && discovered.source().instance().equals(instance.id())
                                && discovered.source().encounter().equals(encounter.key()) && discovered.source().marker().equals(marker.id())
                                && discovered.owner().holder().equals(PowerHolder.nativeHunter(finder())) && discovered.owner().family().equals("gravity"),
                        "The fragment receipt binds its real native source, original physical drop and actual NPC owner");
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDropsEvent.class, fragmentObserver);
        }
        @Override boolean afterDrops(long now) throws Exception {
            helper.assertTrue(now-stageTick < 2400, "Original fragment pickup and return stay within the bounded native journey: phase="
                    +authorityPhase+", controls="+controlsDone+", pickup="+pickupObserved+", return="+returnObserved
                    +", bodyAlive="+(raidBody!=null&&raidBody.isAlive())+", bodyRemoved="+(raidBody==null?"none":raidBody.getRemovalReason())
                    +", dropRemoved="+(fragmentDrop!=null&&fragmentDrop.isRemoved())
                    +", distance="+(fragmentDrop==null||raidBody==null?-1:raidBody.distanceToSqr(fragmentDrop))
                    +", lot="+(fragmentLot==null?"none":fragmentLot.status)+", homeBody="+(homeBody!=null)
                    +", playerDimension="+hunter.player.level().dimension().location()
                    +", activeGate="+hunter.player.getPersistentData().hasUUID("hs_active_gate")
                    +", attuned="+(discovered!=null&&PowerPolicyServer.authorityGrant(server,discovered.owner()).isPresent()));
            helper.assertTrue(fragmentDrop != null && discovered != null && originalGateUnloaded,
                    "The fragment originates in the witnessed original God encounter even after its remote source gate unloads");
            if (authorityPhase == 0) {
                if (!controlsDone) {
                    helper.assertTrue(dungeon.getEntity(fragmentDrop.getUUID()) == fragmentDrop,
                            "The actual fragment ItemEntity joins its native level before collection");
                    var copied = new ItemEntity(dungeon, fragmentDrop.getX(), fragmentDrop.getY(), fragmentDrop.getZ(), originalFragment.copy());
                    copied.setNoPickUpDelay(); dungeon.addFreshEntity(copied);
                    copiedFragmentDenied = NativeAuthorityDiscovery.ground(raidBody, copied) == null && !NpcAuthorityEscrow.collect(raidBody, copied);
                    copied.discard();
                    var active = hunter.player.getPersistentData(); var exact = active.getList("hs_active_gate_npcs", Tag.TAG_COMPOUND).copy();
                    try {
                        active.remove("hs_active_gate_npcs");
                        missingFragmentRosterDenied = NativeAuthorityDiscovery.ground(raidBody, fragmentDrop) == null
                                && !NpcAuthorityEscrow.collect(raidBody, fragmentDrop);
                    } finally { active.put("hs_active_gate_npcs", exact); }
                    helper.assertTrue(copiedFragmentDenied && missingFragmentRosterDenied,
                            "Neither a copied fragment stack nor absent original native body membership can acquire custody");
                    controlsDone = true;
                }
                raidBody.setTarget(null);
                if (!pickupObserved) raidBody.teleportTo(fragmentDrop.getX(), fragmentDrop.getY(), fragmentDrop.getZ());
                fragmentLot = commerce.lot(fragmentDrop.getUUID());
                if (fragmentLot == null) return false; // Production entity tick performs the positive pickup.
                helper.assertTrue(fragmentDrop.isRemoved() && fragmentDrop.getItem().isEmpty()
                                && fragmentLot.owner.equals(Owner.hunter(finder())) && ItemStack.matches(originalFragment, read(fragmentLot))
                                && PowerPolicyServer.authorityFragment(server, discovered.identity()).orElseThrow().custody() == AuthorityLedger.Custody.STORED
                                && PowerPolicyServer.authorityGrant(server, discovered.owner()).isEmpty()
                                && hunter.player.getInventory().countItem(ArtifactContent.AUTHORITY_FRAGMENT.get()) == 0,
                        "Only the NPC collects the original delayed drop into its sole native escrow; custody grants no Authority");
                pickupObserved = true;
                var portals = dungeon.getEntitiesOfClass(Portal12Entity.class, hunter.player.getBoundingBox().inflate(192),
                        portal -> portal.getPersistentData().getString("slr_dungeon_instance").equals(instance.id().toString()));
                if (portals.isEmpty()) return false;
                helper.assertTrue(portals.size() == 1, "The original completed encounter creates one native return portal");
                if (!moveWithinOriginalParty(portals.getFirst().position())) return false;
                portals.getFirst().mobInteract(hunter.player, InteractionHand.MAIN_HAND); authorityPhase = 1; return false;
            }
            if (hunter.player.serverLevel() != home || hunter.player.getPersistentData().hasUUID("hs_active_gate")) return false;
            if (hunter.player.isChangingDimension()) SanctuaryRecoveryControls.acknowledgeTravel(helper, hunter.player);
            recoverNativeReturn();
            if (homeBody == null) {
                HunterPresenceManager.materializeNearPlayer(hunter.player, finderProfile);
                if (finderProfile.presenceEntityId != null && home.getEntity(finderProfile.presenceEntityId) instanceof HunterEntity body) homeBody = body;
                if (homeBody == null) return false;
                helper.assertTrue(homeBody != raidBody && raidBody.isRemoved() && HunterPresenceManager.profileFor(civic.data, homeBody) == finderProfile,
                        "The same stable native Hunter returns in its actual canonical presence before attunement");
                homeBody.setInvulnerable(true); returnObserved = true;
            }
            var grant = PowerPolicyServer.authorityGrant(server, discovered.owner()).orElse(null);
            if (grant == null) return false; // Production entity tick consumes the original stored fragment at home.
            helper.assertTrue(grant.stage() == AuthorityLedger.Stage.NONE && !grant.partial().certified()
                            && grant.partial().fragment().equals(discovered.identity()) && grant.complete() == null
                            && fragmentLot.status == LotStatus.CLAIMED && fragmentLot.stack.isEmpty()
                            && PowerPolicyServer.authorityFragment(server, discovered.identity()).orElseThrow().custody() == AuthorityLedger.Custody.CONSUMED
                            && !PowerEvolution.canUse(homeBody, PowerCatalog.get().abilities().get("gravity_authority"))
                            && !com.huntersandgates.integration.NativeHunterAccess.isSystemPlayer(homeBody),
                    "Real attunement consumes one original but still requires later trials and grants neither a technique nor the System");
            var crystals=ExceptionalCrystalLedger.get(server);
            var source=crystals.receipt(instance.id()).orElseThrow();
            divineMilestones=crystals.divineProgress(finder());
            helper.assertTrue(source.finder().equals(finder())&&source.divine()!=null&&source.divine().family().equals("gravity")
                            && !source.divine().completeGravityAuthority()
                            && divineMilestones.stage()==DivineProgression.Stage.OMEGA_QUALIFIED&&divineMilestones.victories()==1,
                    "The one original native boss victory records exactly the first earned Omega milestone, not God or Ascension");
            int previousDrops = observedDrops.getDrops().size();
            NativeAegisDiscovery.beforeDeath(observedDeath); NativeAegisDiscovery.drops(observedDrops); NativeAegisDiscovery.drops(observedDrops);
            replayDenied = observedDrops.getDrops().size() == previousDrops
                    && !PowerPolicyServer.authoritySourceAvailable(server, instance.id())
                    && PowerPolicyServer.authorityGrant(server, discovered.owner()).filter(grant::equals).isPresent();
            helper.assertTrue(replayDenied, "Re-delivery of actual old native events cannot issue another fragment or certify a trial");
            divineReplayDenied=crystals.divineProgress(finder()).equals(divineMilestones);
            helper.assertTrue(divineReplayDenied,"The same actual old boss event cannot record a second divine milestone");
            var crystalArchive=crystals.save(new CompoundTag(),server.registryAccess());
            var crystalRestored=ExceptionalCrystalLedger.load(crystalArchive,server.registryAccess());
            divineRoundTrip=crystalRestored.healthy()&&crystalRestored.divineProgress(finder()).equals(divineMilestones)
                    &&crystalRestored.receipt(instance.id()).filter(source::equals).isPresent();
            helper.assertTrue(divineRoundTrip,"The original crystal receipt and derived qualification survive the actual native codec");
            var saved = server.overworld().getDataStorage().get(new SavedData.Factory<>(
                    () -> new PowerPolicySavedData(PowerPolicy.defaults(), false), PowerPolicySavedData::load, null), PowerPolicySavedData.NAME);
            helper.assertTrue(saved != null, "The existing world-power owner contains the actual Authority archive");
            var tag = saved.save(new CompoundTag(), server.registryAccess());
            var reloaded = PowerPolicySavedData.load(tag, server.registryAccess());
            archiveRoundTrip = reloaded.healthy() && tag.equals(reloaded.save(new CompoundTag(), server.registryAccess()));
            helper.assertTrue(archiveRoundTrip, "Normal production world-power loading retains exact original provenance and pending attunement");
            writeAuthorityEvidence(grant); return true;
        }
        private void writeAuthorityEvidence(AuthorityLedger.Grant grant) throws Exception {
            var row = new LinkedHashMap<String, Object>();
            row.put("schema", 1); row.put("test", TEST); row.put("scope", "native_npc_authority_fragment_acquisition"); row.put("status", "pass");
            row.put("fresh_world_run", runId.toString()); row.put("world_directory", runDirectory());
            row.put("controlled_mastery_prerequisite", true); row.put("controlled_native_survival_and_navigation", true);
            row.put("synthetic_fragment_receipt", false); row.put("live_discovery", true); row.put("native_admission", true);
            row.put("native_generation", true); row.put("original_gate_unloaded", originalGateUnloaded);
            row.put("native_god_protection_unchanged", ordinaryMeleeRefused); row.put("native_melee_hits", nativeHits);
            row.put("native_attacks", attacks); row.put("native_damage", damage); row.put("real_deaths", realDeaths); row.put("real_drops", realDrops);
            row.put("gate", gate.getStringUUID()); row.put("instance", instance.id().toString()); row.put("encounter", encounter.key());
            row.put("marker", marker.id()); row.put("native_hunter", finder().toString()); row.put("original_body", raidBody.getStringUUID());
            row.put("fragment", discovered.identity().toString()); row.put("original_fragment_drop", discovered.originalDrop().toString());
            row.put("family", "gravity"); row.put("original_npc_pickup", pickupObserved); row.put("native_return", returnObserved);
            row.put("copied_drop_denied", copiedFragmentDenied); row.put("missing_roster_denied", missingFragmentRosterDenied);
            row.put("replay_denied", replayDenied); row.put("save_load_round_trip", archiveRoundTrip);
            row.put("original_fragment_consumed", true); row.put("attuned_at", grant.partial().attunedAt());
            row.put("earned_authority", "NONE"); row.put("post_attunement_trials_pending", true);
            row.put("divine_stage",divineMilestones.stage().name()); row.put("divine_victories",divineMilestones.victories());
            row.put("divine_receipt_round_trip",divineRoundTrip);row.put("divine_replay_denied",divineReplayDenied);
            Files.writeString(EVIDENCE, new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n");
        }
        private void setPartial(boolean enabled) {
            var view = EvolutionPolicyServer.snapshot(server);
            EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4), view.policy().revision(),
                    EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, enabled);
        }
        private void setDivine(boolean enabled) {
            var view=EvolutionPolicyServer.snapshot(server);
            EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4),view.policy().revision(),
                    EvolutionPolicy.Feature.NPC_DIVINE_PROGRESSION,enabled);
        }
        @Override public void close() {
            if (fragmentObserver != null) NeoForge.EVENT_BUS.unregister(fragmentObserver);
            try { super.close(); } finally { try { setPartial(previousPartial); } finally { setDivine(previousDivine); } }
        }
    }
    private NativeNpcAuthorityAcquisitionGameTests() {}
}
