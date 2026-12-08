package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.RegionalLeatherHandoff;
import com.huntersandgates.society.commerce.WorkshopSaveCheckpoint;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in component fixture: an orderly second JVM reads a successfully retried
 * native marker checkpoint. No enrollment, delivery, food ledger, crash or
 * power-loss qualification. The NativeSociety name preserves optional-profile
 * exclusion; this is not a discoverable GameTest holder. */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class NativeSocietyRegionalLockerRestartGameTests {
    private static final String FLAG = "huntersgates.regionalLockerReopen";
    private static final BlockPos POSITION = new BlockPos(-1_699_992, 80, -1_699_992);
    private static final long NBT_LIMIT = 16L * 1024 * 1024;
    private static Scenario active;
    private NativeSocietyRegionalLockerRestartGameTests() {}

    @SubscribeEvent public static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean(FLAG)) return;
        try {
            check(active == null, "Only one regional locker scenario may run in a JVM");
            active = new Scenario(event.getServer());
            if (active.stage.equals("reopen")) active.reopen();
        } catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (active == null || active.finished || event.getServer() != active.server) return;
        try {
            if (active.stage.equals("create") && active.level.getGameTime() >= active.bootTime + 5) active.create();
        } catch (Throwable failure) { fail(failure); }
    }

    private static void fail(Throwable failure) {
        failure.printStackTrace();
        try {
            var result = active == null ? new LinkedHashMap<String, Object>() : active.report;
            result.put("status", "failed"); result.put("failure", failure.toString());
            result.put("pid", ProcessHandle.current().pid());
            String stage = active == null ? "startup" : active.stage;
            write(FMLPaths.GAMEDIR.get().resolve(stage + "-result.json"), result);
        } catch (Exception secondary) { failure.addSuppressed(secondary); }
        Runtime.getRuntime().halt(74);
    }

    private static final class Scenario {
        final MinecraftServer server;
        final ServerLevel level;
        final Path directory, world;
        final String stage, run, source, manifest;
        final long bootTime;
        final Map<String, Object> report = new LinkedHashMap<>();
        boolean finished;

        Scenario(MinecraftServer server) throws Exception {
            this.server = server; level = server.overworld(); bootTime = level.getGameTime();
            check(server.isSameThread() && server.isDedicatedServer() && !(server instanceof GameTestServer),
                    "Only the normal dedicated loader may qualify saved level.dat reopening");
            check(!Boolean.getBoolean("huntersgates.workshopRestart")
                    && !Boolean.getBoolean("huntersgates.monsterSaveMigration")
                    && !Boolean.getBoolean("huntersgates.experimentalNativeWorkshops"), "Other opt-in scenarios must remain inactive");
            stage = System.getProperty(FLAG + "Stage", ""); run = System.getProperty(FLAG + "Run", "");
            source = System.getProperty(FLAG + "Source", ""); manifest = System.getProperty(FLAG + "Manifest", "");
            check(List.of("create", "reopen").contains(stage) && UUID.fromString(run).toString().equals(run)
                    && source.matches("[0-9a-f]{40}") && manifest.matches("[0-9a-f]{64}"), "Exact stage, run and prepared source required");
            directory = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            check(world.getParent().equals(directory) && world.getFileName().toString().equals("native-world")
                    && !Files.isSymbolicLink(directory) && !Files.isSymbolicLink(world), "Only this disposable native world is in scope");
            check(Files.readString(directory.resolve("regional-locker-run.marker")).trim().equals(run)
                    && !Files.exists(directory.resolve(stage + "-result.json")), "Fresh matching host stage required");
            var mods = new TreeMap<String, String>();
            ModList.get().getMods().forEach(mod -> mods.put(mod.getModId(), mod.getVersion().toString()));
            check(mods.keySet().containsAll(List.of("huntersgates", "huntersgates_test", "hunter_society", "slrforge")),
                    "The prepared native Society profile must actually be loaded");
            report.put("schema", 1); report.put("stage", stage); report.put("run", run); report.put("source", source);
            report.put("prepared_manifest_sha256", manifest); report.put("pid", ProcessHandle.current().pid());
            report.put("process_started", ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("provider", world.getFileSystem().provider().getClass().getName());
            report.put("file_store", Files.getFileStore(world).type()); report.put("os", System.getProperty("os.name"));
            report.put("java", System.getProperty("java.version")); report.put("loaded_mods", mods);
            report.put("world", world.toString()); report.put("native_seed", level.getSeed()); report.put("boot_time", bootTime);
            report.put("position", List.of(POSITION.getX(), POSITION.getY(), POSITION.getZ()));
            report.put("normal_dedicated_server", true);
        }

        void create() throws Exception {
            check(bootTime == 0 && level.getSeed() == 606, "Creation requires the original fresh flat template");
            check(!Files.exists(directory.resolve("expected-barrel.nbt")), "Never replace prior checkpoint evidence");
            var chunk = new ChunkPos(POSITION); var cache = level.getChunkSource();
            check(!level.isOutsideBuildHeight(POSITION) && level.getWorldBorder().isWithinBounds(POSITION)
                    && cache.getChunkNow(chunk.x, chunk.z) == null
                    && cache.chunkMap.read(chunk).get(10, TimeUnit.SECONDS).isEmpty(), "The original fixture chunk must be absent");
            level.getChunk(chunk.x, chunk.z);
            check(level.getBlockState(POSITION).isAir() && level.getBlockEntity(POSITION) == null, "The original native cell must be empty");
            level.setBlock(POSITION, Blocks.BARREL.defaultBlockState(), 18);
            check(level.getBlockEntity(POSITION) instanceof BarrelBlockEntity, "An actual native barrel is required");
            var barrel = (BarrelBlockEntity) level.getBlockEntity(POSITION);
            barrel.setItem(0, new ItemStack(Items.STICK, 7)); barrel.setItem(4, new ItemStack(Items.LEATHER, 2));
            barrel.getPersistentData().putString("fixture_unrelated_owner", run); barrel.setChanged();
            var unmarked = barrel.saveWithFullMetadata(level.registryAccess());
            check(WorkshopSaveCheckpoint.regionalLocker(level, barrel)
                    && unmarked.equals(WorkshopSaveCheckpoint.readRegionalLocker(level, barrel).orElse(null)), "The original unmarked inventory must be saved");
            var identity = new RegionalLeatherHandoff.Locker(UUID.randomUUID(),
                    new CityLifeState.Position(POSITION.getX(), POSITION.getY(), POSITION.getZ()),
                    "a".repeat(64), "f/0/0/government/0", null);
            var key = Class.forName("com.huntersandgates.food.NativeRegionalLeatherLocker").getDeclaredField("KEY");
            key.setAccessible(true);
            barrel.getPersistentData().put((String) key.get(null), (CompoundTag) method("marker", RegionalLeatherHandoff.Locker.class, boolean.class).invoke(null, identity, false));
            barrel.setChanged(); var marked = barrel.saveWithFullMetadata(level.registryAccess());
            int[] failures = {0};
            Consumer<ChunkDataEvent.Save> once = event -> {
                if (failures[0] == 0 && event.getLevel() == level && event.getChunk().getPos().equals(chunk)) {
                    failures[0]++;
                    throw new IllegalStateException("Declared one-shot regional locker clean-reopen checkpoint failure");
                }
            };
            NeoForge.EVENT_BUS.addListener(ChunkDataEvent.Save.class, once);
            try { check(!WorkshopSaveCheckpoint.regionalLocker(level, barrel) && failures[0] == 1, "The single scoped checkpoint must fail once"); }
            finally { NeoForge.EVENT_BUS.unregister(once); }
            var disk = WorkshopSaveCheckpoint.readRegionalLocker(level, barrel).orElseThrow();
            check(unmarked.equals(disk) && marked.equals(barrel.saveWithFullMetadata(level.registryAccess())), "Failed save preserves original disk and live NBT");
            var envelope = (String) method("envelope", ServerLevel.class, BarrelBlockEntity.class).invoke(null, level, barrel);
            check((boolean) method("unchangedBeforeEnrollment", CompoundTag.class, CompoundTag.class, String.class, RegionalLeatherHandoff.Locker.class)
                    .invoke(null, marked.copy(), disk.copy(), envelope, identity), "Only the same unapplied identity may retry");
            check(WorkshopSaveCheckpoint.regionalLocker(level, barrel)
                    && marked.equals(WorkshopSaveCheckpoint.readRegionalLocker(level, barrel).orElse(null))
                    && identity.equals(method("saved", ServerLevel.class, BarrelBlockEntity.class).invoke(null, level, barrel)), "The exact retried marker must be checkpointed before stopping");
            inventory(barrel); writeNbt(directory.resolve("unmarked-barrel.nbt"), unmarked);
            writeNbt(directory.resolve("expected-barrel.nbt"), marked);
            report.put("locker", identity.identity().toString()); report.put("checkpoint_failures", failures[0]);
            report.put("unmarked_sha256", sha(directory.resolve("unmarked-barrel.nbt")));
            report.put("expected_sha256", sha(directory.resolve("expected-barrel.nbt")));
            report.put("saved_tick", level.getGameTime());
            server.saveEverything(true, true, true); IOUtilities.waitUntilIOWorkerComplete();
            finish();
        }

        void reopen() throws Exception {
            // This branch has no block/item setters, fixture construction,
            // enrollment or checkpoint call. Expected NBT is comparison-only.
            var input = JsonParser.parseString(Files.readString(directory.resolve("reopen-input.json"))).getAsJsonObject();
            check(input.get("run").getAsString().equals(run) && input.get("source").getAsString().equals(source)
                    && input.get("prepared_manifest_sha256").getAsString().equals(manifest), "Same exact host stage required");
            var before = directory.resolve("before-reopen"); var region = region();
            check(sha(before.resolve("level.dat")).equals(input.get("level_sha256").getAsString())
                    && sha(world.resolve(region)).equals(input.get("region_sha256").getAsString())
                    && sha(directory.resolve("expected-barrel.nbt")).equals(input.get("expected_sha256").getAsString())
                    && sha(directory.resolve("create-result.json")).equals(input.get("create_report_sha256").getAsString()), "Original stopped bytes must be unchanged at reopen");
            Files.copy(world.resolve("level.dat"), directory.resolve("startup-level.nbt"));
            var originalLevel = read(before.resolve("level.dat")); var startupLevel = read(directory.resolve("startup-level.nbt"));
            long originalClock = originalLevel.getCompound("Data").getLong("Time");
            check(originalClock >= 5 && bootTime == originalClock
                    && level.getSeed() == originalLevel.getCompound("Data").getCompound("WorldGenSettings").getLong("seed"), "The native loader must recover the original nonzero world clock and seed");
            originalLevel.getCompound("Data").remove("LastPlayed"); startupLevel.getCompound("Data").remove("LastPlayed");
            check(originalLevel.equals(startupLevel), "Startup may change only the native LastPlayed level.dat field");
            report.put("startup_observed", Instant.now().toString());
            report.put("startup_level_sha256", sha(directory.resolve("startup-level.nbt")));
            report.put("original_level_sha256", input.get("level_sha256").getAsString());
            report.put("original_region_sha256", input.get("region_sha256").getAsString());
            var chunk = new ChunkPos(POSITION); var cache = level.getChunkSource();
            check(cache.getChunkNow(chunk.x, chunk.z) == null, "Read the original saved chunk before any native fixture load");
            var stored = cache.chunkMap.read(chunk).get(10, TimeUnit.SECONDS).orElseThrow();
            CompoundTag disk = null;
            for (var value : stored.getList("block_entities", Tag.TAG_COMPOUND)) {
                var row = (CompoundTag) value;
                if (row.getInt("x") == POSITION.getX() && row.getInt("y") == POSITION.getY() && row.getInt("z") == POSITION.getZ()) {
                    check(disk == null, "Only one original saved barrel may own this position");
                    disk = row.copy(); disk.remove("keepPacked");
                }
            }
            var expected = read(directory.resolve("expected-barrel.nbt"));
            check(expected.equals(disk), "The pre-load native chunk contains the complete original checkpoint NBT");
            writeNbt(directory.resolve("reopen-disk.nbt"), disk);
            level.getChunk(chunk.x, chunk.z);
            check(level.getBlockState(POSITION).is(Blocks.BARREL)
                    && level.getBlockEntity(POSITION) instanceof BarrelBlockEntity, "Native loading must restore the original barrel");
            var barrel = (BarrelBlockEntity) level.getBlockEntity(POSITION);
            var loaded = barrel.saveWithFullMetadata(level.registryAccess());
            check(expected.equals(loaded), "The newly loaded native barrel must equal every original NBT field");
            var identity = (RegionalLeatherHandoff.Locker) method("live", BarrelBlockEntity.class).invoke(null, barrel);
            var created = JsonParser.parseString(Files.readString(directory.resolve("create-result.json"))).getAsJsonObject();
            check(identity != null && identity.applied() == null
                    && identity.identity().toString().equals(created.get("locker").getAsString())
                    && identity.equals(method("saved", ServerLevel.class, BarrelBlockEntity.class).invoke(null, level, barrel)), "The exact original unapplied native UUID must survive");
            inventory(barrel); writeNbt(directory.resolve("reopen-live.nbt"), loaded);
            check(level.getGameTime() == bootTime && sha(world.resolve(region)).equals(input.get("region_sha256").getAsString()),
                    "All reopening assertions precede ticks, checkpoint writes or region mutation");
            report.put("locker", identity.identity().toString()); report.put("checkpoint_failures", 0);
            report.put("expected_sha256", sha(directory.resolve("expected-barrel.nbt")));
            report.put("disk_sha256", sha(directory.resolve("reopen-disk.nbt")));
            report.put("live_sha256", sha(directory.resolve("reopen-live.nbt")));
            finish();
        }

        void finish() throws Exception {
            report.put("status", "passed"); report.put("finished_tick", level.getGameTime());
            write(directory.resolve(stage + "-result.json"), report); finished = true;
            server.halt(false); // Both processes must subsequently exit through normal native saving.
        }
    }

    private static String region() { var chunk = new ChunkPos(POSITION); return "region/r." + chunk.getRegionX() + "." + chunk.getRegionZ() + ".mca"; }
    private static void inventory(BarrelBlockEntity barrel) {
        check(barrel.getItem(0).is(Items.STICK) && barrel.getItem(0).getCount() == 7
                && barrel.getItem(4).is(Items.LEATHER) && barrel.getItem(4).getCount() == 2, "Original material counts must remain exact");
        for (int slot = 0; slot < barrel.getContainerSize(); slot++)
            if (slot != 0 && slot != 4) check(barrel.getItem(slot).isEmpty(), "No extra material may appear in the original locker");
    }
    private static Method method(String name, Class<?>... parameters) throws ReflectiveOperationException {
        var method = Class.forName("com.huntersandgates.food.NativeRegionalLeatherLocker").getDeclaredMethod(name, parameters);
        method.setAccessible(true); return method;
    }
    private static CompoundTag read(Path path) throws Exception { return NbtIo.readCompressed(path, NbtAccounter.create(NBT_LIMIT)); }
    private static void writeNbt(Path path, CompoundTag tag) throws Exception { check(!Files.exists(path), "Do not overwrite original NBT evidence"); NbtIo.writeCompressed(tag, path); }
    private static String sha(Path path) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))); }
    private static void write(Path path, Map<String, Object> value) throws Exception { Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(value) + "\n"); }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
