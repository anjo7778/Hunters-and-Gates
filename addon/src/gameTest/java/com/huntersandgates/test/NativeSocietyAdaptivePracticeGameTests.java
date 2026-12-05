package com.huntersandgates.test;

import com.huntersandgates.monster.trial.AdaptiveTrialCarrier;
import com.huntersandgates.monster.trial.AdaptiveTrialProfile;
import com.huntersandgates.monster.trial.AdaptiveTrialRaidExclusion;
import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.gate.AdaptiveTrialSocietyRewards;
import com.nexshey.huntersociety.gate.GateEntryManager;
import fr.saruki.slrdungeons.config.SlrGameRules;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonEncounterRuntime;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonLevelHelper;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.Portal12Entity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.party.PartySavedData;
import net.solocraft.party.PartyService;
import net.solocraft.util.UrgentQuestManager;
import net.solocraft.util.daily.DailyQuestLifecycleManager;
import net.solocraft.util.daily.DailyQuestObjectiveManager;

/** Actual paid manual entry, native queued generation, real player attacks, return and later ordinary rewards. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyAdaptivePracticeGameTests {
    private static final String SOLO = "huntersgates_adaptive_native_solo";
    private static final String CONSENT = "huntersgates_adaptive_native_consent";
    private static final String PVP = PvpBatchFixture.ADAPTIVE_BATCH;
    private static final String INSTANCE_FILE = "sololeveling_dungeon_instances";
    private static final String BODY = "huntersgates_adaptive_practice_body";
    private static final ResourceLocation ORDINARY = ResourceLocation.parse("slrdungeons:kobold_fortress");
    private enum Kind { SOLO, CONSENT, PVP }

    @BeforeBatch(batch = SOLO) public static void prepareSolo(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @AfterBatch(batch = SOLO) public static void restoreSolo(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }
    @BeforeBatch(batch = CONSENT) public static void prepareConsent(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @AfterBatch(batch = CONSENT) public static void restoreConsent(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }
    @BeforeBatch(batch = PVP) public static void preparePvp(ServerLevel level) {
        // One registered hook owns both scopes. The reusable core PvP fixture
        // remains independent of every optional Society class.
        PvpBatchFixture.enableAdaptive(level);
        try { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
        catch (RuntimeException | Error failure) {
            try { restorePvp(level); } catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }
    @AfterBatch(batch = PVP) public static void restorePvp(ServerLevel level) {
        PvpBatchFixture.cleanupAll(() -> PvpBatchFixture.restoreAdaptive(level),
                () -> NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level));
    }

    @GameTest(template = "empty", batch = SOLO, timeoutTicks = 20_000)
    public static void manualNativePracticeReopensCompletesAndReturnsWithoutPayingProgress(GameTestHelper helper) { run(helper, Kind.SOLO); }
    @GameTest(template = "empty", batch = CONSENT, timeoutTicks = 20_000)
    public static void individualConsentAndObservedQueueChangesRequireFreshNativeAdmission(GameTestHelper helper) { run(helper, Kind.CONSENT); }
    @GameTest(template = "empty", batch = PVP, timeoutTicks = 20_000)
    public static void realPartyExitAndPlayerDeathDoNotMintPracticeXpSkillsOrUrgentRewards(GameTestHelper helper) { run(helper, Kind.PVP); }

    private static void run(GameTestHelper helper, Kind kind) {
        Fixture[] current = {null}; boolean[] closed = {false}; long began = System.nanoTime();
        Runnable close = () -> { if (!closed[0]) { closed[0] = true; if (current[0] != null) current[0].close(); } };
        if (kind == Kind.PVP) PvpBatchFixture.observe(helper, true, close);
        else helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                helper.assertTrue(System.nanoTime() - began < TimeUnit.SECONDS.toNanos(150),
                        "Bounded actual Adaptive native journey: " + (current[0] == null ? "capital" : current[0].diagnostic()));
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper, kind); return;
                }
                if (current[0].tick()) { close.run(); helper.succeed(); }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native Adaptive fixture failed: " + kind, failure);
            }
        });
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final Kind kind;
        final NativeSocietyGateLifecycleGameTests.Fixture nativeWorld;
        final NativeSocietyGateRightsGameTests.Fixture civic;
        final ServerLevel home, dungeon;
        final List<TestHunters> players = new ArrayList<>();
        final Set<UUID> initialInstances = new HashSet<>();
        final Map<UUID, CompoundTag> savedBodies = new LinkedHashMap<>();
        final Map<UUID, Progress> before = new LinkedHashMap<>();
        final Map<UUID, Set<String>> rawSkillEncodings = new HashMap<>();
        final Set<UUID> killed = new HashSet<>();
        final Observation observation;
        final TestHunters leader, guest;
        final Path proof;
        DatapackGateEntity gate;
        DungeonInstanceSavedData.Instance instance;
        UUID practiceId, partyId;
        TestHunters ordinaryVictim;
        Progress ordinaryBefore;
        CompoundTag careerBefore;
        ServerPlayer respawnedGuest;
        long stageTick, lastAttack = Long.MIN_VALUE / 2, started;
        int stage, pressureHits;
        boolean closed, ordinary, completedReload, prunedReload, nativeClearSeen;
        double walletBefore;

        Fixture(GameTestHelper helper, Kind kind) throws Exception {
            this.helper = helper; this.kind = kind;
            nativeWorld = new NativeSocietyGateLifecycleGameTests.Fixture(helper); civic = nativeWorld.civic;
            home = nativeWorld.overworld; dungeon = nativeWorld.nativeDungeonLevel(); nativeWorld.dungeon = dungeon;
            for (var value : DungeonInstanceSavedData.get(dungeon).listInstances()) initialInstances.add(value.id());
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = -1; y <= 3; y++) {
                BlockPos pos = civic.fixtureOrigin.offset(x, y, z); nativeWorld.floor.put(pos, home.getBlockState(pos));
                home.setBlock(pos, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            nativeWorld.booleanRule(home, SololevelingModGameRules.SOLO_LEVELING_STORY_MODE, false);
            nativeWorld.booleanRule(home, SololevelingModGameRules.SOLO_DUNGEON_PROGRESSION_ONLY, false);
            nativeWorld.booleanRule(home, GameRules.RULE_KEEPINVENTORY, false);
            nativeWorld.booleanRule(dungeon, SlrGameRules.DUNGEONS, true);
            nativeWorld.booleanRule(dungeon, SlrGameRules.GOLDEN_GATES, false);
            nativeWorld.booleanRule(dungeon, SlrGameRules.SURPRISE_RED_GATES, false);
            leader = player(kind == Kind.SOLO ? 6 : 4, true);
            guest = kind == Kind.SOLO ? null : player(7, false);
            nativeWorld.hunter = leader;
            proof = Path.of("adaptive-native-proof", kind.name().toLowerCase() + "-" + leader.player.getUUID());
            Files.createDirectories(proof);
            observation = new Observation(this); NeoForge.EVENT_BUS.register(observation);
            started = home.getGameTime(); stageTick = started;
        }

        TestHunters player(int nativeLevel, boolean strong) {
            var result = TestHunters.opposing(helper); players.add(result); civic.players.add(result);
            result.observeNativePresences(); result.player.setGameMode(GameType.SURVIVAL);
            var connection = result.player.connection.getConnection();
            connection.setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    RegistryFriendlyByteBuf.decorator(home.getServer().registryAccess(), result.player.connection.getConnectionType())),
                    result.player.connection);
            result.observeNativePlayerTicks(); result.acknowledgeNativeTeleports();
            var nativeState = result.state();
            // Existing qualified, healthy characters are controlled prerequisites. No target/body is weakened.
            nativeState.Player = true; nativeState.HunterRank = 4; nativeState.ranking = "B";
            nativeState.Level = nativeLevel; nativeState.prevLevel = nativeLevel;
            nativeState.Strength = strong ? 1_000 : 1; nativeState.Vitality = strong ? 1_000 : 30;
            nativeState.Intelligence = 20; nativeState.Speed = 20; nativeState.perception = 20;
            nativeState.golds = 1_000_000; nativeState.pvpUrgentQuests = true;
            result.player.getAbilities().invulnerable = true;
            result.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(strong ? Items.NETHERITE_SWORD : Items.WOODEN_SWORD));
            civic.data.getOrCreatePlayerProfile(result.player.getUUID());
            civic.countries.enroll(result.player.getUUID(), true, "", civic.fixtureOrigin.getX(), civic.fixtureOrigin.getZ(), true, null, civic.cycle());
            teleport(result, Vec3.atBottomCenterOf(civic.fixtureOrigin)); CivicService.registerPlayer(result.player);
            helper.assertTrue(civic.state.registration(result.player.getUUID()) != null && !result.player.isCreative()
                            && home.getServer().getPlayerList().getPlayer(result.player.getUUID()) == result.player,
                    "Genuine login, registered original Hunter and server-owned connection precede measurement");
            return result;
        }

        boolean tick() throws Exception {
            for (var player : players) if (!player.player.hasDisconnected()) player.acknowledgeNativeTeleports();
            if (stage == 0) {
                if (home.getGameTime() - stageTick < 80) return false;
                for (var player : players) {
                    player.player.setHealth(player.player.getMaxHealth()); // Healthy entrant prerequisite, before consent/payment/combat.
                    DailyQuestLifecycleManager.startQuestNow(player.player);
                    helper.assertTrue(DailyQuestObjectiveManager.isQuestActive(player.player) && !UrgentQuestManager.hasActiveQuest(player.player),
                            "Actual daily assignment is active and no urgent quest is bypassed at entry");
                }
                if (guest != null) {
                    var data = new CompoundTag(); data.putString("Name", "Adaptive " + leader.player.getUUID().toString().substring(0, 8));
                    PartyService.handleAction(leader.player, "create", data); stage = 1;
                } else { gate = gate(AdaptiveTrialProfile.DUNGEON, 24_000); stage = 5; }
                stageTick = home.getGameTime(); return false;
            }
            if (stage == 1 && elapsed() >= 10) {
                var party = nativeParty(leader.player.getUUID());
                helper.assertTrue(party != null && leader.player.getUUID().equals(partyRead(party, "leaderId")), "Original party create action owns the real leader");
                partyId = (UUID) partyRead(party, "id"); var data = new CompoundTag(); data.putUUID("PartyId", partyId);
                PartyService.handleAction(guest.player, "request_join", data); advance(2); return false;
            }
            if (stage == 2 && elapsed() >= 10) {
                var data = new CompoundTag(); data.putUUID("PlayerId", guest.player.getUUID());
                PartyService.handleAction(leader.player, "accept_request", data); advance(3); return false;
            }
            if (stage == 3 && elapsed() >= 10) {
                var party = nativeParty(leader.player.getUUID());
                helper.assertTrue(party != null && partyId.equals(partyRead(party, "id")) && (int) partyRead(party, "size") == 2
                                && party == nativeParty(guest.player.getUUID())
                                && !leader.state().party.isEmpty() && leader.state().party.equals(guest.state().party),
                        "Two real PartyService actions produce one native roster, not a forged shared capability string");
                NbtIo.writeCompressed((CompoundTag) partyRead(party, "save"), proof.resolve("original-party.nbt"));
                gate = gate(AdaptiveTrialProfile.DUNGEON, 24_000); advance(5); return false;
            }
            if (stage == 5 && elapsed() >= 2) {
                consent(leader);
                if (guest != null) {
                    denied("One player's consent cannot admit a second original member");
                    consent(guest);
                }
                if (kind == Kind.CONSENT) {
                    guest.state().Level = 8; command(guest, "huntertrial inspect"); guest.state().Level = 7;
                    denied("An observed changed level restored to A cannot revive the old consents");
                    consent(leader); consent(guest); enter();
                    helper.assertTrue(gate.getPersistentData().getBoolean("slr_datapack_gate_generating"),
                            "The normal paid action reaches the actual five-tick native generation queue");
                    guest.state().Level = 8; command(guest, "huntertrial inspect"); guest.state().Level = 7;
                    advance(6); return false;
                }
                enter(); advance(10); return false;
            }
            if (stage == 6 && elapsed() >= 8) {
                helper.assertTrue(!DatapackDungeonGateHandler.isGenerated(gate)
                                && DungeonInstanceSavedData.get(dungeon).listInstances().stream().allMatch(i -> initialInstances.contains(i.id()))
                                && players.stream().allMatch(p -> p.player.serverLevel() == home),
                        "Observed queued change restored before execution cannot create an Instance or partially teleport the party");
                if (players.stream().anyMatch(p -> p.player.getPersistentData().hasUUID("hs_active_gate"))) return false;
                denied("A failed native queue consumes the original offer and requires fresh self-consents");
                consent(leader); consent(guest); enter(); advance(10); return false;
            }
            if (stage == 10) return arrived();
            if (stage == 11) return fighting();
            if (stage == 12) return completed();
            if (stage == 20) return returned();
            if (stage >= 30) return pvp();
            return false;
        }

        long elapsed() { return home.getGameTime() - stageTick; }
        void advance(int next) { stage = next; stageTick = home.getGameTime(); }
        void consent(TestHunters player) { command(player, "huntertrial consent"); }
        void command(TestHunters player, String command) { home.getServer().getCommands().performPrefixedCommand(player.player.createCommandSourceStack(), command); }
        void teleport(TestHunters player, Vec3 target) {
            player.player.connection.teleport(target.x, target.y, target.z, player.player.getYRot(), player.player.getXRot());
            player.acknowledgeNativeTeleports();
        }

        DatapackGateEntity gate(ResourceLocation definition, int coordinate) {
            var original = SololevelingModEntities.DATAPACK_GATE.get().create(home);
            helper.assertTrue(original != null, "Original datapack gate factory exists"); civic.gates.add(original);
            original.setPos(Vec3.atBottomCenterOf(civic.fixtureOrigin.offset(1, 0, 0)));
            original.setNoGravity(true); original.setNoAi(true);
            DatapackDungeonGateHandler.initializeSpawn(original, MobSpawnType.SPAWN_EGG);
            helper.assertTrue(home.addFreshEntity(original) && DatapackDungeonGateHandler.isManual(original)
                            && DatapackDungeonGateHandler.isAwaitingSelection(original), "Actual native manual spawn awaits its public selection");
            for (var player : players) if (player.player.isAlive()) teleport(player, original.position().add(-1, 0, 0));
            var result = DatapackDungeonGateHandler.bindSelection(leader.player, original, definition, ProceduralDungeonRank.D);
            helper.assertTrue(DatapackDungeonGateHandler.binding(original).filter(definition::equals).isPresent(),
                    "Public original manual bindSelection accepts the actual loaded definition: " + result);
            original.getPersistentData().putDouble("tpx", coordinate); original.getPersistentData().putDouble("tpy", 80);
            original.getPersistentData().putDouble("tpz", coordinate); // Disposable site only; all generation remains native.
            nativeWorld.gate = original; return original;
        }

        void denied(String reason) {
            var wallets = players.stream().map(p -> p.state().golds).toList();
            gate.mobInteract(leader.player, InteractionHand.MAIN_HAND);
            GateEntryManager.handleAction(leader.player, gate.getStringUUID(), "solo_permit");
            helper.assertTrue(wallets.equals(players.stream().map(p -> p.state().golds).toList())
                            && players.stream().noneMatch(p -> p.state().dungeoning || p.player.getPersistentData().hasUUID("hs_active_gate"))
                            && !gate.getPersistentData().getBoolean("slr_datapack_gate_generating")
                            && !GateEntryManager.isOccupied(gate) && !DatapackDungeonGateHandler.isGenerated(gate), reason);
        }

        void enter() {
            walletBefore = leader.state().golds;
            gate.mobInteract(leader.player, InteractionHand.MAIN_HAND);
            var snapshot = GateEntryManager.buildSnapshot(leader.player, gate, "");
            String action = snapshot.getBoolean("soloAllowed") ? "solo" : "solo_permit";
            GateEntryManager.handleAction(leader.player, gate.getStringUUID(), action);
            helper.assertTrue(leader.player.getPersistentData().hasUUID("hs_active_gate")
                            && gate.getUUID().equals(leader.player.getPersistentData().getUUID("hs_active_gate")),
                    "Actual native entry action reserves its original session: " + action + ", snapshot=" + snapshot);
        }

        String diagnostic() {
            return "kind=" + kind + ", stage=" + stage + ", stageTicks=" + elapsed() + ", totalTicks=" + (home.getGameTime() - started)
                    + ", player=" + leader.player.position() + ", dimension=" + leader.player.level().dimension().location()
                    + ", generated=" + (gate != null && DatapackDungeonGateHandler.isGenerated(gate))
                    + ", instance=" + (instance == null ? "none" : instance.id()) + ", killed=" + killed
                    + ", nativeDamage=" + observation.damage + ", nativeDeaths=" + observation.deaths;
        }

        // The remaining methods below continue only actual native phases; no completion or health setters occur after entry.
        boolean arrived() throws Exception {
            if (leader.player.serverLevel() != dungeon || !leader.player.getPersistentData().getBoolean("hs_active_gate_entered")) return false;
            String rawId = leader.player.getPersistentData().getString("slr_dungeon_instance");
            if (rawId.isEmpty()) return false;
            instance = DungeonInstanceSavedData.get(dungeon).getInstance(UUID.fromString(rawId)).orElseThrow();
            nativeWorld.instanceId = instance.id(); nativeWorld.observedInstance = instance;
            helper.assertTrue(instance.dimension().equals(dungeon.dimension()) && !instance.completed()
                            && rawId.equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))
                            && leader.state().golds <= walletBefore && leader.state().dungeoning,
                    "Original queue/generator owns the exact Instance, destination, payment and arrival");
            if (!ordinary) {
                practiceId = instance.id();
                helper.assertTrue((Object) instance instanceof AdaptiveTrialCarrier, "Transformed original Instance has the reviewed strict carrier");
                var admission = ((AdaptiveTrialCarrier) (Object) instance).hg$adaptiveTrial().admission();
                int expected = guest == null ? 6 : 7;
                helper.assertTrue(admission != null && admission.gate().equals(gate.getUUID()) && admission.instance().equals(instance.id())
                                && admission.effectiveLevel() == expected && instance.effectiveLevel() == expected
                                && admission.seed() == instance.seed() && admission.createdGameTime() == instance.createdGameTime()
                                && admission.profileSha256().equals(AdaptiveTrialProfile.SHA256)
                                && instance.participants().equals(players.stream().map(p -> p.player.getUUID()).collect(java.util.stream.Collectors.toSet()))
                                && players.stream().allMatch(p -> p.player.serverLevel() == dungeon && admission.admits(p.player.getUUID()))
                                && AdaptiveTrialSocietyRewards.excludesCurrentClear(leader.player),
                        "Actual individually consented native roster/level/seed and paid session receive one exact frozen witness");
                if (kind == Kind.SOLO) reloadActualOwner();
                if (kind == Kind.CONSENT) {
                    // Change the live level without crossing the original level-10 advancement unlock.
                    guest.state().Level = 8;
                    helper.assertTrue(instance.effectiveLevel() == 7 && ((AdaptiveTrialCarrier) (Object) instance).hg$adaptiveTrial().admission().equals(admission),
                            "Changing a member after actual admission cannot rescale or replace the frozen original Instance");
                }
                before.clear();
                for (var player : players) {
                    var snapshot = progress(player); before.put(player.player.getUUID(), snapshot);
                    recordSkillEncoding(player, snapshot, snapshot, "actual admission");
                }
                careerBefore = career();
            } else {
                helper.assertTrue(instance.dungeonId().equals(ORDINARY)
                                && !((AdaptiveTrialCarrier) (Object) instance).hg$adaptiveTrial().present()
                                && !AdaptiveTrialSocietyRewards.excludesCurrentClear(leader.player),
                        "Later ordinary generation has original bytes and cannot inherit the preceding practice exclusion");
                ordinaryBefore = progress(leader); careerBefore = career();
            }
            for (var encounter : instance.encounters()) {
                for (var marker : encounter.markers()) nativeWorld.force(marker.position());
                encounter.triggerBounds().ifPresent(bounds -> nativeWorld.force(center(bounds)));
            }
            instance.exit().ifPresent(nativeWorld::force); instance.playerStart().ifPresent(nativeWorld::force);
            killed.clear(); advance(11); return false;
        }

        boolean fighting() throws Exception {
            helper.assertTrue(DungeonInstanceSavedData.get(dungeon).getInstance(instance.id()).orElse(null) == instance,
                    "Native callbacks retain the same authoritative loaded Instance during combat");
            if (instance.completed()) { advance(12); return false; }
            var next = instance.encounters().stream().filter(e -> !e.completed())
                    .sorted(java.util.Comparator.comparing(DungeonInstanceSavedData.EncounterState::boss)
                            .thenComparingInt(DungeonInstanceSavedData.EncounterState::sequenceOrder)).findFirst().orElseThrow();
            if (next.trackedMobs().isEmpty()) {
                var trigger = next.triggerBounds().map(NativeSocietyAdaptivePracticeGameTests::center).orElseGet(() -> next.markers().getFirst().position());
                nativeWorld.force(trigger);
                if (dungeon.isPositionEntityTicking(trigger)) teleport(leader, Vec3.atBottomCenterOf(trigger));
                return false;
            }
            for (UUID id : List.copyOf(next.trackedMobs())) {
                if (!(dungeon.getEntity(id) instanceof Mob body) || !body.isAlive()) continue;
                nativeWorld.force(body.blockPosition());
                if (!ordinary) {
                    helper.assertTrue(body.getType() == EntityType.VINDICATOR && !body.isNoAi()
                                    && DungeonLevelHelper.levelOf(body) == instance.effectiveLevel()
                                    && AdaptiveTrialRewards.practiceTarget(body)
                                    && body.getPersistentData().getCompound(BODY).hasUUID("body")
                                    && body.getUUID().equals(body.getPersistentData().getCompound(BODY).getUUID("body")),
                            "Original activated body retains real AI, frozen native scaling and exact post-track denial");
                    if (!savedBodies.containsKey(id)) {
                        var saved = new CompoundTag(); helper.assertTrue(body.save(saved), "Actual live original body is serializable");
                        savedBodies.put(id, saved); NbtIo.writeCompressed(saved, proof.resolve("native-body-" + id + ".nbt"));
                    }
                } else {
                    helper.assertTrue(body.getPersistentData().contains("slr_dungeon_base_xp", Tag.TAG_ANY_NUMERIC)
                                    && body.getPersistentData().getInt("slr_dungeon_base_xp") > 0 && !AdaptiveTrialRewards.practiceTarget(body),
                            "The selected original ordinary pool must actually supply positive native XP before combat: " + body.getPersistentData());
                    if (!savedBodies.containsKey(id)) {
                        var saved = new CompoundTag(); helper.assertTrue(body.save(saved), "Original ordinary reward target is serializable");
                        savedBodies.put(id, saved); NbtIo.writeCompressed(saved, proof.resolve("ordinary-native-body-" + id + ".nbt"));
                    }
                }
                if (attack(leader, body)) {
                    if (!body.isAlive()) {
                        helper.assertTrue(observation.deaths.contains(id) && observation.damage.getOrDefault(id, 0F) > 0,
                                "Actual Player.attack produces original positive damage and the real uncancelled death");
                        killed.add(id);
                    }
                    break;
                }
            }
            if (!ordinary) assertNoProgress("practice combat");
            return false;
        }

        boolean attack(TestHunters actor, LivingEntity target) {
            if (!target.isAlive() || actor.player.serverLevel() != target.level() || home.getGameTime() - lastAttack < 25
                    || actor.player.getAttackStrengthScale(0.5F) < 0.99F) return false;
            for (Vec3 offset : List.of(new Vec3(-1.6, 0, 0), new Vec3(1.6, 0, 0), new Vec3(0, 0, -1.6), new Vec3(0, 0, 1.6))) {
                Vec3 location = target.position().add(offset);
                AABB box = actor.player.getBoundingBox().move(location.subtract(actor.player.position()));
                if (!actor.player.level().noCollision(actor.player, box)) continue;
                teleport(actor, location);
                if (!actor.player.hasLineOfSight(target) || actor.player.distanceToSqr(target) > 9) continue;
                lastAttack = home.getGameTime(); actor.player.attack(target); return true;
            }
            return false;
        }

        boolean completed() throws Exception {
            if (!ordinary) {
                helper.assertTrue(instance.completed() && killed.size() == 3 && observation.nativeSpawns.containsAll(killed)
                                && savedBodies.keySet().containsAll(killed) && instance.encounters().stream().allMatch(e -> e.completed() && e.trackedMobs().isEmpty()),
                        "Only the three original activated/scaled bodies and native deaths complete both real waves");
                assertNoProgress("actual native completion");
                helper.assertTrue(!leader.state().BossKilled && careerBefore.equals(career()),
                        "Native practice completion cannot award campaign compatibility or Society career progress");
                if (!completedReload) {
                    if (elapsed() < 25) return false;
                    rejectedSavedBody("completed"); completedReload = true;
                }
                if (kind == Kind.PVP) {
                    for (var player : players) player.player.getAbilities().invulnerable = false;
                    guest.player.getInventory().add(new ItemStack(Items.DIAMOND, 2));
                    PartyService.handleAction(guest.player, "leave", new CompoundTag()); advance(30); return false;
                }
            } else {
                var actual = progress(leader); var row = new CompoundTag(); row.putUUID("instance", instance.id());
                row.putString("dungeon", instance.dungeonId().toString()); row.put("baseline_progress", ordinaryBefore.value().copy());
                row.put("observed_progress", actual.value().copy()); row.putString("raw_skills", actual.rawSkills());
                row.putInt("observed_deaths", killed.size()); NbtIo.writeCompressed(row, proof.resolve("ordinary-reward-control.nbt"));
                helper.assertTrue(instance.completed() && !killed.isEmpty() && leader.state().BossKilled,
                        "Actual later ordinary enemies complete their native instance and retain its normal campaign compatibility");
                helper.assertTrue(leader.state().Xp > ordinaryBefore.value().getDouble("xp")
                                || leader.state().Level > ordinaryBefore.value().getDouble("level"),
                        "The same survivor's later ordinary native kills still award eligible original XP: " + row);
            }
            useReturnPortals(); advance(20); return false;
        }

        void useReturnPortals() {
            var exits = dungeon.getEntitiesOfClass(Portal12Entity.class, new AABB(instance.playerStart().orElseThrow()).inflate(128),
                    portal -> instance.id().toString().equals(portal.getPersistentData().getString("slr_dungeon_instance")));
            helper.assertTrue(!exits.isEmpty(), "Original completion creates its actual scoped return portal");
            for (var player : players) if (player.player.isAlive() && player.player.serverLevel() == dungeon) {
                teleport(player, exits.getFirst().position()); exits.getFirst().mobInteract(player.player, InteractionHand.MAIN_HAND);
                player.acknowledgeNativeTeleports();
            }
            String cleared = SololevelingModVariables.MapVariables.get(home).GatesCleared;
            nativeClearSeen = cleared.contains(gate.getStringUUID());
            helper.assertTrue(nativeClearSeen && (guest != null || cleared.indexOf(gate.getStringUUID()) == cleared.lastIndexOf(gate.getStringUUID())),
                    "Original return, rather than a fixture clear setter, emits the real entrance completion token");
            helper.assertTrue(instance.id().toString().equals(gate.getPersistentData().getString("slr_datapack_gate_instance")),
                    "Native return keeps the entrance's exact Instance field until the later gate-close tick");
        }

        boolean returned() throws Exception {
            if (leader.player.serverLevel() != home || leader.player.getPersistentData().hasUUID("hs_active_gate") || !gate.isRemoved()) return false;
            helper.assertTrue(!leader.state().dungeoning && leader.player.getPersistentData().getString("slr_dungeon_instance").isEmpty()
                            && !instance.participants().contains(leader.player.getUUID())
                            && !leader.player.getPersistentData().contains(AdaptiveTrialRaidExclusion.KEY)
                            && !AdaptiveTrialSocietyRewards.excludesCurrentClear(leader.player)
                            && !GateEntryManager.isOccupied(gate) && nativeClearSeen
                            && !SololevelingModVariables.MapVariables.get(home).GatesCleared.contains(gate.getStringUUID())
                            && leader.player.distanceToSqr(Vec3.atCenterOf(civic.fixtureOrigin)) < 100,
                    "Native saved anchor, original settlement, gate close and exact exclusion retirement all complete: " + diagnostic());
            if (kind != Kind.PVP) helper.assertTrue(DungeonInstanceSavedData.get(dungeon).getInstance(instance.id()).isEmpty(),
                    "Original completed Instance is pruned only after its actual participants return");
            if (!ordinary) {
                assertNoProgress("native return and later Society settlement");
                helper.assertTrue(careerBefore.equals(career()), "Practice return supplies no reputation/career/Civic clear");
                if (kind != Kind.PVP && !prunedReload) { rejectedSavedBody("pruned"); prunedReload = true; }
                if (kind == Kind.PVP) {
                    ordinaryVictim = player(4, false); ordinaryVictim.player.getAbilities().invulnerable = false;
                    ordinaryBefore = progress(leader); advance(34); return false;
                }
                if (kind == Kind.SOLO) {
                    ordinary = true; gate = gate(ORDINARY, 24_256); enter(); advance(10); return false;
                }
                finishProof("consent+queue+party+native-return"); return true;
            }
            CompoundTag after = career();
            helper.assertTrue(after.getLong("solo") > careerBefore.getLong("solo")
                            && after.getLong("civic_raids") > careerBefore.getLong("civic_raids")
                            && after.getInt("public_reputation") > careerBefore.getInt("public_reputation"),
                    "The same player's later genuine ordinary clear still earns original career, Civic and reputation outputs");
            finishProof("practice+disk-reopen+completed/pruned-reload+ordinary-clear"); return true;
        }

        boolean pvp() throws Exception {
            if (stage == 30) {
                if (elapsed() < 25) return false;
                helper.assertTrue(guest.state().party.isEmpty()
                                && nativeParty(guest.player.getUUID()) == null
                                && AdaptiveTrialRewards.practicePlayer(leader.player) && AdaptiveTrialRewards.practicePlayer(guest.player),
                        "The real leave-party action ends current friendly-fire membership while both native practice bindings remain");
                pressureHits = observation.hits.getOrDefault(leader.player.getUUID(), 0); advance(31); return false;
            }
            if (stage == 31) {
                helper.assertTrue(leader.player.isAlive() && guest.player.isAlive(), "Both real players survive the three-hit native offer control");
                if (observation.hits.getOrDefault(leader.player.getUUID(), 0) - pressureHits < 3) {
                    attack(guest, leader.player); return false;
                }
                helper.assertTrue(!UrgentQuestManager.hasActiveQuest(leader.player) && !UrgentQuestManager.hasActiveQuest(guest.player),
                        "Three genuine opposing weapon hits cannot allocate the separate native practice PvP quest offer");
                assertNoProgress("actual player pressure"); advance(32); return false;
            }
            if (stage == 32) {
                if (guest.player.isAlive()) { attack(leader, guest.player); return false; }
                helper.assertTrue(observation.deaths.contains(guest.player.getUUID())
                                && observation.damage.getOrDefault(guest.player.getUUID(), 0F) > 0
                                && observation.droppedDiamonds.getOrDefault(guest.player.getUUID(), 0) == 2,
                        "Actual native player death and inventory loss remain, even though practice cannot award XP or kill skills");
                assertNoProgress("actual practice player death");
                guest.player.connection.handleClientCommand(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(
                        net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
                respawnedGuest = home.getServer().getPlayerList().getPlayer(guest.player.getUUID());
                helper.assertTrue(respawnedGuest != null && respawnedGuest != guest.player && respawnedGuest.isAlive(),
                        "Original client respawn request replaces the dead canonical player session");
                useReturnPortals(); advance(20); return false;
            }
            if (stage == 34) {
                if (elapsed() < 80) return false;
                helper.assertTrue(!AdaptiveTrialRewards.practicePlayer(leader.player) && !AdaptiveTrialRewards.practicePlayer(ordinaryVictim.player)
                                && !HunterSkills.hasLearned(leader.player, "Murderious Intent"),
                        "Fresh ordinary victim and returned original survivor have no practice context or carried kill-skill reward");
                advance(35); return false;
            }
            if (stage == 35) {
                if (ordinaryVictim.player.isAlive()) { attack(leader, ordinaryVictim.player); return false; }
                helper.assertTrue(observation.deaths.contains(ordinaryVictim.player.getUUID())
                                && HunterSkills.hasLearned(leader.player, "Murderious Intent")
                                && (leader.state().Xp > ordinaryBefore.value().getDouble("xp")
                                    || leader.state().Level > ordinaryBefore.value().getDouble("level")),
                        "Later actual ordinary player death still pays native fallback XP and the original kill skill to the same survivor");
                finishProof("party-leave+three-native-hits+real-death+inventory-loss+ordinary-kill"); return true;
            }
            return false;
        }

        Progress progress(TestHunters player) {
            var state = player.state(); var tag = new CompoundTag();
            tag.putDouble("xp", state.Xp); tag.putDouble("level", state.Level); tag.putDouble("skill_points", state.SkillPoints);
            var learned = new ListTag(); HunterSkills.learned(player.player).forEach(skill -> learned.add(StringTag.valueOf(skill)));
            tag.put("skills", learned); tag.putString("reward_1", state.reward_1); tag.putString("reward_2", state.reward_2);
            tag.putString("reward_3", state.reward_3); tag.putString("reward_extra", state.reward_extra);
            tag.putString("titles", state.unlockedTitles); tag.putDouble("wolf_kills", state.wolfAssassinKills);
            tag.putBoolean("boss_killed", state.BossKilled); tag.putDouble("castle_clears", state.dkc_cleared);
            tag.putInt("vanilla_xp", player.player.totalExperience);
            tag.putString("daily", DailyQuestObjectiveManager.snapshot(player.player).toString());
            tag.put("mastery", player.player.getData(PowerProfiles.PROGRESSION).copy());
            return new Progress(tag, state.Plist);
        }
        CompoundTag career() {
            var profile = civic.data.getOrCreatePlayerProfile(leader.player.getUUID()); var tag = new CompoundTag();
            tag.putLong("solo", profile.soloGateClears); tag.putLong("party", profile.partyGateClears);
            tag.putLong("raids", profile.rankerRaids); tag.putLong("successes", profile.rankerRaidSuccesses);
            tag.putLong("fame", profile.fameFromGateClears); tag.putInt("public_reputation", profile.publicReputation);
            tag.putLong("reputation_gained", profile.reputationGained);
            tag.putLong("civic_raids", civic.state.registration(leader.player.getUUID()).raids()); return tag;
        }
        void assertNoProgress(String where) throws java.io.IOException {
            // A dead player's original inventory/experience loss is a real consequence, not a reward regression.
            for (var player : players) if (player.player.isAlive() && before.containsKey(player.player.getUUID())) {
                var expected = before.get(player.player.getUUID()); var actual = progress(player);
                recordSkillEncoding(player, expected, actual, where);
                helper.assertTrue(expected.value().equals(actual.value()), "No new practice progression during " + where
                        + "; player=" + player.player.getUUID() + "; expected=" + expected + "; actual=" + actual);
            }
        }

        void recordSkillEncoding(TestHunters player, Progress expected, Progress actual, String where) throws java.io.IOException {
            var encodings = rawSkillEncodings.computeIfAbsent(player.player.getUUID(), ignored -> new HashSet<>());
            if (!encodings.add(actual.rawSkills())) return;
            helper.assertTrue(encodings.size() <= 32, "Bounded original skill-encoding evidence");
            var row = new CompoundTag(); row.putString("phase", where); row.putLong("game_time", home.getGameTime());
            row.putString("raw_baseline", expected.rawSkills()); row.putString("raw_observed", actual.rawSkills());
            row.put("baseline_progress", expected.value().copy()); row.put("observed_progress", actual.value().copy());
            NbtIo.writeCompressed(row, proof.resolve("native-skill-encoding-" + player.player.getUUID() + "-" + encodings.size() + ".nbt"));
        }

        void reloadActualOwner() throws Exception {
            var storage = home.getDataStorage(); var original = DungeonInstanceSavedData.get(dungeon);
            var admission = ((AdaptiveTrialCarrier) (Object) instance).hg$adaptiveTrial().admission();
            storage.save(); IOUtilities.waitUntilIOWorkerComplete();
            int version = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            var disk = storage.readTagFromDisk(INSTANCE_FILE, null, version);
            var source = home.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                    .resolve("data").resolve(INSTANCE_FILE + ".dat");
            Files.copy(source, proof.resolve("original-native-instance-file.dat"));
            Method load = DungeonInstanceSavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
            load.setAccessible(true);
            var reopened = (DungeonInstanceSavedData) load.invoke(null, disk.getCompound("data"), home.registryAccess());
            var next = reopened.getInstance(instance.id()).orElseThrow();
            helper.assertTrue(reopened != original && next != instance
                            && ((AdaptiveTrialCarrier) (Object) next).hg$adaptiveTrial().admission().equals(admission)
                            && !((AdaptiveTrialCarrier) (Object) next).hg$adaptiveTrial().quarantined()
                            && reopened.save(new CompoundTag(), home.registryAccess()).equals(original.save(new CompoundTag(), home.registryAccess())),
                    "Actual native SavedData file reopens exact native ownership and frozen admission without a replacement Instance");
            storage.set(INSTANCE_FILE, reopened); instance = next; nativeWorld.observedInstance = next;
            helper.assertTrue(DungeonInstanceSavedData.get(dungeon) == reopened, "Original canonical lookup now uses the actually reloaded disk owner");
        }

        void rejectedSavedBody(String phase) throws Exception {
            var source = savedBodies.entrySet().stream().filter(entry -> dungeon.getEntity(entry.getKey()) == null).findFirst().orElseThrow();
            var original = NbtIo.readCompressed(proof.resolve("native-body-" + source.getKey() + ".nbt"), NbtAccounter.create(1_048_576));
            Entity restored = EntityType.loadEntityRecursive(original, dungeon, entity -> entity);
            helper.assertTrue(restored instanceof Mob && restored.getUUID().equals(source.getKey()), "Actual body loader restores its saved identity");
            var future = restored.getPersistentData().getCompound(BODY).copy(); future.putInt("version", 2);
            restored.getPersistentData().put(BODY, future.copy());
            int deaths = observation.deaths.size();
            observation.cancelledReloads.remove(restored.getUUID());
            boolean added = dungeon.addFreshEntity(restored);
            helper.assertTrue(!added && restored.isRemoved() && dungeon.getEntity(restored.getUUID()) == null
                            && observation.cancelledReloads.contains(restored.getUUID()) && observation.deaths.size() == deaths
                            && future.equals(restored.getPersistentData().get(BODY)),
                    "Original " + phase + " Instance cleanup cancels and discards a real saved-body reload, retaining unknown denial bytes without a death/reward");
            NbtIo.writeCompressed(future, proof.resolve(phase + "-unknown-record-preserved.nbt"));
        }

        void finishProof(String result) throws Exception {
            var tag = new CompoundTag(); tag.putString("kind", kind.name()); tag.putString("result", result);
            tag.putUUID("practice_instance", practiceId); tag.putUUID("player", leader.player.getUUID());
            tag.putInt("native_spawns", observation.nativeSpawns.size()); tag.putInt("real_deaths", observation.deaths.size());
            tag.putBoolean("completed_reload_rejected", completedReload); tag.putBoolean("pruned_reload_rejected", prunedReload);
            tag.putLong("native_ticks", home.getGameTime() - started); tag.put("current_progress", progress(leader).value());
            tag.putString("current_raw_skills", leader.state().Plist);
            NbtIo.writeCompressed(tag, proof.resolve("result.nbt"));
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_ADAPTIVE_PRACTICE kind={} result={} instance={} nativeSpawns={} realDeaths={} nativeTicks={} proof={}",
                    kind, result, practiceId, observation.nativeSpawns.size(), observation.deaths.size(), home.getGameTime() - started, proof);
        }

        /** Exact read-only projection of the pinned package-private owner; only public PartyService actions mutate positive state. */
        Object nativeParty(UUID player) throws ReflectiveOperationException {
            Method method = PartySavedData.class.getDeclaredMethod("partyForPlayer", UUID.class); method.setAccessible(true);
            return method.invoke(PartySavedData.get(home), player);
        }
        Object partyRead(Object party, String methodName) throws ReflectiveOperationException {
            Method method = party.getClass().getDeclaredMethod(methodName); method.setAccessible(true); return method.invoke(party);
        }

        @Override public void close() {
            if (closed) return; closed = true;
            NeoForge.EVENT_BUS.unregister(observation);
            try {
                if (partyId != null) {
                    // Native removal of only this fixture-owned identity after measurement; never a positive party producer.
                    Method remove = PartySavedData.class.getDeclaredMethod("remove", UUID.class); remove.setAccessible(true);
                    remove.invoke(PartySavedData.get(home), partyId);
                }
            } catch (ReflectiveOperationException invalid) { throw new IllegalStateException("Native fixture party cleanup failed", invalid);
            } finally {
                if (respawnedGuest != null) {
                    if (home.getServer().getPlayerList().getPlayer(respawnedGuest.getUUID()) == respawnedGuest)
                        home.getServer().getPlayerList().remove(respawnedGuest);
                    respawnedGuest.discard();
                }
                nativeWorld.close();
            }
        }
    }

    private record Progress(CompoundTag value, String rawSkills) {}

    public static final class Observation {
        final Fixture f;
        final Map<UUID, Float> damage = new HashMap<>();
        final Set<UUID> deaths = new HashSet<>(), nativeSpawns = new HashSet<>(), cancelledReloads = new HashSet<>();
        final Map<UUID, Integer> hits = new HashMap<>();
        final Map<UUID, Integer> droppedDiamonds = new HashMap<>();
        Observation(Fixture f) { this.f = f; }
        @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
        public void joined(EntityJoinLevelEvent event) {
            var body = event.getEntity();
            String nativeId = body.getPersistentData().getString("slr_dungeon_instance");
            boolean retained = f.practiceId != null && f.practiceId.toString().equals(nativeId);
            boolean preparing = AdaptiveTrialRuntime.boundInstance(body).filter(AdaptiveTrialRuntime::isTrial)
                    .filter(value -> (Object) value instanceof AdaptiveTrialCarrier carrier && carrier.hg$adaptiveTrial().admission() != null
                            && f.gate != null && carrier.hg$adaptiveTrial().admission().gate().equals(f.gate.getUUID())).isPresent();
            if (!retained && !preparing) return;
            if (event.isCanceled()) cancelledReloads.add(body.getUUID());
            if (body.getType() == EntityType.VINDICATOR && StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                    .walk(frames -> frames.limit(30).anyMatch(frame -> frame.getDeclaringClass() == DungeonEncounterRuntime.class
                            && frame.getMethodName().equals("activate")))) nativeSpawns.add(body.getUUID());
        }
        @SubscribeEvent public void damaged(LivingDamageEvent.Post event) {
            if (event.getNewDamage() <= 0 || !(event.getSource().getEntity() instanceof ServerPlayer actor)
                    || f.players.stream().noneMatch(p -> p.player == actor)) return;
            damage.merge(event.getEntity().getUUID(), event.getNewDamage(), Float::sum);
            hits.merge(event.getEntity().getUUID(), 1, Integer::sum);
        }
        @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
        public void died(LivingDeathEvent event) {
            if (!event.isCanceled() && event.getSource().getEntity() instanceof ServerPlayer actor
                    && f.players.stream().anyMatch(p -> p.player == actor)) deaths.add(event.getEntity().getUUID());
        }
        @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
        public void drops(LivingDropsEvent event) {
            if (f.players.stream().anyMatch(p -> p.player == event.getEntity()))
                droppedDiamonds.put(event.getEntity().getUUID(), event.getDrops().stream().map(ItemEntity::getItem)
                        .filter(item -> item.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum());
        }
    }
    private static BlockPos center(DungeonInstanceSavedData.Bounds bounds) {
        return new BlockPos((bounds.min().getX() + bounds.max().getX()) / 2, bounds.min().getY() + 1,
                (bounds.min().getZ() + bounds.max().getZ()) / 2);
    }
    private NativeSocietyAdaptivePracticeGameTests() {}
}
