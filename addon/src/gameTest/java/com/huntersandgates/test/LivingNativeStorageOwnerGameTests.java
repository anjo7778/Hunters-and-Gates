package com.huntersandgates.test;

import com.huntersandgates.worldgen.LivingNativeChunkReadback;
import com.huntersandgates.worldgen.LivingNativeStorageAccess;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.ChunkStorage;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Uses the actual native storage mailbox/cache, never a second region writer. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LivingNativeStorageOwnerGameTests {
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsNativeStorageOwnerReopensExternalPayloads(GameTestHelper helper) throws Exception {
        Path directory = Files.createTempDirectory("living-native-owner-");
        try (var storage = storage(directory)) {
            var worker = worker(storage);
            var positions = positions();
            await(worker.huntersgates$livingPreflight(positions));
            Map<Long, CompoundTag> expected = new HashMap<>();
            byte[] external = new byte[1_200_000];
            new Random(0x4c4956494e47L).nextBytes(external);
            for (var pos : positions) {
                var tag = tag(pos);
                if (pos.x == 0 && pos.z == 0) tag.putByteArray("fixture_external", external);
                expected.put(pos.toLong(), tag);
            }
            write(storage, positions, expected);
            var actual = await(worker.huntersgates$livingFlushAndReadback(positions));
            helper.assertTrue(expected.equals(actual), "Actual native owner reopened every exact payload across four regions");
            helper.assertTrue(Files.isRegularFile(directory.resolve("c.0.0.mcc")),
                    "Incompressible native payload exercised the external .mcc durability path");
            // Exercise a second generation of headers/payloads after the owner
            // has repopulated its real region cache by independent readback.
            for (var tag : expected.values()) tag.putInt("fixture_revision", 2);
            write(storage, positions, expected);
            helper.assertTrue(expected.equals(await(worker.huntersgates$livingFlushAndReadback(positions))),
                    "Reopened owner sees the second complete native write, not prior cached payloads");
        } finally {
            remove(directory);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsNativeStorageRejectsOversizeReadback(GameTestHelper helper) throws Exception {
        Path directory = Files.createTempDirectory("living-native-budget-");
        try (var storage = storage(directory)) {
            var positions = positions();
            Map<Long, CompoundTag> expected = new HashMap<>();
            for (var pos : positions) expected.put(pos.toLong(), tag(pos));
            expected.get(new ChunkPos(0, 0).toLong()).putByteArray("oversize",
                    new byte[Math.toIntExact(LivingNativeChunkReadback.MAX_CHUNK_NBT + 1)]);
            write(storage, positions, expected);
            boolean rejected = false;
            try {
                await(worker(storage).huntersgates$livingFlushAndReadback(positions));
            } catch (ExecutionException expectedFailure) {
                for (Throwable cause = expectedFailure; cause != null; cause = cause.getCause())
                    if (cause.getClass().getSimpleName().equals("NbtAccounterException")) rejected = true;
            }
            helper.assertTrue(rejected, "Native disk read is bounded while decoding, before returning an oversized tag");
        } finally {
            remove(directory);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsNativeStorageRejectsInvalidSetAndClosedOwner(GameTestHelper helper) throws Exception {
        Path directory = Files.createTempDirectory("living-native-admission-");
        try (var storage = storage(directory)) {
            var worker = worker(storage);
            boolean rejected = false;
            try {
                await(worker.huntersgates$livingPreflight(positions().subList(0, 8)));
            } catch (ExecutionException expectedFailure) {
                rejected = expectedFailure.getCause() instanceof IOException;
            }
            helper.assertTrue(rejected, "Eight native positions cannot enter nine-chunk durability");
            try (var files = Files.list(directory)) {
                helper.assertTrue(files.findAny().isEmpty(), "Failed preflight creates no region files");
            }
            storage.close();
            var closed = worker.huntersgates$livingFlushAndReadback(positions());
            helper.assertTrue(closed.isCompletedExceptionally(), "Closed native owner fails immediately instead of hanging its mailbox");
        } finally {
            remove(directory);
        }
        helper.succeed();
    }

    private static ChunkStorage storage(Path directory) {
        return new ChunkStorage(new RegionStorageInfo("living-native-owner-fixture", Level.OVERWORLD, "chunk"),
                directory, DataFixers.getDataFixer(), false);
    }

    private static LivingNativeStorageAccess.Worker worker(ChunkStorage storage) {
        return (LivingNativeStorageAccess.Worker)
                ((LivingNativeStorageAccess.ChunkStorageOwner) storage).huntersgates$livingWorker();
    }

    private static List<ChunkPos> positions() {
        var result = new ArrayList<ChunkPos>();
        for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) result.add(new ChunkPos(x, z));
        return List.copyOf(result);
    }

    private static CompoundTag tag(ChunkPos pos) {
        var tag = new CompoundTag();
        tag.putInt("xPos", pos.x);
        tag.putInt("zPos", pos.z);
        tag.putString("Status", "minecraft:carvers");
        tag.putInt("fixture_revision", 1);
        return tag;
    }

    private static void write(ChunkStorage storage, List<ChunkPos> positions,
                              Map<Long, CompoundTag> expected) throws Exception {
        var writes = new ArrayList<CompletableFuture<Void>>();
        for (var pos : positions) writes.add(storage.write(pos, expected.get(pos.toLong()).copy()));
        await(CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new)));
    }

    private static <T> T await(CompletableFuture<T> future) throws Exception {
        return future.get(15, TimeUnit.SECONDS);
    }

    private static void remove(Path directory) throws IOException {
        try (var files = Files.walk(directory)) {
            for (var path : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }
}
