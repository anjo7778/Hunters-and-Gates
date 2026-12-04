package com.huntersandgates.history;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** Bounded lossless block framing. Never allocate from an unchecked stored length. */
public final class ChronicleBlockCodec {
    public static final int MAX_RAW_BYTES = 512 * 1024;
    public static final int HEADER_BYTES = 13;
    private ChronicleBlockCodec() {}

    public static void write(DataOutputStream out, byte[] raw) throws IOException {
        checkLength(raw.length);
        byte[] compressed = new byte[raw.length];
        int stored;
        boolean smaller;
        var deflater = new Deflater(Deflater.BEST_SPEED, true);
        try {
            deflater.setInput(raw);
            deflater.finish();
            stored = deflater.deflate(compressed);
            smaller = deflater.finished() && stored > 0 && stored < raw.length;
        } finally {
            deflater.end();
        }
        out.writeByte(smaller ? 1 : 0);
        out.writeInt(raw.length);
        out.writeInt(smaller ? stored : raw.length);
        out.writeInt(checksum(raw));
        if (smaller) out.write(compressed, 0, stored);
        else out.write(raw);
    }

    public static byte[] read(DataInputStream in) throws IOException {
        int mode = in.readUnsignedByte();
        int rawLength = in.readInt();
        int storedLength = in.readInt();
        int crc = in.readInt();
        checkLength(rawLength);
        checkLength(storedLength);
        if ((mode != 0 && mode != 1) || (mode == 0 && storedLength != rawLength) ||
                (mode == 1 && storedLength >= rawLength))
            throw new IllegalArgumentException("Invalid chronology block framing");
        byte[] stored = new byte[storedLength];
        in.readFully(stored);
        byte[] raw = mode == 0 ? stored : inflate(stored, rawLength);
        if (checksum(raw) != crc) throw new IllegalArgumentException("Chronology block checksum mismatch");
        return raw;
    }

    private static byte[] inflate(byte[] stored, int rawLength) {
        byte[] raw = new byte[rawLength];
        var inflater = new Inflater(true);
        try {
            inflater.setInput(stored);
            int written = 0;
            while (written < raw.length && !inflater.finished()) {
                int count = inflater.inflate(raw, written, raw.length - written);
                if (count == 0) break;
                written += count;
            }
            if (written == raw.length && !inflater.finished() && inflater.inflate(new byte[1]) != 0)
                throw new IllegalArgumentException("Chronology block exceeds declared size");
            if (written != raw.length || !inflater.finished() || inflater.getRemaining() != 0)
                throw new IllegalArgumentException("Invalid chronology block expansion");
            return raw;
        } catch (DataFormatException invalid) {
            throw new IllegalArgumentException("Invalid compressed chronology block", invalid);
        } finally {
            inflater.end();
        }
    }

    private static void checkLength(int length) {
        if (length < 1 || length > MAX_RAW_BYTES)
            throw new IllegalArgumentException("Invalid chronology block length");
    }

    private static int checksum(byte[] raw) {
        var crc = new CRC32();
        crc.update(raw);
        return (int) crc.getValue();
    }
}
