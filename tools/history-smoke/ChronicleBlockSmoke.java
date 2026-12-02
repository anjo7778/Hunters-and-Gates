import com.huntersandgates.history.ChronicleBlockCodec;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

public final class ChronicleBlockSmoke {
    static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
    static byte[] encode(byte[] raw) throws IOException {
        var out = new ByteArrayOutputStream();
        ChronicleBlockCodec.write(new DataOutputStream(out), raw);
        return out.toByteArray();
    }
    static byte[] decode(byte[] bytes) throws IOException {
        var in = new DataInputStream(new ByteArrayInputStream(bytes));
        byte[] result = ChronicleBlockCodec.read(in);
        check(in.read() == -1, "Trailing block framing");
        return result;
    }
    static void rejects(byte[] bytes) {
        try { decode(bytes); throw new AssertionError("Accepted invalid block"); }
        catch (IllegalArgumentException | IOException expected) { }
    }
    public static void main(String[] args) throws Exception {
        var random = new Random(317);
        for (int size : new int[]{1, 3, 127, 1024, 65536, ChronicleBlockCodec.MAX_RAW_BYTES}) {
            var raw = new byte[size]; random.nextBytes(raw);
            byte[] encoded = encode(raw);
            check(Arrays.equals(raw, decode(encoded)), "Random roundtrip " + size);
            check(encoded.length <= size + ChronicleBlockCodec.HEADER_BYTES, "Raw fallback size");
            check(Arrays.equals(encoded, encode(raw)), "Stable framing");
            byte[] repeated = new byte[size]; Arrays.fill(repeated, (byte) 42);
            byte[] packed = encode(repeated);
            check(Arrays.equals(repeated, decode(packed)), "Repeated roundtrip " + size);
            if (size >= 1024) check(packed[0] == 1 && packed.length < size, "Compressible block");
            rejects(Arrays.copyOf(encoded, encoded.length - 1));
            byte[] bad = packed.clone(); bad[12] ^= 1; rejects(bad);
            bad = packed.clone(); bad[0] = 2; rejects(bad);
            bad = packed.clone(); ByteBuffer.wrap(bad).putInt(1, Integer.MAX_VALUE); rejects(bad);
            bad = packed.clone(); ByteBuffer.wrap(bad).putInt(5, Integer.MAX_VALUE); rejects(bad);
            if (packed[0] == 1) {
                bad = packed.clone(); ByteBuffer.wrap(bad).putInt(1, size - 1); rejects(bad);
                bad = packed.clone(); ByteBuffer.wrap(bad).putInt(1, size + 1); rejects(bad);
                bad = Arrays.copyOf(packed, packed.length + 1);
                ByteBuffer.wrap(bad).putInt(5, packed.length - ChronicleBlockCodec.HEADER_BYTES + 1);
                rejects(bad);
            }
        }
        try { encode(new byte[ChronicleBlockCodec.MAX_RAW_BYTES + 1]); throw new AssertionError("Oversized block"); }
        catch (IllegalArgumentException expected) { }
        System.out.println("Chronicle block smoke passed: lossless bounded framing, deterministic compression and malformed-input rejection");
    }
}
