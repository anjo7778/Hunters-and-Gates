package com.huntersandgates.evolution.time;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

/** Bounded original-file IO for the exclusive pre-level recovery barrier. */
final class OfflineCalendarNativeFile {
    static final int MAX_BYTES = 16 * 1024 * 1024;
    private OfflineCalendarNativeFile() {}

    static CompoundTag read(Path file) throws IOException {
        return read(file, MAX_BYTES);
    }

    /** Read-only large native owners account tag allocations separately from compressed file bytes. */
    static CompoundTag read(Path file, long allocationBudget) throws IOException {
        if (allocationBudget < MAX_BYTES || allocationBudget > 64L * 1024 * 1024)
            throw new IllegalArgumentException("Unsupported native allocation budget");
        try {
            var before = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!before.isRegularFile() || before.size() < 1 || before.size() > MAX_BYTES)
                throw new IOException("Native calendar owner is not a bounded regular save: " + file.getFileName());
            byte[] bytes;
            try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                bytes = input.readNBytes(MAX_BYTES + 1);
            }
            var after = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!after.isRegularFile() || bytes.length != before.size() || after.size() != before.size()
                    || !after.lastModifiedTime().equals(before.lastModifiedTime())
                    || !java.util.Objects.equals(before.fileKey(), after.fileKey()))
                throw new IOException("Native calendar owner changed while being read");
            return NbtIo.readCompressed(new ByteArrayInputStream(bytes), new NbtAccounter(allocationBudget, 128));
        } catch (RuntimeException invalid) {
            throw new IOException("Native calendar owner is unreadable; original bytes preserved", invalid);
        }
    }

    /** No non-atomic replacement fallback; the owning server's world lock remains held. */
    static void replace(Path file, CompoundTag expected, CompoundTag next, BooleanSupplier exclusive) throws IOException {
        if (!exclusive.getAsBoolean()) throw new IOException("Offline recovery no longer has exclusive world ownership");
        if (!read(file).equals(expected)) throw new IOException("Native calendar owner changed before its commit");
        if (next.sizeInBytes() > MAX_BYTES) throw new IOException("Native calendar owner exceeds its storage capacity");
        var buffer = new ByteArrayOutputStream();
        NbtIo.writeCompressed(next, buffer);
        byte[] bytes = buffer.toByteArray();
        if (bytes.length > MAX_BYTES) throw new IOException("Native calendar owner exceeds its compressed capacity");
        Path temporary = file.resolveSibling(file.getFileName() + ".offline-" + UUID.randomUUID() + ".tmp");
        try {
            try (var output = FileChannel.open(temporary, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                var data = ByteBuffer.wrap(bytes);
                while (data.hasRemaining()) output.write(data);
                output.force(true);
            }
            if (!read(temporary).equals(next) || !exclusive.getAsBoolean() || !read(file).equals(expected))
                throw new IOException("Native calendar owner lost its verified replacement precondition");
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            if (!read(file).equals(next)) throw new IOException("Native calendar owner failed durable readback");
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Structural hashing is independent of compound insertion order and gzip headers. */
    static String digest(Tag value) {
        try {
            var buffer = new ByteArrayOutputStream();
            try (var output = new DataOutputStream(buffer)) { NbtIo.write((CompoundTag) canonical(value), output); }
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(buffer.toByteArray()));
        } catch (IOException | NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static Tag canonical(Tag value) {
        if (value instanceof CompoundTag compound) {
            var result = new CompoundTag();
            compound.getAllKeys().stream().sorted().forEach(key -> result.put(key, canonical(compound.get(key))));
            return result;
        }
        if (value instanceof ListTag list) {
            var result = new ListTag();
            for (var item : list) result.add(canonical(item));
            return result;
        }
        return value.copy();
    }
}
