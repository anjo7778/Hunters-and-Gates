package com.huntersandgates.worldgen;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

/**
 * Experimental single-writer crash marker for a future local FEATURES policy.
 * The caller must hold the actual world session lock and retain the exact
 * affected chunks. This is not registered in any production world lifecycle.
 */
public final class LivingLocalWriteJournal {
    public static final String FILE_NAME = "huntersgates_living_write.inflight";
    public static final int SCHEMA = 1;
    private static final int MAGIC = 0x48474c57;
    private static final int MARKER_BYTES = 96;

    private LivingLocalWriteJournal() {}

    /**
     * Must be implemented by the native persistence owner: flush all affected
     * terrain and attachment changes, then verify the exact durable results.
     * Merely marking chunks dirty or advancing FEATURES is not sufficient.
     */
    @FunctionalInterface
    public interface DurableFlush {
        void flushAndVerify(int originX, int originZ) throws IOException;
    }

    /** Missing marker alone permits admission; malformed or inaccessible markers do not. */
    public static void requireClean(Path worldData) throws IOException {
        Path marker = marker(worldData);
        if (!Files.notExists(marker, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Unresolved Living Nations write marker: " + marker);
    }

    /**
     * A new marker must be exclusive and synchronized before returning a write
     * permit. Unsupported directory synchronization fails closed. Never delete
     * an incomplete marker, including one left by an interrupted begin.
     */
    public static Permit begin(Path worldData, String geometry, int x, int z) throws IOException {
        Path marker = marker(worldData);
        if (geometry == null || !geometry.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("Expected canonical geography fingerprint");
        UUID nonce = UUID.randomUUID();
        byte[] expected = ByteBuffer.allocate(MARKER_BYTES)
                .putInt(MAGIC).putInt(SCHEMA).putInt(x).putInt(z)
                .putLong(nonce.getMostSignificantBits()).putLong(nonce.getLeastSignificantBits())
                .put(geometry.getBytes(StandardCharsets.US_ASCII)).array();
        try (var channel = FileChannel.open(marker, StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
            var buffer = ByteBuffer.wrap(expected);
            while (buffer.hasRemaining()) channel.write(buffer);
            channel.force(true);
        }
        syncDirectory(marker.getParent());
        return new Permit(marker, expected, x, z);
    }

    private static Path marker(Path worldData) throws IOException {
        Path directory = Objects.requireNonNull(worldData).toAbsolutePath().normalize();
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Expected existing world data directory");
        return directory.resolve(FILE_NAME);
    }

    private static void syncDirectory(Path directory) throws IOException {
        // Do not assume all platforms/filesystems support this operation.
        // A failure must prevent admission, not downgrade durability silently.
        try (var channel = FileChannel.open(directory, StandardOpenOption.READ)) {
            channel.force(true);
        } catch (UnsupportedOperationException unsupported) {
            throw new IOException("Directory synchronization unavailable", unsupported);
        }
    }

    private static void requireExact(Path marker, byte[] expected) throws IOException {
        try (var channel = FileChannel.open(marker, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
            if (channel.size() != MARKER_BYTES) throw new IOException("Invalid write marker size");
            var data = ByteBuffer.allocate(MARKER_BYTES);
            while (data.hasRemaining()) {
                if (channel.read(data) < 0) throw new IOException("Truncated write marker");
            }
            if (channel.size() != MARKER_BYTES || !Arrays.equals(expected, data.array()))
                throw new IOException("Write marker identity changed");
        }
    }

    public static final class Permit implements AutoCloseable {
        private volatile Thread owner = Thread.currentThread();
        private final Path marker;
        private final byte[] expected;
        private final int x, z;
        private boolean closed, completing, transferred;

        private Permit(Path marker, byte[] expected, int x, int z) {
            this.marker = marker;
            this.expected = expected.clone();
            this.x = x;
            this.z = z;
        }

        /**
         * Clear only after the trusted native owner flushes and verifies all
         * affected chunks. Failures before unlink retain the marker. If unlink
         * succeeds but directory synchronization fails, terrain has already
         * been verified durable; the session still fails and cannot retry.
         * A closed permit cannot be reused.
         */
        public void complete(DurableFlush flush) throws IOException {
            requireOpen();
            completing = true;
            try {
                requireExact(marker, expected);
                Objects.requireNonNull(flush).flushAndVerify(x, z);
                requireExact(marker, expected);
                Files.delete(marker);
                syncDirectory(marker.getParent());
            } finally {
                closed = true;
                completing = false;
            }
        }

        /** Only the completed worker transaction may transfer this permit once. */
        void transferTo(Thread nextOwner) {
            requireOpen();
            Objects.requireNonNull(nextOwner);
            if (transferred || nextOwner == owner || !nextOwner.isAlive())
                throw new IllegalStateException("Invalid recovery permit handoff");
            transferred = true;
            // Volatile publication transfers the completed worker's state.
            owner = nextOwner;
        }

        private void requireOpen() {
            if (Thread.currentThread() != owner || closed || completing)
                throw new IllegalStateException("Write permit is closed, committing, or belongs to another worker");
        }

        /** Abandoning an operation intentionally retains its recovery marker. */
        @Override public void close() {
            if (Thread.currentThread() != owner || completing)
                throw new IllegalStateException("Write permit belongs to another worker or is committing");
            closed = true;
        }
    }
}
