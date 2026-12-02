package com.huntersandgates.appearance;

import java.nio.ByteBuffer;

/**
 * Bounded preflight for the local avatar importer, adapted from our SAO
 * SkinPngRules (stage2/hd-avatar-foundation, 284763658d64a730f5b440287c7bf10825d528e7).
 * The native decoder still verifies the full PNG; a valid header alone is not an image.
 */
public final class SkinPngRules {
    public static final int MAX_BYTES = 64 * 1024 * 1024;
    public static final int MAX_SIZE = 8192;
    private SkinPngRules() {}

    public static int dimension(byte[] bytes) {
        if (bytes == null || bytes.length < 33 || bytes.length > MAX_BYTES)
            throw new IllegalArgumentException("PNG must be between 33 bytes and 64 MiB");
        var b = ByteBuffer.wrap(bytes);
        if (b.getLong() != 0x89504e470d0a1a0aL || b.getInt() != 13 || b.getInt() != 0x49484452)
            throw new IllegalArgumentException("Expected a PNG with an IHDR");
        int w = b.getInt(), h = b.getInt();
        if (w != h || w < 64 || w > MAX_SIZE || Integer.bitCount(w) != 1)
            throw new IllegalArgumentException("Expected square 64 through 8192 power-of-two Minecraft UV skin");
        return w;
    }

    public static long decodedBytes(int dimension) {
        if (dimension < 64 || dimension > MAX_SIZE || Integer.bitCount(dimension) != 1)
            throw new IllegalArgumentException("Unsupported skin dimension");
        return 4L * dimension * dimension;
    }

    public static int requireTextureLimit(byte[] bytes, int maximumTextureSize) {
        int size = dimension(bytes);
        if (size > maximumTextureSize)
            throw new IllegalArgumentException("This graphics device cannot upload a " + size + " pixel texture");
        return size;
    }
}
