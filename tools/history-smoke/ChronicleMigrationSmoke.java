import com.huntersandgates.history.*;
import static com.huntersandgates.history.WorldChronicle.*;
import java.io.*;
import java.util.*;

/** Independent legacy wire fixture; no schema-five writer is used to construct legacy bytes. */
public final class ChronicleMigrationSmoke {
    private static final UUID REGION = new UUID(317, 1);
    private static final UUID SOURCE = new UUID(317, 2);
    private static final UUID CHILD = new UUID(317, 3);
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    private static void uuid(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
    }
    private static void event(DataOutputStream out, UUID id, long cycle, String kind, UUID cause) throws IOException {
        uuid(out, id); out.writeLong(cycle); uuid(out, REGION);
        out.writeUTF(kind); out.writeUTF("COMMITTED"); out.writeUTF("PUBLIC");
        out.writeByte(0); out.writeByte(cause == null ? 0 : 1);
        if (cause != null) uuid(out, cause);
    }
    private static byte[] legacy(int schema) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(0x48474348); out.writeInt(schema); out.writeInt(1);
            out.writeLong(42); out.writeLong(10); out.writeUTF("ESTABLISHED"); out.writeByte(1);
            out.writeInt(1); uuid(out, REGION);
            out.writeInt(1); event(out, SOURCE, 11, "RAID_FAILED", null);
            if (schema >= 2) {
                out.writeInt(1); event(out, CHILD, 12, "CRISIS_RECOVERED", SOURCE);
            }
            if (schema >= 3) { out.writeLong(1); uuid(out, new UUID(317, 4)); out.writeLong(13); }
            if (schema >= 4) out.writeLong(17);
        }
        return bytes.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        for (int schema = 1; schema <= 4; schema++) {
            byte[] legacy = legacy(schema);
            var history = ChronicleCodec.decode(legacy);
            check(history.archivedCount() == 1 && history.retainedEvent(SOURCE).isPresent(), "Legacy archived source " + schema);
            check(history.pendingCount() == (schema >= 2 ? 1 : 0), "Legacy inbox " + schema);
            check(history.captureGap().count() == (schema >= 3 ? 1 : 0), "Legacy diagnostics " + schema);
            check(history.countryRevisionFloor() == (schema >= 4 ? 17 : -1), "Legacy revision " + schema);
            byte[] upgraded = ChronicleCodec.encode(history);
            check(upgraded[7] == ChronicleCodec.SCHEMA, "Schema upgrade");
            var restored = ChronicleCodec.decode(upgraded);
            check(history.snapshot().equals(restored.snapshot()), "Migration preserves all metadata " + schema);
            if (schema >= 2) check(restored.drain(1).recorded() == 1 && restored.retainedEvent(CHILD).isPresent(), "Causal replay after migration");
            try { ChronicleCodec.decode(Arrays.copyOf(legacy, legacy.length - 1)); throw new AssertionError("Truncated legacy accepted"); }
            catch (IllegalArgumentException expected) { }
        }
        System.out.println("History migration smoke passed: flat schemas 1-4 to block schema 5");
    }
}
