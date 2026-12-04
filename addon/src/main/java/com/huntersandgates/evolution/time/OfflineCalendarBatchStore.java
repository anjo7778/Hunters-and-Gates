package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * Atomic journal owner for process-interruption recovery. Native domain
 * payloads are temporary recovery images, never another live ledger. The file
 * contents are forced and the replacement is atomic, but portable Java does
 * not provide a verified directory durability barrier here. Host power-loss
 * durability remains a separate platform qualification and is not promised.
 */
public final class OfflineCalendarBatchStore {
    public static final long MAX_BYTES = 32L * 1024 * 1024;
    private final Path file;
    private final long seed;

    public OfflineCalendarBatchStore(Path file, long seed) {
        this.file = Objects.requireNonNull(file).toAbsolutePath().normalize(); this.seed = seed;
    }

    public OfflineCalendarBatch read() throws IOException { return read(file); }

    private OfflineCalendarBatch read(Path path) throws IOException {
        if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) return null;
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > MAX_BYTES)
            throw new IOException("Unsupported offline batch checkpoint");
        try {
            var root = NbtIo.readCompressed(path, NbtAccounter.create(MAX_BYTES));
            var result = decode(root);
            if (result.journal().worldSeed() != seed || !root.equals(encode(result)))
                throw new IllegalArgumentException("Foreign or noncanonical offline batch checkpoint");
            return result;
        } catch (RuntimeException invalid) {
            throw new IOException("Offline batch checkpoint preserved read-only", invalid);
        }
    }

    public void commit(OfflineCalendarBatch expected, OfflineCalendarBatch next) throws IOException {
        Objects.requireNonNull(next);
        if (next.journal().worldSeed() != seed || !Objects.equals(expected, read()))
            throw new IOException("Stale or foreign offline work checkpoint");
        if (next.equals(expected)) return;
        if (expected == null ? next.revision() != 0 || next.committedNativeTicks() != 0 || next.intent() != null
                    || next.disposition() != OfflineCalendarBatch.Disposition.RUNNING
                : next.revision() != Math.addExact(expected.revision(), 1)
                    || !next.journal().equals(expected.journal()) || !next.requiredOwners().equals(expected.requiredOwners())
                    || next.committedNativeTicks() < expected.committedNativeTicks())
            throw new IOException("Offline checkpoint revision or frozen admission changed");
        if (expected != null) verifyTransition(expected, next);
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "hg-offline-batch-", ".tmp");
        try {
            var encoded = encode(next);
            if (encoded.sizeInBytes() > MAX_BYTES) throw new IOException("Offline journal snapshot capacity exceeded");
            NbtIo.writeCompressed(encoded, temporary);
            try (var channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) { channel.force(true); }
            if (!next.equals(read(temporary))) throw new IOException("Offline temporary checkpoint differs");
            if (!Objects.equals(expected, read())) throw new IOException("Offline checkpoint changed before replace");
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            if (!next.equals(read())) throw new IOException("Offline durable checkpoint differs");
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void verifyTransition(OfflineCalendarBatch before, OfflineCalendarBatch after) throws IOException {
        if (before.disposition() == OfflineCalendarBatch.Disposition.CANCELLED
                || before.disposition() == OfflineCalendarBatch.Disposition.COMPLETED)
            throw new IOException("A terminal offline receipt cannot be reopened");
        var prior = before.intent(); var next = after.intent();
        if (after.committedNativeTicks() != before.committedNativeTicks()) {
            if (prior == null || !prior.applying() || next != null
                    || prior.throughTicks() != after.committedNativeTicks()
                    || !prior.owners().stream().allMatch(OfflineCalendarBatch.OwnerImage::installed))
                throw new IOException("Offline cursor cannot advance before every owner acknowledgement");
            return;
        }
        if (prior == null) {
            if (next != null && (next.applying() || next.owners().stream().anyMatch(image -> image.ready()
                    || image.installed() || !image.before().equals(image.after()))))
                throw new IOException("A new offline batch must begin from unmodified owner snapshots");
            return;
        }
        if (next == null) {
            if (prior.applying() || after.disposition() != OfflineCalendarBatch.Disposition.CANCELLED)
                throw new IOException("A prepared offline transaction cannot be discarded");
            return;
        }
        if (prior.fromTicks() != next.fromTicks() || prior.throughTicks() != next.throughTicks()
                || prior.applying() && !next.applying())
            throw new IOException("Prepared offline range or installation phase changed");
        for (int i = 0; i < prior.owners().size(); i++) {
            var old = prior.owners().get(i); var updated = next.owners().get(i);
            if (!old.owner().equals(updated.owner()) || !old.before().equals(updated.before())
                    || old.ready() && (!updated.ready() || !old.after().equals(updated.after()))
                    || old.installed() && !updated.installed() || !prior.applying() && updated.installed())
                throw new IOException("Offline owner intent or acknowledgement changed");
        }
    }

    static CompoundTag encode(OfflineCalendarBatch state) {
        var root = new CompoundTag(); root.putInt("schema", 1);
        root.put("admission", OfflineCalendarJournalSavedData.create(state.journal()).save(new CompoundTag(), null));
        var required = new ListTag(); state.requiredOwners().forEach(id -> required.add(StringTag.valueOf(id)));
        root.put("required_owners", required); root.putLong("revision", state.revision());
        root.putLong("committed_ticks", state.committedNativeTicks());
        root.putString("disposition", state.disposition().name()); root.putString("reason", state.reason());
        if (state.intent() != null) {
            var intent = state.intent(); var tag = new CompoundTag();
            tag.putLong("from", intent.fromTicks()); tag.putLong("through", intent.throughTicks());
            tag.putBoolean("applying", intent.applying()); var owners = new ListTag();
            for (var image : intent.owners()) {
                var owner = new CompoundTag(); owner.putString("id", image.owner());
                owner.put("before", image.before()); owner.put("after", image.after());
                owner.putBoolean("ready", image.ready()); owner.putBoolean("installed", image.installed()); owners.add(owner);
            }
            tag.put("owners", owners); root.put("intent", tag);
        }
        return root;
    }

    private static OfflineCalendarBatch decode(CompoundTag root) {
        require(root, "schema", Tag.TAG_INT);
        if (root.getInt("schema") != 1) throw new IllegalArgumentException("Unsupported offline batch schema");
        require(root, "admission", Tag.TAG_COMPOUND);
        var journal = OfflineCalendarJournalSavedData.load(root.getCompound("admission"), null);
        if (!journal.healthy()) throw new IllegalArgumentException("Invalid offline batch admission");
        require(root, "required_owners", Tag.TAG_LIST); require(root, "revision", Tag.TAG_LONG);
        require(root, "committed_ticks", Tag.TAG_LONG); require(root, "disposition", Tag.TAG_STRING);
        require(root, "reason", Tag.TAG_STRING);
        var required = root.getList("required_owners", Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
        OfflineCalendarBatch.Intent intent = null;
        if (root.contains("intent")) {
            require(root, "intent", Tag.TAG_COMPOUND); var tag = root.getCompound("intent");
            require(tag, "from", Tag.TAG_LONG); require(tag, "through", Tag.TAG_LONG);
            require(tag, "applying", Tag.TAG_BYTE); require(tag, "owners", Tag.TAG_LIST);
            var rows = tag.getList("owners", Tag.TAG_COMPOUND);
            if (rows.isEmpty() || rows.size() > OfflineCalendarBatch.MAX_OWNERS)
                throw new IllegalArgumentException("Offline batch owner capacity exceeded");
            var owners = new ArrayList<OfflineCalendarBatch.OwnerImage>();
            for (var value : rows) {
                var row = (CompoundTag) value;
                require(row, "id", Tag.TAG_STRING); require(row, "before", Tag.TAG_COMPOUND);
                require(row, "after", Tag.TAG_COMPOUND); require(row, "ready", Tag.TAG_BYTE); require(row, "installed", Tag.TAG_BYTE);
                owners.add(new OfflineCalendarBatch.OwnerImage(row.getString("id"), row.getCompound("before"),
                        row.getCompound("after"), row.getBoolean("ready"), row.getBoolean("installed")));
            }
            intent = new OfflineCalendarBatch.Intent(tag.getLong("from"), tag.getLong("through"), tag.getBoolean("applying"), owners);
        }
        return new OfflineCalendarBatch(journal.state(), required, root.getLong("revision"), root.getLong("committed_ticks"),
                OfflineCalendarBatch.Disposition.valueOf(root.getString("disposition")), root.getString("reason"), intent);
    }

    private static void require(CompoundTag root, String key, int type) {
        if (root == null || !root.contains(key, type)) throw new IllegalArgumentException("Invalid offline field " + key);
    }
}
