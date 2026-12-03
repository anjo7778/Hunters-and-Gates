package com.huntersandgates.society;

import com.google.gson.Gson;
import com.sun.nio.file.ExtendedOpenOption;
import java.io.File;
import java.io.IOException;
import java.net.URLClassLoader;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Host-provider qualification. No mocked move, file channel, serializer or lock. */
class AtomicSocietySaveProviderTest {
    private static final String RESTART_PATH_PREFIX = "HG_WORKSHOP_RESTART_PATH=";
    @TempDir Path directory;

    private Path target() throws IOException {
        return Files.createDirectories(directory.resolve("world-save-\u4e16\u754c-\u00e5")).resolve("society.dat");
    }

    private static CompoundTag snapshot(int checkpoint) {
        var data = new CompoundTag();
        data.putInt("checkpoint", checkpoint);
        data.putString("original_identity", "preserved-native-owner");
        byte[] payload = new byte[32 * 1024];
        Arrays.fill(payload, (byte) checkpoint);
        data.putByteArray("payload", payload);
        var root = new CompoundTag();
        root.put("data", data); root.putInt("DataVersion", 1);
        return root;
    }

    private static CompoundTag read(Path path) throws IOException {
        return NbtIo.readCompressed(path, NbtAccounter.create(1024 * 1024));
    }

    private static CompoundTag invalidSerialization() {
        var root = snapshot(2);
        // DataOutput's real modified-UTF limit rejects this value while writing
        // the temporary compressed NBT, before any atomic publication.
        root.getCompound("data").putString("invalid_utf", "x".repeat(65_536));
        return root;
    }

    private static void onlyNativeFile(Path path) throws IOException {
        try (var files = Files.list(path.getParent())) {
            assertEquals(List.of(path.getFileName().toString()),
                    files.map(p -> p.getFileName().toString()).sorted().toList(),
                    "Failed or successful save must not retain temporary files or a second ledger");
        }
    }

    private static byte[] heldBytes(FileChannel channel) throws IOException {
        assertTrue(channel.size() > 0 && channel.size() <= 1024 * 1024);
        var bytes = ByteBuffer.allocate((int) channel.size());
        while (bytes.hasRemaining()) {
            int n = channel.read(bytes, bytes.position());
            if (n <= 0) throw new IOException("Locked original stopped yielding its complete native checkpoint");
        }
        return bytes.array();
    }

    @Test void failedNativeSerializationKeepsCompleteOriginalAndAllowsRetry() throws Exception {
        var file = target();
        AtomicSocietySave.write(file, snapshot(1));
        byte[] original = Files.readAllBytes(file);
        assertThrows(IOException.class, () -> AtomicSocietySave.write(file, invalidSerialization()));
        assertArrayEquals(original, Files.readAllBytes(file));
        assertEquals(snapshot(1), read(file));
        onlyNativeFile(file);
        AtomicSocietySave.write(file, snapshot(2));
        assertEquals(snapshot(2), read(file));
        onlyNativeFile(file);
    }

    @Test void realHostFileLockNeverExposesPartialReplacementAndAllowsRetry() throws Exception {
        var file = target();
        AtomicSocietySave.write(file, snapshot(1));
        byte[] original = Files.readAllBytes(file);
        boolean published;
        try (var held = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE);
             var lock = held.lock()) {
            assertTrue(lock.isValid(), "The current host provider really holds the original file lock");
            try {
                AtomicSocietySave.write(file, snapshot(2));
                published = true;
            } catch (IOException deniedByProvider) {
                published = false;
            }
            // Providers may permit replacing an open file or deny it. Neither
            // outcome may truncate or rewrite the still-open original handle.
            assertArrayEquals(original, heldBytes(held));
        }
        assertEquals(snapshot(published ? 2 : 1), read(file));
        onlyNativeFile(file);
        AtomicSocietySave.write(file, snapshot(3));
        assertEquals(snapshot(3), read(file));
        onlyNativeFile(file);
    }

    @Test
    void nativeDeleteSharingPolicyPreservesOriginalAndAllowsRetry() throws Exception {
        var file = target();
        AtomicSocietySave.write(file, snapshot(1));
        byte[] original = Files.readAllBytes(file);
        Object originalKey = Files.readAttributes(file, BasicFileAttributes.class).fileKey();
        boolean windows = System.getProperty("os.name").startsWith("Windows");
        if (windows) {
            try (var held = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE,
                         ExtendedOpenOption.NOSHARE_DELETE);
                 var lock = held.lock()) {
                assertTrue(lock.isValid());
                // NOSHARE_DELETE exercises the Windows sharing violation governing
                // replacement, rather than assuming a byte-range lock forbids rename.
                assertThrows(IOException.class, () -> AtomicSocietySave.write(file, snapshot(2)));
                assertArrayEquals(original, heldBytes(held));
                onlyNativeFile(file);
            }
            assertArrayEquals(original, Files.readAllBytes(file));
            assertEquals(originalKey, Files.readAttributes(file, BasicFileAttributes.class).fileKey());
            assertEquals(snapshot(1), read(file));
        } else {
            assertEquals("Linux", System.getProperty("os.name"), "This case requires a qualified native provider");
            assertEquals("sun.nio.fs.LinuxFileSystemProvider",
                    file.getFileSystem().provider().getClass().getName());
            // Java 21's Linux provider rejects the Windows delete-sharing option.
            // Require that real refusal before exercising its ordinary open-file semantics.
            assertThrows(UnsupportedOperationException.class, () -> {
                try (var ignored = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE,
                             ExtendedOpenOption.NOSHARE_DELETE)) {
                    fail("Linux unexpectedly accepted Windows delete-sharing control");
                }
            });
            assertArrayEquals(original, Files.readAllBytes(file));
            assertNotNull(originalKey, "The native Linux original must have an inode identity");
            assertEquals(originalKey, Files.readAttributes(file, BasicFileAttributes.class).fileKey());
            assertEquals(snapshot(1), read(file));
            onlyNativeFile(file);
            try (var held = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE);
                 var lock = held.lock()) {
                assertTrue(lock.isValid());
                AtomicSocietySave.write(file, snapshot(2));
                assertTrue(held.isOpen());
                assertTrue(lock.isValid(), "Atomic publication must not close the original inode lock");
                assertArrayEquals(original, heldBytes(held));
                assertEquals(snapshot(2), read(file));
                assertNotEquals(originalKey, Files.readAttributes(file, BasicFileAttributes.class).fileKey(),
                        "The current path must name the complete replacement, not rewrite the held original inode");
                onlyNativeFile(file);
            }
            assertEquals(snapshot(2), read(file));
        }
        // The ordinary retry follows the observed provider policy: Windows
        // releases its sharing denial; Linux has already published snapshot 2.
        int retryCheckpoint = windows ? 2 : 3;
        AtomicSocietySave.write(file, snapshot(retryCheckpoint));
        assertEquals(snapshot(retryCheckpoint), read(file));
        onlyNativeFile(file);
        var proof = new LinkedHashMap<String, Object>();
        proof.put("os_name", System.getProperty("os.name"));
        proof.put("java_specification", System.getProperty("java.specification.version"));
        proof.put("java_version", System.getProperty("java.version"));
        proof.put("provider", file.getFileSystem().provider().getClass().getName());
        proof.put("file_store_type", Files.getFileStore(file).type());
        if (windows) proof.put("windows_lock_outcome", "denied_then_recovered");
        else proof.put("linux_lock_outcome", "unsupported_delete_sharing_then_atomic_replace_and_retry");
        proof.put("original_bytes_preserved", true);
        System.out.println("HG_WORKSHOP_SAVE_PROVIDER=" + new Gson().toJson(proof));
    }

    @Test void failedCheckpointSurvivesAbruptJvmExitAndFreshProcessRetry() throws Exception {
        var file = target();
        AtomicSocietySave.write(file, snapshot(1));
        byte[] original = Files.readAllBytes(file);
        // The first separate JVM performs a real serialization failure then
        // Runtime.halt: no graceful shutdown, finalizer or test cleanup can save it.
        runWorker(file, "fail_then_halt", 73);
        assertArrayEquals(original, Files.readAllBytes(file));
        assertEquals(snapshot(1), read(file));
        onlyNativeFile(file);
        // A second, fresh JVM must read the existing original before publishing
        // its successful retry through the same production save implementation.
        runWorker(file, "read_then_retry", 0);
        assertEquals(snapshot(2), read(file));
        onlyNativeFile(file);
    }

    private void runWorker(Path file, String mode, int expectedExit) throws Exception {
        var classpath = new LinkedHashSet<String>();
        classpath.addAll(Arrays.asList(System.getProperty("java.class.path").split(File.pathSeparator)));
        // Gradle's test worker has a bootstrap-only system classpath. Its real
        // application loader owns the compiled test/main classes and pinned NBT.
        for (ClassLoader loader = getClass().getClassLoader(); loader != null; loader = loader.getParent()) {
            if (loader instanceof URLClassLoader urls) for (var url : urls.getURLs())
                if (url.getProtocol().equals("file")) classpath.add(Path.of(url.toURI()).toString());
        }
        for (var type : List.of(AtomicSocietySaveProviderTest.class, AtomicSocietySave.class, NbtIo.class))
            classpath.add(Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
        var args = directory.resolve(mode + ".args");
        var log = directory.resolve(mode + ".log");
        // The launcher decodes @argfiles before JVM startup using the host
        // encoding, which need not be Files.writeString's UTF-8 on Windows.
        // Carry the real Unicode save path as ASCII and decode it inside Java;
        // the parent and both children still access the original Unicode file.
        String encodedFile = encodedPath(file.toAbsolutePath());
        Files.writeString(args, String.join("\n", List.of("-Xmx128m",
                "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8",
                "-cp", quote(String.join(File.pathSeparator, classpath)),
                RestartWorker.class.getName(), mode, encodedFile)) + "\n", StandardCharsets.UTF_8);
        var executable = Path.of(System.getProperty("java.home"), "bin", System.getProperty("os.name").startsWith("Windows")
                ? "java.exe" : "java");
        var builder = new ProcessBuilder(executable.toString(), "@" + args.toAbsolutePath())
                .redirectErrorStream(true).redirectOutput(log.toFile());
        for (var inherited : List.of("JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS")) builder.environment().remove(inherited);
        var process = builder.start();
        try {
            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "Bounded native NBT restart worker timed out");
            String output = Files.readString(log, StandardCharsets.UTF_8);
            assertTrue(output.length() <= 64 * 1024, "Unexpectedly large native NBT restart diagnostic");
            assertEquals(expectedExit, process.exitValue(), output);
            String exactOriginal = RESTART_PATH_PREFIX + mode + ":" + encodedPath(file.toRealPath());
            assertEquals(List.of(exactOriginal), output.lines()
                    .filter(line -> line.startsWith(RESTART_PATH_PREFIX)).toList(),
                    "Each separate JVM must read the exact original Unicode save path\n" + output);
            System.out.println(exactOriginal);
        } finally {
            if (process.isAlive()) process.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
        }
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String encodedPath(Path file) {
        return Base64.getEncoder().encodeToString(file.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static final class RestartWorker {
        public static void main(String[] args) throws Exception {
            if (args.length != 2) throw new IllegalArgumentException("Expected operation and UTF-8 Base64 native file");
            var file = Path.of(new String(Base64.getDecoder().decode(args[1]), StandardCharsets.UTF_8));
            if (!snapshot(1).equals(read(file))) throw new IOException("Original checkpoint missing before restart operation");
            System.out.println(RESTART_PATH_PREFIX + args[0] + ":" + encodedPath(file.toRealPath()));
            System.out.flush(); // Runtime.halt must not discard the observed canonical path.
            if (args[0].equals("fail_then_halt")) {
                boolean denied = false;
                try { AtomicSocietySave.write(file, invalidSerialization()); }
                catch (IOException expected) { denied = true; }
                if (!denied || !snapshot(1).equals(read(file))) throw new IOException("Failed checkpoint replaced the original");
                Runtime.getRuntime().halt(73);
            } else if (args[0].equals("read_then_retry")) {
                AtomicSocietySave.write(file, snapshot(2));
                if (!snapshot(2).equals(read(file))) throw new IOException("Fresh process did not publish complete retry");
            } else throw new IllegalArgumentException("Unknown restart operation");
        }
    }
}
