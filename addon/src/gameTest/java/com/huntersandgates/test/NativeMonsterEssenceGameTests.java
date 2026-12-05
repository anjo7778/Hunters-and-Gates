package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.monster.MonsterEssenceGrowth;
import com.huntersandgates.monster.MonsterGuardEntity;
import com.huntersandgates.monster.MonsterGuardRuntime;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.society.EvolutionProgress;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dedicated finite native-tick proof. The owner-created debug colony and Sculk platform are disclosed prerequisites. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMonsterEssenceGameTests {
    public static final String PROPERTY = "huntersgates.monsterEssence";
    public static final String TEST = "huntersgates:monster_essence_native_days";
    @GameTestGenerator public static Collection<TestFunction> nativeDays() {
        return Boolean.getBoolean(PROPERTY) ? List.of(new TestFunction("huntersgates_monster_essence", TEST,
                "huntersgates:empty", 18_000, 0, true, NativeMonsterEssenceGameTests::run)) : List.of();
    }
    private static void run(GameTestHelper helper) {
        Fixture[] fixture = {null}; boolean[] closed = {false};
        Runnable close = () -> { if (!closed[0]) { closed[0] = true; if (fixture[0] != null) fixture[0].close(); } };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                if (fixture[0] == null) { fixture[0] = new Fixture(helper); fixture[0].prepare(); }
                else if (fixture[0].tick()) { close.run(); helper.succeed(); }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native essence producer proof failed", failure);
            }
        });
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final net.minecraft.server.level.ServerLevel level;
        final TestHunters observer;
        final GameProfile oldHost;
        final LivingTimeSettings oldClock;
        final boolean oldGrowth, oldDaylight;
        final Difficulty oldDifficulty;
        final BlockPos origin = new BlockPos(8 * 256 + 136, 181, 8 * 256 + 136);
        final MonsterSocietyState.Region home = MonsterSocietyState.Region.atBlock(origin.getX(), origin.getZ());
        final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        final Map<Long, Boolean> tickets = new LinkedHashMap<>();
        final List<Long> keepalives = new ArrayList<>();
        final List<Map<String, Object>> phases = new ArrayList<>();
        final long started, wallStarted = System.nanoTime();
        final UUID run;
        Consumer<EntityJoinLevelEvent> joined;
        Consumer<EntityLeaveLevelEvent> left;
        MonsterGuardEntity guard;
        MonsterSocietySavedData saved;
        UUID individual, colony;
        long initialDay, measuredAt, lastBoundary, finalAt = -1;
        boolean nativeSpawn, nativeReturn, closed;
        int phase;
        byte[] finalSnapshot;

        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper; level = helper.getLevel(); server = level.getServer(); started = level.getGameTime();
            run = UUID.fromString(Files.readString(Path.of("fresh-world.marker")).strip());
            oldHost = server.getSingleplayerProfile(); oldClock = LivingTimeServer.status(server).settings();
            oldGrowth = EvolutionPolicyServer.monsterGrowthEnabled(server);
            oldDaylight = level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT); oldDifficulty = level.getDifficulty();
            observer = TestHunters.unawakened(helper);
        }
        void prepare() throws Exception {
            helper.assertTrue(MonsterSocietyServer.existingData(server) == null
                            && Files.notExists(nativeFile()) && !MonsterGuardRuntime.hasPhysicalRepresentatives(server),
                    "This dedicated proof requires a fresh absent native ecology, never a replacement player world");
            server.setSingleplayerProfile(observer.player.getGameProfile()); observer.observeNativePresences();
            // The owner debug command, terrain and stationary creative observer are controlled setup, not paid combat evidence.
            observer.player.setGameMode(GameType.CREATIVE); observer.player.getAbilities().flying = true;
            observer.observeNativePlayerTicks(); server.setDifficulty(Difficulty.NORMAL, true);
            // Original placement offsets reach eight blocks; the survey samples another
            // eight and first checks ten. A centered chunk origin covers all of those
            // native loaded-area prerequisites within the unchanged nine-chunk bound.
            for (int x = (origin.getX() - 18) >> 4; x <= (origin.getX() + 18) >> 4; x++)
                for (int z = (origin.getZ() - 18) >> 4; z <= (origin.getZ() + 18) >> 4; z++) {
                    long key = ChunkPos.asLong(x, z); tickets.put(key, level.getForcedChunks().contains(key));
                    level.setChunkForced(x, z, true); level.getChunk(x, z);
                }
            helper.assertTrue(tickets.size() <= 9, "The controlled ecology survey uses at most nine existing native chunks");
            for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++) for (int y = -1; y <= 3; y++) {
                var pos = origin.offset(x, y, z); blocks.put(pos.immutable(), level.getBlockState(pos));
                level.setBlockAndUpdate(pos, y == -1 ? Blocks.SCULK.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
            observer.player.connection.teleport(origin.getX() + .5, origin.getY(), origin.getZ() + .5, 0, 0);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, server);
            var clock = LivingTimeServer.status(server);
            helper.assertTrue(LivingTimeServer.apply(observer.player, clock.settingsRevision(), new LivingTimeSettings(true, 1, 1, 1, 1)).code().equals("applied"),
                    "Only the original owner API selects a real 4800-tick solar day; elapsed gameplay ticks remain ordinary");
            var policy = EvolutionPolicyServer.snapshot(server).policy();
            EvolutionPolicyServer.edit(observer.player.createCommandSourceStack(), policy.revision(), EvolutionPolicy.Feature.MONSTER_GROWTH, true);
            helper.assertTrue(EvolutionPolicyServer.monsterGrowthEnabled(server),
                    "The independent original growth option is explicitly enabled before the native body is observed");
            joined = event -> {
                if (event.getLevel() == level && event.getEntity() instanceof MonsterGuardEntity value && value.lease().home().equals(home)) {
                    helper.assertTrue(guard == null && frame("admitGuard"), "Only one original registered projection creates the observed guard");
                    guard = value; nativeSpawn = true;
                }
            };
            left = event -> {
                if (event.getEntity() == guard) nativeReturn = frame("tick") && guard.getHealth() > 0 && !guard.confirmedDead()
                        && guard.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.DISCARDED
                        && saved != null && saved.state().presence(home).isEmpty();
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, joined);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityLeaveLevelEvent.class, left);
        }

        boolean tick() throws Exception {
            protocol();
            helper.assertTrue(level.getGameTime() - started < 18_000 && System.nanoTime() - wallStarted < TimeUnit.MINUTES.toNanos(6),
                    "Three real solar days, native projection and file reopens remain finite");
            if (phase == 0) {
                if (!level.isPositionEntityTicking(origin)) return false;
                helper.assertTrue(command("hgmobs found undead") == 1, "The registered owner command founds its disclosed original colony");
                saved = MonsterSocietyServer.existingData(server); helper.assertTrue(saved != null, "Original native owner was created by founding");
                var state = saved.state(); initialDay = state.completedDay(); colony = state.colony(home).orElseThrow().id();
                byte[] absent = state.encode(); helper.assertTrue(command("hgmobs essence") == 1 && Arrays.equals(absent, state.encode())
                                && !state.essenceGrowth().policy().adopted(), "Reading the optional setting preserves exact untouched native bytes");
                helper.assertTrue(command("hgmobs project") == 1 && nativeSpawn && guard != null && state.physicalGuards() == 1,
                        "The original native guard owner reserves one existing guard and pays its real one-stock projection cost");
                individual = guard.individualId();
                helper.assertTrue(state.habitat(home) == MonsterSocietyState.Habitat.BLIGHTED && state.colony(home).orElseThrow().stock() == 23
                                && state.evolution().individual(individual).orElseThrow().progress().equals(EvolutionProgress.fromNative(1, 0))
                                && state.presenceHealth(home) == 1F,
                        "The actual native Sculk survey, exact original identity and zero-XP baseline precede measured development");
                observer.player.connection.teleport(origin.getX() + 96.5, origin.getY(), origin.getZ() + .5, 0, 0);
                phase = 1; return false;
            }
            if (phase == 1) {
                if (!guard.isRemoved() || saved.state().physicalGuards() != 0) return false;
                helper.assertTrue(nativeReturn && !MonsterGuardRuntime.hasPhysicalRepresentatives(server)
                                && saved.state().completedDay() == initialDay && saved.state().presenceHealth(home) == 1F,
                        "The original tick owner returns the same undamaged guard after its real observer leaves range");
                helper.assertTrue(command("hgmobs essence enable 0") == 1, "The owner explicitly enables only future essence-supported growth");
                measuredAt = level.getGameTime(); lastBoundary = measuredAt;
                saveAndReopen("initial"); phase = 2; return false;
            }
            int ordinal = phases.size() + 1; var state = saved.state();
            if (phase == 2) {
                if (state.completedDay() < initialDay + ordinal || state.summary().pending()) return false;
                helper.assertTrue(state.completedDay() == initialDay + ordinal && LivingTimeServer.ecologyDay(server).orElseThrow() == state.completedDay(),
                        "Each observed resource transaction completes exactly the current original ecological day");
                boolean enabled = ordinal != 2; int sessions = ordinal == 3 ? 2 : 1;
                var individualState = state.evolution().individual(individual).orElseThrow();
                var paid = state.essenceGrowth().receipt(individual).orElseThrow();
                var c = state.colony(home).orElseThrow(); long now = level.getGameTime();
                helper.assertTrue(individualState.practices() == ordinal && individualState.victories() == 0
                                && earned(individualState.progress()).equals(BigInteger.valueOf(ordinal == 1 ? 45 : ordinal == 2 ? 75 : 120))
                                && c.id().equals(colony) && c.population() == 9 && c.stock() == (ordinal == 3 ? 19 : 21)
                                && paid.sessions() == sessions && paid.essenceSpent() == sessions * 2L
                                && paid.firstPaidDay() == initialDay + 1 && paid.observedDay() == state.completedDay()
                                && state.essenceGrowth().policy().enabled() == enabled && state.physicalGuards() == 0,
                        "Original gathering/feeding/development/practice and two finite essence debits share one native identity and XP owner");
                if (ordinal > 1) helper.assertTrue(now - lastBoundary >= 4798 && now - lastBoundary <= 4802,
                        "Disabled and re-enabled days still execute all 4800 selected native gameplay ticks");
                var row = new LinkedHashMap<String, Object>(); row.put("day", state.completedDay()); row.put("tick", now);
                row.put("elapsed_since_boundary", now - lastBoundary); row.put("enabled", enabled); row.put("stock", c.stock());
                row.put("population", c.population()); row.put("canonical_earned_xp", earned(individualState.progress()).toString());
                row.put("practices", individualState.practices()); row.put("essence_sessions", paid.sessions()); row.put("essence_spent", paid.essenceSpent());
                row.put("observed_day", paid.observedDay()); phases.add(Map.copyOf(row)); lastBoundary = now;
                saveAndReopen("day-" + ordinal);
                if (ordinal == 1) helper.assertTrue(command("hgmobs essence disable 1") == 1, "The original owner disables the next complete day");
                else if (ordinal == 2) helper.assertTrue(command("hgmobs essence enable 2") == 1, "Re-enable begins after the disabled day, without banked work");
                else { finalAt = now; finalSnapshot = saved.state().encode(); phase = 3; }
                return false;
            }
            if (level.getGameTime() - finalAt < 20) return false;
            helper.assertTrue(Arrays.equals(finalSnapshot, saved.state().encode()) && MonsterSocietyServer.existingData(server) == saved,
                    "The reopened canonical owner consumes repeated same-day native ticks without another cost or XP award");
            saveAndReopen("final");
            var row = new LinkedHashMap<String, Object>(); row.put("schema", 1); row.put("test", TEST); row.put("status", "pass");
            row.put("fresh_world_run", run.toString()); row.put("world_seed", level.getSeed()); row.put("colony", colony.toString());
            row.put("individual", individual.toString()); row.put("original_body", guard.getStringUUID()); row.put("home", List.of(home.x(), home.z()));
            row.put("controlled_owner_debug_colony", true); row.put("controlled_sculk_survey_platform", true); row.put("controlled_creative_observer", true);
            row.put("native_projection", nativeSpawn); row.put("native_return", nativeReturn); row.put("solar_cycle_native_ticks", 4800);
            row.put("initial_day", initialDay); row.put("measured_from_tick", measuredAt); row.put("final_tick", level.getGameTime());
            row.put("native_keepalive_replies", List.copyOf(keepalives)); row.put("phases", List.copyOf(phases)); row.put("native_file_reopens", 5);
            row.put("same_day_replay_ticks", level.getGameTime() - finalAt); row.put("mana_capacity_claimed", false);
            row.put("essence_profile", MonsterEssenceGrowth.PROFILE); row.put("essence_cost", MonsterEssenceGrowth.ESSENCE_COST);
            row.put("essence_raw_xp", MonsterEssenceGrowth.RAW_XP);
            Files.writeString(Path.of("monster-essence-evidence.json"), new GsonBuilder().setPrettyPrinting().create().toJson(row) + "\n");
            LogUtils.getLogger().info("HG_MONSTER_ESSENCE_NATIVE_PASS {}", new GsonBuilder().create().toJson(row)); return true;
        }

        private int command(String value) throws Exception { return server.getCommands().getDispatcher().execute(value, observer.player.createCommandSourceStack()); }
        private Path nativeFile() { return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat"); }
        @SuppressWarnings("unchecked") private void saveAndReopen(String name) throws Exception {
            byte[] expected = saved.state().encode(); level.getDataStorage().save(); IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(Files.isRegularFile(nativeFile()), "The original DimensionDataStorage wrote the real native ecology path");
            Files.copy(nativeFile(), Path.of("monster-essence-" + name + ".dat"));
            var reader = new DimensionDataStorage(nativeFile().getParent().toFile(), DataFixers.getDataFixer(), server.registryAccess());
            var loaded = reader.get(new SavedData.Factory<>(MonsterSocietySavedData::unreadable, MonsterSocietySavedData::load, null), MonsterSocietySavedData.NAME);
            helper.assertTrue(loaded != null && loaded.healthy(level.getSeed()) && Arrays.equals(expected, loaded.state().encode()),
                    "A fresh native factory restores the exact policy, original resources and canonical progression together");
            var field = MonsterSocietyServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            var owners = (Map<MinecraftServer, MonsterSocietySavedData>) field.get(null);
            helper.assertTrue(owners.get(server) == saved, "File reopen replaces only the exact measured native owner");
            level.getDataStorage().set(MonsterSocietySavedData.NAME, loaded); owners.put(server, loaded); saved = loaded;
        }
        private void protocol() throws Exception {
            for (var packet : observer.drainOutboundPackets()) {
                if (packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket move)
                    observer.player.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(move.getId()));
                else if (packet instanceof net.minecraft.network.protocol.common.ClientboundKeepAlivePacket keepalive) {
                    var listener = observer.player.connection; var type = net.minecraft.server.network.ServerCommonPacketListenerImpl.class;
                    var pending = type.getDeclaredField("keepAlivePending"); pending.setAccessible(true);
                    var challenge = type.getDeclaredField("keepAliveChallenge"); challenge.setAccessible(true);
                    helper.assertTrue(pending.getBoolean(listener) && challenge.getLong(listener) == keepalive.getId()
                                    && keepalives.size() < 32 && !keepalives.contains(keepalive.getId()),
                            "Only actual pending original keepalive packets receive one bounded acknowledgement");
                    listener.handleKeepAlive(new net.minecraft.network.protocol.common.ServerboundKeepAlivePacket(keepalive.getId()));
                    helper.assertTrue(!pending.getBoolean(listener), "Original listener accepted its real challenge response"); keepalives.add(keepalive.getId());
                }
            }
        }
        private static boolean frame(String method) { return StackWalker.getInstance().walk(frames -> frames.anyMatch(f ->
                f.getClassName().equals(MonsterGuardRuntime.class.getName()) && f.getMethodName().equals(method))); }
        private static BigInteger earned(EvolutionProgress progress) { return EvolutionProgress.cumulativeCost(progress.level()).add(progress.xp()); }
        @Override public void close() {
            if (closed) return; closed = true;
            if (joined != null) NeoForge.EVENT_BUS.unregister(joined); if (left != null) NeoForge.EVENT_BUS.unregister(left);
            try {
                var policy = EvolutionPolicyServer.snapshot(server).policy();
                EvolutionPolicyServer.edit(observer.player.createCommandSourceStack(), policy.revision(), EvolutionPolicy.Feature.MONSTER_GROWTH, oldGrowth);
                LivingTimeServer.apply(observer.player, LivingTimeServer.status(server).settingsRevision(), oldClock);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(oldDaylight, server); server.setDifficulty(oldDifficulty, true);
                for (var entry : blocks.entrySet()) level.setBlockAndUpdate(entry.getKey(), entry.getValue());
                for (var entry : tickets.entrySet()) if (!entry.getValue()) { var chunk = new ChunkPos(entry.getKey()); level.setChunkForced(chunk.x, chunk.z, false); }
            } finally { observer.close(); server.setSingleplayerProfile(oldHost); }
        }
    }
    private NativeMonsterEssenceGameTests() {}
}
