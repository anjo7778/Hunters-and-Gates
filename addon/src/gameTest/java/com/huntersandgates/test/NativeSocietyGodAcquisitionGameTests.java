package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.huntersandgates.equipment.ArtifactContent;
import com.huntersandgates.equipment.ExceptionalCrystalLedger;
import com.huntersandgates.equipment.ExceptionalCrystalRules;
import com.huntersandgates.equipment.ExceptionalTreasureLedger;
import com.huntersandgates.equipment.ExceptionalTreasureRules;
import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.GateDepositPlan;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.NativeExpansionDepositContext;
import com.huntersandgates.equipment.NativeGateDepositContext;
import com.huntersandgates.equipment.RankedCrystalContent;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import com.nexshey.huntersociety.gate.GateEntryManager;
import fr.saruki.slrdungeons.api.DungeonRank;
import fr.saruki.slrdungeons.compat.solocraft.GateOpener;
import fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat;
import fr.saruki.slrdungeons.config.SlrGameRules;
import fr.saruki.slrdungeons.dungeon.access.RankAccess;
import fr.saruki.slrdungeons.dungeon.DivineAltars;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import fr.saruki.slrdungeons.progress.GodDominion;
import fr.saruki.slrdungeons.progress.MonarchIdentity;
import fr.saruki.slrdungeons.registry.ModItems;
import fr.saruki.slrdungeons.util.SlrWorlds;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.init.SololevelingModGameRules;

/**
 * Genuine first discovery in an always-fresh, explicitly selected native run.
 * Ordinary discovery/custody tests consume this one-world ledger, so this test
 * is generated only by runGodAcquisitionGameTest and never resets that ledger.
 * Public native admission, actual encounter ticks and Player.attack own the
 * positive result. The only synthetic reward events are explicitly negative
 * redeliveries of the already observed original death/drops after disk reload.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGodAcquisitionGameTests {
    public static final String PROPERTY = "huntersgates.godAcquisition";
    public static final String TEST = "huntersgates:god_native_acquisition";
    private static final String BATCH = "huntersgates_god_native_acquisition";
    private static final ResourceLocation DUNGEON = ResourceLocation.parse("slrdungeons:the_absolute_being");
    private static final ResourceLocation LAIR = ResourceLocation.parse("slrdungeons:the_absolute_being_lair");
    private static final ResourceLocation BOSS = ResourceLocation.parse("slrdungeons:that_which_made_them");
    private static final ResourceKey<Level> DESTINATION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.parse("sololeveling:dungeon_dimension_s"));
    private static final Path EVIDENCE = Path.of("god-acquisition-evidence.json");

    // Only the explicitly selected disposable fixture can arm this one-shot
    // callback. The test-only mixin is absent from the no-Society profile.
    private static Fixture generationRetention;

    public static void retainOriginalGeneratedLair(DatapackGateEntity originalGate,
            NativeExpansionDepositContext.Binding before, ServerLevel level, ResourceLocation dungeonId,
            Collection<ServerPlayer> entrants, DungeonRuntimeGenerator.GenerationResult generation) {
        var fixture = generationRetention;
        if (fixture == null || fixture.gate != originalGate || generation == null
                || !generation.success() || generation.instanceId() == null) return;
        // Consume the registration before force() can run existing chunk work.
        // A failure is rethrown by the fixture's original tick/close boundary.
        generationRetention = null;
        try { fixture.retainOriginalGeneratedLair(before, level, dungeonId, entrants, generation); }
        catch (RuntimeException failure) { fixture.generationRetentionFailure = failure; }
    }

    @GameTestGenerator
    public static Collection<TestFunction> actualGodAcquisition() {
        if (!Boolean.getBoolean(PROPERTY)) return List.of();
        return List.of(new TestFunction(BATCH, TEST, "huntersgates:empty", 12_000, 0, true,
                NativeSocietyGodAcquisitionGameTests::run));
    }

    @BeforeBatch(batch = BATCH)
    public static void prepareActualCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }

    @AfterBatch(batch = BATCH)
    public static void restoreActualCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }

    private static void run(GameTestHelper helper) {
        Fixture[] current = {null};
        boolean[] closed = {false};
        long started = System.nanoTime();
        Runnable close = () -> {
            if (closed[0]) return;
            closed[0] = true;
            if (current[0] != null) current[0].close();
        };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                helper.assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(180),
                        "Genuine God acquisition stays within its finite wall-clock bound; "
                                + (current[0] == null ? "preparing capital" : current[0].status()));
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper);
                    current[0].prepare();
                } else if (current[0].tick()) {
                    close.run();
                    helper.succeed();
                }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Genuine God acquisition failed", failure);
            }
        });
    }

    static class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final ServerLevel home;
        final Map<BlockPos, BlockState> floor = new LinkedHashMap<>();
        final Map<Long, Boolean> tickets = new LinkedHashMap<>();
        final List<Runnable> cleanup = new ArrayList<>();
        final List<ItemEntity> originalDrops = new ArrayList<>();
        final Set<LivingEntity> originalNativeBosses = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        record NativeBossJoinObservation(boolean loadedFromDisk, boolean spawnExactFrame) {}
        final Map<LivingEntity, NativeBossJoinObservation> nativeBossFirstJoins = new java.util.IdentityHashMap<>();
        boolean nativeBossJoinObservationOverflow, nativeBossJoinObservationUnavailable;
        NativeSocietyGateRightsGameTests.Fixture civic;
        TestHunters hunter;
        Connection connection;
        ServerLevel dungeon;
        DatapackGateEntity gate;
        DungeonInstanceSavedData.Instance instance;
        DungeonInstanceSavedData.PlacedRoom lair;
        record RetainedGenerationLair(UUID instanceId, long seed, String roomId, String structureId,
                int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}
        RetainedGenerationLair retainedGenerationLair;
        RuntimeException generationRetentionFailure;
        DungeonInstanceSavedData.EncounterState encounter;
        DungeonInstanceSavedData.EncounterMarker marker;
        LivingEntity boss;
        LivingDeathEvent observedDeath;
        LivingDropsEvent observedDrops;
        Consumer<LivingDamageEvent.Post> damageListener;
        Consumer<LivingDeathEvent> deathListener;
        Consumer<LivingDropsEvent> dropsListener;
        Consumer<AttackEntityEvent> attackListener;
        Consumer<LivingIncomingDamageEvent> incomingListener;
        Consumer<EntityJoinLevelEvent> spawnListener;
        ItemStack originalCore;
        UUID runId;
        int stage, nativeHits, attacks, realDeaths, realDrops, attackEvents, canceledAttacks, incomingEvents, canceledIncoming;
        double damage, initialBossHealth, initialBossMaxHealth, lastAttackAttribute;
        long startedTick, stageTick, soloPower, soloRequirement, lastAttack = Long.MIN_VALUE;
        boolean closed, nativeDropJoined, ordinaryMeleeRefused, entryAcknowledged;

        Fixture(GameTestHelper helper) {
            this.helper = helper; home = helper.getLevel(); server = home.getServer();
        }

        void prepare() throws Exception {
            helper.assertTrue(Boolean.getBoolean(runProperty())
                            && Path.of("").toAbsolutePath().getFileName().toString().equals(runDirectory())
                            && !Files.exists(evidenceFile()),
                    "The genuine acquisition requires its explicit fresh disposable run, with no old evidence");
            runId = UUID.fromString(Files.readString(Path.of("fresh-world.marker")).strip());
            var unique = UniqueAegisLedger.get(server);
            helper.assertTrue(unique.healthy() && !unique.discovered() && !unique.issued()
                            && ExceptionalCrystalLedger.get(server).healthy() && ExceptionalCrystalLedger.get(server).size() == 0
                            && ExceptionalTreasureLedger.get(server).healthy() && ExceptionalTreasureLedger.get(server).size() == 0
                            && GateDepositLedger.get(server).healthy() && GateDepositLedger.get(server).size() == 0,
                    "A fresh world has no Aegis discovery, exceptional roll or native ore receipt; never reset a consumed ledger");
            NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
            civic = new NativeSocietyGateRightsGameTests.Fixture(helper);
            hunter = civic.player(true);
            // Controlled entrant only. The boss retains its original native
            // health, mitigation, AI and drops. This is acquisition proof, not
            // a claim about beating God difficulty with these fixture stats.
            hunter.player.getAbilities().invulnerable = true;
            civic.online(hunter.player);
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = -1; y <= 3; y++) {
                var position = civic.fixtureOrigin.offset(x, y, z);
                floor.put(position, home.getBlockState(position));
                home.setBlock(position, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            home.addNewPlayer(hunter.player);
            connection = hunter.player.connection.getConnection();
            connection.setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    RegistryFriendlyByteBuf.decorator(server.registryAccess(), hunter.player.connection.getConnectionType())),
                    hunter.player.connection);
            helper.assertTrue(connection.isConnected() && connection.getPacketListener() == hunter.player.connection,
                    "A real native game-protocol connection drives the complete player tick");
            server.getConnection().getConnections().add(connection);
            dungeon = nativeDungeonLevel();
            booleanRule(home, SololevelingModGameRules.SOLO_LEVELING_STORY_MODE, false);
            booleanRule(dungeon, SlrGameRules.DUNGEONS, true);
            booleanRule(dungeon, SlrGameRules.GOLDEN_GATES, false);
            booleanRule(dungeon, SlrGameRules.SURPRISE_RED_GATES, false);
            helper.assertTrue(dungeon.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT),
                    "Native mob loot remains enabled");
            SoloCraftCompat.raiseLicence(hunter.player, DungeonRank.S);
            var stats = hunter.state();
            stats.Level = 350; stats.prevLevel = 350;
            stats.Strength = 3000; stats.Vitality = 3000; stats.Intelligence = 3000;
            stats.Speed = 3000; stats.perception = 3000; stats.golds = 1_000_000;
            stats.syncPlayerVariables(hunter.player);
            helper.assertTrue(GateEntryManager.playerRankScore(hunter.player) == 6
                            && !hunter.player.isCreative() && !hunter.player.isSpectator()
                            && !hunter.player.getAbilities().instabuild,
                    "The controlled entrant uses the real S licence ceiling and survival admission");
            hunter.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
            var position = civic.fixtureOrigin.offset(1, 0, 0);
            helper.assertTrue(home.getEntitiesOfClass(DatapackGateEntity.class, new AABB(position).inflate(8)).isEmpty(),
                    "The fresh bounded gate site contains no prior native gate");
            helper.assertTrue(GateOpener.openAt(home, position, 0, DUNGEON, DungeonRank.GOD),
                    "The real Expansion public opener creates the God pilot gate");
            var gates = home.getEntitiesOfClass(DatapackGateEntity.class, new AABB(position).inflate(8));
            helper.assertTrue(gates.size() == 1, "Exactly one actual God gate opened");
            gate = gates.getFirst(); civic.gates.add(gate);
            helper.assertTrue(NativeExpansionDepositContext.resolve(gate)
                            .filter(value -> value.pilot().threat() == 9 && value.pilot().dungeon().equals(DUNGEON)).isPresent(),
                    "The original native gate resolves to the actual God upper-deposit pilot");
            civic.near(hunter.player, gate);
            startedTick = stageTick = home.getGameTime();
            beforeEntry();
            observe();
            helper.assertTrue(generationRetention == null && server.isSameThread() && !closed,
                    "Only this exact fresh acquisition fixture registers original-lair retention");
            generationRetention = this;
        }

        void retainOriginalGeneratedLair(NativeExpansionDepositContext.Binding before, ServerLevel level,
                ResourceLocation dungeonId, Collection<ServerPlayer> entrants,
                DungeonRuntimeGenerator.GenerationResult generation) {
            helper.assertTrue(!closed && server.isSameThread() && level == dungeon && level.getServer() == server
                            && gate.level() == home && !gate.isRemoved() && dungeonId.equals(DUNGEON)
                            && level.dimension().equals(DESTINATION) && before != null
                            && before.gateId().equals(gate.getUUID()) && before.pilot().dungeon().equals(DUNGEON)
                            && before.pilot().threat() == 9 && before.destination().equals(DESTINATION)
                            && entrants != null && entrants.size() == 1 && entrants.iterator().next() == hunter.player
                            && hunter.player.getServer() == server,
                    "Original-lair retention belongs only to this exact native gate, server, dungeon and entrant");
            var generated = DungeonInstanceSavedData.get(server).getInstance(generation.instanceId()).orElseThrow();
            helper.assertTrue(retainedGenerationLair == null && NativeGateDepositContext.matchesGeneration(generated, generation)
                            && generated.dungeonId().equals(DUNGEON) && generated.dimension().equals(DESTINATION)
                            && generated.participants().equals(Set.of(hunter.player.getUUID())),
                    "Original-lair retention uses this successful native generation record exactly once");
            var definition = DungeonDataManager.snapshot().room(LAIR).orElseThrow();
            var rooms = generated.rooms().stream().filter(room -> room.roomId().equals(LAIR.toString())
                    && room.structureId().equals(definition.structure())).toList();
            helper.assertTrue(rooms.size() == 1 && definition.role().name().equalsIgnoreCase("boss"),
                    "Early retention selects the same single original authored God boss room");
            var room = rooms.getFirst();
            int minX = room.bounds().min().getX() >> 4, maxX = room.bounds().max().getX() >> 4;
            int minZ = room.bounds().min().getZ() >> 4, maxZ = room.bounds().max().getZ() >> 4;
            long count = ((long) maxX - minX + 1) * ((long) maxZ - minZ + 1);
            helper.assertTrue(minX <= maxX && minZ <= maxZ && count > 0 && count <= 16,
                    "Early retention stays inside the original sixteen-chunk authored-room bound");
            // Same map, force method, prior-state ownership and eventual close.
            // Do not assign the later stage2 instance/lair/encounter fields.
            for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) force(x, z);
            retainedGenerationLair = new RetainedGenerationLair(generation.instanceId(), generation.seed(),
                    room.roomId().toString(), room.structureId().toString(), room.bounds().min().getX(), room.bounds().min().getY(),
                    room.bounds().min().getZ(), room.bounds().max().getX(), room.bounds().max().getY(), room.bounds().max().getZ());
            observeOriginalLairRetention(before, generation, generated, room, minX, maxX, minZ, maxZ);
        }

        void observeOriginalLairRetention(NativeExpansionDepositContext.Binding before,
                DungeonRuntimeGenerator.GenerationResult generation, DungeonInstanceSavedData.Instance generated,
                DungeonInstanceSavedData.PlacedRoom room, int minX, int maxX, int minZ, int maxZ) {
            try {
                var chunks = new ArrayList<Map<String, Object>>();
                for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
                    long key = ChunkPos.asLong(x, z);
                    chunks.add(Map.of("x", x, "z", z, "prior_forced", tickets.get(key)));
                }
                var originals = new ArrayList<Map<String, Object>>();
                for (var original : originalNativeBosses) {
                    if (originals.size() == 8) break;
                    var removal = original.getRemovalReason();
                    originals.add(Map.of("uuid", original.getStringUUID(), "tick_count", original.tickCount,
                            "removed", original.isRemoved(), "removal_reason", removal == null ? "none" : removal.name(),
                            "same_dungeon_object", original.level() == dungeon));
                }
                var row = new LinkedHashMap<String, Object>();
                row.put("schema", 1); row.put("event", "original_successful_generation_callback_tail");
                row.put("scope", "Same authored lair pinned through original force(); held references only; no boss lookup or substitute acceptance");
                row.put("fresh_world_run", runId.toString()); row.put("fixture_property", runProperty());
                row.put("gate_uuid", gate.getStringUUID()); row.put("binding_gate_uuid", before.gateId().toString());
                row.put("entrant_uuid", hunter.player.getStringUUID()); row.put("instance_uuid", generated.id().toString());
                row.put("generation_instance_uuid", generation.instanceId().toString());
                row.put("dimension", dungeon.dimension().location().toString()); row.put("dungeon", generated.dungeonId().toString());
                row.put("held_context", Map.of("same_gate", true, "same_server", true, "same_dungeon", true,
                        "same_entrant", true, "matching_generation_record", true));
                row.put("fixture_stage", stage); row.put("cached_started_tick", startedTick); row.put("cached_stage_tick", stageTick);
                row.put("original_lair_min", List.of(room.bounds().min().getX(), room.bounds().min().getY(), room.bounds().min().getZ()));
                row.put("original_lair_max", List.of(room.bounds().max().getX(), room.bounds().max().getY(), room.bounds().max().getZ()));
                row.put("selected_chunks", chunks); row.put("all_fixture_ticket_count", tickets.size());
                row.put("original_spawn_observer_count", originalNativeBosses.size()); row.put("held_original_spawns", originals);
                row.put("held_original_spawns_omitted", Math.max(0, originalNativeBosses.size() - originals.size()));
                String json = new GsonBuilder().setPrettyPrinting().create().toJson(row);
                if (json.length() > 8192 || json.lines().anyMatch(line -> line.length() > 512)) {
                    LogUtils.getLogger().warn("HG_GOD_ORIGINAL_LAIR_RETENTION_UNAVAILABLE payload_bound"); return;
                }
                LogUtils.getLogger().info("HG_GOD_ORIGINAL_LAIR_RETAINED {}", json);
            } catch (RuntimeException unavailable) {
                LogUtils.getLogger().warn("HG_GOD_ORIGINAL_LAIR_RETENTION_UNAVAILABLE observation_failed");
            }
        }

        String runProperty(){return PROPERTY;}
        String runDirectory(){return "gametest-god-acquisition";}
        Path evidenceFile(){return EVIDENCE;}
        void beforeEntry() throws Exception {}
        void confirmEntry(){GateEntryManager.handleAction(hunter.player,gate.getStringUUID(),"solo");}
        boolean readyForBoss(){return true;}
        boolean moveToEncounter(Vec3 position)throws Exception {move(position);return true;}
        LivingEntity damageActor(){return hunter.player;}
        UUID finder(){return hunter.player.getUUID();}
        net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> attackType(){return DamageTypes.PLAYER_ATTACK;}
        boolean nativeAttackFrame(StackWalker.StackFrame frame){
            return frame.getClassName().equals(Player.class.getName())&&frame.getMethodName().equals("attack");
        }

        void observe() {
            spawnListener = event -> {
                if (event.getLevel() != dungeon || !(event.getEntity() instanceof LivingEntity body)
                        || !BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).equals(BOSS)) return;
                boolean originalSpawn = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                        frame.getClassName().equals(DungeonMobLevelAdapter.class.getName()) && frame.getMethodName().equals("spawnExact")));
                if (originalSpawn) {
                    helper.assertTrue(originalNativeBosses.size() < 8, "The passive original-boss observer is finite");
                    originalNativeBosses.add(body);
                }
                // Observe only this existing event's scalar provenance. Native
                // UUID admission happens after the event; this is not a grant.
                try {
                    if (!nativeBossFirstJoins.containsKey(body)) {
                        if (nativeBossFirstJoins.size() < 8)
                            nativeBossFirstJoins.put(body, new NativeBossJoinObservation(event.loadedFromDisk(), originalSpawn));
                        else nativeBossJoinObservationOverflow = true;
                    }
                } catch (RuntimeException unavailable) {
                    nativeBossJoinObservationUnavailable = true;
                }
            };
            attackListener = event -> {
                if (event.getEntity() == hunter.player && event.getTarget() == boss) {
                    attackEvents++; if (event.isCanceled()) canceledAttacks++;
                }
            };
            incomingListener = event -> {
                NativeCoreDamageObservation.incoming(event);
                if (event.getEntity() == boss && event.getSource().getEntity() == damageActor()) {
                    incomingEvents++; if (event.isCanceled()) canceledIncoming++;
                }
            };
            damageListener = event -> {
                NativeCoreDamageObservation.damagePost(event);
                if (event.getEntity() != boss || event.getSource().getEntity() != damageActor()
                        || event.getSource().getDirectEntity() != damageActor() || !event.getSource().is(attackType())
                        || event.getNewDamage() <= 0) return;
                boolean nativeAttack = StackWalker.getInstance().walk(frames -> frames.anyMatch(this::nativeAttackFrame));
                if (nativeAttack) {
                    nativeHits++; damage += event.getNewDamage();
                    lastAttackAttribute = damageActor().getAttributeValue(Attributes.ATTACK_DAMAGE);
                }
            };
            deathListener = event -> {
                if (event.getEntity() != boss || event.getSource().getEntity() != damageActor()
                        || !event.getSource().is(attackType())) return;
                realDeaths++; observedDeath = event;
                helper.assertTrue(encounter.activated() && !encounter.completed() && encounter.trackedMobs().contains(boss.getUUID())
                                && lair.bounds().contains(boss.blockPosition()) && lair.bounds().contains(marker.position())
                                && instance.participants().contains(hunter.player.getUUID()) && !instance.completed(),
                        "The original tracked boss dies inside its actual active lair encounter before native completion");
            };
            dropsListener = event -> {
                if (event.getEntity() != boss || event.getSource().getEntity() != damageActor()
                        || !event.getSource().is(attackType())) return;
                realDrops++; observedDrops = event; originalDrops.addAll(event.getDrops());
            };
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, damageListener);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, spawnListener);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, AttackEntityEvent.class, attackListener);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, incomingListener);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingDeathEvent.class, deathListener);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDropsEvent.class, dropsListener);
        }

        void observeFailedEntrantGuard() {}

        boolean tick() throws Exception {
            boolean originalEntrantAccepted = hunter.player.isAlive() && !hunter.player.isRemoved()
                            && server.getPlayerList().getPlayer(hunter.player.getUUID()) == hunter.player
                            && connection.isConnected();
            String originalEntrantMessage = "The exact registered survival entrant remains connected: " + status();
            if (!originalEntrantAccepted) observeFailedEntrantGuard();
            helper.assertTrue(originalEntrantAccepted, originalEntrantMessage);
            long now = home.getGameTime();
            if (now % 100 == 0) LogUtils.getLogger().info("HG_GOD_ACQUISITION_PROGRESS {}", status());
            if (stage == 0) {
                if (now - stageTick < 10) return false;
                helper.assertTrue(RankAccess.check(hunter.player, DungeonRank.GOD, gate) == null,
                        "The real Expansion rank policy accepts the actual S-licensed entrant");
                var snapshot = GateEntryManager.buildSnapshot(hunter.player, gate, "");
                soloPower = snapshot.getLong("hunterPower"); soloRequirement = snapshot.getLong("soloPowerRequirement");
                helper.assertTrue(snapshot.getInt("gateRank") == 9 && snapshot.getInt("hunterRankScore") == 6
                                && snapshot.getString("gateKey").equals(gate.getStringUUID()) && snapshot.getBoolean("soloAllowed")
                                && soloRequirement > 0 && soloPower >= soloRequirement,
                        "The real native solo-power assessment authorizes God without a permit bypass: " + snapshot);
                DatapackDungeonGateHandler.enter(hunter.player, gate);
                helper.assertTrue(!DatapackDungeonGateHandler.isGenerated(gate)
                                && !hunter.player.getPersistentData().hasUUID("hs_active_gate"),
                        "The real initial interaction opens confirmation without generating or granting entry");
                stage = 1; stageTick = now; return false;
            }
            if (stage == 1) {
                if (now - stageTick < 5) return false;
                confirmEntry();
                helper.assertTrue(hunter.player.getPersistentData().hasUUID("hs_active_gate")
                                && hunter.player.getPersistentData().getUUID("hs_active_gate").equals(gate.getUUID())
                                && hunter.player.getPersistentData().getInt("hs_active_gate_rank") == 9,
                        "The actual native confirmation commits this original God gate");
                stage = 2; stageTick = now; return false;
            }
            if (stage == 2) {
                helper.assertTrue(now - stageTick < 1800, "Actual God generation/entry must finish: " + status());
                if (generationRetentionFailure != null) throw generationRetentionFailure;
                if (hunter.player.serverLevel() != dungeon || !DatapackDungeonGateHandler.isGenerated(gate)
                        || !hunter.player.getPersistentData().getBoolean("hs_active_gate_entered")) return false;
                if(!entryAcknowledged){SanctuaryRecoveryControls.acknowledgeTravel(helper,hunter.player);entryAcknowledged=true;}
                var id = UUID.fromString(hunter.player.getPersistentData().getString("slr_dungeon_instance"));
                instance = DungeonInstanceSavedData.get(server).getInstance(id).orElseThrow();
                helper.assertTrue(instance.dungeonId().equals(DUNGEON) && instance.dimension().equals(DESTINATION)
                                && !instance.completed() && instance.participants().equals(Set.of(hunter.player.getUUID()))
                                && id.toString().equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))
                                && DungeonInstanceSavedData.get(server).listInstances().size() == 1,
                        "The real God gate generates one fresh native instance and admits exactly its authorized participant");
                var deposits = GateDepositLedger.get(server);
                helper.assertTrue(deposits.healthy() && deposits.size() == 1 && deposits.receipt(id)
                                .filter(value -> value.nativeThreat() == 9 && value.plannedBlocks() == GateDepositPlan.count(9)
                                        && value.dimension().equals(DESTINATION.location().toString())).isPresent()
                                && deposits.confirmedPlacements(id).filter(values -> values.size() == GateDepositPlan.count(9)).isPresent(),
                        "Native generation itself produces one complete genuine God ore-allocation witness");
                if(!readyForBoss())return false;
                var definition = DungeonDataManager.snapshot().room(LAIR).orElseThrow();
                var rooms = instance.rooms().stream().filter(room -> room.roomId().equals(LAIR.toString())
                        && room.structureId().equals(definition.structure())).toList();
                helper.assertTrue(rooms.size() == 1 && definition.role().name().equalsIgnoreCase("boss"),
                        "Native generation placed the original authored God boss room exactly once");
                lair = rooms.getFirst();
                helper.assertTrue(retainedGenerationLair != null
                                && retainedGenerationLair.instanceId().equals(instance.id()) && retainedGenerationLair.seed() == instance.seed()
                                && retainedGenerationLair.roomId().equals(lair.roomId().toString())
                                && retainedGenerationLair.structureId().equals(lair.structureId().toString())
                                && retainedGenerationLair.minX() == lair.bounds().min().getX() && retainedGenerationLair.minY() == lair.bounds().min().getY()
                                && retainedGenerationLair.minZ() == lair.bounds().min().getZ() && retainedGenerationLair.maxX() == lair.bounds().max().getX()
                                && retainedGenerationLair.maxY() == lair.bounds().max().getY() && retainedGenerationLair.maxZ() == lair.bounds().max().getZ(),
                        "Later native room resolution matches the exact successful-generation identity and authored lair footprint");
                var encounters = instance.encounters().stream().filter(value -> value.boss()
                        && value.markers().stream().anyMatch(valueMarker -> lair.bounds().contains(valueMarker.position()))).toList();
                helper.assertTrue(encounters.size() == 1, "The original God lair owns exactly one native boss encounter");
                encounter = encounters.getFirst();
                helper.assertTrue(encounter.markers().size() == 1 && !encounter.completed(),
                        "The original generated boss marker remains unfinished; native loaded-chunk ticks may already have activated it");
                marker = encounter.markers().getFirst();
                // The pinned runtime uses playerEntered for explicit trigger
                // bounds, otherwise markerChunksLoaded. God has no trigger
                // bounds: loading its original marker's room is the native
                // activation condition. Never add an invented trigger.
                for (int x = lair.bounds().min().getX() >> 4; x <= lair.bounds().max().getX() >> 4; x++)
                    for (int z = lair.bounds().min().getZ() >> 4; z <= lair.bounds().max().getZ() >> 4; z++) force(x, z);
                var target = encounter.triggerBounds().map(NativeSocietyGodAcquisitionGameTests::center)
                        .orElseGet(() -> center(lair.bounds()));
                if(!moveToEncounter(Vec3.atBottomCenterOf(target)))return false;
                stage = 3; stageTick = now; return false;
            }
            if (stage == 3) {
                helper.assertTrue(now - stageTick < 400, "Native encounter activation must spawn the tracked original boss: " + status());
                if (!encounter.activated() || encounter.trackedMobs().isEmpty()) return false;
                helper.assertTrue(encounter.trackedMobs().size() == 1, "The native boss wave creates exactly one tracked body");
                var body = dungeon.getEntity(encounter.trackedMobs().iterator().next());
                if (body == null) return false;
                helper.assertTrue(body instanceof LivingEntity && BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).equals(BOSS),
                        "The original native God mob pool spawns That Which Made Them");
                boss = (LivingEntity) body;
                var tag = boss.getPersistentData();
                boolean originalNativeSpawnAccepted = originalNativeBosses.contains(boss) && tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                                && tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG).equals(instance.id().toString())
                                && tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG).equals(encounter.key())
                                && tag.getString(DungeonMobLevelAdapter.MARKER_TAG).equals(marker.id())
                                && lair.bounds().contains(boss.blockPosition()) && boss.isAlive()
                                && boss.getHealth() == boss.getMaxHealth();
                try {
                    if (!originalNativeSpawnAccepted) observeFailedNativeSpawnGuard(tag, now, stageTick);
                } finally {
                    // A diagnostic failure must never replace this original refusal.
                    helper.assertTrue(originalNativeSpawnAccepted,
                            "The untouched native spawn carries its original instance/encounter/marker provenance and full health");
                }
                initialBossHealth = boss.getHealth(); initialBossMaxHealth = boss.getMaxHealth();
                helper.assertTrue(initialBossHealth > 20 && !UniqueAegisLedger.get(server).discovered()
                                && ExceptionalCrystalLedger.get(server).available(instance.id())
                                && ExceptionalTreasureLedger.get(server).available(instance.id()),
                        "No reward or exceptional receipt exists before any real boss damage");
                stage = 4; stageTick = now; return false;
            }
            if (stage == 4) {
                if (!boss.isAlive()) {
                    verifyDeathAndDrops(); stage = 5; stageTick = now; return false;
                }
                fight(now);
                return false;
            }
            if (stage == 5) return afterDrops(now);
            throw new IllegalStateException("Unexpected genuine acquisition stage " + stage);
        }

        void observeFailedNativeSpawnGuard(CompoundTag tag, long now, long originalStageTick) {
            try {
                // Failure-only post-predicate observations from the same held
                // objects. No preassignment combat counter establishes health.
                var body = boss;
                var expectedInstance = instance.id().toString();
                var expectedEncounter = encounter.key();
                var expectedMarker = marker.id();
                var bounds = lair.bounds();
                var markerPosition = marker.position();
                boolean originalObjectObserved = originalNativeBosses.contains(body);
                boolean runtimeSpawn = tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG);
                var observedInstance = tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG);
                var observedEncounter = tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG);
                var observedMarker = tag.getString(DungeonMobLevelAdapter.MARKER_TAG);
                var position = body.position();
                var block = body.blockPosition();
                boolean alive = body.isAlive();
                float health = body.getHealth(), maximum = body.getMaxHealth();
                var removal = body.getRemovalReason();
                var row = new LinkedHashMap<String, Object>();
                row.put("schema", 1); row.put("status", "diagnostic_only_original_guard_failed");
                row.put("scope", "Post-predicate scalar snapshot of existing original boss references; no world lookup");
                row.put("frozen_original_guard_pass", false);
                row.put("snapshot_conjuncts", Map.of(
                        "observed_original_object", originalObjectObserved, "runtime_spawn_tag", runtimeSpawn,
                        "instance_matches", observedInstance.equals(expectedInstance),
                        "encounter_matches", observedEncounter.equals(expectedEncounter),
                        "marker_matches", observedMarker.equals(expectedMarker),
                        "inside_original_lair", bounds.contains(block), "alive", alive, "full_health", health == maximum));
                row.put("cached_home_game_time", now); row.put("original_stage_tick", originalStageTick);
                row.put("stage_elapsed_native_ticks", now - originalStageTick); row.put("fixture_stage", stage);
                row.put("boss_uuid", body.getStringUUID()); row.put("boss_tick_count", body.tickCount);
                row.put("boss_position", List.of(position.x, position.y, position.z));
                row.put("boss_block_position", List.of(block.getX(), block.getY(), block.getZ()));
                row.put("boss_health", Float.isFinite(health) ? (Object) health : Float.toString(health));
                row.put("boss_max_health", Float.isFinite(maximum) ? (Object) maximum : Float.toString(maximum));
                row.put("boss_removed", body.isRemoved());
                row.put("boss_removal_reason", removal == null ? "none" : removal.name());
                row.put("original_spawn_observer_count", originalNativeBosses.size());
                row.put("first_join_observation_scope", "Passive event facts before UUID admission; not committed registration");
                row.put("first_join_observation_limit", 8);
                row.put("first_join_observation_overflow", nativeBossJoinObservationOverflow);
                row.put("first_join_observation_unavailable", nativeBossJoinObservationUnavailable);
                var selectedJoin = nativeBossFirstJoins.get(body);
                row.put("selected_first_observed_join", selectedJoin == null ? Map.of() : selectedJoin);
                var originals = new ArrayList<Map<String, Object>>();
                for (var original : originalNativeBosses) {
                    // This set already has an enforced eight-member bound.
                    // Read only its held objects; do not resolve them in a level.
                    var originalTag = original.getPersistentData();
                    var originalPosition = original.position();
                    var originalRemoval = original.getRemovalReason();
                    float originalHealth = original.getHealth(), originalMaximum = original.getMaxHealth();
                    var originalJoin = nativeBossFirstJoins.get(original);
                    var member = new LinkedHashMap<String, Object>();
                    member.put("uuid", original.getStringUUID());
                    member.put("same_object_as_selected", original == body);
                    member.put("same_uuid_as_selected", original.getUUID().equals(body.getUUID()));
                    member.put("tick_count", original.tickCount); member.put("alive", original.isAlive());
                    member.put("removed", original.isRemoved());
                    member.put("removal_reason", originalRemoval == null ? "none" : originalRemoval.name());
                    member.put("position", List.of(originalPosition.x, originalPosition.y, originalPosition.z));
                    member.put("health", Float.isFinite(originalHealth) ? (Object) originalHealth : Float.toString(originalHealth));
                    member.put("max_health", Float.isFinite(originalMaximum) ? (Object) originalMaximum : Float.toString(originalMaximum));
                    member.put("runtime_spawn_tag", originalTag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG));
                    member.put("provenance", Map.of(
                            "instance", originalTag.getString(DungeonMobLevelAdapter.INSTANCE_TAG),
                            "encounter", originalTag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG),
                            "marker", originalTag.getString(DungeonMobLevelAdapter.MARKER_TAG)));
                    member.put("first_observed_join", originalJoin == null ? Map.of() : originalJoin);
                    originals.add(member);
                }
                row.put("held_original_spawn_members", originals);
                row.put("expected_provenance", Map.of("instance", expectedInstance,
                        "encounter", expectedEncounter, "marker", expectedMarker));
                row.put("observed_provenance", Map.of("instance", observedInstance,
                        "encounter", observedEncounter, "marker", observedMarker));
                row.put("original_lair_min", List.of(bounds.min().getX(), bounds.min().getY(), bounds.min().getZ()));
                row.put("original_lair_max", List.of(bounds.max().getX(), bounds.max().getY(), bounds.max().getZ()));
                row.put("original_marker_position", List.of(markerPosition.getX(), markerPosition.getY(), markerPosition.getZ()));
                String json = new GsonBuilder().setPrettyPrinting().create().toJson(row);
                // Existing scrubbed collectors retain a 2 MiB tail and omit
                // lines over 1024 characters; keep this one snapshot smaller.
                if (json.length() > 8192 || json.lines().anyMatch(line -> line.length() > 512)) {
                    LogUtils.getLogger().warn("HG_GOD_NATIVE_SPAWN_GUARD_UNAVAILABLE payload_bound"); return;
                }
                LogUtils.getLogger().info("HG_GOD_NATIVE_SPAWN_GUARD {}", json);
            } catch (RuntimeException unavailable) {
                LogUtils.getLogger().warn("HG_GOD_NATIVE_SPAWN_GUARD_UNAVAILABLE observation_failed");
            }
        }

        void fight(long now) throws Exception {
            helper.assertTrue(now - stageTick < 8000 && attacks < 400,
                    "Real native attacks must defeat the untouched finite boss: " + status());
            helper.assertTrue(lair.bounds().contains(boss.blockPosition()) && encounter.trackedMobs().contains(boss.getUUID()),
                    "The original boss remains inside its generated lair and native encounter");
            if (!ordinaryMeleeRefused) {
                // Observe the real native protection decision. A naturally
                // opened Divine Altar window is allowed to expire on its
                // own; neither its timer nor the boss state is modified.
                var protection = GodDominion.refusalKey((DungeonMobEntity) boss,
                        hunter.player.damageSources().playerAttack(hunter.player), SlrWorlds.inADungeon(boss),
                        MonarchIdentity.complete(hunter.player), DivineAltars.isOpen(boss));
                if (protection != GodDominion.DivineKey.REFUSED) return;
            }
            if (lastAttack != Long.MIN_VALUE && now - lastAttack < 20) return;
            var approach = attackPosition();
            move(approach);
            helper.assertTrue(hunter.player.canInteractWithEntity(boss, 0) && hunter.player.hasLineOfSight(boss)
                            && lair.bounds().contains(hunter.player.blockPosition()),
                    "Every actual player attack has ordinary native reach and line of sight inside the original room");
            lastAttack = now; attacks++;
            hunter.player.attack(boss);
            if (!ordinaryMeleeRefused) {
                helper.assertTrue(hunter.player.getMainHandItem().is(Items.NETHERITE_SWORD)
                                && dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE) && GodDominion.isDivine(boss)
                                && attackEvents == 1 && canceledAttacks == 0 && incomingEvents == 0
                                && nativeHits == 0 && damage == 0 && boss.getHealth() == initialBossHealth
                                && !UniqueAegisLedger.get(server).discovered(),
                        "The original native God dominion refuses ordinary netherite melee before incoming damage, with protection unchanged");
                ordinaryMeleeRefused = true;
                // Legitimate native prerequisite, explicitly provisioned
                // for this acquisition fixture. This is neither loot from
                // the test nor a change to the boss's divine protection.
                hunter.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DIVINE_BLADE.get()));
                helper.assertTrue(GodDominion.wieldsDivineBlade(hunter.player.damageSources().playerAttack(hunter.player))
                                && dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE),
                        "The exact original native Divine Blade satisfies the donor's existing combat prerequisite");
            }
        }

        boolean afterDrops(long now) throws Exception {
            for (var drop : originalDrops) if (drop.getItem().is(ArtifactContent.AEGIS_CORE.get())
                    && dungeon.getEntity(drop.getUUID()) == drop) nativeDropJoined = true;
            if (now - stageTick < 12) return false; // Honor the native pickup delay.
            var coreDrop = originalDrops.stream().filter(value -> value.getItem().is(ArtifactContent.AEGIS_CORE.get()))
                    .findFirst().orElseThrow();
            if (!coreDrop.isRemoved()) {
                move(coreDrop.position());
                coreDrop.playerTouch(hunter.player); // Actual inventory pickup, no stack grant.
            }
            helper.assertTrue(nativeDropJoined && coreDrop.isRemoved()
                            && hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get()) == 1,
                    "The original native core ItemEntity joined the actual level and was picked up exactly once after its delay");
            var carried = carriedCore();
            helper.assertTrue(ItemStack.matches(carried, originalCore)
                            && NativeAegisDiscovery.authentic(UniqueAegisLedger.get(server).discovery().orElseThrow(),
                                    hunter.player.getUUID(), carried),
                    "Actual pickup retains the authentic world identity, original finder and original core token");
            reloadAndRejectReplay();
            writeEvidence();
            return true;
        }

        void verifyDeathAndDrops() {
            helper.assertTrue(nativeHits > 0 && damage > 0 && attacks > 0 && realDeaths == 1 && realDrops == 1
                            && observedDeath != null && observedDrops != null && !observedDeath.isCanceled()
                            && !observedDrops.isCanceled() && boss.isDeadOrDying() && ordinaryMeleeRefused
                            && incomingEvents > 0 && dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE),
                    "Real native attributed attack damage kills the original native boss and produces exactly one real death/drop event: " + status());
            var discovery = UniqueAegisLedger.get(server).discovery().orElseThrow();
            helper.assertTrue(discovery.finder().equals(finder()) && discovery.instance().equals(instance.id())
                            && discovery.encounter().equals(encounter.key()) && discovery.marker().equals(marker.id())
                            && !UniqueAegisLedger.get(server).issued(),
                    "The actual boss death discovers the one-world core with exact native provenance, without issuing a restored artifact");
            var cores = originalDrops.stream().filter(value -> value.getItem().is(ArtifactContent.AEGIS_CORE.get())).toList();
            helper.assertTrue(cores.size() == 1 && cores.getFirst().getItem().getCount() == 1
                            && NativeAegisDiscovery.authentic(discovery, finder(), cores.getFirst().getItem()),
                    "The native drops pipeline contains exactly one authentic core");
            originalCore = cores.getFirst().getItem().copy();
            var crystals = ExceptionalCrystalLedger.get(server);
            var crystal = crystals.receipt(instance.id()).orElseThrow();
            var treasures = ExceptionalTreasureLedger.get(server);
            var treasure = treasures.receipt(instance.id()).orElseThrow();
            helper.assertTrue(crystals.size() == 1 && treasures.size() == 1
                            && crystal.seed() == instance.seed() && treasure.seed() == instance.seed()
                            && crystal.finder().equals(discovery.finder()) && treasure.finder().equals(discovery.finder())
                            && crystal.encounter().equals(discovery.encounter()) && treasure.encounter().equals(discovery.encounter())
                            && crystal.marker().equals(discovery.marker()) && treasure.marker().equals(discovery.marker()),
                    "Independent native exceptional rolls persist exactly once with the genuine discovery provenance");
            long omega = dropCount(RankedCrystalContent.OMEGA.item().get());
            long god = dropCount(RankedCrystalContent.GOD.item().get());
            helper.assertTrue(omega == (crystal.outcome() == ExceptionalCrystalRules.Outcome.OMEGA ? 1 : 0)
                            && god == (crystal.outcome() == ExceptionalCrystalRules.Outcome.GOD ? 1 : 0),
                    "Observed exceptional crystal drops match the unforced native result, including NONE: " + crystal.outcome());
            for (var entry : ExceptionalTreasureRules.table(treasure.tableVersion()))
                helper.assertTrue(dropCount(BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.id())))
                                == (entry.id().equals(treasure.outcome()) ? 1 : 0),
                        "Every exceptional treasure drop matches the single honest independent receipt, including NONE: " + entry.id());
            LogUtils.getLogger().info("HG_GOD_NATIVE_DEATH instance={} boss={} originalHealth={} hits={} damage={} core={} crystal={} treasure={}",
                    instance.id(), boss.getUUID(), initialBossHealth, nativeHits, damage, discovery.identity(),
                    crystal.outcome(), treasure.outcome().isBlank() ? "NONE" : treasure.outcome());
        }

        Vec3 attackPosition() {
            // Navigation is an explicit fixture control. Only the player moves;
            // the generated boss, room blocks, health and native AI are untouched.
            for (var offset : List.of(new Vec3(2.2, 0, 0), new Vec3(-2.2, 0, 0), new Vec3(0, 0, 2.2), new Vec3(0, 0, -2.2))) {
                Vec3 position = boss.position().add(offset);
                if (lair.bounds().contains(BlockPos.containing(position))
                        && dungeon.noCollision(hunter.player, hunter.player.getBoundingBox().move(position.subtract(hunter.player.position()))))
                    return position;
            }
            throw new IllegalStateException("No actual bounded native melee approach to God boss at " + boss.position());
        }

        void move(Vec3 position) throws Exception {
            hunter.player.connection.teleport(position.x, position.y, position.z, 0, 0);
            SanctuaryRecoveryControls.acknowledgeTravel(helper, hunter.player);
            hunter.player.setDeltaMovement(Vec3.ZERO);
        }

        long dropCount(net.minecraft.world.item.Item item) {
            return originalDrops.stream().filter(value -> value.getItem().is(item)).mapToLong(value -> value.getItem().getCount()).sum();
        }

        ItemStack carriedCore() {
            return hunter.player.getInventory().items.stream().filter(value -> value.is(ArtifactContent.AEGIS_CORE.get()))
                    .findFirst().orElseThrow();
        }

        void reloadAndRejectReplay() throws Exception {
            var uniqueBefore = UniqueAegisLedger.get(server);
            var crystalBefore = ExceptionalCrystalLedger.get(server);
            var treasureBefore = ExceptionalTreasureLedger.get(server);
            var depositBefore = GateDepositLedger.get(server);
            var discovery = uniqueBefore.discovery().orElseThrow();
            var crystal = crystalBefore.receipt(instance.id()).orElseThrow();
            var treasure = treasureBefore.receipt(instance.id()).orElseThrow();
            var inventory = new CompoundTag();
            inventory.put("inventory", hunter.player.getInventory().save(new ListTag()));
            var inventoryFile = Path.of("god-acquired-inventory.nbt");
            NbtIo.writeCompressed(inventory, inventoryFile);
            var diskInventory = NbtIo.readCompressed(inventoryFile, NbtAccounter.create(1_048_576));
            hunter.player.getInventory().load(diskInventory.getList("inventory", Tag.TAG_COMPOUND));
            helper.assertTrue(hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get()) == 1
                            && ItemStack.matches(originalCore, carriedCore()),
                    "The actually picked-up original core survives compressed native inventory NBT reload with every component");
            var storage = server.overworld().getDataStorage();
            storage.save();
            IOUtilities.waitUntilIOWorkerComplete();
            int version = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            var unique = UniqueAegisLedger.load(storage.readTagFromDisk(UniqueAegisLedger.NAME, null, version)
                    .getCompound("data"), server.registryAccess());
            var crystals = ExceptionalCrystalLedger.load(storage.readTagFromDisk(ExceptionalCrystalLedger.NAME, null, version)
                    .getCompound("data"), server.registryAccess());
            var treasures = ExceptionalTreasureLedger.load(storage.readTagFromDisk(ExceptionalTreasureLedger.NAME, null, version)
                    .getCompound("data"), server.registryAccess());
            var deposits = GateDepositLedger.load(storage.readTagFromDisk(GateDepositLedger.NAME, null, version)
                    .getCompound("data"), server.registryAccess());
            helper.assertTrue(unique.healthy() && unique != uniqueBefore && unique.discovery().filter(discovery::equals).isPresent()
                            && unique.discovered() && !unique.issued() && crystals.healthy() && crystals != crystalBefore
                            && crystals.receipt(instance.id()).filter(crystal::equals).isPresent() && !crystals.available(instance.id())
                            && treasures.healthy() && treasures != treasureBefore
                            && treasures.receipt(instance.id()).filter(treasure::equals).isPresent() && !treasures.available(instance.id())
                            && deposits.healthy() && deposits != depositBefore
                            && deposits.save(new CompoundTag(), server.registryAccess()).equals(depositBefore.save(new CompoundTag(), server.registryAccess())),
                    "Actual production SavedData files reload authentic discovery and both independent non-rerollable outcomes");
            storage.set(UniqueAegisLedger.NAME, unique);
            storage.set(ExceptionalCrystalLedger.NAME, crystals);
            storage.set(ExceptionalTreasureLedger.NAME, treasures);
            storage.set(GateDepositLedger.NAME, deposits);
            helper.assertTrue(UniqueAegisLedger.get(server) == unique && ExceptionalCrystalLedger.get(server) == crystals
                            && ExceptionalTreasureLedger.get(server) == treasures && GateDepositLedger.get(server) == deposits
                            && NativeAegisDiscovery.authentic(unique.discovery().orElseThrow(), hunter.player.getUUID(), carriedCore()),
                    "Production lookups now use the reloaded authority and authenticate the actually reloaded original inventory item");
            int oldDrops = observedDrops.getDrops().size();
            // Negative replay only: re-deliver the exact previously observed
            // original events to the public discovery handlers. No replacement
            // mob, forged tags, ledger mutation or reward invocation is used.
            NativeAegisDiscovery.beforeDeath(observedDeath);
            NativeAegisDiscovery.drops(observedDrops);
            NativeAegisDiscovery.drops(observedDrops);
            hunter.player.attack(boss); // Vanilla also refuses another real death from the dead original body.
            helper.assertTrue(realDeaths == 1 && realDrops == 1 && observedDrops.getDrops().size() == oldDrops
                            && unique.discovery().filter(discovery::equals).isPresent() && !unique.issued()
                            && crystals.size() == 1 && crystals.receipt(instance.id()).filter(crystal::equals).isPresent()
                            && treasures.size() == 1 && treasures.receipt(instance.id()).filter(treasure::equals).isPresent()
                            && hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get()) == 1,
                    "Re-delivery and a real attack retry cannot duplicate the unique core or reroll either saved exceptional outcome");
        }

        void writeEvidence() throws Exception {
            var discovery = UniqueAegisLedger.get(server).discovery().orElseThrow();
            var crystal = ExceptionalCrystalLedger.get(server).receipt(instance.id()).orElseThrow();
            var treasure = ExceptionalTreasureLedger.get(server).receipt(instance.id()).orElseThrow();
            var row = new LinkedHashMap<String, Object>();
            row.put("schema", 1); row.put("test", TEST); row.put("scope", "native_god_acquisition"); row.put("status", "pass");
            row.put("fresh_world_run", runId.toString()); row.put("world_directory", "gametest-god-acquisition");
            row.put("live_discovery", true); row.put("controlled_entrant", true); row.put("entrant_invulnerable", true);
            row.put("fixture_level", 350); row.put("fixture_stats", 3000); row.put("native_licence", 6); row.put("native_threat", 9);
            row.put("native_solo_power", soloPower); row.put("native_solo_requirement", soloRequirement);
            row.put("fixture_weapon", BuiltInRegistries.ITEM.getKey(ModItems.DIVINE_BLADE.get()).toString());
            row.put("fixture_weapon_preprovisioned", true); row.put("ordinary_melee_refused", ordinaryMeleeRefused);
            row.put("native_god_protection_unchanged", dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE));
            row.put("native_admission", true); row.put("native_generation", true); row.put("automatic_deposit_receipt", true);
            row.put("gate", gate.getStringUUID()); row.put("instance", instance.id().toString()); row.put("finder", hunter.player.getStringUUID());
            row.put("dungeon", DUNGEON.toString()); row.put("dimension", DESTINATION.location().toString());
            row.put("room", LAIR.toString()); row.put("encounter", encounter.key()); row.put("marker", marker.id());
            row.put("native_activation", encounter.triggerBounds().isPresent() ? "player_entered_bounds" : "loaded_marker_chunks");
            row.put("boss", boss.getStringUUID()); row.put("boss_type", BOSS.toString());
            row.put("boss_initial_health", initialBossHealth); row.put("boss_initial_max_health", initialBossMaxHealth);
            row.put("boss_health_unmodified", true); row.put("boss_ai_unmodified", true); row.put("native_player_attacks", attacks);
            row.put("original_native_spawn_observed", originalNativeBosses.contains(boss));
            row.put("native_damage_hits", nativeHits); row.put("native_damage", damage); row.put("native_attack_attribute", lastAttackAttribute);
            row.put("native_attack_events", attackEvents); row.put("native_attack_cancellations", canceledAttacks);
            row.put("native_incoming_events", incomingEvents); row.put("native_incoming_cancellations", canceledIncoming);
            row.put("actual_death_events", realDeaths); row.put("actual_drop_events", realDrops); row.put("core_drop_joined", nativeDropJoined);
            row.put("core_picked_up", true); row.put("core_identity", discovery.identity().toString()); row.put("core_count", 1);
            row.put("crystal_outcome", crystal.outcome().name()); row.put("crystal_receipts", ExceptionalCrystalLedger.get(server).size());
            row.put("treasure_outcome", treasure.outcome().isBlank() ? "NONE" : treasure.outcome());
            row.put("treasure_receipts", ExceptionalTreasureLedger.get(server).size()); row.put("forced_rng", false);
            row.put("compressed_inventory_reloaded", true); row.put("production_ledgers_reloaded_from_disk", true);
            row.put("reloaded_authority_installed", true); row.put("negative_original_event_redelivery", true); row.put("retry_no_duplicate", true);
            row.put("native_elapsed_ticks", home.getGameTime() - startedTick); row.put("fixture_loaded_chunks", tickets.size());
            row.put("inventory_sha256", sha256(Path.of("god-acquired-inventory.nbt")));
            var hashes = new LinkedHashMap<String, String>();
            for (String name : List.of(UniqueAegisLedger.NAME, ExceptionalCrystalLedger.NAME, ExceptionalTreasureLedger.NAME, GateDepositLedger.NAME))
                hashes.put(name, sha256(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(name + ".dat")));
            row.put("saved_data_sha256", hashes);
            Files.writeString(EVIDENCE, new GsonBuilder().setPrettyPrinting().create().toJson(row) + "\n");
            LogUtils.getLogger().info("HG_GOD_ACQUISITION_PASS {}", row);
        }

        String status() {
            return "stage=" + stage + " dimension=" + (hunter == null ? "none" : hunter.player.serverLevel().dimension().location())
                    + " generated=" + (gate != null && DatapackDungeonGateHandler.isGenerated(gate))
                    + " active=" + (hunter != null && hunter.player.getPersistentData().hasUUID("hs_active_gate"))
                    + " instance=" + (instance == null ? "none" : instance.id())
                    + " boss=" + (boss == null ? "none" : boss.getHealth() + "/" + boss.getMaxHealth())
                    + " attacks=" + attacks + " hits=" + nativeHits + " damage=" + damage
                    + " attackEvents=" + attackEvents + " canceledAttacks=" + canceledAttacks
                    + " incomingEvents=" + incomingEvents + " canceledIncoming=" + canceledIncoming;
        }

        void force(int x, int z) {
            long key = ChunkPos.asLong(x, z);
            if (tickets.containsKey(key)) return;
            helper.assertTrue(tickets.size() < 16, "God acquisition fixture is bounded to at most sixteen room chunks");
            tickets.put(key, dungeon.getForcedChunks().contains(key));
            dungeon.setChunkForced(x, z, true); dungeon.getChunk(x, z);
        }

        void booleanRule(ServerLevel level, GameRules.Key<GameRules.BooleanValue> key, boolean value) {
            boolean previous = level.getGameRules().getBoolean(key);
            level.getGameRules().getRule(key).set(value, server);
            cleanup.add(() -> level.getGameRules().getRule(key).set(previous, server));
        }

        ServerLevel nativeDungeonLevel() throws Exception {
            ServerLevel existing = server.getLevel(DESTINATION);
            if (existing != null) return existing;
            // Same native dimension construction used by accepted gate journeys:
            // GameTestServer's flat preset has no secondary LevelStem registry.
            LevelStem stem;
            try (var reader = server.getResourceManager().getResource(ResourceLocation.parse(
                    "sololeveling:dimension/dungeon_dimension_s.json")).orElseThrow().openAsReader()) {
                stem = LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()),
                        JsonParser.parseReader(reader)).getOrThrow();
            }
            var world = server.getWorldData();
            ServerLevel level = new ServerLevel(server, (Executor) field(server, "executor"),
                    (LevelStorageSource.LevelStorageAccess) field(server, "storageSource"),
                    new DerivedLevelData(world, world.overworldData()), DESTINATION, stem,
                    LoggerChunkProgressListener.createCompleted(), world.isDebugWorld(), BiomeManager.obfuscateSeed(world.worldGenOptions().seed()),
                    List.of(), false, home.getRandomSequences());
            @SuppressWarnings("unchecked") var levels = (Map<ResourceKey<Level>, ServerLevel>) field(server, "levels");
            cleanup.add(() -> {
                levels.remove(DESTINATION, level); server.markWorldsDirty();
                try { NeoForge.EVENT_BUS.post(new LevelEvent.Unload(level)); }
                finally { try { level.close(); } catch (java.io.IOException failure) { throw new IllegalStateException(failure); } }
            });
            levels.put(DESTINATION, level); server.markWorldsDirty();
            NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
            return level;
        }

        @Override public void close() {
            if (generationRetention == this) generationRetention = null;
            if (closed) return;
            closed = true;
            retainedGenerationLair = null; generationRetentionFailure = null;
            var failures = new ArrayList<Throwable>();
            if (damageListener != null) NeoForge.EVENT_BUS.unregister(damageListener);
            if (deathListener != null) NeoForge.EVENT_BUS.unregister(deathListener);
            if (dropsListener != null) NeoForge.EVENT_BUS.unregister(dropsListener);
            if (attackListener != null) NeoForge.EVENT_BUS.unregister(attackListener);
            if (incomingListener != null) NeoForge.EVENT_BUS.unregister(incomingListener);
            if (spawnListener != null) NeoForge.EVENT_BUS.unregister(spawnListener);
            if (connection != null) server.getConnection().getConnections().remove(connection);
            clean(failures, () -> { if (civic != null) civic.close(); });
            clean(failures, () -> {
                if (instance != null) {
                    for (var value : instance.encounters()) for (UUID id : List.copyOf(value.trackedMobs())) {
                        Entity body = dungeon.getEntity(id); if (body != null) body.discard();
                    }
                    DungeonInstanceSavedData.get(server).remove(instance.id());
                }
                for (var drop : originalDrops) if (!drop.isRemoved()) drop.discard();
                if (boss != null && !boss.isRemoved()) boss.discard();
                if (gate != null) GateOpener.releaseSite(gate, home);
            });
            clean(failures, () -> {
                for (var entry : tickets.entrySet()) if (!entry.getValue()) dungeon.setChunkForced(
                        ChunkPos.getX(entry.getKey()), ChunkPos.getZ(entry.getKey()), false);
            });
            clean(failures, () -> floor.forEach((position, state) -> home.setBlock(position, state, 3)));
            for (int i = cleanup.size() - 1; i >= 0; i--) {
                Runnable action = cleanup.get(i); clean(failures, action::run);
            }
            if (!failures.isEmpty()) {
                var failure = new IllegalStateException("Genuine God fixture cleanup failed", failures.getFirst());
                failures.stream().skip(1).forEach(failure::addSuppressed); throw failure;
            }
        }
    }

    private interface Cleanup { void run() throws Exception; }
    private static void clean(List<Throwable> failures, Cleanup action) {
        try { action.run(); } catch (Throwable failure) { failures.add(failure); }
    }
    private static Object field(MinecraftServer server, String name) throws Exception {
        var field = MinecraftServer.class.getDeclaredField(name); field.setAccessible(true); return field.get(server);
    }
    private static BlockPos center(DungeonInstanceSavedData.Bounds bounds) {
        return new BlockPos((bounds.min().getX() + bounds.max().getX()) / 2, bounds.min().getY() + 1,
                (bounds.min().getZ() + bounds.max().getZ()) / 2);
    }
    private static String sha256(Path path) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
    }
    private NativeSocietyGodAcquisitionGameTests() {}
}
