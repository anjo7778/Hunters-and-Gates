package com.huntersandgates.appearance;

import java.io.*;
import java.nio.file.*;

/** World-local, versioned texture/model storage. The file is never networked.
 * The client installs only a fully decoded texture; this class validates its envelope.
 */
public final class LocalSkinFile {
    private static final int MAGIC = 0x48474101; // HGA, schema 1
    private LocalSkinFile() {}

    public record Selection(byte[] png, boolean slim) {}

    public static byte[] readPng(Path path) throws IOException {
        if (!Files.isRegularFile(path) || !path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
            throw new IOException("Select a PNG skin file");
        try (var in = Files.newInputStream(path)) {
            byte[] bytes = in.readNBytes(SkinPngRules.MAX_BYTES + 1);
            SkinPngRules.dimension(bytes);
            return bytes;
        }
    }

    public static Selection read(Path path) throws IOException {
        try (var in = new DataInputStream(Files.newInputStream(path))) {
            if (in.readInt() != MAGIC) throw new IOException("Unknown appearance format");
            int model = in.readUnsignedByte();
            if (model != 0 && model != 1) throw new IOException("Unknown player model");
            int length = in.readInt();
            if (length < 33 || length > SkinPngRules.MAX_BYTES) throw new IOException("Invalid saved skin length");
            byte[] bytes = in.readNBytes(length);
            if (bytes.length != length || in.read() != -1) throw new IOException("Truncated or trailing skin data");
            SkinPngRules.dimension(bytes);
            return new Selection(bytes, model == 1);
        }
    }

    public static void write(Path path, byte[] png, boolean slim) throws IOException {
        SkinPngRules.dimension(png);
        Files.createDirectories(path.getParent());
        Path tmp = Files.createTempFile(path.getParent(), "avatar-", ".tmp");
        try {
            try (var out = new DataOutputStream(Files.newOutputStream(tmp))) {
                out.writeInt(MAGIC);
                out.writeByte(slim ? 1 : 0);
                out.writeInt(png.length);
                out.write(png);
            }
            try {
                Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                // Fail closed rather than discard the previous saved selection on a non-atomic filesystem.
                throw new IOException("Appearance folder does not support atomic replacement", ex);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
