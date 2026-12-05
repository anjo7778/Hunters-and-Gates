package com.huntersandgates.story.voice;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class PcmWaveTest {
    @TempDir Path temporary;
    private static byte[] audibleWave() {
        var buffer = ByteBuffer.allocate(44 + 32000).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(buffer.capacity() - 8);
        buffer.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short) 1).putShort((short) 1);
        buffer.putInt(16000).putInt(32000).putShort((short) 2).putShort((short) 16);
        buffer.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(32000);
        for (int i = 0; i < 16000; i++) buffer.putShort((short) (6000 * Math.sin(2 * Math.PI * 440 * i / 16000)));
        return buffer.array();
    }
    @Test void actualPcmFormatDurationAndImmutableBytesArePreserved() throws Exception {
        byte[] source = audibleWave(); var wave = PcmWave.decode(source);
        assertEquals(16000, wave.sampleRate()); assertEquals(1000, wave.durationMillis()); assertEquals(32000, wave.bytes());
        var actual = ByteBuffer.allocate(32); wave.copyTo(actual, 0, 32);
        assertArrayEquals(java.util.Arrays.copyOfRange(source, 44, 76), actual.array());
        source[46] = 0; source[47] = 0;
        var retained = ByteBuffer.allocate(32); wave.copyTo(retained, 0, 32);
        assertArrayEquals(actual.array(), retained.array());
    }
    @Test void unsafeOrIncompleteAudioNeverReachesTheNativeStream() {
        byte[] stereo = audibleWave(); ByteBuffer.wrap(stereo).order(ByteOrder.LITTLE_ENDIAN).putShort(22, (short) 2);
        assertThrows(IOException.class, () -> PcmWave.decode(stereo));
        byte[] compressed = audibleWave(); ByteBuffer.wrap(compressed).order(ByteOrder.LITTLE_ENDIAN).putShort(20, (short) 3);
        assertThrows(IOException.class, () -> PcmWave.decode(compressed));
        byte[] oversized = audibleWave(); ByteBuffer.wrap(oversized).order(ByteOrder.LITTLE_ENDIAN).putInt(40, Integer.MAX_VALUE);
        assertThrows(IOException.class, () -> PcmWave.decode(oversized));
        byte[] silent = audibleWave(); java.util.Arrays.fill(silent, 44, silent.length, (byte) 0);
        assertThrows(IOException.class, () -> PcmWave.decode(silent));
        assertThrows(IOException.class, () -> PcmWave.decode(new byte[32]));
    }
    @Test void optionalProcessRequiresExplicitLocalConfiguration() throws Exception {
        Path settings = temporary.resolve("voice.properties"), cache = temporary.resolve("cache");
        assertTrue(LocalPiperSpeech.configured(settings, cache).isEmpty());
        Files.writeString(settings, "enabled=false\npython=https://example.invalid/engine\n");
        assertTrue(LocalPiperSpeech.configured(settings, cache).isEmpty());
        Files.writeString(settings, "enabled=true\npython=relative/python\n");
        assertThrows(IOException.class, () -> LocalPiperSpeech.configured(settings, cache));
        assertFalse(Files.exists(cache), "Merely reading settings cannot install an engine or create audio");
    }
}
