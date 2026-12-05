package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.equipment.ExceptionalCrystalLedger;
import com.huntersandgates.equipment.ExceptionalTreasureLedger;
import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.NativeExpansionDepositContext;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.NpcAuthorityTrials;
import com.huntersandgates.progression.PowerMasteryCatalog;
import com.huntersandgates.progression.PowerPortfolio;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeNpcAuthorityBridge;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import fr.saruki.slrdungeons.api.DungeonRank;
import fr.saruki.slrdungeons.config.SlrGameRules;
import fr.saruki.slrdungeons.dungeon.DivineAltars;
import fr.saruki.slrdungeons.dungeon.access.GateAccessHandler;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import fr.saruki.slrdungeons.progress.GodDominion;
import fr.saruki.slrdungeons.progress.MonarchIdentity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.entity.HunterEntity;

/**
 * First producer gate for the proposed family route. Earlier Complete Authority
 * and helper survival are disclosed fixture prerequisites. Generation, entry,
 * altar strikes, paid beams, actual native damage/death and drops remain real.
 * This case issues no God qualification or Ascension certificate.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDivineReachabilityGameTests {
    public static final String PROPERTY = "huntersgates.divineReachability";
    private static final String TEMPLATE = "huntersgates.divineReachabilityTemplate";
    private static final String BATCH = "huntersgates_divine_native_reachability";
    private static final String FAMILY = "divine_energy", BEAM = "divine_energy_1";

    @GameTestGenerator public static Collection<TestFunction> originalGodWindows() {
        if (!Boolean.getBoolean(PROPERTY)) return List.of();
        String template = System.getProperty(TEMPLATE, "");
        if (!Set.of("absolute", "vigil").contains(template)) throw new IllegalStateException("Explicit divine reachability template required");
        return List.of(new TestFunction(BATCH, "huntersgates:divine_native_reachability_" + template,
                "huntersgates:empty", 16_000, 0, true, helper -> run(helper, template)));
    }
    @BeforeBatch(batch=BATCH) public static void prepareCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch=BATCH) public static void restoreCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }
    private static void run(GameTestHelper helper, String template) {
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
                helper.assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(300),
                        "Actual God window reachability stays bounded: " + (current[0] == null ? "capital" : current[0].status()));
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper, template); current[0].prepare();
                } else if (current[0].tick()) { close.run(); helper.succeed(); }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native Divine Energy reachability failed", failure);
            }
        });
    }

    static class Fixture extends NativeSocietyNpcAegisAcquisitionGameTests.Fixture {
        final String template;
        final boolean priorPartial, priorComplete;
        final Map<UUID, NativeCastCommits.Receipt> paid = new LinkedHashMap<>();
        final Map<PowerConstructEntity, PowerEngine.StepLease> beams = new IdentityHashMap<>();
        final Map<UUID, Double> positiveBeams = new LinkedHashMap<>();
        final List<Map<String, Object>> damageFacts = new ArrayList<>();
        Consumer<EntityJoinLevelEvent> beamSpawn;
        Consumer<LivingDamageEvent.Post> beamDamage;
        UUID closedBeam;
        long closedBeamTick = -1;
        boolean closedBeamDenied;
        int requestedBeams;
        long realNativeDecisionReady;
        final List<Long> nativeKeepAliveReplies = new ArrayList<>();
        int extendedAltarApproaches;
        Map<String, Object> firstExtendedAltarApproach = Map.of();

        Fixture(GameTestHelper helper, String template) {
            super(helper); this.template = template;
            priorPartial = EvolutionPolicyServer.npcPartialAuthorityEnabled(server);
            priorComplete = EvolutionPolicyServer.npcCompleteAuthorityEnabled(server);
        }
        @Override boolean tick() throws Exception {
            // A registered real listener also expects the client's ordinary keepalive reply.
            // Answer only challenges actually sent through this fixture's native transport;
            // do not edit its timers, pending state, connection state, or timeout policy.
            for (var packet : hunter.drainOutboundPackets()) {
                if (!(packet instanceof net.minecraft.network.protocol.common.ClientboundKeepAlivePacket challenge)) continue;
                var listener = hunter.player.connection;
                var owner = net.minecraft.server.network.ServerCommonPacketListenerImpl.class;
                var pending = owner.getDeclaredField("keepAlivePending"); pending.setAccessible(true);
                var expected = owner.getDeclaredField("keepAliveChallenge"); expected.setAccessible(true);
                helper.assertTrue(listener.getConnection() == connection && connection.getPacketListener() == listener
                                && pending.getBoolean(listener) && expected.getLong(listener) == challenge.getId()
                                && nativeKeepAliveReplies.size() < maximumKeepaliveReplies() && !nativeKeepAliveReplies.contains(challenge.getId()),
                        "Only this original listener's actual pending keepalive challenge receives one bounded client reply");
                listener.handleKeepAlive(new net.minecraft.network.protocol.common.ServerboundKeepAlivePacket(challenge.getId()));
                helper.assertTrue(!pending.getBoolean(listener) && connection.isConnected(),
                        "The unchanged native listener accepts its exact real keepalive response");
                nativeKeepAliveReplies.add(challenge.getId());
                com.mojang.logging.LogUtils.getLogger().info("HG_DIVINE_NATIVE_KEEPALIVE template={} challenge={} accepted=true replies={}",
                        template, challenge.getId(), nativeKeepAliveReplies.size());
            }
            if (entryCombat != null) {
                entryCombat.healthy();
                if (stage == 3) {
                    helper.assertTrue(home.getGameTime() - stageTick < 400,
                            "Original hall sources must finish within the unchanged boss-activation deadline: " + status());
                    if (!entryCombat.drained()) return false;
                }
            }
            return super.tick();
        }
        boolean ordinaryEntryCombat() { return false; }
        boolean vigil() { return template.equals("vigil"); }
        int maximumKeepaliveReplies() { return 32; }
        @Override String runProperty() { return PROPERTY; }
        @Override String runDirectory() { return "gametest-divine-reachability-" + template; }
        @Override Path evidenceFile() { return Path.of("divine-reachability-evidence.json"); }
        @Override ResourceLocation dungeonId() { return vigil() ? ResourceLocation.parse("slrdungeons:the_rulers_vigil") : super.dungeonId(); }
        @Override ResourceLocation lairId() { return vigil() ? ResourceLocation.parse("slrdungeons:the_rulers_vigil_lair") : super.lairId(); }
        @Override ResourceLocation bossType() { return vigil() ? ResourceLocation.parse("slrdungeons:ashkariel_last_of_the_rulers") : super.bossType(); }
        @Override void verifyGateBinding() {
            if (!vigil()) { super.verifyGateBinding(); return; }
            helper.assertTrue(DatapackDungeonGateHandler.binding(gate).filter(dungeonId()::equals).isPresent()
                            && GateAccessHandler.gateRank(gate).filter(rank -> rank == DungeonRank.GOD).isPresent()
                            && NativeExpansionDepositContext.identify(gate).isEmpty(),
                    "The real Vigil has native God admission without entering the upper-ore/Aegis pilot allowlist");
        }
        @Override void verifyInstanceDeposits(UUID id) {
            if (!vigil()) { super.verifyInstanceDeposits(id); return; }
            helper.assertTrue(GateDepositLedger.get(server).healthy() && GateDepositLedger.get(server).size() == 0,
                    "This unlisted original native God dungeon receives no additional upper-ore issuance");
        }
        void flag(EvolutionPolicy.Feature feature, boolean value) {
            var current = EvolutionPolicyServer.snapshot(server);
            EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4), current.policy().revision(), feature, value);
        }
        @Override void beforeEntry() {
            super.beforeEntry();
            flag(EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, true);
            flag(EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY, true);
            long earlier = Math.max(0, home.getGameTime() - 8);
            var completed = new HashSet<String>();
            PowerMasteryCatalog.challenges(FAMILY).forEach(c -> completed.add(c.id()));
            for (var stage : List.of(AuthorityLedger.Stage.PARTIAL, AuthorityLedger.Stage.COMPLETE))
                NpcAuthorityTrials.challenges(FAMILY, stage).forEach(c -> completed.add(c.id()));
            for (var profile : profiles) {
                NativeSocietyGrowthBridge.enroll(profile);
                var owner = new AuthorityLedger.Key(PowerHolder.nativeHunter(profile.hunterId), FAMILY);
                helper.assertTrue(PowerPolicyServer.tryAcquireAdditional(server, owner.holder(), FAMILY).isEmpty(),
                        "Controlled earlier Divine Energy follows actual shared family eligibility");
                var portfolio = PowerPortfolio.EMPTY.acquire(FAMILY).progress(FAMILY,
                        new FamilyProgress(PowerMastery.TRANSCENDENT, completed, Map.of(), Set.of(), earlier + 5));
                ((NativeGrowthCarrier) (Object) profile).hg$setPowers(new NativePowerState(profile.hunterId, FAMILY,
                        0, Map.of(), PowerMastery.TRANSCENDENT, portfolio));
                controlledEarlierAuthority(owner, earlier);
            }
            civic.data.setDirty();
        }
        /** Disclosed prior prerequisite only; the proposed new terminal receipt is never synthesized. */
        void controlledEarlierAuthority(AuthorityLedger.Key owner, long earlier) {
            for (int part = 0; part < 2; part++) {
                long tick = earlier + part * 3;
                var source = new AuthorityLedger.Source(UUID.randomUUID(), "fixture:prior_authority", "fixture:prior_fragment", tick);
                var ground = PowerPolicyServer.discoverAuthorityFragment(server, owner, source, UUID.randomUUID()).orElseThrow();
                var stored = PowerPolicyServer.storeAuthorityFragment(server, ground).orElseThrow();
                var pending = PowerPolicyServer.attuneAuthorityFragment(server, stored, tick + 1).orElseThrow();
                PowerPolicyServer.certifyNpcAuthority(server, pending,
                        part == 0 ? AuthorityLedger.Stage.PARTIAL : AuthorityLedger.Stage.COMPLETE, tick + 2).orElseThrow();
            }
        }
        @Override boolean readyForBoss() {
            var rows = hunter.player.getPersistentData().getList("hs_active_gate_npcs", Tag.TAG_COMPOUND);
            if (rows.size() < 8) return false;
            if (raidBody != null) return true;
            for (int index = 0; index < rows.size(); index++) {
                var row = rows.getCompound(index);
                if (!row.hasUUID("id") || !row.hasUUID("profile")
                        || !(dungeon.getEntity(row.getUUID("id")) instanceof HunterEntity body)) return false;
                helper.assertTrue(nativeHelpers.contains(body), "Only actual native spawnRaidHelpers bodies enter this reachability proof");
                var profile = civic.data.getHunterProfile(row.getUUID("profile"));
                if (raidBody == null && profiles.contains(profile)) { raidBody = body; finderProfile = profile; }
                force(body.chunkPosition().x, body.chunkPosition().z); originalEntryChunks.add(body.chunkPosition().toLong());
                body.setInvulnerable(true); // Inherited disclosed survival control, not boss mutation.
            }
            helper.assertTrue(raidBody != null && originalEntryChunks.size() <= 4,
                    "One exact original native helper is selected and retained within the existing entry ticket bound");
            for (var body : nativeHelpers) if (body != raidBody) body.setNoAi(true);
            var active = hunter.player.getPersistentData();
            // This read-only fixture tuple drives bounded navigation only. It is
            // never submitted as an Aegis witness or a progression capability.
            admittedParty = new NativeAegisDiscovery.NpcParty(finderProfile.hunterId, hunter.player.getUUID(), gate.getUUID(),
                    active.getUUID("hs_active_gate_party_id"), instance.id(), raidBody.getUUID());
            helper.assertTrue(!instance.participants().contains(finderProfile.hunterId)
                            && NativeNpcAuthorityBridge.activeStage(raidBody, FAMILY) == AuthorityLedger.Stage.COMPLETE
                            && !finderProfile.save().contains("huntersgates_divine_evolution")
                            && !MonarchIdentity.complete(hunter.player),
                    "Earlier Complete Authority and the actual player roster give no new God certificate or complete Monarch identity");
            if (!ordinaryEntryCombat()) {
                realNativeDecisionReady = raidBody.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY);
                isolateDecisions();
            }
            return true;
        }
        NativeDivineTransitNavigation nativeTransit;
        NativeDivineEntryCombat entryCombat;
        private void beginBossMeasurement() {
            if (!ordinaryEntryCombat()) return;
            helper.assertTrue(entryCombat != null, "Ordinary hall combat was observed prospectively before native entry");
            entryCombat.hold();
            // Capture the current original readiness after real navigation/combat; never restore its entry-time value.
            realNativeDecisionReady = raidBody.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY);
            isolateDecisions();
        }
        Map<String, Object> nativeEntryCombatEvidence() {
            helper.assertTrue(entryCombat != null, "This opted-in route retains its original hall observations");
            return entryCombat.evidence();
        }
        @Override Set<Long> additionalNavigationTickets() {
            return nativeTransit == null ? Set.of() : nativeTransit.retainedTickets();
        }
        @Override boolean moveToEncounter(Vec3 position) throws Exception {
            if (nativeTransit == null) nativeTransit = new NativeDivineTransitNavigation(this);
            if (nativeTransit.advanceSettlement()) return false;
            if (nativeTransit.observeCorridorTick()) return false;
            if (nativeTransit.reached(position)) { nativeTransit.complete(); beginBossMeasurement(); return true; }
            var step = nativeTransit.next(position); if (nativeTransit.advanceSettlement() || step == null) return false;
            var before = hunter.player.position();
            super.moveWithinOriginalParty(step);
            nativeTransit.moved(before, hunter.player.position());
            return false;
        }
        @Override boolean moveWithinOriginalParty(Vec3 position) throws Exception {
            if (nativeTransit != null) helper.assertTrue(nativeTransit.segment(hunter.player.position(), position),
                    "Controlled combat travel cannot cut through space outside original rooms/connections");
            return super.moveWithinOriginalParty(position);
        }
        Map<String, Object> nativeTransitEvidence() {
            helper.assertTrue(nativeTransit != null, "Actual generated entry navigation must have been observed");
            return nativeTransit.evidence();
        }
        void isolateDecisions() { raidBody.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, Long.MAX_VALUE); }
        @Override void observe() {
            super.observe();
            if (ordinaryEntryCombat()) entryCombat = new NativeDivineEntryCombat(this);
            beamSpawn = event -> {
                if (entryCombat != null && !entryCombat.measurementReady()) return;
                if (event.getLevel() != dungeon || !(event.getEntity() instanceof PowerConstructEntity beam) || !beam.beam()) return;
                var lease = lease(beam);
                if (lease == null || !BEAM.equals(lease.abilityId())) return;
                helper.assertTrue(beams.size() < 32, "Paid native beam observations are bounded");
                beams.put(beam, lease);
            };
            beamDamage = event -> {
                if (entryCombat != null && !entryCombat.measurementReady()) return;
                if (event.getEntity() != boss || event.getSource().getEntity() != raidBody || event.getNewDamage() <= 0
                        || !event.getSource().is(ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse("sololeveling:mage")))) return;
                boolean actualBeam = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                        frame.getClassName().equals(PowerConstructEntity.class.getName()) && frame.getMethodName().equals("tick")));
                if (!actualBeam) return;
                var live = beams.entrySet().stream().filter(e -> !e.getKey().isRemoved() && e.getKey().level() == dungeon
                        && e.getValue().valid(raidBody) && paid.containsKey(e.getValue().nativeCastIdentity())).toList();
                helper.assertTrue(live.size() == 1, "The actual beam damage has one exact live paid native lease");
                UUID identity = live.getFirst().getValue().nativeCastIdentity();
                helper.assertTrue(DivineAltars.isOpen(boss) && !GodDominion.refuses((DungeonMobEntity) boss, event.getSource()),
                        "The original native altar window authorizes actual positive paid beam damage");
                positiveBeams.merge(identity, (double) event.getNewDamage(), Double::sum);
                helper.assertTrue(damageFacts.size() < 64, "Native positive damage evidence is bounded");
                damageFacts.add(Map.of("cast", identity.toString(), "beam", live.getFirst().getKey().getStringUUID(),
                        "target", boss.getStringUUID(), "tick", home.getGameTime(), "damage", event.getNewDamage(),
                        "health_after", boss.getHealth(), "window_ticks", DivineAltars.windowTicksLeft(boss)));
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, beamSpawn);
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, beamDamage);
        }
        static PowerEngine.StepLease lease(PowerConstructEntity beam) {
            try { var field = PowerConstructEntity.class.getDeclaredField("lease"); field.setAccessible(true); return (PowerEngine.StepLease) field.get(beam); }
            catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot read exact native beam lease", failure); }
        }
        DamageSource nativeMagic() {
            var key = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse("sololeveling:mage"));
            return new DamageSource(dungeon.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key), raidBody);
        }
        UUID requestPaidBeam(long now) {
            var original = NativePowerStorage.state(raidBody).orElseThrow();
            if (!original.ready(BEAM, now) || now < realNativeDecisionReady) return null;
            long casts = finderProfile.combatSkillsUsed; int fatigue = raidBody.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
            UUID[] committed = {null};
            var watch = NativeCastCommits.observe(raidBody, 200, receipt -> {
                if (!receipt.abilityId().equals(BEAM)) return;
                helper.assertTrue(committed[0] == null && receipt.paidAmount() > 0
                                && receipt.paymentKind() == NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                                && receipt.actorId().equals(raidBody.getUUID()) && receipt.holder().equals(PowerHolder.nativeHunter(finderProfile.hunterId))
                                && !receipt.borrowed() && !paid.containsKey(receipt.eventId()),
                        "One real native cast commits its exact original owner, price and invocation once");
                committed[0] = receipt.eventId(); paid.put(receipt.eventId(), receipt);
            }).orElseThrow();
            raidBody.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, realNativeDecisionReady);
            try {
                raidBody.setTarget(boss);
                helper.assertTrue(PowerEngine.castNpc(raidBody, PowerCatalog.get().abilities().get(BEAM)),
                        "The original paid Divine Energy beam is legitimately available: " + status());
                helper.assertTrue(committed[0] != null && finderProfile.combatSkillsUsed == casts + 1
                                && raidBody.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE) > fatigue,
                        "The real native beam debits fatigue and advances the original use counter once");
                requestedBeams++;
                realNativeDecisionReady = raidBody.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY);
                return committed[0];
            } finally { watch.close(); isolateDecisions(); }
        }
        boolean beamApproach() throws Exception {
            for (var offset : List.of(new Vec3(8, 0, 0), new Vec3(-8, 0, 0), new Vec3(0, 0, 8), new Vec3(0, 0, -8))) {
                var point = boss.position().add(offset);
                if (!lair.bounds().contains(BlockPos.containing(point))
                        || !dungeon.noCollision(raidBody, raidBody.getBoundingBox().move(point.subtract(raidBody.position())))) continue;
                var sight = dungeon.clip(new net.minecraft.world.level.ClipContext(point.add(0, raidBody.getEyeHeight(), 0), boss.getEyePosition(),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, raidBody));
                if (sight.getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
                if (!moveWithinOriginalParty(point)) return false;
                raidBody.setTarget(boss); raidBody.getLookControl().setLookAt(boss, 360, 360);
                return true;
            }
            return false;
        }
        @Override Vec3 altarApproach(Entity altar, int altarIndex) {
            var ordinary = super.altarApproach(altar, altarIndex);
            if (ordinary != null || vigil()) return ordinary;
            // Original altars are restored around the moving boss, without a
            // room-edge clamp. Keep both fixture bodies inside the same actual
            // boss room, but sample beyond the old +/-1.2-block offsets.
            // Vanilla interaction reach uses eye-to-hitbox distance, not the
            // Interaction entity's zero-height eye/feet point. The real native
            // canInteractWithEntity and LOS are still asserted before attack.
            var candidates = new ArrayList<Vec3>();
            double range = hunter.player.entityInteractionRange();
            int checked = 0;
            for (double height : new double[]{0, .75, 1.5}) for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                checked++;
                var point = altar.position().add(x, height, z);
                var block = BlockPos.containing(point);
                if (!lair.bounds().contains(block) || !dungeon.isPositionEntityTicking(block)) continue;
                var box = hunter.player.getBoundingBox().move(point.subtract(hunter.player.position()));
                if (box.minX < lair.bounds().min().getX() || box.maxX > lair.bounds().max().getX() + 1
                        || box.minY < lair.bounds().min().getY() || box.maxY > lair.bounds().max().getY() + 1
                        || box.minZ < lair.bounds().min().getZ() || box.maxZ > lair.bounds().max().getZ() + 1) continue;
                var eyes = point.add(0, hunter.player.getEyeHeight(), 0);
                if (altar.getBoundingBox().distanceToSqr(eyes) >= range * range || !dungeon.noCollision(hunter.player, box)) continue;
                var sight = dungeon.clip(new net.minecraft.world.level.ClipContext(eyes, altar.getEyePosition(),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, hunter.player));
                if (sight.getType() == net.minecraft.world.phys.HitResult.Type.MISS) candidates.add(point);
            }
            helper.assertTrue(checked == 147, "The original in-room altar approach search has a fixed finite bound");
            var point = candidates.stream().min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(hunter.player.position()))).orElse(null);
            if (point == null) return null;
            extendedAltarApproaches++;
            if (waitingForAltarGeometry) {
                waitingForAltarGeometry = false; altarGeometryRecoveries++;
                if (firstAltarGeometryRecovery < 0) firstAltarGeometryRecovery = home.getGameTime() - startedTick;
            }
            if (firstExtendedAltarApproach.isEmpty()) {
                var facts = new LinkedHashMap<String, Object>();
                facts.put("altar", altar.getStringUUID()); facts.put("altar_index", altarIndex);
                facts.put("altar_position", coordinates(altar.position())); facts.put("player_approach", coordinates(point));
                facts.put("native_interaction_range", range);
                facts.put("eye_to_hitbox_distance_squared", altar.getBoundingBox().distanceToSqr(point.add(0, hunter.player.getEyeHeight(), 0)));
                facts.put("inside_original_boss_room", true); facts.put("body_collision_free", true); facts.put("native_eye_ray_clear", true);
                facts.put("checked_candidates", checked); facts.put("clear_candidates", candidates.size());
                facts.put("elapsed_ticks", home.getGameTime() - startedTick);
                firstExtendedAltarApproach = Map.copyOf(facts);
                LogUtils.getLogger().info("HG_DIVINE_IN_ROOM_ALTAR_APPROACH {}", new GsonBuilder().create().toJson(facts));
            }
            return point;
        }
        @Override void fight(long now) throws Exception {
            helper.assertTrue(now - stageTick < 10_000 && attacks < 400 && requestedBeams < 24 && raidBody.isAlive(),
                    "Original native Divine reachability is finite: " + status());
            isolateDecisions();
            var god = (DungeonMobEntity) boss;
            if (!closedBeamDenied) {
                if (closedBeamTick < 0) {
                    if (!GodDominion.refuses(god, nativeMagic()) || !beamApproach()) return;
                    closedBeam = requestPaidBeam(now);
                    if (closedBeam != null) closedBeamTick = now;
                    return;
                }
                if (now - closedBeamTick < 40) return;
                helper.assertTrue(paid.containsKey(closedBeam) && !positiveBeams.containsKey(closedBeam)
                                && boss.getHealth() == initialBossHealth && dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE),
                        "A genuinely paid beam cannot bypass the original closed native God protection");
                closedBeamDenied = true; ordinaryMeleeRefused = true; return;
            }
            if (!DivineAltars.isOpen(god)) {
                if (now % 2 != 0) return;
                for (int index = 0; index < DivineAltars.altarCount(god); index++) {
                    var altar = DivineAltars.interaction(god, index); if (altar == null || altar.isRemoved()) continue;
                    var point = altarApproach(altar, index); if (point == null || !moveWithinOriginalParty(point)) return;
                    helper.assertTrue(hunter.player.canInteractWithEntity(altar, 0) && hunter.player.hasLineOfSight(altar),
                            "An original in-range player attack, with unchanged altar rules, opens the native window");
                    hunter.player.attack(altar); altarStrikes++; return;
                }
                return;
            }
            if (positiveBeams.size() < 3) {
                if (DivineAltars.windowTicksLeft(god) < 40 || !beamApproach()) return;
                requestPaidBeam(now); return;
            }
            if (lastAttack != Long.MIN_VALUE && now - lastAttack < 20) return;
            var approach = npcMeleeApproach();
            if (approach == null || !moveWithinOriginalParty(approach.player())) return;
            raidBody.teleportTo(approach.npc().x, approach.npc().y, approach.npc().z); raidBody.setDeltaMovement(Vec3.ZERO);
            helper.assertTrue(raidBody.hasLineOfSight(boss) && raidBody.distanceToSqr(boss) < 9
                            && !GodDominion.refuses(god, raidBody.damageSources().mobAttack(raidBody)),
                    "The same unqualified original NPC can finish through ordinary native melee during the real window");
            lastAttack = now; attacks++; raidBody.doHurtTarget(boss);
        }
        @Override void verifyDeathAndDrops() {
            helper.assertTrue(closedBeamDenied && positiveBeams.size() >= 3 && nativeHits > 0 && damage > 0 && attacks > 0
                            && realDeaths == 1 && realDrops == 1 && observedDeath != null && observedDrops != null
                            && !observedDeath.isCanceled() && !observedDrops.isCanceled() && boss.isDeadOrDying()
                            && dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE)
                            && !finderProfile.save().contains("huntersgates_divine_evolution"),
                    "Real paid Divine Energy outcomes and original native melee finish this exact God encounter before any new qualification");
            if (vigil()) helper.assertTrue(!UniqueAegisLedger.get(server).discovered()
                            && ExceptionalCrystalLedger.get(server).size() == 0 && ExceptionalTreasureLedger.get(server).size() == 0,
                    "Vigil completion does not broaden existing Aegis or exceptional treasure allowlists");
        }
        @Override boolean afterDrops(long now) throws Exception {
            if (now - stageTick < 2) return false;
            var row = new LinkedHashMap<String, Object>();
            row.put("schema", 1); row.put("status", "pass"); row.put("scope", "divine_native_reachability");
            row.put("fresh_world_run", runId.toString()); row.put("template", template); row.put("dungeon", dungeonId().toString());
            row.put("instance", instance.id().toString()); row.put("gate", gate.getStringUUID()); row.put("party", admittedParty.party().toString());
            row.put("profile", finderProfile.hunterId.toString()); row.put("body", raidBody.getStringUUID()); row.put("boss", boss.getStringUUID());
            row.put("native_boss_type", bossType().toString()); row.put("encounter", encounter.key()); row.put("marker", marker.id());
            row.put("initial_native_boss_health", initialBossHealth); row.put("closed_paid_beam_refused", closedBeamDenied);
            row.put("native_altar_strikes", altarStrikes); row.put("positive_distinct_paid_beams", positiveBeams.size());
            row.put("beam_damage_observations", damageFacts);
            row.put("paid_casts", paid.values().stream().map(r -> Map.of("cast", r.eventId().toString(), "ability", r.abilityId(),
                    "body", r.actorId().toString(), "holder", r.holder().key(), "paid", r.paidAmount(), "kind", r.paymentKind().name(), "tick", r.tick())).toList());
            row.put("native_melee_hits", nativeHits); row.put("native_melee_damage", damage);
            row.put("real_deaths", realDeaths); row.put("real_drops", realDrops);
            row.put("controlled_prior_complete_authority", true); row.put("controlled_survival_and_navigation", true);
            row.put("controlled_native_decision_isolation", true); row.put("new_qualification_issued", false);
            row.put("native_god_invincibility_unchanged", true); row.put("native_elapsed_ticks", now - startedTick);
            row.put("native_keepalive_reply_ids", List.copyOf(nativeKeepAliveReplies));
            row.put("extended_in_room_altar_approaches", extendedAltarApproaches);
            row.put("first_extended_in_room_altar_approach", firstExtendedAltarApproach);
            Files.writeString(evidenceFile(), new GsonBuilder().setPrettyPrinting().create().toJson(row) + "\n");
            LogUtils.getLogger().info("HG_DIVINE_NATIVE_REACHABILITY_PASS {}", row); return true;
        }
        @Override String status() {
            return super.status() + " divineTemplate=" + template + " paidBeams=" + paid.size() + " usefulBeams=" + positiveBeams.size()
                    + " closedDenied=" + closedBeamDenied + " keepaliveReplies=" + nativeKeepAliveReplies.size()
                    + " extendedAltarApproaches=" + extendedAltarApproaches
                    + " nativeTransit=" + (nativeTransit == null ? "not_started" : nativeTransit.status())
                    + " fatigue=" + (raidBody == null ? -1 : raidBody.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE));
        }
        @Override public void close() {
            if (closed) return;
            if (nativeTransit != null) {
                nativeTransit.writeObservations(evidenceFile());
                nativeTransit.retireTickets();
            }
            if (entryCombat != null) entryCombat.close();
            if (beamSpawn != null) NeoForge.EVENT_BUS.unregister(beamSpawn);
            if (beamDamage != null) NeoForge.EVENT_BUS.unregister(beamDamage);
            if (raidBody != null) PowerCombat.clear(raidBody);
            flag(EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY, priorComplete);
            flag(EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, priorPartial);
            super.close();
        }
    }
    private NativeSocietyDivineReachabilityGameTests() {}
}
