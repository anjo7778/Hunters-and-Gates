package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import com.huntersandgates.equipment.ArtifactContent;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.NativeAuthorityDiscovery;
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
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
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
        final boolean previousPartial;
        Consumer<LivingDropsEvent> fragmentObserver;
        Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Post> pickupTickObserver;
        Consumer<ItemEntityPickupEvent.Pre> fragmentPickupPre;
        Consumer<ItemEntityPickupEvent.Post> fragmentPickupPost;
        Consumer<EntityLeaveLevelEvent> fragmentLeave;
        Consumer<EntityInvulnerabilityCheckEvent> fragmentDamageCheck;
        final List<Map<String,Object>> fragmentObservations = new ArrayList<>();
        final Map<String,Integer> fragmentObservationCounts = new LinkedHashMap<>();
        Throwable fragmentObservationFailure;
        int fragmentObservationBytes;
        boolean fragmentObservationTruncated, separationConsidered, authorityClosed;
        String observerSeparation = "not_observed";
        BlockPos observerSupportingBlock;
        ItemEntity fragmentDrop;
        ItemStack originalFragment;
        AuthorityLedger.Fragment discovered;
        Lot fragmentLot;
        int authorityPhase;
        int pickupNativeTicks, pickupNativeOpportunities, returnObservations;
        String lastReturnWait = "not_started", portalInteraction = "not_requested";
        boolean controlsDone, copiedFragmentDenied, missingFragmentRosterDenied, pickupObserved, returnObserved, replayDenied, archiveRoundTrip;

        Fixture(GameTestHelper helper) {
            super(helper); previousPartial = EvolutionPolicyServer.npcPartialAuthorityEnabled(server);
        }
        @Override String runProperty() { return PROPERTY; }
        @Override String runDirectory() { return "gametest-npc-authority-acquisition"; }
        @Override Path evidenceFile() { return EVIDENCE; }
        @Override void beforeEntry() {
            super.beforeEntry();
            setPartial(true);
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
            }
            civic.data.setDirty();
        }
        @Override String extendedAltarObservationLabel(){return "HG_AUTHORITY_IN_ROOM_ALTAR_APPROACH";}
        @Override boolean tick() throws Exception {
            if (fragmentObservationFailure != null)
                throw new IllegalStateException("Exact native fragment observation failed", fragmentObservationFailure);
            if (fragmentDrop != null && !separationConsidered && dungeon.getEntity(fragmentDrop.getUUID()) == fragmentDrop) {
                observeFragment("first_fixture_drop", null, null);
                if (fragmentObservationFailure != null)
                    throw new IllegalStateException("Exact native fragment observation failed", fragmentObservationFailure);
                separateControlledObserver();
            }
            return super.tick();
        }
        @Override void observe() {
            super.observe();
            fragmentObserver = event -> {
                if (event.getEntity() != boss || event.getSource().getEntity() != raidBody) return;
                try {
                var found = event.getDrops().stream().filter(drop -> drop.getItem().is(ArtifactContent.AUTHORITY_FRAGMENT.get())).toList();
                helper.assertTrue(found.size() == 1 && fragmentDrop == null, "Only the real native boss drop pipeline issues this fragment once");
                fragmentDrop = found.getFirst(); originalFragment = fragmentDrop.getItem().copy();
                discovered = NativeAuthorityDiscovery.fragment(server, originalFragment);
                helper.assertTrue(discovered != null && discovered.custody() == AuthorityLedger.Custody.GROUND
                                && discovered.originalDrop().equals(fragmentDrop.getUUID()) && discovered.source().instance().equals(instance.id())
                                && discovered.source().encounter().equals(encounter.key()) && discovered.source().marker().equals(marker.id())
                                && discovered.owner().holder().equals(PowerHolder.nativeHunter(finder())) && discovered.owner().family().equals("gravity"),
                        "The fragment receipt binds its real native source, original physical drop and actual NPC owner");
                observeFragment("actual_native_drop", null, null);
                } catch (RuntimeException | AssertionError failure) { fragmentObservationFailed(failure); }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDropsEvent.class, fragmentObserver);
            fragmentPickupPre = event -> {
                if (event.getItemEntity() == fragmentDrop)
                    observeFragment("player_pickup_pre_" + event.canPickup().name(), event.getPlayer(), null);
            };
            fragmentPickupPost = event -> {
                if (event.getItemEntity() == fragmentDrop)
                    observeFragment("player_pickup_post", event.getPlayer(), event.getOriginalStack());
            };
            fragmentLeave = event -> {
                if (event.getEntity() == fragmentDrop) observeFragment("exact_drop_leave", null, null);
            };
            fragmentDamageCheck = event -> {
                if (event.getEntity() != fragmentDrop) return;
                try {
                    var source = event.getSource(); var details = new LinkedHashMap<String,Object>();
                    details.put("source_class", source.getClass().getName()); details.put("source_object", System.identityHashCode(source));
                    details.put("source_type", source.typeHolder().unwrapKey().map(key -> key.location().toString()).orElse("unregistered"));
                    details.put("direct_entity", source.getDirectEntity() == null ? "none" : source.getDirectEntity().getStringUUID());
                    details.put("owner_entity", source.getEntity() == null ? "none" : source.getEntity().getStringUUID());
                    details.put("original_invulnerable", event.getOriginalInvulnerability()); details.put("observed_invulnerable", event.isInvulnerable());
                    observeFragment("native_invulnerability_check_only", null, null, details);
                } catch (RuntimeException | AssertionError failure) { fragmentObservationFailed(failure); }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ItemEntityPickupEvent.Pre.class, fragmentPickupPre);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ItemEntityPickupEvent.Post.class, fragmentPickupPost);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityLeaveLevelEvent.class, fragmentLeave);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityInvulnerabilityCheckEvent.class, fragmentDamageCheck);
            pickupTickObserver = event -> {
                if (stage != 5 || event.getEntity() != raidBody) return;
                pickupNativeTicks++;
                if (raidBody.tickCount % 20 == 0) {
                    pickupNativeOpportunities++;
                    if (pickupNativeOpportunities == 1 || pickupNativeOpportunities % 5 == 0)
                        observeReturn("native_entity_post_tick");
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                    net.neoforged.neoforge.event.tick.EntityTickEvent.Post.class, pickupTickObserver);
        }
        @Override boolean afterDrops(long now) throws Exception {
            if (now-stageTick >= 2400) { observeReturn("original_tick_bound"); observeFragment("original_tick_bound", null, null); }
            helper.assertTrue(now-stageTick < 2400, "Original fragment pickup and return stay within the bounded native journey: " + status());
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
                if (fragmentLot == null) { returnWait("native_fragment_pickup"); return false; } // Production entity tick performs the positive pickup.
                helper.assertTrue(fragmentDrop.isRemoved() && fragmentDrop.getItem().isEmpty()
                                && fragmentLot.owner.equals(Owner.hunter(finder())) && ItemStack.matches(originalFragment, read(fragmentLot))
                                && PowerPolicyServer.authorityFragment(server, discovered.identity()).orElseThrow().custody() == AuthorityLedger.Custody.STORED
                                && PowerPolicyServer.authorityGrant(server, discovered.owner()).isEmpty()
                                && hunter.player.getInventory().countItem(ArtifactContent.AUTHORITY_FRAGMENT.get()) == 0,
                        "Only the NPC collects the original delayed drop into its sole native escrow; custody grants no Authority");
                pickupObserved = true;
                var portals = dungeon.getEntitiesOfClass(Portal12Entity.class, hunter.player.getBoundingBox().inflate(192),
                        portal -> portal.getPersistentData().getString("slr_dungeon_instance").equals(instance.id().toString()));
                if (portals.isEmpty()) { returnWait("native_return_portal"); return false; }
                helper.assertTrue(portals.size() == 1, "The original completed encounter creates one native return portal");
                if (!moveWithinOriginalParty(portals.getFirst().position())) { returnWait("native_party_navigation"); return false; }
                portalInteraction = portals.getFirst().mobInteract(hunter.player, InteractionHand.MAIN_HAND).toString();
                authorityPhase = 1; returnWait("native_return_transition"); return false;
            }
            if (hunter.player.serverLevel() != home || hunter.player.getPersistentData().hasUUID("hs_active_gate")) {
                returnWait("native_return_transition"); return false;
            }
            if (hunter.player.isChangingDimension()) SanctuaryRecoveryControls.acknowledgeTravel(helper, hunter.player);
            recoverNativeReturn();
            if (homeBody == null) {
                HunterPresenceManager.materializeNearPlayer(hunter.player, finderProfile);
                if (finderProfile.presenceEntityId != null && home.getEntity(finderProfile.presenceEntityId) instanceof HunterEntity body) homeBody = body;
                if (homeBody == null) { returnWait("native_home_presence"); return false; }
                helper.assertTrue(homeBody != raidBody && raidBody.isRemoved() && HunterPresenceManager.profileFor(civic.data, homeBody) == finderProfile,
                        "The same stable native Hunter returns in its actual canonical presence before attunement");
                homeBody.setInvulnerable(true); returnObserved = true;
            }
            var grant = PowerPolicyServer.authorityGrant(server, discovered.owner()).orElse(null);
            if (grant == null) { returnWait("native_home_attunement"); return false; } // Production entity tick consumes the original stored fragment at home.
            helper.assertTrue(grant.stage() == AuthorityLedger.Stage.NONE && !grant.partial().certified()
                            && grant.partial().fragment().equals(discovered.identity()) && grant.complete() == null
                            && fragmentLot.status == LotStatus.CLAIMED && fragmentLot.stack.isEmpty()
                            && PowerPolicyServer.authorityFragment(server, discovered.identity()).orElseThrow().custody() == AuthorityLedger.Custody.CONSUMED
                            && !PowerEvolution.canUse(homeBody, PowerCatalog.get().abilities().get("gravity_authority"))
                            && !com.huntersandgates.integration.NativeHunterAccess.isSystemPlayer(homeBody),
                    "Real attunement consumes one original but still requires later trials and grants neither a technique nor the System");
            int previousDrops = observedDrops.getDrops().size();
            NativeAegisDiscovery.beforeDeath(observedDeath); NativeAegisDiscovery.drops(observedDrops); NativeAegisDiscovery.drops(observedDrops);
            replayDenied = observedDrops.getDrops().size() == previousDrops
                    && !PowerPolicyServer.authoritySourceAvailable(server, instance.id())
                    && PowerPolicyServer.authorityGrant(server, discovered.owner()).filter(grant::equals).isPresent();
            helper.assertTrue(replayDenied, "Re-delivery of actual old native events cannot issue another fragment or certify a trial");
            var saved = server.overworld().getDataStorage().get(new SavedData.Factory<>(
                    () -> new PowerPolicySavedData(PowerPolicy.defaults(), false), PowerPolicySavedData::load, null), PowerPolicySavedData.NAME);
            helper.assertTrue(saved != null, "The existing world-power owner contains the actual Authority archive");
            var tag = saved.save(new CompoundTag(), server.registryAccess());
            var reloaded = PowerPolicySavedData.load(tag, server.registryAccess());
            archiveRoundTrip = reloaded.healthy() && tag.equals(reloaded.save(new CompoundTag(), server.registryAccess()));
            helper.assertTrue(archiveRoundTrip, "Normal production world-power loading retains exact original provenance and pending attunement");
            writeAuthorityEvidence(grant); return true;
        }
        private void returnWait(String reason) {
            if (reason.equals(lastReturnWait)) return;
            lastReturnWait = reason; observeReturn("wait_changed");
        }
        /** Observe current originals after their own entity tick; never call pickup, admission or completion to diagnose it. */
        private void observeReturn(String observation) {
            if (returnObservations++ >= 64) return;
            try {
                var row = new LinkedHashMap<String, Object>();
                row.put("observation", observation); row.put("wait", lastReturnWait); row.put("authority_phase", authorityPhase);
                row.put("elapsed_return_ticks", home.getGameTime()-stageTick); row.put("pickup_observed", pickupObserved);
                row.put("native_body_ticks_observed", pickupNativeTicks); row.put("native_pickup_opportunities", pickupNativeOpportunities);
                row.put("portal_interaction", portalInteraction); row.put("native_instance_completed", instance.completed());
                row.put("native_encounter_completed", encounter.completed()); row.put("native_encounter_tracked", encounter.trackedMobs().size());
                row.put("native_portal_deferred", instance.returnPortalDeferred()); row.put("native_portal_suppressed", instance.returnPortalSuppressed());
                row.put("native_exit", instance.exit().map(BlockPos::toShortString).orElse("none"));
                row.put("player_position", coordinates(hunter.player.position()));
                row.put("player_dimension", hunter.player.level().dimension().location().toString());
                row.put("player_changing_dimension", hunter.player.isChangingDimension());
                row.put("player_active_gate", hunter.player.getPersistentData().hasUUID("hs_active_gate"));
                row.put("player_in_native_room", instance.rooms().stream().anyMatch(room -> room.bounds().contains(hunter.player.blockPosition())));
                var portals = dungeon.getEntitiesOfClass(Portal12Entity.class, hunter.player.getBoundingBox().inflate(192),
                        portal -> portal.getPersistentData().getString("slr_dungeon_instance").equals(instance.id().toString()));
                row.put("native_return_portals_in_original_query", portals.size());
                row.put("native_return_portal_positions", portals.stream().limit(4).map(portal -> coordinates(portal.position())).toList());
                row.put("navigation_steps", navigationSteps); row.put("navigation_last_tick", lastNavigationTick);
                row.put("original_profile_current", civic.data.getHunterProfile(finder()) == finderProfile);
                row.put("original_profile_status", finderProfile.status.name()); row.put("original_profile_operation", finderProfile.operationalState.name());
                row.put("original_profile_injury", finderProfile.injuryDaysRemaining); row.put("original_profile_retirement_requested", finderProfile.retirementRequested);
                row.put("partial_policy_enabled", EvolutionPolicyServer.npcPartialAuthorityEnabled(server));
                if (raidBody != null) {
                    row.put("body_position", coordinates(raidBody.position())); row.put("body_tick_count", raidBody.tickCount);
                    row.put("body_no_ai", raidBody.isNoAi()); row.put("body_alive", raidBody.isAlive());
                    row.put("body_loaded_identity", dungeon.getEntity(raidBody.getUUID()) == raidBody);
                    row.put("body_entity_ticking", dungeon.isPositionEntityTicking(raidBody.blockPosition()));
                    row.put("body_in_native_room", instance.rooms().stream().anyMatch(room -> room.bounds().contains(raidBody.blockPosition())));
                    row.put("body_profile_exact", HunterPresenceManager.profileFor(civic.data, raidBody) == finderProfile);
                    row.put("body_live_target", raidBody.getTarget() != null && raidBody.getTarget().isAlive());
                    row.put("body_target", raidBody.getTarget() == null ? "none" : raidBody.getTarget().getStringUUID());
                    // Read the addon's existing witness without invoking npcParty(), which may retire it.
                    var witnessField = NativeAegisDiscovery.class.getDeclaredField("ADMISSIONS"); witnessField.setAccessible(true);
                    row.put("original_private_admission_present", ((Map<?, ?>) witnessField.get(null)).containsKey(raidBody));
                }
                if (fragmentDrop != null) {
                    row.put("fragment_drop", fragmentDrop.getStringUUID()); row.put("fragment_position", coordinates(fragmentDrop.position()));
                    row.put("fragment_tick_count", fragmentDrop.tickCount); row.put("fragment_removed", fragmentDrop.isRemoved());
                    row.put("fragment_empty", fragmentDrop.getItem().isEmpty()); row.put("fragment_pickup_delay", fragmentDrop.hasPickUpDelay());
                    row.put("fragment_loaded_identity", dungeon.getEntity(fragmentDrop.getUUID()) == fragmentDrop);
                    row.put("fragment_entity_ticking", dungeon.isPositionEntityTicking(fragmentDrop.blockPosition()));
                    if (raidBody != null && raidBody.level() == fragmentDrop.level()) {
                        row.put("fragment_body_distance_squared", raidBody.distanceToSqr(fragmentDrop));
                        if (raidBody.distanceToSqr(fragmentDrop) <= 256) row.put("fragment_body_line_of_sight", raidBody.hasLineOfSight(fragmentDrop));
                    }
                    var lot = commerce.lot(fragmentDrop.getUUID()); row.put("fragment_lot_present", lot != null);
                    if (lot != null) { row.put("fragment_lot_owner", lot.owner.toString()); row.put("fragment_lot_status", lot.status.name()); row.put("fragment_lot_empty", lot.stack.isEmpty()); }
                }
                if (discovered != null) row.put("original_fragment_custody", PowerPolicyServer.authorityFragment(server, discovered.identity())
                        .map(fragment -> fragment.custody().name()).orElse("absent"));
                LogUtils.getLogger().info("HG_AUTHORITY_ORIGINAL_RETURN_OBSERVATION {}", new GsonBuilder().create().toJson(row));
            } catch (ReflectiveOperationException observationFailure) {
                LogUtils.getLogger().warn("HG_AUTHORITY_ORIGINAL_RETURN_OBSERVATION_UNAVAILABLE", observationFailure);
            }
        }
        /** Disclosed player-only positioning. It grants no pickup and never moves the original drop or NPC. */
        private void separateControlledObserver() throws Exception {
            long now = home.getGameTime(); if (lastNavigationTick == now) return;
            separationConsidered = true;
            var player = hunter.player; var pickupBox = player.getBoundingBox().inflate(1, .5, 1);
            if (!pickupBox.intersects(fragmentDrop.getBoundingBox()) && player.distanceToSqr(fragmentDrop) >= 9) {
                observerSeparation = "already_outside_original_pickup_overlap"; observeFragment("observer_separated", null, null); return;
            }
            var originalBody = raidBody.position(); var originalBodyMotion = raidBody.getDeltaMovement();
            var originalDropPosition = fragmentDrop.position(); var originalDropMotion = fragmentDrop.getDeltaMovement();
            var originalStack = fragmentDrop.getItem().copy(); var from = player.position(); Vec3 selected = null;
            // At most eight horizontal points and four actual native collision-shape tops.
            // No load, ticket, terrain edit, hard-coded floor height or synthetic movement result.
            for (double[] offset : new double[][]{{3,0},{-3,0},{0,3},{0,-3},{2.5,2.5},{2.5,-2.5},{-2.5,2.5},{-2.5,-2.5}}) {
                double x = fragmentDrop.getX() + offset[0], z = fragmentDrop.getZ() + offset[1];
                int bx = (int)Math.floor(x), bz = (int)Math.floor(z);
                var chunk = new net.minecraft.world.level.ChunkPos(bx >> 4, bz >> 4);
                if (dungeon.getChunkSource().getChunkNow(chunk.x, chunk.z) == null || !dungeon.areEntitiesLoaded(chunk.toLong())) continue;
                for (int by = (int)Math.floor(from.y) - 2; by <= (int)Math.floor(from.y) + 1; by++) {
                    var floor = new BlockPos(bx, by, bz); var shape = dungeon.getBlockState(floor).getCollisionShape(dungeon, floor);
                    if (shape.isEmpty()) continue;
                    var point = new Vec3(x, by + shape.max(net.minecraft.core.Direction.Axis.Y), z);
                    var box = player.getBoundingBox().move(point.subtract(from));
                    if (point.distanceToSqr(from) > 16 || point.distanceToSqr(fragmentDrop.position()) < 9
                            || !dungeon.isPositionEntityTicking(BlockPos.containing(point))
                            || !lair.bounds().contains(BlockPos.containing(box.minX, box.minY, box.minZ))
                            || !lair.bounds().contains(BlockPos.containing(box.maxX - 1e-6, box.maxY - 1e-6, box.maxZ - 1e-6))
                            || !dungeon.noCollision(player, box)
                            || box.inflate(1, .5, 1).intersects(fragmentDrop.getBoundingBox())) continue;
                    var supporting = originalTerrainSupport(box);
                    if (supporting == null) continue;
                    if (selected == null || point.distanceToSqr(from) < selected.distanceToSqr(from)) {
                        selected = point; observerSupportingBlock = supporting;
                    }
                }
            }
            if (selected == null) {
                observerSeparation = "no_safe_loaded_supported_position_observation_only";
                observeFragment("observer_separation_unavailable", null, null); return;
            }
            // The existing fixture input performs the actual connection teleport and emitted-packet acknowledgement.
            super.move(selected);
            lastNavigationTick = now; navigationSteps++; largestNavigationStep = Math.max(largestNavigationStep, from.distanceTo(selected));
            helper.assertTrue(player.position().distanceToSqr(selected) < 1e-10
                            && server.getPlayerList().getPlayer(player.getUUID()) == player && player.connection.isAcceptingMessages()
                            && !player.getBoundingBox().inflate(1, .5, 1).intersects(fragmentDrop.getBoundingBox())
                            && originalTerrainSupport(player.getBoundingBox()) != null
                            && raidBody.position().equals(originalBody) && raidBody.getDeltaMovement().equals(originalBodyMotion)
                            && fragmentDrop.position().equals(originalDropPosition) && fragmentDrop.getDeltaMovement().equals(originalDropMotion)
                            && dungeon.getEntity(fragmentDrop.getUUID()) == fragmentDrop && ItemStack.matches(originalStack, fragmentDrop.getItem())
                            && admittedParty.equals(NativeAegisDiscovery.npcParty(raidBody, instance.id())),
                    "A bounded original player input separates the observer while preserving the exact native NPC, drop and party");
            observerSeparation = "actual_player_packet_move_within_four_metres";
            observeFragment("observer_separated", null, null);
        }

        private BlockPos originalTerrainSupport(net.minecraft.world.phys.AABB box) {
            // The same thin foot slab used by native Entity.checkSupportingBlock;
            // an entity obstruction is never interpreted as supporting terrain.
            var probe = new net.minecraft.world.phys.AABB(box.minX, box.minY - 1.0e-6, box.minZ, box.maxX, box.minY, box.maxZ);
            var found = dungeon.findSupportingBlock(hunter.player, probe);
            if (found.isEmpty()) return null;
            var block = found.orElseThrow();
            var shape = dungeon.getBlockState(block).getCollisionShape(dungeon, block,
                    net.minecraft.world.phys.shapes.CollisionContext.of(hunter.player)).move(block.getX(), block.getY(), block.getZ());
            return net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(shape, net.minecraft.world.phys.shapes.Shapes.create(probe),
                    net.minecraft.world.phys.shapes.BooleanOp.AND) ? block : null;
        }

        private void fragmentObservationFailed(Throwable failure) {
            if (fragmentObservationFailure == null) fragmentObservationFailure = failure;
        }
        /** Read-only exact object observations. Post reports its actual player and inventory, never a guessed receiver. */
        private void observeFragment(String kind, Player eventPlayer, ItemStack originalPickup) {
            observeFragment(kind, eventPlayer, originalPickup, Map.of());
        }
        private void observeFragment(String kind, Player eventPlayer, ItemStack originalPickup, Map<String,Object> details) {
            if (fragmentDrop == null || fragmentObservationFailure != null) return;
            try {
                int count = fragmentObservationCounts.merge(kind, 1, Integer::sum);
                if (count > (kind.startsWith("player_pickup_pre_") ? 12 : 3) || fragmentObservations.size() >= 32) {
                    fragmentObservationTruncated = true; return;
                }
                var row = new LinkedHashMap<String,Object>(); row.put("observation", kind);
                if (!details.isEmpty()) row.put("native_check", details);
                row.put("native_tick", dungeon.getGameTime()); row.put("player_ticks", hunter.player.tickCount);
                row.put("stage", stage); row.put("authority_phase", authorityPhase); row.put("observer_separation", observerSeparation);
                if (observerSupportingBlock != null) row.put("observer_native_supporting_block", List.of(observerSupportingBlock.getX(),
                        observerSupportingBlock.getY(), observerSupportingBlock.getZ()));
                row.put("drop", fragmentDrop.getStringUUID()); row.put("drop_object", System.identityHashCode(fragmentDrop));
                row.put("drop_ticks", fragmentDrop.tickCount); row.put("removed", fragmentDrop.isRemoved());
                row.put("removal_reason", String.valueOf(fragmentDrop.getRemovalReason()));
                row.put("live_registry_exact", dungeon.getEntity(fragmentDrop.getUUID()) == fragmentDrop);
                row.put("live_registry_present", dungeon.getEntity(fragmentDrop.getUUID()) != null);
                row.put("pickup_delay", fragmentDrop.hasPickUpDelay()); row.put("drop_empty", fragmentDrop.getItem().isEmpty());
                row.put("drop_position", coordinates(fragmentDrop.position())); row.put("drop_motion", coordinates(fragmentDrop.getDeltaMovement()));
                row.put("drop_native_nbt", boundedNative(fragmentDrop.saveWithoutId(new CompoundTag()).toString(), 8192));
                row.put("player_position", coordinates(hunter.player.position()));
                row.put("player_pickup_overlap", hunter.player.getBoundingBox().inflate(1, .5, 1).intersects(fragmentDrop.getBoundingBox()));
                row.put("selected_player_fragment_count", hunter.player.getInventory().countItem(ArtifactContent.AUTHORITY_FRAGMENT.get()));
                row.put("selected_player_fragment_slots", fragmentSlots(hunter.player));
                row.put("event_player", eventPlayer == null ? "none" : eventPlayer.getStringUUID());
                row.put("event_player_is_selected", eventPlayer == hunter.player);
                if (eventPlayer != null && eventPlayer != hunter.player) row.put("event_player_fragment_slots", fragmentSlots(eventPlayer));
                if (originalPickup != null) row.put("actual_pickup_original_stack", boundedNative(originalPickup.save(server.registryAccess()).toString(), 4096));
                row.put("current_custody", discovered == null ? "unobserved" : PowerPolicyServer.authorityFragment(server, discovered.identity())
                        .map(value -> value.custody().name()).orElse("absent"));
                row.put("npc_lot_present", commerce.lot(fragmentDrop.getUUID()) != null);
                var stack = Thread.currentThread().getStackTrace();
                row.put("callback_stack", java.util.Arrays.stream(stack).skip(2).limit(48).map(StackTraceElement::toString).toList());
                row.put("callback_stack_truncated", stack.length > 50);
                String encoded = new GsonBuilder().create().toJson(row);
                if (fragmentObservationBytes + encoded.length() > 240_000) { fragmentObservationTruncated = true; return; }
                fragmentObservationBytes += encoded.length(); fragmentObservations.add(row);
                LogUtils.getLogger().info("HG_AUTHORITY_EXACT_FRAGMENT_OBSERVATION {}", encoded);
                saveFragmentObservations();
            } catch (java.io.IOException | RuntimeException | AssertionError failure) { fragmentObservationFailed(failure); }
        }
        private List<Map<String,Object>> fragmentSlots(Player player) {
            var rows = new ArrayList<Map<String,Object>>(); var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize() && rows.size() < 2; slot++) {
                var stack = inventory.getItem(slot); if (!stack.is(ArtifactContent.AUTHORITY_FRAGMENT.get())) continue;
                var row = new LinkedHashMap<String,Object>(); row.put("slot", slot); row.put("count", stack.getCount());
                row.put("native_stack", boundedNative(stack.save(server.registryAccess()).toString(), 4096)); rows.add(row);
            }
            return rows;
        }
        private static Map<String,Object> boundedNative(String original, int limit) {
            return Map.of("characters", original.length(), "truncated", original.length() > limit,
                    "native", original.substring(0, Math.min(limit, original.length())));
        }
        private void saveFragmentObservations() throws java.io.IOException {
            var row = new LinkedHashMap<String,Object>(); row.put("schema", 1); row.put("scope", "exact_native_authority_drop_diagnostics");
            row.put("receiver_inferred", false); row.put("observer_separation", observerSeparation);
            row.put("counts", fragmentObservationCounts); row.put("truncated", fragmentObservationTruncated);
            row.put("first_failure", fragmentObservationFailure == null ? "none" : fragmentObservationFailure.toString());
            row.put("observations", fragmentObservations);
            Files.writeString(Path.of("npc-authority-drop-observations.json"), new GsonBuilder().setPrettyPrinting().create().toJson(row) + "\n");
        }
        @Override String status() {
            return super.status()+" authorityPhase="+authorityPhase+" authorityWait="+lastReturnWait
                    +" authorityPickupObserved="+pickupObserved+" authorityNativeTicks="+pickupNativeTicks
                    +" authorityPickupOpportunities="+pickupNativeOpportunities+" authorityPortalInteraction="+portalInteraction;
        }
        private void writeAuthorityEvidence(AuthorityLedger.Grant grant) throws Exception {
            var row = new LinkedHashMap<String, Object>();
            row.put("schema", 1); row.put("test", TEST); row.put("scope", "native_npc_authority_fragment_acquisition"); row.put("status", "pass");
            row.put("fresh_world_run", runId.toString()); row.put("world_directory", runDirectory());
            row.put("controlled_mastery_prerequisite", true); row.put("controlled_native_survival_and_navigation", true);
            row.put("synthetic_fragment_receipt", false); row.put("live_discovery", true); row.put("native_admission", true);
            row.put("native_generation", true); row.put("original_gate_unloaded", originalGateUnloaded);
            row.put("native_god_protection_unchanged", ordinaryMeleeRefused); row.put("native_melee_hits", nativeHits);
            row.put("altar_approach_policy", "original_27_then_bounded_147_native_in_room_candidates");
            row.put("extended_in_room_altar_approaches", extendedAltarApproaches);
            row.put("first_extended_in_room_altar_approach", firstExtendedAltarApproach);
            row.put("native_attacks", attacks); row.put("native_damage", damage); row.put("real_deaths", realDeaths); row.put("real_drops", realDrops);
            row.put("gate", gate.getStringUUID()); row.put("instance", instance.id().toString()); row.put("encounter", encounter.key());
            row.put("marker", marker.id()); row.put("native_hunter", finder().toString()); row.put("original_body", raidBody.getStringUUID());
            row.put("fragment", discovered.identity().toString()); row.put("original_fragment_drop", discovered.originalDrop().toString());
            row.put("family", "gravity"); row.put("original_npc_pickup", pickupObserved); row.put("native_return", returnObserved);
            row.put("copied_drop_denied", copiedFragmentDenied); row.put("missing_roster_denied", missingFragmentRosterDenied);
            row.put("replay_denied", replayDenied); row.put("save_load_round_trip", archiveRoundTrip);
            row.put("original_fragment_consumed", true); row.put("attuned_at", grant.partial().attunedAt());
            row.put("earned_authority", "NONE"); row.put("post_attunement_trials_pending", true);
            Files.writeString(EVIDENCE, new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n");
        }
        private void setPartial(boolean enabled) {
            var view = EvolutionPolicyServer.snapshot(server);
            EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4), view.policy().revision(),
                    EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, enabled);
        }
        @Override public void close() {
            if (authorityClosed) return; authorityClosed = true;
            observeFragment("before_original_cleanup", null, null);
            if (fragmentDrop != null) try { saveFragmentObservations(); }
            catch (java.io.IOException failure) { fragmentObservationFailed(failure); }
            if (fragmentObserver != null) NeoForge.EVENT_BUS.unregister(fragmentObserver);
            if (pickupTickObserver != null) NeoForge.EVENT_BUS.unregister(pickupTickObserver);
            if (fragmentPickupPre != null) NeoForge.EVENT_BUS.unregister(fragmentPickupPre);
            if (fragmentPickupPost != null) NeoForge.EVENT_BUS.unregister(fragmentPickupPost);
            if (fragmentLeave != null) NeoForge.EVENT_BUS.unregister(fragmentLeave);
            if (fragmentDamageCheck != null) NeoForge.EVENT_BUS.unregister(fragmentDamageCheck);
            try { super.close(); } finally { setPartial(previousPartial); }
            if (fragmentObservationFailure != null)
                throw new IllegalStateException("Exact native fragment observation failed", fragmentObservationFailure);
        }
    }
    private NativeNpcAuthorityAcquisitionGameTests() {}
}
