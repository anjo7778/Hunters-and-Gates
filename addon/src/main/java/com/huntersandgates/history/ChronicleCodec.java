package com.huntersandgates.history;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Versioned bounded save payload, independent of the optional Society runtime.
 * Decode never mutates the original bytes or falls back to a fresh chronology.
 */
public final class ChronicleCodec {
    private static final int MAGIC = 0x48474348; // HGCH
    public static final int SCHEMA = 4;
    public static final int MAX_BYTES = 4 * 1024 * 1024;
    private ChronicleCodec() {}

    public static byte[] encode(WorldChronicle chronicle) {
        var saved = chronicle.snapshot();
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(MAGIC);
                out.writeInt(SCHEMA);
                out.writeInt(saved.generationVersion());
                out.writeLong(saved.seed());
                out.writeLong(saved.startCycle());
                out.writeUTF(saved.initialEra().name());
                out.writeByte(saved.migrated() ? 1 : 0);
                out.writeInt(saved.regions().size());
                for (UUID region : saved.regions()) writeUuid(out, region);
                out.writeInt(saved.events().size());
                for (var event : saved.events()) writeEvent(out, event);
                out.writeInt(saved.pending().size());
                for (var event : saved.pending()) writeEvent(out, event);
                out.writeLong(saved.captureGap().count());
                if (saved.captureGap().count() > 0) {
                    writeUuid(out, saved.captureGap().firstSource());
                    out.writeLong(saved.captureGap().firstCycle());
                }
                out.writeLong(saved.countryRevisionFloor());
            }
            if (bytes.size() > MAX_BYTES) throw new IllegalStateException("Chronicle exceeds byte budget");
            return bytes.toByteArray();
        } catch (IOException impossible) {
            throw new IllegalStateException("Could not encode chronology", impossible);
        }
    }

    public static WorldChronicle decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES)
            throw new IllegalArgumentException("Invalid chronicle size");
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readInt() != MAGIC) throw new IllegalArgumentException("Invalid chronology header");
            int schema = in.readInt();
            if (schema < 1 || schema > SCHEMA)
                throw new IllegalArgumentException("Unsupported chronology schema");
            int version = in.readInt();
            if (version != WorldChronicle.GENERATION_VERSION)
                throw new IllegalArgumentException("Unsupported generation version");
            long seed = in.readLong();
            long start = in.readLong();
            var era = WorldChronicle.Era.valueOf(in.readUTF());
            int migrated = in.readUnsignedByte();
            if (migrated > 1) throw new IllegalArgumentException("Invalid migration flag");
            int regionCount = bounded(in.readInt(), 1, WorldChronicle.MAX_REGIONS);
            var regions = new ArrayList<UUID>(regionCount);
            for (int i = 0; i < regionCount; i++) regions.add(readUuid(in));
            int eventCount = bounded(in.readInt(), 0, WorldChronicle.MAX_EVENTS);
            var events = new ArrayList<WorldChronicle.Event>(eventCount);
            for (int i = 0; i < eventCount; i++) events.add(readEvent(in));
            int pendingCount = schema == 1 ? 0 : bounded(in.readInt(), 0, WorldChronicle.MAX_PENDING);
            var pending = new ArrayList<WorldChronicle.Event>(pendingCount);
            for (int i = 0; i < pendingCount; i++) pending.add(readEvent(in));
            long gaps = schema >= 3 ? in.readLong() : 0;
            if (gaps < 0) throw new IllegalArgumentException("Invalid capture gap count");
            var gap = gaps == 0 ? WorldChronicle.CaptureGap.none() :
                    new WorldChronicle.CaptureGap(gaps, readUuid(in), in.readLong());
            long countryRevisionFloor = schema >= 4 ? in.readLong() : -1;
            if (in.read() != -1) throw new IllegalArgumentException("Trailing chronology data");
            return WorldChronicle.restore(new WorldChronicle.Snapshot(
                    version, seed, start, era, migrated == 1, regions, events, pending, gap, countryRevisionFloor));
        } catch (IOException invalid) {
            throw new IllegalArgumentException("Unreadable chronology", invalid);
        }
    }

    private static void writeEvent(DataOutputStream out, WorldChronicle.Event event) throws IOException {
        writeUuid(out, event.id());
        out.writeLong(event.cycle());
        writeUuid(out, event.region());
        out.writeUTF(event.kind().name());
        out.writeUTF(event.origin().name());
        out.writeUTF(event.visibility().name());
        writeLinks(out, event.subjects());
        writeLinks(out, event.causes());
    }

    private static WorldChronicle.Event readEvent(DataInputStream in) throws IOException {
        var id = readUuid(in);
        long cycle = in.readLong();
        var region = readUuid(in);
        var kind = WorldChronicle.Kind.valueOf(in.readUTF());
        var origin = WorldChronicle.Origin.valueOf(in.readUTF());
        var visibility = WorldChronicle.Visibility.valueOf(in.readUTF());
        return new WorldChronicle.Event(id, cycle, region, kind, origin, visibility,
                readLinks(in), readLinks(in));
    }

    private static int bounded(int count, int min, int max) {
        if (count < min || count > max) throw new IllegalArgumentException("Invalid chronology count");
        return count;
    }

    private static void writeUuid(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits());
        out.writeLong(id.getLeastSignificantBits());
    }

    private static UUID readUuid(DataInputStream in) throws IOException {
        return new UUID(in.readLong(), in.readLong());
    }

    private static void writeLinks(DataOutputStream out, List<UUID> ids) throws IOException {
        out.writeByte(ids.size());
        for (UUID id : ids) writeUuid(out, id);
    }

    private static List<UUID> readLinks(DataInputStream in) throws IOException {
        int count = bounded(in.readUnsignedByte(), 0, WorldChronicle.MAX_LINKS);
        var ids = new ArrayList<UUID>(count);
        for (int i = 0; i < count; i++) ids.add(readUuid(in));
        return ids;
    }
}
