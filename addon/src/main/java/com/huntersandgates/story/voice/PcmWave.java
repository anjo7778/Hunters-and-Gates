package com.huntersandgates.story.voice;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Bounded PCM decoder for the optional local renderer; no native/client dependency. */
public final class PcmWave {
    public static final int MAX_BYTES = 8_700_000;
    private final byte[] pcm;
    private final int sampleRate;
    private PcmWave(byte[] pcm, int sampleRate) { this.pcm = pcm; this.sampleRate = sampleRate; }
    public int sampleRate() { return sampleRate; }
    public int bytes() { return pcm.length; }
    public int durationMillis() { return (int) ((long) pcm.length * 1000 / (sampleRate * 2)); }
    public void copyTo(ByteBuffer target, int offset, int count) { target.put(pcm, offset, count); }

    public static PcmWave read(Path path) throws IOException {
        long size = Files.size(path);
        if (size < 44 || size > MAX_BYTES) throw new IOException("Unbounded local speech WAV");
        return decode(Files.readAllBytes(path));
    }
    public static PcmWave decode(byte[] bytes) throws IOException {
        if (bytes.length < 44 || bytes.length > MAX_BYTES) throw new IOException("Unbounded local speech WAV");
        var buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if (!tag(bytes, 0).equals("RIFF") || !tag(bytes, 8).equals("WAVE")
                || Integer.toUnsignedLong(buffer.getInt(4)) + 8 != bytes.length)
            throw new IOException("Invalid RIFF speech file");
        int rate = 0, dataStart = -1, dataSize = 0, chunks = 0;
        for (int pos = 12; pos + 8 <= bytes.length;) {
            if (++chunks > 32) throw new IOException("Too many WAV chunks");
            String name = tag(bytes, pos);
            long size = Integer.toUnsignedLong(buffer.getInt(pos + 4));
            if (size > bytes.length - pos - 8) throw new IOException("Truncated WAV chunk");
            int start = pos + 8;
            if (name.equals("fmt ")) {
                if (rate != 0 || size < 16 || size > 1024 || buffer.getShort(start) != 1
                        || buffer.getShort(start + 2) != 1 || buffer.getShort(start + 14) != 16)
                    throw new IOException("Speech renderer must emit mono PCM16");
                rate = buffer.getInt(start + 4);
                if (rate < 8000 || rate > 48000 || buffer.getInt(start + 8) != rate * 2 || buffer.getShort(start + 12) != 2)
                    throw new IOException("Invalid speech sample format");
            } else if (name.equals("data")) {
                if (dataStart != -1) throw new IOException("Duplicate WAV data");
                dataStart = start; dataSize = (int) size;
            }
            pos = (int) (start + size + (size & 1));
        }
        if (rate == 0 || dataStart < 0 || (dataSize & 1) != 0 || dataSize < rate / 5 || dataSize > rate * 2L * 90)
            throw new IOException("Empty or overlong local speech");
        long active = 0;
        for (int pos = dataStart; pos < dataStart + dataSize; pos += 2)
            if (Math.abs((int) buffer.getShort(pos)) > 100) active++;
        if (active < dataSize / 200) throw new IOException("Silent local speech");
        return new PcmWave(Arrays.copyOfRange(bytes, dataStart, dataStart + dataSize), rate);
    }
    private static String tag(byte[] bytes, int offset) { return new String(bytes, offset, 4, StandardCharsets.US_ASCII); }
}
