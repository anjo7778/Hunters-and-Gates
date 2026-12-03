package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class SkinPngRulesTest {
    @TempDir Path folder;
    private static byte[] header(int w, int h) {
        return ByteBuffer.allocate(33).putLong(0x89504e470d0a1a0aL).putInt(13)
                .putInt(0x49484452).putInt(w).putInt(h).array();
    }

    @Test void exactDimensionsAndBudget() {
        for (int size = 64; size <= 8192; size *= 2)
            assertEquals(size, SkinPngRules.dimension(header(size, size)));
        assertEquals(268435456L, SkinPngRules.decodedBytes(8192));
        assertEquals(8192, SkinPngRules.requireTextureLimit(header(8192,8192), 16384));
        assertThrows(IllegalArgumentException.class, () -> SkinPngRules.requireTextureLimit(header(8192,8192), 4096));
    }

    @Test void rejectsBadHeaderAndUnsupportedDimensions() {
        for (int size : new int[] {0,32,100,16384,Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class, () -> SkinPngRules.dimension(header(size,size)));
        assertThrows(IllegalArgumentException.class, () -> SkinPngRules.dimension(header(512,1024)));
        assertThrows(IllegalArgumentException.class, () -> SkinPngRules.dimension(new byte[32]));
        assertThrows(IllegalArgumentException.class, () -> SkinPngRules.dimension(new byte[33]));
        assertThrows(IllegalArgumentException.class, () -> SkinPngRules.decodedBytes(Integer.MAX_VALUE));
    }

    @Test void worldLocalEnvelopePreservesExactBytesAndModel() throws IOException {
        // Header-only fixture exercises storage/preflight, not native PNG decoding.
        var path = folder.resolve("local.avatar");
        var source = header(8192,8192);
        LocalSkinFile.write(path,source,true);
        var saved = LocalSkinFile.read(path);
        assertTrue(saved.slim());
        assertArrayEquals(source,saved.png());
        LocalSkinFile.write(path,source,false);
        assertFalse(LocalSkinFile.read(path).slim());
        assertThrows(IllegalArgumentException.class, () -> LocalSkinFile.write(path,new byte[2],true));
        assertArrayEquals(source,LocalSkinFile.read(path).png());
        Files.write(path,new byte[]{1},StandardOpenOption.APPEND);
        assertThrows(IOException.class, () -> LocalSkinFile.read(path));
    }

    @Test void malformedEnvelopeFailsClosed() throws IOException {
        var path = folder.resolve("broken.avatar");
        try (var out = new DataOutputStream(Files.newOutputStream(path))) {
            out.writeInt(0x48474101); out.writeByte(1); out.writeInt(Integer.MAX_VALUE);
        }
        assertThrows(IOException.class, () -> LocalSkinFile.read(path));
        try (var out = new DataOutputStream(Files.newOutputStream(path))) {
            out.writeInt(0x48474101); out.writeByte(2); out.writeInt(33); out.write(header(64,64));
        }
        assertThrows(IOException.class, () -> LocalSkinFile.read(path));
    }
}
